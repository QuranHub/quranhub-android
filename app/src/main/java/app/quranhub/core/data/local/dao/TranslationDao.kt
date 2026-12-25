package app.quranhub.core.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import app.quranhub.core.data.local.entity.Translation

@Dao
interface TranslationDao {
    @Query("SELECT * FROM translation where `sura`=:suraNumber")
    suspend fun getAyasTafseer(suraNumber: Int): List<Translation>

    @Query("SELECT text FROM translation WHERE `index`=:index")
    suspend fun findByIndex(index: Int): String?
}