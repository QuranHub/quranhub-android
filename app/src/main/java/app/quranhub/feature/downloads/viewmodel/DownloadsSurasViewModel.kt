package app.quranhub.feature.downloads.viewmodel

import android.app.Application
import android.util.Log
import app.quranhub.R
import app.quranhub.core.data.local.prefs.AppPreferencesManager
import app.quranhub.core.data.util.AudioDownloadsStore
import app.quranhub.core.data.util.QuranAudioDeletion
import app.quranhub.core.data.util.QuranAudioDeletionImpl
import app.quranhub.core.data.util.QuranAudioDownloads
import app.quranhub.core.data.util.QuranAudioDownloadsImpl
import app.quranhub.core.data.util.RoomAudioDownloadsStore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import app.quranhub.feature.downloads.model.DisplayableDownload
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch

class DownloadsSurasViewModel @JvmOverloads constructor(
    application: Application,
    private val recitationId: Int,
    private val reciterId: String,
    private val store: AudioDownloadsStore = RoomAudioDownloadsStore(application),
    private val audioDeletion: QuranAudioDeletion = QuranAudioDeletionImpl(application),
    private val audioDownloads: QuranAudioDownloads = QuranAudioDownloadsImpl(application),
    workDispatcher: CoroutineDispatcher = Dispatchers.IO
) : BaseDownloadsViewModel(application, workDispatcher) {

    init {
        refresh()
    }

    override suspend fun loadDownloads(): List<DisplayableDownload> {
        val context = appContext
        val suras = context.resources.getStringArray(R.array.sura_name)
        val displayableDownloadList: MutableList<DisplayableDownload> = ArrayList()
        for (i in suras.indices) {
            val suraName = suras[i]
            val displayableDownload = DisplayableDownload(suraName)
            val suraId = i + 1
            val isDownloadable = !store.hasDownloadedAudio(recitationId, reciterId, suraId)
            displayableDownload.isDownloadable = isDownloadable
            displayableDownload.isDeletable = !isDownloadable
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
                Log.e(TAG, "Failed to delete sura audio", e)
            }
        }
    }

    fun downloadSura(position: Int) {
        viewModelScope.launch {
            try {
                val suraId = position + 1
                audioDownloads.registerReciterRecitation(recitationId, reciterId)
                val recitationIdPreference =
                    AppPreferencesManager.getRecitationSetting(appContext)
                if (recitationIdPreference == recitationId) {
                    AppPreferencesManager.persistReciterSheikhSetting(appContext, reciterId)
                }
                audioDownloads.downloadSura(recitationId, reciterId, suraId)
                emitEvent(DownloadsEvent.DownloadStarted)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start sura download", e)
            }
        }
    }

    companion object {
        private val TAG = DownloadsSurasViewModel::class.java.simpleName
    }
}
