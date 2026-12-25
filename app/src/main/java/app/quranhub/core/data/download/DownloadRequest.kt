package app.quranhub.core.data.download

import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.WorkRequest
import java.util.concurrent.TimeUnit

/** Runs the work once there is internet, and again soon after an attempt that failed. */
internal fun OneTimeWorkRequest.Builder.asDownload(): OneTimeWorkRequest.Builder {
    // NetworkType.CONNECTED also needs Android's own connectivity check, which fails where Google is blocked.
    val internet = NetworkRequest.Builder()
        .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        .removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
        .build()
    return setConstraints(Constraints.Builder().setRequiredNetworkRequest(internet, NetworkType.CONNECTED).build())
        .setBackoffCriteria(BackoffPolicy.LINEAR, WorkRequest.MIN_BACKOFF_MILLIS, TimeUnit.MILLISECONDS)
}

/** Whether a failed attempt gets another one. A lost connection always does: the work waits for the next one. */
internal fun canRetry(retries: Int, maxRetries: Int, online: Boolean): Boolean = retries < maxRetries || !online
