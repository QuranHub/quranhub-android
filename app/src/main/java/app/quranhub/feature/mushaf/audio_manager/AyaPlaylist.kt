package app.quranhub.feature.mushaf.audio_manager

import app.quranhub.core.common.flowholder.AudioPlaybackStateHolder
import app.quranhub.core.common.flowholder.AyaPlayback
import app.quranhub.core.data.Constants
import app.quranhub.feature.mushaf.model.RepeatModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import timber.log.Timber

/** The downloaded recitation of [sura]'s [suraAya]. */
data class AyaAudio(val ayaId: Int, val sura: Int, val suraAya: Int, val path: String)

/** Finds an aya's recitation, or null when it isn't downloaded. */
fun interface AyaAudioSource {
    suspend fun find(ayaId: Int): AyaAudio?
}

/** The media player that [AyaPlaylist] drives. */
interface AyaPlayer {
    /** Loads [audio] behind [delaySeconds] of silence. */
    fun load(audio: AyaAudio, delaySeconds: Int)

    fun play()

    fun pause()
}

/** Plays the Quran aya by aya, publishing what it plays to [AudioPlaybackStateHolder]. */
class AyaPlaylist(
    private val scope: CoroutineScope,
    private val source: AyaAudioSource,
    private val player: AyaPlayer,
) {
    private val repeatPolicy = AyaRepeatPolicy()
    private var ayaId = 0
    private var playing = false
    private var loading: Job? = null
    private var loaded = false

    /** Plays [ayaId] from its start, as the first aya of [repeat] if there is one. */
    fun play(ayaId: Int, repeat: RepeatModel? = null) {
        if (repeat != null) repeatPolicy.start(repeat) else repeatPolicy.onAyaPicked(ayaId)
        load(ayaId, delaySeconds = 0)
    }

    /** Plays the aya after the current one, or before it. */
    fun skip(forward: Boolean) {
        val target = if (forward) ayaId + 1 else ayaId - 1
        if (target in 1..Constants.Quran.NUM_OF_VERSES) play(target)
    }

    fun resume() {
        if (ayaId == 0) return
        if (!loaded) return play(ayaId)
        publish(playing = true)
        player.play()
    }

    fun pause() {
        if (ayaId == 0) return
        publish(playing = false)
        player.pause()
    }

    /** The system paused the player, as when another app takes over or the headphones are unplugged. */
    fun onInterrupted() = publish(playing = false)

    fun onFailed() {
        if (!loaded) return
        loaded = false
        publish(playing = false)
    }

    fun onEnded() {
        // The previous aya can end while the one just picked is looked up.
        if (!loaded) return
        val next = repeatPolicy.next(ayaId)
        if (next == null) {
            loaded = false
            pause()
        } else {
            // It also ends when the user seeks to its end while it is paused.
            load(next.ayaId, next.delaySeconds, playing)
        }
    }

    private fun load(ayaId: Int, delaySeconds: Int, playing: Boolean = true) {
        this.ayaId = ayaId
        loaded = false
        publish(playing)
        loading?.cancel()
        loading = scope.launch {
            val audio = find(ayaId)
            if (audio == null) {
                pause()
                AudioPlaybackStateHolder.reportMissingAudio(ayaId)
                return@launch
            }
            loaded = true
            player.load(audio, delaySeconds)
            if (this@AyaPlaylist.playing) player.play()
        }
    }

    private suspend fun find(ayaId: Int): AyaAudio? = try {
        source.find(ayaId)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Timber.e(e, "Failed to find the audio of aya $ayaId")
        null
    }

    private fun publish(playing: Boolean) {
        this.playing = playing
        AudioPlaybackStateHolder.update(AyaPlayback(ayaId, playing))
    }
}
