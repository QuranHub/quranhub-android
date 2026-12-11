package app.quranhub.core.common.flowholder

import app.cash.turbine.test
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test

class AudioPlaybackStateHolderTest {

    @Before
    fun setUp() {
        AudioPlaybackStateHolder.reset()
    }

    @Test
    fun `delivers every update even when the same state repeats`() = runTest {
        AudioPlaybackStateHolder.state.test {
            // Initial state replayed on subscription
            assertEquals(AudioPlaybackUpdate(AudioPlaybackState.STOPPED, 0L), awaitItem())

            AudioPlaybackStateHolder.update(AudioPlaybackState.NOT_DOWNLOADED)
            assertEquals(AudioPlaybackUpdate(AudioPlaybackState.NOT_DOWNLOADED, 1L), awaitItem())

            // A plain StateFlow would conflate this equal state; the sequence number prevents that.
            AudioPlaybackStateHolder.update(AudioPlaybackState.NOT_DOWNLOADED)
            assertEquals(AudioPlaybackUpdate(AudioPlaybackState.NOT_DOWNLOADED, 2L), awaitItem())

            AudioPlaybackStateHolder.update(AudioPlaybackState.PLAYING)
            assertEquals(AudioPlaybackUpdate(AudioPlaybackState.PLAYING, 3L), awaitItem())
        }
    }

    @Test
    fun `latest update is available to late collectors`() = runTest {
        AudioPlaybackStateHolder.update(AudioPlaybackState.PAUSED)

        AudioPlaybackStateHolder.state.test {
            assertEquals(AudioPlaybackState.PAUSED, awaitItem().state)
        }
    }

    @Test
    fun `reset returns to STOPPED with sequence zero`() = runTest {
        AudioPlaybackStateHolder.update(AudioPlaybackState.PLAYING)

        AudioPlaybackStateHolder.reset()

        AudioPlaybackStateHolder.state.test {
            assertEquals(AudioPlaybackUpdate(AudioPlaybackState.STOPPED, 0L), awaitItem())
        }
    }

    @Test
    fun `a new process reports no audio playing whatever the last session left behind`() {
        AudioPlaybackStateHolder.audioPlaying = true
        AudioPlaybackStateHolder.serviceRunning = true

        AudioPlaybackStateHolder.reset()

        assertFalse(AudioPlaybackStateHolder.audioPlaying)
        assertFalse(AudioPlaybackStateHolder.serviceRunning)
    }
}
