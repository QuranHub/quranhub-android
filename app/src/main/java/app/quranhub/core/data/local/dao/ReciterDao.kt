package app.quranhub.core.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import app.quranhub.core.data.local.entity.Reciter

@Dao
interface ReciterDao {
    @Query(
        "SELECT DISTINCT s.id, s.name, s.nationality, s.audio_base_url FROM Reciter as s JOIN ReciterRecitation as sr " +
                "ON s.id=sr.reciter_id WHERE sr.recitation_id=:recitationId"
    )
    suspend fun getAllForRecitation(recitationId: Int): List<Reciter>

    @Query("SELECT * FROM Reciter Where id=:reciterId")
    suspend fun getById(reciterId: String?): Reciter?

    @Upsert
    suspend fun save(reciters: List<Reciter>)
}