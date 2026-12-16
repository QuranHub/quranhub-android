package app.quranhub.feature.downloads

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.quranhub.R
import app.quranhub.feature.main.MainActivity
import app.quranhub.feature.mushaf.ReaderRobot
import app.quranhub.testutil.SeedRule
import app.quranhub.testutil.TIMEOUT_MS
import app.quranhub.testutil.assertScreen
import app.quranhub.testutil.onboarded
import app.quranhub.testutil.string
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class DownloadsDialogsTest {

    private val app = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(SeedRule(::onboarded)).around(app)

    @Test
    fun downloading_a_recitation_asks_for_the_reciter() {
        ReaderRobot(app).assertPage(1).openDrawer().open(R.string.downloads_menu)
        app.assertScreen("Downloads")
        app.onNodeWithText(app.string(R.string.tab_download_audio), ignoreCase = true).performClick()

        app.waitUntilAtLeastOneExists(hasContentDescription(app.string(R.string.download)), TIMEOUT_MS)
        app.onAllNodesWithContentDescription(app.string(R.string.download)).onFirst().performClick()

        app.waitUntilExactlyOneExists(hasText(app.string(R.string.title_dialog_quran_reciter)), TIMEOUT_MS)
    }
}
