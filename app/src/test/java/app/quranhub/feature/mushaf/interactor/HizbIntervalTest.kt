package app.quranhub.feature.mushaf.interactor

import org.junit.Assert.assertEquals
import org.junit.Test

class HizbIntervalTest {

    @Test
    fun `first hizb of the first juz starts at hizb quarter 1`() {
        assertEquals(1, HizbInterval.start(selectedJuz = 1, selectedHizb = 1))
    }

    @Test
    fun `second hizb of the first juz starts at hizb quarter 5`() {
        assertEquals(5, HizbInterval.start(selectedJuz = 1, selectedHizb = 2))
    }

    @Test
    fun `each juz adds eight hizb quarters to the start`() {
        assertEquals(9, HizbInterval.start(selectedJuz = 2, selectedHizb = 1))
        assertEquals(89, HizbInterval.start(selectedJuz = 12, selectedHizb = 1))
    }

    @Test
    fun `second hizb starts four hizb quarters after the first hizb of the same juz`() {
        assertEquals(13, HizbInterval.start(selectedJuz = 2, selectedHizb = 2))
    }

    @Test
    fun `first hizb of the last juz starts at hizb quarter 233`() {
        assertEquals(233, HizbInterval.start(selectedJuz = 30, selectedHizb = 1))
    }

    @Test
    fun `second hizb of the last juz starts at hizb quarter 237`() {
        assertEquals(237, HizbInterval.start(selectedJuz = 30, selectedHizb = 2))
    }

    @Test
    fun `any hizb other than two is treated as the first hizb`() {
        assertEquals(
            HizbInterval.start(selectedJuz = 3, selectedHizb = 1),
            HizbInterval.start(selectedJuz = 3, selectedHizb = 0)
        )
    }

    @Test
    fun `hizb range covers four consecutive hizb quarters starting at the hizb start`() {
        assertEquals(1..4, HizbInterval.hizbRange(selectedJuz = 1, selectedHizb = 1))
        assertEquals(5..8, HizbInterval.hizbRange(selectedJuz = 1, selectedHizb = 2))
        assertEquals(9..12, HizbInterval.hizbRange(selectedJuz = 2, selectedHizb = 1))
    }

    @Test
    fun `hizb range of the last juz ends at hizb quarter 240`() {
        assertEquals(237..240, HizbInterval.hizbRange(selectedJuz = 30, selectedHizb = 2))
    }

    @Test
    fun `quarter id is the hizb start plus the zero based quarter`() {
        assertEquals(1, HizbInterval.quarterId(1, 1, 1))
        assertEquals(4, HizbInterval.quarterId(1, 1, 4))
        assertEquals(5, HizbInterval.quarterId(1, 2, 1))
        assertEquals(15, HizbInterval.quarterId(2, 2, 3))
    }

    @Test
    fun `quarter ids across all juz hizb and quarter combinations are exactly 1 to 240 and unique`() {
        val ids = (1..30).flatMap { juz ->
            (1..2).flatMap { hizb -> (1..4).map { quarter -> HizbInterval.quarterId(juz, hizb, quarter) } }
        }

        assertEquals(240, ids.size)
        assertEquals((1..240).toList(), ids.sorted())
    }

    @Test
    fun `quarter id stays inside the range of its hizb`() {
        val hizbRange = HizbInterval.hizbRange(selectedJuz = 17, selectedHizb = 2)

        assertEquals(hizbRange.first, HizbInterval.quarterId(17, 2, 1))
        assertEquals(hizbRange.last, HizbInterval.quarterId(17, 2, 4))
    }
}
