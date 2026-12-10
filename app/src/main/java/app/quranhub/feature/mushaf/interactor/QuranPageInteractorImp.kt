package app.quranhub.feature.mushaf.interactor

import android.content.Context
import app.quranhub.core.data.local.dao.AyaDao
import app.quranhub.core.data.local.dao.BookmarkDao
import app.quranhub.core.data.local.dao.NoteDao
import app.quranhub.core.data.local.db.MushafDatabase
import app.quranhub.core.data.local.db.UserDatabase
import app.quranhub.core.data.local.entity.Aya
import app.quranhub.core.data.local.entity.AyaBookmark
import app.quranhub.core.data.local.entity.BookmarkType
import app.quranhub.core.data.local.entity.Note
import app.quranhub.core.data.model.BookmarkModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class QuranPageInteractorImp @JvmOverloads constructor(
    context: Context,
    private val ayaDao: AyaDao = MushafDatabase.getInstance(context).ayaDao,
    private val bookmarkDao: BookmarkDao = UserDatabase.getInstance(context).bookmarkDao,
    private val noteDao: NoteDao = UserDatabase.getInstance(context).noteDao
) : QuranPageInteractor {

    override suspend fun getPageAyaWithPrevious(pageNumber: Int, ayaId: Int): Pair<Aya?, Aya?> =
        withContext(Dispatchers.IO) {
            val currentAya = ayaDao.getPageAya(pageNumber, ayaId)
            val previousAya = ayaDao.getPageAya(pageNumber, ayaId - 1)
            currentAya to previousAya
        }

    override suspend fun getPageAyas(page: Int): List<Aya> {
        return ayaDao.getAllInPage(page)
    }

    override suspend fun getBookmarkType(ayaId: Int): BookmarkModel? {
        return bookmarkDao.getBookmarkType(ayaId)
    }

    override suspend fun insertAyaBookmark(ayaBookmark: AyaBookmark) {
        withContext(Dispatchers.IO) {
            bookmarkDao.insertAyaBookmark(ayaBookmark)
        }
    }

    override suspend fun removeBookmark(ayaId: Int) {
        withContext(Dispatchers.IO) {
            bookmarkDao.deleteAyaBookmark(ayaId)
        }
    }

    override suspend fun addNote(note: Note) {
        withContext(Dispatchers.IO) {
            noteDao.insertNote(note)
        }
    }

    override suspend fun checkAyaNote(ayaId: Int): Note? {
        return noteDao.getAyaNote(ayaId)
    }

    override suspend fun getBookmarkTypes(): List<BookmarkType> {
        return bookmarkDao.getAllBookmarkTypes()
    }

    override suspend fun insertCustomBookmark(currentAya: Aya, type: BookmarkType) {
        withContext(Dispatchers.IO) {
            bookmarkDao.insertBookmarkType(type)
            bookmarkDao.insertAyaBookmark(
                AyaBookmark(currentAya.id, type.typeId, currentAya)
            )
        }
    }
}
