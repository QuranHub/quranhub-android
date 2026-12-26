package app.quranhub.feature.main

import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import app.quranhub.R
import app.quranhub.core.data.local.prefs.AppPreferencesManager
import app.quranhub.feature.mushaf.reader.ReaderRobot
import app.quranhub.testutil.SeedRule
import app.quranhub.testutil.TIMEOUT_MS
import app.quranhub.testutil.onboarded
import app.quranhub.testutil.string
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain

class ArabicDrawerTest {

    private val app = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(SeedRule { context ->
        onboarded(context)
        AppPreferencesManager.persistAppLangSetting(context, "ar")
    }).around(app)

    @Test
    fun drawer_opens_on_the_right_in_arabic() {
        ReaderRobot(app).assertPage(1).openDrawer()
        val item = app.onNodeWithText(app.string(R.string.fehris_menu))
        // The closed drawer stays composed off screen, so wait until it has slid in.
        app.waitUntil(TIMEOUT_MS) { item.isDisplayed() }
        app.waitForIdle()

        val itemCenter = item.fetchSemanticsNode().boundsInRoot.center.x
        assertTrue(itemCenter > app.onRoot().fetchSemanticsNode().size.width / 2)
    }
}
