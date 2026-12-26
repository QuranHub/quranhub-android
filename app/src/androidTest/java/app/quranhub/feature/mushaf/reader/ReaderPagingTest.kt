package app.quranhub.feature.mushaf.reader

import android.content.pm.ActivityInfo
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import app.quranhub.feature.main.MainActivity
import app.quranhub.testutil.SeedRule
import app.quranhub.testutil.onboarded
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain

class ReaderPagingTest {

    private val app = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(SeedRule(::onboarded)).around(app)

    private val reader = ReaderRobot(app)

    @Test
    fun seek_bar_opens_the_chosen_page() {
        reader.assertPage(1).seekTo(300).assertPage(300)
    }

    @Test
    fun swiping_back_stops_at_page_1() {
        reader.assertPage(1)
            .swipeToPreviousPage(1).assertPage(1)
            .swipeToNextPage(1).assertPage(2)
    }

    @Test
    fun swiping_forward_stops_at_page_604() {
        reader.assertPage(1).seekTo(604).assertPage(604)
            .swipeToNextPage(604).assertPage(604)
            .swipeToPreviousPage(604).assertPage(603)
    }

    @Test
    fun rotating_keeps_the_page() {
        reader.assertPage(1).seekTo(224).assertPage(224)

        app.activityRule.scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
        reader.awaitLayout(portrait = false).assertPage(224)

        app.activityRule.scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT }
        reader.awaitLayout(portrait = true).assertPage(224)
    }
}
