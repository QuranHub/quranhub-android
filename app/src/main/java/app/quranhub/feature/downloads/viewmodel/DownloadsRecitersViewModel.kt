package app.quranhub.feature.downloads.viewmodel

import android.app.Application
import android.util.Log
import app.quranhub.R
import app.quranhub.core.data.Constants
import app.quranhub.core.data.local.entity.Reciter
import app.quranhub.core.data.repository.RecitationsRepository
import app.quranhub.core.data.repository.RemoteReciters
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
import kotlinx.coroutines.withContext

class DownloadsRecitersViewModel @JvmOverloads constructor(
    application: Application,
    private val recitationId: Int,
    private val recitationsRepository: RemoteReciters = RecitationsRepository(),
    private val store: AudioDownloadsStore = RoomAudioDownloadsStore(application),
    private val audioDeletion: QuranAudioDeletion = QuranAudioDeletionImpl(application),
    private val audioDownloads: QuranAudioDownloads = QuranAudioDownloadsImpl(application),
    workDispatcher: CoroutineDispatcher = Dispatchers.IO
) : BaseDownloadsViewModel(application, workDispatcher) {

    private var reciters: List<Reciter> = emptyList()

    init {
        refresh()
    }

    fun reciterAt(position: Int): Reciter = reciters[position]

    override suspend fun loadDownloads(): List<DisplayableDownload> {
        val context = appContext

        val recitationKey = Constants.Recitation.keyForRecitation(recitationId)

        reciters = try {
            val reciterModels =
                recitationsRepository.getRecitersForRecitation(recitationKey)
            reciterModels.map {
                Reciter(
                    it.id,
                    it.getLocalizedName(context),
                    it.getLocalizedNationality(context),
                    it.audioBaseUrl
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to retrieve reciters from RecitationsRepository.")
            retrieveLocalReciters()
        }

        // process reciters list
        val displayableDownloadsList: MutableList<DisplayableDownload> = mutableListOf()
        for (r in reciters) {
            val displayableDownload = DisplayableDownload(
                r.name
            )
            val downloadedSurasIds = store.downloadedSuraIds(recitationId, r.id)
            displayableDownload.downloadedAmount =
                context.getString(R.string.downloaded_amount_suras, downloadedSurasIds.size)
            displayableDownload.isDownloadable = downloadedSurasIds.size < 114
            displayableDownload.isDeletable = downloadedSurasIds.isNotEmpty()
            displayableDownloadsList.add(displayableDownload)
        }
        return displayableDownloadsList
    }

    private fun retrieveLocalReciters(): List<Reciter> {
        return store.recitersForRecitation(recitationId)
    }

    fun deleteReciter(position: Int) {
        viewModelScope.launch {
            try {
                audioDeletion.deleteReciter(recitationId, reciters[position].id)
                refresh()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to delete reciter audio", e)
            }
        }
    }

    /**
     * Registers the reciter (if needed) in the local database, then asks the
     * screen to open the audio download-amount dialog for this reciter.
     */
    fun onDownloadItem(position: Int) {
        viewModelScope.launch {
            try {
                val reciter = reciters[position]
                // Room's blocking DAO calls throw on the main thread.
                withContext(workDispatcher) {
                    if (store.reciterById(reciter.id) == null) {
                        store.insertReciter(reciter)
                    }
                }
                audioDownloads.registerReciterRecitation(recitationId, reciter.id)
                emitEvent(
                    DownloadsEvent.OpenAudioDownloadAmountDialog(recitationId, reciter.id)
                )
            } catch (e: Exception) {
                Log.e(TAG, "Failed to register reciter for download", e)
            }
        }
    }

    companion object {
        private val TAG = DownloadsRecitersViewModel::class.java.simpleName
    }
}
