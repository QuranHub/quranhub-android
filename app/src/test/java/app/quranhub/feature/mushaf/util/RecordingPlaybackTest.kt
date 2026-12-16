package app.quranhub.feature.mushaf.util

import app.quranhub.feature.mushaf.util.RecorderMediaHelper.PlaybackState
import app.quranhub.testutil.FakeRecordingPlayer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordingPlaybackTest {

    private val player = FakeRecordingPlayer()
    private val playback = RecordingPlayback { player }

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

        assertEquals(Playback(), playback.state.value)
    }

    @Test
    fun `togglePlay plays a paused recording`() {
        playback.load("aya.3gp")

        playback.togglePlay()

        assertTrue(player.playing)
    }

    @Test
    fun `the first play starts the time at zero`() {
        playback.load("aya.3gp")

        playback.togglePlay()

        assertEquals(Playback(playing = true, time = "0:00"), playback.state.value)
    }

    @Test
    fun `togglePlay pauses a playing recording`() {
        playback.load("aya.3gp")
        playback.togglePlay()

        playback.togglePlay()

        assertFalse(player.playing)
    }

    @Test
    fun `resuming keeps the time reached`() {
        playback.load("aya.3gp")
        playback.togglePlay()
        player.callback?.onUpdatedTime("0:03")
        playback.togglePlay()

        playback.togglePlay()

        assertEquals("0:03", playback.state.value?.time)
    }

    @Test
    fun `the player's duration and position show in the state`() {
        playback.load("aya.3gp")

        player.callback?.onGetMaxDuration(5000)
        player.callback?.onPositionChanged(1200)

        assertEquals(Playback(position = 1200, duration = 5000), playback.state.value)
    }

    @Test
    fun `completion rewinds and stops`() {
        playback.load("aya.3gp")
        playback.togglePlay()
        player.callback?.onPositionChanged(1200)

        player.callback?.onStateChanged(PlaybackState.COMPLETED)

        assertEquals(Playback(time = "0:00"), playback.state.value)
    }

    @Test
    fun `playing again after completion restarts the time at zero`() {
        playback.load("aya.3gp")
        playback.togglePlay()
        player.callback?.onUpdatedTime("0:05")
        player.callback?.onStateChanged(PlaybackState.COMPLETED)

        playback.togglePlay()

        assertEquals("0:00", playback.state.value?.time)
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
    fun `release unloads the recording`() {
        playback.load("aya.3gp")

        playback.release()

        assertNull(playback.state.value)
    }
}
