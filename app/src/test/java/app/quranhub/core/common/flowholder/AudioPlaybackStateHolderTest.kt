package app.quranhub.core.common.flowholder

import app.cash.turbine.test
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class AudioPlaybackStateHolderTest {

    @Before
    fun reset() = AudioPlaybackStateHolder.reset()

    @Test
    fun `nothing plays until the service says so`() {
        assertNull(AudioPlaybackStateHolder.playback.value)
    }

    @Test
    fun `an aya missing twice in a row is reported twice`() = runTest {
        AudioPlaybackStateHolder.missingAudio.test {
            AudioPlaybackStateHolder.reportMissingAudio(5)
            assertEquals(5, awaitItem())

            AudioPlaybackStateHolder.reportMissingAudio(5)
            assertEquals(5, awaitItem())
        }
    }

    @Test
    fun `missing audio is reported once, not to every new collector`() = runTest {
        AudioPlaybackStateHolder.reportMissingAudio(5)
        AudioPlaybackStateHolder.missingAudio.test { awaitItem() }

        AudioPlaybackStateHolder.missingAudio.test { expectNoEvents() }
    }
}
