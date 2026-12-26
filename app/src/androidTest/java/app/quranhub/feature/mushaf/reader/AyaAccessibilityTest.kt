package app.quranhub.feature.mushaf.reader

import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.waitUntilExactlyOneExists
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.quranhub.R
import app.quranhub.core.data.Constants
import app.quranhub.core.data.local.prefs.AppPreferencesManager
import app.quranhub.feature.main.MainActivity
import app.quranhub.testutil.SeedRule
import app.quranhub.testutil.TIMEOUT_MS
import app.quranhub.testutil.onboardedOnPage
import app.quranhub.testutil.string
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

/** Reads the tree TalkBack gets, which leaves out nodes that `onNode` still finds. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class AyaAccessibilityTest {

    private val app = createAndroidComposeRule<MainActivity>()

    // In this recitation, short ayas of the page lie between the lines of longer ones.
    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(SeedRule { context ->
        onboardedOnPage(346)(context)
        AppPreferencesManager.persistRecitationSetting(context, Constants.Recitation.WARSH_ID)
    }).around(app)

    @Test
    fun talkback_gets_every_aya_of_a_page_in_order() {
        ReaderRobot(app).assertPage(346)

        app.waitUntil(TIMEOUT_MS) { nodes().mapNotNull { it.ayaNumber() } == (60..74).toList() }
        // Compose puts nodes with and without children in separate reading orders.
        assertTrue(nodes().filter { it.ayaNumber() != null }.all { it.childCount > 0 })
    }

    @Test
    fun an_aya_does_not_stretch_over_its_neighbors() {
        val aya = hasText("Verse 65, ", substring = true)
        app.waitUntilExactlyOneExists(aya, TIMEOUT_MS)

        val node = app.onNode(aya).fetchSemanticsNode()

        assertEquals(node.boundsInRoot, node.touchBoundsInRoot)
    }

    @Test
    fun an_aya_keeps_its_other_lines_when_the_screen_cuts_a_zoomed_page() {
        ReaderRobot(app).assertPage(346)

        repeat(6) { app.onNodeWithContentDescription(app.string(R.string.tooltip_zoom_in_quran_page)).performClick() }

        // Aya 71 starts on one line, fills the next and ends on a third.
        app.waitUntil(TIMEOUT_MS) { nodes().any { it.ayaNumber() == 71 && it.childCount == 3 } }
    }

    private fun nodes(): List<AccessibilityNodeInfo> =
        InstrumentationRegistry.getInstrumentation().uiAutomation.rootInActiveWindow?.withDescendants().orEmpty()

    private fun AccessibilityNodeInfo.withDescendants(): List<AccessibilityNodeInfo> =
        listOf(this) + (0 until childCount).flatMap { getChild(it)?.withDescendants().orEmpty() }

    private fun AccessibilityNodeInfo.ayaNumber() = text?.let { AYA.find(it) }?.groupValues?.get(1)?.toInt()

    private companion object {
        val AYA = Regex("Verse (\\d+), ")
    }
}
