package app.quranhub.feature.mushaf.reader

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import app.quranhub.R
import app.quranhub.core.common.util.LocaleUtils.formatNumber
import app.quranhub.feature.main.DrawerRobot
import app.quranhub.feature.mushaf.search.SearchRobot
import app.quranhub.testutil.AppRule
import app.quranhub.testutil.TIMEOUT_MS
import app.quranhub.testutil.assertScreen
import app.quranhub.testutil.string

class ReaderRobot(private val rule: AppRule) {

    private val seekBar = SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress)

    private fun pager(page: Int) =
        SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, rule.string(R.string.page_num, formatNumber(page)))

    @OptIn(ExperimentalTestApi::class)
    fun assertPage(page: Int) = apply {
        rule.assertScreen("Reader")
        rule.waitUntilExactlyOneExists(pager(page), TIMEOUT_MS)
    }

    /** The pager is right to left, so the next page comes in from the left. */
    fun swipeToNextPage(from: Int) = apply {
        rule.onNode(pager(from)).performTouchInput { swipeRight() }
        rule.waitForIdle()
    }

    fun swipeToPreviousPage(from: Int) = apply {
        rule.onNode(pager(from)).performTouchInput { swipeLeft() }
        rule.waitForIdle()
    }

    fun seekTo(page: Int) = apply {
        rule.onNode(seekBar).performSemanticsAction(SemanticsActions.SetProgress) { val _ = it(page.toFloat()) }
    }

    /** Long-presses the middle of the page, which lies on an aya on every page. */
    fun longPressAya(page: Int) = apply {
        rule.onNode(pager(page)).performTouchInput { longClick(center) }
    }

    fun openDrawer(): DrawerRobot {
        rule.onNodeWithContentDescription(rule.string(R.string.menu)).performClick()
        return DrawerRobot(rule)
    }

    fun openSearch(): SearchRobot {
        rule.onNodeWithContentDescription(rule.string(R.string.tooltip_quran_search)).performClick()
        rule.assertScreen("Search")
        return SearchRobot(rule)
    }

    /** Waits for the layout of the new orientation; the seek bar shows only in portrait. */
    @OptIn(ExperimentalTestApi::class)
    fun awaitLayout(portrait: Boolean) = apply {
        if (portrait) rule.waitUntilExactlyOneExists(seekBar, TIMEOUT_MS) else rule.waitUntilDoesNotExist(seekBar, TIMEOUT_MS)
    }
}
