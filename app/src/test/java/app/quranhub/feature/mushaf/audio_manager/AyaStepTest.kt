package app.quranhub.feature.mushaf.audio_manager

import app.quranhub.core.data.Constants
import app.quranhub.feature.mushaf.audio_manager.AyaStep.ToAya
import app.quranhub.feature.mushaf.audio_manager.AyaStep.ToPage
import org.junit.Assert.assertEquals
import org.junit.Test

class AyaStepTest {

    private val lastPage = Constants.Quran.NUM_OF_PAGES

    @Test
    fun `forward from a middle aya moves to the next aya on the page`() {
        assertEquals(ToAya(4), AyaStep.of(page = 10, index = 3, ayaCount = 8, forward = true))
    }

    @Test
    fun `backward from a middle aya moves to the previous aya on the page`() {
        assertEquals(ToAya(2), AyaStep.of(page = 10, index = 3, ayaCount = 8, forward = false))
    }

    @Test
    fun `forward from the last aya turns to the next page`() {
        assertEquals(ToPage(11), AyaStep.of(page = 10, index = 7, ayaCount = 8, forward = true))
    }

    @Test
    fun `backward from the first aya turns to the previous page`() {
        assertEquals(ToPage(9), AyaStep.of(page = 10, index = 0, ayaCount = 8, forward = false))
    }

    @Test
    fun `forward from the last aya of the last page stays put`() {
        assertEquals(AyaStep.None, AyaStep.of(page = lastPage, index = 5, ayaCount = 6, forward = true))
    }

    @Test
    fun `backward from the first aya of page one stays put`() {
        assertEquals(AyaStep.None, AyaStep.of(page = 1, index = 0, ayaCount = 7, forward = false))
    }

    @Test
    fun `a page without loaded ayas stays put`() {
        assertEquals(AyaStep.None, AyaStep.of(page = 10, index = 0, ayaCount = 0, forward = true))
    }
}
