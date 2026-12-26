package app.quranhub.feature.downloads.viewmodel

import app.cash.turbine.test
import app.quranhub.R
import app.quranhub.core.data.local.prefs.AppPreferencesManager
import app.quranhub.feature.downloads.viewmodel.BaseDownloadsViewModel.DownloadsEvent
import app.quranhub.testutil.FakeAudioDownloadsStore
import app.quranhub.testutil.FakeQuranAudioDeletion
import app.quranhub.testutil.FakeQuranAudioDownloads
import app.quranhub.testutil.InMemoryPreferencesApplication
import app.quranhub.testutil.MainDispatcherRule
import app.quranhub.testutil.fakeApplicationWithPreferences
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    private fun TestScope.createViewModel(recitationId: Int = 0, reciterId: String = "a"): DownloadsSurasViewModel {
        val viewModel = DownloadsSurasViewModel(
            application, recitationId, reciterId, store, deletion, downloads, mainDispatcherRule.dispatcher
        ) { online }
        runCurrent()
        return viewModel
    }

    private fun DownloadsSurasViewModel.items() = uiState.value.downloads

    // region listing

    @Test
    fun `the state is loading until the list is loaded`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = DownloadsSurasViewModel(
                application, 0, "a", store, deletion, downloads, mainDispatcherRule.dispatcher
            )

            assertTrue(viewModel.uiState.value.loading)
        }

    @Test
    fun `suras are listed by name in order`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()

            assertFalse(viewModel.uiState.value.loading)
            assertEquals(listOf("Al-Fatihah", "Al-Baqarah", "Aal-Imran"), viewModel.items().map { it.name })
        }

    @Test
    fun `a sura without downloaded audio is downloadable and not deletable`() =
        runTest(mainDispatcherRule.dispatcher) {
            val item = createViewModel().items().first()

            assertTrue(item.isDownloadable)
            assertFalse(item.isDeletable)
        }

    @Test
    fun `a sura with downloaded audio is deletable and not downloadable`() =
        runTest(mainDispatcherRule.dispatcher) {
            store.downloadedSuras[0 to "a"] = listOf(2)

            val items = createViewModel().items()

            assertEquals(listOf(true, false, true), items.map { it.isDownloadable })
            assertEquals(listOf(false, true, false), items.map { it.isDeletable })
        }

    @Test
    fun `a sura that misses some ayas is both downloadable and deletable`() =
        runTest(mainDispatcherRule.dispatcher) {
            store.partialSuras[0 to "a"] = listOf(2)

            val item = createViewModel().items()[1]

            assertTrue(item.isDownloadable)
            assertTrue(item.isDeletable)
        }

    @Test
    fun `downloaded audio is looked up for the recitation and reciter of the view model`() =
        runTest(mainDispatcherRule.dispatcher) {
            store.downloadedSuras[1 to "a"] = listOf(1)
            store.downloadedSuras[0 to "other"] = listOf(2, 3)

            val items = createViewModel(recitationId = 0, reciterId = "a").items()

            assertTrue(items.all { it.isDownloadable })
        }

    @Test
    fun `a sura listing has no downloaded amount text`() =
        runTest(mainDispatcherRule.dispatcher) {
            assertEquals(null, createViewModel().items().first().downloadedAmount)
        }

    // endregion

    // region delete

    @Test
    fun `deleting a sura deletes it by its one-based id and refreshes the list`() =
        runTest(mainDispatcherRule.dispatcher) {
            store.downloadedSuras[0 to "a"] = listOf(2)
            deletion.onDelete = { store.downloadedSuras[0 to "a"] = emptyList() }
            val viewModel = createViewModel()
            assertTrue(viewModel.items()[1].isDeletable)

            viewModel.deleteSura(1)
            runCurrent()

            assertEquals(listOf("sura:0:a:2"), deletion.calls)
            assertFalse(viewModel.items()[1].isDeletable)
            assertTrue(viewModel.items()[1].isDownloadable)
        }

    @Test
    fun `a failing delete is swallowed and the list is not refreshed`() =
        runTest(mainDispatcherRule.dispatcher) {
            store.downloadedSuras[0 to "a"] = listOf(1)
            deletion.failure = IllegalStateException("io error")
            val viewModel = createViewModel()
            store.downloadedSuras[0 to "a"] = emptyList()

            viewModel.deleteSura(0)
            runCurrent()

            assertTrue(viewModel.items()[0].isDeletable)
        }

    // endregion

    // region download

    @Test
    fun `downloading a sura starts the download and emits DownloadStarted`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel(recitationId = 0, reciterId = "a")

            viewModel.events.test {
                viewModel.downloadSura(2)
                runCurrent()

                assertEquals(DownloadsEvent.DownloadStarted, awaitItem())
                expectNoEvents()
            }
            assertEquals(listOf("sura:0:a:3"), downloads.calls)
        }

    @Test
    fun `downloading a sura persists the reciter when the recitation is the saved one`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel(recitationId = 0, reciterId = "a")

            viewModel.downloadSura(0)
            runCurrent()

            assertEquals("a", AppPreferencesManager.getReciterSheikhSetting(preferences))
        }

    @Test
    fun `downloading a sura does not touch the saved reciter for another recitation`() =
        runTest(mainDispatcherRule.dispatcher) {
            AppPreferencesManager.persistReciterSheikhSetting(preferences, "saved")
            val viewModel = createViewModel(recitationId = 1, reciterId = "a")

            viewModel.downloadSura(0)
            runCurrent()

            assertEquals("saved", AppPreferencesManager.getReciterSheikhSetting(preferences))
        }

    @Test
    fun `downloading a sura offline starts nothing and tells the user`() =
        runTest(mainDispatcherRule.dispatcher) {
            online = false
            val viewModel = createViewModel()

            viewModel.events.test {
                viewModel.downloadSura(0)
                runCurrent()

                assertEquals(DownloadsEvent.NoInternet, awaitItem())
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
                viewModel.downloadSura(0)
                runCurrent()

                expectNoEvents()
            }
            assertNull(AppPreferencesManager.getReciterSheikhSetting(preferences))
        }

    // endregion
}
