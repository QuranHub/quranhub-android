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
        data object BookmarkRemoved : QuranPageEvent
        data class ShowMessage(val message: String) : QuranPageEvent
        data class PlayAya(val aya: Aya) : QuranPageEvent
        data object NotificationAudioPlaying : QuranPageEvent
    }

    data class QuranPageUiState(
        val pageAyas: Map<Int, List<Aya>> = emptyMap(),
        val selection: AyaSelection? = null,
        val saving: Boolean = false,
        /** Whether the service already holds the selected aya's audio, so play can resume it. */
        val audioPrepared: Boolean = false,
        val selectedAyaBookmarkType: BookmarkModel? = null,
        val selectedAyaNote: Note? = null,
        val bookmarkTypes: List<BookmarkType> = emptyList(),
        /** Window y of the open aya actions menu's top, or null when it is closed. */
        val actionsMenuY: Int? = null,
        val bookmarkPicker: BookmarkPicker? = null,
    ) {
        val selectedAya: Aya?
            get() = selection?.let { pageAyas[it.page]?.getOrNull(it.index) }

        /** The page showing progress while the selected aya's bookmark or note is saved. */
        val busyPage: Int?
            get() = selection?.page?.takeIf { saving }
    }

    /**
     * The add-bookmark dialog: a picked [selectedType] (ids count from one in list order) or, when
     * [custom], a new type named [customTitle] in the bookmark colour at [colorIndex].
     */
    data class BookmarkPicker(
        val selectedType: Int = 1,
        val custom: Boolean = false,
        /** Whether the custom type's fields show; they stay once shown, even after picking a type. */
        val customShown: Boolean = false,
        val customTitle: String = "",
        val colorIndex: Int = 0,
    )

    private sealed interface Pending {
        val page: Int

        data class FirstAya(override val page: Int) : Pending
        data class RepeatStart(override val page: Int, val sura: Int, val suraAya: Int) : Pending
        data class Highlight(override val page: Int, val ayaId: Int, val audioPlaying: Boolean) : Pending
    }

    private val context: Application = application

    private val _uiState = MutableStateFlow(QuranPageUiState(selection = savedSelection()))
    val uiState: StateFlow<QuranPageUiState> = _uiState.asStateFlow()

    private val _events = Channel<QuranPageEvent>(Channel.BUFFERED)
    val events: Flow<QuranPageEvent> = _events.receiveAsFlow()

    private val loadingPages = mutableSetOf<Int>()
    private val loadedImages = mutableSetOf<Int>()
    private var pending: Pending? = null
    private var readerPage = 0
    private var readerPageSettled = false

    /** The reader shows [page]; [settled] once the pager came to rest on it. */
    fun onReaderPage(page: Int, settled: Boolean) {
        readerPage = page
        readerPageSettled = settled
        resolvePending()
    }

    fun onPageImageLoaded(page: Int, loaded: Boolean) {
        if (loaded) loadedImages += page else loadedImages -= page
        resolvePending()
    }

    fun loadPage(page: Int) {
        if (page in _uiState.value.pageAyas || !loadingPages.add(page)) return
        viewModelScope.launch {
            try {
                val ayas = quranPageInteractor.getPageAyas(page)
                _uiState.update { state ->
                    val kept = state.pageAyas.filterKeys {
                        abs(it - readerPage) <= KEPT_PAGE_DISTANCE || it == state.selection?.page ||
                            it == pending?.page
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

    /** The reader turned to [page]; [audioPlaying] when the audio popup is open and playing. */
    fun onPageChanged(page: Int, audioPlaying: Boolean) {
        setAudioPrepared(false)
        if (pending?.page != page) pending = null
        loadPage(page)
        if (audioPlaying) playFirstAyaOn(page)
    }

    fun setAudioPrepared(prepared: Boolean) {
        _uiState.update { it.copy(audioPrepared = prepared) }
    }

    fun selectedAyaOn(page: Int): Aya? =
        _uiState.value.selectedAya?.takeIf { _uiState.value.selection?.page == page }

    /**
     * A long press hit the aya at [index] of [page], or no aya when [index] is null; a hit opens
     * the aya actions menu at window y [menuY].
     */
    fun onLongPress(page: Int, index: Int?, menuY: Int) {
        if (_uiState.value.pageAyas[page].isNullOrEmpty()) {
            _events.trySend(QuranPageEvent.ShowMessage(context.getString(R.string.select_aya_fail)))
            return
        }
        setAudioPrepared(false)
        if (index == null) {
            setSelection(null)
            return
        }
        setSelection(AyaSelection(page, index))
        _uiState.update { it.copy(selectedAyaBookmarkType = null, selectedAyaNote = null) }
        val aya = selectedAyaOn(page) ?: return
        _uiState.update { it.copy(actionsMenuY = menuY) }
        loadAyaState(aya.id)
    }

    fun dismissActionsMenu() {
        _uiState.update { it.copy(actionsMenuY = null) }
    }

    /** The actions menu's bookmark action removes the selected aya's bookmark, or picks one to add. */
    fun onBookmarkAction() {
        dismissActionsMenu()
        if (_uiState.value.selectedAyaBookmarkType != null) removeBookmark() else loadBookmarkTypes()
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

    /** The user skips the audio to the neighbouring aya, playing the first aya of a page it turns to. */
    fun skipAudio(page: Int, forward: Boolean): AyaStep {
        val step = peekStep(page, forward)
        if (step is AyaStep.ToPage) playFirstAyaOn(step.page)
        return step
    }

    fun playFirstAyaOn(page: Int) = setPending(Pending.FirstAya(page))

    fun playRepeatStartOn(page: Int, sura: Int, suraAya: Int) =
        setPending(Pending.RepeatStart(page, sura, suraAya))

    fun highlightAyaOn(page: Int, ayaId: Int) = setPending(Pending.Highlight(page, ayaId, audioPlaying = false))

    /** Highlights the aya the audio notification plays, reporting whether its audio is playing. */
    fun showNotificationAya(page: Int, ayaId: Int, audioPlaying: Boolean) =
        setPending(Pending.Highlight(page, ayaId, audioPlaying))

    private fun setPending(request: Pending) {
        pending = request
        loadPage(request.page)
        resolvePending()
    }

    // Audio waits for the page to settle with its image, so it neither starts mid-turn nor on a failed page.
    private fun resolvePending() {
        val request = pending ?: return
        if (request.page != readerPage || !readerPageSettled) return
        if (request !is Pending.Highlight && request.page !in loadedImages) return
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
        when {
            request !is Pending.Highlight -> _events.trySend(QuranPageEvent.PlayAya(ayas[index]))
            request.audioPlaying -> _events.trySend(QuranPageEvent.NotificationAudioPlaying)
        }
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
                _uiState.update { it.copy(bookmarkTypes = types, bookmarkPicker = BookmarkPicker()) }
            } catch (e: Exception) {
                Log.e(TAG, "loadBookmarkTypes error", e)
            }
        }
    }

    fun selectBookmarkType(type: Int) = updateBookmarkPicker { it.copy(selectedType = type, custom = false) }

    fun chooseCustomBookmark() = updateBookmarkPicker { it.copy(custom = true, customShown = true) }

    fun onCustomBookmarkTitleChange(title: String) = updateBookmarkPicker { it.copy(customTitle = title) }

    fun selectCustomBookmarkColor(colorIndex: Int) = updateBookmarkPicker { it.copy(colorIndex = colorIndex) }

    fun dismissBookmarkPicker() {
        _uiState.update { it.copy(bookmarkPicker = null) }
    }

    /** Adds the picked bookmark; a custom one needs a title. */
    fun confirmBookmark() {
        val picker = _uiState.value.bookmarkPicker ?: return
        when {
            !picker.custom -> insertAyaBookmark(picker.selectedType)
            picker.customTitle.isEmpty() -> {
                _events.trySend(QuranPageEvent.ShowMessage(context.getString(R.string.enter_bookmark_title)))
                return
            }
            else -> addCustomBookmark(picker.customTitle, picker.colorIndex)
        }
        dismissBookmarkPicker()
    }

    private fun updateBookmarkPicker(update: (BookmarkPicker) -> BookmarkPicker) {
        _uiState.update { state -> state.copy(bookmarkPicker = state.bookmarkPicker?.let(update)) }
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
