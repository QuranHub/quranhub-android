package app.quranhub.feature.main

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.quranhub.core.data.local.prefs.AppPreferencesManager
import app.quranhub.core.ui.theme.QuranhubTheme
import kotlinx.coroutines.launch

/** The app's only activity: it hosts [MainNavHost] and handles launch intents. */
class MainActivity : BaseActivity() {

    private val viewModel: MainViewModel by viewModels {
        viewModelFactory { initializer { MainViewModel(application, createSavedStateHandle()) } }
    }

    private lateinit var notificationPermissionDelegate: NotificationPermissionDelegate

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        addCrashlyticsCustomKeys(this)
        notificationPermissionDelegate = NotificationPermissionDelegate(this, viewModel)
        viewModel.start(
            reopenSettings = intent.getBooleanExtra(EXTRA_REOPEN_SETTINGS, false),
            intentFlags = intent.flags,
        )
        lifecycleScope.launch { repeatOnLifecycle(Lifecycle.State.RESUMED) { viewModel.logScreenViews() } }
        setContent {
            QuranhubTheme {
                MainNavHost(
                    viewModel = viewModel,
                    onRestart = ::restartInNewLanguage,
                    onOnboardingFinished = {
                        viewModel.onOnboardingFinished()
                        notificationPermissionDelegate.askNotificationPermission()
                    },
                    onLightTopBarChanged = ::applySystemBarStyle,
                    onOpenNotificationSettings = notificationPermissionDelegate::openNotificationSettings,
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
        viewModel.onNewIntent(intent.flags)
    }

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
