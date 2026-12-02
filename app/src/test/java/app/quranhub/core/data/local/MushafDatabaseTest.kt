package app.quranhub.core.data.local

import app.quranhub.core.data.Constants
import app.quranhub.core.data.local.db.MushafDatabase
import app.quranhub.core.data.model.SearchModel
import app.quranhub.testutil.DatabaseSingletonsRule
import app.quranhub.testutil.robolectricApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Queries against the real bundled `mushaf_metadata.db`, opened through [RoomAsset] exactly like
 * production. Assertions are about structure and invariants of the Quran (6236 ayas, 114 suras,
 * 30 juz, 240 hizb quarters) and about filters agreeing with each other, not about exact corpora,
 * so a corrected asset does not break them.
 */
@RunWith(RobolectricTestRunner::class)
class MushafDatabaseTest {

    @get:Rule
    val singletons = DatabaseSingletonsRule()

    private lateinit var db: MushafDatabase

    @Before
    fun openAssetDatabase() {
        db = MushafDatabase.getInstance(robolectricApplication())
    }

    /** DAO calls that are not `suspend` refuse the main thread, so run them like production does. */
    private suspend fun <T> io(block: () -> T): T = withContext(Dispatchers.IO) { block() }

    private suspend fun searchAll(term: String): List<SearchModel> = db.ayaDao.getSimpleSearchResult(term)

    // ---- bundled asset structure -------------------------------------------------------------

    @Test
    fun `the bundled asset opens through RoomAsset and holds the whole mushaf`() = runTest {
        val ayas = io { db.ayaDao.getAll()!!.map { it!! } }

        assertEquals(Constants.Quran.NUM_OF_VERSES, ayas.size)
        assertEquals((1..Constants.Quran.NUM_OF_VERSES).toList(), ayas.map { it.id }.sorted())
    }

    @Test
    fun `every aya sits on a mushaf page in the 1 to 604 range`() = runTest {
        val pages = io { db.ayaDao.getAll()!!.map { it!!.page } }

        assertEquals(1, pages.min())
        assertEquals(604, pages.max())
    }

    @Test
    fun `there are 114 suras, 30 juz and 240 hizb quarters`() = runTest {
        assertEquals(114, db.suraDao.getSuraVersesNumber().size)
        assertEquals(30, io { db.juzDao.getAll()!!.size })
        assertEquals(240, db.hizbQuarterDao.getAll().size)
    }

    @Test
    fun `the hizb quarters tile the mushaf without gaps or overlaps`() = runTest {
        val quarters = db.hizbQuarterDao.getAll().sortedBy { it.id }

        assertEquals(1, quarters.first().ayaFrom)
        assertEquals(Constants.Quran.NUM_OF_VERSES, quarters.last().ayaTo)
        val gaps = quarters.zipWithNext { a, b -> b.ayaFrom - a.ayaTo - 1 }
        assertEquals(List(239) { 0 }, gaps)
    }

    // ---- AyaDao: lookups ---------------------------------------------------------------------

    @Test
    fun `findAyaById returns the first aya of Al-Fatiha on page 1 of juz 1`() = runTest {
        val aya = io { db.ayaDao.findAyaById(1) }!!

        assertEquals(1, aya.sura)
        assertEquals(1, aya.suraAya)
        assertEquals(1, aya.page)
        assertEquals(1, aya.juz)
    }

    @Test
    fun `findAyaById is null for an id outside the mushaf`() = runTest {
        assertNull(io { db.ayaDao.findAyaById(Constants.Quran.NUM_OF_VERSES + 1) })
    }

    @Test
    fun `getAllInPage returns only the ayas of that page`() = runTest {
        val ayas = db.ayaDao.getAllInPage(2)

        assertTrue(ayas.isNotEmpty())
        assertTrue(ayas.all { it.page == 2 })
    }

    @Test
    fun `getAllInPage is empty for a page that does not exist`() = runTest {
        assertEquals(emptyList<Any>(), db.ayaDao.getAllInPage(605))
    }

    @Test
    fun `getAllByIds returns exactly the requested ayas`() = runTest {
        val ayas = io { db.ayaDao.getAllByIds(1, 7, 6236)!!.map { it!!.id } }

        assertEquals(setOf(1, 7, 6236), ayas.toSet())
    }

    @Test
    fun `getPageAya finds an aya on its page and not on another page`() = runTest {
        assertEquals(1, io { db.ayaDao.getPageAya(page = 1, ayaId = 1) }?.id)
        assertNull(io { db.ayaDao.getPageAya(page = 2, ayaId = 1) })
    }

    @Test
    fun `getFirstAyaInPage returns an aya of that page`() = runTest {
        assertEquals(2, io { db.ayaDao.getFirstAyaInPage(2) }!!.page)
    }

    @Test
    fun `getAyaPage returns the page of the aya and null for an unknown aya`() = runTest {
        assertEquals(1, db.ayaDao.getAyaPage(1))
        assertNull(db.ayaDao.getAyaPage(0))
    }

    @Test
    fun `first and last aya of a sura match the sura length`() = runTest {
        // Al-Fatiha 7, Al-Baqarah 286, An-Nas 6 ayas.
        val suras = listOf(1, 2, 114)

        val actual = suras.associateWith { sura ->
            val first = io { db.ayaDao.getFirstAyaInSura(sura) }!!
            val last = io { db.ayaDao.getLastAyaInSura(sura) }!!
            Triple(first.suraAya, last.suraAya, last.id - first.id + 1)
        }

        assertEquals(
            mapOf(1 to Triple(1, 7, 7), 2 to Triple(1, 286, 286), 114 to Triple(1, 6, 6)),
            actual
        )
    }

    // ---- AyaDao: search ----------------------------------------------------------------------

    @Test
    fun `simple search finds the basmala in Al-Fatiha and in An-Naml`() = runTest {
        val results = searchAll("بسم الله الرحمن الرحيم")

        assertTrue(results.all { "بسم الله الرحمن الرحيم" in it.pureText!! })
        assertTrue("Al-Fatiha 1:1", results.any { it.id == 1 && it.sura == 1 && it.suraAya == 1 })
        assertTrue("An-Naml 27:30", results.any { it.sura == 27 && it.suraAya == 30 })
    }

    @Test
    fun `simple search is a substring match on the pure text`() = runTest {
        val results = searchAll("الرحم")

        assertTrue(results.isNotEmpty())
        assertTrue(results.all { "الرحم" in it.pureText!! })
    }

    @Test
    fun `simple search for text that is not in the Quran is empty`() = runTest {
        assertEquals(emptyList<SearchModel>(), searchAll("zzz-not-in-the-quran"))
    }

    @Test
    fun `simple search results carry the page, juz and sura of the aya`() = runTest {
        val hit = searchAll("بسم الله الرحمن الرحيم").first { it.id == 1 }

        assertEquals(1, hit.page)
        assertEquals(1, hit.juz)
        assertEquals(1, hit.sura)
    }

    @Test
    fun `sura search narrows the simple search to that sura`() = runTest {
        val all = searchAll("الله")

        val inSura = db.ayaDao.getSuraSearchResult("الله", 2)

        assertTrue(inSura.isNotEmpty() && inSura.size < all.size)
        assertEquals(all.filter { it.sura == 2 }.map { it.id }.toSet(), inSura.map { it.id }.toSet())
    }

    @Test
    fun `juz search narrows the simple search to that juz`() = runTest {
        val all = searchAll("الله")

        val inJuz = db.ayaDao.getJuzSearchResult("الله", 3)

        assertTrue(inJuz.isNotEmpty() && inJuz.size < all.size)
        assertEquals(all.filter { it.juz == 3 }.map { it.id }.toSet(), inJuz.map { it.id }.toSet())
    }

    @Test
    fun `sura and juz search is the intersection of both filters`() = runTest {
        val all = searchAll("الله")

        val result = db.ayaDao.getSuraJuzSearchResult("الله", selectedSura = 2, selectedJuz = 1)

        assertEquals(
            all.filter { it.sura == 2 && it.juz == 1 }.map { it.id }.toSet(),
            result.map { it.id }.toSet()
        )
    }

    @Test
    fun `sura and juz search is empty when the sura is not in that juz`() = runTest {
        assertEquals(emptyList<SearchModel>(), db.ayaDao.getSuraJuzSearchResult("الله", selectedSura = 2, selectedJuz = 30))
    }

    @Test
    fun `juz and hezb search keeps only ayas inside the requested hizb quarter interval`() = runTest {
        val quarters = db.hizbQuarterDao.getAll().associateBy { it.id }
        val all = searchAll("الله")

        // Quarters 1..4 are the first hizb of juz 1.
        val result = db.ayaDao.getJuzHezbSearchResult("الله", selectedJuz = 1, startHezbInterval = 1, endHezbInterval = 4)

        val range = quarters.getValue(1).ayaFrom..quarters.getValue(4).ayaTo
        assertTrue(result.isNotEmpty())
        assertEquals(all.filter { it.juz == 1 && it.id in range }.map { it.id }.toSet(), result.map { it.id }.toSet())
    }

    @Test
    fun `juz and hezb search finds nothing when the interval lies in another juz`() = runTest {
        // Quarters 9..12 are the first hizb of juz 2, so juz 1 has no match there.
        val result = db.ayaDao.getJuzHezbSearchResult("الله", selectedJuz = 1, startHezbInterval = 9, endHezbInterval = 12)

        assertEquals(emptyList<SearchModel>(), result)
    }

    @Test
    fun `a single hizb quarter interval is narrower than the whole hizb`() = runTest {
        val wholeHizb = db.ayaDao.getJuzHezbSearchResult("الله", 1, startHezbInterval = 1, endHezbInterval = 4)

        val firstQuarter = db.ayaDao.getJuzHezbSearchResult("الله", 1, startHezbInterval = 1, endHezbInterval = 1)

        val quarter1 = db.hizbQuarterDao.getAll().first { it.id == 1 }
        assertTrue(firstQuarter.isNotEmpty() && firstQuarter.size < wholeHizb.size)
        assertTrue(firstQuarter.all { it.id in quarter1.ayaFrom..quarter1.ayaTo })
    }

    @Test
    fun `sura juz and hezb search is the intersection of all three filters`() = runTest {
        val quarters = db.hizbQuarterDao.getAll().associateBy { it.id }
        val all = searchAll("الله")

        val result = db.ayaDao.getSuraJuzHezbSearchResult(
            "الله", selectedSura = 2, selectedJuz = 1, startHezbInterval = 1, endHezbInterval = 4
        )

        val range = quarters.getValue(1).ayaFrom..quarters.getValue(4).ayaTo
        assertEquals(
            all.filter { it.sura == 2 && it.juz == 1 && it.id in range }.map { it.id }.toSet(),
            result.map { it.id }.toSet()
        )
    }

    @Test
    fun `getSurasInChapter lists the suras of that juz`() = runTest {
        assertEquals(listOf(1, 2), db.ayaDao.getSurasInChapter(1).first().sorted())
        assertTrue(114 in db.ayaDao.getSurasInChapter(30).first())
    }

    @Test
    fun `getNoteData returns the data of the requested ayas and skips unknown ids`() = runTest {
        val data = db.ayaDao.getNoteData(listOf(1, 2, 999_999))

        assertEquals(setOf(1, 2), data.map { it.id }.toSet())
        val first = data.first { it.id == 1 }
        assertEquals(1, first.sura)
        assertEquals(1, first.suraAya)
        assertEquals(1, first.page)
        assertNotNull(first.pureText)
        assertNotNull(first.text)
    }

    @Test
    fun `getNoteData with no ids returns nothing`() = runTest {
        assertEquals(emptyList<Any>(), db.ayaDao.getNoteData(emptyList()))
    }

    // ---- HizbQuarterDao ----------------------------------------------------------------------

    @Test
    fun `the first hizb quarter starts at Al-Fatiha 1 and ends before the next quarter`() = runTest {
        val first = io { db.hizbQuarterDao.getById(1) }!!
        val second = io { db.hizbQuarterDao.getById(2) }!!

        assertEquals(1, first.ayaFrom)
        assertEquals(first.ayaTo + 1, second.ayaFrom)
    }

    @Test
    fun `the data model of quarter 1 describes hizb 1 quarter 1 of juz 1 at Al-Fatiha 1`() = runTest {
        val model = io { db.hizbQuarterDao.getHizbQuarterDataModelById(1) }!!

        assertEquals(1, model.suraNumber)
        assertEquals(1, model.ayaNumber)
        assertEquals(1, model.juz)
        assertEquals(1, model.hizb)
        assertEquals(1, model.quarter)
        assertEquals(1, model.startPage)
        assertTrue(model.endPage >= model.startPage)
    }

    @Test
    fun `hizb and quarter numbers cycle every 8 quarters`() = runTest {
        // id 5 opens the second hizb of juz 1, id 9 the first hizb of juz 2, id 240 closes juz 30.
        val expected = mapOf(
            4 to Triple(1, 1, 4), 5 to Triple(1, 2, 1), 8 to Triple(1, 2, 4),
            9 to Triple(2, 1, 1), 240 to Triple(30, 2, 4)
        )

        val actual = expected.keys.associateWith { id ->
            val model = io { db.hizbQuarterDao.getHizbQuarterDataModelById(id) }!!
            Triple(model.juz, model.hizb, model.quarter)
        }

        assertEquals(expected, actual)
    }

    @Test
    fun `the data model of a quarter that does not exist is null`() = runTest {
        assertNull(io { db.hizbQuarterDao.getHizbQuarterDataModelById(241) })
    }

    @Test
    fun `the data model for an aya is the quarter containing that aya`() = runTest {
        val quarters = db.hizbQuarterDao.getAll().sortedBy { it.id }

        val ayaIds = listOf(1, 32, 33, 1000, 6236)

        val expected = ayaIds.associateWith { ayaId ->
            val quarterId = quarters.first { ayaId in it.ayaFrom..it.ayaTo }.id
            io { db.hizbQuarterDao.getHizbQuarterDataModelById(quarterId) }
        }
        val actual = ayaIds.associateWith { db.hizbQuarterDao.getHizbQuarterDataModelForAya(it) }

        assertEquals(expected, actual)
    }

    @Test
    fun `the data model for an aya outside the mushaf is null`() = runTest {
        assertNull(db.hizbQuarterDao.getHizbQuarterDataModelForAya(Constants.Quran.NUM_OF_VERSES + 1))
    }

    @Test
    fun `getAllHizbQuarterDataModel lists every quarter once`() = runTest {
        val models = db.hizbQuarterDao.getAllHizbQuarterDataModel().first()

        assertEquals(240, models.size)
        assertEquals(240, models.map { Triple(it.juz, it.hizb, it.quarter) }.toSet().size)
    }
}
