package app.quranhub.feature.mushaf

import android.content.ComponentName
import android.os.SystemClock
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.test.platform.app.InstrumentationRegistry
import app.quranhub.R
import app.quranhub.core.common.flowholder.AudioPlaybackStateHolder
import app.quranhub.core.common.flowholder.AyaPlayback
import app.quranhub.feature.main.MainActivity
import app.quranhub.feature.mushaf.audio_manager.AyaAudioService
import app.quranhub.feature.mushaf.model.RepeatModel
import app.quranhub.testutil.SeedRule
import app.quranhub.testutil.TIMEOUT_MS
import app.quranhub.testutil.ayaAudio
import app.quranhub.testutil.onboarded
import app.quranhub.testutil.string
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import java.util.concurrent.TimeUnit

/** Plays silence through the real service. Page 1 holds ayas 1 to 7. */
@OptIn(ExperimentalTestApi::class)
class AyaAudioTest {

    private val app = createAndroidComposeRule<MainActivity>()
    private val reader = ReaderRobot(app)

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(SeedRule { context ->
        onboarded(context)
        ayaAudio(context, ayaIds = 1..20, seconds = 1.0)
    }).around(app)

    private fun listen() {
        reader.assertPage(1).longPressAya(1)
        app.waitUntilExactlyOneExists(hasText(app.string(R.string.listen_dialog)), TIMEOUT_MS)
        app.onNodeWithText(app.string(R.string.listen_dialog)).performClick()
        app.waitUntilExactlyOneExists(hasContentDescription(app.string(R.string.pause)), TIMEOUT_MS)
    }

    private fun awaitPlayback(description: String, condition: (AyaPlayback?) -> Boolean) =
        app.waitUntil(description, TIMEOUT_MS) { condition(AudioPlaybackStateHolder.playback.value) }

    private fun playedAya() = checkNotNull(AudioPlaybackStateHolder.playback.value).ayaId

    @Test
    fun the_reader_follows_the_audio_to_the_next_page() {
        listen()

        while (playedAya() < 8) {
            val aya = playedAya()
            awaitPlayback("aya after $aya") { it!!.ayaId > aya }
        }

        reader.assertPage(2)
    }

    @Test
    fun the_popup_pauses_resumes_and_stops_the_audio() {
        listen()

        app.onNodeWithContentDescription(app.string(R.string.pause)).performClick()
        awaitPlayback("paused") { it?.playing == false }
        app.waitUntilExactlyOneExists(hasContentDescription(app.string(R.string.resume)), TIMEOUT_MS)
        app.onNodeWithContentDescription(app.string(R.string.resume)).performClick()
        awaitPlayback("playing") { it?.playing == true }
        app.onNodeWithContentDescription(app.string(R.string.stop)).performClick()

        awaitPlayback("stopped") { it == null }
    }

    @Test
    fun media_controls_skip_and_pause_the_audio() {
        listen()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val token = SessionToken(context, ComponentName(context, AyaAudioService::class.java))
        val controller = MediaController.Builder(context, token).setApplicationLooper(context.mainLooper).buildAsync()
            .get(TIMEOUT_MS, TimeUnit.MILLISECONDS)

        app.runOnUiThread { controller.pause() }
        awaitPlayback("paused") { it?.playing == false }
        val aya = playedAya()
        app.runOnUiThread { controller.seekToNext() }

        awaitPlayback("next aya playing") { it == AyaPlayback(aya + 1, playing = true) }
        app.runOnUiThread { controller.release() }
    }

    @Test
    fun a_repeat_waits_between_its_ayas() {
        reader.assertPage(1)
        val repeat = RepeatModel(fromAyaId = 3, toAyaId = 3, ayaRepeatNum = 2, groupRepeatNum = 1, delayTime = 2)
        val start = SystemClock.elapsedRealtime()

        app.activity.startService(AyaAudioService.playIntent(app.activity, 3, repeat))
        app.waitUntil("aya 4", 2 * TIMEOUT_MS) { AudioPlaybackStateHolder.playback.value?.ayaId == 4 }

        // Two plays of a second each and the wait between them.
        assertTrue(SystemClock.elapsedRealtime() - start >= 4_000)
    }
}
