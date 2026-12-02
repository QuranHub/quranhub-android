package app.quranhub.feature.mushaf.interactor

import app.quranhub.core.data.Constants
import app.quranhub.core.data.local.db.MushafDatabase
import app.quranhub.core.data.local.entity.AyaBookmark
import app.quranhub.core.data.local.entity.BookmarkType
import app.quranhub.core.data.local.entity.Note
import app.quranhub.core.data.model.BookmarkModel
import app.quranhub.testutil.DatabaseSingletonsRule
import app.quranhub.testutil.robolectricApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class QuranPageInteractorImpTest {

    @get:Rule
    val singletons = DatabaseSingletonsRule()

    private val app get() = robolectricApplication()
    private val interactor by lazy { QuranPageInteractorImp(app) }

    private suspend fun aya(id: Int) =
        withContext(Dispatchers.IO) { MushafDatabase.getInstance(app).ayaDao.findAyaById(id)!! }

    @Test
    fun `the ayas of a page all belong to that page`() = runTest {
        val ayas = interactor.getPageAyas(1)

        assertEquals(7, ayas.count { it.sura == 1 })
        assertEquals(setOf(1), ayas.map { it.page }.toSet())
    }

    @Test
    fun `an aya comes back with the aya before it on the same page`() = runTest {
        val (current, previous) = interactor.getPageAyaWithPrevious(pageNumber = 1, ayaId = 2)

        assertEquals(2, current?.id)
        assertEquals(1, previous?.id)
    }

    @Test
    fun `the first aya of a page has no previous aya on that page`() = runTest {
        val (current, previous) = interactor.getPageAyaWithPrevious(pageNumber = 1, ayaId = 1)

        assertEquals(1, current?.id)
        assertNull(previous)
    }

    @Test
    fun `a bookmarked aya reports its bookmark type and color`() = runTest {
        interactor.insertAyaBookmark(
            AyaBookmark(2, Constants.BookmarkType.MEMORIZE, aya(2))
        )

        assertEquals(BookmarkModel(Constants.BookmarkType.MEMORIZE, colorIndex = 0), interactor.getBookmarkType(2))
    }

    @Test
    fun `an aya without a bookmark has no bookmark type`() = runTest {
        assertNull(interactor.getBookmarkType(2))
    }

    @Test
    fun `removing a bookmark clears the aya's bookmark type`() = runTest {
        interactor.insertAyaBookmark(
            AyaBookmark(2, Constants.BookmarkType.FAVORITE, aya(2))
        )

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
