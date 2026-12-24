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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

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
        val suraName: String = "",
        val ayaNumber: Int = 0,
        val appLanguage: String = Constants.Language.ARABIC_CODE,
        val translationLanguage: String = Constants.Language.ARABIC_CODE,
        val suraPickerOpen: Boolean = false,
    ) {
        val languageIndex: Int get() = Constants.Language.CODES.indexOf(translationLanguage)

        @get:StringRes
        val languageName: Int get() = Constants.Language.NAMES_STR_IDS[languageIndex]

        val rowsLeftToRight: Boolean
            get() = appLanguage != Constants.Language.ARABIC_CODE &&
                translationLanguage != Constants.Language.ARABIC_CODE

        /** Items matching the query, keeping their index in [tafseerItems]. */
        val visibleTafseers: List<IndexedValue<TafseerModel>>
            get() = tafseerItems.withIndex().filter { it.value.pureText.containsIgnoringCase(query) }

        /** Where the opened aya is in the list; null while there is none, or when a search hides part of the list. */
        val scrollIndex: Int?
            get() = when {
                loading || tafseerItems.isEmpty() || query.isNotEmpty() -> null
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
            appLanguage = AppPreferencesManager.getAppLangSetting(application),
            translationLanguage = currentLanguage,
        )
    )
    val uiState: StateFlow<TafseerUiState> = _uiState.asStateFlow()

    private val _tafseerEvents = Channel<TafseerEvent>(Channel.BUFFERED)
    val tafseerEvents: Flow<TafseerEvent> = _tafseerEvents.receiveAsFlow()

    private var loadJob: Job? = null

    /** Takes the screen's arguments; a sura or book picked since, or restored after process death, wins. */
    fun start(suraName: String, suraNumber: Int, ayaNumber: Int, bookDbName: String?, bookName: String?) {
        setSelectedBook(savedState[KEY_BOOK_DB_NAME] ?: bookDbName, savedState[KEY_BOOK_NAME] ?: bookName)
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
        _uiState.update {
            it.copy(
                appLanguage = AppPreferencesManager.getAppLangSetting(app),
                translationLanguage = AppPreferencesManager.getQuranTranslationLanguage(app),
            )
        }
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
        _uiState.update { it.copy(suraName = suraName, ayaNumber = 1) }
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
        currentLanguage = languageCode
        _uiState.update { it.copy(translationLanguage = languageCode) }
    }

    private fun loadTafseers(suraNumber: Int) {
        loadedSuraNumber = suraNumber
        loadJob?.cancel()
        _uiState.update { it.copy(loading = true) }
        loadJob = viewModelScope.launch {
            if (currentBookId != null) {
                loadBookTafseers(suraNumber)
            } else if (currentLanguage == Constants.Language.ARABIC_CODE) {
                loadDefaultTafseers(suraNumber)
            } else {
                _uiState.update { it.copy(loading = false, tafseerItems = emptyList(), chooseBook = true) }
                _tafseerEvents.send(TafseerEvent.NoDownloadedBooks)
            }
        }
    }

    // get aya tafseer from the default book of the mushaf database ("EL-Meyser")
    private suspend fun loadDefaultTafseers(suraNumber: Int) {
        try {
            emitTafseerItems(interactor.getSuraTafseers(suraNumber).first())
        } catch (e: Exception) {
            onLoadFailed()
        }
    }

    private suspend fun loadBookTafseers(suraNumber: Int) {
        try {
            val ayasTafseer = interactor.getSuraTafseers(suraNumber).first()
            interactor.initTranslationDB(bookDbName)
            val translations = interactor.getSuraBookTafseers(suraNumber).first()
            emitTafseerItems(
                if (translations.isEmpty() || ayasTafseer.isEmpty()) {
                    emptyList()
                } else {
                    TafseerModel.map(translations, ayasTafseer)
                }
            )
        } catch (e: Exception) {
            onLoadFailed()
        }
    }

    private suspend fun emitTafseerItems(tafseerItems: List<TafseerModel>) {
        _uiState.update { it.copy(loading = false, tafseerItems = tafseerItems) }
        if (tafseerItems.isEmpty()) {
            _tafseerEvents.send(TafseerEvent.DataLoadFailed)
        }
    }

    private suspend fun onLoadFailed() {
        _uiState.update { it.copy(loading = false) }
        _tafseerEvents.send(TafseerEvent.DataLoadFailed)
    }

    companion object {
        private const val UNSET_SURA_NUMBER = -1
        private const val KEY_BOOK_DB_NAME = "book_db_name"
        private const val KEY_BOOK_NAME = "book_name"
        private const val KEY_QUERY = "query"
        private const val KEY_SURA_NAME = "sura_name"
        private const val KEY_SURA_NUMBER = "sura_number"
    }
}
