package app.quranhub.feature.downloads.viewmodel

import app.cash.turbine.test
import app.quranhub.R
import app.quranhub.core.data.Constants
import app.quranhub.core.data.local.entity.Reciter
import app.quranhub.core.data.model.ReciterModel
import app.quranhub.feature.downloads.viewmodel.BaseDownloadsViewModel.DownloadsEvent
import app.quranhub.testutil.FakeAudioDownloadsStore
import app.quranhub.testutil.FakeQuranAudioDeletion
import app.quranhub.testutil.FakeQuranAudioDownloads
import app.quranhub.testutil.FakeRemoteReciters
import app.quranhub.testutil.InMemoryPreferencesApplication
import app.quranhub.testutil.MainDispatcherRule
import app.quranhub.testutil.fakeApplicationWithPreferences
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * The first load starts while the ViewModel is being constructed. These tests make that start
 * eager (`Dispatchers.Main.immediate` does so in production): Main and the work dispatcher are
 * both unconfined, so the load runs inside the constructor and sees any property that is not
 * assigned yet.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DownloadsViewModelStartupTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(UnconfinedTestDispatcher())

    private val workDispatcher = UnconfinedTestDispatcher()
    private val application = fakeApplicationWithPreferences(
        InMemoryPreferencesApplication(),
        strings = mapOf(
            R.string.hafs_recitation to "Hafs",
            R.string.warsh_recitation to "Warsh",
            R.string.downloaded_reciters_num to "%d reciters",
            R.string.downloaded_amount_suras to "%d suras"
        ),
        stringArrays = mapOf(R.array.sura_name to arrayOf("Al-Fatihah", "Al-Baqarah", "Aal-Imran"))
    )
    private val store = FakeAudioDownloadsStore()
    private val deletion = FakeQuranAudioDeletion()
    private val downloads = FakeQuranAudioDownloads()
    private val remote = FakeRemoteReciters()

    @Test
    fun `the recitations list is loaded when the ViewModel is created`() = runTest {
        store.downloadedRecitersCounts[0] = 2

        val viewModel = DownloadsRecitationsViewModel(application, store, deletion, workDispatcher)

        assertFalse(viewModel.uiState.value.loading)
        assertEquals(
            listOf("2 reciters", "0 reciters"),
            viewModel.uiState.value.downloads.map { it.downloadedAmount }
        )
    }

    @Test
    fun `the suras list is loaded when the ViewModel is created`() = runTest {
        store.downloadedSuras[0 to "a"] = listOf(2)

        val viewModel = DownloadsSurasViewModel(
            application, 0, "a", store, deletion, downloads, workDispatcher
        )

        assertFalse(viewModel.uiState.value.loading)
        assertEquals(
            listOf(false, true, false),
            viewModel.uiState.value.downloads.map { it.isDeletable }
        )
    }

    @Test
    fun `the reciters list is loaded when the ViewModel is created`() = runTest {
        remote.recitersByKey[Constants.Recitation.keyForRecitation(0)] = listOf(model("a"), model("b"))

        val viewModel = DownloadsRecitersViewModel(
            application, 0, remote, store, deletion, downloads, workDispatcher
        )

        assertFalse(viewModel.uiState.value.loading)
        assertEquals(listOf("Name a", "Name b"), viewModel.uiState.value.downloads.map { it.name })
    }

    @Test
    fun `the reciters loaded at creation are kept for a later download tap`() = runTest {
        remote.recitersByKey[Constants.Recitation.keyForRecitation(0)] = listOf(model("a"))
        val viewModel = DownloadsRecitersViewModel(
            application, 0, remote, store, deletion, downloads, workDispatcher
        )

        viewModel.events.test {
            viewModel.onDownloadItem(0)

            assertEquals(DownloadsEvent.OpenAudioDownloadAmountDialog(0, "a"), awaitItem())
        }
        assertEquals(Reciter("a", "Name a", "Nation a", "https://audio/a"), viewModel.reciterAt(0))
        assertTrue(viewModel.uiState.value.downloads.isNotEmpty())
    }

    private fun model(id: String) = ReciterModel(
        id = id, name = mapOf("en" to "Name $id"), nationality = mapOf("en" to "Nation $id"),
        audioBaseUrl = "https://audio/$id"
    )
}
