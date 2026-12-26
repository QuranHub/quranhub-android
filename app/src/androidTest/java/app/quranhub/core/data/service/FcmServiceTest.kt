package app.quranhub.core.data.service

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.core.content.getSystemService
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.quranhub.R
import app.quranhub.core.common.flowholder.AudioPlaybackStateHolder
import app.quranhub.feature.main.MainActivity
import app.quranhub.feature.mushaf.ReaderRobot
import app.quranhub.feature.mushaf.audio_manager.AyaAudioService
import app.quranhub.testutil.SeedRule
import app.quranhub.testutil.TIMEOUT_MS
import app.quranhub.testutil.assertScreen
import app.quranhub.testutil.ayaAudio
import app.quranhub.testutil.onboarded
import com.google.firebase.iid.FirebaseInstanceIdReceiver
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FcmServiceTest {

    private val app = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(SeedRule { context ->
        onboarded(context)
        ayaAudio(context, ayaIds = 1..1, seconds = 1.0)
    }).around(app)

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val notifications = checkNotNull(context.getSystemService<NotificationManager>())
    private val channelId = context.getString(R.string.fcm_notification_channel_id)

    @Test
    fun the_channel_of_messages_exists_before_the_first_one() {
        assumeTrue(Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)

        val channel = notifications.getNotificationChannel(channelId)

        assertEquals(context.getString(R.string.fcm_notification_channel_name), channel?.name)
    }

    @Test
    fun data_only_messages_are_shown_side_by_side() {
        receive(id = "1", title = "New recitation", body = "Listen to it now")
        receive(id = "2", title = "New translation", body = "Read it now")

        app.waitUntil(TIMEOUT_MS) { notifications.activeNotifications.size == 2 }
        assertEquals(
            setOf("New recitation" to "Listen to it now", "New translation" to "Read it now"),
            notifications.activeNotifications.map { it.notification.extras }
                .map { it.getString(Notification.EXTRA_TITLE) to it.getString(Notification.EXTRA_TEXT) }.toSet(),
        )
    }

    @Test
    fun tapping_a_message_closes_settings() {
        val reader = ReaderRobot(app).assertPage(1)
        reader.openDrawer().open(R.string.settings_menu)
        app.assertScreen("Settings")
        receive(id = "1", title = "New recitation", body = "Listen to it now")
        app.waitUntil(TIMEOUT_MS) { notifications.activeNotifications.isNotEmpty() }

        notifications.activeNotifications.single().notification.contentIntent.send()

        reader.assertPage(1)
    }

    @Test
    fun tapping_a_message_closes_settings_after_an_aya_played() {
        val reader = ReaderRobot(app).assertPage(1)
        app.activity.startService(AyaAudioService.playIntent(app.activity, ayaId = 1, repeat = null))
        app.waitUntil("playing", TIMEOUT_MS) { AudioPlaybackStateHolder.playback.value?.playing == true }
        app.activity.stopService(Intent(app.activity, AyaAudioService::class.java))
        app.waitUntil("stopped", TIMEOUT_MS) { AudioPlaybackStateHolder.playback.value == null }
        app.waitUntil(TIMEOUT_MS) { notifications.activeNotifications.isEmpty() }
        reader.openDrawer().open(R.string.settings_menu)
        app.assertScreen("Settings")
        receive(id = "1", title = "New recitation", body = "Listen to it now")
        app.waitUntil(TIMEOUT_MS) { notifications.activeNotifications.isNotEmpty() }

        notifications.activeNotifications.single().notification.contentIntent.send()

        reader.assertPage(1)
    }

    private fun receive(id: String, title: String, body: String) = context.sendBroadcast(
        Intent("com.google.android.c2dm.intent.RECEIVE")
            .setClass(context, FirebaseInstanceIdReceiver::class.java)
            .putExtra("from", "/topics/language_en").putExtra("google.message_id", id)
            .putExtra("title", title).putExtra("body", body)
    )
}
