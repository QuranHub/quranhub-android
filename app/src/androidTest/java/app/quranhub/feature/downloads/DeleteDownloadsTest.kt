package app.quranhub.feature.downloads

import android.content.Context
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.quranhub.R
import app.quranhub.core.data.Constants
import app.quranhub.core.data.local.db.UserDatabase
import app.quranhub.core.data.local.prefs.AppPreferencesManager
import app.quranhub.feature.main.MainActivity
import app.quranhub.feature.mushaf.reader.ReaderRobot
import app.quranhub.testutil.SeedRule
import app.quranhub.testutil.TIMEOUT_MS
import app.quranhub.testutil.ayaAudio
import app.quranhub.testutil.onboarded
import app.quranhub.testutil.string
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

private const val HAFS = Constants.Recitation.HAFS_ID
private const val WARSH = Constants.Recitation.WARSH_ID

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class DeleteDownloadsTest {

    private val app = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(SeedRule(::audioOfBothRecitations)).around(app)

    private fun audioOfBothRecitations(context: Context) {
        onboarded(context)
        for (recitation in listOf(WARSH, HAFS)) {
            AppPreferencesManager.persistRecitationSetting(context, recitation)
            ayaAudio(context, 1..2, seconds = 0.1)
        }
    }

    private fun ayasOf(recitation: Int) = runBlocking {
        UserDatabase.getInstance(app.activity).quranAudioDao.getForSura(recitation, "reciter", 1).size
    }

    @Test
    fun deleting_the_second_recitation_keeps_the_first() {
        val delete = hasContentDescription(app.string(R.string.delete), substring = true)
        ReaderRobot(app).assertPage(1).openDrawer().open(R.string.downloads_menu)
        app.onNodeWithText(app.string(R.string.tab_download_audio), ignoreCase = true).performClick()
        app.onNodeWithContentDescription(app.string(R.string.edit)).performClick()
        app.waitUntilNodeCount(delete, 2, TIMEOUT_MS)

        app.onNode(delete and hasContentDescription(app.string(R.string.warsh_recitation), substring = true)).performClick()
        app.waitUntilExactlyOneExists(hasText(app.string(R.string.confirm_delete_description_recitations)), TIMEOUT_MS)
        app.onNodeWithText(app.string(R.string.delete), ignoreCase = true).performClick()

        app.waitUntilNodeCount(delete, 1, TIMEOUT_MS)
        assertEquals(2 to 0, ayasOf(HAFS) to ayasOf(WARSH))
    }
}
