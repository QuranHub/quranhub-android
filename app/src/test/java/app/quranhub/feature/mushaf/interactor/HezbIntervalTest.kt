package app.quranhub.feature.mushaf.interactor

import org.junit.Assert.assertEquals
import org.junit.Test

class HezbIntervalTest {

    @Test
    fun `first hezb of the first juz starts at hizb quarter 1`() {
        assertEquals(1, HezbInterval.start(selectedJuz = 1, selectedHezb = 1))
    }

    @Test
    fun `second hezb of the first juz starts at hizb quarter 5`() {
        assertEquals(5, HezbInterval.start(selectedJuz = 1, selectedHezb = 2))
    }

    @Test
    fun `each juz adds eight hizb quarters to the start`() {
        assertEquals(9, HezbInterval.start(selectedJuz = 2, selectedHezb = 1))
        assertEquals(89, HezbInterval.start(selectedJuz = 12, selectedHezb = 1))
    }

    @Test
    fun `second hezb starts four hizb quarters after the first hezb of the same juz`() {
        assertEquals(13, HezbInterval.start(selectedJuz = 2, selectedHezb = 2))
    }

    @Test
    fun `first hezb of the last juz starts at hizb quarter 233`() {
        assertEquals(233, HezbInterval.start(selectedJuz = 30, selectedHezb = 1))
    }

    @Test
    fun `second hezb of the last juz starts at hizb quarter 237`() {
        assertEquals(237, HezbInterval.start(selectedJuz = 30, selectedHezb = 2))
    }

    @Test
    fun `any hezb other than two is treated as the first hezb`() {
        assertEquals(
            HezbInterval.start(selectedJuz = 3, selectedHezb = 1),
            HezbInterval.start(selectedJuz = 3, selectedHezb = 0)
        )
    }

    @Test
    fun `hezb range covers four consecutive hizb quarters starting at the hezb start`() {
        assertEquals(1..4, HezbInterval.hezbRange(selectedJuz = 1, selectedHezb = 1))
        assertEquals(5..8, HezbInterval.hezbRange(selectedJuz = 1, selectedHezb = 2))
        assertEquals(9..12, HezbInterval.hezbRange(selectedJuz = 2, selectedHezb = 1))
    }

    @Test
    fun `hezb range of the last juz ends at hizb quarter 240`() {
        assertEquals(237..240, HezbInterval.hezbRange(selectedJuz = 30, selectedHezb = 2))
    }

    @Test
    fun `quarter id is the hezb start plus the zero based quarter`() {
        assertEquals(1, HezbInterval.quarterId(1, 1, 1))
        assertEquals(4, HezbInterval.quarterId(1, 1, 4))
        assertEquals(5, HezbInterval.quarterId(1, 2, 1))
        assertEquals(15, HezbInterval.quarterId(2, 2, 3))
    }

    @Test
    fun `quarter ids across all juz hezb and quarter combinations are exactly 1 to 240 and unique`() {
        val ids = (1..30).flatMap { juz ->
            (1..2).flatMap { hezb -> (1..4).map { quarter -> HezbInterval.quarterId(juz, hezb, quarter) } }
        }

        assertEquals(240, ids.size)
        assertEquals((1..240).toList(), ids.sorted())
    }

    @Test
    fun `quarter id stays inside the range of its hezb`() {
        val hezbRange = HezbInterval.hezbRange(selectedJuz = 17, selectedHezb = 2)

        assertEquals(hezbRange.first, HezbInterval.quarterId(17, 2, 1))
        assertEquals(hezbRange.last, HezbInterval.quarterId(17, 2, 4))
    }
}
