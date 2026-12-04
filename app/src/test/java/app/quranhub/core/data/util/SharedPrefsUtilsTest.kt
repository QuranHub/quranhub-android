package app.quranhub.core.data.util

import app.quranhub.testutil.InMemoryPreferencesApplication
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SharedPrefsUtilsTest {

    private lateinit var context: InMemoryPreferencesApplication

    @Before
    fun setUp() {
        context = InMemoryPreferencesApplication()
    }

    @Test
    fun `getters return the supplied default when nothing is saved`() {
        assertEquals("fallback", SharedPrefsUtils.getString(context, "k", "fallback"))
        assertNull(SharedPrefsUtils.getString(context, "k", null))
        assertEquals(7, SharedPrefsUtils.getInteger(context, "k", 7))
        assertEquals(1.25f, SharedPrefsUtils.getFloat(context, "k", 1.25f), 0f)
        assertTrue(SharedPrefsUtils.getBoolean(context, "k", true))
        assertFalse(SharedPrefsUtils.getBoolean(context, "k", false))
    }

    @Test
    fun `saved values are read back for every type`() {
        SharedPrefsUtils.saveString(context, "s", "value")
        SharedPrefsUtils.saveInteger(context, "i", 42)
        SharedPrefsUtils.saveFloat(context, "f", 1.5f)
        SharedPrefsUtils.saveBoolean(context, "b", true)

        assertEquals("value", SharedPrefsUtils.getString(context, "s", null))
        assertEquals(42, SharedPrefsUtils.getInteger(context, "i", 0))
        assertEquals(1.5f, SharedPrefsUtils.getFloat(context, "f", 0f), 0f)
        assertTrue(SharedPrefsUtils.getBoolean(context, "b", false))
    }

    @Test
    fun `saving a key again overwrites its previous value`() {
        SharedPrefsUtils.saveString(context, "k", "old")
        SharedPrefsUtils.saveString(context, "k", "new")

        assertEquals("new", SharedPrefsUtils.getString(context, "k", null))
    }

    @Test
    fun `clearPreference removes only that key`() {
        SharedPrefsUtils.saveString(context, "a", "1")
        SharedPrefsUtils.saveString(context, "b", "2")

        SharedPrefsUtils.clearPreference(context, "a")

        assertNull(SharedPrefsUtils.getString(context, "a", null))
        assertEquals("2", SharedPrefsUtils.getString(context, "b", null))
    }

    @Test
    fun `clearAll removes every saved key`() {
        SharedPrefsUtils.saveString(context, "a", "1")
        SharedPrefsUtils.saveBoolean(context, "b", true)

        SharedPrefsUtils.clearAll(context)

        assertNull(SharedPrefsUtils.getString(context, "a", null))
        assertFalse(SharedPrefsUtils.getBoolean(context, "b", false))
    }

    @Test
    fun `all values are stored in the mushaf_prefs file`() {
        SharedPrefsUtils.saveString(context, "k", "v")

        assertEquals("v", context.preferences("mushaf_prefs").getString("k", null))
    }
}
