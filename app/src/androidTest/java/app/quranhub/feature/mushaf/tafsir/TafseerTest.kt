package app.quranhub.feature.mushaf.tafsir

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import app.quranhub.R
import app.quranhub.core.data.Constants
import app.quranhub.core.data.local.prefs.AppPreferencesManager
import app.quranhub.feature.main.MainActivity
import app.quranhub.feature.mushaf.reader.ReaderRobot
import app.quranhub.testutil.SeedRule
import app.quranhub.testutil.TIMEOUT_MS
import app.quranhub.testutil.onboarded
import app.quranhub.testutil.string
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain

/** Reads the Arabic tafsir, which comes with the app. */
@OptIn(ExperimentalTestApi::class)
class TafseerTest {

    private val app = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(SeedRule { context ->
        onboarded(context)
        AppPreferencesManager.persistQuranTranslationLanguage(context, Constants.Language.ARABIC_CODE)
    }).around(app)

    @Test
    fun picking_a_sura_clears_the_search() {
        ReaderRobot(app).assertPage(1).longPressAya(1)
        clickText(R.string.tafseer_dialog)
        clickText(R.string.more)
        app.waitUntilExactlyOneExists(hasContentDescription(app.string(R.string.suras)), TIMEOUT_MS)
        app.onNode(hasSetTextAction()).performTextInput("mercy")
        app.waitUntilExactlyOneExists(hasSetTextAction() and hasText("mercy"), TIMEOUT_MS)

        app.onNodeWithContentDescription(app.string(R.string.suras)).performClick()
        val sura = app.activity.resources.getStringArray(R.array.sura_name)[1]
        app.waitUntilExactlyOneExists(hasText(sura), TIMEOUT_MS)
        app.onNodeWithText(sura).performClick()

        app.waitUntilExactlyOneExists(hasSetTextAction() and hasText(""), TIMEOUT_MS)
    }

    private fun clickText(id: Int) {
        app.waitUntilExactlyOneExists(hasText(app.string(id)), TIMEOUT_MS)
        app.onNodeWithText(app.string(id)).performClick()
    }
}
