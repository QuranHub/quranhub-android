package app.quranhub.feature.mushaf.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import app.quranhub.R
import app.quranhub.core.data.local.entity.AyaBookmark
import app.quranhub.core.data.local.entity.BookmarkType
import app.quranhub.feature.mushaf.interactor.BookmarksInteractor
import app.quranhub.feature.mushaf.interactor.BookmarksInteractorImp
import app.quranhub.feature.mushaf.model.DisplayableBookmark
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class BookmarksViewModel @JvmOverloads constructor(
    application: Application,
    private val savedState: SavedStateHandle,
    private val bookmarksInteractor: BookmarksInteractor = BookmarksInteractorImp(application)
) : AndroidViewModel(application) {

    sealed interface BookmarksEvent {
        data object ListNotEditable : BookmarksEvent
        data class ShowError(val message: String) : BookmarksEvent
    }

    data class BookmarksUiState(
        val loading: Boolean = true,
        val bookmarks: List<DisplayableBookmark> = emptyList(),
        val bookmarkTypes: List<BookmarkType> = emptyList(),
        val isEditMode: Boolean = false,
        val isListEditable: Boolean = false,
        val searchQuery: String = "",
        val filterType: Int = ALL_BOOKMARK_FILTER,
        val typeEdit: TypeEdit? = null,
    ) {
        /** Bookmarks whose aya text contains [searchQuery] and whose type is [filterType]. */
        val visibleBookmarks: List<DisplayableBookmark>
            get() = bookmarks.filter {
                it.ayaContent.orEmpty().contains(searchQuery, ignoreCase = true) &&
                    (filterType == ALL_BOOKMARK_FILTER || it.bookmarkType == filterType)
            }
    }

    /** The bookmark whose type dialog is open, preselected on [bookmarkType]. */
    data class TypeEdit(val bookmarkId: Int, val bookmarkType: Int)

    private val context: Application = application

    private val _uiState = MutableStateFlow(
        BookmarksUiState(
            searchQuery = savedState[KEY_QUERY] ?: "",
            filterType = savedState[KEY_FILTER_TYPE] ?: ALL_BOOKMARK_FILTER,
        )
    )
    val uiState: StateFlow<BookmarksUiState> = _uiState.asStateFlow()

    private val _bookmarksEvents = Channel<BookmarksEvent>(Channel.BUFFERED)
    val bookmarksEvents: Flow<BookmarksEvent> = _bookmarksEvents.receiveAsFlow()

    /** The in-flight reload, if any. Only the latest reload may publish its result. */
    private var reloadJob: Job? = null

    init {
        loadBookmarks()
    }

    private fun loadBookmarks() {
        reloadJob?.cancel()
        reloadJob = viewModelScope.launch {
            try {
                val ayaBookmarks = bookmarksInteractor.getBookmarks()
                val types = bookmarksInteractor.getBookmarkTypes()
                val displayableBookmarks = mapToDisplayableBookmarks(ayaBookmarks, types)
                _uiState.update {
                    it.copy(
                        loading = false,
                        bookmarks = displayableBookmarks,
                        bookmarkTypes = types,
                        isListEditable = displayableBookmarks.isNotEmpty(),
                        isEditMode = it.isEditMode && displayableBookmarks.isNotEmpty(),
                    )
                }
            } catch (e: CancellationException) {
                // A newer reload superseded this one: it owns the state and the error reporting now.
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(loading = false) }
                _bookmarksEvents.send(BookmarksEvent.ShowError(context.getString(R.string.data_failed)))
            }
        }
    }

    /**
     * Maps a List of AyaBookmark to a List of DisplayableBookmark, enriching each
     * bookmark with its hizb/quarter data (the former AsyncTask mapper, now
     * structured coroutines on viewModelScope).
     */
    private suspend fun mapToDisplayableBookmarks(
        ayaBookmarks: List<AyaBookmark>,
        types: List<BookmarkType>
    ): List<DisplayableBookmark> {
        val suraNames = context.resources.getStringArray(R.array.sura_name)
        return ayaBookmarks.map { ayaBookmark ->
            val hizbQuarterData = bookmarksInteractor.getHizbQuarterForAya(ayaBookmark.aya.id)
            DisplayableBookmark(
                bookmarkId = ayaBookmark.bookmarkId,
                bookmarkType = ayaBookmark.bookmarkTypeId,
                ayaContent = ayaBookmark.aya.pureText,
                ayaId = ayaBookmark.aya.id,
                suraAyaNumber = ayaBookmark.aya.suraAya,
                guz2Number = ayaBookmark.aya.juz,
                hizbNumber = hizbQuarterData?.hizb ?: 0,
                rub3Number = hizbQuarterData?.quarter ?: 0,
                suraName = suraNames.getOrNull(ayaBookmark.aya.sura - 1),
                pageNumber = ayaBookmark.aya.page,
                colorIndex = types.firstOrNull { it.typeId == ayaBookmark.bookmarkTypeId }?.colorIndex ?: 0
            )
        }
    }

    fun onSearchQueryChanged(query: String) {
        savedState[KEY_QUERY] = query
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun onEditClicked() {
        if (!_uiState.value.isListEditable) {
            viewModelScope.launch {
                _bookmarksEvents.send(BookmarksEvent.ListNotEditable)
            }
        } else {
            _uiState.update { it.copy(isEditMode = true) }
        }
    }

    fun onFilterClicked() {
        if (!_uiState.value.isListEditable) {
            viewModelScope.launch {
                _bookmarksEvents.send(BookmarksEvent.ListNotEditable)
            }
        }
    }

    fun onFinishEditClicked() {
        _uiState.update { it.copy(isEditMode = false) }
    }

    fun onFilterTypeSelected(filterType: Int) {
        savedState[KEY_FILTER_TYPE] = filterType
        _uiState.update { it.copy(filterType = filterType) }
    }

    fun onTypeClicked(bookmark: DisplayableBookmark) {
        if (_uiState.value.bookmarkTypes.isEmpty()) return
        _uiState.update { it.copy(typeEdit = TypeEdit(bookmark.bookmarkId, bookmark.bookmarkType)) }
    }

    fun onTypeDialogDismissed() {
        _uiState.update { it.copy(typeEdit = null) }
    }

    fun deleteBookmark(bookmarkId: Int) {
        viewModelScope.launch {
            try {
                bookmarksInteractor.deleteBookmark(bookmarkId)
                loadBookmarks()
            } catch (e: Exception) {
                _bookmarksEvents.send(BookmarksEvent.ShowError(context.getString(R.string.data_failed)))
            }
        }
    }

    fun changeBookmarkType(bookmarkId: Int, bookmarkTypeId: Int) {
        viewModelScope.launch {
            try {
                bookmarksInteractor.changeBookmarkType(bookmarkId, bookmarkTypeId)
                loadBookmarks()
            } catch (e: Exception) {
                _bookmarksEvents.send(BookmarksEvent.ShowError(context.getString(R.string.data_failed)))
            }
        }
    }

    companion object {
        const val ALL_BOOKMARK_FILTER = 0
        private const val KEY_QUERY = "query"
        private const val KEY_FILTER_TYPE = "filter_type"
    }
}
