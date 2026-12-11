package app.quranhub.feature.mushaf.viewmodel

import app.cash.turbine.test
import app.quranhub.R
import app.quranhub.core.data.model.SearchModel
import app.quranhub.feature.mushaf.interactor.SearchInteractor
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
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(StandardTestDispatcher())

    private val errorMessage = "search failed"
    private val application = fakeApplication(strings = mapOf(R.string.search_failed to errorMessage))
    private val interactor = FakeSearchInteractor()
    private val viewModel = SearchViewModel(application, interactor)

    private fun result(vararg ids: Int) = ids.map { SearchModel(id = it) }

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

                viewModel.simpleSearch("query")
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

            viewModel.simpleSearch("query")
            runCurrent()

            assertEquals(SearchUiState(loading = false, results = emptyList()), viewModel.uiState.value)
        }

    @Test
    fun `late result of a superseded search is not published over the latest one`() =
        runTest(mainDispatcherRule.dispatcher) {
            val first = CompletableDeferred<List<SearchModel>>()
            val second = CompletableDeferred<List<SearchModel>>()
            interactor.onSearchAya = { query -> if (query == "first") first.await() else second.await() }

            viewModel.simpleSearch("first")
            runCurrent()
            viewModel.simpleSearch("second")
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
                viewModel.simpleSearch("first")
                runCurrent()
                viewModel.simpleSearch("second")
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
                viewModel.simpleSearch("query")
                runCurrent()

                assertEquals(SearchEvent.ShowError(errorMessage), awaitItem())
                assertEquals(SearchUiState(loading = false, results = null), viewModel.uiState.value)
            }
        }

    @Test
    fun `failing search discards the results of the previous search`() =
        runTest(mainDispatcherRule.dispatcher) {
            interactor.onSearchAya = { query -> if (query == "ok") result(1) else throw IllegalStateException() }
            viewModel.simpleSearch("ok")
            runCurrent()

            viewModel.simpleSearch("boom")
            runCurrent()

            assertNull(viewModel.uiState.value.results)
        }

    @Test
    fun `search works again after a failure`() = runTest(mainDispatcherRule.dispatcher) {
        interactor.onSearchAya = { query -> if (query == "boom") throw IllegalStateException() else result(7) }
        viewModel.simpleSearch("boom")
        runCurrent()

        viewModel.simpleSearch("ok")
        runCurrent()

        assertEquals(SearchUiState(loading = false, results = result(7)), viewModel.uiState.value)
    }

    @Test
    fun `cancellation thrown by the interactor is not reported as an error`() =
        runTest(mainDispatcherRule.dispatcher) {
            interactor.onSearchAya = { throw CancellationException("cancelled") }

            viewModel.events.test {
                viewModel.simpleSearch("query")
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

            viewModel.simpleSearch("query")
            runCurrent()

            assertEquals(SearchUiState(loading = true), viewModel.uiState.value)
        }

    @Test
    fun `simple search forwards the query`() = runTest(mainDispatcherRule.dispatcher) {
        viewModel.simpleSearch("rahman")
        runCurrent()

        assertEquals(listOf("searchAya(rahman)"), interactor.calls)
    }

    @Test
    fun `search with sura forwards the query and sura number`() = runTest(mainDispatcherRule.dispatcher) {
        viewModel.searchWithSura("rahman", suraNumber = 55)
        runCurrent()

        assertEquals(listOf("searchAyaInSura(rahman, 55)"), interactor.calls)
    }

    @Test
    fun `search with juz forwards the query and juz number`() = runTest(mainDispatcherRule.dispatcher) {
        viewModel.searchWithJuz("rahman", juzNumber = 27)
        runCurrent()

        assertEquals(listOf("searchAyaInGuz(rahman, 27)"), interactor.calls)
    }

    @Test
    fun `search with sura and juz forwards both selections in order`() =
        runTest(mainDispatcherRule.dispatcher) {
            viewModel.searchWithSuraAndJuz("rahman", selectedSura = 55, selectedJuz = 27)
            runCurrent()

            assertEquals(listOf("searchWithSuraAndJuz(rahman, 55, 27)"), interactor.calls)
        }

    @Test
    fun `search with sura juz and hezb forwards all selections in order`() =
        runTest(mainDispatcherRule.dispatcher) {
            viewModel.searchWithSuraAndJuzAndHizb("rahman", selectedSura = 55, selectedJuz = 27, selectedHezb = 2)
            runCurrent()

            assertEquals(listOf("searchWithSuraAndJuzAndHizb(rahman, 55, 27, 2)"), interactor.calls)
        }

    @Test
    fun `search with sura juz hezb and quarter forwards all selections in order`() =
        runTest(mainDispatcherRule.dispatcher) {
            viewModel.searchWithSuraAndJuzAndHizbQuarter(
                "rahman", selectedSura = 55, selectedJuz = 27, selectedHezb = 2, selectedQuarter = 3
            )
            runCurrent()

            assertEquals(listOf("searchWithSuraAndJuzAndHizbQuarter(rahman, 55, 27, 2, 3)"), interactor.calls)
        }

    @Test
    fun `search by sura juz and hezb publishes the interactor results`() =
        runTest(mainDispatcherRule.dispatcher) {
            interactor.onSearchWithSuraAndJuzAndHizb = { result(5) }

            viewModel.searchWithSuraAndJuzAndHizb("q", 0, 1, 1)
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

                viewModel.getChapterSuras(1)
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
            viewModel.getChapterSuras(1)
            runCurrent()

            viewModel.getChapterSuras(2)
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
            viewModel.getChapterSuras(1)
            runCurrent()

            viewModel.events.test {
                viewModel.getChapterSuras(2)
                runCurrent()

                assertEquals(SearchEvent.ShowError(errorMessage), awaitItem())
                assertEquals(listOf(1), viewModel.suras.value)
            }
        }

    @Test
    fun `chapter suras failure does not touch the search state`() = runTest(mainDispatcherRule.dispatcher) {
        interactor.surasByChapter[1] = flow { throw IllegalStateException("db closed") }

        viewModel.getChapterSuras(1)
        runCurrent()

        assertEquals(SearchUiState(), viewModel.uiState.value)
    }

    @Test
    fun `a new search keeps showing the previous results while it loads`() =
        runTest(mainDispatcherRule.dispatcher) {
            val pending = CompletableDeferred<List<SearchModel>>()
            interactor.onSearchAya = { query -> if (query == "first") result(1) else pending.await() }
            viewModel.simpleSearch("first")
            runCurrent()

            viewModel.simpleSearch("second")
            runCurrent()

            assertEquals(SearchUiState(loading = true, results = result(1)), viewModel.uiState.value)
        }

    @Test
    fun `searching a blank query clears the results without asking the interactor`() =
        runTest(mainDispatcherRule.dispatcher) {
            interactor.onSearchAya = { result(1) }
            viewModel.simpleSearch("first")
            runCurrent()

            viewModel.search(" ", SearchFilters(juz = 1))
            runCurrent()

            assertEquals(SearchUiState(loading = false, results = emptyList()), viewModel.uiState.value)
            assertEquals(listOf("searchAya(first)"), interactor.calls)
        }

    @Test
    fun `searching a blank query drops a pending search`() = runTest(mainDispatcherRule.dispatcher) {
        val pending = CompletableDeferred<List<SearchModel>>()
        interactor.onSearchAya = { pending.await() }
        viewModel.search("first", SearchFilters())
        runCurrent()

        viewModel.search("", SearchFilters())
        pending.complete(result(1))
        runCurrent()

        assertEquals(SearchUiState(loading = false, results = emptyList()), viewModel.uiState.value)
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
            viewModel.search("q", filters)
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

        override fun getSurasInChapter(chapter: Int): Flow<List<Int>> =
            surasByChapter.getValue(chapter)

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
