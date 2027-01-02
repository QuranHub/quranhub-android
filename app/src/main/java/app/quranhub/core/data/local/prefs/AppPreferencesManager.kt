package app.quranhub.core.data.local.prefs

import android.content.Context
import androidx.core.content.edit
import app.quranhub.core.common.util.LocaleUtils.appLanguage
import app.quranhub.core.common.util.QuranPageZoom
import app.quranhub.core.data.Constants
import app.quranhub.core.data.local.prefs.SharedPrefsUtils.clearPreference
import app.quranhub.core.data.local.prefs.SharedPrefsUtils.contains
import app.quranhub.core.data.local.prefs.SharedPrefsUtils.getBoolean
import app.quranhub.core.data.local.prefs.SharedPrefsUtils.getFloat
import app.quranhub.core.data.local.prefs.SharedPrefsUtils.getInteger
import app.quranhub.core.data.local.prefs.SharedPrefsUtils.getString
import app.quranhub.core.data.local.prefs.SharedPrefsUtils.getStringSet
import app.quranhub.core.data.local.prefs.SharedPrefsUtils.saveBoolean
import app.quranhub.core.data.local.prefs.SharedPrefsUtils.saveFloat
import app.quranhub.core.data.local.prefs.SharedPrefsUtils.saveInteger
import app.quranhub.core.data.local.prefs.SharedPrefsUtils.saveString
import app.quranhub.core.data.local.prefs.SharedPrefsUtils.saveStringSet

object AppPreferencesManager {

    private const val PREF_NIGHT_MODE_SETTING = "PREF_NIGHT_MODE_SETTING"
    private const val PREF_QURAN_PAGE_SCALE = "PREF_QURAN_PAGE_SCALE"
    private const val PREF_QURAN_PAGE_SCALE_LANDSCAPE = "PREF_QURAN_PAGE_SCALE_LANDSCAPE"
    private const val PREF_APP_LANG_SETTING = "PREF_APP_LANG_SETTING"
    private const val PREF_SCREEN_READING_BACKLIGHT_SETTING =
        "PREF_SCREEN_READING_BACKLIGHT_SETTING"
    private const val PREF_LAST_READ_PAGE_SETTING = "PREF_LAST_READ_PAGE"
    private const val PREF_LAST_READ_PAGE_NUMBER = "PREF_LAST_READ_PAGE_NUMBER"
    private const val LEGACY_LAST_OPEN_PAGER_INDEX = "last_open_page"
    private const val PREF_RECITATION_SETTING = "PREF_RECITATION_SETTING"
    private const val PREF_FIRST_TIME_WIZARD_SHOW_FLAG = "PREF_FIRST_TIME_WIZARD_SHOW_FLAG"
    private const val PREF_QURAN_TRANSLATION_LANGUAGE = "PREF_QURAN_TRANSLATION_LANGUAGE"
    private const val PREF_QURAN_TRANSLATION_BOOK = "PREF_QURAN_TRANSLATION_BOOK"
    private const val PREF_RECITER_SHEIKH_SETTING = "PREF_RECITER_SHEIKH_SETTING"
    private const val PREF_MESSAGES_TOPICS = "PREF_MESSAGES_TOPICS"
    private const val PREF_SHARE_USAGE_STATISTICS = "PREF_SHARE_USAGE_STATISTICS"

    // FancyShowCaseView's file and showOnce ids: renaming any of them shows the coach mark again to users who saw it.
    private const val SHOWCASE_PREFS = "PrefShowCaseView"
    const val SHOWCASE_SURA_NAME = "sura_name_showcase"
    const val SHOWCASE_AYA_LONG_CLICK = "aya_longclick_showcase"

    fun getNightModeSetting(context: Context): Boolean {
        return getBoolean(context, PREF_NIGHT_MODE_SETTING, false)
    }

    fun persistNightModeSetting(context: Context, nightMode: Boolean) {
        saveBoolean(context, PREF_NIGHT_MODE_SETTING, nightMode)
    }

    fun getQuranPageZoomScaleSetting(context: Context, landscape: Boolean): Float {
        return QuranPageZoom.normalize(getFloat(context, pageScaleKey(landscape), QuranPageZoom.MIN_SCALE))
    }

    fun persistQuranPageZoomScaleSetting(context: Context, landscape: Boolean, scale: Float) {
        saveFloat(context, pageScaleKey(landscape), QuranPageZoom.normalize(scale))
    }

    private fun pageScaleKey(landscape: Boolean) =
        if (landscape) PREF_QURAN_PAGE_SCALE_LANDSCAPE else PREF_QURAN_PAGE_SCALE

    fun getAppLangSetting(context: Context): String {
        val defaultLangCode: String = if (Constants.Language.CODES.contains(appLanguage)) {
            // System-defined app language is supported
            appLanguage
        } else {
            Constants.Language.DEFAULT_APP_LANGUAGE
        }
        return getString(
            context, PREF_APP_LANG_SETTING, defaultLangCode
        )!!
    }

    fun persistAppLangSetting(context: Context, langCode: String) {
        forgettingOtherLanguagesBook(context) { saveString(context, PREF_APP_LANG_SETTING, langCode) }
    }

    /** The topics the device may be subscribed to. */
    fun getMessagesTopics(context: Context): Set<String> = getStringSet(context, PREF_MESSAGES_TOPICS)

    fun persistMessagesTopics(context: Context, topics: Set<String>) {
        saveStringSet(context, PREF_MESSAGES_TOPICS, topics)
    }

    fun getScreenReadingBacklightSetting(context: Context): Boolean {
        return getBoolean(context, PREF_SCREEN_READING_BACKLIGHT_SETTING, true)
    }

    fun persistScreenReadingBacklightSetting(context: Context, enable: Boolean) {
        saveBoolean(context, PREF_SCREEN_READING_BACKLIGHT_SETTING, enable)
    }

    fun getLastReadPageSetting(context: Context): Boolean {
        return getBoolean(context, PREF_LAST_READ_PAGE_SETTING, true)
    }

    fun persistLastReadPageSetting(context: Context, enable: Boolean) {
        saveBoolean(context, PREF_LAST_READ_PAGE_SETTING, enable)
    }

    fun getShareUsageStatisticsSetting(context: Context): Boolean {
        return getBoolean(context, PREF_SHARE_USAGE_STATISTICS, true)
    }

    fun persistShareUsageStatisticsSetting(context: Context, enable: Boolean) {
        saveBoolean(context, PREF_SHARE_USAGE_STATISTICS, enable)
    }

    fun getLastReadPage(context: Context): Int {
        if (!contains(context, PREF_LAST_READ_PAGE_NUMBER)) migrateLegacyLastOpenIndex(context)
        return getInteger(context, PREF_LAST_READ_PAGE_NUMBER, 1)
    }

    fun persistLastReadPage(context: Context, page: Int) {
        saveInteger(context, PREF_LAST_READ_PAGE_NUMBER, page)
    }

    // The old reader stored an inverted pager index (page 1 at index 603).
    private fun migrateLegacyLastOpenIndex(context: Context) {
        val pages = Constants.Quran.NUM_OF_PAGES
        val legacyIndex = getInteger(context, LEGACY_LAST_OPEN_PAGER_INDEX, pages - 1)
        persistLastReadPage(context, (pages - legacyIndex).coerceIn(1, pages))
        clearPreference(context, LEGACY_LAST_OPEN_PAGER_INDEX)
    }

    fun getRecitationSetting(context: Context): Int {
        return getInteger(context, PREF_RECITATION_SETTING, Constants.Recitation.HAFS_ID)
    }

    /**
     * Changing the recitation will also reset the current reciter sheikh setting.
     *
     * @param context
     * @param recitationId
     * @return Whether the recitation setting has changed (and the reciter was reset) or not.
     */
    fun persistRecitationSetting(context: Context, recitationId: Int): Boolean {
        if (recitationId != getRecitationSetting(context)) {
            resetReciterSheikhSetting(context)
            saveInteger(context, PREF_RECITATION_SETTING, recitationId)
            return true
        }
        return false
    }

    fun getReciterSheikhSetting(context: Context): String? {
        return getString(context, PREF_RECITER_SHEIKH_SETTING, null)
    }

    fun persistReciterSheikhSetting(context: Context, reciterSheikhId: String) {
        saveString(context, PREF_RECITER_SHEIKH_SETTING, reciterSheikhId)
    }

    fun resetReciterSheikhSetting(context: Context) {
        clearPreference(context, PREF_RECITER_SHEIKH_SETTING)
    }

    fun isFirstTimeWizardDone(context: Context): Boolean {
        return getBoolean(context, PREF_FIRST_TIME_WIZARD_SHOW_FLAG, false)
    }

    fun markFirstTimeWizardDone(context: Context) {
        saveBoolean(context, PREF_FIRST_TIME_WIZARD_SHOW_FLAG, true)
    }

    fun getQuranTranslationLanguage(context: Context): String {
        return getString(
            context, PREF_QURAN_TRANSLATION_LANGUAGE, getAppLangSetting(context)
        )!!
    }

    fun persistQuranTranslationLanguage(context: Context, langCode: String) {
        forgettingOtherLanguagesBook(context) { saveString(context, PREF_QURAN_TRANSLATION_LANGUAGE, langCode) }
    }

    /** The picked book is in the translation language, which is the app's until one is picked. */
    private inline fun forgettingOtherLanguagesBook(context: Context, saveLanguage: () -> Unit) {
        val language = getQuranTranslationLanguage(context)
        saveLanguage()
        if (getQuranTranslationLanguage(context) != language) resetQuranTranslationBook(context)
    }

    fun getQuranTranslationBook(context: Context): String? {
        return getString(context, PREF_QURAN_TRANSLATION_BOOK, null)
    }

    fun persistQuranTranslationBook(context: Context, translationBookId: String) {
        saveString(context, PREF_QURAN_TRANSLATION_BOOK, translationBookId)
    }

    fun resetQuranTranslationBook(context: Context) {
        clearPreference(context, PREF_QURAN_TRANSLATION_BOOK)
    }

    fun isShowcaseStepSeen(context: Context, key: String): Boolean =
        context.getSharedPreferences(SHOWCASE_PREFS, Context.MODE_PRIVATE).getBoolean(key, false)

    fun markShowcaseStepSeen(context: Context, key: String) {
        context.getSharedPreferences(SHOWCASE_PREFS, Context.MODE_PRIVATE).edit { putBoolean(key, true) }
    }
}
