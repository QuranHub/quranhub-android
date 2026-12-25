package app.quranhub.feature.downloads.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.quranhub.feature.downloads.model.DisplayableDownload
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import timber.log.Timber

data class DownloadsUiState<Id : Any>(
    val loading: Boolean = true,
    val downloads: List<DisplayableDownload<Id>> = emptyList(),
)

/** The state of a screen that lists [downloads] as they change, while it is shown. */
internal fun <Id : Any> ViewModel.downloadsState(
    downloads: Flow<List<DisplayableDownload<Id>>>,
    dispatcher: CoroutineDispatcher,
): StateFlow<DownloadsUiState<Id>> = downloads
    .map { DownloadsUiState(loading = false, downloads = it) }
    .catch { e ->
        Timber.e(e, "Failed to load downloads")
        emit(DownloadsUiState(loading = false))
    }
    .flowOn(dispatcher)
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DownloadsUiState())
