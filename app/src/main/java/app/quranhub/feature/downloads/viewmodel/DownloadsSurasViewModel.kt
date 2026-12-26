package app.quranhub.feature.downloads.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.quranhub.R
import app.quranhub.core.data.audio.AudioDownloadsStore
import app.quranhub.core.data.audio.QuranAudioDeletion
import app.quranhub.core.data.audio.QuranAudioDeletionImpl
import app.quranhub.core.data.audio.RoomAudioDownloadsStore
import app.quranhub.core.data.download.QuranAudioDownloadQueue
import app.quranhub.core.data.download.QuranAudioDownloads
import app.quranhub.core.data.local.prefs.AppPreferencesManager
import app.quranhub.core.data.util.NetworkUtil
import app.quranhub.feature.downloads.model.DisplayableDownload
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import timber.log.Timber

/** The suras, each with whether [reciterId]'s audio of it is there. */
class DownloadsSurasViewModel @JvmOverloads constructor(
    private val application: Application,
    private val recitationId: Int,
    private val reciterId: String,
    store: AudioDownloadsStore = RoomAudioDownloadsStore(application),
    private val audioDeletion: QuranAudioDeletion = QuranAudioDeletionImpl(application),
    private val audioDownloads: QuranAudioDownloads = QuranAudioDownloadQueue(application),
    workDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val isNetworkAvailable: () -> Boolean = { NetworkUtil.isNetworkAvailable(application) }
) : AndroidViewModel(application) {

    sealed interface SuraDownloadEvent {
        data object Started : SuraDownloadEvent
        data object NoInternet : SuraDownloadEvent
    }

    val uiState: StateFlow<DownloadsUiState<Int>> = downloadsState(
        store.downloadedSuras(recitationId).map { reciters ->
            val suras = reciters[reciterId].orEmpty()
            application.resources.getStringArray(R.array.sura_name).mapIndexed { index, name ->
                val suraId = index + 1
                DisplayableDownload(
                    id = suraId,
                    name = name,
                    downloadedCount = null,
                    isDownloadable = suras[suraId] != true,
                    isDeletable = suraId in suras,
                )
            }
        },
        workDispatcher,
    )

    private val _events = Channel<SuraDownloadEvent>(Channel.BUFFERED)
    val events: Flow<SuraDownloadEvent> = _events.receiveAsFlow()

    fun deleteSura(suraId: Int) {
        viewModelScope.launch {
            try {
                audioDeletion.deleteSura(recitationId, reciterId, suraId)
            } catch (e: Exception) {
                Timber.e(e, "Failed to delete sura audio")
            }
        }
    }

    fun downloadSura(suraId: Int) {
        viewModelScope.launch {
            if (!isNetworkAvailable()) {
                _events.send(SuraDownloadEvent.NoInternet)
                return@launch
            }
            try {
                audioDownloads.download(recitationId, reciterId, suraId)
                val recitationIdPreference =
                    AppPreferencesManager.getRecitationSetting(application)
                if (recitationIdPreference == recitationId) {
                    AppPreferencesManager.persistReciterSheikhSetting(application, reciterId)
                }
                _events.send(SuraDownloadEvent.Started)
            } catch (e: Exception) {
                Timber.e(e, "Failed to start sura download")
            }
        }
    }
}
