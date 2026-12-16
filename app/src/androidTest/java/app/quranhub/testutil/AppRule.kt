package app.quranhub.testutil

import androidx.annotation.StringRes
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.test.ext.junit.rules.ActivityScenarioRule
import app.quranhub.feature.main.MainActivity

typealias AppRule = AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>

const val TIMEOUT_MS = 5_000L

fun AppRule.string(@StringRes id: Int, vararg args: Any): String = activity.getString(id, *args)

fun AppRule.pressBack() {
    activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
    waitForIdle()
}

/** Waits until the destination whose class is named [screen] (e.g. "Reader", "Settings") is on top. */
@OptIn(ExperimentalTestApi::class)
fun AppRule.assertScreen(screen: String) {
    waitUntilExactlyOneExists(hasTestTag(screen), TIMEOUT_MS)
}
