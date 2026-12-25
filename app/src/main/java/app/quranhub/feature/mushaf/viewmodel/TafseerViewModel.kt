package app.quranhub.feature.mushaf.viewmodel

import android.app.Application
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import app.quranhub.core.data.Constants
import app.quranhub.core.data.local.prefs.AppPreferencesManager
import app.quranhub.feature.mushaf.interactor.TafseerInteractor
import app.quranhub.feature.mushaf.interactor.TafseerInteractorImp
import app.quranhub.core.data.model.TafseerModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber

class TafseerViewModel @JvmOverloads constructor(
    application: Application,
    private val savedState: SavedStateHandle,
    private val interactor: TafseerInteractor = TafseerInteractorImp(application)
) : AndroidViewModel(application) {

    data class TafseerUiState(
        val loading: Boolean = true,
        val tafseerItems: List<TafseerModel> = emptyList(),
        val bookName: String? = null,
        val chooseBook: Boolean = false,
        val query: String = "",
        /** How often picking a sura cleared the search; the search field starts again with each. */
        val searchResets: Int = 0,
        val suraName: String = "",
        val ayaNumber: Int = 0,
        val appLanguage: String = Constants.Language.ARABIC_CODE,
        val translationLanguage: String = Constants.Language.ARABIC_CODE,
        val suraPickerOpen: Boolean = false,
        /** Whether the list still has to go to the opened aya. */
        val scrollPending: Boolean = true,
    ) {
        val languageIndex: Int get() = Constants.Language.CODES.indexOf(translationLanguage)

        @get:StringRes
        val languageName: Int get() = Constants.Language.NAMES_STR_IDS[languageIndex]

        val rowsLeftToRight: Boolean
            get() = appLanguage != Constants.Language.ARABIC_CODE &&
                translationLanguage != Constants.Language.ARABIC_CODE

        /** Items matching the query, keeping their index in [tafseerItems]. */
        val visibleTafseers: List<IndexedValue<TafseerModel>>
            get() = tafseerItems.withIndex().filter { it.value.pureText.contains(query, ignoreCase = true) }

        /** Where the opened aya is in the list; null while there is none, once it was shown, or when a search hides part of the list. */
        val scrollIndex: Int?
            get() = when {
                !scrollPending || loading || tafseerItems.isEmpty() || query.isNotEmpty() -> null
                ayaNumber <= tafseerItems.size -> (ayaNumber - 1).coerceAtLeast(0)
                else -> 0
            }
    }

    sealed interface TafseerEvent {
        data object NoDownloadedBooks : TafseerEvent
        data object DataLoadFailed : TafseerEvent
    }

    private var currentBookId: String? = AppPreferencesManager.getQuranTranslationBook(application)
    private var currentLanguage: String =
        AppPreferencesManager.getQuranTranslationLanguage(application)
    private var bookDbName: String? = null
    private var loadedSuraNumber = UNSET_SURA_NUMBER

    private val _uiState = MutableStateFlow(
        TafseerUiState(
            query = savedState[KEY_QUERY] ?: "",
            searchResets = savedState[KEY_SEARCH_RESETS] ?: 0,
            appLanguage = AppPreferencesManager.getAppLangSetting(application),
            translationLanguage = currentLanguage,
        )
    )
    val uiState: StateFlow<TafseerUiState> = _uiState.asStateFlow()

    private val _tafseerEvents = Channel<TafseerEvent>(Channel.BUFFERED)
    val tafseerEvents: Flow<TafseerEvent> = _tafseerEvents.receiveAsFlow()

    private var loadJob: Job? = null

    init {
        addCloseable(interactor)
    }

    /** Takes the screen's arguments; a sura or book picked since, or restored after process death, wins. */
    fun start(suraName: String, suraNumber: Int, ayaNumber: Int, bookDbName: String?, bookName: String?) {
        if (currentBookId != null) {
            setSelectedBook(savedState[KEY_BOOK_DB_NAME] ?: bookDbName, savedState[KEY_BOOK_NAME] ?: bookName)
        }
        val pickedSura: Int? = savedState[KEY_SURA_NUMBER]
        _uiState.update {
            it.copy(
                suraName = savedState[KEY_SURA_NAME] ?: suraName,
                ayaNumber = if (pickedSura == null) ayaNumber else 1,
            )
        }
        loadInitialTafseers(pickedSura ?: suraNumber)
    }

    /** Re-reads the languages shown, which may have changed while the screen was away. */
    fun refreshLanguages() {
        val app = getApplication<Application>()
        _uiState.update { it.copy(appLanguage = AppPreferencesManager.getAppLangSetting(app)) }
        showTranslationLanguage(AppPreferencesManager.getQuranTranslationLanguage(app))
    }

    /** The list is at the opened aya; from here on the reader scrolls. */
    fun onListShown() {
        _uiState.update { it.copy(scrollPending = false) }
    }

    fun onQueryChange(query: String) {
        savedState[KEY_QUERY] = query
        _uiState.update { it.copy(query = query) }
    }

    fun setSelectedBook(bookDbName: String?, bookName: String?) {
        if (bookDbName != null && this.bookDbName == null) {
            this.bookDbName = bookDbName
        }
        if (bookName != null && _uiState.value.bookName == null) {
            _uiState.update { it.copy(bookName = bookName) }
        }
    }

    fun loadInitialTafseers(suraNumber: Int) {
        if (suraNumber == loadedSuraNumber) return
        loadTafseers(suraNumber)
    }

    fun openSuraPicker() {
        _uiState.update { it.copy(suraPickerOpen = true) }
    }

    fun dismissSuraPicker() {
        _uiState.update { it.copy(suraPickerOpen = false) }
    }

    /** The sura picker's option at [index], which lists the suras in order, was picked. */
    fun onSuraPicked(index: Int, suraName: String) = onSuraSelected(index + 1, suraName)

    fun onSuraSelected(suraNumber: Int, suraName: String) {
        dismissSuraPicker()
        savedState[KEY_SURA_NUMBER] = suraNumber
        savedState[KEY_SURA_NAME] = suraName
        onQueryChange("")
        // Saved like the field's text: a number used again would bring back the text saved under it.
        val searchResets = _uiState.value.searchResets + 1
        savedState[KEY_SEARCH_RESETS] = searchResets
        _uiState.update { it.copy(suraName = suraName, ayaNumber = 1, searchResets = searchResets) }
        loadTafseers(suraNumber)
    }

    fun onBookSelected(bookDbName: String, bookId: String, bookName: String) {
        this.bookDbName = bookDbName
        savedState[KEY_BOOK_DB_NAME] = bookDbName
        savedState[KEY_BOOK_NAME] = bookName
        currentBookId = bookId
        _uiState.update { it.copy(bookName = bookName, chooseBook = false) }
        if (loadedSuraNumber != UNSET_SURA_NUMBER) {
            loadTafseers(loadedSuraNumber)
        }
    }

    fun onTranslationLanguageChanged(languageCode: String) {
        AppPreferencesManager.persistQuranTranslationLanguage(getApplication(), languageCode)
        showTranslationLanguage(languageCode)
    }

    /** A new language forgets the picked book, which is in the old one. */
    private fun showTranslationLanguage(languageCode: String) {
        if (languageCode == currentLanguage) return
        currentLanguage = languageCode
        currentBookId = null
        bookDbName = null
        _uiState.update { it.copy(translationLanguage = languageCode, bookName = null) }
        if (loadedSuraNumber != UNSET_SURA_NUMBER) loadTafseers(loadedSuraNumber)
    }

    private fun loadTafseers(suraNumber: Int) {
        loadedSuraNumber = suraNumber
        loadJob?.cancel()
        _uiState.update { it.copy(loading = true, chooseBook = false, scrollPending = true) }
        loadJob = viewModelScope.launch {
            val chooseBook = currentBookId == null && currentLanguage != Constants.Language.ARABIC_CODE
            val items = if (chooseBook) emptyList() else readTafseers(suraNumber)
            _uiState.update { it.copy(loading = false, tafseerItems = items, chooseBook = chooseBook) }
            if (chooseBook) {
                _tafseerEvents.send(TafseerEvent.NoDownloadedBooks)
            } else if (items.isEmpty()) {
                _tafseerEvents.send(TafseerEvent.DataLoadFailed)
            }
        }
    }

    /** The sura's tafsir from the picked book, or from the mushaf database's own ("Al-Muyassar") without one. */
    private suspend fun readTafseers(suraNumber: Int): List<TafseerModel> = try {
        val ayas = interactor.getSuraTafseers(suraNumber)
        if (currentBookId == null) ayas
        else TafseerModel.map(interactor.getSuraBookTafseers(checkNotNull(bookDbName), suraNumber), ayas)
    } catch (e: Exception) {
        // A read that was already running when its load was cancelled can still fail with its own error.
        currentCoroutineContext().ensureActive()
        Timber.e(e, "Can't read the tafsir of sura $suraNumber")
        emptyList()
    }

    companion object {
        private const val UNSET_SURA_NUMBER = -1
        private const val KEY_BOOK_DB_NAME = "book_db_name"
        private const val KEY_BOOK_NAME = "book_name"
        private const val KEY_QUERY = "query"
        private const val KEY_SEARCH_RESETS = "search_resets"
        private const val KEY_SURA_NAME = "sura_name"
        private const val KEY_SURA_NUMBER = "sura_number"
    }
}
