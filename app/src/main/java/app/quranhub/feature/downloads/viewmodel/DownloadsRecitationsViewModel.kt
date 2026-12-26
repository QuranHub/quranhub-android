package app.quranhub.feature.downloads.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.quranhub.core.data.Constants
import app.quranhub.core.data.audio.AudioDownloadsStore
import app.quranhub.core.data.audio.QuranAudioDeletion
import app.quranhub.core.data.audio.QuranAudioDeletionImpl
import app.quranhub.core.data.audio.RoomAudioDownloadsStore
import app.quranhub.feature.downloads.model.DisplayableDownload
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import timber.log.Timber

/** The recitations, each with how many of its reciters have downloaded audio. */
class DownloadsRecitationsViewModel @JvmOverloads constructor(
    application: Application,
    store: AudioDownloadsStore = RoomAudioDownloadsStore(application),
    private val audioDeletion: QuranAudioDeletion = QuranAudioDeletionImpl(application),
    workDispatcher: CoroutineDispatcher = Dispatchers.IO
) : AndroidViewModel(application) {

    val uiState: StateFlow<DownloadsUiState<Int>> = downloadsState(
        combine(Constants.Recitation.NAMES_STR_IDS.indices.map(store::downloadedSuras)) { recitations ->
            recitations.mapIndexed { recitationId, reciters ->
                DisplayableDownload(
                    id = recitationId,
                    name = application.getString(Constants.Recitation.NAMES_STR_IDS[recitationId]),
                    downloadedCount = reciters.size,
                    isDownloadable = true,
                    isDeletable = reciters.isNotEmpty(),
                )
            }
        },
        workDispatcher,
    )

    fun deleteRecitation(recitationId: Int) {
        viewModelScope.launch {
            try {
                audioDeletion.deleteRecitation(recitationId)
            } catch (e: Exception) {
                Timber.e(e, "Failed to delete recitation audio")
            }
        }
    }
}
