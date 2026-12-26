package app.quranhub.feature.mushaf.notes

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import app.quranhub.R
import app.quranhub.feature.main.MainActivity
import app.quranhub.feature.mushaf.reader.ReaderRobot
import app.quranhub.testutil.SeedRule
import app.quranhub.testutil.TIMEOUT_MS
import app.quranhub.testutil.assertScreen
import app.quranhub.testutil.aya
import app.quranhub.testutil.note
import app.quranhub.testutil.onboarded
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain

private const val AYAT_AL_KURSI = 262

class NotesTest {

    private val app = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(SeedRule { context ->
        onboarded(context)
        note(context, AYAT_AL_KURSI)
    }).around(app)

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun note_opens_its_page() {
        val reader = ReaderRobot(app).assertPage(1)
        reader.openDrawer().open(R.string.notes_menu)
        app.assertScreen("Notes")
        val text = hasText(aya(app.activity, AYAT_AL_KURSI).text)
        app.waitUntilExactlyOneExists(text, TIMEOUT_MS)

        app.onNode(text).performClick()

        reader.assertPage(42)
    }
}
