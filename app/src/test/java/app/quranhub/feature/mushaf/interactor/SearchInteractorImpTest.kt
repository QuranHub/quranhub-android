package app.quranhub.feature.mushaf.interactor

import app.quranhub.core.data.local.db.MushafDatabase
import app.quranhub.core.data.model.SearchModel
import app.quranhub.testutil.DatabaseSingletonsRule
import app.quranhub.testutil.robolectricApplication
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Search through the real mushaf asset: the SQL filters plus the hezb/quarter interval
 * arithmetic of [SearchInteractorImp]. Hizb quarter `n` of juz `j` is quarter id `(j-1)*8 + n`
 * (hezb 2 starts 4 quarters later), which the expectations below are derived from independently.
 */
@RunWith(RobolectricTestRunner::class)
class SearchInteractorImpTest {

    @get:Rule
    val singletons = DatabaseSingletonsRule()

    private val interactor by lazy { SearchInteractorImp(robolectricApplication()) }

    private val term = "الله"

    /** Aya id range of every hizb quarter, straight from the asset. */
    private suspend fun quarterRanges(): Map<Int, IntRange> =
        MushafDatabase.getInstance(robolectricApplication()).hizbQuarterDao.getAll()
            .associate { it.id to it.ayaFrom..it.ayaTo }

    private suspend fun quarterRange(id: Int): IntRange = quarterRanges().getValue(id)

    private fun List<SearchModel>.ids() = map { it.id }.toSet()

    @Test
    fun `results are tagged with the hezb and quarter of the quarter holding their aya`() = runTest {
        val results = interactor.searchAya(term)

        // Explicit anchors, not derived from the production formula: (quarter id) to (hezb, quarter).
        // Quarters 1-4 are hezb 1 of juz 1, 5-8 hezb 2 of juz 1, 9-12 hezb 1 of juz 2, 13-16 hezb 2 of juz 2.
        val expected = mapOf(
            1 to (1 to 1), 4 to (1 to 4), 5 to (2 to 1), 8 to (2 to 4),
            9 to (1 to 1), 12 to (1 to 4), 13 to (2 to 1), 16 to (2 to 4)
        )
        expected.forEach { (quarterId, tag) ->
            val inQuarter = results.filter { it.id in quarterRange(quarterId) }
            assertTrue("no match in quarter $quarterId", inQuarter.isNotEmpty())
            assertEquals(
                "quarter $quarterId",
                inQuarter.map { it.id to tag }.toSet(),
                inQuarter.map { it.id to (it.hezb to it.quarter) }.toSet()
            )
        }
    }

    @Test
    fun `searching in a sura returns only that sura`() = runTest {
        val results = interactor.searchAyaInSura(term, 2)

        assertTrue(results.isNotEmpty())
        assertTrue(results.all { it.sura == 2 })
        assertEquals(interactor.searchAya(term).filter { it.sura == 2 }.ids(), results.ids())
    }

    @Test
    fun `searching in a juz returns only that juz`() = runTest {
        val results = interactor.searchAyaInGuz(term, 3)

        assertTrue(results.isNotEmpty())
        assertTrue(results.all { it.juz == 3 })
    }

    @Test
    fun `searching with sura and juz returns their intersection`() = runTest {
        val results = interactor.searchWithSuraAndJuz(term, selectedSura = 2, selectedJuz = 1)

        assertTrue(results.isNotEmpty())
        assertTrue(results.all { it.sura == 2 && it.juz == 1 })
    }

    @Test
    fun `hezb 1 of a juz covers the first four quarters of that juz`() = runTest {
        // Juz 2 starts at quarter 9, so its first hezb is quarters 9..12.
        val results = interactor.searchWithSuraAndJuzAndHizb(term, selectedSura = 0, selectedJuz = 2, selectedHezb = 1)

        val range = quarterRange(9).first..quarterRange(12).last
        assertTrue(results.isNotEmpty())
        assertTrue(results.all { it.juz == 2 && it.id in range && it.hezb == 1 })
    }

    @Test
    fun `hezb 2 of a juz covers the last four quarters of that juz`() = runTest {
        val results = interactor.searchWithSuraAndJuzAndHizb(term, selectedSura = 0, selectedJuz = 2, selectedHezb = 2)

        val range = quarterRange(13).first..quarterRange(16).last
        assertTrue(results.isNotEmpty())
        assertTrue(results.all { it.juz == 2 && it.id in range && it.hezb == 2 })
    }

    @Test
    fun `the two hezbs of a juz together hold every match in that juz`() = runTest {
        val hezb1 = interactor.searchWithSuraAndJuzAndHizb(term, 0, selectedJuz = 5, selectedHezb = 1)
        val hezb2 = interactor.searchWithSuraAndJuzAndHizb(term, 0, selectedJuz = 5, selectedHezb = 2)

        assertEquals(interactor.searchAyaInGuz(term, 5).ids(), hezb1.ids() + hezb2.ids())
        assertTrue((hezb1.ids() intersect hezb2.ids()).isEmpty())
    }

    @Test
    fun `hezb search with a sura keeps both the sura and the hezb interval`() = runTest {
        val results = interactor.searchWithSuraAndJuzAndHizb(term, selectedSura = 2, selectedJuz = 1, selectedHezb = 2)

        // Juz 1 hezb 2 is quarters 5..8; sura 2 (Al-Baqarah) runs through juz 1 and 2.
        val range = quarterRange(5).first..quarterRange(8).last
        assertTrue(results.isNotEmpty())
        assertTrue(results.all { it.sura == 2 && it.juz == 1 && it.id in range })
    }

    @Test
    fun `a quarter search keeps only that one quarter`() = runTest {
        // Juz 2, hezb 2, quarter 3 is quarter id (2-1)*8 + 4 + 3 = 15.
        val results = interactor.searchWithSuraAndJuzAndHizbQuarter(
            term, selectedSura = 0, selectedJuz = 2, selectedHezb = 2, selectedQuarter = 3
        )

        assertTrue(results.isNotEmpty())
        assertTrue(results.all { it.id in quarterRange(15) && it.hezb == 2 && it.quarter == 3 })
    }

    @Test
    fun `a quarter search with a sura also filters by the sura`() = runTest {
        val results = interactor.searchWithSuraAndJuzAndHizbQuarter(
            term, selectedSura = 2, selectedJuz = 1, selectedHezb = 1, selectedQuarter = 4
        )

        // Juz 1 hezb 1 quarter 4 is quarter id 4; Al-Baqarah starts in quarter 1 and spans it.
        assertTrue(results.isNotEmpty())
        assertTrue(results.all { it.sura == 2 && it.id in quarterRange(4) && it.quarter == 4 })
    }

    @Test
    fun `the quarters of one hezb are disjoint and together equal the hezb`() = runTest {
        val perQuarter = (1..4).map {
            interactor.searchWithSuraAndJuzAndHizbQuarter(term, 0, selectedJuz = 4, selectedHezb = 1, selectedQuarter = it).ids()
        }
        val hezb = interactor.searchWithSuraAndJuzAndHizb(term, 0, selectedJuz = 4, selectedHezb = 1).ids()

        assertEquals(hezb, perQuarter.reduce { a, b -> a + b })
        assertEquals(hezb.size, perQuarter.sumOf { it.size })
    }

    @Test
    fun `the suras of a chapter come from the mushaf asset`() = runTest {
        assertEquals(listOf(1, 2), interactor.getSurasInChapter(1).first().sorted())
    }
}
