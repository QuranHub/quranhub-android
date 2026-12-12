package app.quranhub.feature.mushaf.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import app.quranhub.R
import app.quranhub.core.common.util.QuranPageZoom
import app.quranhub.core.data.Constants
import app.quranhub.core.data.local.entity.Aya
import app.quranhub.core.data.local.entity.TranslationBook
import app.quranhub.core.data.local.prefs.AppPreferencesManager
import app.quranhub.feature.mushaf.interactor.Mus7fInteractor
import app.quranhub.feature.mushaf.interactor.Mus7fInteractorImp
import app.quranhub.core.data.model.QuranPageInfo
import app.quranhub.core.data.model.SuraVersesNumber
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class MushafViewModel @JvmOverloads constructor(
    application: Application,
    private val interactor: Mus7fInteractor = Mus7fInteractorImp(application),
    private val savedStateHandle: SavedStateHandle = SavedStateHandle(),
) : AndroidViewModel(application) {

    // SavedStateViewModelFactory needs this exact signature, or the bar fragments' VM starts on page 1.
    constructor(application: Application, savedStateHandle: SavedStateHandle) :
        this(application, Mus7fInteractorImp(application), savedStateHandle)

    sealed interface MushafEvent {
        data class AyaTafseerLoaded(val tafseer: String) : MushafEvent
        data class TranslationBookLoaded(val book: TranslationBook) : MushafEvent
        data object NoTranslationBooks : MushafEvent
        data class AyaRecorderFound(val recorderPath: String) : MushafEvent
        data class FromAyaPageLoaded(val page: Int) : MushafEvent
        data class NotificationAyaLoaded(val aya: Aya) : MushafEvent
        data class ShowMessage(val message: String) : MushafEvent
        data class PageChanged(val page: Int) : MushafEvent
    }

    /** Where the pager should scroll to catch up with the reader's page. */
    data class PagerScroll(val page: Int, val animate: Boolean)

    data class MushafUiState(
        val page: Int,
        val animatePageChange: Boolean = false,
        /** False while the pager has yet to come to rest on [page]. */
        val pageSettled: Boolean = false,
        val zoom: Float,
        val pageInfo: QuranPageInfo? = null,
        // 2D list including suras numbers in each page
        val pageSuras: ArrayList<ArrayList<Int>>? = null,
        val suraVersesNumbers: ArrayList<SuraVersesNumber>? = null,
        val nightMode: Boolean,
        val barsVisible: Boolean = true,
    )

    private val context: Application = application

    private val _uiState = MutableStateFlow(
        MushafUiState(
            page = savedStateHandle[KEY_PAGE] ?: savedStateHandle[ARG_INIT_PAGE] ?: 1,
            zoom = AppPreferencesManager.getQuranPageZoomScaleSetting(application),
            nightMode = AppPreferencesManager.getNightModeSetting(application),
        )
    )
    val uiState: StateFlow<MushafUiState> = _uiState.asStateFlow()

    private val _events = Channel<MushafEvent>(Channel.BUFFERED)
    val events: Flow<MushafEvent> = _events.receiveAsFlow()

    init {
        onPageShown(_uiState.value.page)
        loadPageSuras()
        loadSuraNumofVerses()
    }

    // A page the pager must reach before its settled pages count as the reader's page again.
    private var pendingPage: Int? = null

    /** Moves the reader to [page], e.g. for audio, the seekbar or a notification. */
    fun goToPage(page: Int, animate: Boolean) {
        val target = page.coerceIn(1, Constants.Quran.NUM_OF_PAGES)
        if (target == _uiState.value.page) return
        pendingPage = target
        _uiState.update { it.copy(pageSettled = false) }
        changePage(target, animate)
    }

    /** A new pager starts on a page of its own, which may lag behind the reader's page. */
    fun onPagerAttached() {
        pendingPage = _uiState.value.page
        _uiState.update { it.copy(pageSettled = false) }
    }

    /** The user took over the pager, so wherever it settles next is the reader's page. */
    fun onPagerDragged() {
        pendingPage = null
    }

    /** The pager came to rest on [page]. */
    fun onPageSettled(page: Int) {
        val pending = pendingPage
        if (pending != null && page != pending) return
        pendingPage = null
        changePage(page, animate = false)
        _uiState.update { it.copy(pageSettled = true) }
    }

    /** The scroll that brings a pager showing [pagerPage] to the reader's page, or null when it is there. */
    fun pagerScroll(pagerPage: Int): PagerScroll? {
        val state = _uiState.value
        if (pagerPage == state.page) return null
        return PagerScroll(state.page, state.animatePageChange)
    }

    private fun changePage(page: Int, animate: Boolean) {
        if (page == _uiState.value.page) return
        _uiState.update { it.copy(page = page, animatePageChange = animate) }
        _events.trySend(MushafEvent.PageChanged(page))
        onPageShown(page)
    }

    private fun onPageShown(page: Int) {
        savedStateHandle[KEY_PAGE] = page
        AppPreferencesManager.persistLastReadPage(context, page)
        loadPageInfo(page)
    }

    fun zoomIn() = setZoom(QuranPageZoom.zoomIn(_uiState.value.zoom))

    fun zoomOut() = setZoom(QuranPageZoom.zoomOut(_uiState.value.zoom))

    private fun setZoom(zoom: Float) {
        AppPreferencesManager.persistQuranPageZoomScaleSetting(context, zoom)
        _uiState.update { it.copy(zoom = zoom) }
    }

    private fun loadPageInfo(page: Int) {
        viewModelScope.launch {
            try {
                val pageInfo = interactor.getPageInfo(page)
                if (pageInfo != null) {
                    _uiState.update { it.copy(pageInfo = pageInfo) }
                } else {
                    Log.d(TAG, "loadPageInfo: Page info not found")
                }
            } catch (e: Exception) {
                Log.e(TAG, "loadPageInfo: ", e)
                _events.send(MushafEvent.ShowMessage(context.getString(R.string.page_info_failed)))
            }
        }
    }

    private fun loadPageSuras() {
        viewModelScope.launch {
            try {
                val pageSuras = interactor.getPageSuras()
                _uiState.update { it.copy(pageSuras = pageSuras) }
            } catch (e: Exception) {
                Log.e(TAG, "loadPageSuras error", e)
            }
        }
    }

    private fun loadSuraNumofVerses() {
        viewModelScope.launch {
            try {
                val suraVersesNumbers = interactor.getSuraNumofVerses()
                _uiState.update { it.copy(suraVersesNumbers = suraVersesNumbers) }
            } catch (e: Exception) {
                Log.d(TAG, "Failed loadSuraNumofVerses: ")
            }
        }
    }

    fun toggleNightMode() {
        val newNightMode = !_uiState.value.nightMode
        AppPreferencesManager.persistNightModeSetting(context, newNightMode)
        _uiState.update { it.copy(nightMode = newNightMode) }
    }

    fun toggleBars() {
        _uiState.update { it.copy(barsVisible = !it.barsVisible) }
    }

    fun getAyaTafseer(ayaId: Int) {
        viewModelScope.launch {
            try {
                val tafseer = interactor.getAyaTafseer(ayaId)
                if (tafseer != null) {
                    _events.send(MushafEvent.AyaTafseerLoaded(tafseer))
                } else {
                    Log.d(TAG, "getAyaTafseer: Tafseer not found")
                }
            } catch (e: Exception) {
                Log.e(TAG, "getAyaTafseer: ", e)
                _events.send(MushafEvent.ShowMessage(context.getString(R.string.page_info_failed)))
            }
        }
    }

    fun loadTafseerBook(currentTafsserId: String) {
        viewModelScope.launch {
            try {
                val book = interactor.getTafseerBook(currentTafsserId)
                if (book != null) {
                    interactor.initTranslationDB(book.databaseName)
                    _events.send(MushafEvent.TranslationBookLoaded(book))
                } else {
                    _events.send(MushafEvent.NoTranslationBooks)
                }
            } catch (e: Exception) {
                Log.e(TAG, "loadTafseerBook error", e)
                _events.send(MushafEvent.NoTranslationBooks)
            }
        }
    }

    fun selectTranslationBook(book: TranslationBook) {
        interactor.initTranslationDB(book.databaseName)
        viewModelScope.launch {
            _events.send(MushafEvent.TranslationBookLoaded(book))
        }
    }

    fun checkAyaHasRecorder(id: Int) {
        viewModelScope.launch {
            try {
                val recorderPath = interactor.checkAyaHasRecorder(id)
                if (recorderPath != null) {
                    _events.send(MushafEvent.AyaRecorderFound(recorderPath))
                } else {
                    Log.d(TAG, "checkAyaHasRecorder: No recorder exist")
                }
            } catch (e: Exception) {
                Log.e(TAG, "checkAyaHasRecorder: Error", e)
            }
        }
    }

    fun saveRecorderPath(ayaId: Int, recorderPath: String) {
        viewModelScope.launch {
            try {
                interactor.saveRecorderPath(ayaId, recorderPath)
            } catch (e: Exception) {
                Log.e(TAG, "saveRecorderPath error", e)
            }
        }
    }

    fun deleteAyaVoiceRecorder(ayaId: Int) {
        viewModelScope.launch {
            try {
                interactor.deleteAyaVoiceRecorder(ayaId)
            } catch (e: Exception) {
                Log.e(TAG, "deleteAyaVoiceRecorder error", e)
            }
        }
    }

    fun getFromAyaPage(fromAya: Int) {
        viewModelScope.launch {
            try {
                val page = interactor.getFromAyaPage(fromAya)
                if (page != null) {
                    _events.send(MushafEvent.FromAyaPageLoaded(page))
                } else {
                    Log.d(TAG, "getFromAyaPage: Aya not found")
                }
            } catch (e: Exception) {
                Log.e(TAG, "getFromAyaPage error", e)
            }
        }
    }

    fun getNotificationAya(ayaId: Int) {
        viewModelScope.launch {
            try {
                val aya = interactor.getAya(ayaId)
                if (aya != null) {
                    _events.send(MushafEvent.NotificationAyaLoaded(aya))
                } else {
                    Log.d(TAG, "getNotificationAya: Aya not found")
                }
            } catch (e: Exception) {
                Log.e(TAG, "getNotificationAya error", e)
            }
        }
    }

    companion object {
        private val TAG = MushafViewModel::class.java.simpleName
        private const val KEY_PAGE = "page"

        /** The fragment argument holding the page the reader opens on. */
        const val ARG_INIT_PAGE = "ARG_INIT_PAGE"
    }
}
