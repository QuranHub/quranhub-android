package app.quranhub.core.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import app.quranhub.core.data.local.entity.AyaBookmark
import app.quranhub.core.data.local.entity.BookmarkType
import app.quranhub.core.data.model.BookmarkModel

@Dao
interface BookmarkDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertBookmarkType(bookmarkType: BookmarkType)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAyaBookmark(ayaBookmark: AyaBookmark)

    @Query("select * from AyaBookmark")
    suspend fun getAllBookmarks(): List<AyaBookmark>

    @Query("select AyaBookmark.bookmarkTypeId, BookmarkType.colorIndex from AyaBookmark join BookmarkType on AyaBookmark.bookmarkTypeId=BookmarkType.typeId where bookmarkId=:id")
    suspend fun getBookmarkType(id: Int): BookmarkModel?

    @Query("delete from AyaBookmark where bookmarkId=:id")
    suspend fun deleteAyaBookmark(id: Int)

    @Query("UPDATE AyaBookmark SET bookmarkTypeId=:bookmarkTypeId WHERE bookmarkId=:bookmarkId")
    suspend fun changeAyaBookmarkType(bookmarkId: Int, bookmarkTypeId: Int)

    @Query("select * from BookmarkType")
    suspend fun getAllBookmarkTypes(): List<BookmarkType>
}