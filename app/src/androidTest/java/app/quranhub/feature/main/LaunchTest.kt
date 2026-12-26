package app.quranhub.feature.main

import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.quranhub.R
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LaunchTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun cold_launch_with_no_data_shows_onboarding() {
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.first_wizard_title_app_language_step))
            .assertExists()
    }
}
