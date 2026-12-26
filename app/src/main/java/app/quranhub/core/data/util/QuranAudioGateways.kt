package app.quranhub.core.data.util

import android.content.Context
import app.quranhub.core.data.local.db.MushafDatabase
import app.quranhub.core.data.local.db.UserDatabase
import app.quranhub.core.data.local.entity.Reciter

/**
 * Small seams over the static, Android/Room-backed audio helpers so the download-related
 * ViewModels can run against fakes in plain JVM tests. The `*Impl` classes just delegate to
 * the existing helpers.
 */

/** Deletes downloaded audio files and their database rows. */
interface QuranAudioDeletion {
    suspend fun deleteRecitation(recitationId: Int)
    suspend fun deleteReciter(recitationId: Int, reciterId: String)
    suspend fun deleteSura(recitationId: Int, reciterId: String, suraId: Int)
}

class QuranAudioDeletionImpl(private val context: Context) : QuranAudioDeletion {
    override suspend fun deleteRecitation(recitationId: Int) =
        QuranAudioDeleteUtils.deleteRecitationAudio(context, recitationId)

    override suspend fun deleteReciter(recitationId: Int, reciterId: String) =
        QuranAudioDeleteUtils.deleteReciterAudio(context, recitationId, reciterId)

    override suspend fun deleteSura(recitationId: Int, reciterId: String, suraId: Int) =
        QuranAudioDeleteUtils.deleteSuraAudio(context, recitationId, reciterId, suraId)
}

/** The user-database queries the downloads screens and the reciter picker need. */
interface AudioDownloadsStore {
    suspend fun recitersForRecitation(recitationId: Int): List<Reciter>
    suspend fun saveReciters(reciters: List<Reciter>)

    /** The suras with audio, each with whether all of its ayas are there. */
    suspend fun downloadedSuras(recitationId: Int, reciterId: String): Map<Int, Boolean>
    suspend fun downloadedRecitersCount(recitationId: Int): Int
}

class RoomAudioDownloadsStore(private val context: Context) : AudioDownloadsStore {
    private val database get() = UserDatabase.getInstance(context)

    override suspend fun recitersForRecitation(recitationId: Int): List<Reciter> =
        database.reciterDao.getAllForRecitation(recitationId)

    override suspend fun saveReciters(reciters: List<Reciter>) = database.reciterDao.save(reciters)

    override suspend fun downloadedSuras(recitationId: Int, reciterId: String): Map<Int, Boolean> {
        val ayasInSura = MushafDatabase.getInstance(context).suraDao.getSuraVersesNumber().associate { it.id to it.ayas }
        return database.quranAudioDao.countAyasBySura(recitationId, reciterId)
            .associate { it.sura to (it.ayas == ayasInSura[it.sura]) }
    }

    override suspend fun downloadedRecitersCount(recitationId: Int): Int =
        database.reciterRecitationDao.getNumOfRecitersWithDownloads(recitationId)
}
