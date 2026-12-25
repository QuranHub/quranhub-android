package app.quranhub.core.data.local

import androidx.sqlite.SQLiteException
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

class BookmarkDaoTest {

    @get:Rule
    val database = InMemoryUserDatabaseRule()

    private val dao get() = database.db.bookmarkDao

    private val favorite = BookmarkType(typeId = 1, bookmarkTypeName = "Favorite", colorIndex = 0)
    private val custom = BookmarkType(typeId = 10, bookmarkTypeName = "Custom", colorIndex = 3)

    @Test
    fun `a new bookmark type gets the next free id`() = runTest {
        database.insertBookmarkType(custom)

        val id = dao.insertBookmarkType("Tajweed", colorIndex = 7)

        assertEquals(11L, id)
        assertEquals(listOf(custom, BookmarkType(11, "Tajweed", 7)), dao.getAllBookmarkTypes())
    }

    @Test
    fun `an inserted aya bookmark round-trips including the embedded aya`() = runTest {
        database.insertBookmarkType(favorite)
        val bookmark = AyaBookmark(bookmarkId = 7, bookmarkTypeId = 1, aya = aya(id = 7, page = 3, juz = 2))

        dao.insertAyaBookmark(bookmark)

        assertEquals(listOf(bookmark), dao.getAllBookmarks())
    }

    @Test
    fun `inserting a bookmark for the same id replaces the previous one`() = runTest {
        database.insertBookmarkType(favorite)
        database.insertBookmarkType(custom)
        dao.insertAyaBookmark(AyaBookmark(7, bookmarkTypeId = 1, aya = aya(7)))

        val replacement = AyaBookmark(7, bookmarkTypeId = 10, aya = aya(7))
        dao.insertAyaBookmark(replacement)

        assertEquals(listOf(replacement), dao.getAllBookmarks())
    }

    @Test
    fun `a bookmark whose type does not exist is rejected by the foreign key`() {
        assertThrows(SQLiteException::class.java) {
            runTest { dao.insertAyaBookmark(AyaBookmark(7, bookmarkTypeId = 99, aya = aya(7))) }
        }
    }

    @Test
    fun `deleting a bookmark by id removes only that bookmark`() = runTest {
        database.insertBookmarkType(favorite)
        dao.insertAyaBookmark(AyaBookmark(7, 1, aya(7)))
        dao.insertAyaBookmark(AyaBookmark(8, 1, aya(8)))

        dao.deleteAyaBookmark(7)

        assertEquals(listOf(8), dao.getAllBookmarks().map { it.bookmarkId })
    }

    @Test
    fun `deleting a bookmark that does not exist leaves the others untouched`() = runTest {
        database.insertBookmarkType(favorite)
        dao.insertAyaBookmark(AyaBookmark(7, 1, aya(7)))

        dao.deleteAyaBookmark(404)

        assertEquals(listOf(7), dao.getAllBookmarks().map { it.bookmarkId })
    }

    @Test
    fun `changing a bookmark type updates only that bookmark`() = runTest {
        database.insertBookmarkType(favorite)
        database.insertBookmarkType(custom)
        dao.insertAyaBookmark(AyaBookmark(7, 1, aya(7)))
        dao.insertAyaBookmark(AyaBookmark(8, 1, aya(8)))

        dao.changeAyaBookmarkType(bookmarkId = 7, bookmarkTypeId = 10)

        val typeById = dao.getAllBookmarks().associate { it.bookmarkId to it.bookmarkTypeId }
        assertEquals(mapOf(7 to 10, 8 to 1), typeById)
    }

    @Test
    fun `changing a bookmark to an unknown type is rejected by the foreign key`() {
        runTest {
            database.insertBookmarkType(favorite)
            dao.insertAyaBookmark(AyaBookmark(7, 1, aya(7)))
        }

        assertThrows(SQLiteException::class.java) {
            runTest { dao.changeAyaBookmarkType(bookmarkId = 7, bookmarkTypeId = 99) }
        }
    }

    @Test
    fun `getBookmarkType joins the bookmark to its type and color`() = runTest {
        database.insertBookmarkType(custom)
        dao.insertAyaBookmark(AyaBookmark(7, 10, aya(7)))

        assertEquals(BookmarkModel(bookmarkTypeId = 10, colorIndex = 3), dao.getBookmarkType(7))
    }

    @Test
    fun `getBookmarkType follows a type change`() = runTest {
        database.insertBookmarkType(favorite)
        database.insertBookmarkType(custom)
        dao.insertAyaBookmark(AyaBookmark(7, 1, aya(7)))

        dao.changeAyaBookmarkType(7, 10)

        assertEquals(BookmarkModel(10, 3), dao.getBookmarkType(7))
    }

    @Test
    fun `getBookmarkType is null for an aya without a bookmark`() = runTest {
        database.insertBookmarkType(favorite)

        assertNull(dao.getBookmarkType(7))
    }

    @Test
    fun `getBookmarkType is null after the bookmark is deleted`() = runTest {
        database.insertBookmarkType(favorite)
        dao.insertAyaBookmark(AyaBookmark(7, 1, aya(7)))

        dao.deleteAyaBookmark(7)

        assertNull(dao.getBookmarkType(7))
    }
}
