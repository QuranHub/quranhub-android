package app.quranhub.feature.settings

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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
import org.junit.runners.Parameterized

@RunWith(Parameterized::class)
class SettingsDialogsTest(private val setting: Int, private val dialogTitle: Int) {

    private val app = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(SeedRule(::onboarded)).around(app)

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun setting_opens_its_dialog() {
        ReaderRobot(app).assertPage(1).openDrawer().open(R.string.settings_menu)
        app.assertScreen("Settings")

        app.onNodeWithText(app.string(setting)).performScrollTo().performClick()

        app.waitUntilExactlyOneExists(hasText(app.string(dialogTitle)), TIMEOUT_MS)
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{index}")
        fun settings() = listOf(
            arrayOf(R.string.setting_app_lang, R.string.app_lang_setting_dialog_title),
            arrayOf(R.string.setting_quran_translation_lang, R.string.translation_lang_setting_dialog_title),
            arrayOf(R.string.setting_quran_recitation, R.string.recitation_setting_dialog_title),
            arrayOf(R.string.setting_quran_reader, R.string.title_dialog_quran_reciter),
        )
    }
}
