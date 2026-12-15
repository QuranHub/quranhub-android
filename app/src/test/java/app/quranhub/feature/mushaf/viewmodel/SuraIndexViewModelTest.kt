package app.quranhub.feature.mushaf.viewmodel

import app.quranhub.feature.mushaf.model.SuraIndexModelMapper
import app.quranhub.feature.mushaf.viewmodel.SuraIndexViewModel.SuraIndexUiState
import org.junit.Assert.assertEquals
import org.junit.Test

class SuraIndexViewModelTest {

    private val suras = listOf(" Al-Fatihah ", " Al-Baqarah ", " Al 'Imran ")
        .map { SuraIndexModelMapper(name = it) }
    private val state = SuraIndexUiState(loading = false, items = suras)

    @Test
    fun `an empty query matches every sura`() {
        assertEquals(suras, state.itemsMatching(""))
    }

    @Test
    fun `suras match a query contained in their name ignoring case`() {
        assertEquals(listOf(suras[1]), state.itemsMatching("baq"))
    }
}
