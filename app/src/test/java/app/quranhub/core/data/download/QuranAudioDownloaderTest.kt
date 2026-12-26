package app.quranhub.core.data.download

import androidx.room.execSQL
import androidx.room.useWriterConnection
import androidx.sqlite.SQLiteException
import app.quranhub.core.data.Constants
import app.quranhub.core.data.download.QuranAudioDownloader.Result
import app.quranhub.core.data.local.entity.QuranAudio
import app.quranhub.core.data.local.entity.Reciter
import app.quranhub.core.data.local.entity.ReciterRecitation
import app.quranhub.testutil.FakeAyaDao
import app.quranhub.testutil.InMemoryUserDatabaseRule
import app.quranhub.testutil.aya
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

/** Sura 1 has ayas 1 to 3 and sura 2 has 150 ayas, 4 to 153. */
class QuranAudioDownloaderTest {

    @get:Rule
    val database = InMemoryUserDatabaseRule()

    @get:Rule
    val folder = TemporaryFolder()

    private val db get() = database.db
    private val files = FakeFileDownloader()
    private var reciterRecitationId = 0
    private val progress = mutableListOf<Int>()

    private val downloader by lazy {
        QuranAudioDownloader(
            FakeAyaDao((1..3).map { aya(it, sura = 1, suraAya = it) } + (1..150).map { aya(3 + it, sura = 2, suraAya = it, page = 2) }),
            db.reciterRecitationDao, db.quranAudioDao, files, folder.root,
        )
    }

    @Before
    fun storeReciter() = runTest {
        database.insertRecitations()
        reciterRecitationId = link(RECITER)
    }

    private suspend fun link(reciterId: String): Int {
        db.reciterDao.save(listOf(Reciter(reciterId, "Reciter", "", "")))
        return db.reciterRecitationDao.insert(ReciterRecitation(recitationId = WARSH, reciterId = reciterId)).toInt()
    }

    private suspend fun download(suraId: Int?, reciterRecitationId: Int = this.reciterRecitationId) =
        downloader.download(reciterRecitationId, suraId) { progress += it }

    private fun file(name: String) = File(folder.root, "$DIR/$name")

    private suspend fun savedAyas() = db.quranAudioDao.getAyaIds(reciterRecitationId).sorted()

    private suspend fun saveRow(ayaId: Int) = db.quranAudioDao.insert(
        QuranAudio(
            page = 1, sura = 1, aya = ayaId, ayaId = ayaId, filePath = "/$DIR/00100$ayaId.mp3",
            sheikhRecitationId = reciterRecitationId,
        )
    )

    @Test
    fun `each aya of the sura gets its file and its row`() = runTest {
        val result = download(suraId = 1)

        assertEquals(Result.COMPLETE, result)
        assertEquals(
            setOf("001001.mp3", "001002.mp3", "001003.mp3").map { "$SERVER_DIR/$it" }.toSet(), files.urls.toSet()
        )
        assertEquals(
            setOf("/$DIR/001001.mp3", "/$DIR/001002.mp3", "/$DIR/001003.mp3"),
            db.quranAudioDao.getForSura(WARSH, RECITER, suraId = 1).map { it.filePath }.toSet(),
        )
        assertTrue(file("001003.mp3").exists())
    }

    @Test
    fun `a row holds the aya's place in the Quran`() = runTest {
        download(suraId = 2)

        val row = db.quranAudioDao.getForSura(WARSH, RECITER, suraId = 2).single { it.ayaId == 153 }
        assertEquals(listOf(2, 150, 2), listOf(row.sura, row.aya, row.page))
    }

    @Test
    fun `without a sura the whole Quran is downloaded`() = runTest {
        download(suraId = null)

        assertEquals((1..153).toList(), savedAyas())
    }

    @Test
    fun `an aya that is already there isn't downloaded again`() = runTest {
        file("001002.mp3").apply { parentFile!!.mkdirs() }.writeText("audio")
        saveRow(ayaId = 2)

        download(suraId = 1)

        assertEquals(setOf("$SERVER_DIR/001001.mp3", "$SERVER_DIR/001003.mp3"), files.urls.toSet())
        assertEquals(listOf(1, 2, 3), savedAyas())
    }

    @Test
    fun `a file without a row only gets its row`() = runTest {
        file("001002.mp3").apply { parentFile!!.mkdirs() }.writeText("audio")

        download(suraId = 1)

        assertFalse("$SERVER_DIR/001002.mp3" in files.urls)
        assertEquals(listOf(1, 2, 3), savedAyas())
    }

    @Test
    fun `a row whose file is gone gets its file back and stays the only one`() = runTest {
        saveRow(ayaId = 2)

        download(suraId = 1)

        assertTrue(file("001002.mp3").exists())
        assertEquals(listOf(1, 2, 3), savedAyas())
    }

    @Test
    fun `a failed aya leaves the others saved`() = runTest {
        files.fails = { it.endsWith("001002.mp3") }

        val result = download(suraId = 1)

        assertEquals(Result.GOT_SOME, result)
        assertEquals(listOf(1, 3), savedAyas())
    }

    @Test
    fun `trying again gets only the ayas that failed`() = runTest {
        files.fails = { it.endsWith("001002.mp3") }
        download(suraId = 1)
        files.fails = { false }
        files.urls.clear()

        val result = download(suraId = 1)

        assertEquals(Result.COMPLETE, result)
        assertEquals(listOf("$SERVER_DIR/001002.mp3"), files.urls)
    }

    @Test
    fun `an attempt that only finds what was there before got nothing`() = runTest {
        files.fails = { it.endsWith("001002.mp3") }
        download(suraId = 1)

        assertEquals(Result.GOT_NOTHING, download(suraId = 1))
    }

    @Test
    fun `a file that was only missing counts as something got`() = runTest {
        saveRow(ayaId = 1)
        files.fails = { !it.endsWith("001001.mp3") }

        assertEquals(Result.GOT_SOME, download(suraId = 1))
    }

    @Test
    fun `an aya whose row is deleted while its file downloads gets a new row`() = runTest {
        saveRow(ayaId = 3)
        files.onDownload = { url -> if (url.endsWith("001003.mp3")) db.quranAudioDao.deleteForSura(WARSH, RECITER, 1) }

        download(suraId = 1)

        assertTrue(3 in savedAyas())
    }

    @Test
    fun `a row that can't be saved is an error, not a deleted reciter`() = runTest {
        db.useWriterConnection {
            it.execSQL("CREATE TRIGGER disk_full BEFORE INSERT ON QuranAudio BEGIN SELECT RAISE(ABORT, 'full'); END")
        }

        assertTrue(runCatching { download(suraId = 1) }.exceptionOrNull() is SQLiteException)
    }

    @Test
    fun `ten failures in a row end the attempt`() = runTest {
        files.fails = { true }

        val result = download(suraId = 2)

        assertEquals(Result.GOT_NOTHING, result)
        assertTrue("${files.urls.size} attempts", files.urls.size in 10..13)
    }

    @Test
    fun `failures with successes between them don't end the attempt`() = runTest {
        files.fails = { it.substringAfterLast("/002").take(3).toInt() % 2 == 0 }

        download(suraId = 2)

        assertEquals(75, savedAyas().size)
    }

    @Test
    fun `four ayas download at once`() = runTest {
        download(suraId = 2)

        assertEquals(4, files.mostAtOnce)
    }

    @Test
    fun `progress goes up to 100 and names each percentage once`() = runTest {
        download(suraId = 2)

        assertEquals((1..100).toList(), progress)
    }

    @Test
    fun `deleting the reciter ends the download and leaves none of its files`() = runTest {
        files.onDownload = { url ->
            if (url.endsWith("002010.mp3")) {
                // The app deletes the folder before the row, so ayas can finish in between.
                File(folder.root, DIR).deleteRecursively()
                db.reciterRecitationDao.delete(WARSH, RECITER)
            }
        }

        val result = download(suraId = 2)

        assertEquals(Result.COMPLETE, result)
        assertTrue("${files.urls.size} attempts", files.urls.size < 20)
        assertFalse(File(folder.root, DIR).exists())
    }

    @Test
    fun `a reciter deleted before the download starts needs nothing`() = runTest {
        db.reciterRecitationDao.delete(WARSH, RECITER)

        assertEquals(Result.COMPLETE, download(suraId = 1))
        assertTrue(files.urls.isEmpty())
    }

    @Test
    fun `a reciter whose audio isn't on the server needs nothing`() = runTest {
        assertEquals(Result.COMPLETE, download(suraId = 1, reciterRecitationId = link("unknown")))
        assertTrue(files.urls.isEmpty())
    }

    private class FakeFileDownloader : FileDownloader {
        val urls = mutableListOf<String>()
        var fails: (String) -> Boolean = { false }
        var onDownload: suspend (String) -> Unit = {}
        var mostAtOnce = 0
        private var running = 0

        override suspend fun download(url: String, file: File, onProgress: (Int) -> Unit) {
            urls += url
            running++
            mostAtOnce = maxOf(mostAtOnce, running)
            yield()
            running--
            if (fails(url)) throw IOException("HTTP 500 for $url")
            file.parentFile!!.mkdirs()
            file.writeText("audio")
            onDownload(url)
        }
    }

    private companion object {
        const val WARSH = Constants.Recitation.WARSH_ID
        const val RECITER = "yassin_aljazaery"
        const val DIR = "${Constants.Directory.QURAN_AUDIO}/${Constants.Recitation.WARSH_KEY}/$RECITER"
        const val SERVER_DIR = "${Constants.STATIC_FILES_BASE_URL}/quran-audio-warsh-aljazaery/verses"
    }
}
