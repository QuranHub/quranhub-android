package app.quranhub.core.data.model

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
}
