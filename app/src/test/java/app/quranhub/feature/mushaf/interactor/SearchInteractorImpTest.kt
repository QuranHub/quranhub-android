package app.quranhub.feature.mushaf.interactor

import app.quranhub.core.data.local.entity.HizbQuarter
import app.quranhub.core.data.model.SearchModel
import app.quranhub.testutil.FakeAyaDao
import app.quranhub.testutil.FakeHizbQuarterDao
import app.quranhub.testutil.fakeApplication
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Which search query [SearchInteractorImp] runs, with which hizb quarter interval, and how it tags
 * the results. Hizb quarter `n` of juz `j` is quarter id `(j-1)*8 + n` (hezb 2 starts 4 quarters
 * later); the expected ids below are worked out by hand from that rule.
 */
class SearchInteractorImpTest {

    private val term = "الله"

    // Quarter 1 holds ayas 1..10, quarter 6 (juz 1, hezb 2, quarter 2) holds ayas 11..20.
    private val ayaDao = FakeAyaDao()
    private val interactor = SearchInteractorImp(
        fakeApplication(),
        ayaDao,
        FakeHizbQuarterDao(quarters = listOf(HizbQuarter(1, 1, 10), HizbQuarter(6, 11, 20)))
    )

    @Test
    fun `results are tagged with the hezb and quarter of the quarter holding their aya`() = runTest {
        ayaDao.searchResults = listOf(SearchModel(id = 5), SearchModel(id = 15))

        val results = interactor.searchAya(term)

        assertEquals(listOf(5 to (1 to 1), 15 to (2 to 2)), results.map { it.id to (it.hezb to it.quarter) })
    }

    @Test
    fun `a plain search searches the whole mushaf`() = runTest {
        interactor.searchAya(term)

        assertEquals(listOf(listOf("simple", term)), ayaDao.searchCalls)
    }

    @Test
    fun `searching in a sura searches that sura`() = runTest {
        interactor.searchAyaInSura(term, 2)

        assertEquals(listOf(listOf("sura", term, 2)), ayaDao.searchCalls)
    }

    @Test
    fun `searching in a juz searches that juz`() = runTest {
        interactor.searchAyaInGuz(term, 3)

        assertEquals(listOf(listOf("juz", term, 3)), ayaDao.searchCalls)
    }

    @Test
    fun `searching with sura and juz searches their intersection`() = runTest {
        interactor.searchWithSuraAndJuz(term, selectedSura = 2, selectedJuz = 1)

        assertEquals(listOf(listOf("suraJuz", term, 2, 1)), ayaDao.searchCalls)
    }

    @Test
    fun `hezb 1 of a juz covers the first four quarters of that juz`() = runTest {
        interactor.searchWithSuraAndJuzAndHizb(term, selectedSura = 0, selectedJuz = 2, selectedHezb = 1)

        assertEquals(listOf(listOf("juzHezb", term, 2, 9, 12)), ayaDao.searchCalls)
    }

    @Test
    fun `hezb 2 of a juz covers the last four quarters of that juz`() = runTest {
        interactor.searchWithSuraAndJuzAndHizb(term, selectedSura = 0, selectedJuz = 2, selectedHezb = 2)

        assertEquals(listOf(listOf("juzHezb", term, 2, 13, 16)), ayaDao.searchCalls)
    }

    @Test
    fun `hezb search with a sura keeps both the sura and the hezb interval`() = runTest {
        interactor.searchWithSuraAndJuzAndHizb(term, selectedSura = 2, selectedJuz = 1, selectedHezb = 2)

        assertEquals(listOf(listOf("suraJuzHezb", term, 2, 1, 5, 8)), ayaDao.searchCalls)
    }

    @Test
    fun `a quarter search keeps only that one quarter`() = runTest {
        interactor.searchWithSuraAndJuzAndHizbQuarter(
            term, selectedSura = 0, selectedJuz = 2, selectedHezb = 2, selectedQuarter = 3
        )

        assertEquals(listOf(listOf("juzHezb", term, 2, 15, 15)), ayaDao.searchCalls)
    }

    @Test
    fun `a quarter search with a sura also filters by the sura`() = runTest {
        interactor.searchWithSuraAndJuzAndHizbQuarter(
            term, selectedSura = 2, selectedJuz = 1, selectedHezb = 1, selectedQuarter = 4
        )

        assertEquals(listOf(listOf("suraJuzHezb", term, 2, 1, 4, 4)), ayaDao.searchCalls)
    }

    @Test
    fun `the suras of a chapter come from the mushaf`() = runTest {
        ayaDao.surasByJuz[1] = listOf(1, 2)

        assertEquals(listOf(1, 2), interactor.getSurasInChapter(1).first())
    }
}
