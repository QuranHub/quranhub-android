package app.quranhub.feature.mushaf.audio_manager

import app.cash.turbine.test
import app.quranhub.core.common.flowholder.AudioPlaybackStateHolder
import app.quranhub.core.common.flowholder.AyaPlayback
import app.quranhub.core.data.Constants
import app.quranhub.feature.mushaf.model.RepeatModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AyaPlaylistTest {

    private val player = FakeAyaPlayer()
    private var find: suspend (Int) -> AyaAudio? = { AyaAudio(it, sura = 1, suraAya = it, path = "$it.mp3") }
    private val playback get() = AudioPlaybackStateHolder.playback.value

    @Before
    fun resetPlayback() = AudioPlaybackStateHolder.reset()

    private fun TestScope.playlist() = AyaPlaylist(backgroundScope, { find(it) }, player)

    /** A playlist playing [ayaId], with the commands so far forgotten. */
    private fun TestScope.playing(ayaId: Int, repeat: RepeatModel? = null): AyaPlaylist {
        val playlist = playlist()
        playlist.play(ayaId, repeat)
        runCurrent()
        player.commands.clear()
        return playlist
    }

    // region playing

    @Test
    fun `playing an aya loads and starts its audio`() = runTest {
        playlist().play(5)
        runCurrent()

        assertEquals(listOf("load 5.mp3", "play"), player.commands)
    }

    @Test
    fun `an aya counts as playing while its audio is looked up`() = runTest {
        playlist().play(5)

        assertEquals(AyaPlayback(5, playing = true), playback)
    }

    @Test
    fun `an aya picked while another is looked up replaces it`() = runTest {
        val playlist = playlist()
        playlist.play(5)
        playlist.play(9)
        runCurrent()

        assertEquals(listOf("load 9.mp3", "play"), player.commands)
    }

    @Test
    fun `an aya paused while its audio is looked up doesn't start`() = runTest {
        val playlist = playlist()
        playlist.play(5)
        playlist.pause()
        runCurrent()

        assertEquals(listOf("pause", "load 5.mp3"), player.commands)
    }

    @Test
    fun `resuming while the audio is looked up starts it once`() = runTest {
        val playlist = playlist()
        playlist.play(5)
        playlist.pause()
        playlist.resume()
        runCurrent()

        assertEquals(listOf("pause", "load 5.mp3", "play"), player.commands)
    }

    // endregion

    // region pausing

    @Test
    fun `pausing pauses the player`() = runTest {
        playing(5).pause()

        assertEquals(listOf("pause") to AyaPlayback(5, playing = false), player.commands to playback)
    }

    @Test
    fun `resuming goes on with the loaded audio`() = runTest {
        val playlist = playing(5)
        playlist.pause()

        playlist.resume()

        assertEquals(listOf("pause", "play") to AyaPlayback(5, playing = true), player.commands to playback)
    }

    @Test
    fun `resuming before any aya was played does nothing`() = runTest {
        playlist().resume()
        runCurrent()

        assertNull(playback)
    }

    @Test
    fun `pausing before any aya was played has nothing to pause`() = runTest {
        playlist().pause()

        assertNull(playback)
    }

    @Test
    fun `an interruption shows the aya paused`() = runTest {
        playing(5).onInterrupted()

        assertEquals(AyaPlayback(5, playing = false), playback)
    }

    @Test
    fun `audio that can't be played shows the aya paused`() = runTest {
        playing(5).onFailed()

        assertEquals(AyaPlayback(5, playing = false), playback)
    }

    @Test
    fun `resuming audio that failed loads it again`() = runTest {
        val playlist = playing(5)
        playlist.onFailed()

        playlist.resume()
        runCurrent()

        assertEquals(listOf("load 5.mp3", "play"), player.commands)
    }

    // endregion

    // region skipping

    @Test
    fun `skipping forward plays the next aya`() = runTest {
        playing(5).skip(forward = true)

        assertEquals(AyaPlayback(6, playing = true), playback)
    }

    @Test
    fun `skipping back plays the previous aya`() = runTest {
        playing(5).skip(forward = false)

        assertEquals(AyaPlayback(4, playing = true), playback)
    }

    @Test
    fun `skipping back from the first aya stays on it`() = runTest {
        playing(1).skip(forward = false)

        assertEquals(AyaPlayback(1, playing = true), playback)
    }

    @Test
    fun `skipping forward from the last aya stays on it`() = runTest {
        playing(Constants.Quran.NUM_OF_VERSES).skip(forward = true)

        assertEquals(AyaPlayback(Constants.Quran.NUM_OF_VERSES, playing = true), playback)
    }

    // endregion

    // region going on

    @Test
    fun `the next aya plays when one ends`() = runTest {
        playing(5).onEnded()
        runCurrent()

        assertEquals(listOf("load 6.mp3", "play"), player.commands)
    }

    @Test
    fun `an aya that ends while paused goes on to the next one without playing it`() = runTest {
        val playlist = playing(5)
        playlist.pause()
        player.commands.clear()

        playlist.onEnded()
        runCurrent()

        assertEquals(listOf("load 6.mp3") to AyaPlayback(6, playing = false), player.commands to playback)
    }

    @Test
    fun `the player pauses after the Quran's last aya`() = runTest {
        playing(Constants.Quran.NUM_OF_VERSES).onEnded()

        assertEquals(AyaPlayback(Constants.Quran.NUM_OF_VERSES, playing = false), playback)
    }

    @Test
    fun `resuming after the Quran's last aya plays it again`() = runTest {
        val playlist = playing(Constants.Quran.NUM_OF_VERSES)
        playlist.onEnded()
        player.commands.clear()

        playlist.resume()
        runCurrent()

        assertEquals(listOf("load ${Constants.Quran.NUM_OF_VERSES}.mp3", "play"), player.commands)
    }

    @Test
    fun `an aya that ends while a picked one is looked up doesn't move past it`() = runTest {
        val playlist = playing(5)
        playlist.play(9)

        playlist.onEnded()

        assertEquals(AyaPlayback(9, playing = true), playback)
    }

    @Test
    fun `an old aya that fails while a picked one is looked up doesn't pause it`() = runTest {
        val playlist = playing(5)
        playlist.play(9)

        playlist.onFailed()

        assertEquals(AyaPlayback(9, playing = true), playback)
    }

    @Test
    fun `a repeat waits before it plays the aya again`() = runTest {
        val repeat = RepeatModel(fromAyaId = 5, toAyaId = 5, ayaRepeatNum = 2, groupRepeatNum = 1, delayTime = 3)

        playing(5, repeat).onEnded()
        runCurrent()

        assertEquals(listOf("load 5.mp3 after 3 s", "play"), player.commands)
    }

    @Test
    fun `a repeated aya picked again starts without waiting`() = runTest {
        val repeat = RepeatModel(fromAyaId = 5, toAyaId = 6, ayaRepeatNum = 2, groupRepeatNum = 1, delayTime = 3)

        playing(5, repeat).play(6)
        runCurrent()

        assertEquals("load 6.mp3", player.commands.first())
    }

    // endregion

    // region missing audio

    @Test
    fun `an aya without audio is reported`() = runTest {
        find = { null }

        AudioPlaybackStateHolder.missingAudio.test {
            playlist().play(5)

            assertEquals(5, awaitItem())
        }
    }

    @Test
    fun `an aya without audio pauses the one before it`() = runTest {
        val playlist = playing(5)
        find = { null }

        playlist.play(9)
        runCurrent()

        assertEquals(listOf("pause") to AyaPlayback(9, playing = false), player.commands to playback)
    }

    @Test
    fun `resuming an aya without audio looks for it again`() = runTest {
        find = { null }
        val playlist = playing(5)
        find = { AyaAudio(it, 1, it, "downloaded.mp3") }

        playlist.resume()
        runCurrent()

        assertEquals(listOf("load downloaded.mp3", "play"), player.commands)
    }

    @Test
    fun `a failed lookup counts as missing audio`() = runTest {
        find = { throw IllegalStateException("db closed") }

        playlist().play(5)
        runCurrent()

        assertEquals(AyaPlayback(5, playing = false), playback)
    }

    @Test
    fun `a lookup replaced by another aya reports nothing`() = runTest {
        val answer = CompletableDeferred<AyaAudio?>()
        find = { if (it == 5) answer.await() else AyaAudio(it, 1, it, "$it.mp3") }
        val playlist = playlist()
        playlist.play(5)
        runCurrent()

        AudioPlaybackStateHolder.missingAudio.test {
            playlist.play(9)
            answer.complete(null)
            runCurrent()

            expectNoEvents()
        }
    }

    // endregion
}

private class FakeAyaPlayer : AyaPlayer {
    val commands = mutableListOf<String>()

    override fun load(audio: AyaAudio, delaySeconds: Int) {
        commands += "load ${audio.path}" + if (delaySeconds > 0) " after $delaySeconds s" else ""
    }

    override fun play() {
        commands += "play"
    }

    override fun pause() {
        commands += "pause"
    }
}
