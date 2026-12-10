package app.quranhub.core.data.model

import android.content.Context
import android.content.SharedPreferences
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ReciterModelTest {

    private val names = mapOf("en" to "Mishary Alafasy", "ar" to "مشاري العفاسي")
    private val nationalities = mapOf("en" to "Kuwaiti", "ar" to "كويتي")

    private fun reciter(
        localizedName: String? = null,
        localizedNationality: String? = null
    ) = ReciterModel(
        id = "alafasy",
        name = names,
        localizedName = localizedName,
        nationality = nationalities,
        localizedNationality = localizedNationality
    )

    @Test
    fun `name uses the entry for the app language`() {
        assertEquals("مشاري العفاسي", reciter().getLocalizedName("ar"))
    }

    @Test
    fun `name falls back to english when the app language has no entry`() {
        assertEquals("Mishary Alafasy", reciter().getLocalizedName("fr"))
    }

    @Test
    fun `cached localized name wins over the app language`() {
        assertEquals("Cached", reciter(localizedName = "Cached").getLocalizedName("ar"))
    }

    @Test
    fun `nationality uses the entry for the app language`() {
        assertEquals("كويتي", reciter().getLocalizedNationality("ar"))
    }

    @Test
    fun `nationality falls back to english when the app language has no entry`() {
        assertEquals("Kuwaiti", reciter().getLocalizedNationality("fr"))
    }

    @Test
    fun `cached localized nationality wins over the app language`() {
        assertEquals(
            "Cached",
            reciter(localizedNationality = "Cached").getLocalizedNationality("ar")
        )
    }

    @Test
    fun `name and nationality caches are independent`() {
        val model = reciter(localizedName = "Cached name")

        assertEquals("كويتي", model.getLocalizedNationality("ar"))
    }

    @Test
    fun `name lookup fails when the name map is missing and nothing is cached`() {
        val model = ReciterModel(id = "x", name = null)

        assertThrows(NullPointerException::class.java) { model.getLocalizedName("en") }
    }

    // The Context overloads read the app language from the "mushaf_prefs" preferences.
    private fun contextWithAppLanguage(langCode: String): Context {
        val prefs = mockk<SharedPreferences>()
        every { prefs.getString("PREF_APP_LANG_SETTING", any()) } returns langCode
        return mockk<Context> {
            every { getSharedPreferences("mushaf_prefs", any()) } returns prefs
        }
    }

    @Test
    fun `context name uses the app language setting`() {
        assertEquals("مشاري العفاسي", reciter().getLocalizedName(contextWithAppLanguage("ar")))
    }

    @Test
    fun `context name falls back to english for an app language without an entry`() {
        assertEquals("Mishary Alafasy", reciter().getLocalizedName(contextWithAppLanguage("fr")))
    }

    @Test
    fun `context name returns the cached name without reading the app language`() {
        val context = mockk<Context>() // any preferences access would throw

        assertEquals("Cached", reciter(localizedName = "Cached").getLocalizedName(context))
    }

    @Test
    fun `context nationality uses the app language setting`() {
        assertEquals("كويتي", reciter().getLocalizedNationality(contextWithAppLanguage("ar")))
    }

    @Test
    fun `context nationality falls back to english for an app language without an entry`() {
        assertEquals("Kuwaiti", reciter().getLocalizedNationality(contextWithAppLanguage("fr")))
    }

    @Test
    fun `context nationality returns the cached value without reading the app language`() {
        val context = mockk<Context>() // any preferences access would throw

        assertEquals(
            "Cached",
            reciter(localizedNationality = "Cached").getLocalizedNationality(context)
        )
    }
}
