package app.quranhub.feature.mushaf.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Parcelable
import android.util.Log
import android.view.View
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.repeatOnLifecycle
import app.quranhub.R
import app.quranhub.core.common.flowholder.AudioPlaybackState
import app.quranhub.core.common.flowholder.AudioPlaybackStateHolder
import app.quranhub.core.common.flowholder.DownloadFinishedHolder
import app.quranhub.core.common.util.ScreenUtils.isPortrait
import app.quranhub.core.data.local.entity.Aya
import app.quranhub.core.data.local.entity.Note
import app.quranhub.core.data.local.prefs.AppPreferencesManager
import app.quranhub.core.data.model.ReciterModel
import app.quranhub.core.data.model.SuraVersesNumber
import app.quranhub.core.data.util.SharedPrefsUtils.getBoolean
import app.quranhub.core.ui.dialogs.AudioDownloadAmountDialog
import app.quranhub.core.ui.dialogs.QuranRecitersDialog
import app.quranhub.core.ui.util.appViewModel
import app.quranhub.feature.mushaf.audio_manager.AyaAudioService
import app.quranhub.feature.mushaf.audio_manager.AyaStep
import app.quranhub.feature.mushaf.audio_manager.SharedRepeatModel
import app.quranhub.feature.mushaf.model.RepeatModel
import app.quranhub.feature.mushaf.util.IntentUtils
import app.quranhub.feature.mushaf.viewmodel.MushafViewModel
import app.quranhub.feature.mushaf.viewmodel.NoteEditorViewModel
import app.quranhub.feature.mushaf.viewmodel.QuranPageViewModel
import app.quranhub.feature.mushaf.viewmodel.VoiceRecorderViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.parcelize.Parcelize
import me.toptas.fancyshowcase.FancyShowCaseQueue
import me.toptas.fancyshowcase.FancyShowCaseView
import me.toptas.fancyshowcase.FocusShape

/** Where the reader leaves to. */
class ReaderNavigation(
    val onMenuClick: () -> Unit,
    val onSuraClick: () -> Unit,
    val onJuzClick: () -> Unit,
    val onSearchClick: () -> Unit,
    val onOpenTafseer: (suraName: String?, sura: Int, bookDbName: String?, bookName: String?, aya: Int) -> Unit,
)

/** A picker dialog the reader shows over its pages. */
sealed interface ReaderPicker : Parcelable {
    @Parcelize
    data object Translations : ReaderPicker

    /** [forDownload]: the reciter is picked to download a missing aya's audio. */
    @Parcelize
    data class Reciters(val forDownload: Boolean) : ReaderPicker

    @Parcelize
    data class DownloadAmount(val reciterId: String, val sura: Int?) : ReaderPicker
}

/**
 * The Quran reader. [initPage] opens a page, [initAyaId] highlights an aya on it, and
 * [fromNotification] opens the aya the audio service is playing instead.
 */
@Composable
fun MushafReaderDestination(
    initPage: Int?,
    initAyaId: Int?,
    fromNotification: Boolean,
    drawerOpen: Boolean,
    navigation: ReaderNavigation,
) {
    val activity = LocalActivity.current as ComponentActivity
    val view = LocalView.current
    val viewModel = appViewModel {
        val savedState = createSavedStateHandle()
        if (initPage != null) savedState[MushafViewModel.ARG_INIT_PAGE] = initPage
        MushafViewModel(it, savedState)
    }
    val pageViewModel = appViewModel { QuranPageViewModel(it, savedStateHandle = createSavedStateHandle()) }
    val recorderViewModel = appViewModel { VoiceRecorderViewModel(it) }
    val noteEditor = appViewModel { NoteEditorViewModel(it) }
    val picker = rememberSaveable { mutableStateOf<ReaderPicker?>(null) }
    val currentNavigation by rememberUpdatedState(navigation)
    val controller = remember(viewModel) {
        MushafReaderController(
            activity, view, viewModel, pageViewModel, recorderViewModel, noteEditor, picker,
        ) { currentNavigation }
    }
    var argumentsHandled by rememberSaveable { mutableStateOf(false) }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(controller) {
        controller.onStart(initAyaId, fromNotification, handleArguments = !argumentsHandled)
        argumentsHandled = true
        onDispose { controller.onStop() }
    }
    LaunchedEffect(controller, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) { controller.collectWhileStarted(this) }
    }
    LaunchedEffect(drawerOpen) {
        if (drawerOpen) viewModel.dismissAudioPopup()
    }

    // Per node, so an incoming reader composed before the outgoing one is disposed keeps it on.
    val keepScreenOn = remember { AppPreferencesManager.getScreenReadingBacklightSetting(activity) }
    if (keepScreenOn) Box(Modifier.keepScreenOn())
    MushafReaderRoute(
        viewModel = viewModel,
        pageViewModel = pageViewModel,
        recorderViewModel = recorderViewModel,
        recitationId = controller.recitationId,
        onAction = controller::onReaderAction,
        onAyaAction = controller::onAyaAction,
        onRecordingSaved = controller::onRecordingSaved,
        onRecordingRemoved = controller::onRecordingRemoved,
        onTopBarPlaced = viewModel::onTopBarPlaced,
    )
    NoteEditorRoute(noteEditor, controller::onNoteSaved, controller::onNoteEditorClosed)
    when (val open = picker.value) {
        ReaderPicker.Translations -> TranslationsDialog(
            languageCode = AppPreferencesManager.getQuranTranslationLanguage(activity),
            onTranslationSelected = {
                picker.value = null
                viewModel.selectTranslationBook(it)
            },
            onDismiss = { picker.value = null },
        )
        is ReaderPicker.Reciters -> QuranRecitersDialog(
            recitationId = controller.recitationId,
            onReciterSelected = { _, reciter ->
                picker.value = null
                controller.onReciterSelected(reciter, open.forDownload)
            },
            onDismiss = { picker.value = null },
        )
        is ReaderPicker.DownloadAmount -> AudioDownloadAmountDialog(
            recitationId = controller.recitationId,
            reciterId = open.reciterId,
            suraId = open.sura ?: 1,
            onDownloadStarted = {
                picker.value = null
                controller.onDownloadStarted()
            },
            onDismiss = { picker.value = null },
        )
        null -> Unit
    }
}

/**
 * The reader's audio and dialog wiring around its ViewModels: the audio service, playback and
 * download signals and the showcase. Lives as long as the reader's composition.
 */
private class MushafReaderController(
    private val activity: ComponentActivity,
    private val view: View,
    private val viewModel: MushafViewModel,
    private val pageViewModel: QuranPageViewModel,
    private val recorderViewModel: VoiceRecorderViewModel,
    private val noteEditor: NoteEditorViewModel,
    private val picker: MutableState<ReaderPicker?>,
    private val navigation: () -> ReaderNavigation,
) {
    val recitationId: Int = AppPreferencesManager.getRecitationSetting(activity)

    private val currentPage: Int get() = viewModel.uiState.value.page

    private var active = false
    private var initAyaId = -1
    private var suraVersesNumbers: ArrayList<SuraVersesNumber>? = null
    private var selectedAyaAudio: Aya? = null
    private var audioServiceIntent: Intent? = null

    fun onStart(initAyaId: Int?, fromNotification: Boolean, handleArguments: Boolean) {
        active = true
        viewModel.onReaderViewCreated()
        this.initAyaId = initAyaId ?: -1
        if (handleArguments && this.initAyaId != -1) {
            if (fromNotification) selectNotificationAya() else pageViewModel.highlightAyaOn(currentPage, this.initAyaId)
        }
    }

    fun onStop() {
        active = false
        // A recreated reader shows the popup again; leaving the reader closes it.
        if (!activity.isChangingConfigurations) {
            viewModel.dismissAudioPopup()
            onNoteEditorClosed()
        }
        viewModel.closeTranslation()
    }

    fun collectWhileStarted(scope: CoroutineScope) {
        scope.launch { DownloadFinishedHolder.finished.collect { onDownloadAudioFinished() } }
        scope.launch {
            var firstEmission = true
            AudioPlaybackStateHolder.state.collect { update ->
                // The holder replays its latest state on every (re)subscription; act only on
                // transitions arriving while started.
                if (firstEmission) firstEmission = false else onAudioStateChanged(update.state)
            }
        }
        scope.launch {
            viewModel.uiState.collect { state ->
                if (state.suraVersesNumbers != null) {
                    suraVersesNumbers = state.suraVersesNumbers
                    setAudioService()
                }
            }
        }
        scope.launch { viewModel.events.collect(::onMushafEvent) }
        scope.launch { pageViewModel.events.collect(::onPageEvent) }
    }

    private fun onMushafEvent(event: MushafViewModel.MushafEvent) {
        when (event) {
            is MushafViewModel.MushafEvent.OpenTafseerScreen ->
                navigation().onOpenTafseer(event.suraName, event.sura, event.bookDbName, event.bookName, event.suraAya)
            is MushafViewModel.MushafEvent.AyaRecorderFound -> viewModel.setAudioHasRecorder(true)
            is MushafViewModel.MushafEvent.FromAyaPageLoaded -> onGetAyaPage(event.page)
            is MushafViewModel.MushafEvent.NotificationAyaLoaded -> onGetCurrentAyaFromNotification(event.aya)
            is MushafViewModel.MushafEvent.ShowMessage -> toast(event.message, Toast.LENGTH_LONG)
            is MushafViewModel.MushafEvent.PageChanged ->
                pageViewModel.onPageChanged(event.page, audioPlaying = viewModel.uiState.value.audioPopup.followsPages)
            is MushafViewModel.MushafEvent.ShowShowcase -> setupShowcase(event.topBar)
            is MushafViewModel.MushafEvent.StartRepeat -> onAyasRepeat(event.repeat)
        }
    }

    private fun onPageEvent(event: QuranPageViewModel.QuranPageEvent) {
        when (event) {
            is QuranPageViewModel.QuranPageEvent.BookmarkRemoved ->
                toast(activity.getString(R.string.bookmark_removed), Toast.LENGTH_SHORT)
            is QuranPageViewModel.QuranPageEvent.ShowMessage -> toast(event.message, Toast.LENGTH_SHORT)
            is QuranPageViewModel.QuranPageEvent.PlayAya -> {
                checkAyaRecorderState(event.aya.id)
                playAyaAudio(event.aya.id)
            }
            is QuranPageViewModel.QuranPageEvent.NotificationAudioPlaying -> viewModel.setAudioPlaying(true)
        }
    }

    private fun toast(message: String, duration: Int) = Toast.makeText(activity, message, duration).show()

    private fun selectNotificationAya() {
        viewModel.getNotificationAya(initAyaId)
        openAyaAudioDialog()
        checkAyaRecorderState(initAyaId)
        if (getBoolean(activity, AyaAudioService.AUDIO_PLAYING, false)) viewModel.setAudioPlaying(true)
    }

    private fun setupShowcase(topBar: Rect) {
        if (!isPortrait(activity)) return // FancyShowCaseView works very badly in landscape
        val suraNameShowCaseView = FancyShowCaseView.Builder(activity)
            .focusRectAtPosition(
                topBar.center.x.toInt(), topBar.center.y.toInt(),
                topBar.width.toInt(), topBar.height.toInt()
            )
            .title(activity.getString(R.string.showcase_title_sura_index))
            .enableAutoTextPosition()
            .focusShape(FocusShape.ROUNDED_RECTANGLE)
            .roundRectRadius(90)
            .fitSystemWindows(true)
            .delay(300)
            .showOnce("sura_name_showcase")
            .build()
        val ayaShowCaseView = FancyShowCaseView.Builder(activity)
            .focusOn(view)
            .title(activity.getString(R.string.showcase_title_aya_longclick))
            .focusCircleRadiusFactor(0.4)
            .fitSystemWindows(true)
            .showOnce("aya_longclick_showcase")
            .build()
        FancyShowCaseQueue().add(suraNameShowCaseView).add(ayaShowCaseView).show()
    }

    fun onReaderAction(action: ReaderAction) {
        when (action) {
            ReaderAction.Menu -> {
                viewModel.dismissAudioPopup()
                navigation().onMenuClick()
            }
            ReaderAction.Sura -> navigation().onSuraClick()
            ReaderAction.Juz -> navigation().onJuzClick()
            ReaderAction.Search -> navigation().onSearchClick()
            ReaderAction.TranslationBook -> picker.value = ReaderPicker.Translations
            ReaderAction.TranslationPrevious -> stepTafseer(forward = false)
            ReaderAction.TranslationNext -> stepTafseer(forward = true)
            ReaderAction.AudioRepeat -> viewModel.openRepeat(pageViewModel.selectedAyaOn(currentPage))
            ReaderAction.AudioReciter -> picker.value = ReaderPicker.Reciters(forDownload = false)
            ReaderAction.AudioRecord -> onPressRecord()
            ReaderAction.AudioPrevious -> playNeighbourAyaAudio(forward = false)
            ReaderAction.AudioPlay -> checkPlayPauseState()
            ReaderAction.AudioNext -> playNeighbourAyaAudio(forward = true)
            ReaderAction.AudioStop -> onClickStop()
            ReaderAction.ZoomIn -> viewModel.zoomIn()
            ReaderAction.ZoomOut -> viewModel.zoomOut()
            ReaderAction.NightMode -> viewModel.toggleNightMode()
            is ReaderAction.Seek -> viewModel.onSeek(action.page)
            ReaderAction.SeekFinished -> viewModel.onSeekFinished()
            ReaderAction.CloseTranslation -> viewModel.closeTranslation()
            ReaderAction.TranslationMore -> viewModel.onTranslationMore()
        }
    }

    fun onAyaAction(action: AyaAction) {
        pageViewModel.dismissActionsMenu()
        when (action) {
            AyaAction.Share -> pageViewModel.selectedAyaOn(currentPage)?.let {
                activity.startActivity(IntentUtils.getShareIntent(it.text, activity))
            }
            AyaAction.Bookmark -> pageViewModel.onBookmarkAction()
            AyaAction.Listen -> onListenClick()
            AyaAction.Tafseer -> pageViewModel.selectedAyaOn(currentPage)?.let {
                viewModel.dismissAudioPopup()
                viewModel.openTranslation(it)
            }
            AyaAction.Note -> onNoteClick()
        }
    }

    private fun onListenClick() {
        openAyaAudioDialog()
        pageViewModel.selectedAyaOn(currentPage)?.let { checkAyaRecorderState(it.id) }
        pageViewModel.selectedAyaOn(currentPage)?.let { playAyaAudio(it.id) }
    }

    @SuppressLint("SourceLockedOrientationActivity")
    private fun onNoteClick() {
        val pageState = pageViewModel.uiState.value
        noteEditor.open(pageState.selectedAya?.id ?: return, pageState.selectedAyaNote)
        activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    }

    fun onNoteSaved(note: Note, edited: Boolean) {
        pageViewModel.saveNote(note)
        val message = if (edited) R.string.note_edited else R.string.note_added
        toast(activity.getString(message), Toast.LENGTH_LONG)
    }

    fun onNoteEditorClosed() {
        activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }

    private fun stepTafseer(forward: Boolean) {
        val selectedAya = pageViewModel.stepWithinPage(currentPage, forward) ?: return
        viewModel.stepTranslation(selectedAya)
    }

    private fun openAyaAudioDialog() {
        if (!active) return
        viewModel.closeTranslation()
        viewModel.showAudioPopup()
    }

    private fun checkAyaRecorderState(ayaId: Int) {
        viewModel.recorderAyaId = ayaId
        viewModel.checkAyaHasRecorder(ayaId)
        viewModel.setAudioHasRecorder(false)
    }

    private fun checkPlayPauseState() {
        // With no selected aya, play starts from the page's first aya.
        if (viewModel.uiState.value.audioPopup.playing) {
            togglePauseState(true)
        } else if (pageViewModel.selectedAyaOn(currentPage) == null) {
            pageViewModel.playFirstAyaOn(currentPage)
        } else {
            togglePlayState(true)
        }
    }

    private fun playNeighbourAyaAudio(forward: Boolean) {
        val currentAya = pageViewModel.selectedAyaOn(currentPage) ?: return
        when (val step = pageViewModel.skipAudio(currentPage, forward)) {
            is AyaStep.ToAya -> {
                val intent = audioServiceIntent ?: return
                intent.action = if (forward) AyaAudioService.ACTION_NEXT else AyaAudioService.ACTION_PREVIOUS
                intent.putExtra(AyaAudioService.AYA_ID_KEY, if (forward) currentAya.id + 1 else currentAya.id - 1)
                startAudioService()
            }
            is AyaStep.ToPage -> autoSwipePage(step.page)
            AyaStep.None -> Unit
        }
    }

    private fun onPressRecord() {
        if (viewModel.uiState.value.audioPopup.playing) togglePauseState(true)
        viewModel.dismissAudioPopup()
        if (viewModel.uiState.value.audioPopup.hasRecorder) {
            recorderViewModel.openPlayer(viewModel.recorderAyaId)
        } else {
            recorderViewModel.requestRecording(viewModel.recorderAyaId)
        }
    }

    private fun onClickStop() {
        // The audio service can report STOPPED after the reader left (issue #354).
        if (!active) return
        viewModel.stopAudio()
        audioServiceIntent?.let { activity.stopService(it) }
    }

    fun onRecordingSaved(ayaId: Int, path: String) {
        viewModel.saveRecorderPath(ayaId, path)
        viewModel.showAudioPopup()
        viewModel.setAudioHasRecorder(true)
    }

    fun onRecordingRemoved(ayaId: Int) {
        viewModel.showAudioPopup()
        viewModel.setAudioHasRecorder(false)
        viewModel.deleteAyaVoiceRecorder(ayaId)
    }

    private fun autoSwipePage(page: Int) {
        if (!active) return
        viewModel.setAudioPlaying(false)
        viewModel.goToPage(page, animate = true)
    }

    // Play the aya a repeat starts from, turning to its page first.
    private fun playRepeatStart(page: Int) {
        pageViewModel.playRepeatStartOn(page, viewModel.repeatFromSura, viewModel.repeatFromAya)
        if (page != currentPage) autoSwipePage(page)
    }

    // Start the selected aya's audio once its sura's audio finished downloading.
    private fun onDownloadAudioFinished() {
        // Popup-open is restored; selectedAyaAudio is not.
        val aya = selectedAyaAudio ?: return
        if (!viewModel.uiState.value.audioPopup.open) return
        viewModel.repeatFromAya = aya.suraAya
        viewModel.repeatFromSura = aya.sura
        Log.d(TAG, "onDownloadAudioFinished: ${aya.suraAya}, ${aya.sura}")
        playRepeatStart(aya.page)
    }

    private fun onAyasRepeat(repeatModel: RepeatModel) {
        SharedRepeatModel.repeatModel = repeatModel
        SharedRepeatModel.isRepeatModelChanged = true
        viewModel.repeatFromAya = repeatModel.fromAya
        viewModel.repeatFromSura = repeatModel.fromSura
        viewModel.getFromAyaPage(repeatModel.fromAyaId)
    }

    private fun onGetAyaPage(page: Int) {
        viewModel.repeatStartPage = page
        playRepeatStart(page)
    }

    fun onReciterSelected(reciter: ReciterModel, forDownload: Boolean) {
        if (forDownload) openDownloadAmountDialog(reciter.id) else onListenClick()
    }

    fun onDownloadStarted() {
        selectedAyaAudio = pageViewModel.selectedAyaOn(currentPage)
    }

    private fun onAyaAudioNotFound() {
        if (!active) return
        togglePauseState(false)
        pageViewModel.setAudioPrepared(false)
        val reciterId = AppPreferencesManager.getReciterSheikhSetting(activity)
        if (reciterId != null) {
            openDownloadAmountDialog(reciterId)
        } else {
            // The user didn't choose a reciter yet.
            picker.value = ReaderPicker.Reciters(forDownload = true)
        }
    }

    private fun openDownloadAmountDialog(reciterId: String) {
        picker.value = ReaderPicker.DownloadAmount(reciterId, pageViewModel.selectedAyaOn(currentPage)?.sura)
    }

    private fun setAudioService() {
        if (audioServiceIntent == null) {
            audioServiceIntent = Intent(activity, AyaAudioService::class.java)
                .putExtra(AyaAudioService.SURA_VERSES_KEY, suraVersesNumbers)
        }
    }

    private fun startAudioService() {
        if (active) activity.startService(audioServiceIntent)
    }

    private fun sendAudioAction(action: String) {
        val intent = audioServiceIntent ?: return
        intent.action = action
        startAudioService()
    }

    private fun playAyaAudio(ayaId: Int) {
        val intent = audioServiceIntent ?: return
        intent.putExtra(AyaAudioService.AYA_ID_KEY, ayaId)
        intent.action = AyaAudioService.ACTION_PLAY
        startAudioService()
    }

    private fun togglePlayState(checkPlayAudio: Boolean) {
        viewModel.setAudioPlaying(true)
        if (checkPlayAudio) {
            if (pageViewModel.uiState.value.audioPrepared) {
                sendAudioAction(AyaAudioService.ACTION_RESUME)
            } else {
                pageViewModel.selectedAyaOn(currentPage)?.let { playAyaAudio(it.id) }
            }
        }
    }

    private fun togglePauseState(checkPauseAudio: Boolean) {
        viewModel.setAudioPlaying(false)
        if (checkPauseAudio) sendAudioAction(AyaAudioService.ACTION_PAUSE)
    }

    private fun onGetCurrentAyaFromNotification(aya: Aya) {
        val playing = getBoolean(activity, AyaAudioService.AUDIO_PLAYING, false)
        pageViewModel.showNotificationAya(aya.page, aya.id, playing)
        viewModel.goToPage(aya.page, animate = false)
    }

    private fun onAudioStateChanged(audioState: AudioPlaybackState) {
        when (audioState) {
            AudioPlaybackState.PAUSED -> togglePauseState(false)
            AudioPlaybackState.RESUMED, AudioPlaybackState.PLAYING -> {
                pageViewModel.setAudioPrepared(true)
                togglePlayState(false)
            }
            AudioPlaybackState.PLAY_NEXT, AudioPlaybackState.COMPLETED -> followAudio(forward = true)
            AudioPlaybackState.PLAY_PREV -> followAudio(forward = false)
            AudioPlaybackState.STOPPED -> onClickStop()
            AudioPlaybackState.NOT_DOWNLOADED -> onAyaAudioNotFound()
            AudioPlaybackState.GROUP_REPEAT_COMPLETED -> playRepeatStart(viewModel.repeatStartPage)
        }
    }

    // Move the highlight with the audio, turning the page past its first or last aya.
    private fun followAudio(forward: Boolean) {
        when (val step = pageViewModel.stepAudio(currentPage, forward)) {
            is AyaStep.ToAya -> pageViewModel.selectedAyaOn(currentPage)?.let { checkAyaRecorderState(it.id) }
            is AyaStep.ToPage -> autoSwipePage(step.page)
            AyaStep.None -> Unit
        }
    }

    private companion object {
        const val TAG = "MushafReader"
    }
}
