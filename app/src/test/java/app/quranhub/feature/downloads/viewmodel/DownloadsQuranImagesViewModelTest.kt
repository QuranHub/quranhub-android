package app.quranhub.feature.downloads.viewmodel

import app.cash.turbine.test
import app.quranhub.core.data.Constants
import app.quranhub.feature.downloads.viewmodel.DownloadsQuranImagesViewModel.QuranImagesEvent
import app.quranhub.testutil.MainDispatcherRule
import app.quranhub.testutil.fakeApplication
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DownloadsQuranImagesViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(StandardTestDispatcher())

    private val pending = mutableListOf<Pair<String, (Boolean) -> Unit>>()

    private fun viewModel(online: Boolean = true) = DownloadsQuranImagesViewModel(
        fakeApplication(),
        initialRecitationId = Constants.Recitation.HAFS_ID,
        preloader = { url, onDone -> pending += url to onDone },
        isNetworkAvailable = { online },
    )

    @Test
    fun `download preloads every page of the selected mushaf`() {
        val viewModel = viewModel()
        viewModel.onRecitationSelected(Constants.Recitation.WARSH_ID)

        viewModel.startDownload()

        assertEquals(Constants.Quran.NUM_OF_PAGES, pending.size)
        assertEquals(Constants.Quran.WARSH_IMG_BASE_URL + "604.png", pending.last().first)
    }

    @Test
    fun `a second tap while downloading starts nothing`() {
        val viewModel = viewModel()
        viewModel.startDownload()

        viewModel.startDownload()

        assertEquals(Constants.Quran.NUM_OF_PAGES, pending.size)
    }

    @Test
    fun `offline download emits no internet and starts nothing`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = viewModel(online = false)
            viewModel.events.test {
                viewModel.startDownload()

                assertEquals(QuranImagesEvent.NoInternet, awaitItem())
            }
            assertTrue(pending.isEmpty())
            assertFalse(viewModel.uiState.value.downloading)
        }

    @Test
    fun `progress counts loaded pages`() {
        val viewModel = viewModel()
        viewModel.startDownload()

        pending.take(151).forEach { it.second(true) }

        assertEquals(0.25f, viewModel.uiState.value.progress, 0.001f)
        assertTrue(viewModel.uiState.value.downloading)
    }

    @Test
    fun `finishing every page completes then resets after a moment`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = viewModel()
            viewModel.events.test {
                viewModel.startDownload()
                pending.forEach { it.second(true) }

                assertEquals(QuranImagesEvent.DownloadComplete, awaitItem())
            }
            assertTrue(viewModel.uiState.value.completed)
            assertFalse(viewModel.uiState.value.downloading)

            advanceTimeBy(1501)
            runCurrent()

            assertFalse(viewModel.uiState.value.completed)
            assertEquals(0, viewModel.uiState.value.loadedPages)
        }

    @Test
    fun `pages that failed are reported instead of a complete download`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = viewModel()
        viewModel.events.test {
            viewModel.startDownload()
            pending.forEachIndexed { index, (_, onDone) -> onDone(index != 7) }

            assertEquals(QuranImagesEvent.PagesMissing, awaitItem())
            expectNoEvents()
        }
        assertEquals(false to false, viewModel.uiState.value.let { it.completed to it.downloading })
    }

    @Test
    fun `trying again after failed pages can complete`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = viewModel()
        viewModel.startDownload()
        pending.forEach { it.second(false) }
        pending.clear()

        viewModel.startDownload()
        pending.forEach { it.second(true) }

        assertTrue(viewModel.uiState.value.completed)
    }

    @Test
    fun `restarting right after completion is not reset midway`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = viewModel()
            viewModel.startDownload()
            pending.forEach { it.second(true) }
            pending.clear()
            viewModel.startDownload()
            pending.take(100).forEach { it.second(true) }

            advanceTimeBy(1501)
            runCurrent()
            pending.drop(100).forEach { it.second(true) }

            assertTrue(viewModel.uiState.value.completed)
        }
}
