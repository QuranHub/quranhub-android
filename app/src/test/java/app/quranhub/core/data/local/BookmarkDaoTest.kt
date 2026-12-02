package app.quranhub.core.data.local

import android.database.sqlite.SQLiteConstraintException
import app.quranhub.core.data.local.entity.AyaBookmark
import app.quranhub.core.data.local.entity.BookmarkType
import app.quranhub.core.data.model.BookmarkModel
import app.quranhub.testutil.InMemoryUserDatabaseRule
import app.quranhub.testutil.aya
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BookmarkDaoTest {

    @get:Rule
    val database = InMemoryUserDatabaseRule()

    private val dao get() = database.db.bookmarkDao

    private val favorite = BookmarkType(typeId = 1, bookmarkTypeName = "Favorite", colorIndex = 0)
    private val custom = BookmarkType(typeId = 10, bookmarkTypeName = "Custom", colorIndex = 3)

    @Test
    fun `an inserted bookmark type can be read back`() = runTest {
        dao.insertBookmarkType(custom)

        assertEquals(listOf(custom), dao.getAllBookmarkTypes())
    }

    @Test
    fun `inserting an existing bookmark type id keeps the original and does not throw`() = runTest {
        dao.insertBookmarkType(custom)

        dao.insertBookmarkType(BookmarkType(10, "Renamed", colorIndex = 7))

        assertEquals(listOf(custom), dao.getAllBookmarkTypes())
    }

    @Test
    fun `an inserted aya bookmark round-trips including the embedded aya`() = runTest {
        dao.insertBookmarkType(favorite)
        val bookmark = AyaBookmark(bookmarkId = 7, bookmarkTypeId = 1, aya = aya(id = 7, page = 3, juz = 2))

        dao.insertAyaBookmark(bookmark)

        assertEquals(listOf(bookmark), dao.getAllBookmarks())
    }

    @Test
    fun `inserting a bookmark for the same id replaces the previous one`() = runTest {
        dao.insertBookmarkType(favorite)
        dao.insertBookmarkType(custom)
        dao.insertAyaBookmark(AyaBookmark(7, bookmarkTypeId = 1, aya = aya(7)))

        val replacement = AyaBookmark(7, bookmarkTypeId = 10, aya = aya(7))
        dao.insertAyaBookmark(replacement)

        assertEquals(listOf(replacement), dao.getAllBookmarks())
    }

    @Test
    fun `a bookmark whose type does not exist is rejected by the foreign key`() {
        assertThrows(SQLiteConstraintException::class.java) {
            dao.insertAyaBookmark(AyaBookmark(7, bookmarkTypeId = 99, aya = aya(7)))
        }
    }

    @Test
    fun `deleting a bookmark by id removes only that bookmark`() = runTest {
        dao.insertBookmarkType(favorite)
        dao.insertAyaBookmark(AyaBookmark(7, 1, aya(7)))
        dao.insertAyaBookmark(AyaBookmark(8, 1, aya(8)))

        dao.deleteAyaBookmark(7)

        assertEquals(listOf(8), dao.getAllBookmarks().map { it.bookmarkId })
    }

    @Test
    fun `deleting a bookmark that does not exist leaves the others untouched`() = runTest {
        dao.insertBookmarkType(favorite)
        dao.insertAyaBookmark(AyaBookmark(7, 1, aya(7)))

        dao.deleteAyaBookmark(404)

        assertEquals(listOf(7), dao.getAllBookmarks().map { it.bookmarkId })
    }

    @Test
    fun `changing a bookmark type updates only that bookmark`() = runTest {
        dao.insertBookmarkType(favorite)
        dao.insertBookmarkType(custom)
        dao.insertAyaBookmark(AyaBookmark(7, 1, aya(7)))
        dao.insertAyaBookmark(AyaBookmark(8, 1, aya(8)))

        dao.changeAyaBookmarkType(bookmarkId = 7, bookmarkTypeId = 10)

        val typeById = dao.getAllBookmarks().associate { it.bookmarkId to it.bookmarkTypeId }
        assertEquals(mapOf(7 to 10, 8 to 1), typeById)
    }

    @Test
    fun `changing a bookmark to an unknown type is rejected by the foreign key`() {
        dao.insertBookmarkType(favorite)
        dao.insertAyaBookmark(AyaBookmark(7, 1, aya(7)))

        assertThrows(SQLiteConstraintException::class.java) {
            dao.changeAyaBookmarkType(bookmarkId = 7, bookmarkTypeId = 99)
        }
    }

    @Test
    fun `getBookmarkType joins the bookmark to its type and color`() = runTest {
        dao.insertBookmarkType(custom)
        dao.insertAyaBookmark(AyaBookmark(7, 10, aya(7)))

        assertEquals(BookmarkModel(bookmarkTypeId = 10, colorIndex = 3), dao.getBookmarkType(7))
    }

    @Test
    fun `getBookmarkType follows a type change`() = runTest {
        dao.insertBookmarkType(favorite)
        dao.insertBookmarkType(custom)
        dao.insertAyaBookmark(AyaBookmark(7, 1, aya(7)))

        dao.changeAyaBookmarkType(7, 10)

        assertEquals(BookmarkModel(10, 3), dao.getBookmarkType(7))
    }

    @Test
    fun `getBookmarkType is null for an aya without a bookmark`() = runTest {
        dao.insertBookmarkType(favorite)

        assertNull(dao.getBookmarkType(7))
    }

    @Test
    fun `getBookmarkType is null after the bookmark is deleted`() = runTest {
        dao.insertBookmarkType(favorite)
        dao.insertAyaBookmark(AyaBookmark(7, 1, aya(7)))

        dao.deleteAyaBookmark(7)

        assertNull(dao.getBookmarkType(7))
    }
}
