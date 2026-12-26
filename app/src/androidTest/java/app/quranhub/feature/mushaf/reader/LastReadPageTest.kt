package app.quranhub.feature.mushaf.reader

import android.content.Context
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import app.quranhub.core.data.local.prefs.SharedPrefsUtils
import app.quranhub.feature.main.MainActivity
import app.quranhub.testutil.SeedRule
import app.quranhub.testutil.onboarded
import app.quranhub.testutil.onboardedOnPage
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

@RunWith(Parameterized::class)
class LastReadPageTest(@Suppress("unused") private val saved: String, seed: (Context) -> Unit) {

    private val app = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(SeedRule(seed)).around(app)

    @Test
    fun reader_opens_on_the_last_read_page() {
        ReaderRobot(app).assertPage(224)
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun seeds() = listOf(
            arrayOf<Any>("page", onboardedOnPage(224)),
            arrayOf<Any>("legacy pager index", { context: Context ->
                onboarded(context)
                // The old reader stored an inverted pager index: 380 was page 224.
                SharedPrefsUtils.saveInteger(context, "last_open_page", 380)
            }),
        )
    }
}
