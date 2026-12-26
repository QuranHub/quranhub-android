package app.quranhub.feature.settings

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.waitUntilExactlyOneExists
import androidx.test.ext.junit.runners.AndroidJUnit4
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
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppLanguageTest {

    private val app = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(SeedRule(::onboarded)).around(app)

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun changing_the_language_also_changes_the_texts_of_view_models() {
        ReaderRobot(app).assertPage(1).openDrawer().open(R.string.settings_menu)
        app.assertScreen("Settings")

        app.onNodeWithText(app.string(R.string.setting_app_lang)).performScrollTo().performClick()
        app.waitUntilExactlyOneExists(hasText("العربية"), TIMEOUT_MS)
        app.onNodeWithText("العربية").performClick()

        // The Arabic for R.string.hafs_recitation, spelled out because the app's own resources are under test.
        app.waitUntilExactlyOneExists(hasText("حفص عن عاصم"), TIMEOUT_MS)
    }
}
