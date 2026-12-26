package app.quranhub.feature.mushaf.recording

import android.media.MediaPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
import java.io.IOException

/** Plays one recorded file. Positions and durations are in milliseconds. */
interface RecordingPlayer {
    val position: Int

    /** Loads the file at [path] and returns its duration, or null when it can't be played. */
    fun load(path: String, onCompletion: () -> Unit): Int?
    fun play()
    fun pause()
    fun seekTo(position: Int)
    fun release()
}

class MediaRecordingPlayer : RecordingPlayer {

    private val player = MediaPlayer()

    override val position get() = player.currentPosition

    override fun load(path: String, onCompletion: () -> Unit): Int? = try {
        player.setOnCompletionListener { onCompletion() }
        player.setDataSource(path)
        player.prepare()
        player.duration
    } catch (e: IOException) {
        Timber.e(e, "Failed to load recording")
        null
    }

    override fun play() = player.start()

    override fun pause() = player.pause()

    override fun seekTo(position: Int) = player.seekTo(position)

    override fun release() = player.release()
}

data class Playback(
    val playing: Boolean = false,
    val position: Int = 0,
    val duration: Int = 0,
)

/** The playback of one recording at a time; [state] is null while none is loaded. */
class RecordingPlayback(private val scope: CoroutineScope, private val newPlayer: () -> RecordingPlayer) {

    private val _state = MutableStateFlow<Playback?>(null)
    val state: StateFlow<Playback?> = _state.asStateFlow()

    private var player: RecordingPlayer? = null
    private var positionUpdates: Job? = null

    /** Loads the file at [path]; one that can't be played shows an empty playback. */
    fun load(path: String) {
        release()
        val player = newPlayer()
        val duration = player.load(path, ::onCompletion)
        if (duration == null) player.release() else this.player = player
        _state.value = Playback(duration = duration ?: 0)
    }

    fun togglePlay() {
        val player = player ?: return
        val playing = _state.value?.playing != true
        if (playing) {
            player.play()
            positionUpdates = scope.launch {
                while (true) {
                    _state.update { it?.copy(position = player.position) }
                    delay(POSITION_REFRESH_INTERVAL_MS)
                }
            }
        } else {
            positionUpdates?.cancel()
            player.pause()
        }
        _state.update { it?.copy(playing = playing) }
    }

    fun seekTo(position: Int) {
        val player = player ?: return
        player.seekTo(position)
        _state.update { it?.copy(position = position) }
    }

    fun release() {
        positionUpdates?.cancel()
        player?.release()
        player = null
        _state.value = null
    }

    private fun onCompletion() {
        positionUpdates?.cancel()
        _state.update { it?.copy(playing = false, position = 0) }
    }

    private companion object {
        const val POSITION_REFRESH_INTERVAL_MS = 150L
    }
}
