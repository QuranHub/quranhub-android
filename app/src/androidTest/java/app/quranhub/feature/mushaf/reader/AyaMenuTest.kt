package app.quranhub.feature.mushaf.reader

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import app.quranhub.R
import app.quranhub.core.data.Constants
import app.quranhub.feature.main.MainActivity
import app.quranhub.testutil.SeedRule
import app.quranhub.testutil.TIMEOUT_MS
import app.quranhub.testutil.bookmarkTypes
import app.quranhub.testutil.onboarded
import app.quranhub.testutil.string
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain

class AyaMenuTest {

    private val app = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(SeedRule(::onboarded)).around(app)

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun long_pressing_an_aya_bookmarks_it_with_the_chosen_type() {
        ReaderRobot(app).assertPage(1).longPressAya(1)

        app.waitUntilExactlyOneExists(hasText(app.string(R.string.fasil_dialog)), TIMEOUT_MS)
        app.onNodeWithText(app.string(R.string.fasil_dialog)).performClick()
        app.waitUntilExactlyOneExists(hasText(app.string(R.string.choose_bookmark_type)), TIMEOUT_MS)
        app.onNodeWithText(app.string(R.string.fasil_memorize)).performClick()
        app.onNodeWithText(app.string(R.string.add)).performClick()

        app.waitUntil(TIMEOUT_MS) { bookmarkTypes(app.activity) == listOf(Constants.BookmarkType.MEMORIZE) }
    }

    /** TalkBack's double tap and hold is a long press on the center of the node, not an action. */
    @OptIn(ExperimentalTestApi::class)
    @Test
    fun long_pressing_the_center_of_an_ayas_node_opens_its_menu() {
        ReaderRobot(app).assertPage(1)
        // Its line is below the first aya's, which its node must not reach.
        val aya = hasText("${app.string(R.string.aya_num, "2")}, الْحَمْدُ", substring = true)
        app.waitUntilExactlyOneExists(aya, TIMEOUT_MS)

        app.onNode(aya).performTouchInput { longClick() }

        app.waitUntilExactlyOneExists(hasText(app.string(R.string.share_dialog)), TIMEOUT_MS)
        app.onNode(aya).assertIsSelected()
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun talkback_opens_the_menu_of_an_aya_and_brings_back_the_bars() {
        ReaderRobot(app).assertPage(1)
        // The next page, which is composed too, has no verse 7.
        val aya = hasText(app.string(R.string.aya_num, "7"), substring = true)
        val menu = hasContentDescription(app.string(R.string.menu))

        app.waitUntilExactlyOneExists(aya, TIMEOUT_MS)
        app.onNode(aya).performSemanticsAction(SemanticsActions.OnClick)
        app.waitUntilDoesNotExist(menu, TIMEOUT_MS)
        app.onNode(aya).performSemanticsAction(SemanticsActions.OnClick)
        app.waitUntilExactlyOneExists(menu, TIMEOUT_MS)

        app.onNode(aya).performSemanticsAction(SemanticsActions.OnLongClick)
        app.waitUntilExactlyOneExists(hasText(app.string(R.string.share_dialog)), TIMEOUT_MS)
        app.onNode(aya).assertIsSelected()
    }
}
