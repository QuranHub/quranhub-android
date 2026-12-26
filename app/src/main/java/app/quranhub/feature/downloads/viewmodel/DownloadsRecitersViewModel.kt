package app.quranhub.feature.downloads.viewmodel

import android.app.Application
import app.quranhub.R
import app.quranhub.core.data.Constants
import app.quranhub.core.data.local.entity.Reciter
import app.quranhub.core.data.repository.RecitationsRepository
import app.quranhub.core.data.repository.RemoteReciters
import app.quranhub.core.data.util.AudioDownloadsStore
import app.quranhub.core.data.util.QuranAudioDeletion
import app.quranhub.core.data.util.QuranAudioDeletionImpl
import app.quranhub.core.data.util.RoomAudioDownloadsStore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import app.quranhub.feature.downloads.model.DisplayableDownload
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import timber.log.Timber

class DownloadsRecitersViewModel @JvmOverloads constructor(
    application: Application,
    private val recitationId: Int,
    private val recitationsRepository: RemoteReciters = RecitationsRepository(),
    private val store: AudioDownloadsStore = RoomAudioDownloadsStore(application),
    private val audioDeletion: QuranAudioDeletion = QuranAudioDeletionImpl(application),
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
            }.also { store.saveReciters(it) }
        } catch (e: Exception) {
            Timber.e("Failed to retrieve reciters from RecitationsRepository.")
            retrieveLocalReciters()
        }

        // process reciters list
        val displayableDownloadsList: MutableList<DisplayableDownload> = mutableListOf()
        for (r in reciters) {
            val displayableDownload = DisplayableDownload(
                r.name
            )
            val downloadedSuras = store.downloadedSuras(recitationId, r.id)
            displayableDownload.downloadedAmount =
                context.getString(R.string.downloaded_amount_suras, downloadedSuras.size)
            displayableDownload.isDownloadable = downloadedSuras.count { (_, isComplete) -> isComplete } < 114
            displayableDownload.isDeletable = downloadedSuras.isNotEmpty()
            displayableDownloadsList.add(displayableDownload)
        }
        return displayableDownloadsList
    }

    private suspend fun retrieveLocalReciters(): List<Reciter> {
        return store.recitersForRecitation(recitationId)
    }

    fun deleteReciter(position: Int) {
        viewModelScope.launch {
            try {
                audioDeletion.deleteReciter(recitationId, reciters[position].id)
                refresh()
            } catch (e: Exception) {
                Timber.e(e, "Failed to delete reciter audio")
            }
        }
    }

    /** Asks the screen to open the audio download-amount dialog for this reciter. */
    fun onDownloadItem(position: Int) {
        viewModelScope.launch {
            try {
                emitEvent(
                    DownloadsEvent.OpenAudioDownloadAmountDialog(recitationId, reciters[position].id)
                )
            } catch (e: Exception) {
                Timber.e(e, "No reciter at $position")
            }
        }
    }
}
