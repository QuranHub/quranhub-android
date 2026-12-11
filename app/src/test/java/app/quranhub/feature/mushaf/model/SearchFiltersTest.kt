package app.quranhub.feature.mushaf.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchFiltersTest {

    private val filtered = SearchFilters(juz = 3, sura = 2, hizb = 1, quarter = 4)

    @Test
    fun `picking a juz clears the sura`() {
        assertEquals(0, filtered.pickJuz(5).sura)
    }

    @Test
    fun `picking another juz keeps the hizb and quarter`() {
        assertEquals(SearchFilters(juz = 5, sura = 0, hizb = 1, quarter = 4), filtered.pickJuz(5))
    }

    @Test
    fun `picking all juz clears every filter`() {
        assertEquals(SearchFilters(), filtered.pickJuz(0))
    }

    @Test
    fun `without a juz the sura option index is the sura number`() {
        assertEquals(7, SearchFilters().pickSura(7, juzSuras = null).sura)
    }

    @Test
    fun `with a juz the sura option index maps through the juz suras`() {
        assertEquals(3, SearchFilters(juz = 2).pickSura(1, juzSuras = listOf(2, 3)).sura)
    }

    @Test
    fun `picking a hizb keeps the quarter`() {
        assertEquals(4, filtered.pickHizb(2).quarter)
    }

    @Test
    fun `picking all hizbs clears the quarter`() {
        assertEquals(SearchFilters(juz = 3, sura = 2), filtered.pickHizb(0))
    }

    @Test
    fun `picking a quarter keeps the other filters`() {
        assertEquals(filtered.copy(quarter = 2), filtered.pickQuarter(2))
    }

    @Test
    fun `a hizb can be picked only once a juz is`() {
        assertFalse(SearchFilters().canPickHizb)
        assertTrue(SearchFilters(juz = 1).canPickHizb)
    }

    @Test
    fun `a quarter can be picked only once a hizb is`() {
        assertFalse(SearchFilters(juz = 1).canPickQuarter)
        assertTrue(SearchFilters(juz = 1, hizb = 2).canPickQuarter)
    }
}
