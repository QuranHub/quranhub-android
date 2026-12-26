package app.quranhub.feature.mushaf.reader

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import app.quranhub.R
import app.quranhub.core.data.local.prefs.AppPreferencesManager
import app.quranhub.feature.main.MainActivity
import app.quranhub.testutil.SeedRule
import app.quranhub.testutil.TIMEOUT_MS
import app.quranhub.testutil.notificationsAllowed
import app.quranhub.testutil.string
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain

class CoachMarksTest {

    private val app = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(SeedRule { context ->
        AppPreferencesManager.markFirstTimeWizardDone(context)
        notificationsAllowed(context)
    }).around(app)

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun coach_marks_show_the_sura_step_then_the_page_step_then_nothing() {
        val suraStep = hasText(app.string(R.string.showcase_title_sura_index))
        val pageStep = hasText(app.string(R.string.showcase_title_aya_longclick))

        app.waitUntilExactlyOneExists(suraStep, TIMEOUT_MS)
        app.onNode(suraStep).performClick()
        app.waitUntilExactlyOneExists(pageStep, TIMEOUT_MS)
        app.onNode(pageStep).performClick()

        app.waitUntilDoesNotExist(pageStep, TIMEOUT_MS)
        app.onNode(suraStep).assertDoesNotExist()
        ReaderRobot(app).assertPage(1)
    }
}
