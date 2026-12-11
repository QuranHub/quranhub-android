package app.quranhub.feature.mushaf.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import app.quranhub.R
import app.quranhub.core.data.local.entity.Aya
import app.quranhub.core.data.local.entity.AyaBookmark
import app.quranhub.core.data.local.entity.BookmarkType
import app.quranhub.core.data.local.entity.Note
import app.quranhub.feature.mushaf.audio_manager.AyaStep
import app.quranhub.feature.mushaf.interactor.QuranPageInteractor
import app.quranhub.feature.mushaf.interactor.QuranPageInteractorImp
import app.quranhub.core.data.model.BookmarkModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.abs

/** The aya at [index] of [page]'s ayas. */
data class AyaSelection(val page: Int, val index: Int)

/**
 * The reader pages' ayas, the selected aya, and its bookmark and note. One instance serves every
 * page of the reader; a page shows a highlight only when it holds the [AyaSelection].
 */
class QuranPageViewModel @JvmOverloads constructor(
    application: Application,
    private val quranPageInteractor: QuranPageInteractor = QuranPageInteractorImp(application),
    private val savedStateHandle: SavedStateHandle = SavedStateHandle(),
) : AndroidViewModel(application) {

    sealed interface QuranPageEvent {
        data object ShowBookmarkTypePicker : QuranPageEvent
        data object BookmarkRemoved : QuranPageEvent
        data class ShowMessage(val message: String) : QuranPageEvent
        data class PlayAya(val aya: Aya) : QuranPageEvent
    }

    data class QuranPageUiState(
        val pageAyas: Map<Int, List<Aya>> = emptyMap(),
        val selection: AyaSelection? = null,
        val saving: Boolean = false,
        val selectedAyaBookmarkType: BookmarkModel? = null,
        val selectedAyaNote: Note? = null,
        val bookmarkTypes: List<BookmarkType> = emptyList(),
    ) {
        val selectedAya: Aya?
            get() = selection?.let { pageAyas[it.page]?.getOrNull(it.index) }
    }

    private sealed interface Pending {
        val page: Int

        data class FirstAya(override val page: Int) : Pending
        data class RepeatStart(override val page: Int, val sura: Int, val suraAya: Int) : Pending
        data class Highlight(override val page: Int, val ayaId: Int) : Pending
    }

    private val context: Application = application

    private val _uiState = MutableStateFlow(QuranPageUiState(selection = savedSelection()))
    val uiState: StateFlow<QuranPageUiState> = _uiState.asStateFlow()

    private val _events = Channel<QuranPageEvent>(Channel.BUFFERED)
    val events: Flow<QuranPageEvent> = _events.receiveAsFlow()

    private val loadingPages = mutableSetOf<Int>()
    private var pending: Pending? = null

    /** Whether the service already holds the selected aya's audio, so play can resume it. */
    var audioPrepared = false

    fun loadPage(page: Int) {
        if (page in _uiState.value.pageAyas || !loadingPages.add(page)) return
        viewModelScope.launch {
            try {
                val ayas = quranPageInteractor.getPageAyas(page)
                _uiState.update { state ->
                    val kept = state.pageAyas.filterKeys {
                        abs(it - page) <= KEPT_PAGE_DISTANCE || it == state.selection?.page
                    }
                    state.copy(pageAyas = kept + (page to ayas))
                }
                resolvePending()
            } catch (e: Exception) {
                Log.e(TAG, "loadPage error", e)
                _events.send(QuranPageEvent.ShowMessage(context.getString(R.string.page_info_failed)))
            } finally {
                loadingPages.remove(page)
            }
        }
    }

    fun onPageChanged(page: Int) {
        audioPrepared = false
        loadPage(page)
    }

    fun selectedAyaOn(page: Int): Aya? =
        _uiState.value.selectedAya?.takeIf { _uiState.value.selection?.page == page }

    /** A long press hit the aya at [index] of [page], or no aya when [index] is null. */
    fun onLongPress(page: Int, index: Int?) {
        if (_uiState.value.pageAyas[page].isNullOrEmpty()) {
            _events.trySend(QuranPageEvent.ShowMessage(context.getString(R.string.select_aya_fail)))
            return
        }
        audioPrepared = false
        if (index == null) {
            setSelection(null)
            return
        }
        setSelection(AyaSelection(page, index))
        _uiState.update { it.copy(selectedAyaBookmarkType = null, selectedAyaNote = null) }
        selectedAyaOn(page)?.let { loadAyaState(it.id) }
    }

    /** Moves the selection to the neighbouring aya on [page]; null when it is at the page edge. */
    fun stepWithinPage(page: Int, forward: Boolean): Aya? {
        val step = peekStep(page, forward) as? AyaStep.ToAya ?: return null
        setSelection(AyaSelection(page, step.index))
        return selectedAyaOn(page)
    }

    fun peekStep(page: Int, forward: Boolean): AyaStep {
        val index = _uiState.value.selection?.takeIf { it.page == page }?.index ?: return AyaStep.None
        val count = _uiState.value.pageAyas[page]?.size ?: 0
        return AyaStep.of(page, index, count, forward)
    }

    /** Follows the audio to the neighbouring aya, playing the first aya of a page it turns to. */
    fun stepAudio(page: Int, forward: Boolean): AyaStep {
        val step = peekStep(page, forward)
        when (step) {
            is AyaStep.ToAya -> setSelection(AyaSelection(page, step.index))
            is AyaStep.ToPage -> playFirstAyaOn(step.page)
            AyaStep.None -> Unit
        }
        return step
    }

    fun playFirstAyaOn(page: Int) = setPending(Pending.FirstAya(page))

    fun playRepeatStartOn(page: Int, sura: Int, suraAya: Int) =
        setPending(Pending.RepeatStart(page, sura, suraAya))

    fun highlightAyaOn(page: Int, ayaId: Int) = setPending(Pending.Highlight(page, ayaId))

    private fun setPending(request: Pending) {
        pending = request
        loadPage(request.page)
        resolvePending()
    }

    private fun resolvePending() {
        val request = pending ?: return
        val ayas = _uiState.value.pageAyas[request.page] ?: return
        pending = null
        if (ayas.isEmpty()) return
        val index = when (request) {
            is Pending.FirstAya -> 0
            is Pending.RepeatStart ->
                ayas.indexOfFirst { it.sura == request.sura && it.suraAya == request.suraAya }
                    .takeIf { it >= 0 }
                    ?: (request.suraAya - ayas[0].suraAya).coerceIn(ayas.indices)
            is Pending.Highlight -> ayas.indexOfFirst { it.id == request.ayaId }.takeIf { it >= 0 } ?: return
        }
        setSelection(AyaSelection(request.page, index))
        if (request !is Pending.Highlight) _events.trySend(QuranPageEvent.PlayAya(ayas[index]))
    }

    private fun setSelection(selection: AyaSelection?) {
        savedStateHandle[KEY_SELECTION_PAGE] = selection?.page
        savedStateHandle[KEY_SELECTION_INDEX] = selection?.index
        _uiState.update { it.copy(selection = selection) }
    }

    private fun savedSelection(): AyaSelection? {
        val page = savedStateHandle.get<Int>(KEY_SELECTION_PAGE) ?: return null
        val index = savedStateHandle.get<Int>(KEY_SELECTION_INDEX) ?: return null
        return AyaSelection(page, index)
    }

    /**
     * Loads the bookmark type and note of an aya into the UI state; resets the
     * previous values first so a new selection never shows stale state.
     */
    private fun loadAyaState(ayaId: Int) {
        viewModelScope.launch {
            try {
                val bookmarkType = quranPageInteractor.getBookmarkType(ayaId)
                val note = quranPageInteractor.checkAyaNote(ayaId)
                _uiState.update {
                    it.copy(selectedAyaBookmarkType = bookmarkType, selectedAyaNote = note)
                }
            } catch (e: Exception) {
                Log.e(TAG, "loadAyaState error", e)
            }
        }
    }

    fun insertAyaBookmark(bookmarkTypeId: Int) {
        val aya = _uiState.value.selectedAya ?: return
        viewModelScope.launch {
            setSaving(true)
            try {
                quranPageInteractor.insertAyaBookmark(AyaBookmark(aya.id, bookmarkTypeId, aya))
                _events.send(
                    QuranPageEvent.ShowMessage(
                        context.getString(R.string.success_insert_bookmark)
                    )
                )
            } catch (e: Exception) {
                Log.e(TAG, "insertAyaBookmark error", e)
                _events.send(
                    QuranPageEvent.ShowMessage(
                        context.getString(R.string.insert_bookmark_failed)
                    )
                )
            } finally {
                setSaving(false)
            }
        }
    }

    fun addCustomBookmark(bookmarkTypeName: String, colorIndex: Int) {
        val aya = _uiState.value.selectedAya ?: return
        viewModelScope.launch {
            setSaving(true)
            try {
                val typeId = _uiState.value.bookmarkTypes.size + 1
                quranPageInteractor.insertCustomBookmark(
                    aya, BookmarkType(typeId, bookmarkTypeName, colorIndex)
                )
                _events.send(
                    QuranPageEvent.ShowMessage(
                        context.getString(R.string.success_insert_bookmark)
                    )
                )
            } catch (e: Exception) {
                Log.e(TAG, "addCustomBookmark error", e)
                _events.send(
                    QuranPageEvent.ShowMessage(
                        context.getString(R.string.insert_bookmark_failed)
                    )
                )
            } finally {
                setSaving(false)
            }
        }
    }

    fun loadBookmarkTypes() {
        viewModelScope.launch {
            try {
                val types = quranPageInteractor.getBookmarkTypes()
                _uiState.update { it.copy(bookmarkTypes = types) }
                _events.send(QuranPageEvent.ShowBookmarkTypePicker)
            } catch (e: Exception) {
                Log.e(TAG, "loadBookmarkTypes error", e)
            }
        }
    }

    fun removeBookmark() {
        val aya = _uiState.value.selectedAya ?: return
        viewModelScope.launch {
            setSaving(true)
            try {
                quranPageInteractor.removeBookmark(aya.id)
                _events.send(QuranPageEvent.BookmarkRemoved)
            } catch (e: Exception) {
                Log.e(TAG, "removeBookmark error", e)
                _events.send(
                    QuranPageEvent.ShowMessage(
                        context.getString(R.string.bookmark_failed_removed)
                    )
                )
            } finally {
                setSaving(false)
            }
        }
    }

    fun saveNote(note: Note) {
        viewModelScope.launch {
            setSaving(true)
            try {
                quranPageInteractor.addNote(note)
            } catch (e: Exception) {
                Log.e(TAG, "saveNote error", e)
            } finally {
                setSaving(false)
            }
        }
    }

    private fun setSaving(saving: Boolean) {
        _uiState.update { it.copy(saving = saving) }
    }

    companion object {
        private val TAG = QuranPageViewModel::class.java.simpleName
        private const val KEPT_PAGE_DISTANCE = 2
        private const val KEY_SELECTION_PAGE = "selection_page"
        private const val KEY_SELECTION_INDEX = "selection_index"
    }
}
