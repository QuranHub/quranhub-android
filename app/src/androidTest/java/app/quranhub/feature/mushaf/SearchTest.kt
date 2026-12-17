package app.quranhub.feature.mushaf

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import app.quranhub.R
import app.quranhub.TestQuranhubApplication
import app.quranhub.feature.main.MainActivity
import app.quranhub.testutil.SeedRule
import app.quranhub.testutil.TIMEOUT_MS
import app.quranhub.testutil.count
import app.quranhub.testutil.onboarded
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain

// Only Al-Baqarah 75 (page 11) contains this word.
private const val QUERY = "أفتطمعون"

class SearchTest {

    private val app = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(SeedRule(::onboarded)).around(app)

    @Test
    fun search_result_opens_its_page_with_the_aya_highlighted() {
        val reader = ReaderRobot(app).assertPage(1)

        reader.openSearch().openOnlyResult(QUERY)

        reader.assertPage(11)
        val highlight = Color(app.activity.getColor(R.color.aya_shadow_color))
            .compositeOver(Color(TestQuranhubApplication.PAGE_COLOR))
        app.waitUntil(TIMEOUT_MS) { app.onRoot().captureToImage().count(highlight) > 1_000 }
    }
}
