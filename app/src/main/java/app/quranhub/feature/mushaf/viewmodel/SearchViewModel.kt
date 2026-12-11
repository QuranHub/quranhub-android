package app.quranhub.feature.mushaf.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import app.quranhub.R
import app.quranhub.core.data.model.SearchModel
import app.quranhub.feature.mushaf.interactor.SearchInteractor
import app.quranhub.feature.mushaf.interactor.SearchInteractorImp
import app.quranhub.feature.mushaf.model.SearchFilter
import app.quranhub.feature.mushaf.model.SearchFilters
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

class SearchViewModel @JvmOverloads constructor(
    application: Application,
    private val savedState: SavedStateHandle = SavedStateHandle(),
    private val interactor: SearchInteractor = SearchInteractorImp(application)
) : AndroidViewModel(application) {

    sealed interface SearchEvent {
        data class ShowError(val message: String) : SearchEvent
    }

    data class SearchUiState(
        val loading: Boolean = false,
        val results: List<SearchModel>? = null
    )

    private val context: Application = application

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    private val _query = MutableStateFlow(savedState[KEY_QUERY] ?: "")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _filters = MutableStateFlow(
        savedState.get<IntArray>(KEY_FILTERS)?.let { SearchFilters(it[0], it[1], it[2], it[3]) } ?: SearchFilters()
    )
    val filters: StateFlow<SearchFilters> = _filters.asStateFlow()

    private val _filtersShown = MutableStateFlow(false)
    val filtersShown: StateFlow<Boolean> = _filtersShown.asStateFlow()

    private val _picker = MutableStateFlow<SearchFilter?>(null)
    /** The filter whose option picker is open, if any. */
    val picker: StateFlow<SearchFilter?> = _picker.asStateFlow()

    private val _suras = MutableStateFlow<List<Int>?>(null)
    val suras: StateFlow<List<Int>?> = _suras.asStateFlow()

    private val _events = Channel<SearchEvent>(Channel.BUFFERED)
    val events: Flow<SearchEvent> = _events.receiveAsFlow()

    private var surasJob: Job? = null
    private var searchJob: Job? = null

    fun onQueryChange(query: String) {
        _query.value = query
        savedState[KEY_QUERY] = query
        search()
    }

    fun toggleFilters() {
        _filtersShown.update { !it }
    }

    /** Picking the current juz again still resets the sura, but doesn't search again. */
    fun pickJuz(juz: Int) {
        val juzChanged = juz != _filters.value.juz
        setFilters(_filters.value.pickJuz(juz))
        if (juz != 0) getChapterSuras(juz)
        if (juzChanged) search()
    }

    fun openPicker(filter: SearchFilter) {
        _picker.value = filter
    }

    fun dismissPicker() {
        _picker.value = null
    }

    /** The open picker's option at [index] was picked. */
    fun onPickerOptionClick(index: Int) {
        when (_picker.value) {
            SearchFilter.Juz -> pickJuz(index)
            SearchFilter.Sura -> pickSura(index)
            SearchFilter.Hizb, SearchFilter.Quarter, null -> return
        }
        dismissPicker()
    }

    fun pickSura(optionIndex: Int) {
        setFilters(_filters.value.pickSura(optionIndex, _suras.value.orEmpty()))
        search()
    }

    fun pickHizb(hizb: Int) {
        setFilters(_filters.value.pickHizb(hizb))
        search()
    }

    fun pickQuarter(quarter: Int) {
        setFilters(_filters.value.pickQuarter(quarter))
        search()
    }

    private fun setFilters(filters: SearchFilters) {
        _filters.value = filters
        savedState[KEY_FILTERS] = with(filters) { intArrayOf(juz, sura, hizb, quarter) }
    }

    private fun search() {
        val query = _query.value
        val (juz, sura, hizb, quarter) = _filters.value
        when {
            query.isBlank() -> {
                searchJob?.cancel()
                _uiState.value = SearchUiState(results = emptyList())
            }
            juz != 0 && hizb != 0 && quarter != 0 -> runSearch {
                interactor.searchWithSuraAndJuzAndHizbQuarter(query, sura, juz, hizb, quarter)
            }
            juz != 0 && hizb != 0 -> runSearch { interactor.searchWithSuraAndJuzAndHizb(query, sura, juz, hizb) }
            sura != 0 && juz != 0 -> runSearch { interactor.searchWithSuraAndJuz(query, sura, juz) }
            sura != 0 -> runSearch { interactor.searchAyaInSura(query, sura) }
            juz != 0 -> runSearch { interactor.searchAyaInGuz(query, juz) }
            else -> runSearch { interactor.searchAya(query) }
        }
    }

    private fun getChapterSuras(juzNumber: Int) {
        surasJob?.cancel()
        surasJob = viewModelScope.launch {
            try {
                interactor.getSurasInChapter(juzNumber).collect { suraNumbers ->
                    _suras.value = suraNumbers
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.send(SearchEvent.ShowError(context.getString(R.string.search_failed)))
            }
        }
    }

    private fun runSearch(searchQuery: suspend () -> List<SearchModel>) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _uiState.update { it.copy(loading = true) }
            try {
                val results = searchQuery()
                _uiState.value = SearchUiState(loading = false, results = results)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = SearchUiState(loading = false)
                _events.send(SearchEvent.ShowError(context.getString(R.string.search_failed)))
            }
        }
    }

    private companion object {
        const val KEY_QUERY = "query"
        const val KEY_FILTERS = "filters"
    }
}
