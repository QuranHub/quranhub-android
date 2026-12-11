package app.quranhub.feature.mushaf.interactor

import app.quranhub.core.data.Constants
import app.quranhub.core.data.local.entity.AyaBookmark
import app.quranhub.core.data.local.entity.BookmarkType
import app.quranhub.core.data.local.entity.Note
import app.quranhub.core.data.model.BookmarkModel
import app.quranhub.testutil.FakeAyaDao
import app.quranhub.testutil.FakeBookmarkDao
import app.quranhub.testutil.FakeNoteDao
import app.quranhub.testutil.aya
import app.quranhub.testutil.fakeApplication
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuranPageInteractorImpTest {

    private val bookmarkDao = FakeBookmarkDao().apply {
        insertBookmarkType(BookmarkType(Constants.BookmarkType.FAVORITE, "Favorite", colorIndex = 0))
        insertBookmarkType(BookmarkType(Constants.BookmarkType.MEMORIZE, "Memorize", colorIndex = 3))
    }
    private val interactor = QuranPageInteractorImp(
        fakeApplication(),
        FakeAyaDao(listOf(aya(1, page = 1), aya(2, page = 1), aya(3, page = 2))),
        bookmarkDao,
        FakeNoteDao()
    )

    @Test
    fun `the ayas of a page are the ayas on that page`() = runTest {
        assertEquals(listOf(1, 2), interactor.getPageAyas(1).map { it.id })
    }

    @Test
    fun `an aya comes back with the aya before it on the same page`() = runTest {
        val (current, previous) = interactor.getPageAyaWithPrevious(pageNumber = 1, ayaId = 2)

        assertEquals(2, current?.id)
        assertEquals(1, previous?.id)
    }

    @Test
    fun `the first aya of a page has no previous aya on that page`() = runTest {
        val (current, previous) = interactor.getPageAyaWithPrevious(pageNumber = 2, ayaId = 3)

        assertEquals(3, current?.id)
        assertNull(previous)
    }

    @Test
    fun `a bookmarked aya reports its bookmark type and color`() = runTest {
        interactor.insertAyaBookmark(AyaBookmark(2, Constants.BookmarkType.MEMORIZE, aya(2)))

        assertEquals(BookmarkModel(Constants.BookmarkType.MEMORIZE, colorIndex = 3), interactor.getBookmarkType(2))
    }

    @Test
    fun `an aya without a bookmark has no bookmark type`() = runTest {
        assertNull(interactor.getBookmarkType(2))
    }

    @Test
    fun `removing a bookmark clears the aya's bookmark type`() = runTest {
        interactor.insertAyaBookmark(AyaBookmark(2, Constants.BookmarkType.FAVORITE, aya(2)))

        interactor.removeBookmark(2)

        assertNull(interactor.getBookmarkType(2))
    }

    @Test
    fun `a custom bookmark saves its new type and bookmarks the aya with it`() = runTest {
        val custom = BookmarkType(typeId = 20, bookmarkTypeName = "Tajweed", colorIndex = 4)

        interactor.insertCustomBookmark(aya(2), custom)

        assertEquals(BookmarkModel(bookmarkTypeId = 20, colorIndex = 4), interactor.getBookmarkType(2))
        assertTrue(custom in interactor.getBookmarkTypes())
    }

    @Test
    fun `bookmarking with an already saved custom type does not duplicate the type`() = runTest {
        val custom = BookmarkType(20, "Tajweed", 4)
        interactor.insertCustomBookmark(aya(2), custom)

        interactor.insertCustomBookmark(aya(3), custom)

        assertEquals(1, interactor.getBookmarkTypes().count { it.typeId == 20 })
        assertEquals(20, interactor.getBookmarkType(3)?.bookmarkTypeId)
    }

    @Test
    fun `a saved note can be found by its aya`() = runTest {
        val note = Note(ayaId = 2, noteType = 1, noteText = "hello", noteRecorderPath = null)

        interactor.addNote(note)

        assertEquals(note, interactor.checkAyaNote(2))
        assertNull(interactor.checkAyaNote(3))
    }
}
