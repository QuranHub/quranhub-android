package app.quranhub.feature.main

import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.quranhub.R
import app.quranhub.testutil.SeedRule
import app.quranhub.testutil.onboarded
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OnboardedLaunchTest {

    private val composeRule = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(SeedRule { onboarded(it) }).around(composeRule)

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun cold_launch_after_onboarding_opens_the_reader_offline() {
        val activity = composeRule.activity
        composeRule.onNodeWithContentDescription(activity.getString(R.string.tooltip_page_dir)).assertExists()
        composeRule.waitUntilDoesNotExist(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate), 5_000)
        composeRule.onNodeWithText(activity.getString(R.string.no_internet)).assertDoesNotExist()
    }
}
