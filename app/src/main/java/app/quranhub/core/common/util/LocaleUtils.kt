package app.quranhub.core.common.util

import android.content.Context
import android.content.res.Configuration
import app.quranhub.core.data.Constants
import app.quranhub.core.data.local.prefs.AppPreferencesManager
import java.util.Locale
import timber.log.Timber

object LocaleUtils {

    val appLanguage: String
        // Android 15 and later return the new code "id" for Indonesian.
        get() = Locale.getDefault().language.let { if (it == "id") Constants.Language.INDONESIAN_CODE else it }

    /**
     * Applies [langCode] to [ctx] and returns a configuration-wrapped context.
     * minSdk is 24, so createConfigurationContext is always available; the old
     * updateConfiguration / Configuration.locale path is unused and removed.
     */
    fun setAppLanguage(ctx: Context, langCode: String): Context {
        Timber.d("Setting app language: $langCode")
        val locale = Locale.Builder().setLanguage(langCode).build()
        Locale.setDefault(locale)
        val config = Configuration(ctx.resources.configuration)
        config.setLocale(locale)
        return ctx.createConfigurationContext(config)
    }

    fun initAppLanguage(context: Context): Context {
        return setAppLanguage(context, AppPreferencesManager.getAppLangSetting(context))
    }

    /** Writes the digits of [num] the Arabic way when that is the app's language. */
    fun formatNumber(num: String): String =
        if (appLanguage == "ar") num.map { if (it in '0'..'9') '٠' + (it - '0') else it }.joinToString("") else num

    fun formatNumber(num: Int): String {
        return formatNumber(num.toString())
    }
}
