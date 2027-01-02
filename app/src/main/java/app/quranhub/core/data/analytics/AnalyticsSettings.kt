package app.quranhub.core.data.analytics

import android.content.Context
import app.quranhub.core.data.Constants
import app.quranhub.core.data.local.prefs.AppPreferencesManager
import app.quranhub.core.data.local.prefs.SharedPrefsUtils

/**
 * Keeps [analytics] on the user's settings, whichever screen changes them: whether it collects, and
 * the user properties. A build where it isn't [allowed] never collects.
 */
class AnalyticsSettings(
    private val context: Context,
    private val analytics: Analytics,
    private val allowed: Boolean,
) {
    private data class Settings(val enabled: Boolean, val userProperties: Map<UserProperty, String>)

    private var sent: Settings? = null

    /** Sends the settings now and after each change. */
    fun follow() {
        send()
        SharedPrefsUtils.registerListener(context) { _, _ -> send() }
    }

    private fun send() {
        val settings = Settings(
            enabled = allowed && AppPreferencesManager.getShareUsageStatisticsSetting(context),
            userProperties = userProperties(),
        )
        // Turning a page saves a preference too.
        if (settings == sent) return
        sent = settings
        analytics.setEnabled(settings.enabled)
        settings.userProperties.forEach(analytics::setUserProperty)
    }

    /** None before onboarding is done: until then they are defaults that nobody chose. */
    private fun userProperties(): Map<UserProperty, String> {
        if (!AppPreferencesManager.isFirstTimeWizardDone(context)) return emptyMap()
        val recitationId = AppPreferencesManager.getRecitationSetting(context)
        return mapOf(
            UserProperty.Recitation to Constants.Recitation.keyForRecitation(recitationId),
            UserProperty.AppLanguage to AppPreferencesManager.getAppLangSetting(context),
            UserProperty.TranslationLanguage to AppPreferencesManager.getQuranTranslationLanguage(context),
        )
    }
}
