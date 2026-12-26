package app.quranhub.core.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import app.quranhub.core.data.local.entity.Reciter

@Dao
interface ReciterDao {
    @Query(
        "SELECT s.id, s.name, s.nationality, s.audio_base_url FROM Reciter as s JOIN ReciterRecitation as sr " +
                "ON s.id=sr.reciter_id WHERE sr.recitation_id=:recitationId"
    )
    suspend fun getAllForRecitation(recitationId: Int): List<Reciter>

    @Query("SELECT * FROM Reciter Where id=:reciterId")
    suspend fun getById(reciterId: String?): Reciter?

    @Insert
    suspend fun insert(vararg reciters: Reciter)
}