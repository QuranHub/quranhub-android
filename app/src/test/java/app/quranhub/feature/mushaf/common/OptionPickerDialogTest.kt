package app.quranhub.feature.mushaf.common

import org.junit.Assert.assertEquals
import org.junit.Test

class OptionPickerDialogTest {

    private val options = listOf("Al-Fatiha", "Al-Baqara", "Al-Imran")

    @Test
    fun `filterOptions keeps every option for an empty query`() {
        assertEquals(options, filterOptions(options, "").map { it.value })
    }

    @Test
    fun `filterOptions keeps the options containing the query ignoring case`() {
        assertEquals(listOf("Al-Baqara"), filterOptions(options, "baq").map { it.value })
    }

    @Test
    fun `filterOptions keeps each option's index in the full list`() {
        assertEquals(listOf(2), filterOptions(options, "imran").map { it.index })
    }
}
