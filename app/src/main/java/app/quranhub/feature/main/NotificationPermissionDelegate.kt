package app.quranhub.feature.main

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat

/** Asks for the notification permission and opens the app's notification settings for [viewModel]. */
class NotificationPermissionDelegate(
    private val activity: ComponentActivity,
    private val viewModel: MainViewModel,
) {
    private val requestPermissionLauncher: ActivityResultLauncher<String> =
        activity.registerForActivityResult(
            ActivityResultContracts.RequestPermission(),
            viewModel::onNotificationPermissionResult,
        )

    fun askNotificationPermission() {
        if (!activityIsInteractive()) return
        val granted = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(activity, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (viewModel.shouldRequestNotificationPermission(Build.VERSION.SDK_INT, granted)) {
            requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun openNotificationSettings() {
        if (!activityIsInteractive()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val settingsIntent =
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, activity.packageName)
            activity.startActivity(settingsIntent)
        }
    }

    private fun activityIsInteractive(): Boolean {
        return !activity.isFinishing && !activity.isDestroyed
    }
}
