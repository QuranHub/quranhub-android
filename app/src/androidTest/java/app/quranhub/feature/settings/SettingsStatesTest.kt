package app.quranhub.feature.settings

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.quranhub.R
import app.quranhub.feature.main.MainActivity
import app.quranhub.feature.mushaf.reader.ReaderRobot
import app.quranhub.testutil.SeedRule
import app.quranhub.testutil.TIMEOUT_MS
import app.quranhub.testutil.assertScreen
import app.quranhub.testutil.onboarded
import app.quranhub.testutil.string
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

/** The states TalkBack reads out. */
@RunWith(AndroidJUnit4::class)
class SettingsStatesTest {

    private val app = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(SeedRule(::onboarded)).around(app)

    @Before
    fun openSettings() {
        ReaderRobot(app).assertPage(1).openDrawer().open(R.string.settings_menu)
        app.assertScreen("Settings")
    }

    @Test
    fun a_switch_says_whether_it_is_on() {
        val setting = app.onNodeWithText(app.string(R.string.setting_last_read_page))

        setting.assertIsOn().performClick()

        setting.assertIsOff()
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun a_picker_says_which_option_is_selected() {
        app.onNodeWithText(app.string(R.string.setting_app_lang)).performScrollTo().performClick()

        app.waitUntilExactlyOneExists(hasText("English") and isSelectable(), TIMEOUT_MS)
        app.onNode(hasText("English") and isSelectable()).assertIsSelected()
        app.onNodeWithText("العربية").assertIsNotSelected()
    }
}
