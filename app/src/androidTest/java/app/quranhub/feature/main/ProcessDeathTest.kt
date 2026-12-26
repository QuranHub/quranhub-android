package app.quranhub.feature.main

import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import app.quranhub.feature.mushaf.reader.ReaderRobot
import app.quranhub.feature.mushaf.search.SearchRobot
import app.quranhub.testutil.SeedRule
import app.quranhub.testutil.assertScreen
import app.quranhub.testutil.onboarded
import app.quranhub.testutil.pressBack
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain

class ProcessDeathTest {

    private val app = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(SeedRule(::onboarded)).around(app)

    @Test
    fun back_stack_page_and_search_survive_losing_the_view_models() {
        val reader = ReaderRobot(app).assertPage(1)
        reader.openSearch().openOnlyResult("أفتطمعون")
        reader.assertPage(11)

        // Without its ViewModels the recreated activity rebuilds from saved state alone, as after process death.
        app.activityRule.scenario.onActivity { it.viewModelStore.clear() }
        app.activityRule.scenario.recreate()

        reader.assertPage(11)
        app.pressBack()
        app.assertScreen("Search")
        SearchRobot(app).assertOnlyResult("أفتطمعون")
    }
}
