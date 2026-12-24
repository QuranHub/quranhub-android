package app.quranhub.core.data.service

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.core.content.ContextCompat
import app.quranhub.R
import app.quranhub.core.data.Constants
import app.quranhub.core.data.local.db.MushafDatabase
import app.quranhub.core.data.local.db.UserDatabase
import app.quranhub.core.data.local.entity.QuranAudio
import app.quranhub.prdownloader_service.DownloadRequestInfo
import app.quranhub.prdownloader_service.PRDownloaderService
import app.quranhub.core.common.util.LocaleUtils
import app.quranhub.core.common.flowholder.DownloadFinishedHolder
import app.quranhub.core.data.util.QuranAudioDownloadUtils
import app.quranhub.core.data.util.QuranAudioFileUtils
import com.downloader.Error
import com.downloader.Progress
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import timber.log.Timber

/**
 * `PRDownloaderService` for Quran audio files.
 *
 *
 * To start this service use one of [QuranAudioDownloaderService.downloadSura]
 * , [QuranAudioDownloaderService.downloadQuran] or
 * [QuranAudioDownloaderService.downloadAyaRange].
 *
 *
 *
 * You can collect [DownloadFinishedHolder.finished] to get notified when all
 * the downloads finish, either successfully or unsuccessfully, and this service stops.
 *
 *
 * @author Abdallah Abdelazim
 * @see PRDownloaderService
 */
class QuranAudioDownloaderService : PRDownloaderService() {

    override fun provideDownloadRequestInfos(startIntent: Intent): Array<DownloadRequestInfo> {
        val startAyaId = startIntent.getIntExtra(EXTRA_START_AYA_ID, -1)
        val endAyaId = startIntent.getIntExtra(EXTRA_END_AYA_ID, -1)
        val recitationId = startIntent.getIntExtra(EXTRA_RECITATION_ID, -1)
        val reciterId = startIntent.getStringExtra(EXTRA_RECITER_ID)
        if (startAyaId == -1 || endAyaId == -1 || recitationId == -1 || reciterId == null) {
            Timber.e("Missing intent extras; QuranAudioDownloaderService needs start/end aya, recitation and reciter ids")
            return emptyArray()
        }
        val dirPath = QuranAudioFileUtils.getLocalDirPath(this, recitationId, reciterId)
        if (dirPath == null) {
            // External storage unavailable (or bad ids): nothing can be saved, so start no
            // downloads; PRDownloaderService stops itself when the list is empty.
            Timber.w("Audio dir unavailable; skipping download of ayas $startAyaId..$endAyaId")
            return emptyArray()
        }
        val ayaDao = MushafDatabase.getInstance(this).ayaDao
        val downloadRequestInfos: MutableList<DownloadRequestInfo> = ArrayList()
        for (ayaId in startAyaId..endAyaId) {
            val aya = runBlocking { ayaDao.findAyaById(ayaId) }
            if (aya == null) {
                Timber.w("No aya with id $ayaId; skipping its download")
                continue
            }
            val urlPath = QuranAudioDownloadUtils.getDownloadUrlPath(
                recitationId, reciterId, aya.sura, aya.suraAya
            )
            if (urlPath == null) {
                Timber.w("No download URL for recitation $recitationId, reciter $reciterId, aya $ayaId; skipping download of ayas $startAyaId..$endAyaId")
                return emptyArray()
            }
            val extraInfo = Bundle()
            extraInfo.putInt(DRI_EXTRA_INFO_AYA_ID, ayaId)
            extraInfo.putInt(DRI_EXTRA_INFO_RECITATION_ID, recitationId)
            extraInfo.putString(DRI_EXTRA_INFO_RECITER_ID, reciterId)
            downloadRequestInfos.add(
                DownloadRequestInfo.Builder(urlPath, true)
                    .setDirPath(dirPath)
                    .setExtraInfo(extraInfo)
                    .build()
            )
        }
        return downloadRequestInfos.toTypedArray()
    }

    override fun onCreate() {
        LocaleUtils.initAppLanguage(this)
        super.onCreate()
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleUtils.initAppLanguage(newBase))
    }

    override fun onStart() {
        Timber.d("onStart")
        init(
            Constants.STATIC_FILES_BASE_URL,
            null,
            getString(R.string.download_notification_title_quran_audio)
        )
    }

    override fun onDownloadStartOrResume(downloadRequestInfo: DownloadRequestInfo) {
        Timber.d("onDownloadStartOrResume :: downloadRequestInfo=$downloadRequestInfo")
    }

    override fun onDownloadPause(downloadRequestInfo: DownloadRequestInfo) {
        Timber.d("onDownloadPause :: downloadRequestInfo=$downloadRequestInfo")
    }

    override fun onDownloadCancel(downloadRequestInfo: DownloadRequestInfo) {
        Timber.d("onDownloadCancel :: downloadRequestInfo=$downloadRequestInfo")
    }

    override fun onDownloadProgress(
        downloadRequestInfo: DownloadRequestInfo,
        progress: Progress
    ) {
    }

    override fun onDownloadComplete(downloadRequestInfo: DownloadRequestInfo) {
        Timber.d("onDownloadComplete :: downloadRequestInfo=$downloadRequestInfo")
        serviceScope.launch {
            val extraInfo = downloadRequestInfo.extraInfo ?: return@launch
            val recitationId = extraInfo.getInt(DRI_EXTRA_INFO_RECITATION_ID)
            val reciterId = extraInfo.getString(DRI_EXTRA_INFO_RECITER_ID)
            val ayaId = extraInfo.getInt(DRI_EXTRA_INFO_AYA_ID)
            val mushafDatabase = MushafDatabase.getInstance(this@QuranAudioDownloaderService)
            val userDatabase = UserDatabase.getInstance(this@QuranAudioDownloaderService)
            val aya = mushafDatabase.ayaDao.findAyaById(ayaId) ?: return@launch
            val filePath = (QuranAudioFileUtils.getLocalRelativeDirPath(recitationId, reciterId)
                    + downloadRequestInfo.fileName)
            val sheikhRecitationId = userDatabase.reciterRecitationDao
                .getSheikhRecitationId(recitationId, reciterId)
            val quranAudio = QuranAudio(
                page = aya.page, sura = aya.sura, aya = aya.suraAya,
                ayaId = ayaId, filePath = filePath, sheikhRecitationId = sheikhRecitationId
            )
            userDatabase.quranAudioDao.insert(quranAudio)
        }
    }

    override fun onDownloadError(downloadRequestInfo: DownloadRequestInfo, error: Error) {
        Timber.e(
            "onDownloadError :: downloadRequestInfo=" + downloadRequestInfo +
                    " , error code=" + error.responseCode
        )
    }

    override fun onStop() {
        Timber.d("onStop")

//        Toast.makeText(this, R.string.toast_download_quran_audio_finished, Toast.LENGTH_SHORT).show();
        DownloadFinishedHolder.notifyFinished()
    }
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val EXTRA_START_AYA_ID = "EXTRA_START_AYA_ID"
        private const val EXTRA_END_AYA_ID = "EXTRA_END_AYA_ID"
        private const val EXTRA_RECITATION_ID = "EXTRA_RECITATION_ID"
        private const val EXTRA_RECITER_ID = "EXTRA_RECITER_ID"
        private const val DRI_EXTRA_INFO_AYA_ID = "DRI_EXTRA_INFO_AYA_ID"
        private const val DRI_EXTRA_INFO_RECITATION_ID = "DRI_EXTRA_INFO_RECITATION_ID"
        private const val DRI_EXTRA_INFO_RECITER_ID = "DRI_EXTRA_INFO_RECITER_ID"

        // IO scope for resolving the aya range before the service starts
        private val helperScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        @JvmStatic
        fun downloadSura(
            context: Context, recitationId: Int, reciterId: String?,
            suraId: Int
        ) {
            helperScope.launch {
                val ayaDao = MushafDatabase.getInstance(context).ayaDao
                val startAyaId = ayaDao.getFirstAyaInSura(suraId)?.id
                val endAyaId = ayaDao.getLastAyaInSura(suraId)?.id
                if (startAyaId == null || endAyaId == null) {
                    Timber.w("No ayas found for sura $suraId; download not started")
                    return@launch
                }
                withContext(Dispatchers.Main) {
                    downloadAyaRange(
                        context,
                        recitationId,
                        reciterId,
                        startAyaId,
                        endAyaId
                    )
                }
            }
        }

        @JvmStatic
        fun downloadQuran(context: Context, recitationId: Int, reciterId: String?) {
            downloadAyaRange(context, recitationId, reciterId, 1, 6236)
        }

        /**
         * Downloads Aya audio for the given recitation & reciter from `startAyaId`
         * to `endAyaId` inclusive.
         */
        fun downloadAyaRange(
            context: Context, recitationId: Int, reciterId: String?,
            startAyaId: Int, endAyaId: Int
        ) {
            if (reciterId != null) {
                val intent = Intent(context, QuranAudioDownloaderService::class.java)
                intent.action = ACTION_DOWNLOAD
                intent.putExtra(EXTRA_START_AYA_ID, startAyaId)
                intent.putExtra(EXTRA_END_AYA_ID, endAyaId)
                intent.putExtra(EXTRA_RECITATION_ID, recitationId)
                intent.putExtra(EXTRA_RECITER_ID, reciterId)
                ContextCompat.startForegroundService(context, intent)
            } else {
                Timber.w("'reciterId' arg is null. Service will not be started.")
                Toast.makeText(context, R.string.msg_download_no_reciter, Toast.LENGTH_SHORT).show()
            }
        }

        fun cancelAllDownloads(context: Context) {
            val intent = Intent(context, QuranAudioDownloaderService::class.java)
            intent.action = ACTION_CANCEL_ALL_DOWNLOADS
            ContextCompat.startForegroundService(context, intent)
        }
    }
}