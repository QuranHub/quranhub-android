package app.quranhub.core.data.local

import app.quranhub.core.data.local.db.forgetMissingDownloads
import app.quranhub.core.data.local.entity.Note
import app.quranhub.core.data.local.entity.QuranAudio
import app.quranhub.core.data.local.entity.Reciter
import app.quranhub.core.data.local.entity.ReciterRecitation
import app.quranhub.core.data.local.entity.TranslationBook
import app.quranhub.testutil.InMemoryUserDatabaseRule
import java.io.File
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ForgetMissingDownloadsTest {

    @get:Rule
    val database = InMemoryUserDatabaseRule()

    @get:Rule
    val folder = TemporaryFolder()

    private val db get() = database.db

    private fun book(id: String) = TranslationBook(id, "Name", "Author", "en", "/files/$id", "$id.db", 2, 100)

    private suspend fun forgetMissingDownloads(quranAudioDir: File?) =
        db.forgetMissingDownloads(quranAudioDir) { File(folder.root, it) }

    @Before
    fun seedDownloads() = runTest {
        database.insertRecitations()
        db.reciterDao.save(listOf(Reciter("husary", "Husary", "Egypt", "u1")))
        db.reciterRecitationDao.insert(ReciterRecitation(id = 1, recitationId = 1, reciterId = "husary"))
        db.quranAudioDao.insert(QuranAudio(page = 1, sura = 1, aya = 1, ayaId = 1, filePath = "/1.mp3", sheikhRecitationId = 1))
        db.translationBookDao.insert(book("en1"))
        db.translationBookDao.insert(book("fr1"))
    }

    @Test
    fun `audio is forgotten when its folder was not restored`() = runTest {
        forgetMissingDownloads(File(folder.root, ".quran_audio"))

        assertEquals(0, db.reciterRecitationDao.getNumOfRecitersWithDownloads(1))
    }

    @Test
    fun `audio is kept when its folder was transferred too`() = runTest {
        forgetMissingDownloads(folder.newFolder(".quran_audio"))

        assertEquals(1, db.reciterRecitationDao.getNumOfRecitersWithDownloads(1))
    }

    @Test
    fun `audio is kept when external storage can't be checked`() = runTest {
        forgetMissingDownloads(quranAudioDir = null)

        assertEquals(1, db.reciterRecitationDao.getNumOfRecitersWithDownloads(1))
    }

    @Test
    fun `only the translations without a file are forgotten`() = runTest {
        folder.newFile("fr1.db")

        forgetMissingDownloads(quranAudioDir = null)

        assertEquals(listOf("fr1"), db.translationBookDao.getAll().map { it.id })
    }

    @Test
    fun `notes and reciters are kept`() = runTest {
        db.noteDao.insertNote(Note(5, 1, "remember", null))

        forgetMissingDownloads(File(folder.root, ".quran_audio"))

        assertNotNull(db.noteDao.getAyaNote(5))
        assertNotNull(db.reciterDao.getById("husary"))
    }
}
