package app.quranhub.core.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import app.quranhub.core.data.local.entity.Reciter
import app.quranhub.core.data.local.entity.ReciterRecitation

@Dao
interface ReciterRecitationDao {
    @Query("SELECT * FROM ReciterRecitation WHERE recitation_id=:recitationId AND reciter_id=:reciterId")
    suspend operator fun get(recitationId: Int, reciterId: String?): ReciterRecitation?

    @Query("SELECT id FROM ReciterRecitation WHERE recitation_id=:recitationId AND reciter_id=:sheikhId")
    suspend fun getSheikhRecitationId(recitationId: Int, sheikhId: String?): Int

    @Query(
        "SELECT COUNT(DISTINCT sr.reciter_id) FROM ReciterRecitation as sr JOIN QuranAudio as q " +
                "ON sr.id=q.sheikh_recitation_id WHERE sr.recitation_id=:recitationId"
    )
    suspend fun getNumOfRecitersWithDownloads(recitationId: Int): Int

    @Query(
        "SELECT DISTINCT sura FROM Reciter as s JOIN ReciterRecitation as sr JOIN QuranAudio as q " +
                "ON s.id=sr.reciter_id AND sr.id=q.sheikh_recitation_id WHERE sr.recitation_id=:recitationId " +
                "AND s.id=:reciterId"
    )
    suspend fun getSurasIdsForReciterInRecitation(recitationId: Int, reciterId: String?): List<Int>

    @Insert
    suspend fun insert(reciterRecitation: ReciterRecitation)

    @Query("DELETE FROM ReciterRecitation WHERE recitation_id=:recitationId AND reciter_id=:reciterId")
    suspend fun delete(recitationId: Int, reciterId: String?)

    @Query("DELETE FROM ReciterRecitation WHERE recitation_id=:recitationId")
    suspend fun deleteForRecitation(recitationId: Int)
}
