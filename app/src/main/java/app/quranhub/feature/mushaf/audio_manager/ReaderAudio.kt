package app.quranhub.feature.mushaf.audio_manager

import app.quranhub.core.common.flowholder.AudioPlaybackState
import app.quranhub.core.data.local.entity.Aya
import app.quranhub.feature.mushaf.viewmodel.MushafViewModel
import app.quranhub.feature.mushaf.viewmodel.QuranPageViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.drop

/** Commands to the aya audio service. */
interface AyaAudioPlayer {
    fun play(ayaId: Int)

    /** Skips to [ayaId], the aya after the playing one when [forward], else the one before. */
    fun skipTo(ayaId: Int, forward: Boolean)

    fun resume()

    fun pause()

    fun stop()
}

/** The app settings the reader's audio reads. */
interface ReaderAudioSettings {
    /** Whether the audio service is playing right now. */
    val audioPlaying: Boolean

    /** The chosen reciter, or null before one was picked. */
    val reciterId: String?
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
 * The reader's audio decisions: play, pause, skip, stop, group repeat and turning the page with
 * the audio. State lives in [mushaf] and [pages]; this only holds whether the reader is shown.
 */
class ReaderAudio(
    private val mushaf: MushafViewModel,
    private val pages: QuranPageViewModel,
    private val player: AyaAudioPlayer,
    private val settings: ReaderAudioSettings,
    private val recorder: AyaRecorder,
    private val downloadPrompt: AudioDownloadPrompt,
) {
    // The audio service can report a state after the reader left (issue #354).
    private var active = false

    private val page: Int get() = mushaf.uiState.value.page

    private val selectedAya: Aya? get() = pages.selectedAyaOn(page)

    /** The reader is shown; it opens on [openingAyaId], the notification's playing aya when [fromNotification]. */
    fun start(openingAyaId: Int?, fromNotification: Boolean) {
        active = true
        if (!mushaf.takeOpeningAya() || openingAyaId == null) return
        if (fromNotification) {
            mushaf.getNotificationAya(openingAyaId)
            showPopup()
            mushaf.checkAyaRecorder(openingAyaId)
            if (settings.audioPlaying) mushaf.setAudioPlaying(true)
        } else {
            pages.highlightAyaOn(page, openingAyaId)
        }
    }

    /** The reader is hidden; a configuration change keeps the audio popup for the recreated reader. */
    fun stop(changingConfigurations: Boolean) {
        active = false
        if (!changingConfigurations) mushaf.dismissAudioPopup()
    }

    suspend fun followPlayback(states: Flow<AudioPlaybackState>) {
        // The holder replays its latest state to every new collector.
        states.drop(1).collect(::onAudioStateChanged)
    }

    fun onAudioStateChanged(state: AudioPlaybackState) {
        when (state) {
            AudioPlaybackState.PAUSED -> mushaf.setAudioPlaying(false)
            AudioPlaybackState.RESUMED, AudioPlaybackState.PLAYING -> {
                pages.setAudioPrepared(true)
                mushaf.setAudioPlaying(true)
            }
            AudioPlaybackState.PLAY_NEXT, AudioPlaybackState.COMPLETED -> followAudio(forward = true)
            AudioPlaybackState.PLAY_PREV -> followAudio(forward = false)
            AudioPlaybackState.STOPPED -> stopAudio()
            AudioPlaybackState.NOT_DOWNLOADED -> onAudioMissing()
            AudioPlaybackState.GROUP_REPEAT_COMPLETED -> playRepeatStart(mushaf.repeatStart.page)
        }
    }

    fun playOrPause() {
        when {
            mushaf.uiState.value.audioPopup.playing -> pause()
            selectedAya == null -> pages.playFirstAyaOn(page)
            else -> {
                mushaf.setAudioPlaying(true)
                if (pages.uiState.value.audioPrepared) command { resume() } else selectedAya?.let { play(it.id) }
            }
        }
    }

    fun skip(forward: Boolean) {
        val current = selectedAya ?: return
        when (val step = pages.skipAudio(page, forward)) {
            is AyaStep.ToAya -> command { skipTo(if (forward) current.id + 1 else current.id - 1, forward) }
            is AyaStep.ToPage -> turnPage(step.page)
            AyaStep.None -> Unit
        }
    }

    fun stopAudio() {
        if (!active) return
        mushaf.stopAudio()
        player.stop()
    }

    /** Opens the audio popup on the selected aya and plays it. */
    fun listen() {
        showPopup()
        selectedAya?.let { playAya(it.id) }
    }

    /** Plays [ayaId], pointing the popup's recording button at it. */
    fun playAya(ayaId: Int) {
        mushaf.checkAyaRecorder(ayaId)
        play(ayaId)
    }

    fun openRepeat() = mushaf.openRepeat(selectedAya)

    fun record() {
        if (mushaf.uiState.value.audioPopup.playing) pause()
        mushaf.dismissAudioPopup()
        val ayaId = mushaf.recorderAyaId
        if (mushaf.uiState.value.audioPopup.hasRecorder) recorder.openPlayer(ayaId) else recorder.requestRecording(ayaId)
    }

    fun onRecordingSaved(ayaId: Int, path: String) {
        mushaf.saveRecorderPath(ayaId, path)
        mushaf.showAudioPopup()
        mushaf.setAudioHasRecorder(true)
    }

    fun onRecordingRemoved(ayaId: Int) {
        mushaf.showAudioPopup()
        mushaf.setAudioHasRecorder(false)
        mushaf.deleteAyaVoiceRecorder(ayaId)
    }

    fun onReciterSelected(reciterId: String, forDownload: Boolean) {
        if (forDownload) askAmount(reciterId) else listen()
    }

    fun onDownloadStarted() = mushaf.onAudioDownloadStarted(selectedAya)

    fun onDownloadFinished() {
        playRepeatStart(mushaf.onAudioDownloadFinished() ?: return)
    }

    fun onRepeatStartLoaded(page: Int) = playRepeatStart(page)

    fun onNotificationAya(aya: Aya) {
        pages.showNotificationAya(aya.page, aya.id, settings.audioPlaying)
        mushaf.goToPage(aya.page, animate = false)
    }

    fun onNotificationAudioPlaying() = mushaf.setAudioPlaying(true)

    fun onPageChanged(page: Int) = pages.onPageChanged(page, audioPlaying = mushaf.uiState.value.audioPopup.followsPages)

    private fun showPopup() {
        if (!active) return
        mushaf.closeTranslation()
        mushaf.showAudioPopup()
    }

    private fun play(ayaId: Int) = command { play(ayaId) }

    private fun pause() {
        mushaf.setAudioPlaying(false)
        command { pause() }
    }

    private fun command(send: AyaAudioPlayer.() -> Unit) {
        if (active) player.send()
    }

    private fun onAudioMissing() {
        if (!active) return
        mushaf.setAudioPlaying(false)
        pages.setAudioPrepared(false)
        val reciterId = settings.reciterId
        if (reciterId != null) askAmount(reciterId) else downloadPrompt.askReciter()
    }

    private fun askAmount(reciterId: String) = downloadPrompt.askAmount(reciterId, selectedAya?.sura)

    private fun followAudio(forward: Boolean) {
        when (val step = pages.stepAudio(page, forward)) {
            is AyaStep.ToAya -> selectedAya?.let { mushaf.checkAyaRecorder(it.id) }
            is AyaStep.ToPage -> turnPage(step.page)
            AyaStep.None -> Unit
        }
    }

    private fun playRepeatStart(page: Int) {
        val start = mushaf.repeatStart
        pages.playRepeatStartOn(page, start.sura, start.suraAya)
        if (page != this.page) turnPage(page)
    }

    private fun turnPage(page: Int) {
        if (!active) return
        mushaf.setAudioPlaying(false)
        mushaf.goToPage(page, animate = true)
    }
}
