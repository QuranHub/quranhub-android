package app.quranhub.feature.main

import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import app.quranhub.R
import app.quranhub.feature.mushaf.reader.ReaderRobot
import app.quranhub.testutil.SeedRule
import app.quranhub.testutil.assertScreen
import app.quranhub.testutil.onboarded
import app.quranhub.testutil.pressBack
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

@RunWith(Parameterized::class)
class DrawerNavigationTest(private val item: Int, private val screen: String) {

    private val app = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(SeedRule(::onboarded)).around(app)

    @Test
    fun drawer_item_opens_its_screen_and_back_returns_to_the_reader() {
        val reader = ReaderRobot(app).assertPage(1)

        reader.openDrawer().open(item)
        app.assertScreen(screen)
        app.pressBack()

        reader.assertPage(1)
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{1}")
        fun items() = listOf(
            arrayOf<Any>(R.string.fehris_menu, "Index"),
            arrayOf<Any>(R.string.topics_menu, "Topics"),
            arrayOf<Any>(R.string.library_menu, "Library"),
            arrayOf<Any>(R.string.fwasil_menu, "Bookmarks"),
            arrayOf<Any>(R.string.notes_menu, "Notes"),
            arrayOf<Any>(R.string.settings_menu, "Settings"),
            arrayOf<Any>(R.string.downloads_menu, "Downloads"),
        )
    }
}
