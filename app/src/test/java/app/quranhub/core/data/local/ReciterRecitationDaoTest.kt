package app.quranhub.core.data.local

import app.quranhub.core.data.local.entity.QuranAudio
import app.quranhub.core.data.local.entity.Reciter
import app.quranhub.core.data.local.entity.ReciterRecitation
import app.quranhub.testutil.InMemoryUserDatabaseRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** Reciter / recitation / reciter-recitation relations and the download-count queries. */
class ReciterRecitationDaoTest {

    @get:Rule
    val database = InMemoryUserDatabaseRule()

    private val dao get() = database.db.reciterRecitationDao
    private val reciterDao get() = database.db.reciterDao
    private val audioDao get() = database.db.quranAudioDao

    private val husary = Reciter("husary", "Husary", "Egypt", "https://audio.example/husary")
    private val minshawi = Reciter("minshawi", "Minshawi", "Egypt", "https://audio.example/minshawi")

    @Before
    fun seedReferenceData() = runTest {
        database.insertRecitations()
        reciterDao.save(listOf(husary, minshawi))
    }

    /** Pairs: husary reads Hafs and Warsh, minshawi reads Hafs only. Returns the generated ids. */
    private suspend fun linkReciters(): Triple<Int, Int, Int> = Triple(
        dao.insert(ReciterRecitation(recitationId = 1, reciterId = "husary")).toInt(),
        dao.insert(ReciterRecitation(recitationId = 2, reciterId = "husary")).toInt(),
        dao.insert(ReciterRecitation(recitationId = 1, reciterId = "minshawi")).toInt(),
    )

    private fun audio(sheikhRecitationId: Int, sura: Int, aya: Int) = QuranAudio(
        page = 1, sura = sura, aya = aya, ayaId = sura * 1000 + aya,
        filePath = "/audio/$sheikhRecitationId/$sura/$aya.mp3", sheikhRecitationId = sheikhRecitationId
    )

    @Test
    fun `a reciter-recitation pair is found by recitation and reciter`() = runTest {
        linkReciters()

        val found = dao[1, "minshawi"]

        assertEquals(1, found?.recitationId)
        assertEquals("minshawi", found?.reciterId)
    }

    @Test
    fun `getOrInsert returns the stored pair`() = runTest {
        val (_, _, hafsMinshawi) = linkReciters()

        assertEquals(hafsMinshawi, dao.getOrInsert(1, "minshawi"))
    }

    @Test
    fun `getOrInsert adds a pair that isn't stored`() = runTest {
        linkReciters()

        val id = dao.getOrInsert(2, "minshawi")

        assertEquals(id, dao[2, "minshawi"]?.id)
    }

    @Test
    fun `an unknown pair is not found`() = runTest {
        linkReciters()

        assertNull(dao[2, "minshawi"])
    }

    @Test
    fun `getAllForRecitation returns only the reciters that read it`() = runTest {
        linkReciters()

        assertEquals(setOf(husary, minshawi), reciterDao.getAllForRecitation(1).toSet())
        assertEquals(listOf(husary), reciterDao.getAllForRecitation(2))
    }

    @Test
    fun `a recitation with no reciters has no reciters`() = runTest {
        assertEquals(emptyList<Reciter>(), reciterDao.getAllForRecitation(1))
    }

    @Test
    fun `reciters with downloads are counted per recitation and distinct`() = runTest {
        val (hafsHusary, warshHusary, hafsMinshawi) = linkReciters()
        audioDao.insert(
            audio(hafsHusary, sura = 1, aya = 1), audio(hafsHusary, sura = 1, aya = 2),
            audio(hafsMinshawi, sura = 1, aya = 1),
            audio(warshHusary, sura = 1, aya = 1)
        )

        assertEquals(2, dao.getNumOfRecitersWithDownloads(1))
        assertEquals(1, dao.getNumOfRecitersWithDownloads(2))
    }

    @Test
    fun `reciters without any downloaded audio are not counted`() = runTest {
        val (hafsHusary, _, _) = linkReciters()
        audioDao.insert(audio(hafsHusary, sura = 1, aya = 1))

        assertEquals(1, dao.getNumOfRecitersWithDownloads(1))
        assertEquals(0, dao.getNumOfRecitersWithDownloads(2))
    }

    @Test
    fun `deleting a pair by recitation and reciter keeps the other pairs`() = runTest {
        linkReciters()

        dao.delete(1, "husary")

        assertNull(dao[1, "husary"])
        assertNotNull(dao[2, "husary"])
        assertNotNull(dao[1, "minshawi"])
    }

    @Test
    fun `deleting a recitation's pairs keeps the reciters and their other recitations`() = runTest {
        val (hafsHusary, warshHusary, _) = linkReciters()
        audioDao.insert(audio(hafsHusary, 1, 1), audio(warshHusary, 1, 1))

        dao.deleteForRecitation(1)

        assertEquals(emptyList<Reciter>(), reciterDao.getAllForRecitation(1))
        assertEquals(minshawi, reciterDao.getById("minshawi"))
        assertEquals(0, dao.getNumOfRecitersWithDownloads(1))
        assertEquals(1, dao.getNumOfRecitersWithDownloads(2))
    }

    @Test
    fun `deleting a pair cascades to its downloaded audio only`() = runTest {
        val (hafsHusary, _, hafsMinshawi) = linkReciters()
        audioDao.insert(audio(hafsHusary, 1, 1), audio(hafsMinshawi, 1, 1))

        dao.delete(1, "husary")

        assertEquals(
            listOf(hafsMinshawi),
            audioDao.getForSura(recitationId = 1, reciterId = "minshawi", suraId = 1).map { it.sheikhRecitationId }
        )
    }

    @Test
    fun `an inserted pair is found by the id that insert returns`() = runTest {
        val (_, warshHusary, _) = linkReciters()

        assertEquals(ReciterRecitation(warshHusary, 2, "husary"), dao.findById(warshHusary))
    }

    @Test
    fun `saving a stored reciter again updates it and keeps its audio`() = runTest {
        val (hafsHusary, _, _) = linkReciters()
        audioDao.insert(audio(hafsHusary, sura = 1, aya = 1))

        reciterDao.save(listOf(husary.copy(name = "الحصري")))

        assertEquals("الحصري", reciterDao.getById("husary")?.name)
        assertEquals(1, audioDao.getForSura(1, "husary", 1).size)
    }
}
