package app.quranhub.feature.downloads.viewmodel

import android.app.Application
import android.util.Log
import app.quranhub.R
import app.quranhub.core.data.Constants
import app.quranhub.core.data.util.AudioDownloadsStore
import app.quranhub.core.data.util.QuranAudioDeletion
import app.quranhub.core.data.util.QuranAudioDeletionImpl
import app.quranhub.core.data.util.RoomAudioDownloadsStore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import app.quranhub.feature.downloads.model.DisplayableDownload
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch

class DownloadsRecitationsViewModel @JvmOverloads constructor(
    application: Application,
    private val store: AudioDownloadsStore = RoomAudioDownloadsStore(application),
    private val audioDeletion: QuranAudioDeletion = QuranAudioDeletionImpl(application),
    workDispatcher: CoroutineDispatcher = Dispatchers.IO
) : BaseDownloadsViewModel(application, workDispatcher) {

    init {
        refresh()
    }

    override suspend fun loadDownloads(): List<DisplayableDownload> {
        val context = appContext

        val downloads: MutableList<DisplayableDownload> = ArrayList()

        for (recitationStringResId in Constants.Recitation.NAMES_STR_IDS) {
            downloads.add(DisplayableDownload(context.getString(recitationStringResId)))
        }

        // check if recitations are downloadable and/or deletable & the number of downloaded reciters each.
        for (i in downloads.indices) {
            val displayableDownload = downloads[i]
            val numOfDownloadedReciters = store.downloadedRecitersCount(i)
            displayableDownload.downloadedAmount =
                context.getString(R.string.downloaded_reciters_num, numOfDownloadedReciters)
            displayableDownload.isDeletable = numOfDownloadedReciters > 0
            displayableDownload.isDownloadable = true // TODO check if it's not downloadable
        }
        return downloads
    }

    fun deleteRecitation(recitationId: Int) {
        viewModelScope.launch {
            try {
                audioDeletion.deleteRecitation(recitationId)
                refresh()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to delete recitation audio", e)
            }
        }
    }

    companion object {
        private val TAG = DownloadsRecitationsViewModel::class.java.simpleName
    }
}
