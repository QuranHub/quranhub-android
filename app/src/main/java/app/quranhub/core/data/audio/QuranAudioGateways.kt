package app.quranhub.core.data.audio

import android.content.Context
import app.quranhub.core.data.local.db.MushafDatabase
import app.quranhub.core.data.local.db.UserDatabase
import app.quranhub.core.data.local.entity.Reciter
import app.quranhub.core.data.model.SuraAudioCount
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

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

    /** The reciters with audio of [recitationId], each with its suras and whether all of their ayas are there. */
    fun downloadedSuras(recitationId: Int): Flow<Map<String, Map<Int, Boolean>>>
}

class RoomAudioDownloadsStore(private val context: Context) : AudioDownloadsStore {
    private val database get() = UserDatabase.getInstance(context)

    override suspend fun recitersForRecitation(recitationId: Int): List<Reciter> =
        database.reciterDao.getAllForRecitation(recitationId)

    override suspend fun saveReciters(reciters: List<Reciter>) = database.reciterDao.save(reciters)

    override fun downloadedSuras(recitationId: Int): Flow<Map<String, Map<Int, Boolean>>> = flow {
        val ayasInSura = MushafDatabase.getInstance(context).suraDao.getSuraVersesNumber().associate { it.id to it.ayas }
        emitAll(database.quranAudioDao.countAyasBySura(recitationId).map { it.byReciter(ayasInSura) })
    }.distinctUntilChanged()
}

/** Each reciter's suras, and whether they have as many ayas as in [ayasInSura]. */
internal fun List<SuraAudioCount>.byReciter(ayasInSura: Map<Int, Int>): Map<String, Map<Int, Boolean>> =
    groupBy { it.reciterId }
        .mapValues { (_, suras) -> suras.associate { it.sura to (it.ayas == ayasInSura[it.sura]) } }
