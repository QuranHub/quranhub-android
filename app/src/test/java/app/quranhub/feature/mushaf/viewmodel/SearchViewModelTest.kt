package app.quranhub.feature.mushaf.viewmodel

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import app.quranhub.R
import app.quranhub.core.data.model.SearchModel
import app.quranhub.feature.mushaf.interactor.SearchInteractor
import app.quranhub.feature.mushaf.model.FilterChoices
import app.quranhub.feature.mushaf.model.SearchFilter
import app.quranhub.feature.mushaf.viewmodel.SearchViewModel.OptionPicker
import app.quranhub.feature.mushaf.model.SearchFilters
import app.quranhub.feature.mushaf.viewmodel.SearchViewModel.SearchEvent
import app.quranhub.feature.mushaf.viewmodel.SearchViewModel.SearchUiState
import app.quranhub.testutil.MainDispatcherRule
import app.quranhub.testutil.fakeApplication
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(StandardTestDispatcher())

    private val errorMessage = "search failed"
    private val allJuz = "All juz"
    private val juzNames = List(30) { "Juz ${it + 1}" }
    private val application = fakeApplication(
        strings = mapOf(R.string.search_failed to errorMessage, R.string.all_guz2 to allJuz),
        stringArrays = mapOf(
            R.array.agza2_name to juzNames.toTypedArray(),
            R.array.sura_name to Array(114) { "Sura ${it + 1}" },
        ),
    )
    private val interactor = FakeSearchInteractor()
    private val savedState = SavedStateHandle()
    private val viewModel = SearchViewModel(application, savedState, interactor)

    private fun restoredViewModel() = SearchViewModel(
        application,
        SavedStateHandle(savedState.keys().associateWith { savedState.get<Any>(it) }),
        interactor,
    )

    private fun result(vararg ids: Int) = ids.map { SearchModel(id = it) }

    @Test
    fun `openPicker opens the picker of the filter`() {
        viewModel.openPicker(SearchFilter.Sura)

        assertEquals(SearchFilter.Sura, viewModel.picker.value?.filter)
    }

    @Test
    fun `the juz picker lists every juz after the all option`() {
        viewModel.openPicker(SearchFilter.Juz)

        assertEquals(
            OptionPicker(SearchFilter.Juz, R.string.juzs, FilterChoices(listOf(allJuz) + juzNames, allJuz)),
            viewModel.picker.value,
        )
    }

    @Test
    fun `the open picker follows a picked filter`() = runTest(mainDispatcherRule.dispatcher) {
        viewModel.openPicker(SearchFilter.Juz)

        viewModel.pickJuz(2)

        assertEquals("Juz 2", viewModel.picker.value?.choices?.selected)
    }

    @Test
    fun `dismissPicker closes the picker`() {
        viewModel.openPicker(SearchFilter.Sura)

        viewModel.dismissPicker()

        assertNull(viewModel.picker.value)
    }

    @Test
    fun `picking an option of the juz picker picks that juz`() = runTest(mainDispatcherRule.dispatcher) {
        viewModel.openPicker(SearchFilter.Juz)

        viewModel.onPickerOptionClick(3)
        runCurrent()

        assertEquals(3, viewModel.filters.value.juz)
    }

    @Test
    fun `picking an option of the sura picker picks that sura`() = runTest(mainDispatcherRule.dispatcher) {
        viewModel.openPicker(SearchFilter.Sura)

        viewModel.onPickerOptionClick(2)
        runCurrent()

        assertEquals(2, viewModel.filters.value.sura)
    }

    @Test
    fun `picking an option closes the picker`() = runTest(mainDispatcherRule.dispatcher) {
        viewModel.openPicker(SearchFilter.Juz)

        viewModel.onPickerOptionClick(3)
        runCurrent()

        assertNull(viewModel.picker.value)
    }

    @Test
    fun `initial state is idle with no results`() {
        assertEquals(SearchUiState(loading = false, results = null), viewModel.uiState.value)
        assertNull(viewModel.suras.value)
    }

    @Test
    fun `search shows loading until the interactor returns then publishes the results`() =
        runTest(mainDispatcherRule.dispatcher) {
            val pending = CompletableDeferred<List<SearchModel>>()
            interactor.onSearchAya = { pending.await() }

            viewModel.uiState.test {
                assertEquals(SearchUiState(), awaitItem())

                viewModel.onQueryChange("query")
                runCurrent()
                assertEquals(SearchUiState(loading = true), awaitItem())

                pending.complete(result(1, 2))
                runCurrent()
                assertEquals(SearchUiState(loading = false, results = result(1, 2)), awaitItem())
            }
        }

    @Test
    fun `search with no matches publishes an empty list rather than null`() =
        runTest(mainDispatcherRule.dispatcher) {
            interactor.onSearchAya = { emptyList() }

            viewModel.onQueryChange("query")
            runCurrent()

            assertEquals(SearchUiState(loading = false, results = emptyList()), viewModel.uiState.value)
        }

    @Test
    fun `late result of a superseded search is not published over the latest one`() =
        runTest(mainDispatcherRule.dispatcher) {
            val first = CompletableDeferred<List<SearchModel>>()
            val second = CompletableDeferred<List<SearchModel>>()
            interactor.onSearchAya = { query -> if (query == "first") first.await() else second.await() }

            viewModel.onQueryChange("first")
            runCurrent()
            viewModel.onQueryChange("second")
            runCurrent()
            second.complete(result(2))
            runCurrent()
            first.complete(result(1))
            runCurrent()

            assertEquals(SearchUiState(loading = false, results = result(2)), viewModel.uiState.value)
        }

    @Test
    fun `cancelling a search does not report an error`() =
        runTest(mainDispatcherRule.dispatcher) {
            val first = CompletableDeferred<List<SearchModel>>()
            interactor.onSearchAya = { query -> if (query == "first") first.await() else emptyList() }

            viewModel.events.test {
                viewModel.onQueryChange("first")
                runCurrent()
                viewModel.onQueryChange("second")
                runCurrent()

                assertEquals(SearchUiState(loading = false, results = emptyList()), viewModel.uiState.value)
                expectNoEvents()
            }
        }

    @Test
    fun `failing search stops loading clears the results and shows an error`() =
        runTest(mainDispatcherRule.dispatcher) {
            interactor.onSearchAya = { throw IllegalStateException("db closed") }

            viewModel.events.test {
                viewModel.onQueryChange("query")
                runCurrent()

                assertEquals(SearchEvent.ShowError(errorMessage), awaitItem())
                assertEquals(SearchUiState(loading = false, results = null), viewModel.uiState.value)
            }
        }

    @Test
    fun `failing search discards the results of the previous search`() =
        runTest(mainDispatcherRule.dispatcher) {
            interactor.onSearchAya = { query -> if (query == "ok") result(1) else throw IllegalStateException() }
            viewModel.onQueryChange("ok")
            runCurrent()

            viewModel.onQueryChange("boom")
            runCurrent()

            assertNull(viewModel.uiState.value.results)
        }

    @Test
    fun `search works again after a failure`() = runTest(mainDispatcherRule.dispatcher) {
        interactor.onSearchAya = { query -> if (query == "boom") throw IllegalStateException() else result(7) }
        viewModel.onQueryChange("boom")
        runCurrent()

        viewModel.onQueryChange("ok")
        runCurrent()

        assertEquals(SearchUiState(loading = false, results = result(7)), viewModel.uiState.value)
    }

    @Test
    fun `cancellation thrown by the interactor is not reported as an error`() =
        runTest(mainDispatcherRule.dispatcher) {
            interactor.onSearchAya = { throw CancellationException("cancelled") }

            viewModel.events.test {
                viewModel.onQueryChange("query")
                runCurrent()

                expectNoEvents()
            }
        }

    /**
     * Defensive, unreachable today: the ViewModel's own cancellation is always followed by a new
     * search that overwrites the state, and the interactor has no realistic path to a foreign
     * [CancellationException] (Room suspend calls don't throw one, and `coroutineScope`/`async`
     * rethrow the child's real exception). Pinned so a future interactor that does is noticed.
     */
    @Test
    fun `KNOWN ISSUE cancellation thrown by the interactor leaves the state stuck on loading`() =
        runTest(mainDispatcherRule.dispatcher) {
            interactor.onSearchAya = { throw CancellationException("cancelled") }

            viewModel.onQueryChange("query")
            runCurrent()

            assertEquals(SearchUiState(loading = true), viewModel.uiState.value)
        }

    @Test
    fun `search by sura juz and hezb publishes the interactor results`() =
        runTest(mainDispatcherRule.dispatcher) {
            interactor.onSearchWithSuraAndJuzAndHizb = { result(5) }
            viewModel.pickJuz(1)
            viewModel.pickHizb(1)

            viewModel.onQueryChange("q")
            runCurrent()

            assertEquals(SearchUiState(loading = false, results = result(5)), viewModel.uiState.value)
        }

    @Test
    fun `chapter suras are published as the interactor emits them`() =
        runTest(mainDispatcherRule.dispatcher) {
            val suras = MutableSharedFlow<List<Int>>()
            interactor.surasByChapter[1] = suras

            viewModel.suras.test {
                assertNull(awaitItem())

                viewModel.pickJuz(1)
                runCurrent()
                suras.emit(listOf(1, 2))
                assertEquals(listOf(1, 2), awaitItem())

                suras.emit(listOf(2, 3))
                assertEquals(listOf(2, 3), awaitItem())
            }
        }

    @Test
    fun `selecting another chapter replaces the previous suras collection`() =
        runTest(mainDispatcherRule.dispatcher) {
            val chapter1 = MutableSharedFlow<List<Int>>()
            val chapter2 = MutableSharedFlow<List<Int>>()
            interactor.surasByChapter[1] = chapter1
            interactor.surasByChapter[2] = chapter2
            viewModel.pickJuz(1)
            runCurrent()

            viewModel.pickJuz(2)
            runCurrent()
            chapter2.emit(listOf(3, 4))
            runCurrent()
            chapter1.emit(listOf(1, 2))
            runCurrent()

            assertEquals(listOf(3, 4), viewModel.suras.value)
        }

    @Test
    fun `chapter suras failure shows an error and keeps the previous suras`() =
        runTest(mainDispatcherRule.dispatcher) {
            interactor.surasByChapter[1] = flow { emit(listOf(1)) }
            interactor.surasByChapter[2] = flow { throw IllegalStateException("db closed") }
            viewModel.pickJuz(1)
            runCurrent()

            viewModel.events.test {
                viewModel.pickJuz(2)
                runCurrent()

                assertEquals(SearchEvent.ShowError(errorMessage), awaitItem())
                assertEquals(listOf(1), viewModel.suras.value)
            }
        }

    @Test
    fun `a new search keeps showing the previous results while it loads`() =
        runTest(mainDispatcherRule.dispatcher) {
            val pending = CompletableDeferred<List<SearchModel>>()
            interactor.onSearchAya = { query -> if (query == "first") result(1) else pending.await() }
            viewModel.onQueryChange("first")
            runCurrent()

            viewModel.onQueryChange("second")
            runCurrent()

            assertEquals(SearchUiState(loading = true, results = result(1)), viewModel.uiState.value)
        }

    @Test
    fun `searching a blank query clears the results without asking the interactor`() =
        runTest(mainDispatcherRule.dispatcher) {
            interactor.onSearchAya = { result(1) }
            viewModel.onQueryChange("first")
            runCurrent()

            viewModel.onQueryChange(" ")
            runCurrent()

            assertEquals(SearchUiState(loading = false, results = emptyList()), viewModel.uiState.value)
            assertEquals(listOf("searchAya(first)"), interactor.calls)
        }

    @Test
    fun `searching a blank query drops a pending search`() = runTest(mainDispatcherRule.dispatcher) {
        val pending = CompletableDeferred<List<SearchModel>>()
        interactor.onSearchAya = { pending.await() }
        viewModel.onQueryChange("first")
        runCurrent()

        viewModel.onQueryChange("")
        pending.complete(result(1))
        runCurrent()

        assertEquals(SearchUiState(loading = false, results = emptyList()), viewModel.uiState.value)
    }

    @Test
    fun `changing the query publishes it`() {
        viewModel.onQueryChange("rahman")

        assertEquals("rahman", viewModel.query.value)
    }

    @Test
    fun `filters start hidden`() {
        assertFalse(viewModel.filtersShown.value)
    }

    @Test
    fun `toggling the filters shows them`() {
        viewModel.toggleFilters()

        assertTrue(viewModel.filtersShown.value)
    }

    @Test
    fun `toggling the filters twice hides them`() {
        viewModel.toggleFilters()
        viewModel.toggleFilters()

        assertFalse(viewModel.filtersShown.value)
    }

    @Test
    fun `picking a new juz searches again`() = runTest(mainDispatcherRule.dispatcher) {
        viewModel.onQueryChange("q")
        runCurrent()
        interactor.calls.clear()

        viewModel.pickJuz(27)
        runCurrent()

        assertEquals(listOf("searchAyaInGuz(q, 27)"), interactor.calls)
    }

    @Test
    fun `picking the same juz again does not search again`() = runTest(mainDispatcherRule.dispatcher) {
        viewModel.pickJuz(27)
        viewModel.onQueryChange("q")
        runCurrent()
        interactor.calls.clear()

        viewModel.pickJuz(27)
        runCurrent()

        assertEquals(emptyList<String>(), interactor.calls)
    }

    @Test
    fun `picking the same juz again resets the sura`() = runTest(mainDispatcherRule.dispatcher) {
        viewModel.pickJuz(27)
        runCurrent()
        viewModel.pickSura(0)

        viewModel.pickJuz(27)

        assertEquals(SearchFilters(juz = 27), viewModel.filters.value)
    }

    @Test
    fun `picking a juz loads its suras`() = runTest(mainDispatcherRule.dispatcher) {
        viewModel.pickJuz(27)
        runCurrent()

        assertEquals(listOf(27), interactor.chaptersRequested)
    }

    @Test
    fun `picking all juz does not load suras`() = runTest(mainDispatcherRule.dispatcher) {
        viewModel.pickJuz(0)
        runCurrent()

        assertEquals(emptyList<Int>(), interactor.chaptersRequested)
    }

    @Test
    fun `with a juz picked the sura option maps through the juz suras`() = runTest(mainDispatcherRule.dispatcher) {
        interactor.surasByChapter[27] = flowOf(listOf(51, 52))
        viewModel.pickJuz(27)
        runCurrent()

        viewModel.pickSura(1)

        assertEquals(52, viewModel.filters.value.sura)
    }

    @Test
    fun `picking a sura before the juz suras load keeps the filters`() {
        viewModel.pickJuz(27)

        viewModel.pickSura(0)

        assertEquals(SearchFilters(juz = 27), viewModel.filters.value)
    }

    @Test
    fun `picking a quarter searches again`() = runTest(mainDispatcherRule.dispatcher) {
        viewModel.pickJuz(27)
        viewModel.pickHizb(2)
        viewModel.onQueryChange("q")
        runCurrent()
        interactor.calls.clear()

        viewModel.pickQuarter(3)
        runCurrent()

        assertEquals(listOf("searchWithSuraAndJuzAndHizbQuarter(q, 0, 27, 2, 3)"), interactor.calls)
    }

    @Test
    fun `query and filters are restored from the saved state`() {
        viewModel.onQueryChange("q")
        viewModel.pickJuz(27)
        viewModel.pickHizb(2)

        val restored = restoredViewModel()

        assertEquals("q" to SearchFilters(juz = 27, hizb = 2), restored.query.value to restored.filters.value)
    }

    @Test
    fun `a restored query searches again`() = runTest(mainDispatcherRule.dispatcher) {
        interactor.onSearchAya = { result(1) }
        viewModel.onQueryChange("q")

        val restored = restoredViewModel()
        runCurrent()

        assertEquals(result(1), restored.uiState.value.results)
    }

    @Test
    fun `nothing is searched when no query is restored`() = runTest(mainDispatcherRule.dispatcher) {
        val restored = restoredViewModel()
        runCurrent()

        assertEquals(SearchUiState() to emptyList<String>(), restored.uiState.value to interactor.calls)
    }

    @Test
    fun `a restored juz loads its suras`() = runTest(mainDispatcherRule.dispatcher) {
        interactor.surasByChapter[27] = flowOf(listOf(51, 52))
        viewModel.pickJuz(27)

        val restored = restoredViewModel()
        runCurrent()

        assertEquals(listOf(51, 52), restored.suras.value)
    }

    @Test
    fun `the shown filters are restored`() {
        viewModel.toggleFilters()

        assertTrue(restoredViewModel().filtersShown.value)
    }

    @Test
    fun `search without filters searches the whole mushaf`() = assertSearchCall(
        SearchFilters(), "searchAya(q)"
    )

    @Test
    fun `search with only a sura searches in that sura`() = assertSearchCall(
        SearchFilters(sura = 55), "searchAyaInSura(q, 55)"
    )

    @Test
    fun `search with only a juz searches in that juz`() = assertSearchCall(
        SearchFilters(juz = 27), "searchAyaInGuz(q, 27)"
    )

    @Test
    fun `search with a sura and juz searches in both`() = assertSearchCall(
        SearchFilters(juz = 27, sura = 55), "searchWithSuraAndJuz(q, 55, 27)"
    )

    @Test
    fun `search with a juz and hizb searches in the hizb`() = assertSearchCall(
        SearchFilters(juz = 27, hizb = 2), "searchWithSuraAndJuzAndHizb(q, 0, 27, 2)"
    )

    @Test
    fun `search with a juz hizb and quarter searches in the quarter`() = assertSearchCall(
        SearchFilters(juz = 27, sura = 55, hizb = 2, quarter = 3),
        "searchWithSuraAndJuzAndHizbQuarter(q, 55, 27, 2, 3)"
    )

    private fun assertSearchCall(filters: SearchFilters, expectedCall: String) =
        runTest(mainDispatcherRule.dispatcher) {
            if (filters.juz != 0) viewModel.pickJuz(filters.juz)
            runCurrent()
            if (filters.sura != 0) viewModel.pickSura(if (filters.juz == 0) filters.sura else 0)
            if (filters.hizb != 0) viewModel.pickHizb(filters.hizb)
            if (filters.quarter != 0) viewModel.pickQuarter(filters.quarter)

            viewModel.onQueryChange("q")
            runCurrent()

            assertEquals(listOf(expectedCall), interactor.calls)
        }

    /** In-memory [SearchInteractor]: records every call and answers through overridable lambdas. */
    private class FakeSearchInteractor : SearchInteractor {
        val calls = mutableListOf<String>()
        val surasByChapter = mutableMapOf<Int, Flow<List<Int>>>()

        var onSearchAya: suspend (String) -> List<SearchModel> = { emptyList() }
        var onSearchWithSuraAndJuzAndHizb: suspend () -> List<SearchModel> = { emptyList() }

        override suspend fun searchAya(inputQuery: String): List<SearchModel> {
            calls += "searchAya($inputQuery)"
            return onSearchAya(inputQuery)
        }

        override suspend fun searchAyaInGuz(inputQuery: String, guzNumber: Int): List<SearchModel> {
            calls += "searchAyaInGuz($inputQuery, $guzNumber)"
            return emptyList()
        }

        override suspend fun searchAyaInSura(inputQuery: String, suraNumber: Int): List<SearchModel> {
            calls += "searchAyaInSura($inputQuery, $suraNumber)"
            return emptyList()
        }

        val chaptersRequested = mutableListOf<Int>()

        /** Unseeded chapters hold only sura 55. */
        override fun getSurasInChapter(chapter: Int): Flow<List<Int>> {
            chaptersRequested += chapter
            return surasByChapter[chapter] ?: flowOf(listOf(55))
        }

        override suspend fun searchWithSuraAndJuz(
            inputSearch: String,
            selectedSura: Int,
            selectedJuz: Int
        ): List<SearchModel> {
            calls += "searchWithSuraAndJuz($inputSearch, $selectedSura, $selectedJuz)"
            return emptyList()
        }

        override suspend fun searchWithSuraAndJuzAndHizb(
            inputSearch: String,
            selectedSura: Int,
            selectedJuz: Int,
            selectedHezb: Int
        ): List<SearchModel> {
            calls += "searchWithSuraAndJuzAndHizb($inputSearch, $selectedSura, $selectedJuz, $selectedHezb)"
            return onSearchWithSuraAndJuzAndHizb()
        }

        override suspend fun searchWithSuraAndJuzAndHizbQuarter(
            inputSearch: String,
            selectedSura: Int,
            selectedJuz: Int,
            selectedHezb: Int,
            selectedQuarter: Int
        ): List<SearchModel> {
            calls += "searchWithSuraAndJuzAndHizbQuarter($inputSearch, $selectedSura, $selectedJuz, $selectedHezb, $selectedQuarter)"
            return emptyList()
        }
    }
}
