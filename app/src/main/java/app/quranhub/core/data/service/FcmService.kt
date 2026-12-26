package app.quranhub.core.data.service

import android.annotation.SuppressLint
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.getSystemService
import app.quranhub.R
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import timber.log.Timber

/** Shows the messages that arrive while the app is open, and data-only ones. Firebase shows the others itself. */
// Lint asks for onNewToken, which onRegistered replaces when Firebase identifies the app by its installation id.
@SuppressLint("MissingFirebaseInstanceTokenRefresh")
class FcmService : FirebaseMessagingService() {

    override fun onMessageReceived(message: RemoteMessage) {
        val title = message.notification?.title ?: message.data["title"]
        val body = message.notification?.body ?: message.data["body"]
        if (title != null || body != null) showNotification(message.messageId, title, body)
    }

    /** A new installation has no topics yet, not even when the preferences were restored from another device. */
    override fun onRegistered(installationId: String) {
        // With older Play services, subscribing can register the same installation again.
        if (installationId == subscribedInstallation) return
        subscribedInstallation = installationId
        Timber.d("Registered for messages as $installationId")
        FirebaseMessaging.getInstance().subscribeToTopic(languageTopic(this))
    }

    private fun showNotification(messageId: String?, title: String?, body: String?) {
        // MainViewModel closes Settings and Downloads for an intent that clears the top.
        val openApp = PendingIntent.getActivity(
            this, 0, packageManager.getLaunchIntentForPackage(packageName)?.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(this, getString(R.string.fcm_notification_channel_id))
            .setSmallIcon(R.drawable.ic_stat_notification)
            .setColor(getColor(R.color.color_accent))
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(openApp)
            .build()
        getSystemService<NotificationManager>()?.notify(messageId, 0, notification)
    }

    private companion object {
        var subscribedInstallation: String? = null
    }
}

/** Needed before the first message: Firebase shows the ones that arrive in the background without calling the app. */
fun createMessagesChannel(context: Context) {
    val channel = NotificationChannelCompat.Builder(
        context.getString(R.string.fcm_notification_channel_id), NotificationManagerCompat.IMPORTANCE_HIGH,
    )
    channel.setName(context.getString(R.string.fcm_notification_channel_name))
    NotificationManagerCompat.from(context).createNotificationChannel(channel.build())
}
