package app.quranhub.core.common.util

import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test

class LocaleUtilsTest {

    private lateinit var originalLocale: Locale

    @Before
    fun saveDefaultLocale() {
        originalLocale = Locale.getDefault()
    }

    @After
    fun restoreDefaultLocale() {
        Locale.setDefault(originalLocale)
    }

    private fun useLanguage(language: String) = Locale.setDefault(Locale(language))

    @Test
    fun `appLanguage follows the default locale`() {
        useLanguage("ar")
        assertEquals("ar", LocaleUtils.appLanguage)

        useLanguage("fr")
        assertEquals("fr", LocaleUtils.appLanguage)
    }

    @Test
    fun `indonesian keeps the app's language code when the system uses the new one`() {
        Locale.setDefault(Locale.forLanguageTag("id-ID"))

        assertEquals("in", LocaleUtils.appLanguage)
    }

    @Test
    fun `arabic maps every western digit to its arabic-indic digit`() {
        useLanguage("ar")

        assertEquals("٠١٢٣٤٥٦٧٨٩", LocaleUtils.formatNumber("0123456789"))
    }

    @Test
    fun `arabic formats a multi-digit int`() {
        useLanguage("ar")

        assertEquals("١١٤", LocaleUtils.formatNumber(114))
    }

    @Test
    fun `arabic keeps leading zeros of a string`() {
        useLanguage("ar")

        assertEquals("٠٠١", LocaleUtils.formatNumber("001"))
    }

    @Test
    fun `arabic formats zero`() {
        useLanguage("ar")

        assertEquals("٠", LocaleUtils.formatNumber(0))
    }

    @Test
    fun `arabic formats an empty string as empty`() {
        useLanguage("ar")

        assertEquals("", LocaleUtils.formatNumber(""))
    }

    @Test
    fun `arabic leaves digits that are already arabic-indic unchanged`() {
        useLanguage("ar")

        assertEquals("٣٤", LocaleUtils.formatNumber("٣٤"))
    }

    @Test
    fun `english returns the string unchanged`() {
        useLanguage("en")

        assertEquals("0123456789", LocaleUtils.formatNumber("0123456789"))
    }

    @Test
    fun `english formats an int as plain digits`() {
        useLanguage("en")

        assertEquals("286", LocaleUtils.formatNumber(286))
    }

    @Test
    fun `other languages return the input unchanged including non-digits`() {
        useLanguage("fr")

        assertEquals("-1.5,2", LocaleUtils.formatNumber("-1.5,2"))
    }

    @Test
    fun `english returns non-digit input unchanged`() {
        useLanguage("en")

        assertEquals("-1.5", LocaleUtils.formatNumber("-1.5"))
    }

    @Test
    fun `english formats an empty string as empty`() {
        useLanguage("en")

        assertEquals("", LocaleUtils.formatNumber(""))
    }

    // KNOWN ISSUE (#383): the Arabic branch converts every character with `toInt()`, so any
    // non-digit throws instead of being passed through. This pins the CURRENT behavior; when
    // the bug is fixed these tests should be replaced with ones asserting the pass-through.
    @Test
    fun `KNOWN ISSUE arabic throws NumberFormatException on a decimal point`() {
        useLanguage("ar")

        assertThrows(NumberFormatException::class.java) { LocaleUtils.formatNumber("1.5") }
    }

    @Test
    fun `KNOWN ISSUE arabic throws NumberFormatException on a minus sign`() {
        useLanguage("ar")

        assertThrows(NumberFormatException::class.java) { LocaleUtils.formatNumber("-1") }
    }

    @Test
    fun `KNOWN ISSUE arabic throws NumberFormatException for a negative int`() {
        useLanguage("ar")

        assertThrows(NumberFormatException::class.java) { LocaleUtils.formatNumber(-5) }
    }
}
