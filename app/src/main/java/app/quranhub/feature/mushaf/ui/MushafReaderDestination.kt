package app.quranhub.feature.mushaf.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Parcelable
import android.view.View
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import app.quranhub.core.common.flowholder.AudioPlaybackStateHolder
import app.quranhub.core.common.flowholder.DownloadFinishedHolder
import app.quranhub.core.common.util.ScreenUtils.isPortrait
import app.quranhub.core.data.local.prefs.AppPreferencesManager
import app.quranhub.core.data.model.SuraVersesNumber
import app.quranhub.core.data.util.SharedPrefsUtils.getBoolean
import app.quranhub.core.ui.dialogs.AudioDownloadAmountDialog
import app.quranhub.core.ui.dialogs.QuranRecitersDialog
import app.quranhub.core.ui.util.appViewModel
import app.quranhub.feature.mushaf.audio_manager.AudioDownloadPrompt
import app.quranhub.feature.mushaf.audio_manager.AyaAudioPlayer
import app.quranhub.feature.mushaf.audio_manager.AyaAudioService
import app.quranhub.feature.mushaf.audio_manager.ReaderAudio
import app.quranhub.feature.mushaf.audio_manager.ReaderAudioSettings
import app.quranhub.feature.mushaf.util.IntentUtils
import app.quranhub.feature.mushaf.viewmodel.MushafViewModel
import app.quranhub.feature.mushaf.viewmodel.MushafViewModel.MushafEvent
import app.quranhub.feature.mushaf.viewmodel.NoteEditorViewModel
import app.quranhub.feature.mushaf.viewmodel.QuranPageViewModel
import app.quranhub.feature.mushaf.viewmodel.QuranPageViewModel.QuranPageEvent
import app.quranhub.feature.mushaf.viewmodel.VoiceRecorderViewModel
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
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
    val onOpenTafseer: (TafseerArgs) -> Unit,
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
    var picker by rememberSaveable { mutableStateOf<ReaderPicker?>(null) }
    val player = remember { ServiceAyaAudioPlayer(activity) }
    val audio = remember(viewModel, pageViewModel) {
        val downloadPrompt = object : AudioDownloadPrompt {
            override fun askReciter() {
                picker = ReaderPicker.Reciters(forDownload = true)
            }

            override fun askAmount(reciterId: String, sura: Int?) {
                picker = ReaderPicker.DownloadAmount(reciterId, sura)
            }
        }
        ReaderAudio(viewModel, pageViewModel, player, PrefsReaderAudioSettings(activity), recorderViewModel, downloadPrompt)
    }
    val lockPortrait = rememberPortraitLock()
    val currentNavigation by rememberUpdatedState(navigation)
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(audio) {
        viewModel.onReaderViewCreated()
        audio.start(initAyaId, fromNotification)
        onDispose {
            audio.stop(activity.isChangingConfigurations)
            viewModel.closeTranslation()
        }
    }
    LaunchedEffect(audio, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            launch { DownloadFinishedHolder.finished.collect { audio.onDownloadFinished() } }
            launch { audio.followPlayback(AudioPlaybackStateHolder.state.map { it.state }) }
            launch { viewModel.uiState.mapNotNull { it.suraVersesNumbers }.collect(player::prepare) }
            launch {
                viewModel.events.collect { event ->
                    when (event) {
                        is MushafEvent.OpenTafseerScreen -> currentNavigation.onOpenTafseer(
                            TafseerArgs(event.suraName, event.sura, event.bookDbName, event.bookName, event.suraAya)
                        )
                        is MushafEvent.RepeatStartLoaded -> audio.onRepeatStartLoaded(event.page)
                        is MushafEvent.NotificationAyaLoaded -> audio.onNotificationAya(event.aya)
                        is MushafEvent.ShowMessage -> Toast.makeText(activity, event.message, Toast.LENGTH_LONG).show()
                        is MushafEvent.PageChanged -> audio.onPageChanged(event.page)
                        is MushafEvent.ShowShowcase -> showShowcase(activity, view, event.topBar)
                    }
                }
            }
            launch {
                pageViewModel.events.collect { event ->
                    when (event) {
                        QuranPageEvent.BookmarkRemoved ->
                            Toast.makeText(activity, R.string.bookmark_removed, Toast.LENGTH_SHORT).show()
                        is QuranPageEvent.ShowMessage -> Toast.makeText(activity, event.message, Toast.LENGTH_SHORT).show()
                        is QuranPageEvent.PlayAya -> audio.playAya(event.aya.id)
                        QuranPageEvent.NotificationAudioPlaying -> audio.onNotificationAudioPlaying()
                    }
                }
            }
        }
    }
    LaunchedEffect(drawerOpen) {
        if (drawerOpen) viewModel.dismissAudioPopup()
    }

    val keepScreenOn = remember { AppPreferencesManager.getScreenReadingBacklightSetting(activity) }
    if (keepScreenOn) Box(Modifier.keepScreenOn())
    MushafReaderRoute(
        viewModel = viewModel,
        pageViewModel = pageViewModel,
        recorderViewModel = recorderViewModel,
        recitationId = viewModel.recitationId,
        onAction = { action ->
            when (action) {
                ReaderAction.Menu -> {
                    viewModel.dismissAudioPopup()
                    currentNavigation.onMenuClick()
                }
                ReaderAction.Sura -> currentNavigation.onSuraClick()
                ReaderAction.Juz -> currentNavigation.onJuzClick()
                ReaderAction.Search -> currentNavigation.onSearchClick()
                ReaderAction.TranslationBook -> picker = ReaderPicker.Translations
                ReaderAction.TranslationPrevious -> stepTafseer(viewModel, pageViewModel, forward = false)
                ReaderAction.TranslationNext -> stepTafseer(viewModel, pageViewModel, forward = true)
                ReaderAction.AudioRepeat -> audio.openRepeat()
                ReaderAction.AudioReciter -> picker = ReaderPicker.Reciters(forDownload = false)
                ReaderAction.AudioRecord -> audio.record()
                ReaderAction.AudioPrevious -> audio.skip(forward = false)
                ReaderAction.AudioPlay -> audio.playOrPause()
                ReaderAction.AudioNext -> audio.skip(forward = true)
                ReaderAction.AudioStop -> audio.stopAudio()
                ReaderAction.ZoomIn -> viewModel.zoomIn()
                ReaderAction.ZoomOut -> viewModel.zoomOut()
                ReaderAction.NightMode -> viewModel.toggleNightMode()
                is ReaderAction.Seek -> viewModel.onSeek(action.page)
                ReaderAction.SeekFinished -> viewModel.onSeekFinished()
                ReaderAction.CloseTranslation -> viewModel.closeTranslation()
                ReaderAction.TranslationMore -> viewModel.onTranslationMore()
            }
        },
        onAyaAction = { action ->
            pageViewModel.dismissActionsMenu()
            val selectedAya = pageViewModel.selectedAyaOn(viewModel.uiState.value.page)
            when (action) {
                AyaAction.Share -> selectedAya?.let {
                    activity.startActivity(IntentUtils.getShareIntent(it.text, activity))
                }
                AyaAction.Bookmark -> pageViewModel.onBookmarkAction()
                AyaAction.Listen -> audio.listen()
                AyaAction.Tafseer -> selectedAya?.let {
                    viewModel.dismissAudioPopup()
                    viewModel.openTranslation(it)
                }
                AyaAction.Note -> pageViewModel.uiState.value.selectedAya?.let {
                    noteEditor.open(it.id, pageViewModel.uiState.value.selectedAyaNote)
                    lockPortrait(true)
                }
            }
        },
        onRecordingSaved = audio::onRecordingSaved,
        onRecordingRemoved = audio::onRecordingRemoved,
        onTopBarPlaced = viewModel::onTopBarPlaced,
    )
    NoteEditorRoute(noteEditor, onSaved = { note, _ -> pageViewModel.saveNote(note) }, onClosed = { lockPortrait(false) })
    when (val open = picker) {
        ReaderPicker.Translations -> TranslationsDialog(
            languageCode = AppPreferencesManager.getQuranTranslationLanguage(activity),
            onTranslationSelected = {
                picker = null
                viewModel.selectTranslationBook(it)
            },
            onDismiss = { picker = null },
        )
        is ReaderPicker.Reciters -> QuranRecitersDialog(
            recitationId = viewModel.recitationId,
            onReciterSelected = { _, reciter ->
                picker = null
                audio.onReciterSelected(reciter.id, open.forDownload)
            },
            onDismiss = { picker = null },
        )
        is ReaderPicker.DownloadAmount -> AudioDownloadAmountDialog(
            recitationId = viewModel.recitationId,
            reciterId = open.reciterId,
            suraId = open.sura ?: 1,
            onDownloadStarted = {
                picker = null
                audio.onDownloadStarted()
            },
            onDismiss = { picker = null },
        )
        null -> Unit
    }
}

private fun stepTafseer(viewModel: MushafViewModel, pageViewModel: QuranPageViewModel, forward: Boolean) {
    pageViewModel.stepWithinPage(viewModel.uiState.value.page, forward)?.let(viewModel::stepTranslation)
}

private fun showShowcase(activity: Activity, view: View, topBar: Rect) {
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

/** [AyaAudioService] commands; the service reads the aya and sura extras left by earlier commands. */
private class ServiceAyaAudioPlayer(private val context: Context) : AyaAudioPlayer {

    private var intent: Intent? = null

    fun prepare(suraVerses: ArrayList<SuraVersesNumber>) {
        if (intent == null) {
            intent = Intent(context, AyaAudioService::class.java).putExtra(AyaAudioService.SURA_VERSES_KEY, suraVerses)
        }
    }

    override fun play(ayaId: Int) = send(AyaAudioService.ACTION_PLAY, ayaId)

    override fun skipTo(ayaId: Int, forward: Boolean) =
        send(if (forward) AyaAudioService.ACTION_NEXT else AyaAudioService.ACTION_PREVIOUS, ayaId)

    override fun resume() = send(AyaAudioService.ACTION_RESUME)

    override fun pause() = send(AyaAudioService.ACTION_PAUSE)

    override fun stop() {
        intent?.let(context::stopService)
    }

    private fun send(action: String, ayaId: Int? = null) {
        val intent = intent ?: return
        intent.action = action
        if (ayaId != null) intent.putExtra(AyaAudioService.AYA_ID_KEY, ayaId)
        context.startService(intent)
    }
}

private class PrefsReaderAudioSettings(private val context: Context) : ReaderAudioSettings {
    override val audioPlaying: Boolean get() = getBoolean(context, AyaAudioService.AUDIO_PLAYING, false)

    override val reciterId: String? get() = AppPreferencesManager.getReciterSheikhSetting(context)
}
