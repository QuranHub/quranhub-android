package app.quranhub.feature.mushaf.interactor

import app.quranhub.core.data.local.entity.HizbQuarter
import app.quranhub.core.data.model.SearchModel
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class HizbQuarterSearchMapperTest {

    /** One aya per hizb-quarter: hizb-quarter `n` covers only aya `n * 10`. */
    private val sparseQuarters = (1..240).map { HizbQuarter(id = it, ayaFrom = it * 10, ayaTo = it * 10) }

    private suspend fun map(ayaId: Int, quarters: List<HizbQuarter> = sparseQuarters): SearchModel =
        HizbQuarterSearchMapper.attachHizbQuarters(listOf(SearchModel(id = ayaId)), quarters).single()

    @Test
    fun `hizb quarter 1 maps to hizb 1 quarter 1`() = runTest {
        val model = map(ayaId = 10)

        assertEquals(1, model.hizb)
        assertEquals(1, model.quarter)
    }

    @Test
    fun `hizb quarter 4 maps to hizb 1 quarter 4`() = runTest {
        val model = map(ayaId = 40)

        assertEquals(1, model.hizb)
        assertEquals(4, model.quarter)
    }

    @Test
    fun `hizb quarter 5 maps to hizb 2 quarter 1`() = runTest {
        val model = map(ayaId = 50)

        assertEquals(2, model.hizb)
        assertEquals(1, model.quarter)
    }

    @Test
    fun `hizb quarter 8 maps to hizb 2 quarter 4`() = runTest {
        val model = map(ayaId = 80)

        assertEquals(2, model.hizb)
        assertEquals(4, model.quarter)
    }

    @Test
    fun `hizb quarter 9 starts the next juz with hizb 3 quarter 1`() = runTest {
        val model = map(ayaId = 90)

        assertEquals(3, model.hizb)
        assertEquals(1, model.quarter)
    }

    @Test
    fun `last hizb quarter 240 maps to hizb 60 quarter 4`() = runTest {
        val model = map(ayaId = 2400)

        assertEquals(60, model.hizb)
        assertEquals(4, model.quarter)
    }

    @Test
    fun `every aya inside a hizb quarter range gets that hizb quarter`() = runTest {
        val quarters = listOf(HizbQuarter(id = 6, ayaFrom = 100, ayaTo = 105))
        val models = listOf(SearchModel(id = 100), SearchModel(id = 103), SearchModel(id = 105))

        val mapped = HizbQuarterSearchMapper.attachHizbQuarters(models, quarters)

        assertEquals(listOf(2, 2, 2), mapped.map { it.hizb })
        assertEquals(listOf(2, 2, 2), mapped.map { it.quarter })
    }

    @Test
    fun `aya just outside a hizb quarter range is not assigned to it`() = runTest {
        val quarters = listOf(
            HizbQuarter(id = 1, ayaFrom = 1, ayaTo = 100),
            HizbQuarter(id = 2, ayaFrom = 101, ayaTo = 200)
        )

        val last = map(ayaId = 100, quarters)
        val first = map(ayaId = 101, quarters)

        assertEquals(1, last.quarter)
        assertEquals(2, first.quarter)
    }

    @Test
    fun `results keep their order and are returned in the same list`() = runTest {
        val models = listOf(SearchModel(id = 90), SearchModel(id = 10), SearchModel(id = 50))

        val mapped = HizbQuarterSearchMapper.attachHizbQuarters(models, sparseQuarters)

        assertSame(models, mapped)
        assertEquals(listOf(90, 10, 50), mapped.map { it.id })
        assertEquals(listOf(3, 1, 2), mapped.map { it.hizb })
    }

    @Test
    fun `other search model fields are left untouched`() = runTest {
        val model = SearchModel(id = 10, sura = 2, pureText = "pure", text = "text", page = 7, suraAya = 3, juz = 1)

        val mapped = HizbQuarterSearchMapper.attachHizbQuarters(listOf(model), sparseQuarters).single()

        assertEquals(SearchModel(10, 2, "pure", "text", 7, 3, 1, hizb = 1, quarter = 1), mapped)
    }

    @Test
    fun `empty search results stay empty`() = runTest {
        val mapped = HizbQuarterSearchMapper.attachHizbQuarters(emptyList(), sparseQuarters)

        assertEquals(emptyList<SearchModel>(), mapped)
    }

    @Test
    fun `with no hizb quarter ranges a result gets hizb 1 and quarter 0`() = runTest {
        val model = map(ayaId = 10, quarters = emptyList())

        assertEquals(1, model.hizb)
        assertEquals(0, model.quarter)
    }

    @Test
    fun `aya not covered by any range gets hizb 1 and quarter 0`() = runTest {
        val model = map(ayaId = 11)

        assertEquals(1, model.hizb)
        assertEquals(0, model.quarter)
    }

    /**
     * Defensive, unreachable today: aya ids come from the Mushaf database and are always in
     * 1..6236. Pinned so a future change that lets other ids through is noticed; whether such ids
     * should be skipped or rejected is a product decision.
     */
    @Test
    fun `KNOWN ISSUE aya id above the Quran size throws instead of being skipped`() = runTest {
        val failure = runCatching { map(ayaId = 6237) }.exceptionOrNull()

        assertTrue(failure is ArrayIndexOutOfBoundsException)
    }
}
