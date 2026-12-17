package app.quranhub.feature.mushaf

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import app.quranhub.R
import app.quranhub.feature.main.DrawerRobot
import app.quranhub.testutil.AppRule
import app.quranhub.testutil.TIMEOUT_MS
import app.quranhub.testutil.assertScreen
import app.quranhub.testutil.string

class ReaderRobot(private val rule: AppRule) {

    @OptIn(ExperimentalTestApi::class)
    fun assertPage(page: Int) = apply {
        rule.assertScreen("Reader")
        val description = rule.string(R.string.page_num, page.toString())
        rule.waitUntilExactlyOneExists(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, description), TIMEOUT_MS)
    }

    fun openDrawer(): DrawerRobot {
        rule.onNodeWithContentDescription(rule.string(R.string.menu)).performClick()
        return DrawerRobot(rule)
    }
}
