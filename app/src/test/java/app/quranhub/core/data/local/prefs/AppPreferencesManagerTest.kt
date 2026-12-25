package app.quranhub.core.data.local.prefs

import app.quranhub.core.common.util.QuranPageZoom
import app.quranhub.core.data.Constants
import app.quranhub.core.data.util.SharedPrefsUtils
import app.quranhub.testutil.InMemoryPreferencesApplication
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.Locale

class AppPreferencesManagerTest {

    private lateinit var context: InMemoryPreferencesApplication
    private lateinit var originalLocale: Locale

    @Before
    fun setUp() {
        context = InMemoryPreferencesApplication()
        originalLocale = Locale.getDefault()
        Locale.setDefault(Locale.ENGLISH)
    }

    @After
    fun tearDown() {
        Locale.setDefault(originalLocale)
    }

    // region defaults

    @Test
    fun `night mode is off by default`() {
        assertFalse(AppPreferencesManager.getNightModeSetting(context))
    }

    @Test
    fun `screen reading backlight is on by default`() {
        assertTrue(AppPreferencesManager.getScreenReadingBacklightSetting(context))
    }

    @Test
    fun `last read page is enabled by default`() {
        assertTrue(AppPreferencesManager.getLastReadPageSetting(context))
    }

    @Test
    fun `recitation is Hafs by default`() {
        assertEquals(Constants.Recitation.HAFS_ID, AppPreferencesManager.getRecitationSetting(context))
    }

    @Test
    fun `first time wizard is not done by default`() {
        assertFalse(AppPreferencesManager.isFirstTimeWizardDone(context))
    }

    @Test
    fun `reciter sheikh translation book and book names are unset by default`() {
        assertNull(AppPreferencesManager.getReciterSheikhSetting(context))
        assertNull(AppPreferencesManager.getQuranTranslationBook(context))
        assertNull(AppPreferencesManager.getQuranBookDbName(context))
        assertNull(AppPreferencesManager.getQuranBookName(context))
    }

    // endregion

    // region simple settings round trip

    @Test
    fun `persisted flags are read back`() {
        AppPreferencesManager.persistNightModeSetting(context, true)
        AppPreferencesManager.persistScreenReadingBacklightSetting(context, false)
        AppPreferencesManager.persistLastReadPageSetting(context, false)
        AppPreferencesManager.markFirstTimeWizardDone(context)

        assertTrue(AppPreferencesManager.getNightModeSetting(context))
        assertFalse(AppPreferencesManager.getScreenReadingBacklightSetting(context))
        assertFalse(AppPreferencesManager.getLastReadPageSetting(context))
        assertTrue(AppPreferencesManager.isFirstTimeWizardDone(context))
    }

    // endregion

    // region app language

    @Test
    fun `app language follows the system language when it is supported`() {
        Locale.setDefault(Locale("ar"))

        assertEquals("ar", AppPreferencesManager.getAppLangSetting(context))
    }

    @Test
    fun `app language falls back to the default when the system language is unsupported`() {
        Locale.setDefault(Locale.GERMAN)

        assertEquals(
            Constants.Language.DEFAULT_APP_LANGUAGE,
            AppPreferencesManager.getAppLangSetting(context)
        )
    }

    @Test
    fun `saved app language wins over the system language`() {
        Locale.setDefault(Locale("ar"))
        AppPreferencesManager.persistAppLangSetting(context, Constants.Language.FRENCH_CODE)

        assertEquals("fr", AppPreferencesManager.getAppLangSetting(context))
    }

    @Test
    fun `app language follows another supported system language`() {
        Locale.setDefault(Locale(Constants.Language.URDU_CODE))

        assertEquals("ur", AppPreferencesManager.getAppLangSetting(context))
    }

    @Test
    fun `app language follows an Indonesian system language`() {
        Locale.setDefault(Locale.forLanguageTag("id-ID"))

        assertEquals("in", AppPreferencesManager.getAppLangSetting(context))
    }

    @Test
    fun `changing the app language clears the saved translation book`() {
        AppPreferencesManager.persistQuranTranslationBook(context, "book-1")

        AppPreferencesManager.persistAppLangSetting(context, Constants.Language.ARABIC_CODE)

        assertNull(AppPreferencesManager.getQuranTranslationBook(context))
    }

    @Test
    fun `changing the app language keeps the book of a translation language of its own`() {
        AppPreferencesManager.persistQuranTranslationLanguage(context, Constants.Language.URDU_CODE)
        AppPreferencesManager.persistQuranTranslationBook(context, "book-1")

        AppPreferencesManager.persistAppLangSetting(context, Constants.Language.ARABIC_CODE)

        assertEquals("book-1", AppPreferencesManager.getQuranTranslationBook(context))
    }

    @Test
    fun `changing the app language keeps the saved reciter`() {
        AppPreferencesManager.persistReciterSheikhSetting(context, "sheikh-1")

        AppPreferencesManager.persistAppLangSetting(context, Constants.Language.ARABIC_CODE)

        assertEquals("sheikh-1", AppPreferencesManager.getReciterSheikhSetting(context))
    }

    // endregion

    // region translation language and book

    @Test
    fun `translation language defaults to the app language`() {
        AppPreferencesManager.persistAppLangSetting(context, Constants.Language.SPANISH_CODE)

        assertEquals("es", AppPreferencesManager.getQuranTranslationLanguage(context))
    }

    @Test
    fun `saved translation language wins over the app language`() {
        AppPreferencesManager.persistAppLangSetting(context, Constants.Language.SPANISH_CODE)
        AppPreferencesManager.persistQuranTranslationLanguage(context, Constants.Language.URDU_CODE)

        assertEquals("ur", AppPreferencesManager.getQuranTranslationLanguage(context))
    }

    @Test
    fun `changing the translation language clears the saved translation book`() {
        AppPreferencesManager.persistQuranTranslationBook(context, "book-1")

        AppPreferencesManager.persistQuranTranslationLanguage(context, Constants.Language.URDU_CODE)

        assertNull(AppPreferencesManager.getQuranTranslationBook(context))
    }

    @Test
    fun `persisting the same translation language keeps the saved book`() {
        AppPreferencesManager.persistQuranTranslationLanguage(context, Constants.Language.URDU_CODE)
        AppPreferencesManager.persistQuranTranslationBook(context, "book-1")

        AppPreferencesManager.persistQuranTranslationLanguage(context, Constants.Language.URDU_CODE)

        assertEquals("book-1", AppPreferencesManager.getQuranTranslationBook(context))
    }

    @Test
    fun `persisting a translation book after a language change keeps the new book`() {
        AppPreferencesManager.persistQuranTranslationLanguage(context, Constants.Language.URDU_CODE)

        AppPreferencesManager.persistQuranTranslationBook(context, "book-2")

        assertEquals("book-2", AppPreferencesManager.getQuranTranslationBook(context))
    }

    // endregion

    // region recitation and reciter

    @Test
    fun `changing the recitation returns true saves it and resets the reciter`() {
        AppPreferencesManager.persistReciterSheikhSetting(context, "sheikh-1")

        val changed = AppPreferencesManager.persistRecitationSetting(
            context, Constants.Recitation.WARSH_ID
        )

        assertTrue(changed)
        assertEquals(Constants.Recitation.WARSH_ID, AppPreferencesManager.getRecitationSetting(context))
        assertNull(AppPreferencesManager.getReciterSheikhSetting(context))
    }

    @Test
    fun `persisting the same recitation returns false and keeps the reciter`() {
        AppPreferencesManager.persistReciterSheikhSetting(context, "sheikh-1")

        val changed = AppPreferencesManager.persistRecitationSetting(
            context, Constants.Recitation.HAFS_ID
        )

        assertFalse(changed)
        assertEquals("sheikh-1", AppPreferencesManager.getReciterSheikhSetting(context))
    }

    @Test
    fun `persisting the same non default recitation twice only resets the reciter the first time`() {
        AppPreferencesManager.persistRecitationSetting(context, Constants.Recitation.WARSH_ID)
        AppPreferencesManager.persistReciterSheikhSetting(context, "sheikh-2")

        val changed = AppPreferencesManager.persistRecitationSetting(
            context, Constants.Recitation.WARSH_ID
        )

        assertFalse(changed)
        assertEquals("sheikh-2", AppPreferencesManager.getReciterSheikhSetting(context))
    }

    @Test
    fun `reciter sheikh is read back and can be reset`() {
        AppPreferencesManager.persistReciterSheikhSetting(context, "sheikh-1")
        assertEquals("sheikh-1", AppPreferencesManager.getReciterSheikhSetting(context))

        AppPreferencesManager.resetReciterSheikhSetting(context)

        assertNull(AppPreferencesManager.getReciterSheikhSetting(context))
    }

    @Test
    fun `KNOWN ISSUE persisting a null reciter sheikh throws`() {
        // The parameter is `String?` but the `!!` in persistReciterSheikhSetting makes null throw
        // an NPE, so the nullable type is a trap: callers must use resetReciterSheikhSetting to
        // clear. When the parameter becomes non-null (or null is made to clear the setting),
        // replace this test with one asserting that behavior.
        assertThrows(NullPointerException::class.java) {
            AppPreferencesManager.persistReciterSheikhSetting(context, null)
        }
    }

    // endregion

    // region zoom scale

    @Test
    fun `zoom scale defaults to the minimum scale`() {
        assertEquals(QuranPageZoom.MIN_SCALE, AppPreferencesManager.getQuranPageZoomScaleSetting(context), 0f)
    }

    @Test
    fun `persisted zoom scale is normalized on write`() {
        AppPreferencesManager.persistQuranPageZoomScaleSetting(context, 1.1000001f)

        assertEquals(1.1f, context.preferences("mushaf_prefs").getFloat("PREF_QURAN_PAGE_SCALE", 0f), 0f)
    }

    @Test
    fun `persisted zoom scale above the maximum is clamped on write`() {
        AppPreferencesManager.persistQuranPageZoomScaleSetting(context, 3f)

        // Read the raw store: the getter normalizes too, so it would hide a missing write clamp.
        assertEquals(
            QuranPageZoom.MAX_SCALE,
            context.preferences("mushaf_prefs").getFloat("PREF_QURAN_PAGE_SCALE", 0f),
            0f
        )
    }

    @Test
    fun `zoom scale read from a stored value below the minimum is clamped`() {
        context.preferences("mushaf_prefs").edit().putFloat("PREF_QURAN_PAGE_SCALE", 0.5f).apply()

        assertEquals(QuranPageZoom.MIN_SCALE, AppPreferencesManager.getQuranPageZoomScaleSetting(context), 0f)
    }

    @Test
    fun `zoom scale read from a stored value with float drift is rounded`() {
        // 1.1000001f is a different float from 1.1f and lies inside the valid range, so only the
        // rounding step (not clamping) can bring it back to 1.1f.
        context.preferences("mushaf_prefs").edit().putFloat("PREF_QURAN_PAGE_SCALE", 1.1000001f).apply()

        assertEquals(1.1f, AppPreferencesManager.getQuranPageZoomScaleSetting(context), 0f)
    }

    // endregion

    // region book names

    @Test
    fun `book db name is read back after persisting it`() {
        AppPreferencesManager.persistBookDbName(context, "translation.db")

        assertEquals("translation.db", AppPreferencesManager.getQuranBookDbName(context))
    }

    @Test
    fun `KNOWN ISSUE persisting the book name overwrites the book db name`() {
        // persistBookDbName and persistBookName both use the key "book_db_name", so the two
        // values cannot coexist (TranslationsViewModel saves them back to back). The getters
        // are currently unused, so the impact is latent. When the keys are split, this test should
        // be replaced by one asserting the two values are stored independently.
        AppPreferencesManager.persistBookDbName(context, "translation.db")
        AppPreferencesManager.persistBookName(context, "Book Name")

        assertEquals("Book Name", AppPreferencesManager.getQuranBookDbName(context))
        assertEquals("Book Name", AppPreferencesManager.getQuranBookName(context))
    }

    // endregion

    // region last read page number

    private fun storeLegacyLastOpenIndex(index: Int) =
        SharedPrefsUtils.saveInteger(context, "last_open_page", index)

    @Test
    fun `last read page is page one when nothing was stored`() {
        assertEquals(1, AppPreferencesManager.getLastReadPage(context))
    }

    @Test
    fun `a persisted last read page is read back`() {
        AppPreferencesManager.persistLastReadPage(context, 224)

        assertEquals(224, AppPreferencesManager.getLastReadPage(context))
    }

    @Test
    fun `a legacy inverted pager index converts to its page number`() {
        storeLegacyLastOpenIndex(380)

        assertEquals(224, AppPreferencesManager.getLastReadPage(context))
    }

    @Test
    fun `the legacy index is converted only once`() {
        storeLegacyLastOpenIndex(380)
        AppPreferencesManager.getLastReadPage(context)
        storeLegacyLastOpenIndex(0)

        assertEquals(224, AppPreferencesManager.getLastReadPage(context))
    }

    @Test
    fun `a page persisted after the conversion is not overwritten by the legacy index`() {
        storeLegacyLastOpenIndex(380)
        AppPreferencesManager.getLastReadPage(context)
        AppPreferencesManager.persistLastReadPage(context, 10)

        assertEquals(10, AppPreferencesManager.getLastReadPage(context))
    }

    @Test
    fun `the conversion removes the legacy key`() {
        storeLegacyLastOpenIndex(380)

        AppPreferencesManager.getLastReadPage(context)

        assertFalse(context.preferences("mushaf_prefs").contains("last_open_page"))
    }

    @Test
    fun `legacy index 0 converts to the last page`() {
        storeLegacyLastOpenIndex(0)

        assertEquals(Constants.Quran.NUM_OF_PAGES, AppPreferencesManager.getLastReadPage(context))
    }

    @Test
    fun `an out of range legacy index converts to the nearest valid page`() {
        storeLegacyLastOpenIndex(Constants.Quran.NUM_OF_PAGES)

        assertEquals(1, AppPreferencesManager.getLastReadPage(context))
    }

    // endregion
}
