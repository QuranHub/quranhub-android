package app.quranhub.feature.settings

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.quranhub.R
import app.quranhub.core.data.Constants
import app.quranhub.core.data.local.prefs.AppPreferencesManager
import app.quranhub.feature.main.MainActivity
import app.quranhub.feature.mushaf.reader.ReaderRobot
import app.quranhub.testutil.SeedRule
import app.quranhub.testutil.TIMEOUT_MS
import app.quranhub.testutil.assertScreen
import app.quranhub.testutil.onboardedOnPage
import app.quranhub.testutil.pressBack
import app.quranhub.testutil.string
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain

class RecitationSwitchTest {

    private val app = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(SeedRule(onboardedOnPage(224))).around(app)

    @OptIn(ExperimentalTestApi::class)
    private fun chooseRecitation(name: Int) {
        app.onNodeWithText(app.string(R.string.setting_quran_recitation)).performScrollTo().performClick()
        val title = hasText(app.string(R.string.recitation_setting_dialog_title))
        app.waitUntilExactlyOneExists(title, TIMEOUT_MS)
        app.onNodeWithText(app.string(name)).performClick()
        app.waitUntilDoesNotExist(title, TIMEOUT_MS)
        app.waitUntilExactlyOneExists(hasText(app.string(name)), TIMEOUT_MS)
    }

    @Test
    fun switching_to_warsh_and_back_keeps_the_page_number() {
        val reader = ReaderRobot(app).assertPage(224)
        reader.openDrawer().open(R.string.settings_menu)
        app.assertScreen("Settings")

        chooseRecitation(R.string.warsh_recitation)
        assertEquals(Constants.Recitation.WARSH_ID, AppPreferencesManager.getRecitationSetting(app.activity))
        app.pressBack()
        reader.assertPage(224)

        reader.openDrawer().open(R.string.settings_menu)
        chooseRecitation(R.string.hafs_recitation)
        assertEquals(Constants.Recitation.HAFS_ID, AppPreferencesManager.getRecitationSetting(app.activity))
        app.pressBack()
        reader.assertPage(224)
    }
}
