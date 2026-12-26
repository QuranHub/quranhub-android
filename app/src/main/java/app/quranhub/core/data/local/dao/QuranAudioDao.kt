package app.quranhub.core.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import app.quranhub.core.data.local.entity.QuranAudio
import app.quranhub.core.data.local.entity.RecordedAya
import app.quranhub.core.data.model.SuraAudioCount
import kotlinx.coroutines.flow.Flow

@Dao
interface QuranAudioDao {
    @Query(
        "SELECT q.* FROM QuranAudio as q JOIN ReciterRecitation as sr " +
                "ON q.sheikh_recitation_id=sr.id WHERE recitation_id=:recitationId " +
                "AND reciter_id=:reciterId AND sura=:suraId"
    )
    suspend fun getForSura(recitationId: Int, reciterId: String?, suraId: Int): List<QuranAudio>

    @Query(
        "SELECT sr.reciter_id AS reciterId, q.sura, COUNT(DISTINCT q.aya_id) AS ayas " +
                "FROM QuranAudio as q JOIN ReciterRecitation as sr ON q.sheikh_recitation_id=sr.id " +
                "WHERE sr.recitation_id=:recitationId GROUP BY sr.reciter_id, q.sura"
    )
    fun countAyasBySura(recitationId: Int): Flow<List<SuraAudioCount>>

    @Query("SELECT aya_id FROM QuranAudio WHERE sheikh_recitation_id=:reciterRecitationId")
    suspend fun getAyaIds(reciterRecitationId: Int): List<Int>

    @Insert
    suspend fun insert(vararg quranAudios: QuranAudio)

    @Query(
        "DELETE FROM QuranAudio WHERE sura=:suraId AND sheikh_recitation_id IN " +
                "(SELECT id FROM ReciterRecitation WHERE recitation_id=:recitationId AND reciter_id=:reciterId)"
    )
    suspend fun deleteForSura(recitationId: Int, reciterId: String?, suraId: Int)

    @Query("DELETE FROM QuranAudio")
    suspend fun deleteAll()

    @Query(
        "SELECT QuranAudio.file_path from QuranAudio join ReciterRecitation " +
                "on QuranAudio.sheikh_recitation_id=ReciterRecitation.id " +
                "and QuranAudio.aya_id=:ayaId " +
                "and ReciterRecitation.recitation_id=:recitation " +
                "and ReciterRecitation.reciter_id=:sheikh"
    )
    suspend fun getAyaAudioPath(ayaId: Int, recitation: Int, sheikh: String?): String?

    @Query("select recorderPath from ayarecorder where ayaId=:ayaId and recitation=:recitation")
    suspend fun getAyaRecorderPath(ayaId: Int, recitation: Int): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAyaRecorder(recorder: RecordedAya)

    @Query("delete from AyaRecorder where ayaId=:ayaId and recitation=:recitation")
    suspend fun deleteAyaVoiceRecorder(ayaId: Int, recitation: Int)
}