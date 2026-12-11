package app.quranhub.feature.mushaf.viewmodel

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import app.quranhub.R
import app.quranhub.core.common.util.QuranPageZoom
import app.quranhub.core.data.Constants
import app.quranhub.core.data.local.entity.Aya
import app.quranhub.core.data.local.entity.TranslationBook
import app.quranhub.core.data.local.prefs.AppPreferencesManager
import app.quranhub.feature.mushaf.audio_manager.SharedRepeatModel
import app.quranhub.feature.mushaf.interactor.Mus7fInteractor
import app.quranhub.feature.mushaf.interactor.Mus7fInteractorImp
import app.quranhub.feature.mushaf.model.AyaRepeatForm
import app.quranhub.feature.mushaf.model.RepeatModel
import app.quranhub.core.data.model.QuranPageInfo
import app.quranhub.core.data.model.SuraVersesNumber
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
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

    // SavedStateViewModelFactory needs this exact signature, or a VM made by it starts on page 1.
    constructor(application: Application, savedStateHandle: SavedStateHandle) :
        this(application, Mus7fInteractorImp(application), savedStateHandle)

    sealed interface MushafEvent {
        data class OpenTafseerScreen(
            val suraName: String?,
            val sura: Int,
            val bookDbName: String,
            val bookName: String,
            val suraAya: Int,
        ) : MushafEvent
        /** A repeat group's first aya was found on [page]. */
        data class RepeatStartLoaded(val page: Int) : MushafEvent
        data class NotificationAyaLoaded(val aya: Aya) : MushafEvent
        data class ShowMessage(val message: String) : MushafEvent
        data class PageChanged(val page: Int) : MushafEvent
    }

    /** A first-run coach mark step, shown once; [seenKey] is its FancyShowCaseView `showOnce` id, so past viewers skip it. */
    enum class ShowcaseStep(val seenKey: String) {
        SuraName("sura_name_showcase"),
        Page("aya_longclick_showcase"),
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
        val hasRecorder: Boolean = false,
    ) {
        /** Whether the audio plays on into the pages the reader turns to. */
        val followsPages: Boolean get() = open && playing
    }

    /** Where a repeat group starts: [suraAya] of [sura], on [page] once that is known (else 0). */
    data class RepeatStart(val page: Int, val sura: Int, val suraAya: Int)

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
        /** The page the seekbar is dragged to, shown above it until a second after the drag ends. */
        val seekPage: Int? = null,
        val translation: TranslationPanel = TranslationPanel(),
        val audioPopup: AudioPopup = AudioPopup(),
        val showcase: ShowcaseStep? = null,
        val repeatForm: AyaRepeatForm? = null,
    ) {
        val canZoomIn: Boolean get() = QuranPageZoom.canZoomIn(zoom)

        val canZoomOut: Boolean get() = QuranPageZoom.canZoomOut(zoom)

        /** Even pages lie on the left of the open mushaf. */
        val pageOnLeft: Boolean get() = page % 2 == 0

        val seekSuras: List<Int> get() = seekPage?.let { pageSuras?.getOrNull(it) }.orEmpty()
    }

    private val context: Application = application
    private val showcaseSeen = application.getSharedPreferences(SHOWCASE_PREFS, Context.MODE_PRIVATE)
    private val defaultBookName = application.getString(R.string.translation_muyassar)

    private val _uiState = MutableStateFlow(
        MushafUiState(
            page = savedStateHandle[KEY_PAGE] ?: savedStateHandle[ARG_INIT_PAGE] ?: 1,
            zoom = AppPreferencesManager.getQuranPageZoomScaleSetting(application),
            nightMode = AppPreferencesManager.getNightModeSetting(application),
            translation = TranslationPanel(bookName = defaultBookName),
            audioPopup = AudioPopup(
                open = savedStateHandle[KEY_AUDIO_POPUP_OPEN] ?: false,
                playing = savedStateHandle[KEY_AUDIO_PLAYING] ?: false,
                hasRecorder = savedStateHandle[KEY_AUDIO_HAS_RECORDER] ?: false,
            ),
        )
    )
    val uiState: StateFlow<MushafUiState> = _uiState.asStateFlow()

    val recitationId: Int = AppPreferencesManager.getRecitationSetting(application)

    private val _events = Channel<MushafEvent>(Channel.BUFFERED)
    val events: Flow<MushafEvent> = _events.receiveAsFlow()

    init {
        onPageShown(_uiState.value.page)
        loadPageSuras()
        loadSuraNumofVerses()
    }

    private var seekHideJob: Job? = null
    private var translationBook: TranslationBook? = null
    private var translationAya: Aya? = null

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
        _uiState.update {
            it.copy(page = page, animatePageChange = animate, translation = it.translation.copy(open = false))
        }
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

    fun showAudioPopup() {
        updateAudioPopup { it.copy(open = true) }
        _uiState.update { it.copy(barsVisible = false) }
    }

    fun dismissAudioPopup() = updateAudioPopup { it.copy(open = false) }

    fun setAudioPlaying(playing: Boolean) = updateAudioPopup { it.copy(playing = playing) }

    fun setAudioHasRecorder(hasRecorder: Boolean) = updateAudioPopup { it.copy(hasRecorder = hasRecorder) }

    /** The audio stopped: the popup closes and forgets its aya's playback and recording. */
    fun stopAudio() = updateAudioPopup { AudioPopup() }

    private fun updateAudioPopup(update: (AudioPopup) -> AudioPopup) {
        val popup = update(_uiState.value.audioPopup)
        savedStateHandle[KEY_AUDIO_POPUP_OPEN] = popup.open
        savedStateHandle[KEY_AUDIO_PLAYING] = popup.playing
        savedStateHandle[KEY_AUDIO_HAS_RECORDER] = popup.hasRecorder
        _uiState.update { it.copy(audioPopup = popup) }
    }

    fun onTopBarPlaced() {
        if (_uiState.value.showcase == null) showNextShowcaseStep()
    }

    fun onShowcaseTapped() = showNextShowcaseStep()

    // A step is marked seen once shown, as FancyShowCaseView did, so the next step is the first unseen one.
    private fun showNextShowcaseStep() {
        val next = ShowcaseStep.entries.firstOrNull { !showcaseSeen.getBoolean(it.seenKey, false) }
        next?.let { showcaseSeen.edit { putBoolean(it.seenKey, true) } }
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
    fun openTranslation(aya: Aya) {
        translationAya = aya
        updateTranslation { it.copy(loading = true) }
        val bookId = AppPreferencesManager.getQuranTranslationBook(context)
        val language = AppPreferencesManager.getQuranTranslationLanguage(context)
        when {
            bookId == null && language == Constants.Language.ARABIC_CODE -> {
                showTafseer(aya.tafseer)
                updateTranslation { it.copy(canStep = true) }
            }
            translationBook != null -> getAyaTafseer(aya.id)
            bookId == null -> showNoBooks()
            else -> loadTafseerBook(bookId)
        }
    }

    /** Shows the tafsir of [aya], a neighbour of the panel's aya. */
    fun stepTranslation(aya: Aya) {
        translationAya = aya
        if (translationBook != null) getAyaTafseer(aya.id) else showTafseer(aya.tafseer)
    }

    fun closeTranslation() = updateTranslation { it.copy(open = false) }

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

    private fun showTafseer(text: String) = updateTranslation { it.copy(open = true, loading = false, text = text) }

    private fun showNoBooks() {
        showTafseer(context.getString(R.string.no_downloaded_books))
        updateTranslation { it.copy(bookName = context.getString(R.string.choose_book)) }
    }

    private fun onTranslationBookLoaded(book: TranslationBook) {
        translationBook = book
        updateTranslation { it.copy(bookName = book.name, canStep = true) }
        translationAya?.let { getAyaTafseer(it.id) }
    }

    private fun getAyaTafseer(ayaId: Int) {
        viewModelScope.launch {
            try {
                val tafseer = interactor.getAyaTafseer(ayaId)
                if (tafseer != null) {
                    showTafseer(tafseer)
                } else {
                    Log.d(TAG, "getAyaTafseer: Tafseer not found")
                }
            } catch (e: Exception) {
                Log.e(TAG, "getAyaTafseer: ", e)
                _events.send(MushafEvent.ShowMessage(context.getString(R.string.page_info_failed)))
            }
        }
    }

    private fun loadTafseerBook(currentTafsserId: String) {
        viewModelScope.launch {
            try {
                val book = interactor.getTafseerBook(currentTafsserId)
                if (book != null) {
                    interactor.initTranslationDB(book.databaseName)
                    onTranslationBookLoaded(book)
                } else {
                    showNoBooks()
                }
            } catch (e: Exception) {
                Log.e(TAG, "loadTafseerBook error", e)
                showNoBooks()
            }
        }
    }

    fun selectTranslationBook(book: TranslationBook) {
        interactor.initTranslationDB(book.databaseName)
        onTranslationBookLoaded(book)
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
                startRepeat(result.repeat)
            }
        }
    }

    private fun startRepeat(repeat: RepeatModel) {
        SharedRepeatModel.repeatModel = repeat
        SharedRepeatModel.isRepeatModelChanged = true
        setRepeatFrom(repeat.fromSura, repeat.fromAya)
        loadRepeatStartPage(repeat.fromAyaId)
    }

    private fun setRepeatFrom(sura: Int, suraAya: Int) {
        savedStateHandle[KEY_REPEAT_FROM_SURA] = sura
        savedStateHandle[KEY_REPEAT_FROM_AYA] = suraAya
    }

    /** Points the audio popup's recording button at [ayaId] and looks up its recording. */
    fun checkAyaRecorder(ayaId: Int) {
        savedStateHandle[KEY_RECORDER_AYA] = ayaId
        setAudioHasRecorder(false)
        viewModelScope.launch {
            try {
                if (interactor.checkAyaHasRecorder(ayaId) != null) {
                    setAudioHasRecorder(true)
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

    private fun loadRepeatStartPage(fromAyaId: Int) {
        viewModelScope.launch {
            try {
                val page = interactor.getFromAyaPage(fromAyaId)
                if (page != null) {
                    savedStateHandle[KEY_REPEAT_START_PAGE] = page
                    _events.send(MushafEvent.RepeatStartLoaded(page))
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

    /** The aya whose recording the audio popup checks. */
    val recorderAyaId: Int get() = savedStateHandle[KEY_RECORDER_AYA] ?: 0

    val repeatStart: RepeatStart
        get() = RepeatStart(
            page = savedStateHandle[KEY_REPEAT_START_PAGE] ?: 0,
            sura = savedStateHandle[KEY_REPEAT_FROM_SURA] ?: 0,
            suraAya = savedStateHandle[KEY_REPEAT_FROM_AYA] ?: 0,
        )

    /** Remembers [aya] to play once the audio download started for it finishes. */
    fun onAudioDownloadStarted(aya: Aya?) {
        savedStateHandle[KEY_DOWNLOAD_AYA] = aya?.let { intArrayOf(it.sura, it.suraAya, it.page) }
    }

    /** Repeats from the remembered aya while the audio popup is open, returning that aya's page. */
    fun onAudioDownloadFinished(): Int? {
        val (sura, suraAya, page) = savedStateHandle.get<IntArray>(KEY_DOWNLOAD_AYA) ?: return null
        if (!_uiState.value.audioPopup.open) return null
        setRepeatFrom(sura, suraAya)
        return page
    }

    /** True only the first time, so a recreated reader doesn't reapply its opening aya. */
    fun takeOpeningAya(): Boolean {
        if (savedStateHandle[KEY_OPENING_AYA_TAKEN] ?: false) return false
        savedStateHandle[KEY_OPENING_AYA_TAKEN] = true
        return true
    }

    companion object {
        private val TAG = MushafViewModel::class.java.simpleName
        private const val KEY_PAGE = "page"
        // FancyShowCaseView's preferences file, so users who saw its showcase don't see the coach mark.
        private const val SHOWCASE_PREFS = "PrefShowCaseView"
        private const val SEEK_PAGE_SHOWN_MILLIS = 1000L
        private const val KEY_AUDIO_POPUP_OPEN = "audio_popup_open"
        private const val KEY_AUDIO_PLAYING = "audio_playing"
        private const val KEY_AUDIO_HAS_RECORDER = "audio_has_recorder"
        private const val DEFAULT_BOOK_DB_NAME = "default"
        private const val KEY_RECORDER_AYA = "aya_id"
        private const val KEY_REPEAT_START_PAGE = "start_group_page"
        private const val KEY_REPEAT_FROM_AYA = "first_repeat_aya"
        private const val KEY_REPEAT_FROM_SURA = "from_sura_downloaded"
        private const val KEY_DOWNLOAD_AYA = "download_aya"
        private const val KEY_OPENING_AYA_TAKEN = "opening_aya_taken"

        /** The saved-state argument holding the page the reader opens on. */
        const val ARG_INIT_PAGE = "ARG_INIT_PAGE"
    }
}
