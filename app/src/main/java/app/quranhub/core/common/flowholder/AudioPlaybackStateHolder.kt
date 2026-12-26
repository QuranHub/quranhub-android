package app.quranhub.core.common.flowholder

import androidx.annotation.VisibleForTesting
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow

/** The aya the audio service holds; [playing] also while it loads or waits to repeat. */
data class AyaPlayback(val ayaId: Int, val playing: Boolean)

/** What the aya audio service does, for the reader and the app shell. Only the service writes it. */
object AudioPlaybackStateHolder {

    private val _playback = MutableStateFlow<AyaPlayback?>(null)

    /** Null while the service isn't running. */
    val playback: StateFlow<AyaPlayback?> = _playback.asStateFlow()

    private val _missingAudio = Channel<Int>(Channel.CONFLATED)

    /** Ids of ayas that didn't play because their audio isn't downloaded. */
    val missingAudio: Flow<Int> = _missingAudio.receiveAsFlow()

    fun update(playback: AyaPlayback?) {
        _playback.value = playback
    }

    fun reportMissingAudio(ayaId: Int) {
        _missingAudio.trySend(ayaId)
    }

    @VisibleForTesting
    fun reset() {
        _playback.value = null
        _missingAudio.tryReceive()
    }
}
