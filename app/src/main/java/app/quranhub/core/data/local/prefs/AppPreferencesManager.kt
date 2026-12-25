package app.quranhub.core.data.local.prefs

import android.content.Context
import androidx.core.content.edit
import app.quranhub.core.data.Constants
import app.quranhub.core.common.util.LocaleUtils.appLanguage
import app.quranhub.core.common.util.QuranPageZoom
import app.quranhub.core.data.util.SharedPrefsUtils.clearPreference
import app.quranhub.core.data.util.SharedPrefsUtils.contains
import app.quranhub.core.data.util.SharedPrefsUtils.getBoolean
import app.quranhub.core.data.util.SharedPrefsUtils.getFloat
import app.quranhub.core.data.util.SharedPrefsUtils.getInteger
import app.quranhub.core.data.util.SharedPrefsUtils.getString
import app.quranhub.core.data.util.SharedPrefsUtils.getStringSet
import app.quranhub.core.data.util.SharedPrefsUtils.saveBoolean
import app.quranhub.core.data.util.SharedPrefsUtils.saveFloat
import app.quranhub.core.data.util.SharedPrefsUtils.saveInteger
import app.quranhub.core.data.util.SharedPrefsUtils.saveString
import app.quranhub.core.data.util.SharedPrefsUtils.saveStringSet

object AppPreferencesManager {

    private const val PREF_NIGHT_MODE_SETTING = "PREF_NIGHT_MODE_SETTING"
    private const val PREF_QURAN_PAGE_SCALE = "PREF_QURAN_PAGE_SCALE"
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

    // FancyShowCaseView's file and showOnce ids: renaming any of them shows the coach mark again to users who saw it.
    private const val SHOWCASE_PREFS = "PrefShowCaseView"
    const val SHOWCASE_SURA_NAME = "sura_name_showcase"
    const val SHOWCASE_AYA_LONG_CLICK = "aya_longclick_showcase"

    @JvmStatic
    fun getNightModeSetting(context: Context): Boolean {
        return getBoolean(context, PREF_NIGHT_MODE_SETTING, false)
    }

    @JvmStatic
    fun persistNightModeSetting(context: Context, nightMode: Boolean) {
        saveBoolean(context, PREF_NIGHT_MODE_SETTING, nightMode)
    }

    @JvmStatic
    fun getQuranPageZoomScaleSetting(context: Context): Float {
        return QuranPageZoom.normalize(getFloat(context, PREF_QURAN_PAGE_SCALE, QuranPageZoom.MIN_SCALE))
    }

    @JvmStatic
    fun persistQuranPageZoomScaleSetting(context: Context, scale: Float) {
        saveFloat(context, PREF_QURAN_PAGE_SCALE, QuranPageZoom.normalize(scale))
    }

    @JvmStatic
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

    @JvmStatic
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

    fun persistReciterSheikhSetting(context: Context, reciterSheikhId: String?) {
        saveString(context, PREF_RECITER_SHEIKH_SETTING, reciterSheikhId!!)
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

    @JvmStatic
    fun getQuranTranslationLanguage(context: Context): String {
        return getString(
            context, PREF_QURAN_TRANSLATION_LANGUAGE, getAppLangSetting(context)
        )!!
    }

    @JvmStatic
    fun persistQuranTranslationLanguage(context: Context, langCode: String) {
        forgettingOtherLanguagesBook(context) { saveString(context, PREF_QURAN_TRANSLATION_LANGUAGE, langCode) }
    }

    /** The picked book is in the translation language, which is the app's until one is picked. */
    private inline fun forgettingOtherLanguagesBook(context: Context, saveLanguage: () -> Unit) {
        val language = getQuranTranslationLanguage(context)
        saveLanguage()
        if (getQuranTranslationLanguage(context) != language) resetQuranTranslationBook(context)
    }

    @JvmStatic
    fun getQuranTranslationBook(context: Context): String? {
        return getString(context, PREF_QURAN_TRANSLATION_BOOK, null)
    }

    @JvmStatic
    fun persistQuranTranslationBook(context: Context, translationBookId: String) {
        saveString(context, PREF_QURAN_TRANSLATION_BOOK, translationBookId)
    }

    fun resetQuranTranslationBook(context: Context) {
        clearPreference(context, PREF_QURAN_TRANSLATION_BOOK)
    }

    fun getQuranBookDbName(context: Context): String? {
        return getString(context, "book_db_name", null)
    }

    @JvmStatic
    fun persistBookDbName(context: Context, dbName: String) {
        saveString(context, "book_db_name", dbName)
    }

    fun getQuranBookName(context: Context): String? {
        return getString(context, "book_db_name", null)
    }

    @JvmStatic
    fun persistBookName(context: Context, dbName: String) {
        saveString(context, "book_db_name", dbName)
    }

    fun isShowcaseStepSeen(context: Context, key: String): Boolean =
        context.getSharedPreferences(SHOWCASE_PREFS, Context.MODE_PRIVATE).getBoolean(key, false)

    fun markShowcaseStepSeen(context: Context, key: String) {
        context.getSharedPreferences(SHOWCASE_PREFS, Context.MODE_PRIVATE).edit { putBoolean(key, true) }
    }
}
