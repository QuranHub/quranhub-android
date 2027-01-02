package app.quranhub.testutil

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import java.util.Collections
import java.util.WeakHashMap

/**
 * An [Application] whose `getSharedPreferences` returns in-memory [SharedPreferences], so code that
 * reads/writes preferences through a `Context` (`SharedPrefsUtils`, `AppPreferencesManager`) runs on
 * the plain JVM.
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

/**
 * Minimal in-memory [SharedPreferences]. Edits are applied on `apply()`/`commit()` (both
 * synchronously), and the editor follows the Android semantics tests can observe:
 * `putString`/`putStringSet` with `null` removes the key, `clear()` is applied before the puts of
 * the same editor regardless of call order, and a getter for a key stored with another type throws
 * [ClassCastException].
 *
 * Known deviations from Android (do not rely on them in tests, and don't assume this fake proves
 * the behavior):
 * - Change listeners are notified synchronously, once per key of the edit whether or not its value
 *   changed.
 * - Nothing is persisted to disk and there is no `apply()` vs `commit()` asynchrony; `commit()`
 *   always returns `true`.
 * - `getStringSet` returns the stored instance, not a defensive copy.
 * - The `mode` passed to `getSharedPreferences` is ignored.
 */
class InMemorySharedPreferences : SharedPreferences {

    private val values = mutableMapOf<String, Any>()
    // Held weakly, as on Android.
    private val listeners =
        Collections.newSetFromMap(WeakHashMap<SharedPreferences.OnSharedPreferenceChangeListener, Boolean>())

    override fun getAll(): MutableMap<String, *> = values.toMutableMap()

    override fun getString(key: String, defValue: String?): String? =
        if (key in values) values[key] as String else defValue

    @Suppress("UNCHECKED_CAST")
    override fun getStringSet(key: String, defValues: MutableSet<String>?): MutableSet<String>? =
        if (key in values) values[key] as MutableSet<String> else defValues

    override fun getInt(key: String, defValue: Int): Int =
        if (key in values) values[key] as Int else defValue

    override fun getLong(key: String, defValue: Long): Long =
        if (key in values) values[key] as Long else defValue

    override fun getFloat(key: String, defValue: Float): Float =
        if (key in values) values[key] as Float else defValue

    override fun getBoolean(key: String, defValue: Boolean): Boolean =
        if (key in values) values[key] as Boolean else defValue

    override fun contains(key: String): Boolean = values.containsKey(key)

    override fun edit(): SharedPreferences.Editor = Editor()

    override fun registerOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener
    ) {
        listeners += listener
    }

    override fun unregisterOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener
    ) {
        listeners -= listener
    }

    private inner class Editor : SharedPreferences.Editor {
        // Last write per key wins; a null value means "remove", as on Android.
        private val modified = mutableMapOf<String, Any?>()
        private var clearAll = false

        private fun put(key: String, value: Any?) = apply { modified[key] = value }

        override fun putString(key: String, value: String?) = put(key, value)
        override fun putStringSet(key: String, values: MutableSet<String>?) = put(key, values)
        override fun putInt(key: String, value: Int) = put(key, value)
        override fun putLong(key: String, value: Long) = put(key, value)
        override fun putFloat(key: String, value: Float) = put(key, value)
        override fun putBoolean(key: String, value: Boolean) = put(key, value)

        override fun remove(key: String) = apply { modified[key] = null }

        // Like Android: puts made before clear() in the same editor still take effect.
        override fun clear() = apply { clearAll = true }

        override fun commit(): Boolean {
            if (clearAll) values.clear()
            for ((key, value) in modified) {
                if (value == null) values.remove(key) else values[key] = value
            }
            for (key in modified.keys) {
                listeners.toList().forEach { it.onSharedPreferenceChanged(this@InMemorySharedPreferences, key) }
            }
            return true
        }

        override fun apply() {
            commit()
        }
    }
}
