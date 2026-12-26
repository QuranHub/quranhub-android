package app.quranhub.feature.mushaf.interactor

import app.quranhub.core.data.Constants
import app.quranhub.core.data.local.entity.AyaBookmark
import app.quranhub.core.data.local.entity.BookmarkType
import app.quranhub.core.data.model.HizbQuarterDataModel
import app.quranhub.testutil.FakeBookmarkDao
import app.quranhub.testutil.FakeHizbQuarterDao
import app.quranhub.testutil.aya
import app.quranhub.testutil.fakeApplication
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BookmarksInteractorImpTest {

    private val bookmarkDao = FakeBookmarkDao()
    private val quarterOfAya1 = HizbQuarterDataModel(1, 1, "text", 1, 2, juz = 1, hizb = 1, quarter = 1)
    private val interactor = BookmarksInteractorImp(
        fakeApplication(),
        bookmarkDao,
        FakeHizbQuarterDao(dataByAya = mapOf(1 to quarterOfAya1))
    )

    private suspend fun bookmarkAya(ayaId: Int, typeId: Int) =
        bookmarkDao.insertAyaBookmark(AyaBookmark(ayaId, typeId, aya(ayaId)))

    @Test
    fun `bookmark types are the saved types`() = runTest {
        val favorite = BookmarkType(Constants.BookmarkType.FAVORITE, "Favorite")
        bookmarkDao.types[favorite.typeId] = favorite

        assertEquals(listOf(favorite), interactor.getBookmarkTypes())
    }

    @Test
    fun `bookmarks come back with the aya they were saved for`() = runTest {
        bookmarkAya(ayaId = 2, typeId = Constants.BookmarkType.FAVORITE)

        val bookmark = interactor.getBookmarks().single()

        assertEquals(2, bookmark.bookmarkId)
        assertEquals(Constants.BookmarkType.FAVORITE, bookmark.bookmarkTypeId)
        assertEquals(aya(2), bookmark.aya)
    }

    @Test
    fun `changing the bookmark type is visible when the bookmarks are read again`() = runTest {
        bookmarkAya(ayaId = 2, typeId = Constants.BookmarkType.FAVORITE)

        interactor.changeBookmarkType(bookmarkId = 2, bookmarkTypeId = Constants.BookmarkType.MEMORIZE)

        assertEquals(listOf(Constants.BookmarkType.MEMORIZE), interactor.getBookmarks().map { it.bookmarkTypeId })
    }

    @Test
    fun `deleting a bookmark removes it`() = runTest {
        bookmarkAya(ayaId = 2, typeId = Constants.BookmarkType.FAVORITE)
        bookmarkAya(ayaId = 3, typeId = Constants.BookmarkType.FAVORITE)

        interactor.deleteBookmark(2)

        assertEquals(listOf(3), interactor.getBookmarks().map { it.bookmarkId })
    }

    @Test
    fun `the hizb quarter of an aya comes from the mushaf`() = runTest {
        assertEquals(quarterOfAya1, interactor.getHizbQuarterForAya(1))
    }

    @Test
    fun `there is no hizb quarter for an aya outside the mushaf`() = runTest {
        assertNull(interactor.getHizbQuarterForAya(999_999))
    }
}
