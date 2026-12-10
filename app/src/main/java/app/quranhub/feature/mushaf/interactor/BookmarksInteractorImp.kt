package app.quranhub.feature.mushaf.interactor

import android.content.Context
import app.quranhub.core.data.local.dao.BookmarkDao
import app.quranhub.core.data.local.dao.HizbQuarterDao
import app.quranhub.core.data.local.db.MushafDatabase
import app.quranhub.core.data.local.db.UserDatabase
import app.quranhub.core.data.local.entity.AyaBookmark
import app.quranhub.core.data.local.entity.BookmarkType
import app.quranhub.core.data.model.HizbQuarterDataModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class BookmarksInteractorImp @JvmOverloads constructor(
    context: Context,
    private val bookmarkDao: BookmarkDao =
        UserDatabase.getInstance(context.applicationContext).bookmarkDao,
    private val hizbQuarterDao: HizbQuarterDao =
        MushafDatabase.getInstance(context.applicationContext).hizbQuarterDao
) : BookmarksInteractor {

    override suspend fun getBookmarks(): List<AyaBookmark> {
        return bookmarkDao.getAllBookmarks()
    }

    override suspend fun getBookmarkTypes(): List<BookmarkType> {
        return bookmarkDao.getAllBookmarkTypes()
    }

    override suspend fun getHizbQuarterForAya(ayaId: Int): HizbQuarterDataModel? {
        return hizbQuarterDao.getHizbQuarterDataModelForAya(ayaId)
    }

    override suspend fun deleteBookmark(bookmarkId: Int) {
        withContext(Dispatchers.IO) {
            bookmarkDao.deleteAyaBookmark(bookmarkId)
        }
    }

    override suspend fun changeBookmarkType(bookmarkId: Int, bookmarkTypeId: Int) {
        withContext(Dispatchers.IO) {
            bookmarkDao.changeAyaBookmarkType(bookmarkId, bookmarkTypeId)
        }
    }
}
