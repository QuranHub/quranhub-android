package app.quranhub.feature.downloads.viewmodel

import app.cash.turbine.test
import app.quranhub.R
import app.quranhub.core.data.local.prefs.AppPreferencesManager
import app.quranhub.feature.downloads.model.DisplayableDownload
import app.quranhub.feature.downloads.viewmodel.DownloadsSurasViewModel.SuraDownloadEvent
import app.quranhub.testutil.FakeAudioDownloadsStore
import app.quranhub.testutil.FakeQuranAudioDeletion
import app.quranhub.testutil.FakeQuranAudioDownloads
import app.quranhub.testutil.InMemoryPreferencesApplication
import app.quranhub.testutil.MainDispatcherRule
import app.quranhub.testutil.fakeApplicationWithPreferences
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DownloadsSurasViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(StandardTestDispatcher())

    private val preferences = InMemoryPreferencesApplication()
    private val application = fakeApplicationWithPreferences(
        preferences,
        stringArrays = mapOf(R.array.sura_name to arrayOf("Al-Fatihah", "Al-Baqarah", "Aal-Imran"))
    )
    private val store = FakeAudioDownloadsStore()
    private val deletion = FakeQuranAudioDeletion()
    private val downloads = FakeQuranAudioDownloads()
    private var online = true

    private fun createViewModel(recitationId: Int = 0, reciterId: String = "a") = DownloadsSurasViewModel(
        application, recitationId, reciterId, store, deletion, downloads, mainDispatcherRule.dispatcher
    ) { online }

    /** A ViewModel whose list is on screen. */
    private fun TestScope.shownViewModel() = createViewModel().also {
        it.uiState.launchIn(backgroundScope)
        runCurrent()
    }

    // region listing

    @Test
    fun `the state is loading until the list is loaded`() {
        assertEquals(DownloadsUiState<Int>(), createViewModel().uiState.value)
    }

    @Test
    fun `suras are listed in order, without a count`() = runTest(mainDispatcherRule.dispatcher) {
        store.setSuras(0, "a", complete = listOf(2), partial = listOf(3))

        assertEquals(
            DownloadsUiState(
                loading = false,
                downloads = listOf(
                    DisplayableDownload(1, "Al-Fatihah", null, isDownloadable = true, isDeletable = false),
                    DisplayableDownload(2, "Al-Baqarah", null, isDownloadable = false, isDeletable = true),
                    DisplayableDownload(3, "Aal-Imran", null, isDownloadable = true, isDeletable = true),
                ),
            ),
            shownViewModel().uiState.value,
        )
    }

    @Test
    fun `audio of another reciter or recitation doesn't count`() = runTest(mainDispatcherRule.dispatcher) {
        store.setSuras(1, "a", complete = listOf(1))
        store.setSuras(0, "other", complete = listOf(2, 3))

        assertTrue(shownViewModel().uiState.value.downloads.none { it.isDeletable })
    }

    @Test
    fun `the list follows the downloads`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = shownViewModel()

        store.setSuras(0, "a", complete = listOf(1))
        runCurrent()

        assertEquals(listOf(true, false, false), viewModel.uiState.value.downloads.map { it.isDeletable })
    }

    // endregion

    // region delete

    @Test
    fun `deleting a sura deletes it for this reciter`() = runTest(mainDispatcherRule.dispatcher) {
        createViewModel().deleteSura(2)
        runCurrent()

        assertEquals(listOf("sura:0:a:2"), deletion.calls)
    }

    @Test
    fun `a delete that fails leaves the list as it is`() = runTest(mainDispatcherRule.dispatcher) {
        store.setSuras(0, "a", complete = listOf(1))
        deletion.failure = IllegalStateException("io error")
        val viewModel = shownViewModel()

        viewModel.deleteSura(1)
        runCurrent()

        assertTrue(viewModel.uiState.value.downloads[0].isDeletable)
    }

    // endregion

    // region download

    @Test
    fun `downloading a sura starts the download and says so`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel(recitationId = 0, reciterId = "a")

            viewModel.events.test {
                viewModel.downloadSura(3)
                runCurrent()

                assertEquals(SuraDownloadEvent.Started, awaitItem())
                expectNoEvents()
            }
            assertEquals(listOf("sura:0:a:3"), downloads.calls)
        }

    @Test
    fun `downloading a sura persists the reciter when the recitation is the saved one`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel(recitationId = 0, reciterId = "a")

            viewModel.downloadSura(1)
            runCurrent()

            assertEquals("a", AppPreferencesManager.getReciterSheikhSetting(preferences))
        }

    @Test
    fun `downloading a sura does not touch the saved reciter for another recitation`() =
        runTest(mainDispatcherRule.dispatcher) {
            AppPreferencesManager.persistReciterSheikhSetting(preferences, "saved")
            val viewModel = createViewModel(recitationId = 1, reciterId = "a")

            viewModel.downloadSura(1)
            runCurrent()

            assertEquals("saved", AppPreferencesManager.getReciterSheikhSetting(preferences))
        }

    @Test
    fun `downloading a sura offline starts nothing and tells the user`() =
        runTest(mainDispatcherRule.dispatcher) {
            online = false
            val viewModel = createViewModel()

            viewModel.events.test {
                viewModel.downloadSura(1)
                runCurrent()

                assertEquals(SuraDownloadEvent.NoInternet, awaitItem())
                expectNoEvents()
            }
            assertTrue(downloads.calls.isEmpty())
        }

    @Test
    fun `a download that can't be queued emits no event and keeps the saved reciter`() =
        runTest(mainDispatcherRule.dispatcher) {
            downloads.failure = IllegalStateException("db closed")
            val viewModel = createViewModel()

            viewModel.events.test {
                viewModel.downloadSura(1)
                runCurrent()

                expectNoEvents()
            }
            assertNull(AppPreferencesManager.getReciterSheikhSetting(preferences))
        }

    // endregion
}
