package app.quranhub.core.data.download

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import app.quranhub.core.data.local.db.UserDatabase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map

/** The queue of Quran audio downloads. */
interface QuranAudioDownloads {
    /** Emits when the last download of the queue ends, whether or not it got every aya. */
    val finished: Flow<Unit>

    /** Queues [reciterId]'s audio of [suraId], or of the whole Quran when it is null. The reciter must be stored. */
    suspend fun download(recitationId: Int, reciterId: String, suraId: Int? = null)
}

/** Emits each time a running queue, true in this flow, comes to its end. */
internal fun Flow<Boolean>.ends(): Flow<Unit> =
    distinctUntilChanged().dropWhile { running -> !running }.filter { running -> !running }.map { }

class QuranAudioDownloadQueue(private val context: Context) : QuranAudioDownloads {

    private val workManager get() = WorkManager.getInstance(context)

    override val finished: Flow<Unit>
        get() = workManager.getWorkInfosForUniqueWorkFlow(QUEUE)
            .map { queue -> queue.any { !it.state.isFinished } }
            .ends()

    override suspend fun download(recitationId: Int, reciterId: String, suraId: Int?) {
        val id = UserDatabase.getInstance(context).reciterRecitationDao.getOrInsert(recitationId, reciterId)
        QuranAudioDownloadWorker.hideFailed(context, recitationId, reciterId, suraId)
        val request = OneTimeWorkRequestBuilder<QuranAudioDownloadWorker>()
            .setInputData(QuranAudioDownloadWorker.input(id, suraId))
            .asDownload()
            .build()
        // One at a time: two downloads of the same aya would write the same file.
        workManager.enqueueUniqueWork(QUEUE, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
    }

    /** Drops every download of the queue; what they already saved stays. */
    fun cancel() {
        workManager.cancelUniqueWork(QUEUE)
    }

    private companion object {
        const val QUEUE = "quran-audio"
    }
}
