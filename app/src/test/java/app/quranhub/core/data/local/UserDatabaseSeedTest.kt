package app.quranhub.core.data.local

import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteDatabase
import app.quranhub.core.data.Constants
import app.quranhub.core.data.local.db.UserDatabase
import app.quranhub.core.data.local.prefs.AppPreferencesManager
import app.quranhub.testutil.DatabaseSingletonsRule
import app.quranhub.testutil.robolectricApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The production `UserDatabase.getInstance` path: seed callback and destructive fallback. */
@RunWith(RobolectricTestRunner::class)
class UserDatabaseSeedTest {

    @get:Rule
    val singletons = DatabaseSingletonsRule()

    private val app get() = robolectricApplication()

    @Test
    fun `a fresh install is seeded with the four built-in bookmark types`() = runTest {
        val types = UserDatabase.getInstance(app).bookmarkDao.getAllBookmarkTypes()

        assertEquals(
            mapOf(
                Constants.BookmarkType.FAVORITE to "Favorite",
                Constants.BookmarkType.RECITING to "Reciting",
                Constants.BookmarkType.NOTE to "Note",
                Constants.BookmarkType.MEMORIZE to "Memorize"
            ),
            types.associate { it.typeId to it.bookmarkTypeName }
        )
    }

    @Test
    fun `a fresh install is seeded with the hafs and warsh recitations`() = runTest {
        val recitations = withContext(Dispatchers.IO) { UserDatabase.getInstance(app).recitationDao.getAll()!! }

        assertEquals(
            mapOf(
                Constants.Recitation.HAFS_ID to "حفص عن عاصم",
                Constants.Recitation.WARSH_ID to "ورش عن نافع"
            ),
            recitations.associate { it!!.id to it.name }
        )
    }

    @Test
    fun `seeding marks the database as initialized`() = runTest {
        assertFalse(AppPreferencesManager.isDbInitialized(app))

        UserDatabase.getInstance(app).bookmarkDao.getAllBookmarkTypes()

        assertTrue(AppPreferencesManager.isDbInitialized(app))
    }

    @Test
    fun `reopening an already seeded database does not seed twice`() = runTest {
        UserDatabase.getInstance(app).bookmarkDao.getAllBookmarkTypes()
        singletons.reset()

        val types = UserDatabase.getInstance(app).bookmarkDao.getAllBookmarkTypes()

        assertEquals(4, types.size)
    }

    @Test
    fun `an unsupported old database is wiped and the built-in data is seeded again`() = runTest {
        createLegacyUserDatabase(version = 2)

        val types = UserDatabase.getInstance(app).bookmarkDao.getAllBookmarkTypes()

        assertEquals(4, types.size)
        assertEquals(2, withContext(Dispatchers.IO) { UserDatabase.getInstance(app).recitationDao.getAll()!!.size })
        assertTrue(AppPreferencesManager.isDbInitialized(app))
    }

    @Test
    fun `wiping an unsupported old database drops its tables`() = runTest {
        createLegacyUserDatabase(version = 2)

        UserDatabase.getInstance(app).bookmarkDao.getAllBookmarkTypes()

        val tables = app.getDatabasePath("user.db").let {
            SQLiteDatabase.openDatabase(it.path, null, SQLiteDatabase.OPEN_READONLY).use { raw ->
                raw.rawQuery("SELECT name FROM sqlite_master WHERE type='table'", null).use { c ->
                    generateSequence { if (c.moveToNext()) c.getString(0) else null }.toSet()
                }
            }
        }
        assertFalse("legacy_user_data" in tables)
    }

    @Test
    fun `KNOWN ISSUE reopening a seeded database whose initialized flag was lost crashes on the duplicate seed rows`() =
        runTest {
            UserDatabase.getInstance(app).bookmarkDao.getAllBookmarkTypes()
            singletons.reset()
            AppPreferencesManager.persistDbInitialized(app, false) // e.g. prefs cleared / not restored

            // Intended: the seed is idempotent and the app opens normally. Today the plain
            // INSERTs hit the BookmarkType primary key and opening the database throws.
            val failure = runCatching { UserDatabase.getInstance(app).bookmarkDao.getAllBookmarkTypes() }
                .exceptionOrNull()

            assertTrue(failure.toString(), failure is SQLiteConstraintException)
        }

    /** Writes a pre-Room-schema `user.db` at [version] holding one row of "user data". */
    private fun createLegacyUserDatabase(version: Int) {
        val file = app.getDatabasePath("user.db").apply { parentFile!!.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { raw ->
            raw.execSQL("CREATE TABLE legacy_user_data (id INTEGER PRIMARY KEY, value TEXT)")
            raw.execSQL("INSERT INTO legacy_user_data VALUES (1, 'bookmark')")
            raw.version = version
        }
    }
}
