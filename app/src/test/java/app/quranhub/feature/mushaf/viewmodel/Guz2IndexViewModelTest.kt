package app.quranhub.feature.mushaf.viewmodel

import app.quranhub.core.data.model.HizbQuarterDataModel
import app.quranhub.feature.mushaf.viewmodel.Guz2IndexViewModel.Companion.ALL_JUZ
import app.quranhub.feature.mushaf.viewmodel.Guz2IndexViewModel.JuzIndexUiState
import org.junit.Assert.assertEquals
import org.junit.Test

class Guz2IndexViewModelTest {

    private fun quarter(juz: Int, startPage: Int) = HizbQuarterDataModel(
        suraNumber = 1, ayaNumber = 1, ayaText = "", startPage = startPage, endPage = startPage,
        juz = juz, hizb = 1, quarter = 1
    )

    private val state = JuzIndexUiState(
        loading = false,
        items = listOf(quarter(juz = 1, startPage = 1), quarter(juz = 2, startPage = 22), quarter(juz = 2, startPage = 24)),
    )

    @Test
    fun `all juz lists every quarter`() {
        assertEquals(listOf(0, 1, 2), state.itemsInJuz(ALL_JUZ).map { it.index })
    }

    @Test
    fun `one juz lists its quarters with their index in the whole index`() {
        assertEquals(listOf(1, 2), state.itemsInJuz(2).map { it.index })
    }
}
