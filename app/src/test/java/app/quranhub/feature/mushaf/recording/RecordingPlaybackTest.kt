package app.quranhub.feature.mushaf.recording

import app.quranhub.testutil.FakeRecordingPlayer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RecordingPlaybackTest {

    // Not runTest: draining the scheduler at its end would spin on the endless position updates.
    private val scope = TestScope()
    private val player = FakeRecordingPlayer()
    private val playback = RecordingPlayback(scope) { player }

    @Test
    fun `nothing is loaded at first`() {
        assertNull(playback.state.value)
    }

    @Test
    fun `load plays the file at the path`() {
        playback.load("aya.3gp")

        assertEquals("aya.3gp", player.path)
    }

    @Test
    fun `a loaded recording is paused at its start`() {
        playback.load("aya.3gp")

        assertEquals(Playback(duration = 5000), playback.state.value)
    }

    @Test
    fun `a file that can't be played shows an empty playback`() {
        player.duration = null

        playback.load("aya.3gp")

        assertEquals(Playback(), playback.state.value)
    }

    @Test
    fun `a file that can't be played releases its player`() {
        player.duration = null

        playback.load("aya.3gp")

        assertTrue(player.released)
    }

    @Test
    fun `togglePlay does nothing on a file that can't be played`() {
        player.duration = null
        playback.load("aya.3gp")

        playback.togglePlay()

        assertEquals(false to Playback(), player.playing to playback.state.value)
    }

    @Test
    fun `togglePlay plays a paused recording`() {
        playback.load("aya.3gp")

        playback.togglePlay()

        assertEquals(true to Playback(playing = true, duration = 5000), player.playing to playback.state.value)
    }

    @Test
    fun `togglePlay pauses a playing recording`() {
        playback.load("aya.3gp")
        playback.togglePlay()

        playback.togglePlay()

        assertEquals(false to Playback(duration = 5000), player.playing to playback.state.value)
    }

    @Test
    fun `the position follows the player`() {
        playback.load("aya.3gp")
        playback.togglePlay()

        player.position = 1200
        scope.advanceTimeBy(200)

        assertEquals(1200, playback.state.value?.position)
    }

    @Test
    fun `the position stays while paused`() {
        playback.load("aya.3gp")
        playback.togglePlay()
        player.position = 1200
        scope.advanceTimeBy(200)
        playback.togglePlay()

        player.position = 3000
        scope.advanceTimeBy(1000)

        assertEquals(1200, playback.state.value?.position)
    }

    @Test
    fun `completion rewinds and stops`() {
        playback.load("aya.3gp")
        playback.togglePlay()
        player.position = 5000
        scope.advanceTimeBy(200)

        player.complete()
        scope.advanceTimeBy(1000)

        assertEquals(Playback(duration = 5000), playback.state.value)
    }

    @Test
    fun `seekTo moves the player and the position`() {
        playback.load("aya.3gp")

        playback.seekTo(800)

        assertEquals(800 to 800, player.seekedTo to playback.state.value?.position)
    }

    @Test
    fun `release frees the player`() {
        playback.load("aya.3gp")

        playback.release()

        assertTrue(player.released)
    }

    @Test
    fun `release unloads a playing recording`() {
        playback.load("aya.3gp")
        playback.togglePlay()

        playback.release()
        scope.runCurrent()

        assertNull(playback.state.value)
    }

    @Test
    fun `loading another recording stops following the first`() {
        playback.load("aya.3gp")
        playback.togglePlay()

        playback.load("other.3gp")
        player.position = 1200
        scope.advanceTimeBy(1000)

        assertEquals(Playback(duration = 5000), playback.state.value)
    }
}
