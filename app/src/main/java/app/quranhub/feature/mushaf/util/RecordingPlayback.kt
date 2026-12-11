package app.quranhub.feature.mushaf.util

import app.quranhub.feature.mushaf.util.RecorderMediaHelper.MediaPlayerCallback
import app.quranhub.feature.mushaf.util.RecorderMediaHelper.PlaybackState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Plays a recorded file; implemented over `MediaPlayer` by [RecorderMediaHelper]. */
interface RecordingPlayer {
    fun setMediaPlayerCallback(mediaPlayerCallback: MediaPlayerCallback?)
    fun setAudioPath(path: String?)
    fun play()
    fun pause()
    fun seekTo(position: Int)
    fun startUpdatingAudioTime()
    fun release()
}

/** A loaded recording's playback; [time] is null until it first plays. */
data class Playback(
    val playing: Boolean = false,
    val position: Int = 0,
    val duration: Int = 0,
    val time: String? = null,
)

/** The playback of one recording at a time; [state] is null while none is loaded. */
class RecordingPlayback(private val newPlayer: () -> RecordingPlayer) : MediaPlayerCallback {

    private val _state = MutableStateFlow<Playback?>(null)
    val state: StateFlow<Playback?> = _state.asStateFlow()

    private var player: RecordingPlayer? = null
    private var restarting = true

    fun load(path: String) {
        release()
        restarting = true
        _state.value = Playback()
        player = newPlayer().also {
            it.setMediaPlayerCallback(this)
            it.setAudioPath(path)
        }
    }

    fun togglePlay() {
        val player = player ?: return
        if (_state.value?.playing == true) {
            player.pause()
            _state.update { it?.copy(playing = false) }
        } else {
            player.play()
            player.startUpdatingAudioTime()
            _state.update { it?.copy(playing = true, time = if (restarting) START_TIME else it.time) }
            restarting = false
        }
    }

    fun seekTo(position: Int) {
        player?.seekTo(position)
        _state.update { it?.copy(position = position) }
    }

    fun release() {
        player?.setMediaPlayerCallback(null)
        player?.release()
        player = null
        _state.value = null
    }

    // The callbacks arrive on the player's threads; StateFlow updates are thread-safe.
    override fun onStateChanged(state: PlaybackState) {
        if (state != PlaybackState.COMPLETED) return
        restarting = true
        _state.update { it?.copy(playing = false, position = 0) }
    }

    override fun onGetMaxDuration(duration: Int) {
        _state.update { it?.copy(duration = duration) }
    }

    override fun onPositionChanged(position: Int) {
        _state.update { it?.copy(position = position) }
    }

    override fun onUpdatedTime(time: String?) {
        _state.update { it?.copy(time = time) }
    }

    private companion object {
        const val START_TIME = "0:00"
    }
}
