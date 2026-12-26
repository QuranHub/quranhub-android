package app.quranhub.feature.mushaf.search

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import app.quranhub.testutil.AppRule
import app.quranhub.testutil.TIMEOUT_MS

class SearchRobot(private val rule: AppRule) {

    /** Searches for [query], which must match exactly one aya, and opens that aya. */
    fun openOnlyResult(query: String) {
        rule.onNode(hasSetTextAction()).performTextInput(query)
        assertOnlyResult(query)
        rule.onNode(result(query)).performClick()
    }

    /** Waits until [query] is in the search field and its only result is listed. */
    @OptIn(ExperimentalTestApi::class)
    fun assertOnlyResult(query: String) = apply {
        rule.waitUntilExactlyOneExists(hasSetTextAction() and hasText(query), TIMEOUT_MS)
        rule.waitUntilExactlyOneExists(result(query), TIMEOUT_MS)
    }

    private fun result(query: String) = hasText(query, substring = true) and !hasSetTextAction()
}
