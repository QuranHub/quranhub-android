package app.quranhub.feature.mushaf.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import app.quranhub.feature.mushaf.interactor.SubjectInteractor
import app.quranhub.feature.mushaf.interactor.SubjectInteractorImp
import app.quranhub.feature.mushaf.model.TopicModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SubjectsViewModel @JvmOverloads constructor(
    application: Application,
    private val savedState: SavedStateHandle = SavedStateHandle(),
    private val interactor: SubjectInteractor = SubjectInteractorImp(application)
) : AndroidViewModel(application) {

    data class SubjectsUiState(
        val loading: Boolean = true,
        val subjects: List<TopicModel>? = null,
        val query: String = ""
    ) {
        val visibleSubjects: List<TopicModel>
            get() = subjects.orEmpty().filter { it.topicName.containsIgnoringCase(query) }
    }

    private val _uiState = MutableStateFlow(SubjectsUiState(query = savedState[KEY_QUERY] ?: ""))
    val uiState: StateFlow<SubjectsUiState> = _uiState.asStateFlow()

    fun onQueryChange(query: String) {
        savedState[KEY_QUERY] = query
        _uiState.update { it.copy(query = query) }
    }

    fun getSubjects(subjects: List<String>, subjectsCategory: List<String>) {
        if (_uiState.value.subjects != null) {
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, subjects = null) }
            try {
                val topicModels = interactor.getSubjects(subjects, subjectsCategory)
                _uiState.update { it.copy(loading = false, subjects = topicModels) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(loading = false, subjects = null) }
            }
        }
    }

    private companion object {
        const val KEY_QUERY = "query"
    }
}
