package app.quranhub.feature.mushaf.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import app.quranhub.feature.mushaf.interactor.TopicInteractor
import app.quranhub.feature.mushaf.interactor.TopicInteractorImp
import app.quranhub.core.data.model.SearchModel
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class TopicViewModel @JvmOverloads constructor(
    application: Application,
    private val savedState: SavedStateHandle = SavedStateHandle(),
    private val interactor: TopicInteractor = TopicInteractorImp(application)
) : AndroidViewModel(application) {

    data class TopicAyasUiState(
        val loading: Boolean = true,
        val ayahs: List<SearchModel>? = null,
        val query: String = ""
    ) {
        val visibleAyahs: List<SearchModel>
            get() = ayahs.orEmpty().filter { it.pureText.orEmpty().containsIgnoringCase(query) }
    }

    private val _uiState = MutableStateFlow(TopicAyasUiState(query = savedState[KEY_QUERY] ?: ""))
    val uiState: StateFlow<TopicAyasUiState> = _uiState.asStateFlow()

    private var loadedCategoryId = -1

    fun onQueryChange(query: String) {
        savedState[KEY_QUERY] = query
        _uiState.update { it.copy(query = query) }
    }

    fun getAyas(categoryId: Int) {
        if (categoryId == loadedCategoryId && _uiState.value.ayahs != null) {
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, ayahs = null) }
            try {
                val ayahs = interactor.getAyas(categoryId)
                loadedCategoryId = categoryId
                _uiState.update { it.copy(loading = false, ayahs = ayahs) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(loading = false, ayahs = null) }
            }
        }
    }

    private companion object {
        const val KEY_QUERY = "query"
    }
}

internal fun String.containsIgnoringCase(query: String) =
    lowercase(Locale.getDefault()).contains(query.lowercase(Locale.getDefault()))
