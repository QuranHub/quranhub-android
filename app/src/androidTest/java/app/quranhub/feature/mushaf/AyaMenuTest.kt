package app.quranhub.feature.mushaf

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
}
