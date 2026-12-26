package app.quranhub.feature.downloads.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.quranhub.core.data.Constants
import app.quranhub.core.data.local.prefs.AppPreferencesManager
import app.quranhub.core.data.util.NetworkUtil
import coil3.SingletonImageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch

/** Caches an image URL; [onDone] runs on the main thread. */
fun interface QuranPagePreloader {
    fun preload(url: String, onDone: (cached: Boolean) -> Unit)
}

class CoilQuranPagePreloader(context: Context) : QuranPagePreloader {

    private val appContext = context.applicationContext

    override fun preload(url: String, onDone: (cached: Boolean) -> Unit) {
        val request = ImageRequest.Builder(appContext)
            .data(url)
            .memoryCachePolicy(CachePolicy.DISABLED)
            .listener(onError = { _, _ -> onDone(false) }, onSuccess = { _, _ -> onDone(true) })
            .build()
        SingletonImageLoader.get(appContext).enqueue(request)
    }
}

/**
 * Quran page images tab: the chosen mushaf and the progress of caching all its pages.
 */
class DownloadsQuranImagesViewModel @JvmOverloads constructor(
    application: Application,
    initialRecitationId: Int = AppPreferencesManager.getRecitationSetting(application),
    private val preloader: QuranPagePreloader = CoilQuranPagePreloader(application),
    private val isNetworkAvailable: () -> Boolean = { NetworkUtil.isNetworkAvailable(application) }
) : AndroidViewModel(application) {

    sealed interface QuranImagesEvent {
        data object NoInternet : QuranImagesEvent
        data object DownloadComplete : QuranImagesEvent
        data object PagesMissing : QuranImagesEvent
    }

    data class QuranImagesUiState(
        val recitationId: Int,
        val downloading: Boolean = false,
        /** The pages tried so far, [failedPages] included. */
        val loadedPages: Int = 0,
        val failedPages: Int = 0,
        val completed: Boolean = false
    ) {
        val progress: Float get() = loadedPages.toFloat() / Constants.Quran.NUM_OF_PAGES
    }

    private val _uiState = MutableStateFlow(QuranImagesUiState(initialRecitationId))
    val uiState: StateFlow<QuranImagesUiState> = _uiState.asStateFlow()

    private val _events = Channel<QuranImagesEvent>(Channel.BUFFERED)
    val events: Flow<QuranImagesEvent> = _events.receiveAsFlow()

    private var completedReset: Job? = null

    fun onRecitationSelected(recitationId: Int) {
        _uiState.update { it.copy(recitationId = recitationId) }
    }

    fun startDownload() {
        if (_uiState.value.downloading) return
        if (!isNetworkAvailable()) {
            _events.trySend(QuranImagesEvent.NoInternet)
            return
        }
        completedReset?.cancel()
        val recitationId = _uiState.value.recitationId
        _uiState.update { it.copy(downloading = true, loadedPages = 0, failedPages = 0, completed = false) }
        for (page in 1..Constants.Quran.NUM_OF_PAGES) {
            preloader.preload(Constants.Quran.pageImageUrl(recitationId, page), ::onPageLoaded)
        }
    }

    private fun onPageLoaded(cached: Boolean) {
        val state = _uiState.updateAndGet {
            it.copy(loadedPages = it.loadedPages + 1, failedPages = it.failedPages + if (cached) 0 else 1)
        }
        if (state.loadedPages < Constants.Quran.NUM_OF_PAGES) return
        if (state.failedPages > 0) {
            _uiState.update { it.copy(downloading = false, loadedPages = 0) }
            _events.trySend(QuranImagesEvent.PagesMissing)
            return
        }
        _uiState.update { it.copy(downloading = false, completed = true) }
        _events.trySend(QuranImagesEvent.DownloadComplete)
        completedReset = viewModelScope.launch {
            delay(COMPLETED_STATE_MILLIS)
            _uiState.update { it.copy(loadedPages = 0, completed = false) }
        }
    }

    private companion object {
        const val COMPLETED_STATE_MILLIS = 1500L
    }
}
