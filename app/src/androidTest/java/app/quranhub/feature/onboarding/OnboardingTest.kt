package app.quranhub.feature.onboarding

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.waitUntilDoesNotExist
import androidx.compose.ui.test.waitUntilExactlyOneExists
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.quranhub.R
import app.quranhub.feature.main.MainActivity
import app.quranhub.feature.mushaf.reader.ReaderRobot
import app.quranhub.testutil.SeedRule
import app.quranhub.testutil.TIMEOUT_MS
import app.quranhub.testutil.notificationsAllowed
import app.quranhub.testutil.string
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

@OptIn(ExperimentalTestApi::class)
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

    @Test
    fun a_step_starts_with_an_empty_search() {
        app.onNode(hasSetTextAction()).performTextInput("fren")
        app.waitUntilDoesNotExist(hasText(app.string(R.string.arabic_language)), TIMEOUT_MS)

        app.onNodeWithText(app.string(R.string.next)).performClick()

        app.waitUntilExactlyOneExists(hasText(app.string(R.string.arabic_language)), TIMEOUT_MS)
        app.onNode(hasSetTextAction()).assert(hasText(""))
    }
}
