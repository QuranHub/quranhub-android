package app.quranhub.feature.mushaf.ui

import android.content.Context
import android.content.Intent
import android.os.Parcelable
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
import androidx.compose.ui.keepScreenOn
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.repeatOnLifecycle
import app.quranhub.R
import app.quranhub.core.common.flowholder.AudioPlaybackStateHolder
import app.quranhub.core.data.download.QuranAudioDownloadQueue
import app.quranhub.core.data.local.prefs.AppPreferencesManager
import app.quranhub.core.ui.dialogs.AudioDownloadAmountDialog
import app.quranhub.core.ui.dialogs.QuranRecitersDialog
import app.quranhub.core.ui.util.appViewModel
import app.quranhub.feature.mushaf.audio_manager.AudioDownloadPrompt
import app.quranhub.feature.mushaf.audio_manager.AyaAudioPlayer
import app.quranhub.feature.mushaf.audio_manager.AyaAudioService
import app.quranhub.feature.mushaf.audio_manager.ReaderAudio
import app.quranhub.feature.mushaf.model.RepeatModel
import app.quranhub.feature.mushaf.util.IntentUtils
import app.quranhub.feature.mushaf.viewmodel.MushafViewModel
import app.quranhub.feature.mushaf.viewmodel.MushafViewModel.MushafEvent
import app.quranhub.feature.mushaf.viewmodel.NoteEditorViewModel
import app.quranhub.feature.mushaf.viewmodel.QuranPageViewModel
import app.quranhub.feature.mushaf.viewmodel.QuranPageViewModel.QuranPageEvent
import app.quranhub.feature.mushaf.viewmodel.VoiceRecorderViewModel
import kotlinx.coroutines.launch
import kotlinx.parcelize.Parcelize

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
 * [playingAya] opens the aya the audio service plays instead.
 */
@Composable
fun MushafReaderDestination(
    initPage: Int?,
    initAyaId: Int?,
    playingAya: Boolean,
    drawerOpen: Boolean,
    navigation: ReaderNavigation,
) {
    val activity = LocalActivity.current as ComponentActivity
    val viewModel = appViewModel {
        val savedState = createSavedStateHandle()
        if (initPage != null) savedState[MushafViewModel.ARG_INIT_PAGE] = initPage
        MushafViewModel(it, savedState)
    }
    val pageViewModel = appViewModel { QuranPageViewModel(it, createSavedStateHandle()) }
    val recorderViewModel = appViewModel { VoiceRecorderViewModel(it) }
    val noteEditor = appViewModel { NoteEditorViewModel(it, createSavedStateHandle()) }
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
        ReaderAudio(viewModel, pageViewModel, player, recorderViewModel, downloadPrompt) {
            AppPreferencesManager.getReciterSheikhSetting(activity)
        }
    }
    val lockPortrait = rememberPortraitLock()
    val currentNavigation by rememberUpdatedState(navigation)
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(audio) {
        audio.open(initAyaId, playingAya)
        onDispose { if (!activity.isChangingConfigurations) viewModel.closeTranslation() }
    }
    LaunchedEffect(audio, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            launch { QuranAudioDownloadQueue(activity).finished.collect { audio.onDownloadFinished() } }
            launch { audio.follow() }
            launch {
                viewModel.events.collect { event ->
                    when (event) {
                        is MushafEvent.OpenTafseerScreen -> currentNavigation.onOpenTafseer(
                            TafseerArgs(event.suraName, event.sura, event.bookDbName, event.bookName, event.suraAya)
                        )
                        is MushafEvent.StartRepeat -> audio.startRepeat(event.repeat)
                        is MushafEvent.ShowMessage -> Toast.makeText(activity, event.message, Toast.LENGTH_LONG).show()
                        is MushafEvent.PageChanged -> audio.onPageChanged(event.page)
                    }
                }
            }
            launch {
                pageViewModel.events.collect { event ->
                    when (event) {
                        QuranPageEvent.BookmarkRemoved ->
                            Toast.makeText(activity, R.string.bookmark_removed, Toast.LENGTH_SHORT).show()
                        is QuranPageEvent.ShowMessage -> Toast.makeText(activity, event.message, Toast.LENGTH_SHORT).show()
                        is QuranPageEvent.PlayAya -> audio.play(event.aya)
                    }
                }
            }
        }
    }

    val keepScreenOn = remember { AppPreferencesManager.getScreenReadingBacklightSetting(activity) }
    if (keepScreenOn) Box(Modifier.keepScreenOn())
    MushafReaderRoute(
        viewModel = viewModel,
        pageViewModel = pageViewModel,
        recorderViewModel = recorderViewModel,
        recitationId = viewModel.recitationId,
        drawerOpen = drawerOpen,
        onAction = { action ->
            when (action) {
                ReaderAction.Menu -> currentNavigation.onMenuClick()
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
                ReaderAction.AudioStop -> audio.stop()
                ReaderAction.ShowcaseTap -> viewModel.onShowcaseTapped()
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
            // The bookmark action closes the menu itself, so the highlight can't move on before its picker opens.
            if (action != AyaAction.Bookmark) pageViewModel.dismissActionsMenu()
            val selectedAya = pageViewModel.selectedAyaOn(viewModel.uiState.value.page)
            when (action) {
                AyaAction.Share -> selectedAya?.let {
                    activity.startActivity(IntentUtils.getShareIntent(it.text, activity))
                }
                AyaAction.Bookmark -> pageViewModel.onBookmarkAction()
                AyaAction.Listen -> audio.listen()
                AyaAction.Tafseer -> selectedAya?.let(viewModel::openTranslation)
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
    NoteEditorRoute(noteEditor, onClosed = { lockPortrait(false) })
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

private class ServiceAyaAudioPlayer(private val context: Context) : AyaAudioPlayer {

    override val playback = AudioPlaybackStateHolder.playback

    override val missingAudio = AudioPlaybackStateHolder.missingAudio

    override fun play(ayaId: Int, repeat: RepeatModel?) {
        context.startService(AyaAudioService.playIntent(context, ayaId, repeat))
    }

    override fun resume() {
        context.startService(AyaAudioService.resumeIntent(context))
    }

    override fun pause() {
        context.startService(AyaAudioService.pauseIntent(context))
    }

    override fun stop() {
        context.stopService(Intent(context, AyaAudioService::class.java))
    }
}
