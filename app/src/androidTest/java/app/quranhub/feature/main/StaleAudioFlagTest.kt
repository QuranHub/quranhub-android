package app.quranhub.feature.main

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import app.quranhub.R
import app.quranhub.core.data.util.SharedPrefsUtils
import app.quranhub.feature.mushaf.ReaderRobot
import app.quranhub.testutil.SeedRule
import app.quranhub.testutil.onboardedOnPage
import app.quranhub.testutil.string
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain

class StaleAudioFlagTest {

    private val app = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(SeedRule { context ->
        onboardedOnPage(224)(context)
        // What an audio service killed mid-playback left behind before #460.
        SharedPrefsUtils.saveBoolean(context, "SERVICE_RUNNING", true)
        SharedPrefsUtils.saveInteger(context, "AYA_ID_KEY", 1500)
    }).around(app)

    @Test
    fun cold_launch_ignores_a_stale_audio_service_flag() {
        ReaderRobot(app).assertPage(224)

        // The audio popup hides the reader bars, menu included.
        app.onNodeWithContentDescription(app.string(R.string.menu)).assertExists()
    }
}
