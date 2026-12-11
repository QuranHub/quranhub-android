package app.quranhub.feature.main

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.createSavedStateHandle
import app.quranhub.R
import app.quranhub.core.common.base.BaseActivity
import app.quranhub.core.common.util.addCrashlyticsCustomKeys
import app.quranhub.core.data.local.prefs.AppPreferencesManager
import app.quranhub.core.ui.theme.QuranhubTheme
import app.quranhub.feature.mushaf.audio_manager.AyaAudioService

/** The app's only activity: it hosts [MainNavHost] and handles launch intents. */
class MainActivity : BaseActivity() {

    private val viewModel: MainViewModel by viewModels {
        viewModelFactory { initializer { MainViewModel(application, createSavedStateHandle()) } }
    }

    private lateinit var notificationPermissionDelegate: NotificationPermissionDelegate

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.AppTheme_NoActionBar)
        super.onCreate(savedInstanceState)
        addCrashlyticsCustomKeys(this)
        notificationPermissionDelegate = NotificationPermissionDelegate(this)
        viewModel.start(
            fromNotification = intent.fromNotification(),
            // The extra stays on the task's root intent, so a relaunch from Recents ignores it.
            reopenSettings = intent.getBooleanExtra(EXTRA_REOPEN_SETTINGS, false) &&
                intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0,
        )
        setContent {
            QuranhubTheme {
                MainNavHost(
                    viewModel = viewModel,
                    onExit = ::finish,
                    onRestart = ::restartInNewLanguage,
                    onOnboardingFinished = {
                        viewModel.onOnboardingFinished()
                        notificationPermissionDelegate.askNotificationPermission()
                    },
                    onLightTopBarChanged = ::applySystemBarStyle,
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // Not over onboarding: the prompt waits until it finishes (see #332).
        if (AppPreferencesManager.isFirstTimeWizardDone(this)) {
            notificationPermissionDelegate.askNotificationPermission()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        viewModel.onNewIntent(intent.fromNotification())
    }

    private fun Intent.fromNotification() = getBooleanExtra(AyaAudioService.FROM_NOTIFICATION, false)

    private fun applySystemBarStyle(lightTopBar: Boolean) {
        enableEdgeToEdge(
            statusBarStyle =
                if (lightTopBar) SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                else SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
    }

    /** A fresh task, so the new locale reaches every screen; Settings reopens when it asked. */
    private fun restartInNewLanguage(reopenSettings: Boolean) {
        startActivity(
            Intent(this, MainActivity::class.java)
                .putExtra(EXTRA_REOPEN_SETTINGS, reopenSettings)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        )
    }

    private companion object {
        const val EXTRA_REOPEN_SETTINGS = "reopen_settings"
    }
}
