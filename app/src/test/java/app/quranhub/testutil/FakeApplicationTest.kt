package app.quranhub.testutil

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class FakeApplicationTest {

    @Test
    fun `getString returns the configured text`() {
        val app = fakeApplication(strings = mapOf(1 to "Hello"))

        assertEquals("Hello", app.getString(1))
        assertEquals("Hello", app.resources.getString(1))
    }

    @Test
    fun `getString falls back to a deterministic placeholder for unknown ids`() {
        val app = fakeApplication()

        assertEquals("string_42", app.getString(42))
        assertEquals("string_42", app.getString(42))
    }

    @Test
    fun `getString with format args formats the configured text`() {
        val app = fakeApplication(strings = mapOf(7 to "Page %1\$d of %2\$d"))

        assertEquals("Page 3 of 604", app.getString(7, 3, 604))
    }

    @Test
    fun `getStringArray returns the configured array or an empty one`() {
        val app = fakeApplication(stringArrays = mapOf(5 to arrayOf("Al-Fatiha", "Al-Baqara")))

        assertArrayEquals(arrayOf("Al-Fatiha", "Al-Baqara"), app.resources.getStringArray(5))
        assertArrayEquals(emptyArray<String>(), app.resources.getStringArray(6))
    }

    @Test
    fun `applicationContext is the application itself`() {
        val app = fakeApplication(strings = mapOf(1 to "Hello"))

        assertSame(app, app.applicationContext)
        assertEquals("Hello", app.applicationContext.getString(1))
    }
}
