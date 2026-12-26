package app.quranhub.feature.mushaf.search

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
        assertEquals(7, SearchFilters().pickSura(7, juzSuras = emptyList()).sura)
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
    fun `a hizb cannot be picked without a juz`() {
        assertFalse(SearchFilters().canPickHizb)
    }

    @Test
    fun `a hizb can be picked once a juz is`() {
        assertTrue(SearchFilters(juz = 1).canPickHizb)
    }

    @Test
    fun `a quarter cannot be picked without a hizb`() {
        assertFalse(SearchFilters(juz = 1).canPickQuarter)
    }

    @Test
    fun `a quarter can be picked once a hizb is`() {
        assertTrue(SearchFilters(juz = 1, hizb = 2).canPickQuarter)
    }

    @Test
    fun `with a juz a sura option outside the juz suras keeps the filters`() {
        assertEquals(SearchFilters(juz = 2), SearchFilters(juz = 2).pickSura(0, juzSuras = emptyList()))
    }

    private val juzNames = listOf("Juz 1", "Juz 2")
    private val suraNames = listOf("Al-Fatiha", "Al-Baqarah", "Al-Imran")

    @Test
    fun `juz choices list all then every juz`() {
        assertEquals(listOf("All", "Juz 1", "Juz 2"), SearchFilters().juzChoices("All", juzNames).options)
    }

    @Test
    fun `juz choices select all without a juz`() {
        assertEquals("All", SearchFilters().juzChoices("All", juzNames).selected)
    }

    @Test
    fun `juz choices select the picked juz`() {
        assertEquals("Juz 2", SearchFilters(juz = 2).juzChoices("All", juzNames).selected)
    }

    @Test
    fun `without a juz sura choices list all then every sura`() {
        assertEquals(
            listOf("All", "Al-Fatiha", "Al-Baqarah", "Al-Imran"),
            SearchFilters().suraChoices("All", suraNames, juzSuras = emptyList()).options,
        )
    }

    @Test
    fun `with a juz sura choices list only the juz suras`() {
        assertEquals(
            listOf("Al-Baqarah", "Al-Imran"),
            SearchFilters(juz = 3).suraChoices("All", suraNames, juzSuras = listOf(2, 3)).options,
        )
    }

    @Test
    fun `sura choices select all without a sura`() {
        assertEquals("All", SearchFilters(juz = 3).suraChoices("All", suraNames, listOf(2, 3)).selected)
    }

    @Test
    fun `sura choices select the picked sura`() {
        assertEquals("Al-Imran", SearchFilters(juz = 3, sura = 3).suraChoices("All", suraNames, listOf(2, 3)).selected)
    }
}
