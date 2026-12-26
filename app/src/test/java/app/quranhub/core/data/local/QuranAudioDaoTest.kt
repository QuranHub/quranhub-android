package app.quranhub.core.data.local

import androidx.sqlite.SQLiteException
import app.quranhub.core.data.local.entity.QuranAudio
import app.quranhub.core.data.local.entity.Reciter
import app.quranhub.core.data.local.entity.ReciterRecitation
import app.quranhub.core.data.local.entity.RecordedAya
import app.quranhub.core.data.model.SuraAudioCount
import app.quranhub.testutil.InMemoryUserDatabaseRule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class QuranAudioDaoTest {

    @get:Rule
    val database = InMemoryUserDatabaseRule()

    private val dao get() = database.db.quranAudioDao

    private var hafsHusary = 0
    private var hafsMinshawi = 0
    private var warshHusary = 0

    @Before
    fun seedReferenceData() = runTest {
        val db = database.db
        database.insertRecitations()
        db.reciterDao.save(
            listOf(Reciter("husary", "Husary", "Egypt", "u1"), Reciter("minshawi", "Minshawi", "Egypt", "u2"))
        )
        val pairs = db.reciterRecitationDao
        hafsHusary = pairs.insert(ReciterRecitation(recitationId = 1, reciterId = "husary")).toInt()
        hafsMinshawi = pairs.insert(ReciterRecitation(recitationId = 1, reciterId = "minshawi")).toInt()
        warshHusary = pairs.insert(ReciterRecitation(recitationId = 2, reciterId = "husary")).toInt()
    }

    private fun audio(pair: Int, sura: Int, aya: Int, ayaId: Int = sura * 1000 + aya) = QuranAudio(
        page = 1, sura = sura, aya = aya, ayaId = ayaId, filePath = "/audio/$pair/$sura/$aya.mp3",
        sheikhRecitationId = pair
    )

    @Test
    fun `an inserted audio gets a generated id`() = runTest {
        dao.insert(audio(hafsHusary, sura = 1, aya = 1))

        assertNotEquals(0, dao.getForSura(1, "husary", 1).single().id)
    }

    @Test
    fun `deleteForSura also deletes the audio of a reciter that was stored twice`() = runTest {
        val again = database.db.reciterRecitationDao
            .insert(ReciterRecitation(recitationId = 1, reciterId = "husary")).toInt()
        dao.insert(audio(hafsHusary, 1, 1), audio(again, 1, 2))

        dao.deleteForSura(1, "husary", 1)

        assertEquals(emptyList<QuranAudio>(), dao.getForSura(1, "husary", 1))
    }

    @Test
    fun `getForSura returns only that reciter, recitation and sura`() = runTest {
        dao.insert(
            audio(hafsHusary, 1, 1), audio(hafsHusary, 1, 2), audio(hafsHusary, 2, 1),
            audio(hafsMinshawi, 1, 1), audio(warshHusary, 1, 1)
        )

        val paths = dao.getForSura(recitationId = 1, reciterId = "husary", suraId = 1).map { it.filePath }

        assertEquals(
            setOf("/audio/$hafsHusary/1/1.mp3", "/audio/$hafsHusary/1/2.mp3"), paths.toSet()
        )
    }

    @Test
    fun `getForSura is empty when nothing was downloaded for the sura`() = runTest {
        dao.insert(audio(hafsHusary, 1, 1))

        assertEquals(emptyList<QuranAudio>(), dao.getForSura(1, "husary", 2))
    }

    @Test
    fun `getForSura rows keep the audio's own id and fields despite the joined reciter-recitation id`() = runTest {
        dao.insert(audio(hafsMinshawi, 1, 1), audio(hafsHusary, 1, 1))

        val viaJoin = dao.getForSura(1, "husary", 1).single()

        assertEquals(2, viaJoin.id)
        assertEquals(hafsHusary, viaJoin.sheikhRecitationId)
    }

    @Test
    fun `downloaded ayas are counted per reciter and sura of that recitation`() = runTest {
        dao.insert(
            audio(hafsHusary, 1, 1), audio(hafsHusary, 1, 2), audio(hafsHusary, 2, 1),
            audio(hafsMinshawi, 1, 3), audio(warshHusary, 114, 1)
        )

        assertEquals(
            setOf(SuraAudioCount("husary", 1, 2), SuraAudioCount("husary", 2, 1), SuraAudioCount("minshawi", 1, 1)),
            dao.countAyasBySura(1).first().toSet(),
        )
        assertEquals(listOf(SuraAudioCount("husary", 114, 1)), dao.countAyasBySura(2).first())
    }

    @Test
    fun `an aya with two rows counts once`() = runTest {
        dao.insert(audio(hafsHusary, 1, 1), audio(hafsHusary, 1, 1))

        assertEquals(listOf(SuraAudioCount("husary", 1, 1)), dao.countAyasBySura(1).first())
    }

    @Test
    fun `getAyaIds lists the ayas of that reciter-recitation pair`() = runTest {
        dao.insert(audio(hafsHusary, 1, 1), audio(hafsHusary, 2, 1), audio(warshHusary, 1, 2))

        assertEquals(setOf(1001, 2001), dao.getAyaIds(hafsHusary).toSet())
    }

    @Test
    fun `deleteForSura removes only that sura of that reciter and recitation`() = runTest {
        dao.insert(
            audio(hafsHusary, 1, 1), audio(hafsHusary, 1, 2), audio(hafsHusary, 2, 1),
            audio(hafsMinshawi, 1, 1), audio(warshHusary, 1, 1)
        )

        dao.deleteForSura(recitationId = 1, reciterId = "husary", suraId = 1)

        assertEquals(emptyList<QuranAudio>(), dao.getForSura(1, "husary", 1))
        assertEquals(1, dao.getForSura(1, "husary", 2).size)
        assertEquals(1, dao.getForSura(1, "minshawi", 1).size)
        assertEquals(1, dao.getForSura(2, "husary", 1).size)
    }

    @Test
    fun `deleteForSura is a no-op when the reciter has no downloads`() = runTest {
        dao.insert(audio(hafsMinshawi, 1, 1))

        dao.deleteForSura(recitationId = 1, reciterId = "husary", suraId = 1)

        assertEquals(1, dao.getForSura(1, "minshawi", 1).size)
    }

    @Test
    fun `getAyaAudioPath resolves the file for an aya, recitation and reciter`() = runTest {
        dao.insert(
            audio(hafsHusary, 1, 2, ayaId = 2), audio(hafsMinshawi, 1, 2, ayaId = 2),
            audio(warshHusary, 1, 2, ayaId = 2)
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
        assertThrows(SQLiteException::class.java) {
            runTest { dao.insert(audio(pair = 999, sura = 1, aya = 1)) }
        }
    }

    @Test
    fun `an aya voice recorder round-trips by aya and recitation`() = runTest {
        dao.insertAyaRecorder(RecordedAya(ayaId = 5, recitation = 1, recorderPath = "/rec/5.3gp"))

        assertEquals("/rec/5.3gp", dao.getAyaRecorderPath(ayaId = 5, recitation = 1))
        assertNull(dao.getAyaRecorderPath(ayaId = 5, recitation = 2))
        assertNull(dao.getAyaRecorderPath(ayaId = 6, recitation = 1))
    }

    @Test
    fun `deleting an aya voice recorder removes it`() = runTest {
        dao.insertAyaRecorder(RecordedAya(5, 1, "/rec/5.3gp"))
        dao.insertAyaRecorder(RecordedAya(6, 1, "/rec/6.3gp"))

        dao.deleteAyaVoiceRecorder(ayaId = 5, recitation = 1)

        assertNull(dao.getAyaRecorderPath(5, 1))
        assertEquals("/rec/6.3gp", dao.getAyaRecorderPath(6, 1))
    }

    @Test
    fun `deleting the recorder of one recitation keeps the recorder saved for another recitation`() = runTest {
        dao.insertAyaRecorder(RecordedAya(ayaId = 5, recitation = 2, recorderPath = "/rec/warsh.3gp"))

        dao.deleteAyaVoiceRecorder(ayaId = 5, recitation = 1)

        assertEquals("/rec/warsh.3gp", dao.getAyaRecorderPath(ayaId = 5, recitation = 2))
    }

    @Test
    fun `an aya keeps a separate recording for each recitation`() = runTest {
        dao.insertAyaRecorder(RecordedAya(ayaId = 5, recitation = 1, recorderPath = "/rec/hafs.3gp"))

        dao.insertAyaRecorder(RecordedAya(ayaId = 5, recitation = 2, recorderPath = "/rec/warsh.3gp"))

        assertEquals("/rec/hafs.3gp", dao.getAyaRecorderPath(ayaId = 5, recitation = 1))
        assertEquals("/rec/warsh.3gp", dao.getAyaRecorderPath(ayaId = 5, recitation = 2))
    }

    @Test
    fun `recording an aya again replaces its recording`() = runTest {
        dao.insertAyaRecorder(RecordedAya(ayaId = 5, recitation = 1, recorderPath = "/rec/old.3gp"))

        dao.insertAyaRecorder(RecordedAya(ayaId = 5, recitation = 1, recorderPath = "/rec/new.3gp"))

        assertEquals("/rec/new.3gp", dao.getAyaRecorderPath(ayaId = 5, recitation = 1))
    }
}
