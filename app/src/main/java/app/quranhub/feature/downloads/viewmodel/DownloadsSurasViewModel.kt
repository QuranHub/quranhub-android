package app.quranhub.feature.downloads.viewmodel

import android.app.Application
import app.quranhub.R
import app.quranhub.core.data.download.QuranAudioDownloadQueue
import app.quranhub.core.data.download.QuranAudioDownloads
import app.quranhub.core.data.local.prefs.AppPreferencesManager
import app.quranhub.core.data.util.AudioDownloadsStore
import app.quranhub.core.data.util.NetworkUtil
import app.quranhub.core.data.util.QuranAudioDeletion
import app.quranhub.core.data.util.QuranAudioDeletionImpl
import app.quranhub.core.data.util.RoomAudioDownloadsStore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import app.quranhub.feature.downloads.model.DisplayableDownload
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import timber.log.Timber

class DownloadsSurasViewModel @JvmOverloads constructor(
    application: Application,
    private val recitationId: Int,
    private val reciterId: String,
    private val store: AudioDownloadsStore = RoomAudioDownloadsStore(application),
    private val audioDeletion: QuranAudioDeletion = QuranAudioDeletionImpl(application),
    private val audioDownloads: QuranAudioDownloads = QuranAudioDownloadQueue(application),
    workDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val isNetworkAvailable: () -> Boolean = { NetworkUtil.isNetworkAvailable(application) }
) : BaseDownloadsViewModel(application, workDispatcher) {

    init {
        refresh()
    }

    override suspend fun loadDownloads(): List<DisplayableDownload> {
        val context = appContext
        val suras = context.resources.getStringArray(R.array.sura_name)
        val downloadedSuras = store.downloadedSuras(recitationId, reciterId)
        val displayableDownloadList: MutableList<DisplayableDownload> = ArrayList()
        for (i in suras.indices) {
            val suraName = suras[i]
            val displayableDownload = DisplayableDownload(suraName)
            val suraId = i + 1
            displayableDownload.isDownloadable = downloadedSuras[suraId] != true
            displayableDownload.isDeletable = suraId in downloadedSuras
            displayableDownloadList.add(displayableDownload)
        }
        return displayableDownloadList
    }

    fun deleteSura(position: Int) {
        viewModelScope.launch {
            try {
                audioDeletion.deleteSura(recitationId, reciterId, position + 1)
                refresh()
            } catch (e: Exception) {
                Timber.e(e, "Failed to delete sura audio")
            }
        }
    }

    fun downloadSura(position: Int) {
        viewModelScope.launch {
            if (!isNetworkAvailable()) {
                emitEvent(DownloadsEvent.NoInternet)
                return@launch
            }
            try {
                audioDownloads.download(recitationId, reciterId, suraId = position + 1)
                val recitationIdPreference =
                    AppPreferencesManager.getRecitationSetting(appContext)
                if (recitationIdPreference == recitationId) {
                    AppPreferencesManager.persistReciterSheikhSetting(appContext, reciterId)
                }
                emitEvent(DownloadsEvent.DownloadStarted)
            } catch (e: Exception) {
                Timber.e(e, "Failed to start sura download")
            }
        }
    }
}
