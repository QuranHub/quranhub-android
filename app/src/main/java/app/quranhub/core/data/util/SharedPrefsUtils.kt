package app.quranhub.core.data.util

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

object SharedPrefsUtils {

    private const val PREF_FILE_NAME = "mushaf_prefs"

    @JvmStatic
    fun saveString(context: Context, key: String, value: String) {
        getSharedPreference(context).edit { putString(key, value) }
    }

    fun saveFloat(context: Context, key: String, value: Float) {
        getSharedPreference(context).edit { putFloat(key, value) }
    }

    fun getFloat(context: Context, key: String, defValue: Float): Float {
        return getSharedPreference(context).getFloat(key, defValue)
    }

    @JvmStatic
    fun saveInteger(context: Context, key: String, value: Int) {
        getSharedPreference(context).edit { putInt(key, value) }
    }

    @JvmStatic
    fun saveBoolean(context: Context, key: String, value: Boolean) {
        getSharedPreference(context).edit { putBoolean(key, value) }
    }

    @JvmStatic
    fun getInteger(context: Context, key: String, defValue: Int): Int {
        return getSharedPreference(context).getInt(key, defValue)
    }

    @JvmStatic
    fun getBoolean(context: Context, key: String, defValue: Boolean): Boolean {
        return getSharedPreference(context).getBoolean(key, defValue)
    }

    @JvmStatic
    fun getString(context: Context, key: String, defValue: String?): String? {
        return getSharedPreference(context).getString(key, defValue)
    }

    fun saveStringSet(context: Context, key: String, values: Set<String>) {
        getSharedPreference(context).edit { putStringSet(key, values) }
    }

    fun getStringSet(context: Context, key: String): Set<String> {
        return getSharedPreference(context).getStringSet(key, null).orEmpty()
    }

    @JvmStatic
    fun clearPreference(context: Context, key: String) {
        getSharedPreference(context).edit { remove(key) }
    }

    fun contains(context: Context, key: String): Boolean {
        return getSharedPreference(context).contains(key)
    }

    fun clearAll(context: Context) {
        getSharedPreference(context).edit { clear() }
    }

    private fun getSharedPreference(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREF_FILE_NAME, Context.MODE_PRIVATE)
    }
}