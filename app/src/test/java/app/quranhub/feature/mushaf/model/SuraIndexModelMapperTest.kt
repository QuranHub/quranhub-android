package app.quranhub.feature.mushaf.model

import app.quranhub.R
import app.quranhub.core.data.model.SuraIndexModel
import app.quranhub.testutil.fakeApplication
import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class SuraIndexModelMapperTest {

    private lateinit var originalLocale: Locale

    private val context = fakeApplication(
        stringArrays = mapOf(R.array.sura_name to arrayOf("Al-Fatihah", "Al-Baqarah", "Al-Imran"))
    )

    private val baqarah = SuraIndexModel(
        id = 2,
        sura = 2,
        juz = 5,
        page = 7,
        ayas = 286,
        type = "Medinan",
        sura_hezb = 9,
        sura_rob3 = 4
    )

    @Before
    fun saveDefaultLocale() {
        originalLocale = Locale.getDefault()
        Locale.setDefault(Locale.forLanguageTag("en"))
    }

    @After
    fun restoreDefaultLocale() {
        Locale.setDefault(originalLocale)
    }

    @Test
    fun `sura name is looked up by one-based sura number and padded with spaces`() {
        val mapped = SuraIndexModelMapper.mapToString(baqarah, context)

        assertEquals(" Al-Baqarah ", mapped.name)
    }

    @Test
    fun `sura name uses the sura field and not the row id`() {
        val mapped = SuraIndexModelMapper.mapToString(baqarah.copy(id = 99, sura = 1), context)

        assertEquals(" Al-Fatihah ", mapped.name)
    }

    @Test
    fun `numeric columns are converted to strings`() {
        val mapped = SuraIndexModelMapper.mapToString(baqarah, context)

        assertEquals(
            SuraIndexModelMapper(
                id = "2",
                name = " Al-Baqarah ",
                guz = "5",
                page = "7",
                suraType = "Medinan",
                numOfAya = "286",
                suraHezb = "9",
                suraRob3 = "4"
            ),
            mapped
        )
    }

    @Test
    fun `numeric columns use arabic-indic digits when the app language is arabic`() {
        Locale.setDefault(Locale.forLanguageTag("ar"))

        val mapped = SuraIndexModelMapper.mapToString(baqarah, context)

        assertEquals("٢", mapped.id)
        assertEquals("٥", mapped.guz)
        assertEquals("٧", mapped.page)
        assertEquals("٢٨٦", mapped.numOfAya)
        assertEquals("٩", mapped.suraHezb)
        assertEquals("٤", mapped.suraRob3)
    }

    @Test
    fun `sura type is passed through without number formatting`() {
        Locale.setDefault(Locale.forLanguageTag("ar"))

        val mapped = SuraIndexModelMapper.mapToString(baqarah.copy(type = "Meccan"), context)

        assertEquals("Meccan", mapped.suraType)
    }

    @Test
    fun `missing sura type stays null`() {
        val mapped = SuraIndexModelMapper.mapToString(baqarah.copy(type = null), context)

        assertNull(mapped.suraType)
    }
}
