package app.quranhub.core.data.download

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import androidx.annotation.StringRes
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ForegroundInfo
import androidx.work.WorkInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import app.quranhub.R
import app.quranhub.core.data.local.db.MushafDatabase
import app.quranhub.core.data.local.db.UserDatabase
import app.quranhub.core.data.util.NetworkUtil
import kotlinx.coroutines.CancellationException
import timber.log.Timber

/** Runs [QuranAudioDownloader] behind a notification, which stays while the work waits for a network. */
class QuranAudioDownloadWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    private val notificationManager = context.getSystemService(NotificationManager::class.java)

    override suspend fun doWork(): Result {
        val filesDir = applicationContext.getExternalFilesDir(null) ?: return Result.retry()
        val userDatabase = UserDatabase.getInstance(applicationContext)
        val end = try {
            showProgress(percent = 0)
            retryDownload(isOnline = { NetworkUtil.isNetworkAvailable(applicationContext) }) {
                QuranAudioDownloader(
                    MushafDatabase.getInstance(applicationContext).ayaDao,
                    userDatabase.reciterRecitationDao,
                    userDatabase.quranAudioDao,
                    OkHttpFileDownloader(),
                    filesDir,
                ).download(
                    reciterRecitationId = inputData.getInt(KEY_RECITER_RECITATION_ID, 0),
                    suraId = inputData.getInt(KEY_SURA_ID, 0).takeIf { it != 0 },
                    onProgress = ::showProgress,
                )
            }
        } catch (e: CancellationException) {
            showWaiting()
            throw e
        }
        // Never a failure, which would take the rest of the queue down with it.
        if (end != DownloadEnd.OFFLINE) {
            hideNotifications(applicationContext)
            updateFailed(userDatabase, gaveUp = end == DownloadEnd.GAVE_UP)
            return Result.success()
        }
        // WorkManager doesn't stop work for a lost network once it was refused the foreground.
        showWaiting()
        return Result.retry()
    }

    // Only the reasons that JobScheduler gives need Android 12.
    @get:SuppressLint("NewApi")
    private val cancelledByUser get() = stopReason == WorkInfo.STOP_REASON_CANCELLED_BY_APP

    // The service type is ignored before Android 10.
    @SuppressLint("InlinedApi")
    private suspend fun showProgress(percent: Int) = try {
        setForeground(ForegroundInfo(FOREGROUND_ID, notification(percent), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC))
        notificationManager.cancel(PLAIN_ID)
    } catch (e: CancellationException) {
        throw e
    } catch (e: IllegalStateException) {
        // Android 12+ refuses the foreground to work that resumes in the background.
        Timber.w(e, "Downloading in the background")
        showPlain(notification(percent))
    }

    private fun showWaiting() {
        // Progress may have been shown again after the user's cancel hid it.
        if (cancelledByUser) hideNotifications(applicationContext) else showPlain(notification(percent = null))
    }

    private fun showPlain(notification: Notification) {
        // WorkManager may have left one that isn't the foreground's.
        notificationManager.cancel(FOREGROUND_ID)
        notificationManager.notify(PLAIN_ID, notification)
    }

    private suspend fun updateFailed(userDatabase: UserDatabase, gaveUp: Boolean) {
        // Null when the user deleted the reciter meanwhile.
        val (_, recitationId, reciterId) =
            userDatabase.reciterRecitationDao.findById(inputData.getInt(KEY_RECITER_RECITATION_ID, 0)) ?: return
        val suraId = inputData.getInt(KEY_SURA_ID, 0).takeIf { it != 0 }
        if (!gaveUp) {
            hideFailed(applicationContext, recitationId, reciterId, suraId)
            return
        }
        val reciter = userDatabase.reciterDao.getById(reciterId)?.name
        val sura = suraId?.let { applicationContext.resources.getStringArray(R.array.sura_name)[it - 1] }
        val notification = notificationBuilder(R.string.error_download_translation)
            .setContentTitle(listOfNotNull(reciter, sura).joinToString(" - "))
            .build()
        notificationManager.notify(failedTag(recitationId, reciterId, suraId), FAILED_ID, notification)
    }

    /** Shows [percent], or that the download waits when it is null. */
    private fun notification(percent: Int?): Notification =
        notificationBuilder(if (percent == null) R.string.download_notification_waiting else R.string.download_notification_content_text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(if (percent == null) 0 else 100, percent ?: 0, false)
            .addAction(
                R.drawable.ic_close,
                applicationContext.getString(R.string.download_notification_cancel_button_title),
                CancelAudioDownloadsReceiver.pendingIntent(applicationContext),
            )
            .build()

    private fun notificationBuilder(@StringRes text: Int): NotificationCompat.Builder {
        NotificationManagerCompat.from(applicationContext).createNotificationChannel(
            NotificationChannelCompat.Builder(CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_LOW)
                .setName(applicationContext.getString(R.string.download_service_notification_channel_name))
                .setDescription(applicationContext.getString(R.string.download_service_notification_channel_description))
                .build()
        )
        return NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setContentTitle(applicationContext.getString(R.string.download_notification_title_quran_audio))
            .setContentText(applicationContext.getString(text))
            .setSmallIcon(R.drawable.ic_download)
            .setPriority(NotificationCompat.PRIORITY_LOW)
    }

    companion object {
        private const val KEY_RECITER_RECITATION_ID = "reciterRecitationId"
        private const val KEY_SURA_ID = "suraId"
        private const val FOREGROUND_ID = 1

        /** The notification WorkManager doesn't remove when an attempt ends. */
        private const val PLAIN_ID = 2
        private const val FAILED_ID = 3

        // The id of the old download service's channel, which keeps the user's settings for it.
        private const val CHANNEL_ID = "PRDownloaderService.NOTIFICATION_CHANNEL_ID"

        fun hideNotifications(context: Context) {
            val notificationManager = context.getSystemService(NotificationManager::class.java)
            notificationManager.cancel(FOREGROUND_ID)
            notificationManager.cancel(PLAIN_ID)
        }

        /** Each download has its own, so that one doesn't replace or remove another's. */
        private fun failedTag(recitationId: Int, reciterId: String, suraId: Int?) = "$recitationId/$reciterId/$suraId"

        fun hideFailed(context: Context, recitationId: Int, reciterId: String, suraId: Int?) =
            context.getSystemService(NotificationManager::class.java)
                .cancel(failedTag(recitationId, reciterId, suraId), FAILED_ID)

        fun input(reciterRecitationId: Int, suraId: Int?): Data =
            workDataOf(KEY_RECITER_RECITATION_ID to reciterRecitationId, KEY_SURA_ID to (suraId ?: 0))
    }
}

/** The notification's Cancel button; it also works while no worker runs. */
class CancelAudioDownloadsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        QuranAudioDownloadQueue(context).cancel()
        QuranAudioDownloadWorker.hideNotifications(context)
    }

    companion object {
        fun pendingIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
            context, 0, Intent(context, CancelAudioDownloadsReceiver::class.java), PendingIntent.FLAG_IMMUTABLE
        )
    }
}
