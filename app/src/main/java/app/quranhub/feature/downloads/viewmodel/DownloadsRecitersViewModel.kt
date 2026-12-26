package app.quranhub.feature.downloads.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.quranhub.core.data.Constants
import app.quranhub.core.data.audio.AudioDownloadsStore
import app.quranhub.core.data.audio.QuranAudioDeletion
import app.quranhub.core.data.audio.QuranAudioDeletionImpl
import app.quranhub.core.data.audio.RoomAudioDownloadsStore
import app.quranhub.core.data.local.entity.Reciter
import app.quranhub.core.data.repository.RecitationsRepository
import app.quranhub.core.data.repository.RemoteReciters
import app.quranhub.feature.downloads.model.DisplayableDownload
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import timber.log.Timber

/** The reciters of a recitation, each with how many suras have downloaded audio. */
class DownloadsRecitersViewModel @JvmOverloads constructor(
    private val application: Application,
    private val recitationId: Int,
    private val recitationsRepository: RemoteReciters = RecitationsRepository(),
    private val store: AudioDownloadsStore = RoomAudioDownloadsStore(application),
    private val audioDeletion: QuranAudioDeletion = QuranAudioDeletionImpl(application),
    workDispatcher: CoroutineDispatcher = Dispatchers.IO
) : AndroidViewModel(application) {

    private val reciters = viewModelScope.async(workDispatcher) { loadReciters() }

    val uiState: StateFlow<DownloadsUiState<String>> = downloadsState(
        flow {
            val reciters = reciters.await()
            emitAll(store.downloadedSuras(recitationId).map { suras -> reciters.map { toDownload(it, suras[it.id].orEmpty()) } })
        },
        workDispatcher,
    )

    private fun toDownload(reciter: Reciter, suras: Map<Int, Boolean>) = DisplayableDownload(
        id = reciter.id,
        name = reciter.name,
        downloadedCount = suras.size,
        isDownloadable = suras.count { (_, isComplete) -> isComplete } < Constants.Quran.NUM_OF_SURAS,
        isDeletable = suras.isNotEmpty(),
    )

    private suspend fun loadReciters(): List<Reciter> = try {
        recitationsRepository.getRecitersForRecitation(Constants.Recitation.keyForRecitation(recitationId))
            .map {
                Reciter(it.id, it.getLocalizedName(application), it.getLocalizedNationality(application), it.audioBaseUrl)
            }
            .also { store.saveReciters(it) }
    } catch (e: Exception) {
        Timber.e(e, "Failed to retrieve reciters from RecitationsRepository.")
        store.recitersForRecitation(recitationId)
    }

    fun deleteReciter(reciterId: String) {
        viewModelScope.launch {
            try {
                audioDeletion.deleteReciter(recitationId, reciterId)
            } catch (e: Exception) {
                Timber.e(e, "Failed to delete reciter audio")
            }
        }
    }
}
