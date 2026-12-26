package app.quranhub.core.data.local

import androidx.room.Room
import androidx.room.execSQL
import androidx.room.useWriterConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.quranhub.core.data.Constants
import app.quranhub.core.data.local.db.UserDatabase
import app.quranhub.core.data.local.entity.BookmarkType
import app.quranhub.core.data.local.entity.Reciter
import app.quranhub.core.data.local.entity.ReciterRecitation
import app.quranhub.testutil.fakeApplication
import io.mockk.every
import java.io.File
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class UserDatabaseSeedTest {

    @get:Rule
    val folder = TemporaryFolder()

    private suspend fun <T> withDatabase(block: suspend (UserDatabase) -> T): T {
        val file = File(folder.root, "user.db")
        val app = fakeApplication().also { every { it.getDatabasePath(any()) } returns file }
        val db = Room.databaseBuilder(app, UserDatabase::class.java, file.path)
            .setDriver(BundledSQLiteDriver())
            .allowMainThreadQueries()
            .addCallback(UserDatabase.SeedCallback)
            .build()
        return try {
            block(db)
        } finally {
            db.close()
        }
    }

    @Test
    fun `a new database has the four bookmark types`() = runTest {
        val types = withDatabase { it.bookmarkDao.getAllBookmarkTypes() }

        assertEquals(
            listOf(
                BookmarkType(Constants.BookmarkType.FAVORITE, "Favorite"),
                BookmarkType(Constants.BookmarkType.RECITING, "Reciting"),
                BookmarkType(Constants.BookmarkType.NOTE, "Note"),
                BookmarkType(Constants.BookmarkType.MEMORIZE, "Memorize")
            ),
            types
        )
    }

    @Test
    fun `a new database accepts a reciter for each recitation`() = runTest {
        withDatabase { db ->
            db.reciterDao.save(listOf(Reciter("husary", "Husary", "Egypt", "u1")))
            db.reciterRecitationDao.insert(ReciterRecitation(recitationId = Constants.Recitation.HAFS_ID, reciterId = "husary"))
            db.reciterRecitationDao.insert(ReciterRecitation(recitationId = Constants.Recitation.WARSH_ID, reciterId = "husary"))

            assertNotNull(db.reciterRecitationDao[Constants.Recitation.WARSH_ID, "husary"])
        }
    }

    @Test
    fun `opening a seeded database again keeps the user's changes to it`() = runTest {
        withDatabase { db ->
            db.useWriterConnection { it.execSQL("UPDATE BookmarkType SET colorIndex = 5 WHERE typeId = 1") }
            db.bookmarkDao.insertBookmarkType(BookmarkType(10, "Custom", colorIndex = 3))
        }

        val types = withDatabase { it.bookmarkDao.getAllBookmarkTypes() }

        assertEquals(listOf(1 to 5, 2 to 0, 3 to 0, 4 to 0, 10 to 3), types.map { it.typeId to it.colorIndex })
    }

    @Test
    fun `opening a database that lost its bookmark types adds them back`() = runTest {
        withDatabase { db -> db.useWriterConnection { it.execSQL("DELETE FROM BookmarkType") } }

        val types = withDatabase { it.bookmarkDao.getAllBookmarkTypes() }

        assertEquals(listOf(1, 2, 3, 4), types.map { it.typeId })
    }
}
