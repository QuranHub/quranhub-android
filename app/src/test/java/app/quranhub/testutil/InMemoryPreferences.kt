package app.quranhub.testutil

import android.app.Application
import android.content.Context
import android.content.SharedPreferences

/**
 * An [Application] whose `getSharedPreferences` returns in-memory [SharedPreferences], so code that
 * reads/writes preferences through a `Context` (`SharedPrefsUtils`, `AppPreferencesManager`) runs on
 * the plain JVM without Robolectric.
 *
 * Each preferences file name gets its own store, like on a device. [applicationContext] returns
 * this instance, so `application.applicationContext` behaves consistently.
 */
class InMemoryPreferencesApplication : Application() {

    private val files = mutableMapOf<String, InMemorySharedPreferences>()

    override fun getSharedPreferences(name: String, mode: Int): SharedPreferences =
        files.getOrPut(name) { InMemorySharedPreferences() }

    override fun getApplicationContext(): Context = this

    /** Raw access to a preferences file for assertions on stored keys/values. */
    fun preferences(name: String): InMemorySharedPreferences =
        getSharedPreferences(name, MODE_PRIVATE) as InMemorySharedPreferences
}

/** Minimal in-memory [SharedPreferences]; edits are applied on `apply()`/`commit()` like the real one. */
class InMemorySharedPreferences : SharedPreferences {

    private val values = mutableMapOf<String, Any?>()

    override fun getAll(): MutableMap<String, *> = values.toMutableMap()

    override fun getString(key: String, defValue: String?): String? =
        values[key] as? String ?: defValue

    @Suppress("UNCHECKED_CAST")
    override fun getStringSet(key: String, defValues: MutableSet<String>?): MutableSet<String>? =
        values[key] as? MutableSet<String> ?: defValues

    override fun getInt(key: String, defValue: Int): Int = values[key] as? Int ?: defValue

    override fun getLong(key: String, defValue: Long): Long = values[key] as? Long ?: defValue

    override fun getFloat(key: String, defValue: Float): Float = values[key] as? Float ?: defValue

    override fun getBoolean(key: String, defValue: Boolean): Boolean =
        values[key] as? Boolean ?: defValue

    override fun contains(key: String): Boolean = values.containsKey(key)

    override fun edit(): SharedPreferences.Editor = Editor()

    override fun registerOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener
    ) = Unit

    override fun unregisterOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener
    ) = Unit

    private inner class Editor : SharedPreferences.Editor {
        private val pending = mutableMapOf<String, Any?>()
        private val removed = mutableSetOf<String>()
        private var clearAll = false

        private fun put(key: String, value: Any?) = apply {
            removed.remove(key)
            pending[key] = value
        }

        override fun putString(key: String, value: String?) = put(key, value)
        override fun putStringSet(key: String, values: MutableSet<String>?) = put(key, values)
        override fun putInt(key: String, value: Int) = put(key, value)
        override fun putLong(key: String, value: Long) = put(key, value)
        override fun putFloat(key: String, value: Float) = put(key, value)
        override fun putBoolean(key: String, value: Boolean) = put(key, value)

        override fun remove(key: String) = apply {
            pending.remove(key)
            removed.add(key)
        }

        override fun clear() = apply {
            pending.clear()
            removed.clear()
            clearAll = true
        }

        override fun commit(): Boolean {
            if (clearAll) values.clear()
            removed.forEach { values.remove(it) }
            values.putAll(pending)
            return true
        }

        override fun apply() {
            commit()
        }
    }
}
