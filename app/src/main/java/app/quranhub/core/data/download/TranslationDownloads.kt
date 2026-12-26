package app.quranhub.core.data.download

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import app.quranhub.core.data.local.db.UserDatabase
import app.quranhub.core.data.local.entity.TranslationBook
import app.quranhub.core.data.util.NetworkUtil
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import timber.log.Timber
import java.io.IOException

/** A translation book that downloads, is [waiting] for a connection, or [failed] to download. */
data class TranslationDownload(
    val bookId: String,
    val percent: Int,
    val failed: Boolean = false,
    val waiting: Boolean = false,
) {
    companion object {
        const val UNKNOWN_PERCENT = -1
    }
}

/** Downloads translation books; a book is stored once it is complete. */
interface TranslationDownloads {
    val downloads: Flow<List<TranslationDownload>>

    fun start(book: TranslationBook)

    fun cancel(bookId: String)
}

class TranslationDownloadJobs(private val context: Context) : TranslationDownloads {

    private val workManager get() = WorkManager.getInstance(context)

    override val downloads: Flow<List<TranslationDownload>>
        get() = translationDownloads(workManager.getWorkInfosByTagFlow(TAG), NetworkUtil.networkAvailability(context))

    override fun start(book: TranslationBook) {
        val request = OneTimeWorkRequestBuilder<TranslationDownloadWorker>()
            .setInputData(TranslationDownloadWorker.input(book))
            .asDownload()
            .addTag(TAG)
            .addTag(workName(book.id))
            .build()
        workManager.enqueueUniqueWork(workName(book.id), ExistingWorkPolicy.KEEP, request)
    }

    override fun cancel(bookId: String) {
        workManager.cancelUniqueWork(workName(bookId))
    }

    private companion object {
        const val TAG = "translation"
    }
}

private const val NAME_PREFIX = "translation:"

internal fun workName(bookId: String) = NAME_PREFIX + bookId

internal fun translationDownloads(works: Flow<List<WorkInfo>>, online: Flow<Boolean>): Flow<List<TranslationDownload>> =
    combine(works, online) { infos, isOnline -> infos.mapNotNull { it.toTranslationDownload(isOnline) } }.distinctUntilChanged()

/** Null once the book is stored or its download was cancelled. */
internal fun WorkInfo.toTranslationDownload(online: Boolean): TranslationDownload? {
    val failed = state == WorkInfo.State.FAILED
    if (state.isFinished && !failed) return null
    val bookId = tags.first { it.startsWith(NAME_PREFIX) }.removePrefix(NAME_PREFIX)
    // Work is also enqueued just before it starts and between two attempts.
    val waiting = state == WorkInfo.State.ENQUEUED && !online
    return TranslationDownload(bookId, TranslationDownloadWorker.percent(progress), failed, waiting)
}

class TranslationDownloadWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val book = book(inputData)
        try {
            OkHttpFileDownloader().download(
                book.fileDownloadPath, applicationContext.getDatabasePath(book.databaseName)
            ) { percent -> setProgressAsync(workDataOf(KEY_PERCENT to percent)) }
        } catch (e: IOException) {
            Timber.w(e, "Failed to download translation ${book.id}")
            val online = NetworkUtil.isNetworkAvailable(applicationContext)
            return if (canRetry(runAttemptCount, MAX_RETRIES, online)) Result.retry() else Result.failure()
        }
        UserDatabase.getInstance(applicationContext).translationBookDao.insert(book)
        return Result.success()
    }

    companion object {
        private const val KEY_ID = "id"
        private const val KEY_NAME = "name"
        private const val KEY_AUTHOR = "author"
        private const val KEY_LANGUAGE = "language"
        private const val KEY_URL = "url"
        private const val KEY_DATABASE = "database"
        private const val KEY_PERCENT = "percent"
        private const val MAX_RETRIES = 2

        fun percent(progress: Data) = progress.getInt(KEY_PERCENT, TranslationDownload.UNKNOWN_PERCENT)

        fun input(book: TranslationBook): Data = workDataOf(
            KEY_ID to book.id,
            KEY_NAME to book.name,
            KEY_AUTHOR to book.author,
            KEY_LANGUAGE to book.language,
            KEY_URL to book.fileDownloadPath,
            KEY_DATABASE to book.databaseName,
        )

        private fun book(input: Data) = TranslationBook(
            id = input.getString(KEY_ID)!!,
            name = input.getString(KEY_NAME)!!,
            author = input.getString(KEY_AUTHOR)!!,
            language = input.getString(KEY_LANGUAGE)!!,
            fileDownloadPath = input.getString(KEY_URL)!!,
            databaseName = input.getString(KEY_DATABASE)!!,
            downloadStatus = NetworkUtil.STATUS_DOWNLOADED,
            downloadLevelPercentage = 100,
        )
    }
}
