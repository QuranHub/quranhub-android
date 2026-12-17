package app.quranhub.feature.onboarding

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.quranhub.R
import app.quranhub.feature.main.MainActivity
import app.quranhub.feature.mushaf.ReaderRobot
import app.quranhub.testutil.SeedRule
import app.quranhub.testutil.notificationsAllowed
import app.quranhub.testutil.string
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OnboardingTest {

    private val app = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(SeedRule(::notificationsAllowed)).around(app)

    @Test
    fun finishing_onboarding_opens_the_reader_on_the_first_page() {
        app.onNodeWithText(app.string(R.string.next)).performClick()
        app.onNodeWithText(app.string(R.string.next)).performClick()
        app.onNodeWithText(app.string(R.string.finish)).performClick()

        ReaderRobot(app).assertPage(1)
    }
}
