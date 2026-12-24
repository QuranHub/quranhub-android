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

class QuranPageInteractorImp @JvmOverloads constructor(
    context: Context,
    private val ayaDao: AyaDao = MushafDatabase.getInstance(context).ayaDao,
    private val bookmarkDao: BookmarkDao = UserDatabase.getInstance(context).bookmarkDao,
    private val noteDao: NoteDao = UserDatabase.getInstance(context).noteDao
) : QuranPageInteractor {

    override suspend fun getPageAyas(page: Int): List<Aya> {
        return ayaDao.getAllInPage(page)
    }

    override suspend fun getBookmarkType(ayaId: Int): BookmarkModel? {
        return bookmarkDao.getBookmarkType(ayaId)
    }

    override suspend fun insertAyaBookmark(ayaBookmark: AyaBookmark) {
        bookmarkDao.insertAyaBookmark(ayaBookmark)
    }

    override suspend fun removeBookmark(ayaId: Int) {
        bookmarkDao.deleteAyaBookmark(ayaId)
    }

    override suspend fun addNote(note: Note) {
        noteDao.insertNote(note)
    }

    override suspend fun checkAyaNote(ayaId: Int): Note? {
        return noteDao.getAyaNote(ayaId)
    }

    override suspend fun getBookmarkTypes(): List<BookmarkType> {
        return bookmarkDao.getAllBookmarkTypes()
    }

    override suspend fun insertCustomBookmark(currentAya: Aya, type: BookmarkType) {
        bookmarkDao.insertBookmarkType(type)
        bookmarkDao.insertAyaBookmark(
            AyaBookmark(currentAya.id, type.typeId, currentAya)
        )
    }
}
