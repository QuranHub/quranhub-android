package app.quranhub.core.common.util

import android.content.Context
import android.content.res.Configuration
import app.quranhub.core.data.Constants
import app.quranhub.core.data.local.prefs.AppPreferencesManager
import java.util.Locale
import timber.log.Timber

object LocaleUtils {


    @JvmStatic
    val appLanguage: String
        // Android 15 and later return the new code "id" for Indonesian.
        get() = Locale.getDefault().language.let { if (it == "id") Constants.Language.INDONESIAN_CODE else it }

    /**
     * Applies [langCode] to [ctx] and returns a configuration-wrapped context.
     * minSdk is 24, so createConfigurationContext is always available; the old
     * updateConfiguration / Configuration.locale path is unused and removed.
     */
    @JvmStatic
    fun setAppLanguage(ctx: Context, langCode: String): Context {
        Timber.d("Setting app language: $langCode")
        val locale = Locale.Builder().setLanguage(langCode).build()
        Locale.setDefault(locale)
        val config = Configuration(ctx.resources.configuration)
        config.setLocale(locale)
        return ctx.createConfigurationContext(config)
    }

    @JvmStatic
    fun initAppLanguage(context: Context): Context {
        return setAppLanguage(context, AppPreferencesManager.getAppLangSetting(context))
    }

    fun formatNumber(num: String): String {
        return if (appLanguage == "ar") {
            val arabicNumber = StringBuilder()
            val numMapper = charArrayOf(
                '٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩'
            )
            for (element in num) {
                arabicNumber.append(numMapper[element.toString().toInt()])
            }
            arabicNumber.toString()
        } else {
            num
        }
    }

    @JvmStatic
    fun formatNumber(num: Int): String {
        return formatNumber(num.toString())
    }
}
