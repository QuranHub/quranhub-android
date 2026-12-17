package app.quranhub.feature.mushaf

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import app.quranhub.testutil.AppRule
import app.quranhub.testutil.TIMEOUT_MS

class SearchRobot(private val rule: AppRule) {

    /** Searches for [query], which must match exactly one aya, and opens that aya. */
    @OptIn(ExperimentalTestApi::class)
    fun openOnlyResult(query: String) {
        rule.onNode(hasSetTextAction()).performTextInput(query)
        val result = hasText(query, substring = true) and !hasSetTextAction()
        rule.waitUntilExactlyOneExists(result, TIMEOUT_MS)
        rule.onNode(result).performClick()
    }
}
