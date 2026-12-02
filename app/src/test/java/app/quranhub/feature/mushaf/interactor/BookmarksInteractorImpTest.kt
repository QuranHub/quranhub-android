package app.quranhub.feature.mushaf.interactor

import app.quranhub.core.data.Constants
import app.quranhub.core.data.local.db.MushafDatabase
import app.quranhub.core.data.local.db.UserDatabase
import app.quranhub.core.data.local.entity.AyaBookmark
import app.quranhub.testutil.DatabaseSingletonsRule
import app.quranhub.testutil.robolectricApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BookmarksInteractorImpTest {

    @get:Rule
    val singletons = DatabaseSingletonsRule()

    private val app get() = robolectricApplication()
    private val interactor by lazy { BookmarksInteractorImp(app) }

    private suspend fun bookmarkAya(ayaId: Int, typeId: Int) = withContext(Dispatchers.IO) {
        val aya = MushafDatabase.getInstance(app).ayaDao.findAyaById(ayaId)!!
        UserDatabase.getInstance(app).bookmarkDao.insertAyaBookmark(AyaBookmark(ayaId, typeId, aya))
    }

    @Test
    fun `a fresh install offers the four built-in bookmark types`() = runTest {
        assertEquals(
            setOf(
                Constants.BookmarkType.FAVORITE, Constants.BookmarkType.RECITING,
                Constants.BookmarkType.NOTE, Constants.BookmarkType.MEMORIZE
            ),
            interactor.getBookmarkTypes().map { it.typeId }.toSet()
        )
    }

    @Test
    fun `bookmarks come back with the aya they were saved for`() = runTest {
        bookmarkAya(ayaId = 2, typeId = Constants.BookmarkType.FAVORITE)

        val bookmark = interactor.getBookmarks().single()

        assertEquals(2, bookmark.bookmarkId)
        assertEquals(Constants.BookmarkType.FAVORITE, bookmark.bookmarkTypeId)
        assertEquals(1, bookmark.aya.sura)
        assertEquals(2, bookmark.aya.suraAya)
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
    fun `the hizb quarter of an aya is looked up in the mushaf asset`() = runTest {
        val quarter = interactor.getHizbQuarterForAya(1)!!

        assertEquals(1, quarter.juz)
        assertEquals(1, quarter.hizb)
        assertEquals(1, quarter.quarter)
    }

    @Test
    fun `there is no hizb quarter for an aya outside the mushaf`() = runTest {
        assertNull(interactor.getHizbQuarterForAya(999_999))
    }
}
