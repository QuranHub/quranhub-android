package app.quranhub.feature.downloads.viewmodel

import android.app.Application
import app.quranhub.feature.downloads.model.DisplayableDownload
import app.quranhub.testutil.MainDispatcherRule
import app.quranhub.testutil.fakeApplication
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BaseDownloadsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(StandardTestDispatcher())

    private val application = fakeApplication()

    private class TestDownloadsViewModel(
        application: Application,
        dispatcher: CoroutineDispatcher,
        private val load: suspend (callNumber: Int) -> List<DisplayableDownload>
    ) : BaseDownloadsViewModel(application, dispatcher) {
        var loadCalls = 0
            private set

        init {
            refresh()
        }

        override suspend fun loadDownloads(): List<DisplayableDownload> = load(++loadCalls)
    }

    private fun items(vararg names: String) = names.map { DisplayableDownload(it) }

    private fun viewModel(load: suspend (Int) -> List<DisplayableDownload>) =
        TestDownloadsViewModel(application, mainDispatcherRule.dispatcher, load)

    private fun BaseDownloadsViewModel.names() = uiState.value.downloads.map { it.name }

    @Test
    fun `the state is loading and empty until the first load finishes`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = viewModel { items("a") }

            assertTrue(viewModel.uiState.value.loading)
            assertTrue(viewModel.uiState.value.downloads.isEmpty())
        }

    @Test
    fun `the first load runs on creation and exposes the list`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = viewModel { items("a", "b") }
            runCurrent()

            assertFalse(viewModel.uiState.value.loading)
            assertEquals(listOf("a", "b"), viewModel.names())
            assertEquals(1, viewModel.loadCalls)
        }

    @Test
    fun `refresh reloads the list`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = viewModel { call -> items("load $call") }
            runCurrent()

            viewModel.refresh()
            runCurrent()

            assertEquals(listOf("load 2"), viewModel.names())
        }

    @Test
    fun `refresh shows loading while it runs and keeps the previous list`() =
        runTest(mainDispatcherRule.dispatcher) {
            val gate = CompletableDeferred<Unit>()
            val viewModel = viewModel { call ->
                if (call > 1) gate.await()
                items("load $call")
            }
            runCurrent()

            viewModel.refresh()
            runCurrent()

            assertTrue(viewModel.uiState.value.loading)
            assertEquals(listOf("load 1"), viewModel.names())
            gate.complete(Unit)
            runCurrent()
            assertFalse(viewModel.uiState.value.loading)
        }

    @Test
    fun `a failing load stops loading and shows an empty list`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = viewModel { call ->
                if (call == 1) items("a") else throw IllegalStateException("db closed")
            }
            runCurrent()

            viewModel.refresh()
            runCurrent()

            assertFalse(viewModel.uiState.value.loading)
            assertTrue(viewModel.uiState.value.downloads.isEmpty())
        }

    @Test
    fun `a refresh after a failed load recovers`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = viewModel { call ->
                if (call == 1) throw IllegalStateException("db closed") else items("ok")
            }
            runCurrent()

            viewModel.refresh()
            runCurrent()

            assertEquals(listOf("ok"), viewModel.names())
        }

    @Test
    fun `KNOWN ISSUE overlapping refreshes are not ordered so a slower older load overwrites the newer one`() =
        runTest(mainDispatcherRule.dispatcher) {
            val gates = mutableMapOf<Int, CompletableDeferred<Unit>>()
            val viewModel = viewModel { call ->
                if (call > 1) gates.getOrPut(call) { CompletableDeferred() }.await()
                items("load $call")
            }
            runCurrent()
            viewModel.refresh() // load 2
            runCurrent()
            viewModel.refresh() // load 3
            runCurrent()

            gates.getValue(3).complete(Unit)
            runCurrent()
            assertEquals(listOf("load 3"), viewModel.names())
            gates.getValue(2).complete(Unit)
            runCurrent()

            assertEquals(listOf("load 2"), viewModel.names())
        }
}
