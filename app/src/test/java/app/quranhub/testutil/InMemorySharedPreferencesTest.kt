package app.quranhub.testutil

import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class InMemorySharedPreferencesTest {

    private val prefs = InMemorySharedPreferences()

    @Test
    fun `values are not visible until the edit is applied`() {
        val editor = prefs.edit().putString("k", "v")

        assertFalse(prefs.contains("k"))
        editor.apply()
        assertEquals("v", prefs.getString("k", null))
    }

    @Test
    fun `putString with null removes the key`() {
        prefs.edit().putString("k", "v").apply()

        prefs.edit().putString("k", null).apply()

        assertFalse(prefs.contains("k"))
        assertNull(prefs.getString("k", null))
    }

    @Test
    fun `putStringSet with null removes the key`() {
        prefs.edit().putStringSet("k", mutableSetOf("a")).apply()

        prefs.edit().putStringSet("k", null).apply()

        assertFalse(prefs.contains("k"))
    }

    @Test
    fun `remove then put in the same edit keeps the put`() {
        prefs.edit().putString("k", "old").apply()

        prefs.edit().remove("k").putString("k", "new").apply()

        assertEquals("new", prefs.getString("k", null))
    }

    @Test
    fun `put then remove in the same edit removes the key`() {
        prefs.edit().putString("k", "v").remove("k").apply()

        assertFalse(prefs.contains("k"))
    }

    @Test
    fun `clear is applied before the puts of the same edit regardless of call order`() {
        prefs.edit().putString("old", "x").apply()

        prefs.edit().putString("new", "y").clear().apply()

        assertFalse(prefs.contains("old"))
        assertEquals("y", prefs.getString("new", null))
    }

    @Test
    fun `getters return the default for a missing key`() {
        assertEquals("d", prefs.getString("k", "d"))
        assertEquals(3, prefs.getInt("k", 3))
        assertEquals(4L, prefs.getLong("k", 4L))
        assertEquals(1.5f, prefs.getFloat("k", 1.5f), 0f)
        assertTrue(prefs.getBoolean("k", true))
        assertEquals(setOf("a"), prefs.getStringSet("k", mutableSetOf("a")))
    }

    @Test
    fun `reading a key with a different type than it was stored with throws`() {
        prefs.edit().putInt("k", 1).apply()

        assertThrows(ClassCastException::class.java) { prefs.getString("k", null) }
        assertThrows(ClassCastException::class.java) { prefs.getBoolean("k", false) }
        assertThrows(ClassCastException::class.java) { prefs.getFloat("k", 0f) }
    }

    @Test
    fun `a listener sees the new value of an applied edit until it is unregistered`() {
        val seen = mutableListOf<Pair<String?, String?>>()
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { changed, key ->
            seen += key to changed.getString(key, null)
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)

        prefs.edit().putString("k", "v").apply()
        prefs.unregisterOnSharedPreferenceChangeListener(listener)
        prefs.edit().putString("k", "later").apply()

        assertEquals(listOf<Pair<String?, String?>>("k" to "v"), seen)
    }
}
