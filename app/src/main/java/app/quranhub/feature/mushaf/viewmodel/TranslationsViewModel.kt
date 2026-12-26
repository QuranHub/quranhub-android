package app.quranhub.feature.mushaf.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import app.quranhub.core.data.download.TranslationDownload
import app.quranhub.core.data.download.TranslationDownloadJobs
import app.quranhub.core.data.download.TranslationDownloads
import app.quranhub.core.data.local.entity.TranslationBook
import app.quranhub.core.data.local.prefs.AppPreferencesManager
import app.quranhub.core.data.repository.RemoteTranslationBooks
import app.quranhub.core.data.repository.TranslationsRepository
import app.quranhub.feature.mushaf.interactor.TranslationsInteractor
import app.quranhub.feature.mushaf.interactor.TranslationsInteractorImp
import app.quranhub.feature.mushaf.model.DisplayableTranslation
import app.quranhub.core.data.util.NetworkUtil
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * ViewModel for the translations library screen: merges the local (downloaded)
 * translation books with the remote (available) ones and the running downloads.
 */
class TranslationsViewModel @JvmOverloads constructor(
    application: Application,
    private val languageCode: String?,
    private val savedState: SavedStateHandle,
    private val translationsRepository: RemoteTranslationBooks = TranslationsRepository(),
    private val translationsInteractor: TranslationsInteractor =
        TranslationsInteractorImp(application),
    private val translationDownloads: TranslationDownloads = TranslationDownloadJobs(application),
    private val isNetworkAvailable: () -> Boolean = { NetworkUtil.isNetworkAvailable(application) },
) : AndroidViewModel(application) {

    sealed interface TranslationsEvent {
        data object FetchFailed : TranslationsEvent
        data object DownloadFailed : TranslationsEvent
        data class Selected(val book: TranslationBook) : TranslationsEvent
    }

    data class TranslationsUiState(
        val loading: Boolean = true,
        val translations: List<DisplayableTranslation> = emptyList(),
        val query: String = "",
        val selectedBookId: String? = null
    ) {
        val visibleTranslations: List<DisplayableTranslation>
            get() = translations
                .filter { it.name.containsIgnoringCase(query) || it.author.containsIgnoringCase(query) }
                .sortedWith { a, b -> a.name.compareTo(b.name, ignoreCase = true) }

        fun isSelected(translation: DisplayableTranslation) =
            translation.downloadStatus == NetworkUtil.STATUS_DOWNLOADED && translation.id == selectedBookId
    }

    private val _uiState = MutableStateFlow(
        TranslationsUiState(
            query = savedState[KEY_QUERY] ?: "",
            selectedBookId = AppPreferencesManager.getQuranTranslationBook(application)
        )
    )
    val uiState: StateFlow<TranslationsUiState> = _uiState.asStateFlow()

    private val _events = Channel<TranslationsEvent>(Channel.BUFFERED)
    val events: Flow<TranslationsEvent> = _events.receiveAsFlow()

    // Latest remote (available) & local (downloaded) translation books
    private val remoteBooks = MutableStateFlow<List<TranslationBook>>(emptyList())
    private val localBooks = MutableStateFlow<List<TranslationBook>>(emptyList())

    init {
        observeLocalTranslationBooks()
        mergeListing()
        reportFailedDownloads()
        fetchTranslationBooks()
    }

    private fun observeLocalTranslationBooks() {
        viewModelScope.launch {
            translationsInteractor.getBooksForLanguage(languageCode)
                .collect { books -> localBooks.value = books }
        }
    }

    /** Downloaded books first, then remote ones not downloaded yet. */
    private fun mergeListing() {
        viewModelScope.launch {
            combine(remoteBooks, localBooks, translationDownloads.downloads, ::mergeBooks).collect { merged ->
                _uiState.update { it.copy(translations = merged) }
            }
        }
    }

    private fun reportFailedDownloads() {
        viewModelScope.launch {
            var running = emptySet<String>()
            translationDownloads.downloads.collect { downloads ->
                // Failures of earlier downloads stay in the list.
                if (downloads.any { it.failed && it.bookId in running }) _events.send(TranslationsEvent.DownloadFailed)
                running = downloads.filterNot { it.failed }.mapTo(mutableSetOf()) { it.bookId }
            }
        }
    }

    private fun fetchTranslationBooks() {
        viewModelScope.launch {
            try {
                translationsRepository.getTranslationsForLanguage(languageCode!!)
                    .collect { translations ->
                        remoteBooks.value = translations
                        _uiState.update { it.copy(loading = false) }
                        // Every language has books: without a connection Firestore answers with none, and again once online.
                        if (translations.isEmpty()) _events.send(TranslationsEvent.FetchFailed)
                    }
            } catch (e: Exception) {
                Timber.e(e, "Error fetching translations")
                _uiState.update { it.copy(loading = false) }
                _events.send(TranslationsEvent.FetchFailed)
            }
        }
    }

    fun onQueryChange(query: String) {
        savedState[KEY_QUERY] = query
        _uiState.update { it.copy(query = query) }
    }

    /** Re-reads the selection, which the reader or tafsir screen may have changed meanwhile. */
    fun refreshSelectedBook() {
        _uiState.update { it.copy(selectedBookId = AppPreferencesManager.getQuranTranslationBook(getApplication())) }
    }

    fun onTranslationClick(translation: DisplayableTranslation) {
        if (translation.downloadStatus != NetworkUtil.STATUS_DOWNLOADED) return
        val book = translation.translationBook
        val app = getApplication<Application>()
        AppPreferencesManager.persistQuranTranslationBook(app, book.id)
        AppPreferencesManager.persistBookDbName(app, book.databaseName)
        AppPreferencesManager.persistBookName(app, book.name)
        _uiState.update { it.copy(selectedBookId = book.id) }
        viewModelScope.launch { _events.send(TranslationsEvent.Selected(book)) }
    }

    fun onActionClick(translation: DisplayableTranslation) {
        when (translation.downloadStatus) {
            NetworkUtil.STATUS_NOT_DOWNLOADED -> download(translation.translationBook)
            NetworkUtil.STATUS_DOWNLOADING -> translationDownloads.cancel(translation.id)
        }
    }

    private fun download(book: TranslationBook) {
        if (isNetworkAvailable()) {
            translationDownloads.start(book)
        } else {
            viewModelScope.launch { _events.send(TranslationsEvent.DownloadFailed) }
        }
    }

    private fun mergeBooks(
        remote: List<TranslationBook>,
        local: List<TranslationBook>,
        downloads: List<TranslationDownload>
    ): List<DisplayableTranslation> =
        (local + remote).distinctBy { it.id }.map { book ->
            val download = downloads.find { it.bookId == book.id && !it.failed }
            DisplayableTranslation(
                if (download == null) book
                else book.copy(
                    downloadStatus = NetworkUtil.STATUS_DOWNLOADING,
                    downloadLevelPercentage = download.percent
                )
            )
        }

    companion object {
        private const val KEY_QUERY = "query"
    }
}
