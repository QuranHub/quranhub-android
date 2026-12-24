package app.quranhub.core.data.util

import android.content.Context
import app.quranhub.core.data.local.db.UserDatabase
import app.quranhub.core.data.local.entity.Reciter
import app.quranhub.core.data.service.QuranAudioDownloaderService

/**
 * Small seams over the static, Android/Room-backed audio helpers so the download-related
 * ViewModels can run against fakes in plain JVM tests. The `*Impl` classes just delegate to
 * the existing helpers.
 */

/** Registers a reciter's recitation locally and starts the audio download service. */
interface QuranAudioDownloads {
    suspend fun registerReciterRecitation(recitationId: Int, reciterId: String)
    fun downloadSura(recitationId: Int, reciterId: String, suraId: Int)
    fun downloadQuran(recitationId: Int, reciterId: String)
}

class QuranAudioDownloadsImpl(private val context: Context) : QuranAudioDownloads {
    override suspend fun registerReciterRecitation(recitationId: Int, reciterId: String) =
        QuranAudioDownloadUtils.registerReciterRecitation(context, recitationId, reciterId)

    override fun downloadSura(recitationId: Int, reciterId: String, suraId: Int) =
        QuranAudioDownloaderService.downloadSura(context, recitationId, reciterId, suraId)

    override fun downloadQuran(recitationId: Int, reciterId: String) =
        QuranAudioDownloaderService.downloadQuran(context, recitationId, reciterId)
}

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
    suspend fun reciterById(reciterId: String): Reciter?
    suspend fun insertReciter(reciter: Reciter)
    suspend fun downloadedSuraIds(recitationId: Int, reciterId: String): List<Int>
    suspend fun downloadedRecitersCount(recitationId: Int): Int
    suspend fun hasDownloadedAudio(recitationId: Int, reciterId: String, suraId: Int): Boolean
}

class RoomAudioDownloadsStore(private val context: Context) : AudioDownloadsStore {
    private val database get() = UserDatabase.getInstance(context)

    override suspend fun recitersForRecitation(recitationId: Int): List<Reciter> =
        database.reciterDao.getAllForRecitation(recitationId)

    override suspend fun reciterById(reciterId: String): Reciter? =
        database.reciterDao.getById(reciterId)

    override suspend fun insertReciter(reciter: Reciter) = database.reciterDao.insert(reciter)

    override suspend fun downloadedSuraIds(recitationId: Int, reciterId: String): List<Int> =
        database.reciterRecitationDao.getSurasIdsForReciterInRecitation(recitationId, reciterId)

    override suspend fun downloadedRecitersCount(recitationId: Int): Int =
        database.reciterRecitationDao.getNumOfRecitersWithDownloads(recitationId)

    override suspend fun hasDownloadedAudio(recitationId: Int, reciterId: String, suraId: Int): Boolean =
        database.quranAudioDao.getForSura(recitationId, reciterId, suraId).isNotEmpty()
}
