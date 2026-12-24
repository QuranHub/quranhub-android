package app.quranhub.core.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import app.quranhub.core.data.local.entity.QuranSubject

@Dao
interface QuranSubjectDao {
    @Query("SELECT * FROM QuranSubject")
    suspend fun getAll(): List<QuranSubject>
}