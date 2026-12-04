package app.quranhub.core.data.local

import app.quranhub.core.data.local.entity.QuranAudio
import app.quranhub.core.data.local.entity.Recitation
import app.quranhub.core.data.local.entity.Reciter
import app.quranhub.core.data.local.entity.ReciterRecitation
import app.quranhub.testutil.InMemoryUserDatabaseRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Reciter / recitation / reciter-recitation relations and the download-count queries. */
@RunWith(RobolectricTestRunner::class)
class ReciterRecitationDaoTest {

    @get:Rule
    val database = InMemoryUserDatabaseRule()

    private val dao get() = database.db.reciterRecitationDao
    private val reciterDao get() = database.db.reciterDao
    private val recitationDao get() = database.db.recitationDao
    private val audioDao get() = database.db.quranAudioDao

    private val hafs = Recitation(id = 1, name = "Hafs")
    private val warsh = Recitation(id = 2, name = "Warsh")
    private val husary = Reciter("husary", "Husary", "Egypt", "https://audio.example/husary")
    private val minshawi = Reciter("minshawi", "Minshawi", "Egypt", "https://audio.example/minshawi")

    @Before
    fun seedReferenceData() {
        recitationDao.insertAll(arrayOf(hafs, warsh))
        reciterDao.insertAll(arrayOf(husary, minshawi))
    }

    /** Pairs: husary reads Hafs and Warsh, minshawi reads Hafs only. Returns the generated ids. */
    private fun linkReciters(): Triple<Int, Int, Int> {
        dao.insert(ReciterRecitation(recitationId = 1, reciterId = "husary"))
        dao.insert(ReciterRecitation(recitationId = 2, reciterId = "husary"))
        dao.insert(ReciterRecitation(recitationId = 1, reciterId = "minshawi"))
        return Triple(
            dao.getSheikhRecitationId(1, "husary"),
            dao.getSheikhRecitationId(2, "husary"),
            dao.getSheikhRecitationId(1, "minshawi")
        )
    }

    private fun audio(sheikhRecitationId: Int, sura: Int, aya: Int) = QuranAudio(
        page = 1, sura = sura, aya = aya, ayaId = sura * 1000 + aya,
        filePath = "/audio/$sheikhRecitationId/$sura/$aya.mp3", sheikhRecitationId = sheikhRecitationId
    )

    @Test
    fun `a reciter-recitation pair is found by recitation and reciter`() {
        linkReciters()

        val found = dao[1, "minshawi"]

        assertEquals(1, found?.recitationId)
        assertEquals("minshawi", found?.reciterId)
    }

    @Test
    fun `an unknown pair is not found`() {
        linkReciters()

        assertNull(dao[2, "minshawi"])
    }

    @Test
    fun `getById returns the pair with that generated id`() {
        val (_, warshHusary, _) = linkReciters()

        assertEquals("husary", dao.getById(warshHusary)?.reciterId)
        assertEquals(2, dao.getById(warshHusary)?.recitationId)
    }

    @Test
    fun `getRecitersForRecitation returns only reciters that read it`() {
        linkReciters()

        assertEquals(setOf("husary", "minshawi"), dao.getRecitersForRecitation(1)!!.map { it!!.id }.toSet())
        assertEquals(listOf("husary"), dao.getRecitersForRecitation(2)!!.map { it!!.id })
    }

    @Test
    fun `getAllForRecitation on the reciter dao returns full reciters for that recitation`() {
        linkReciters()

        assertEquals(listOf(husary), reciterDao.getAllForRecitation(2))
    }

    @Test
    fun `a recitation with no reciters has no reciters`() {
        assertEquals(emptyList<Reciter>(), reciterDao.getAllForRecitation(1))
    }

    @Test
    fun `reciters with downloads are counted per recitation and distinct`() {
        val (hafsHusary, warshHusary, hafsMinshawi) = linkReciters()
        audioDao.insertAll(
            arrayOf(
                audio(hafsHusary, sura = 1, aya = 1), audio(hafsHusary, sura = 1, aya = 2),
                audio(hafsMinshawi, sura = 1, aya = 1),
                audio(warshHusary, sura = 1, aya = 1)
            )
        )

        assertEquals(2, dao.getNumOfRecitersWithDownloads(1))
        assertEquals(1, dao.getNumOfRecitersWithDownloads(2))
    }

    @Test
    fun `reciters without any downloaded audio are not counted`() {
        val (hafsHusary, _, _) = linkReciters()
        audioDao.insert(audio(hafsHusary, sura = 1, aya = 1))

        assertEquals(1, dao.getNumOfRecitersWithDownloads(1))
        assertEquals(0, dao.getNumOfRecitersWithDownloads(2))
    }

    @Test
    fun `downloaded suras of a reciter are listed once each and only for that recitation`() {
        val (hafsHusary, warshHusary, _) = linkReciters()
        audioDao.insertAll(
            arrayOf(
                audio(hafsHusary, sura = 1, aya = 1), audio(hafsHusary, sura = 1, aya = 2),
                audio(hafsHusary, sura = 2, aya = 1),
                audio(warshHusary, sura = 114, aya = 1)
            )
        )

        assertEquals(setOf(1, 2), dao.getSurasIdsForReciterInRecitation(1, "husary").toSet())
        assertEquals(2, dao.getSurasIdsForReciterInRecitation(1, "husary").size)
        assertEquals(listOf(114), dao.getSurasIdsForReciterInRecitation(2, "husary"))
    }

    @Test
    fun `downloaded suras of one reciter do not include another reciter's suras`() {
        val (hafsHusary, _, hafsMinshawi) = linkReciters()
        audioDao.insertAll(arrayOf(audio(hafsHusary, sura = 1, aya = 1), audio(hafsMinshawi, sura = 2, aya = 1)))

        assertEquals(listOf(1), dao.getSurasIdsForReciterInRecitation(1, "husary"))
        assertEquals(listOf(2), dao.getSurasIdsForReciterInRecitation(1, "minshawi"))
    }

    @Test
    fun `deleting a pair by recitation and reciter keeps the other pairs`() {
        linkReciters()

        dao.delete(1, "husary")

        assertNull(dao[1, "husary"])
        assertEquals(2, dao.getAll()!!.size)
    }

    @Test
    fun `deleting a pair cascades to its downloaded audio only`() {
        val (hafsHusary, _, hafsMinshawi) = linkReciters()
        audioDao.insertAll(arrayOf(audio(hafsHusary, 1, 1), audio(hafsMinshawi, 1, 1)))

        dao.delete(1, "husary")

        assertEquals(
            listOf(hafsMinshawi),
            audioDao.getForSura(recitationId = 1, reciterId = "minshawi", suraId = 1).map { it!!.sheikhRecitationId }
        )
    }

    @Test
    fun `deleting a reciter cascades to its pairs and audio`() {
        val (hafsHusary, _, _) = linkReciters()
        audioDao.insert(audio(hafsHusary, 1, 1))

        reciterDao.delete(husary)

        assertEquals(listOf("minshawi"), dao.getAll()!!.map { it!!.reciterId })
        assertEquals(0, dao.getNumOfRecitersWithDownloads(1))
        assertEquals(emptyList<QuranAudio?>(), audioDao.getForSura(1, "husary", 1))
    }

    @Test
    fun `getSheikhRecitationId is 0 when the pair does not exist`() {
        linkReciters()

        assertEquals(0, dao.getSheikhRecitationId(2, "minshawi"))
    }
}
