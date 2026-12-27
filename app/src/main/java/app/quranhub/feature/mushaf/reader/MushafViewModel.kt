package app.quranhub.feature.mushaf.reader

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import app.quranhub.R
import app.quranhub.core.common.util.QuranPageZoom
import app.quranhub.core.data.Constants
import app.quranhub.core.data.local.entity.Aya
import app.quranhub.core.data.local.entity.TranslationBook
import app.quranhub.core.data.local.prefs.AppPreferencesManager
import app.quranhub.core.data.model.QuranPageInfo
import app.quranhub.core.data.model.SuraVersesNumber
import app.quranhub.feature.mushaf.audio.RepeatModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber

class MushafViewModel @JvmOverloads constructor(
    application: Application,
    private val savedStateHandle: SavedStateHandle,
    private val interactor: MushafInteractor = MushafInteractorImp(application),
) : AndroidViewModel(application) {

    sealed interface MushafEvent {
        data class OpenTafseerScreen(
            val suraName: String?,
            val sura: Int,
            val bookDbName: String,
            val bookName: String,
            val suraAya: Int,
        ) : MushafEvent
        data class StartRepeat(val repeat: RepeatModel) : MushafEvent
        data class ShowMessage(val message: String) : MushafEvent
        data class PageChanged(val page: Int) : MushafEvent
    }

    /** A first-run coach mark step, shown once; [seenKey] records that it was. */
    enum class ShowcaseStep(val seenKey: String) {
        SuraName(AppPreferencesManager.SHOWCASE_SURA_NAME),
        Page(AppPreferencesManager.SHOWCASE_AYA_LONG_CLICK),
    }

    /** The tafsir panel at the bottom of the reader; it peeks once [text] arrives. */
    data class TranslationPanel(
        val open: Boolean = false,
        val loading: Boolean = false,
        val text: String = "",
        val bookName: String = "",
        /** Whether the panel can step to the neighbouring ayas. */
        val canStep: Boolean = false,
    )

    data class AudioPopup(
        val open: Boolean = false,
        val playing: Boolean = false,
        /** The aya it plays, on [ayaPage]; both 0 until the first one. */
        val ayaId: Int = 0,
        val ayaPage: Int = 0,
        /** Whether that aya has a recording of the user. */
        val hasRecorder: Boolean = false,
        /** Whether the page and the highlight still have to go to that aya. */
        val readerBehind: Boolean = false,
    ) {
        /** Whether the audio plays on into the pages the reader turns to. */
        val followsPages: Boolean get() = open && playing
    }

    /** Where the pager should scroll to catch up with the reader's page. */
    data class PagerScroll(val page: Int, val animate: Boolean)

    data class MushafUiState(
        val page: Int,
        val animatePageChange: Boolean = false,
        /** False while the pager has yet to come to rest on [page]. */
        val pageSettled: Boolean = false,
        val portraitZoom: Float,
        val landscapeZoom: Float,
        val pageInfo: QuranPageInfo? = null,
        // 2D list including suras numbers in each page
        val pageSuras: ArrayList<ArrayList<Int>>? = null,
        val suraVersesNumbers: ArrayList<SuraVersesNumber>? = null,
        val nightMode: Boolean,
        val barsVisible: Boolean = true,
        /** The page the seekbar is dragged to, shown above it until a second after the drag ends. */
        val seekPage: Int? = null,
        val translation: TranslationPanel = TranslationPanel(),
        val audioPopup: AudioPopup = AudioPopup(),
        val showcase: ShowcaseStep? = null,
        val repeatForm: AyaRepeatForm? = null,
    ) {
        /** Each orientation has its own zoom, as a page that fills the screen's width is much larger in landscape. */
        fun zoom(landscape: Boolean): Float = if (landscape) landscapeZoom else portraitZoom

        /** Even pages lie on the left of the open mushaf. */
        val pageOnLeft: Boolean get() = page % 2 == 0

        val seekSuras: List<Int> get() = seekPage?.let { pageSuras?.getOrNull(it) }.orEmpty()
    }

    private val context: Application = application
    private val defaultBookName = application.getString(R.string.translation_muyassar)

    private val _uiState = MutableStateFlow(
        MushafUiState(
            page = savedStateHandle[KEY_PAGE] ?: savedStateHandle[ARG_INIT_PAGE] ?: 1,
            portraitZoom = AppPreferencesManager.getQuranPageZoomScaleSetting(application, landscape = false),
            landscapeZoom = AppPreferencesManager.getQuranPageZoomScaleSetting(application, landscape = true),
            nightMode = AppPreferencesManager.getNightModeSetting(application),
            translation = TranslationPanel(bookName = defaultBookName),
        )
    )
    val uiState: StateFlow<MushafUiState> = _uiState.asStateFlow()

    val recitationId: Int = AppPreferencesManager.getRecitationSetting(application)

    private val _events = Channel<MushafEvent>(Channel.BUFFERED)
    val events: Flow<MushafEvent> = _events.receiveAsFlow()

    init {
        addCloseable(interactor)
        onPageShown(_uiState.value.page)
        loadPageSuras()
        loadSuraNumofVerses()
    }

    private var seekHideJob: Job? = null
    private var translationBook: TranslationBook? = null
    private var translationAya: Aya? = null
    private var translationJob: Job? = null
    private var showcaseDone = false
    private var downloadingAyaId: Int? = null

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
        closeTranslation()
        _uiState.update { it.copy(page = page, animatePageChange = animate) }
        _events.trySend(MushafEvent.PageChanged(page))
        onPageShown(page)
    }

    private fun onPageShown(page: Int) {
        savedStateHandle[KEY_PAGE] = page
        AppPreferencesManager.persistLastReadPage(context, page)
        loadPageInfo(page)
    }

    fun zoomIn(landscape: Boolean) = setZoom(landscape, QuranPageZoom.zoomIn(_uiState.value.zoom(landscape)))

    fun zoomOut(landscape: Boolean) = setZoom(landscape, QuranPageZoom.zoomOut(_uiState.value.zoom(landscape)))

    private fun setZoom(landscape: Boolean, zoom: Float) {
        AppPreferencesManager.persistQuranPageZoomScaleSetting(context, landscape, zoom)
        _uiState.update { if (landscape) it.copy(landscapeZoom = zoom) else it.copy(portraitZoom = zoom) }
    }

    private fun loadPageInfo(page: Int) {
        viewModelScope.launch {
            try {
                val pageInfo = interactor.getPageInfo(page)
                if (pageInfo != null) {
                    _uiState.update { it.copy(pageInfo = pageInfo) }
                } else {
                    Timber.d("loadPageInfo: Page info not found")
                }
            } catch (e: Exception) {
                Timber.e(e, "loadPageInfo: ")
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
                Timber.e(e, "loadPageSuras error")
            }
        }
    }

    private fun loadSuraNumofVerses() {
        viewModelScope.launch {
            try {
                val suraVersesNumbers = interactor.getSuraNumofVerses()
                _uiState.update { it.copy(suraVersesNumbers = suraVersesNumbers) }
            } catch (e: Exception) {
                Timber.d("Failed loadSuraNumofVerses: ")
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

    fun showAudioPopup() {
        updateAudioPopup { it.copy(open = true) }
        _uiState.update { it.copy(barsVisible = false) }
    }

    fun setAudioPlaying(playing: Boolean) = updateAudioPopup { it.copy(playing = playing) }

    /** Says whether [ayaId] has a recording, if the audio popup is still on it. */
    fun setAudioHasRecorder(ayaId: Int, hasRecorder: Boolean) =
        updateAudioPopup { if (it.ayaId == ayaId) it.copy(hasRecorder = hasRecorder) else it }

    /** The audio stopped: the popup closes and forgets its aya's playback and recording. */
    fun stopAudio() = updateAudioPopup { AudioPopup() }

    private fun updateAudioPopup(update: (AudioPopup) -> AudioPopup) {
        _uiState.update { it.copy(audioPopup = update(it.audioPopup)) }
    }

    fun onTopBarPlaced() {
        if (!showcaseDone && _uiState.value.showcase == null) showNextShowcaseStep()
    }

    fun onShowcaseTapped() = showNextShowcaseStep()

    // A step is marked seen as it appears, so the next step is the first unseen one.
    private fun showNextShowcaseStep() {
        val next = ShowcaseStep.entries.firstOrNull { !AppPreferencesManager.isShowcaseStepSeen(context, it.seenKey) }
        if (next == null) showcaseDone = true else AppPreferencesManager.markShowcaseStepSeen(context, next.seenKey)
        _uiState.update { it.copy(showcase = next) }
    }

    /** The seekbar is dragged to [page]. */
    fun onSeek(page: Int) {
        seekHideJob?.cancel()
        _uiState.update { it.copy(seekPage = page) }
    }

    fun onSeekFinished() {
        val page = _uiState.value.seekPage ?: return
        goToPage(page, animate = false)
        seekHideJob = viewModelScope.launch {
            delay(SEEK_PAGE_SHOWN_MILLIS)
            _uiState.update { it.copy(seekPage = null) }
        }
    }

    /** Opens the tafsir panel on [aya], from the picked book or the aya's own default tafsir. */
    fun openTranslation(aya: Aya) = loadTranslation(aya) {
        val bookId = AppPreferencesManager.getQuranTranslationBook(context)
        if (translationBook?.id == bookId) return@loadTranslation
        translationBook = null
        translationBook = bookId?.let { interactor.getTafseerBook(it) }
        // The settings of a restored backup name a book that has to be downloaded again.
        if (translationBook == null) AppPreferencesManager.resetQuranTranslationBook(context)
    }

    /** Shows the tafsir of [aya], a neighbour of the panel's aya. */
    fun stepTranslation(aya: Aya) = loadTranslation(aya)

    /** Shows the panel's aya from [book]. */
    fun selectTranslationBook(book: TranslationBook) {
        translationAya?.let { aya -> loadTranslation(aya) { translationBook = book } }
    }

    fun closeTranslation() {
        translationJob?.cancel()
        updateTranslation { it.copy(open = false, loading = false) }
    }

    private fun loadTranslation(aya: Aya, pickBook: suspend () -> Unit = {}) {
        translationAya = aya
        translationJob?.cancel()
        updateTranslation { it.copy(loading = true) }
        translationJob = viewModelScope.launch {
            orNullOnError { pickBook() }
            val book = translationBook
            val hasDefault = AppPreferencesManager.getQuranTranslationLanguage(context) == Constants.Language.ARABIC_CODE
            updateTranslation {
                it.copy(
                    bookName = book?.name ?: if (hasDefault) defaultBookName else context.getString(R.string.choose_book),
                    canStep = book != null || hasDefault,
                )
            }
            val text = when {
                book != null -> orNullOnError { interactor.getAyaTafseer(book.databaseName, aya.id) }
                    ?: context.getString(R.string.data_failed)
                hasDefault -> aya.tafseer
                else -> context.getString(R.string.no_downloaded_books)
            }
            updateTranslation { it.copy(open = true, loading = false, text = text) }
        }
    }

    fun onTranslationMore() {
        val aya = translationAya ?: return
        val book = translationBook
        _events.trySend(
            MushafEvent.OpenTafseerScreen(
                suraName = context.resources.getStringArray(R.array.sura_name).getOrNull(aya.sura - 1),
                sura = aya.sura,
                bookDbName = book?.databaseName ?: DEFAULT_BOOK_DB_NAME,
                bookName = book?.name ?: defaultBookName,
                suraAya = aya.suraAya,
            )
        )
    }

    private fun updateTranslation(update: (TranslationPanel) -> TranslationPanel) {
        _uiState.update { it.copy(translation = update(it.translation)) }
    }

    /** Opens the repeat dialog from [aya], or from the first aya when none is selected. */
    fun openRepeat(aya: Aya?) {
        val counts = _uiState.value.suraVersesNumbers?.map { it.ayas } ?: return
        _uiState.update { it.copy(repeatForm = AyaRepeatForm.startingAt(counts, aya?.sura, aya?.suraAya)) }
    }

    fun editRepeat(edit: (AyaRepeatForm) -> AyaRepeatForm) {
        _uiState.update { state -> state.copy(repeatForm = state.repeatForm?.let(edit)) }
    }

    fun dismissRepeat() {
        _uiState.update { it.copy(repeatForm = null) }
    }

    fun confirmRepeat() {
        when (val result = _uiState.value.repeatForm?.validate() ?: return) {
            is AyaRepeatForm.Result.Invalid ->
                _events.trySend(MushafEvent.ShowMessage(context.getString(result.message)))
            is AyaRepeatForm.Result.Valid -> {
                dismissRepeat()
                _events.trySend(MushafEvent.StartRepeat(result.repeat))
            }
        }
    }

    fun onReaderCaughtUp() = updateAudioPopup { it.copy(readerBehind = false) }

    /** Points the audio popup at [aya] and looks up its recording. */
    fun setAudioAya(aya: Aya, readerBehind: Boolean = false) {
        updateAudioPopup {
            it.copy(ayaId = aya.id, ayaPage = aya.page, hasRecorder = false, readerBehind = readerBehind)
        }
        viewModelScope.launch {
            try {
                setAudioHasRecorder(aya.id, interactor.checkAyaHasRecorder(aya.id) != null)
            } catch (e: Exception) {
                Timber.e(e, "checkAyaHasRecorder: Error")
            }
        }
    }

    fun saveRecorderPath(ayaId: Int, recorderPath: String) {
        viewModelScope.launch {
            try {
                interactor.saveRecorderPath(ayaId, recorderPath)
            } catch (e: Exception) {
                Timber.e(e, "saveRecorderPath error")
            }
        }
    }

    fun deleteAyaVoiceRecorder(ayaId: Int) {
        viewModelScope.launch {
            try {
                interactor.deleteAyaVoiceRecorder(ayaId)
            } catch (e: Exception) {
                Timber.e(e, "deleteAyaVoiceRecorder error")
            }
        }
    }

    suspend fun getAya(ayaId: Int): Aya? = orNullOnError { interactor.getAya(ayaId) }

    private suspend fun <T> orNullOnError(read: suspend () -> T): T? = try {
        read()
    } catch (e: Exception) {
        // A read that was already running when its load was cancelled can still fail with its own error.
        currentCoroutineContext().ensureActive()
        Timber.e(e, "Reading the reader's data failed")
        null
    }

    /** Remembers [ayaId] to play once the audio download started for it finishes. */
    fun onAudioDownloadStarted(ayaId: Int?) {
        downloadingAyaId = ayaId
    }

    fun takeDownloadedAya(): Int? = downloadingAyaId.also { downloadingAyaId = null }

    /** True only the first time, so a recreated reader doesn't reapply its opening aya. */
    fun takeOpeningAya(): Boolean {
        if (savedStateHandle[KEY_OPENING_AYA_TAKEN] ?: false) return false
        savedStateHandle[KEY_OPENING_AYA_TAKEN] = true
        return true
    }

    companion object {
        private const val KEY_PAGE = "page"
        private const val SEEK_PAGE_SHOWN_MILLIS = 1000L
        private const val DEFAULT_BOOK_DB_NAME = "default"
        private const val KEY_OPENING_AYA_TAKEN = "opening_aya_taken"

        /** The saved-state argument holding the page the reader opens on. */
        const val ARG_INIT_PAGE = "ARG_INIT_PAGE"
    }
}
