package app.quranhub.feature.downloads.viewmodel

import app.quranhub.R
import app.quranhub.feature.downloads.model.DisplayableDownload
import app.quranhub.testutil.FakeAudioDownloadsStore
import app.quranhub.testutil.FakeQuranAudioDeletion
import app.quranhub.testutil.MainDispatcherRule
import app.quranhub.testutil.fakeApplication
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DownloadsRecitationsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(StandardTestDispatcher())

    private val application = fakeApplication(
        strings = mapOf(R.string.hafs_recitation to "Hafs", R.string.warsh_recitation to "Warsh")
    )
    private val store = FakeAudioDownloadsStore()
    private val deletion = FakeQuranAudioDeletion()

    private fun createViewModel() =
        DownloadsRecitationsViewModel(application, store, deletion, mainDispatcherRule.dispatcher)

    /** A ViewModel whose list is on screen. */
    private fun TestScope.shownViewModel() = createViewModel().also {
        it.uiState.launchIn(backgroundScope)
        runCurrent()
    }

    @Test
    fun `the state is loading until the list is loaded`() {
        assertEquals(DownloadsUiState<Int>(), createViewModel().uiState.value)
    }

    @Test
    fun `a recitation without downloads is downloadable and not deletable`() = runTest(mainDispatcherRule.dispatcher) {
        assertEquals(
            DownloadsUiState(
                loading = false,
                downloads = listOf(
                    DisplayableDownload(0, "Hafs", downloadedCount = 0, isDownloadable = true, isDeletable = false),
                    DisplayableDownload(1, "Warsh", downloadedCount = 0, isDownloadable = true, isDeletable = false),
                ),
            ),
            shownViewModel().uiState.value,
        )
    }

    @Test
    fun `a recitation counts its reciters with audio and is deletable`() = runTest(mainDispatcherRule.dispatcher) {
        store.setSuras(1, "a", complete = 1..3)
        store.setSuras(1, "b", partial = listOf(2))

        val warsh = shownViewModel().uiState.value.downloads[1]

        assertEquals(
            DisplayableDownload(1, "Warsh", downloadedCount = 2, isDownloadable = true, isDeletable = true), warsh
        )
    }

    @Test
    fun `the list follows the downloads`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = shownViewModel()

        store.setSuras(0, "a", complete = listOf(1))
        runCurrent()

        assertEquals(listOf(1, 0), viewModel.uiState.value.downloads.map { it.downloadedCount })
    }

    @Test
    fun `downloads that can't be read leave the list empty`() = runTest(mainDispatcherRule.dispatcher) {
        store.failure = IllegalStateException("db closed")

        assertEquals(DownloadsUiState<Int>(loading = false), shownViewModel().uiState.value)
    }

    @Test
    fun `deleting a recitation deletes only its audio`() = runTest(mainDispatcherRule.dispatcher) {
        createViewModel().deleteRecitation(1)
        runCurrent()

        assertEquals(listOf("recitation:1"), deletion.calls)
    }

    @Test
    fun `a delete that fails leaves the list as it is`() = runTest(mainDispatcherRule.dispatcher) {
        store.setSuras(0, "a", complete = listOf(1))
        deletion.failure = IllegalStateException("io error")
        val viewModel = shownViewModel()

        viewModel.deleteRecitation(0)
        runCurrent()

        assertEquals(listOf(true, false), viewModel.uiState.value.downloads.map { it.isDeletable })
    }
}
