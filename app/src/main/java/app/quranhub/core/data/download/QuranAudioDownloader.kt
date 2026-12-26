package app.quranhub.core.data.download

import androidx.sqlite.SQLiteException
import app.quranhub.core.data.Constants
import app.quranhub.core.data.audio.QuranAudioDownloadUtils
import app.quranhub.core.data.audio.QuranAudioFileUtils
import app.quranhub.core.data.download.QuranAudioDownloader.Result
import app.quranhub.core.data.local.dao.AyaDao
import app.quranhub.core.data.local.dao.QuranAudioDao
import app.quranhub.core.data.local.dao.ReciterRecitationDao
import app.quranhub.core.data.local.entity.QuranAudio
import app.quranhub.core.data.model.AyaPosition
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.flatMapMerge
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.takeWhile
import timber.log.Timber
import java.io.File
import java.io.IOException

/**
 * Runs [attempt] until it completes. Gives up after [MAX_FRUITLESS_ATTEMPTS] in a row that got nothing,
 * as the downloads queued behind this one wait for it.
 */
internal suspend fun retryDownload(isOnline: () -> Boolean, attempt: suspend () -> Result): DownloadEnd {
    var fruitless = 0
    while (true) {
        val result = try {
            attempt()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Audio download failed")
            Result.GOT_NOTHING
        }
        fruitless = if (result == Result.GOT_NOTHING) fruitless + 1 else 0
        if (result == Result.COMPLETE) return DownloadEnd.COMPLETE
        if (!isOnline()) return DownloadEnd.OFFLINE
        if (fruitless == MAX_FRUITLESS_ATTEMPTS) return DownloadEnd.GAVE_UP
        delay(RETRY_DELAY * maxOf(fruitless, 1))
    }
}

/** How [retryDownload] ended; an [OFFLINE] download has to go on once there is a network. */
internal enum class DownloadEnd { COMPLETE, GAVE_UP, OFFLINE }

private const val MAX_FRUITLESS_ATTEMPTS = 6
private val RETRY_DELAY = 10.seconds

/** Downloads a reciter's ayas into [filesDir], with a row for each file. */
class QuranAudioDownloader(
    private val ayaDao: AyaDao,
    private val reciterRecitationDao: ReciterRecitationDao,
    private val quranAudioDao: QuranAudioDao,
    private val files: FileDownloader,
    private val filesDir: File,
) {
    /** What an attempt achieved; [COMPLETE] also when the user deleted the reciter meanwhile. */
    enum class Result { COMPLETE, GOT_SOME, GOT_NOTHING }

    private enum class Outcome { SAVED, ALREADY_THERE, FAILED, RECITER_DELETED }

    /** Downloads what is missing of [suraId], or of the whole Quran when it is null. */
    @OptIn(ExperimentalCoroutinesApi::class)
    suspend fun download(reciterRecitationId: Int, suraId: Int?, onProgress: suspend (percent: Int) -> Unit): Result {
        val (_, recitationId, reciterId) =
            reciterRecitationDao.findById(reciterRecitationId) ?: return Result.COMPLETE
        val saved = quranAudioDao.getAyaIds(reciterRecitationId).toSet()
        val ayas = ayaDao.getPositions(suraId)
        val dir = QuranAudioFileUtils.getLocalRelativeDirPath(recitationId, reciterId)

        suspend fun download(aya: AyaPosition): Outcome {
            val url = QuranAudioDownloadUtils.getDownloadUrlPath(recitationId, reciterId, aya.sura, aya.suraAya)
            if (url == null) {
                Timber.w("No audio of $reciterId in recitation $recitationId")
                return Outcome.ALREADY_THERE
            }
            val path = dir + url.substringAfterLast('/')
            val file = File(filesDir.path + path)
            val fetch = !file.exists()
            if (fetch) {
                try {
                    files.download(Constants.STATIC_FILES_BASE_URL + url, file) {}
                } catch (e: IOException) {
                    Timber.w(e, "Failed to download aya ${aya.id}")
                    return Outcome.FAILED
                }
            }
            if (aya.id in saved && !fetch) return Outcome.ALREADY_THERE
            // Its sura may have been deleted since.
            if (aya.id in saved && aya.id in quranAudioDao.getAyaIds(reciterRecitationId)) return Outcome.SAVED
            try {
                quranAudioDao.insert(
                    QuranAudio(
                        page = aya.page, sura = aya.sura, aya = aya.suraAya, ayaId = aya.id, filePath = path,
                        sheikhRecitationId = reciterRecitationId,
                    )
                )
            } catch (e: SQLiteException) {
                if (reciterRecitationDao.findById(reciterRecitationId) != null) throw e
                return Outcome.RECITER_DELETED
            }
            return Outcome.SAVED
        }

        var done = 0
        var added = 0
        var failed = 0
        var failedInARow = 0
        ayas.asFlow()
            .flatMapMerge(PARALLEL_DOWNLOADS) { aya -> flow { emit(download(aya)) } }
            .takeWhile { outcome ->
                failedInARow = if (outcome == Outcome.FAILED) failedInARow + 1 else 0
                outcome != Outcome.RECITER_DELETED && failedInARow < MAX_FAILED_IN_A_ROW
            }
            .collect { outcome ->
                done++
                if (outcome == Outcome.FAILED) failed++
                if (outcome == Outcome.SAVED) added++
                val percent = done * 100 / ayas.size
                if (percent != (done - 1) * 100 / ayas.size) onProgress(percent)
            }
        if (reciterRecitationDao.findById(reciterRecitationId) == null) {
            // Ayas that finished after the deletion left files that no row knows of.
            File(filesDir.path + dir).deleteRecursively()
            return Result.COMPLETE
        }
        return when {
            failed == 0 -> Result.COMPLETE
            added > 0 -> Result.GOT_SOME
            else -> Result.GOT_NOTHING
        }
    }

    private companion object {
        const val PARALLEL_DOWNLOADS = 4

        /** The server is out of reach by then, and each further file would wait for its timeout. */
        const val MAX_FAILED_IN_A_ROW = 10
    }
}
