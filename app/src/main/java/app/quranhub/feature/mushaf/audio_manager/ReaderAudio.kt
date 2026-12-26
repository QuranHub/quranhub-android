package app.quranhub.feature.mushaf.audio_manager

import app.quranhub.core.common.flowholder.AyaPlayback
import app.quranhub.core.data.Constants
import app.quranhub.core.data.local.entity.Aya
import app.quranhub.feature.mushaf.model.RepeatModel
import app.quranhub.feature.mushaf.viewmodel.MushafViewModel
import app.quranhub.feature.mushaf.viewmodel.MushafViewModel.MushafUiState
import app.quranhub.feature.mushaf.viewmodel.QuranPageViewModel
import app.quranhub.feature.mushaf.viewmodel.QuranPageViewModel.QuranPageUiState
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.math.abs

/** The aya audio service as the reader sees it. */
interface AyaAudioPlayer {
    /** Null while the service isn't running. */
    val playback: StateFlow<AyaPlayback?>

    /** Ids of ayas that didn't play because their audio isn't downloaded. */
    val missingAudio: Flow<Int>

    /** Plays [ayaId] from its start, as the first aya of [repeat] if there is one. */
    fun play(ayaId: Int, repeat: RepeatModel? = null)

    fun resume()

    fun pause()

    fun stop()
}

/** Opens an aya's recording, or asks to record one. */
interface AyaRecorder {
    fun openPlayer(ayaId: Int)

    fun requestRecording(ayaId: Int)
}

/** Asks the user what to download when an aya's audio is missing. */
interface AudioDownloadPrompt {
    fun askReciter()

    fun askAmount(reciterId: String, sura: Int?)
}

/**
 * The reader's side of the audio: it sends the user's commands to [player], and keeps the page and
 * the highlighted aya on what [player] plays while the audio popup is open.
 */
class ReaderAudio(
    private val mushaf: MushafViewModel,
    private val pages: QuranPageViewModel,
    private val player: AyaAudioPlayer,
    private val recorder: AyaRecorder,
    private val downloadPrompt: AudioDownloadPrompt,
    private val chosenReciterId: () -> String?,
) {
    private val page: Int get() = mushaf.uiState.value.page

    private val popup get() = mushaf.uiState.value.audioPopup

    private val selectedAya: Aya? get() = pages.selectedAyaOn(page)

    /** The reader opens on [ayaId], or on the aya that plays when [playingAya]. */
    fun open(ayaId: Int?, playingAya: Boolean) {
        if (!mushaf.takeOpeningAya()) return
        if (playingAya) showPopup() else if (ayaId != null) pages.highlightAyaOn(page, ayaId)
    }

    /** Follows [player], starting with what it did while nobody followed. */
    suspend fun follow() = coroutineScope {
        launch { player.missingAudio.collect(::onAudioMissing) }
        launch { player.playback.collect { if (it == null) mushaf.stopAudio() else mushaf.setAudioPlaying(it.playing) } }
        player.playback.map { it?.ayaId }.distinctUntilChanged().collectLatest { ayaId ->
            if (ayaId != null && (ayaId != popup.ayaId || popup.readerBehind)) showAudioAya(ayaId)
        }
    }

    fun playOrPause() {
        val aya = selectedAya
        when {
            popup.playing -> player.pause()
            aya == null -> pages.playFirstAyaOn(page)
            aya.id == player.playback.value?.ayaId -> player.resume()
            else -> play(aya)
        }
    }

    fun skip(forward: Boolean) {
        val current = selectedAya ?: return
        val target = if (forward) current.id + 1 else current.id - 1
        if (target in 1..Constants.Quran.NUM_OF_VERSES) player.play(target)
    }

    fun stop() {
        mushaf.stopAudio()
        player.stop()
    }

    /** Opens the audio popup on the selected aya and plays it. */
    fun listen() {
        showPopup()
        selectedAya?.let(::play)
    }

    fun play(aya: Aya) {
        mushaf.setAudioAya(aya)
        player.play(aya.id)
    }

    fun openRepeat() = mushaf.openRepeat(selectedAya)

    suspend fun startRepeat(repeat: RepeatModel) {
        showPopup()
        player.play(repeat.fromAyaId, repeat)
        showAudioAya(repeat.fromAyaId)
    }

    fun record() {
        if (popup.playing) player.pause()
        if (popup.hasRecorder) recorder.openPlayer(popup.ayaId) else recorder.requestRecording(popup.ayaId)
    }

    fun onRecordingSaved(ayaId: Int, path: String) {
        mushaf.saveRecorderPath(ayaId, path)
        mushaf.setAudioHasRecorder(ayaId, true)
    }

    fun onRecordingRemoved(ayaId: Int) {
        mushaf.setAudioHasRecorder(ayaId, false)
        mushaf.deleteAyaVoiceRecorder(ayaId)
    }

    fun onReciterSelected(reciterId: String, forDownload: Boolean) {
        if (forDownload) downloadPrompt.askAmount(reciterId, selectedAya?.sura) else listen()
    }

    fun onDownloadStarted() = mushaf.onAudioDownloadStarted(player.playback.value?.ayaId)

    /** Plays the aya that waited for the download, unless the user went on to another. */
    fun onDownloadFinished() {
        val ayaId = mushaf.takeDownloadedAya() ?: return
        if (popup.open && player.playback.value == AyaPlayback(ayaId, playing = false)) player.play(ayaId)
    }

    /** The reader turned to [page], where the audio goes along unless it led there. */
    fun onPageChanged(page: Int) =
        pages.onPageChanged(page, playFirstAya = popup.followsPages && page != popup.ayaPage)

    private fun showPopup() {
        mushaf.closeTranslation()
        mushaf.showAudioPopup()
    }

    private suspend fun showAudioAya(ayaId: Int) {
        if (!popup.open) return
        val aya = mushaf.getAya(ayaId) ?: return
        mushaf.setAudioAya(aya, readerBehind = true)
        val pageBefore = page
        combine(pages.uiState, mushaf.uiState, ::usesHighlightedAya).first { inUse -> !inUse }
        mushaf.onReaderCaughtUp()
        val userTurnedAway = page != pageBefore && page != aya.page
        val userWentOn = popup.ayaId != ayaId || userTurnedAway || pages.waitsToPlay
        if (userWentOn) return
        pages.highlightAyaOn(aya.page, ayaId)
        mushaf.goToPage(aya.page, animate = abs(aya.page - page) == 1)
    }

    /** Whether a menu, dialog or panel about the highlighted aya is open or about to open. */
    private fun usesHighlightedAya(pages: QuranPageUiState, mushaf: MushafUiState) =
        pages.actionsMenuY != null || pages.bookmarkPicker != null ||
            mushaf.translation.open || mushaf.translation.loading

    private suspend fun onAudioMissing(ayaId: Int) {
        if (!popup.open || player.playback.value?.ayaId != ayaId) return
        val reciterId = chosenReciterId()
        if (reciterId == null) downloadPrompt.askReciter() else downloadPrompt.askAmount(reciterId, mushaf.getAya(ayaId)?.sura)
    }
}
