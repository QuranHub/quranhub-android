package app.quranhub.feature.downloads.viewmodel

import android.app.Application
import android.content.Context
import android.graphics.drawable.Drawable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.quranhub.core.data.Constants
import app.quranhub.core.data.local.prefs.AppPreferencesManager
import app.quranhub.core.data.util.NetworkUtil
import com.bumptech.glide.Glide
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.engine.GlideException
import com.bumptech.glide.request.RequestListener
import com.bumptech.glide.request.target.Target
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
import java.util.Locale

/** Caches an image URL; [onDone] runs on the main thread whether the load succeeded or not. */
fun interface QuranPagePreloader {
    fun preload(url: String, onDone: () -> Unit)
}

class GlideQuranPagePreloader(context: Context) : QuranPagePreloader {

    private val appContext = context.applicationContext

    override fun preload(url: String, onDone: () -> Unit) {
        Glide.with(appContext)
            .load(url)
            .addListener(object : RequestListener<Drawable> {
                override fun onResourceReady(
                    resource: Drawable,
                    model: Any,
                    target: Target<Drawable>?,
                    dataSource: DataSource,
                    isFirstResource: Boolean
                ): Boolean {
                    onDone()
                    return false
                }

                override fun onLoadFailed(
                    e: GlideException?,
                    model: Any?,
                    target: Target<Drawable>,
                    isFirstResource: Boolean
                ): Boolean {
                    onDone()
                    return false
                }
            })
            .preload()
    }
}

/**
 * Quran page images tab: the chosen mushaf and the progress of caching all its pages.
 */
class DownloadsQuranImagesViewModel @JvmOverloads constructor(
    application: Application,
    initialRecitationId: Int = AppPreferencesManager.getRecitationSetting(application),
    private val preloader: QuranPagePreloader = GlideQuranPagePreloader(application),
    private val isNetworkAvailable: () -> Boolean = { NetworkUtil.isNetworkAvailable(application) }
) : AndroidViewModel(application) {

    sealed interface QuranImagesEvent {
        data object NoInternet : QuranImagesEvent
        data object DownloadComplete : QuranImagesEvent
    }

    data class QuranImagesUiState(
        val recitationId: Int,
        val downloading: Boolean = false,
        val loadedPages: Int = 0,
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
        _uiState.update { it.copy(downloading = true, loadedPages = 0, completed = false) }
        for (page in 1..Constants.Quran.NUM_OF_PAGES) {
            preloader.preload(pageUrl(recitationId, page), ::onPageLoaded)
        }
    }

    private fun onPageLoaded() {
        val state = _uiState.updateAndGet { it.copy(loadedPages = it.loadedPages + 1) }
        if (state.loadedPages < Constants.Quran.NUM_OF_PAGES) return
        _uiState.update { it.copy(downloading = false, completed = true) }
        _events.trySend(QuranImagesEvent.DownloadComplete)
        completedReset = viewModelScope.launch {
            delay(COMPLETED_STATE_MILLIS)
            _uiState.update { it.copy(loadedPages = 0, completed = false) }
        }
    }

    private fun pageUrl(recitationId: Int, page: Int): String = when (recitationId) {
        Constants.Recitation.HAFS_ID ->
            Constants.Quran.HAFS_IMG_BASE_URL + String.format(Locale.US, "%d.jpg", page)
        Constants.Recitation.WARSH_ID ->
            Constants.Quran.WARSH_IMG_BASE_URL + String.format(Locale.US, "%d.png", page)
        else -> error("Cannot identify recitation")
    }

    private companion object {
        const val COMPLETED_STATE_MILLIS = 1500L
    }
}
