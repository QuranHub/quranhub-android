package app.quranhub.core.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import app.quranhub.core.data.local.entity.ReciterRecitation

@Dao
interface ReciterRecitationDao {
    @Query("SELECT * FROM ReciterRecitation WHERE recitation_id=:recitationId AND reciter_id=:reciterId")
    suspend operator fun get(recitationId: Int, reciterId: String?): ReciterRecitation?

    @Query("SELECT * FROM ReciterRecitation WHERE id=:id")
    suspend fun findById(id: Int): ReciterRecitation?

    @Query(
        "SELECT COUNT(DISTINCT sr.reciter_id) FROM ReciterRecitation as sr JOIN QuranAudio as q " +
                "ON sr.id=q.sheikh_recitation_id WHERE sr.recitation_id=:recitationId"
    )
    suspend fun getNumOfRecitersWithDownloads(recitationId: Int): Int

    @Insert
    suspend fun insert(reciterRecitation: ReciterRecitation): Long

    /** The id of the reciter's row for this recitation, which is added when there is none. */
    @Transaction
    suspend fun getOrInsert(recitationId: Int, reciterId: String): Int =
        get(recitationId, reciterId)?.id
            ?: insert(ReciterRecitation(recitationId = recitationId, reciterId = reciterId)).toInt()

    @Query("DELETE FROM ReciterRecitation WHERE recitation_id=:recitationId AND reciter_id=:reciterId")
    suspend fun delete(recitationId: Int, reciterId: String?)

    @Query("DELETE FROM ReciterRecitation WHERE recitation_id=:recitationId")
    suspend fun deleteForRecitation(recitationId: Int)
}
