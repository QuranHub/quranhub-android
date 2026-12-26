package app.quranhub.feature.mushaf.bookmarks

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import app.quranhub.R
import app.quranhub.core.data.Constants
import app.quranhub.feature.main.MainActivity
import app.quranhub.feature.mushaf.reader.ReaderRobot
import app.quranhub.testutil.SeedRule
import app.quranhub.testutil.TIMEOUT_MS
import app.quranhub.testutil.assertScreen
import app.quranhub.testutil.aya
import app.quranhub.testutil.bookmark
import app.quranhub.testutil.onboarded
import app.quranhub.testutil.string
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain

private const val AL_BAQARAH_75 = 82

// An id that is also a bookmark type, so editing with the id as the selection would save the wrong type (#450).
private const val AL_FATIHAH_2 = 2

class BookmarksTest {

    private val app = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(SeedRule { context ->
        onboarded(context)
        bookmark(context, AL_BAQARAH_75, Constants.BookmarkType.FAVORITE)
        bookmark(context, AL_FATIHAH_2, Constants.BookmarkType.MEMORIZE)
    }).around(app)

    private val reader = ReaderRobot(app)

    private fun openBookmarks() {
        reader.assertPage(1).openDrawer().open(R.string.fwasil_menu)
        app.assertScreen("Bookmarks")
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun bookmark_opens_its_page() {
        openBookmarks()
        val text = hasText(aya(app.activity, AL_BAQARAH_75).pureText, substring = true)
        app.waitUntilExactlyOneExists(text, TIMEOUT_MS)

        app.onNode(text).performClick()

        reader.assertPage(11)
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun editing_a_bookmark_type_starts_from_its_current_type() {
        openBookmarks()
        app.onNodeWithContentDescription(app.string(R.string.edit)).performClick()
        val typeIcon = hasContentDescription(app.string(R.string.choose_bookmark_type), substring = true) and
            hasAnyAncestor(hasText(aya(app.activity, AL_FATIHAH_2).pureText, substring = true))
        app.waitUntilExactlyOneExists(typeIcon, TIMEOUT_MS)
        app.onNode(typeIcon).performClick()

        app.waitUntilExactlyOneExists(hasText(app.string(R.string.bookmark_filter_header)), TIMEOUT_MS)

        app.onNode(hasText(app.string(R.string.fasil_memorize))).assertIsSelected()
        app.onNode(hasText(app.string(R.string.fasil_favorite))).assertIsNotSelected()
    }
}
