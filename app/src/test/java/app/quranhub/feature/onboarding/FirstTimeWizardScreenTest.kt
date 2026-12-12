package app.quranhub.feature.onboarding

import org.junit.Assert.assertEquals
import org.junit.Test

class FirstTimeWizardScreenTest {

    private val options = listOf("English", "Español", "Français", "Bahasa Indonesia")

    @Test
    fun `empty query matches every option`() {
        assertEquals(listOf(0, 1, 2, 3), matchingOptionIndices(options, ""))
    }

    @Test
    fun `query matches options containing it ignoring case`() {
        assertEquals(listOf(0, 2), matchingOptionIndices(options, "IS"))
    }

    @Test
    fun `query matching nothing yields no options`() {
        assertEquals(emptyList<Int>(), matchingOptionIndices(options, "xyz"))
    }
}
