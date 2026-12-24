package app.quranhub.feature.mushaf.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.quranhub.feature.mushaf.interactor.Guz2IndexInteractor
import app.quranhub.feature.mushaf.interactor.Guz2IndexInteractorImp
import app.quranhub.core.data.model.HizbQuarterDataModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber

class Guz2IndexViewModel @JvmOverloads constructor(
    application: Application,
    private val guz2IndexInteractor: Guz2IndexInteractor = Guz2IndexInteractorImp(application)
) : AndroidViewModel(application) {

    data class JuzIndexUiState(
        val loading: Boolean = true,
        val items: List<HizbQuarterDataModel> = emptyList()
    ) {
        /** Quarters of [juz] (all for [ALL_JUZ]) with their index in [items], which clicks report. */
        fun itemsInJuz(juz: Int): List<IndexedValue<HizbQuarterDataModel>> =
            items.withIndex().filter { juz == ALL_JUZ || it.value.juz == juz }
    }

    class IndexItemClickEvent(val page: Int)

    private val _uiState = MutableStateFlow(JuzIndexUiState())
    val uiState: StateFlow<JuzIndexUiState> = _uiState.asStateFlow()

    private val _indexItemClickEvents = Channel<IndexItemClickEvent>(Channel.BUFFERED)
    val indexItemClickEvents: Flow<IndexItemClickEvent> = _indexItemClickEvents.receiveAsFlow()

    init {
        viewModelScope.launch {
            guz2IndexInteractor.allHizbQuarterDataModel
                .catch { e ->
                    Timber.e(e, "Failed to load the juz index")
                    _uiState.update { it.copy(loading = false) }
                }
                .collect { hizbQuarterDataModels ->
                    _uiState.update { it.copy(loading = false, items = hizbQuarterDataModels) }
                }
        }
    }

    fun notifyIndexItemClick(clickedItemIndex: Int) {
        val startPage = _uiState.value.items[clickedItemIndex].startPage
        viewModelScope.launch {
            _indexItemClickEvents.send(IndexItemClickEvent(startPage))
        }
    }

    companion object {
        const val ALL_JUZ = 0
    }
}
