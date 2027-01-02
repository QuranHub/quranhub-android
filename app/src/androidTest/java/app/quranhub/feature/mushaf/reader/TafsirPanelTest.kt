package app.quranhub.feature.mushaf.reader

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import app.quranhub.core.ui.theme.QuranhubTheme
import app.quranhub.feature.mushaf.reader.MushafViewModel.MushafUiState
import app.quranhub.feature.mushaf.reader.MushafViewModel.TranslationPanel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class TafsirPanelTest {

    @get:Rule
    val compose = createComposeRule()

    private val restoration = StateRestorationTester(compose)
    private val title = compose.onNodeWithText("Al-Muyassar")
    private val text = compose.onNodeWithText("Tafsir", substring = true)
    private var panel by mutableStateOf(
        TranslationPanel(open = true, bookName = "Al-Muyassar", text = "Tafsir ".repeat(400))
    )

    @Before
    fun openPanel() {
        restoration.setContent {
            QuranhubTheme {
                MushafReaderScreen(
                    state = MushafUiState(
                        page = 1, portraitZoom = 1f, landscapeZoom = 1f, nightMode = false, translation = panel,
                    ),
                    showAudioPopup = false,
                    landscape = false,
                    onAction = {},
                    pager = {},
                )
            }
        }
        title.assertIsDisplayed()
    }

    @Test
    fun panel_closed_during_a_drag_survives_state_restoration() {
        closeDuringDrag()

        restoration.emulateSavedInstanceStateRestore()

        title.assertIsNotDisplayed()
    }

    @Test
    fun panel_closed_during_a_drag_opens_again() {
        closeDuringDrag()
        title.assertIsNotDisplayed()

        setOpen(true)

        title.assertIsDisplayed()
    }

    @Test
    fun expanded_panel_closes_during_a_drag() {
        expand()

        closeDuringDrag(by = 300f)

        title.assertIsNotDisplayed()
    }

    @Test
    fun expanded_panel_closes_while_its_text_scrolls() {
        expand()
        compose.mainClock.autoAdvance = false
        text.performTouchInput { swipeUp(startY = 900f, endY = 300f, durationMillis = 60) }
        repeat(3) { compose.mainClock.advanceTimeByFrame() }

        setOpen(false)
        compose.mainClock.advanceTimeBy(5_000)
        compose.mainClock.autoAdvance = true

        title.assertIsNotDisplayed()
    }

    @Test
    fun scrolling_the_text_on_does_not_bring_a_closed_panel_back() {
        text.performTouchInput {
            down(topCenter)
            moveBy(Offset(0f, -50f))
        }
        setOpen(false)
        text.performTouchInput {
            repeat(5) { moveBy(Offset(0f, -100f)) }
            up()
        }

        title.assertIsNotDisplayed()
    }

    @Test
    fun expanded_panel_stays_expanded_after_state_restoration() {
        val peekTop = title.getBoundsInRoot().top
        expand()
        val expandedTop = title.getBoundsInRoot().top

        restoration.emulateSavedInstanceStateRestore()

        assertNotEquals(peekTop, expandedTop)
        assertEquals(expandedTop, title.getBoundsInRoot().top)
    }

    private fun expand() {
        title.performTouchInput { swipeUp(endY = -1500f) }
        compose.waitForIdle()
    }

    private fun closeDuringDrag(by: Float = -300f) {
        title.performTouchInput {
            down(center)
            moveBy(Offset(0f, by))
        }
        setOpen(false)
        title.performTouchInput { up() }
    }

    private fun setOpen(open: Boolean) = compose.runOnUiThread { panel = panel.copy(open = open) }
}
