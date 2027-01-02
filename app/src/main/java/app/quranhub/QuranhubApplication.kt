package app.quranhub

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.app.Application
import android.os.StrictMode
import app.quranhub.core.common.image.GlideCacheFetcher
import app.quranhub.core.data.analytics.AnalyticsSettings
import app.quranhub.core.data.analytics.FirebaseUsageAnalytics
import app.quranhub.core.data.local.prefs.initAppLanguage
import app.quranhub.core.data.service.createMessagesChannel
import app.quranhub.core.data.service.updateLanguageTopic
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import com.google.firebase.Firebase
import com.google.firebase.appcheck.appCheck
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import com.google.firebase.initialize
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import timber.log.Timber
import java.util.Locale

open class QuranhubApplication : Application(), SingletonImageLoader.Factory {

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
            // StrictMode.enableDefaults() would turn off the crash on network access that release builds have.
            StrictMode.setThreadPolicy(StrictMode.ThreadPolicy.Builder(StrictMode.getThreadPolicy()).detectAll().penaltyLog().build())
            StrictMode.setVmPolicy(StrictMode.VmPolicy.Builder(StrictMode.getVmPolicy()).detectAll().penaltyLog().build())
        }
        initAppLanguage(this)

        // Initialize App Check with the Play Integrity provider.
        // Must run before any other Firebase SDK is used.
        Firebase.initialize(context = this)
        Firebase.appCheck.installAppCheckProviderFactory(
            PlayIntegrityAppCheckProviderFactory.getInstance()
        )

        AnalyticsSettings(this, FirebaseUsageAnalytics(this), allowed = BuildConfig.ANALYTICS_ALLOWED).follow()

        createMessagesChannel(this)
        CoroutineScope(Dispatchers.IO).launch {
            val messaging = FirebaseMessaging.getInstance()
            try {
                updateLanguageTopic(
                    this@QuranhubApplication,
                    subscribe = { messaging.subscribeToTopic(it).await() },
                    unsubscribe = { messaging.unsubscribeFromTopic(it).await() },
                )
            } catch (e: Exception) {
                Timber.w(e, "Couldn't change the language of the messages")
            }
        }
    }

    // Called by the system when the device configuration changes while your component is running.
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)

        // Android resets the locale for the top level resources back to the device default
        // on every application restart and configuration change.
        initAppLanguage(this)
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components { add(GlideCacheFetcher.Factory(cacheDir.resolve(GlideCacheFetcher.DIRECTORY))) }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    // Room for every page of a mushaf downloaded for offline reading.
                    .maxSizeBytes(250L * 1024 * 1024)
                    .build()
            }
            .build()

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(initAppLanguage(base))
    }

    @Volatile
    private var localized: Resources? = null

    // The base context keeps the language the process started in, and ViewModels read their texts from here.
    override fun getResources(): Resources {
        val current = localized ?: super.getResources()
        if (current.configuration.locales[0] == Locale.getDefault()) return current
        return initAppLanguage(baseContext).resources.also { localized = it }
    }
}