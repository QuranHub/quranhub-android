package app.quranhub.testutil

import android.Manifest
import android.content.Context
import android.os.Build
import androidx.test.platform.app.InstrumentationRegistry
import app.quranhub.core.data.local.prefs.AppPreferencesManager

/** Onboarding finished, coach marks seen and notifications allowed, so the reader opens unobstructed. */
fun onboarded(context: Context) {
    AppPreferencesManager.markFirstTimeWizardDone(context)
    AppPreferencesManager.markShowcaseStepSeen(context, AppPreferencesManager.SHOWCASE_SURA_NAME)
    AppPreferencesManager.markShowcaseStepSeen(context, AppPreferencesManager.SHOWCASE_AYA_LONG_CLICK)
    notificationsAllowed(context)
}

/** Grants the notification permission, so its dialog doesn't cover the app after onboarding. */
fun notificationsAllowed(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        InstrumentationRegistry.getInstrumentation().uiAutomation
            .grantRuntimePermission(context.packageName, Manifest.permission.POST_NOTIFICATIONS)
    }
}

/** Onboarded, with the reader set to reopen on [page]. */
fun onboardedOnPage(page: Int): (Context) -> Unit = { context ->
    onboarded(context)
    AppPreferencesManager.persistLastReadPage(context, page)
}
