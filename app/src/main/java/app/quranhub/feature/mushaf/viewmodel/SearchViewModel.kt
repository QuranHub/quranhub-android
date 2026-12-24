package app.quranhub.feature.mushaf.viewmodel

import android.app.Application
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import app.quranhub.R
import app.quranhub.core.data.model.SearchModel
import app.quranhub.feature.mushaf.interactor.SearchInteractor
import app.quranhub.feature.mushaf.interactor.SearchInteractorImp
import app.quranhub.feature.mushaf.model.FilterChoices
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
    private val savedState: SavedStateHandle,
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

    val filtersShown: StateFlow<Boolean> = savedState.getStateFlow(KEY_FILTERS_SHOWN, false)

    /** An open filter's option picker. */
    data class OptionPicker(val filter: SearchFilter, @StringRes val title: Int, val choices: FilterChoices)

    private var pickerFilter: SearchFilter? = null
    private val _picker = MutableStateFlow<OptionPicker?>(null)
    val picker: StateFlow<OptionPicker?> = _picker.asStateFlow()

    private val _suras = MutableStateFlow<List<Int>?>(null)
    val suras: StateFlow<List<Int>?> = _suras.asStateFlow()

    private val _events = Channel<SearchEvent>(Channel.BUFFERED)
    val events: Flow<SearchEvent> = _events.receiveAsFlow()

    private var surasJob: Job? = null
    private var searchJob: Job? = null

    init {
        val juz = _filters.value.juz
        if (juz != 0) getChapterSuras(juz)
        if (_query.value.isNotBlank()) search()
    }

    fun onQueryChange(query: String) {
        _query.value = query
        savedState[KEY_QUERY] = query
        search()
    }

    fun toggleFilters() {
        savedState[KEY_FILTERS_SHOWN] = !filtersShown.value
    }

    /** Picking the current juz again still resets the sura, but doesn't search again. */
    fun pickJuz(juz: Int) {
        val juzChanged = juz != _filters.value.juz
        setFilters(_filters.value.pickJuz(juz))
        if (juz != 0) getChapterSuras(juz)
        if (juzChanged) search()
    }

    fun openPicker(filter: SearchFilter) {
        pickerFilter = filter
        refreshPicker()
    }

    fun dismissPicker() {
        pickerFilter = null
        refreshPicker()
    }

    private fun refreshPicker() {
        val filters = _filters.value
        val names = { array: Int -> context.resources.getStringArray(array).toList() }
        _picker.value = when (val filter = pickerFilter) {
            SearchFilter.Juz -> OptionPicker(
                filter,
                R.string.juzs,
                filters.juzChoices(context.getString(R.string.all_guz2), names(R.array.agza2_name)),
            )
            SearchFilter.Sura -> OptionPicker(
                filter,
                R.string.suras,
                filters.suraChoices(
                    context.getString(R.string.all_sura),
                    names(R.array.sura_name),
                    _suras.value.orEmpty(),
                ),
            )
            SearchFilter.Hizb, SearchFilter.Quarter, null -> null
        }
    }

    /** The open picker's option at [index] was picked. */
    fun onPickerOptionClick(index: Int) {
        when (pickerFilter) {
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
        refreshPicker()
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
                    refreshPicker()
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
        const val KEY_FILTERS_SHOWN = "filters_shown"
    }
}
