package app.quranhub.feature.mushaf

import android.app.ActivityManager
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Intent
import android.os.SystemClock
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import app.quranhub.R
import app.quranhub.core.common.flowholder.AudioPlaybackStateHolder
import app.quranhub.core.common.flowholder.AyaPlayback
import app.quranhub.feature.main.MainActivity
import app.quranhub.feature.mushaf.audio_manager.AyaAudioService
import app.quranhub.feature.mushaf.model.RepeatModel
import app.quranhub.testutil.SeedRule
import app.quranhub.testutil.TIMEOUT_MS
import app.quranhub.testutil.assertScreen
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
    fun tapping_the_notification_opens_the_playing_aya_from_settings() {
        reader.assertPage(1)
        val firstAyaOfPage2 = RepeatModel(fromAyaId = 8, toAyaId = 8, ayaRepeatNum = 20, groupRepeatNum = 1, delayTime = 0)
        app.activity.startService(AyaAudioService.playIntent(app.activity, 8, firstAyaOfPage2))
        reader.openDrawer().open(R.string.settings_menu)
        app.assertScreen("Settings")
        val notifications = checkNotNull(app.activity.getSystemService<NotificationManager>())
        app.waitUntil(TIMEOUT_MS) { notifications.activeNotifications.isNotEmpty() }

        notifications.activeNotifications.single().notification.contentIntent.send()

        reader.assertPage(2)
        app.waitUntilExactlyOneExists(hasContentDescription(app.string(R.string.pause)), TIMEOUT_MS)
    }

    @Test
    fun tapping_the_notification_opens_the_app_over_another_app_opened_from_it() {
        listen()
        val notifications = checkNotNull(app.activity.getSystemService<NotificationManager>())
        app.waitUntil(TIMEOUT_MS) { notifications.activeNotifications.isNotEmpty() }
        val otherApp = InstrumentationRegistry.getInstrumentation().context.packageName
        app.activity.startActivity(
            Intent().setClassName(otherApp, "androidx.test.core.app.InstrumentationActivityInvoker\$EmptyActivity")
        )
        app.waitUntil("app left", TIMEOUT_MS) { !appIsResumed() }

        notifications.activeNotifications.single().notification.contentIntent.send()

        app.waitUntil("app back", TIMEOUT_MS) { appIsResumed() }
    }

    private fun appIsResumed() = app.runOnUiThread {
        ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED).any { it is MainActivity }
    }

    @Test
    fun media_controls_pause_skip_and_stop_the_audio() {
        listen()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val token = SessionToken(context, ComponentName(context, AyaAudioService::class.java))
        val controller = MediaController.Builder(context, token).setApplicationLooper(context.mainLooper).buildAsync()
            .get(TIMEOUT_MS, TimeUnit.MILLISECONDS)

        try {
            app.runOnUiThread { controller.pause() }
            awaitPlayback("paused") { it?.playing == false }
            val aya = playedAya()
            app.runOnUiThread { controller.seekToNext() }
            awaitPlayback("next aya playing") { it != null && it.playing && it.ayaId > aya }
            // The playlist says so before the player has loaded the aya.
            app.waitUntil("player playing", TIMEOUT_MS) { app.runOnUiThread { controller.isPlaying } }

            app.runOnUiThread { controller.stop() }
            // The controller is still bound here, so only the pause can end the playback.
            awaitPlayback("stopping") { it?.playing != true }
        } finally {
            // The service can't end while the controller is bound to it.
            app.runOnUiThread { controller.release() }
        }
        app.waitUntil("service stopped", TIMEOUT_MS) { !audioServiceRuns() }
    }

    @Test
    fun a_headset_button_with_no_aya_to_resume_stops_the_service_it_started() {
        reader.assertPage(1)

        ContextCompat.startForegroundService(
            app.activity, Intent(Intent.ACTION_MEDIA_BUTTON).setClass(app.activity, AyaAudioService::class.java)
        )
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()

        app.waitUntil("service stopped", TIMEOUT_MS) { !audioServiceRuns() }
    }

    // Deprecated for looking at other apps; it still lists the app's own services.
    @Suppress("DEPRECATION")
    private fun audioServiceRuns() = app.activity.getSystemService(ActivityManager::class.java)
        .getRunningServices(Int.MAX_VALUE).any { it.service.className == AyaAudioService::class.java.name }

    @Test
    fun a_repeat_waits_between_its_ayas() {
        reader.assertPage(1)
        val repeat = RepeatModel(fromAyaId = 3, toAyaId = 3, ayaRepeatNum = 2, groupRepeatNum = 1, delayTime = 2)
        val start = SystemClock.elapsedRealtime()

        app.activity.startService(AyaAudioService.playIntent(app.activity, 3, repeat))
        app.waitUntil("aya 4", 2 * TIMEOUT_MS) { AudioPlaybackStateHolder.playback.value?.ayaId == 4 }

        // Two plays of a second each and the wait between them; a third play would come 3 seconds later.
        assertTrue(SystemClock.elapsedRealtime() - start in 4_000..<7_000)
    }
}
