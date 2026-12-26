package app.quranhub.core.data.local.prefs

import android.content.Context
import app.quranhub.core.common.util.LocaleUtils.setAppLanguage

/** Applies the app language that the user chose to [context], see [setAppLanguage]. */
fun initAppLanguage(context: Context): Context =
    setAppLanguage(context, AppPreferencesManager.getAppLangSetting(context))
