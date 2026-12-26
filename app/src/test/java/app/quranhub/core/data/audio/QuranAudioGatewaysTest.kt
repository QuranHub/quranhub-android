package app.quranhub.core.data.audio

import app.quranhub.core.data.model.SuraAudioCount
import org.junit.Assert.assertEquals
import org.junit.Test

class QuranAudioGatewaysTest {

    @Test
    fun `each reciter's suras are complete once all of their ayas are there`() {
        val counts = listOf(SuraAudioCount("a", 1, 7), SuraAudioCount("a", 2, 285), SuraAudioCount("b", 2, 286))

        assertEquals(
            mapOf("a" to mapOf(1 to true, 2 to false), "b" to mapOf(2 to true)),
            counts.byReciter(mapOf(1 to 7, 2 to 286)),
        )
    }
}
