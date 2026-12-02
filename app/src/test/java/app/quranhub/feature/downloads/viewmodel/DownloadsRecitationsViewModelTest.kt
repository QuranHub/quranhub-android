package app.quranhub.feature.downloads.viewmodel

import app.quranhub.R
import app.quranhub.core.data.Constants
import app.quranhub.testutil.FakeAudioDownloadsStore
import app.quranhub.testutil.FakeQuranAudioDeletion
import app.quranhub.testutil.MainDispatcherRule
import app.quranhub.testutil.fakeApplication
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DownloadsRecitationsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(StandardTestDispatcher())

    private val application = fakeApplication(
        strings = mapOf(
            R.string.hafs_recitation to "Hafs",
            R.string.warsh_recitation to "Warsh",
            R.string.downloaded_reciters_num to "%d reciters"
        )
    )
    private val store = FakeAudioDownloadsStore()
    private val deletion = FakeQuranAudioDeletion()

    private fun TestScope.createViewModel(): DownloadsRecitationsViewModel {
        val viewModel = DownloadsRecitationsViewModel(application, store, deletion, mainDispatcherRule.dispatcher)
        runCurrent()
        return viewModel
    }

    @Test
    fun `the state is loading until the list is loaded`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = DownloadsRecitationsViewModel(application, store, deletion, mainDispatcherRule.dispatcher)

            assertTrue(viewModel.uiState.value.loading)
        }

    @Test
    fun `every recitation is listed by name in recitation order`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()

            assertFalse(viewModel.uiState.value.loading)
            assertEquals(listOf("Hafs", "Warsh"), viewModel.uiState.value.downloads.map { it.name })
            assertEquals(Constants.Recitation.NAMES_STR_IDS.size, viewModel.uiState.value.downloads.size)
        }

    @Test
    fun `a recitation without downloads is downloadable and not deletable`() =
        runTest(mainDispatcherRule.dispatcher) {
            val first = createViewModel().uiState.value.downloads.first()

            assertEquals("0 reciters", first.downloadedAmount)
            assertTrue(first.isDownloadable)
            assertFalse(first.isDeletable)
        }

    @Test
    fun `a recitation with downloaded reciters shows their number and is deletable`() =
        runTest(mainDispatcherRule.dispatcher) {
            store.downloadedRecitersCounts[1] = 3

            val downloads = createViewModel().uiState.value.downloads

            assertEquals("0 reciters", downloads[0].downloadedAmount)
            assertFalse(downloads[0].isDeletable)
            assertEquals("3 reciters", downloads[1].downloadedAmount)
            assertTrue(downloads[1].isDeletable)
            assertTrue(downloads[1].isDownloadable)
        }

    @Test
    fun `deleting a recitation deletes it and refreshes the list`() =
        runTest(mainDispatcherRule.dispatcher) {
            store.downloadedRecitersCounts[0] = 2
            deletion.onDelete = { store.downloadedRecitersCounts[0] = 0 }
            val viewModel = createViewModel()
            assertTrue(viewModel.uiState.value.downloads[0].isDeletable)

            viewModel.deleteRecitation(0)
            runCurrent()

            assertEquals(listOf("recitation:0"), deletion.calls)
            assertFalse(viewModel.uiState.value.downloads[0].isDeletable)
            assertEquals("0 reciters", viewModel.uiState.value.downloads[0].downloadedAmount)
        }

    @Test
    fun `deleting targets the given recitation only`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()

            viewModel.deleteRecitation(1)
            runCurrent()

            assertEquals(listOf("recitation:1"), deletion.calls)
        }

    @Test
    fun `a failing delete is swallowed and the list is not refreshed`() =
        runTest(mainDispatcherRule.dispatcher) {
            store.downloadedRecitersCounts[0] = 2
            deletion.failure = IllegalStateException("io error")
            val viewModel = createViewModel()
            store.downloadedRecitersCounts[0] = 5

            viewModel.deleteRecitation(0)
            runCurrent()

            assertEquals("2 reciters", viewModel.uiState.value.downloads[0].downloadedAmount)
        }

    @Test
    fun `a failing load shows an empty list`() =
        runTest(mainDispatcherRule.dispatcher) {
            store.failOnCounts = IllegalStateException("db closed")

            val viewModel = createViewModel()

            assertFalse(viewModel.uiState.value.loading)
            assertTrue(viewModel.uiState.value.downloads.isEmpty())
        }

    @Test
    fun `refresh picks up newly downloaded reciters`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()
            store.downloadedRecitersCounts[0] = 1

            viewModel.refresh()
            runCurrent()

            assertEquals("1 reciters", viewModel.uiState.value.downloads[0].downloadedAmount)
            assertTrue(viewModel.uiState.value.downloads[0].isDeletable)
        }
}
