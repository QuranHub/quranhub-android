package app.quranhub.feature.downloads.viewmodel

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.quranhub.feature.downloads.model.DisplayableDownload
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Base ViewModel for the download listing screens. Each screen loads its
 * [DisplayableDownload] listing once at creation (and on [refresh]), exposed
 * as StateFlow so the listing survives rotation.
 *
 * Subclasses must call [refresh] once from an `init` block declared after all
 * of their properties to start the first load.
 */
abstract class BaseDownloadsViewModel(
    application: Application,
    protected val workDispatcher: CoroutineDispatcher = Dispatchers.IO
) : AndroidViewModel(application) {

    /**
     * One-time events emitted to the hosting screen.
     */
    sealed interface DownloadsEvent {
        data class OpenAudioDownloadAmountDialog(
            val recitationId: Int,
            val reciterId: String
        ) : DownloadsEvent

        data object DownloadStarted : DownloadsEvent
    }

    data class DownloadsUiState(
        val loading: Boolean = true,
        val downloads: List<DisplayableDownload> = emptyList()
    )

    protected val appContext: Context get() = getApplication()

    private val _uiState = MutableStateFlow(DownloadsUiState())
    val uiState: StateFlow<DownloadsUiState> = _uiState.asStateFlow()

    private val _events = Channel<DownloadsEvent>(
        capacity = Channel.BUFFERED,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val events: Flow<DownloadsEvent> = _events.receiveAsFlow()

    /**
     * Reloads the listing (used initially, on download completion and after
     * a delete).
     *
     * Not called from this class's constructor: [loadDownloads] reads the
     * subclass's properties, which are not assigned until this constructor has
     * returned. Each concrete subclass starts the first load itself, from an
     * `init` block placed after all of its properties.
     */
    fun refresh() {
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true) }
            try {
                val downloads = withContext(workDispatcher) { loadDownloads() }
                _uiState.update { it.copy(loading = false, downloads = downloads) }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load downloads", e)
                _uiState.update { it.copy(loading = false, downloads = emptyList()) }
            }
        }
    }

    /** Runs on [workDispatcher]; pure data mapping, no UI access. */
    protected abstract suspend fun loadDownloads(): List<DisplayableDownload>

    protected suspend fun emitEvent(event: DownloadsEvent) {
        _events.send(event)
    }

    companion object {
        private val TAG = BaseDownloadsViewModel::class.java.simpleName
    }
}
