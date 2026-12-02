package app.quranhub.core.data.local

import android.database.sqlite.SQLiteConstraintException
import app.quranhub.core.data.local.entity.AyaRecorder
import app.quranhub.core.data.local.entity.QuranAudio
import app.quranhub.core.data.local.entity.Recitation
import app.quranhub.core.data.local.entity.Reciter
import app.quranhub.core.data.local.entity.ReciterRecitation
import app.quranhub.testutil.InMemoryUserDatabaseRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class QuranAudioDaoTest {

    @get:Rule
    val database = InMemoryUserDatabaseRule()

    private val dao get() = database.db.quranAudioDao

    private var hafsHusary = 0
    private var hafsMinshawi = 0
    private var warshHusary = 0

    @Before
    fun seedReferenceData() {
        val db = database.db
        db.recitationDao.insertAll(arrayOf(Recitation(1, "Hafs"), Recitation(2, "Warsh")))
        db.reciterDao.insertAll(
            arrayOf(Reciter("husary", "Husary", "Egypt", "u1"), Reciter("minshawi", "Minshawi", "Egypt", "u2"))
        )
        val pairs = db.reciterRecitationDao
        pairs.insert(ReciterRecitation(recitationId = 1, reciterId = "husary"))
        pairs.insert(ReciterRecitation(recitationId = 1, reciterId = "minshawi"))
        pairs.insert(ReciterRecitation(recitationId = 2, reciterId = "husary"))
        hafsHusary = pairs.getSheikhRecitationId(1, "husary")
        hafsMinshawi = pairs.getSheikhRecitationId(1, "minshawi")
        warshHusary = pairs.getSheikhRecitationId(2, "husary")
    }

    private fun audio(pair: Int, sura: Int, aya: Int, ayaId: Int = sura * 1000 + aya) = QuranAudio(
        page = 1, sura = sura, aya = aya, ayaId = ayaId, filePath = "/audio/$pair/$sura/$aya.mp3",
        sheikhRecitationId = pair
    )

    @Test
    fun `an inserted audio gets a generated id and can be read by it`() {
        dao.insert(audio(hafsHusary, sura = 1, aya = 1))

        val stored = dao.getForSura(1, "husary", 1).single()!!

        assertEquals("/audio/$hafsHusary/1/1.mp3", dao.getById(stored.id)?.filePath)
    }

    @Test
    fun `getForSura returns only that reciter, recitation and sura`() {
        dao.insertAll(
            arrayOf(
                audio(hafsHusary, 1, 1), audio(hafsHusary, 1, 2), audio(hafsHusary, 2, 1),
                audio(hafsMinshawi, 1, 1), audio(warshHusary, 1, 1)
            )
        )

        val paths = dao.getForSura(recitationId = 1, reciterId = "husary", suraId = 1).map { it!!.filePath }

        assertEquals(
            setOf("/audio/$hafsHusary/1/1.mp3", "/audio/$hafsHusary/1/2.mp3"), paths.toSet()
        )
    }

    @Test
    fun `getForSura is empty when nothing was downloaded for the sura`() {
        dao.insert(audio(hafsHusary, 1, 1))

        assertEquals(emptyList<QuranAudio?>(), dao.getForSura(1, "husary", 2))
    }

    @Test
    fun `getForSura rows keep the audio's own id and fields despite the joined reciter-recitation id`() {
        dao.insertAll(arrayOf(audio(hafsMinshawi, 1, 1), audio(hafsHusary, 1, 1)))
        val storedAudioId = dao.getAllByIds(intArrayOf(1, 2))!!.first { it!!.sheikhRecitationId == hafsHusary }!!.id

        val viaJoin = dao.getForSura(1, "husary", 1).single()!!

        assertEquals(storedAudioId, viaJoin.id)
        assertEquals(hafsHusary, viaJoin.sheikhRecitationId)
    }

    @Test
    fun `getAllByIds returns the requested audios ordered by aya id`() {
        dao.insertAll(
            arrayOf(
                audio(hafsHusary, 1, 3, ayaId = 3), audio(hafsHusary, 1, 1, ayaId = 1),
                audio(hafsHusary, 1, 2, ayaId = 2)
            )
        )

        val ids = dao.getForSura(1, "husary", 1).map { it!!.id }
        val ordered = dao.getAllByIds(ids.toIntArray())!!.map { it!!.ayaId }

        assertEquals(listOf(1, 2, 3), ordered)
    }

    @Test
    fun `deleteForSura removes only that sura of that reciter and recitation`() {
        dao.insertAll(
            arrayOf(
                audio(hafsHusary, 1, 1), audio(hafsHusary, 1, 2), audio(hafsHusary, 2, 1),
                audio(hafsMinshawi, 1, 1), audio(warshHusary, 1, 1)
            )
        )

        dao.deleteForSura(recitationId = 1, reciterId = "husary", suraId = 1)

        assertEquals(emptyList<QuranAudio?>(), dao.getForSura(1, "husary", 1))
        assertEquals(1, dao.getForSura(1, "husary", 2).size)
        assertEquals(1, dao.getForSura(1, "minshawi", 1).size)
        assertEquals(1, dao.getForSura(2, "husary", 1).size)
    }

    @Test
    fun `deleteForSura is a no-op when the reciter has no downloads`() {
        dao.insert(audio(hafsMinshawi, 1, 1))

        dao.deleteForSura(recitationId = 1, reciterId = "husary", suraId = 1)

        assertEquals(1, dao.getForSura(1, "minshawi", 1).size)
    }

    @Test
    fun `delete and deleteAll remove the given audios`() {
        dao.insertAll(arrayOf(audio(hafsHusary, 1, 1), audio(hafsHusary, 1, 2), audio(hafsHusary, 1, 3)))
        val stored = dao.getForSura(1, "husary", 1).map { it!! }

        dao.delete(stored[0])
        dao.deleteAll(arrayOf(stored[1]))

        assertEquals(listOf(stored[2].id), dao.getForSura(1, "husary", 1).map { it!!.id })
    }

    @Test
    fun `getAyaAudioPath resolves the file for an aya, recitation and reciter`() = runTest {
        dao.insertAll(
            arrayOf(
                audio(hafsHusary, 1, 2, ayaId = 2), audio(hafsMinshawi, 1, 2, ayaId = 2),
                audio(warshHusary, 1, 2, ayaId = 2)
            )
        )

        assertEquals("/audio/$hafsMinshawi/1/2.mp3", dao.getAyaAudioPath(ayaId = 2, recitation = 1, sheikh = "minshawi"))
        assertEquals("/audio/$warshHusary/1/2.mp3", dao.getAyaAudioPath(ayaId = 2, recitation = 2, sheikh = "husary"))
    }

    @Test
    fun `getAyaAudioPath is null when that aya was not downloaded`() = runTest {
        dao.insert(audio(hafsHusary, 1, 1, ayaId = 1))

        assertNull(dao.getAyaAudioPath(ayaId = 2, recitation = 1, sheikh = "husary"))
        assertNull(dao.getAyaAudioPath(ayaId = 1, recitation = 2, sheikh = "minshawi"))
    }

    @Test
    fun `audio can not be inserted for a reciter-recitation pair that does not exist`() {
        assertThrows(SQLiteConstraintException::class.java) {
            dao.insert(audio(pair = 999, sura = 1, aya = 1))
        }
    }

    @Test
    fun `an aya voice recorder round-trips by aya and recitation`() = runTest {
        dao.insertAyaRecorder(AyaRecorder(ayaId = 5, recitation = 1, recorderPath = "/rec/5.3gp"))

        assertEquals("/rec/5.3gp", dao.getAyaRecorderPath(ayaId = 5, recitation = 1))
        assertNull(dao.getAyaRecorderPath(ayaId = 5, recitation = 2))
        assertNull(dao.getAyaRecorderPath(ayaId = 6, recitation = 1))
    }

    @Test
    fun `deleting an aya voice recorder removes it`() = runTest {
        dao.insertAyaRecorder(AyaRecorder(5, 1, "/rec/5.3gp"))
        dao.insertAyaRecorder(AyaRecorder(6, 1, "/rec/6.3gp"))

        dao.deleteAyaVoiceRecorder(ayaId = 5, recitation = 1)

        assertNull(dao.getAyaRecorderPath(5, 1))
        assertEquals("/rec/6.3gp", dao.getAyaRecorderPath(6, 1))
    }

    @Test
    fun `deleting the recorder of one recitation keeps the recorder saved for another recitation`() = runTest {
        dao.insertAyaRecorder(AyaRecorder(ayaId = 5, recitation = 2, recorderPath = "/rec/warsh.3gp"))

        dao.deleteAyaVoiceRecorder(ayaId = 5, recitation = 1)

        assertEquals("/rec/warsh.3gp", dao.getAyaRecorderPath(ayaId = 5, recitation = 2))
    }

    @Test
    fun `KNOWN ISSUE a recorder saved for another recitation of the same aya replaces the first one`() = runTest {
        // AyaRecorder's primary key is only ayaId although every query is keyed by
        // (ayaId, recitation), so one aya can hold a single recording across all recitations.
        dao.insertAyaRecorder(AyaRecorder(ayaId = 5, recitation = 1, recorderPath = "/rec/hafs.3gp"))

        dao.insertAyaRecorder(AyaRecorder(ayaId = 5, recitation = 2, recorderPath = "/rec/warsh.3gp"))

        // Intended: both recordings kept ("/rec/hafs.3gp" for recitation 1 and the warsh one for 2).
        assertNull(dao.getAyaRecorderPath(ayaId = 5, recitation = 1))
        assertEquals("/rec/warsh.3gp", dao.getAyaRecorderPath(ayaId = 5, recitation = 2))
    }
}
