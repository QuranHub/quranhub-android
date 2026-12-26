package app.quranhub.core.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import app.quranhub.core.data.local.entity.TranslationBook
import kotlinx.coroutines.flow.Flow

@Dao
interface TranslationBookDao {
    @Query("SELECT * FROM TranslationBook")
    suspend fun getAll(): List<TranslationBook>

    @Query("SELECT * FROM TranslationBook WHERE language=:langCode")
    fun getByLanguage(langCode: String?): Flow<List<TranslationBook>>

    @Query("SELECT * FROM TranslationBook WHERE id=:id")
    suspend fun findById(id: String?): TranslationBook?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(translationBook: TranslationBook)

    @Delete
    suspend fun delete(translationBook: TranslationBook)
}