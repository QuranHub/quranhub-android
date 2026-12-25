package app.quranhub.core.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.quranhub.core.data.download.QuranAudioDownloadQueue
import app.quranhub.core.data.download.QuranAudioDownloads
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * ViewModel for the Quran audio download-amount dialog: tracks the chosen
 * download amount & sura, and starts the download.
 */
class AudioDownloadAmountViewModel @JvmOverloads constructor(
    application: Application,
    private val recitationId: Int,
    private val reciterId: String,
    initialSuraId: Int,
    private val audioDownloads: QuranAudioDownloads = QuranAudioDownloadQueue(application)
) : AndroidViewModel(application) {

    sealed interface AudioDownloadAmountEvent {
        data object DownloadStarted : AudioDownloadAmountEvent
    }

    data class AudioDownloadAmountUiState(
        val selectedOption: Int = OPTION_DOWNLOAD_SURA,
        val suraId: Int = 1
    )

    private val _uiState = MutableStateFlow(AudioDownloadAmountUiState(suraId = initialSuraId))
    val uiState: StateFlow<AudioDownloadAmountUiState> = _uiState.asStateFlow()

    private val _events = Channel<AudioDownloadAmountEvent>(Channel.BUFFERED)
    val events: Flow<AudioDownloadAmountEvent> = _events.receiveAsFlow()

    fun onSuraSelected(suraId: Int) {
        _uiState.update { it.copy(selectedOption = OPTION_DOWNLOAD_SURA, suraId = suraId) }
    }

    fun onSuraDownloadOptionSelected() {
        _uiState.update { it.copy(selectedOption = OPTION_DOWNLOAD_SURA) }
    }

    fun onDownloadAllOptionSelected() {
        _uiState.update { it.copy(selectedOption = OPTION_DOWNLOAD_ALL) }
    }

    fun startDownload() {
        viewModelScope.launch {
            try {
                val state = _uiState.value
                val suraId = state.suraId.takeIf { state.selectedOption == OPTION_DOWNLOAD_SURA }
                audioDownloads.download(recitationId, reciterId, suraId)
                _events.send(AudioDownloadAmountEvent.DownloadStarted)
            } catch (e: Exception) {
                Timber.e(e, "Failed to start Quran audio download")
            }
        }
    }

    companion object {

        const val OPTION_DOWNLOAD_SURA = 0
        const val OPTION_DOWNLOAD_ALL = 1
    }
}
