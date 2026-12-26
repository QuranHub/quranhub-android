package app.quranhub.feature.mushaf.index

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import app.quranhub.R
import app.quranhub.feature.main.MainActivity
import app.quranhub.feature.mushaf.reader.ReaderRobot
import app.quranhub.testutil.SeedRule
import app.quranhub.testutil.TIMEOUT_MS
import app.quranhub.testutil.assertScreen
import app.quranhub.testutil.onboarded
import app.quranhub.testutil.string
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain

class IndexTest {

    private val app = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(SeedRule(::onboarded)).around(app)

    private val reader = ReaderRobot(app)

    private fun openIndex() {
        reader.assertPage(1).openDrawer().open(R.string.fehris_menu)
        app.assertScreen("Index")
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun sura_opens_its_first_page() {
        openIndex()
        val suraName = app.activity.resources.getStringArray(R.array.sura_name)[2]
        app.waitUntilExactlyOneExists(hasText(suraName, substring = true), TIMEOUT_MS)

        app.onNodeWithText(suraName, substring = true).performClick()

        reader.assertPage(50)
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun juz_opens_its_first_page() {
        openIndex()
        app.onNodeWithText(app.string(R.string.guz2_index), ignoreCase = true).performClick()
        val juzName = hasText(app.activity.resources.getStringArray(R.array.agza2_name)[1])
        app.waitUntilExactlyOneExists(hasScrollToNodeAction(), TIMEOUT_MS)
        app.onNode(hasScrollToNodeAction()).performScrollToNode(juzName)

        // Every hizb of the juz repeats its name; the first is where the juz starts.
        app.onAllNodes(juzName).onFirst().performClick()

        reader.assertPage(22)
    }
}
