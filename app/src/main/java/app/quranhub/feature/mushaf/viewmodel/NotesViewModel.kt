package app.quranhub.feature.mushaf.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import app.quranhub.R
import app.quranhub.core.data.local.entity.Note
import app.quranhub.feature.mushaf.interactor.NotesInteractor
import app.quranhub.feature.mushaf.interactor.NotesInteractorImp
import app.quranhub.feature.mushaf.model.DisplayedNote
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class NotesViewModel @JvmOverloads constructor(
    application: Application,
    private val savedState: SavedStateHandle,
    private val interactor: NotesInteractor = NotesInteractorImp(application)
) : AndroidViewModel(application) {

    sealed interface NotesEvent {
        data object ListNotEditable : NotesEvent
        data class ShowError(val message: String) : NotesEvent
    }

    data class NotesUiState(
        val loading: Boolean = true,
        val notes: List<DisplayedNote> = emptyList(),
        val isEditMode: Boolean = false,
        val isListEditable: Boolean = false,
        val searchQuery: String = "",
        val filterType: Int = 0,
    ) {
        /** Notes whose aya text contains [searchQuery] and whose type is [filterType] (0 = all, else type + 1). */
        val visibleNotes: List<DisplayedNote>
            get() = notes.filter {
                it.pureText.orEmpty().contains(searchQuery, ignoreCase = true) &&
                    (filterType == 0 || it.noteType == filterType - 1)
            }
    }

    private val context: Application = application

    private val _uiState = MutableStateFlow(
        NotesUiState(
            searchQuery = savedState[KEY_QUERY] ?: "",
            filterType = savedState[KEY_FILTER_TYPE] ?: 0,
        )
    )
    val uiState: StateFlow<NotesUiState> = _uiState.asStateFlow()

    private val _notesEvents = Channel<NotesEvent>(Channel.BUFFERED)
    val notesEvents: Flow<NotesEvent> = _notesEvents.receiveAsFlow()

    /** The in-flight reload, if any. Only the latest reload may publish its result. */
    private var reloadJob: Job? = null

    init {
        loadNotes()
    }

    private fun loadNotes() {
        reloadJob?.cancel()
        reloadJob = viewModelScope.launch {
            try {
                val displayedNotes = interactor.getNotes()
                _uiState.update {
                    it.copy(
                        loading = false,
                        notes = displayedNotes,
                        isListEditable = displayedNotes.isNotEmpty()
                    )
                }
            } catch (e: CancellationException) {
                // A newer reload superseded this one: it owns the state and the error reporting now.
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(loading = false) }
                _notesEvents.send(NotesEvent.ShowError(context.getString(R.string.data_failed)))
            }
        }
    }

    fun onNoteEditClicked() {
        if (!_uiState.value.isListEditable) {
            viewModelScope.launch {
                _notesEvents.send(NotesEvent.ListNotEditable)
            }
        } else {
            _uiState.update { it.copy(isEditMode = true) }
        }
    }

    fun onFilterClicked() {
        if (!_uiState.value.isListEditable) {
            viewModelScope.launch {
                _notesEvents.send(NotesEvent.ListNotEditable)
            }
        }
    }

    fun onFinishEditClicked() {
        _uiState.update { it.copy(isEditMode = false) }
    }

    fun onSearchQueryChanged(query: String) {
        savedState[KEY_QUERY] = query
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun onFilterTypeSelected(filterType: Int) {
        savedState[KEY_FILTER_TYPE] = filterType
        _uiState.update { it.copy(filterType = filterType) }
    }

    fun updateNote(note: Note) {
        viewModelScope.launch {
            try {
                interactor.editNote(note)
                loadNotes()
            } catch (e: Exception) {
                _notesEvents.send(NotesEvent.ShowError(context.getString(R.string.data_failed)))
            }
        }
    }

    fun deleteNote(ayaId: Int) {
        viewModelScope.launch {
            try {
                interactor.deleteNote(ayaId)
                loadNotes()
            } catch (e: Exception) {
                _notesEvents.send(NotesEvent.ShowError(context.getString(R.string.data_failed)))
            }
        }
    }

    private companion object {
        const val KEY_QUERY = "query"
        const val KEY_FILTER_TYPE = "filter_type"
    }
}
