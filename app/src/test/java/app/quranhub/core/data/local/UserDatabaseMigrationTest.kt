package app.quranhub.core.data.local

import android.app.Instrumentation
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteException
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import app.quranhub.core.data.local.db.UserDatabase
import app.quranhub.core.data.local.entity.Note
import app.quranhub.core.data.local.entity.TranslationBook
import app.quranhub.testutil.fakeApplication
import io.mockk.every
import io.mockk.mockk
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * The user's own data lives in `UserDatabase`. These tests walk real databases through the
 * committed schemas in `app/schemas` and check that the user's rows survive.
 */
class UserDatabaseMigrationTest {

    private val dir = Files.createTempDirectory("user-db-migration").toFile()
    private val dbFile = File(dir, "migration-test.db")

    private val app = fakeApplication().also { app ->
        // Gradle runs unit tests from the module directory, where the exported schemas live.
        every { app.assets.open(any()) } answers { File("schemas", firstArg<String>()).inputStream() }
        every { app.getDatabasePath(any()) } answers { File(firstArg<String>()) }
    }

    @get:Rule
    val helper = MigrationTestHelper(
        instrumentation = mockk<Instrumentation> {
            every { context } returns app
            every { targetContext } returns app
        },
        file = dbFile,
        driver = BundledSQLiteDriver(),
        databaseClass = UserDatabase::class,
        autoMigrationSpecs = listOf(UserDatabase.Migration4To5Spec())
    )

    @After
    fun deleteDatabaseFiles() {
        dir.deleteRecursively()
    }

    private fun SQLiteConnection.insertV3UserData() {
        execSQL("INSERT INTO BookmarkType VALUES (1, 'Favorite', 0), (10, 'Custom', 3)")
        execSQL(
            "INSERT INTO AyaBookmark VALUES (7, 10, 7, 2, 5, 'text-7', 'pure-7', 3, 1.5, 1, 1, 2, 3, 4, 'tafseer-7')"
        )
        execSQL("INSERT INTO Note VALUES (7, 1, 'remember', '/rec/note.3gp')")
        execSQL("INSERT INTO TranslationBook VALUES ('en1', 'Sahih', 'Author', 'en', '/files/en1', 'en1.db', 2, 100)")
        execSQL("INSERT INTO Recitation VALUES (1, 'Hafs')")
        execSQL("INSERT INTO Reciter VALUES ('husary', 'Husary', 'Egypt', 'https://audio.example')")
        execSQL("INSERT INTO ReciterRecitation VALUES (1, 1, 'husary')")
        execSQL("INSERT INTO QuranAudio VALUES (1, 4, 2, 5, 12, '/audio/2/5.mp3', 1)")
        execSQL("INSERT INTO AyaRecorder VALUES (7, 1, '/rec/aya.3gp')")
        execSQL("INSERT INTO Book VALUES (1, 2, 99)")
    }

    private fun SQLiteConnection.count(table: String): Int =
        prepare("SELECT COUNT(*) FROM $table").use { it.step(); it.getInt(0) }

    private fun SQLiteConnection.tableNames(): Set<String> =
        prepare("SELECT name FROM sqlite_master WHERE type='table'").use {
            generateSequence { if (it.step()) it.getText(0) else null }.toSet()
        }

    @Test
    fun `migrating 3 to 6 keeps every user table's rows`() {
        helper.createDatabase(3).apply { insertV3UserData(); close() }

        val db = helper.runMigrationsAndValidate(6)

        val tables = listOf(
            "BookmarkType", "AyaBookmark", "Note", "TranslationBook",
            "Recitation", "Reciter", "ReciterRecitation", "QuranAudio", "AyaRecorder"
        )

        assertEquals(
            mapOf(
                "BookmarkType" to 2, "AyaBookmark" to 1, "Note" to 1, "TranslationBook" to 1,
                "Recitation" to 1, "Reciter" to 1, "ReciterRecitation" to 1, "QuranAudio" to 1,
                "AyaRecorder" to 1
            ),
            tables.associateWith { db.count(it) }
        )
        assertFalse("Book" in db.tableNames())
    }

    @Test
    fun `migrating 3 to 4 keeps the bookmark with all its aya columns`() {
        helper.createDatabase(3).apply { insertV3UserData(); close() }

        val db = helper.runMigrationsAndValidate(4)

        db.prepare("SELECT bookmarkId, bookmarkTypeId, id, sura, sura_aya, text, pure_text, page, amount, juz, x, y, xw, yw, tafseer FROM AyaBookmark").use {
            assertTrue(it.step())
            assertEquals(7, it.getInt(0))
            assertEquals(10, it.getInt(1))
            assertEquals(7, it.getInt(2))
            assertEquals(2, it.getInt(3))
            assertEquals(5, it.getInt(4))
            assertEquals("text-7", it.getText(5))
            assertEquals("pure-7", it.getText(6))
            assertEquals(3, it.getInt(7))
            assertEquals(1.5, it.getDouble(8), 0.0)
            assertEquals(1, it.getInt(9))
            assertEquals(listOf(1, 2, 3, 4), (10..13).map { c -> it.getInt(c) })
            assertEquals("tafseer-7", it.getText(14))
        }
    }

    @Test
    fun `migrating 3 to 4 keeps the legacy Book table, which only 4 to 5 drops`() {
        helper.createDatabase(3).apply { insertV3UserData(); close() }

        val db = helper.runMigrationsAndValidate(4)

        assertEquals(1, db.count("Book"))
    }

    @Test
    fun `migrating 4 to 5 drops the legacy Book table and keeps the rest`() {
        helper.createDatabase(4).apply {
            execSQL("INSERT INTO Note VALUES (7, 1, 'remember', NULL)")
            execSQL("INSERT INTO Book VALUES (1, 2, 99)")
            close()
        }

        val db = helper.runMigrationsAndValidate(5)

        assertFalse("Book" in db.tableNames())
        assertEquals(1, db.count("Note"))
    }

    @Test
    fun `migrating 5 to 6 keeps a recording and lets the other recitation have its own`() {
        helper.createDatabase(5).apply {
            execSQL("INSERT INTO AyaRecorder VALUES (7, 1, '/rec/warsh.3gp')")
            close()
        }

        val db = helper.runMigrationsAndValidate(6)
        db.execSQL("INSERT INTO AyaRecorder VALUES (7, 0, '/rec/hafs.3gp')")

        assertEquals(2, db.count("AyaRecorder"))
    }

    @Test
    fun `KNOWN ISSUE migrating 3 to 4 fails for a bookmark with null aya columns`() {
        // v3 declared the embedded aya columns nullable, v4 makes them NOT NULL and the
        // generated auto-migration copies rows as-is, so such a row aborts the whole migration.
        // Intended: not crashing (e.g. a hand-written migration that defaults or drops the row).
        helper.createDatabase(3).apply {
            execSQL("INSERT INTO BookmarkType VALUES (1, 'Favorite', 0)")
            execSQL("INSERT INTO AyaBookmark (bookmarkId, bookmarkTypeId) VALUES (7, 1)")
            close()
        }

        // On the JVM this is the android.jar SQLException stub, which drops the "NOT NULL" message.
        assertThrows(SQLiteException::class.java) {
            helper.runMigrationsAndValidate(4)
        }
    }

    @Test
    fun `the app database opens a version 3 file by migrating it and the DAOs read the user data`() = runTest {
        helper.createDatabase(3).apply { insertV3UserData(); close() }

        val db = Room.databaseBuilder(app, UserDatabase::class.java, dbFile.path)
            .setDriver(BundledSQLiteDriver())
            .allowMainThreadQueries()
            .build()
        try {
            val bookmark = db.bookmarkDao.getAllBookmarks().single()
            assertEquals(7, bookmark.bookmarkId)
            assertEquals(10, bookmark.bookmarkTypeId)
            assertEquals(Note(7, 1, "remember", "/rec/note.3gp"), db.noteDao.getAyaNote(7))
            assertEquals(
                TranslationBook("en1", "Sahih", "Author", "en", "/files/en1", "en1.db", 2, 100),
                db.translationBookDao.findById("en1")
            )
            assertEquals("/audio/2/5.mp3", db.quranAudioDao.getAyaAudioPath(ayaId = 12, recitation = 1, sheikh = "husary"))
            assertEquals("/rec/aya.3gp", db.quranAudioDao.getAyaRecorderPath(7, 1))
            assertEquals(3, db.bookmarkDao.getBookmarkType(7)!!.colorIndex)
        } finally {
            db.close()
        }
    }
}
