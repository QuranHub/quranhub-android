package app.quranhub.feature.downloads.viewmodel

import app.quranhub.core.data.Constants
import app.quranhub.core.data.local.entity.Reciter
import app.quranhub.core.data.model.ReciterModel
import app.quranhub.feature.downloads.model.DisplayableDownload
import app.quranhub.testutil.FakeAudioDownloadsStore
import app.quranhub.testutil.FakeQuranAudioDeletion
import app.quranhub.testutil.FakeRemoteReciters
import app.quranhub.testutil.InMemoryPreferencesApplication
import app.quranhub.testutil.MainDispatcherRule
import app.quranhub.testutil.fakeApplicationWithPreferences
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.util.Locale

@OptIn(ExperimentalCoroutinesApi::class)
class DownloadsRecitersViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(StandardTestDispatcher())

    private lateinit var originalLocale: Locale
    private val application = fakeApplicationWithPreferences(InMemoryPreferencesApplication())
    private val remote = FakeRemoteReciters()
    private val store = FakeAudioDownloadsStore()
    private val deletion = FakeQuranAudioDeletion()

    @Before
    fun setUp() {
        originalLocale = Locale.getDefault()
        Locale.setDefault(Locale.ENGLISH)
    }

    @After
    fun tearDown() {
        Locale.setDefault(originalLocale)
    }

    private fun reciter(id: String) = Reciter(id, "Name $id", "Nation $id", "https://audio/$id")

    private fun seedRemote(vararg ids: String, recitationId: Int = HAFS) {
        remote.recitersByKey[Constants.Recitation.keyForRecitation(recitationId)] = ids.map { id ->
            ReciterModel(
                id = id, name = mapOf("en" to "Name $id"), nationality = mapOf("en" to "Nation $id"),
                audioBaseUrl = "https://audio/$id"
            )
        }
    }

    private fun createViewModel(recitationId: Int = HAFS) =
        DownloadsRecitersViewModel(application, recitationId, remote, store, deletion, mainDispatcherRule.dispatcher)

    /** A ViewModel whose list is on screen. */
    private fun TestScope.shownViewModel(recitationId: Int = HAFS) = createViewModel(recitationId).also {
        it.uiState.launchIn(backgroundScope)
        runCurrent()
    }

    private fun TestScope.shownRows(recitationId: Int = HAFS) = shownViewModel(recitationId).uiState.value.downloads

    // region listing

    @Test
    fun `the state is loading until the list is loaded`() {
        assertEquals(DownloadsUiState<String>(), createViewModel().uiState.value)
    }

    @Test
    fun `remote reciters are listed with their localized names`() = runTest(mainDispatcherRule.dispatcher) {
        seedRemote("a", "b")

        assertEquals(
            DownloadsUiState(
                loading = false,
                downloads = listOf(
                    DisplayableDownload("a", "Name a", downloadedCount = 0, isDownloadable = true, isDeletable = false),
                    DisplayableDownload("b", "Name b", downloadedCount = 0, isDownloadable = true, isDeletable = false),
                ),
            ),
            shownViewModel().uiState.value,
        )
    }

    @Test
    fun `only the reciters and downloads of the recitation are listed`() = runTest(mainDispatcherRule.dispatcher) {
        seedRemote("w", recitationId = WARSH)
        seedRemote("h", recitationId = HAFS)
        store.setSuras(WARSH, "w", complete = listOf(1))
        store.setSuras(HAFS, "w", complete = 1..4)

        val row = shownRows(recitationId = WARSH).single()

        assertEquals("w" to 1, row.id to row.downloadedCount)
    }

    @Test
    fun `each reciter counts its own suras`() = runTest(mainDispatcherRule.dispatcher) {
        seedRemote("a", "b")
        store.setSuras(HAFS, "b", complete = listOf(5), partial = listOf(6))

        val rows = shownRows()

        assertEquals(listOf(0, 2), rows.map { it.downloadedCount })
        assertEquals(listOf(false, true), rows.map { it.isDeletable })
    }

    @Test
    fun `a reciter with 113 suras is still downloadable`() = runTest(mainDispatcherRule.dispatcher) {
        seedRemote("a")
        store.setSuras(HAFS, "a", complete = 1..113)

        assertTrue(shownRows().single().isDownloadable)
    }

    @Test
    fun `a reciter with all 114 suras is no longer downloadable`() = runTest(mainDispatcherRule.dispatcher) {
        seedRemote("a")
        store.setSuras(HAFS, "a", complete = 1..114)

        assertFalse(shownRows().single().isDownloadable)
    }

    @Test
    fun `a reciter whose 114th sura misses some ayas is still downloadable`() = runTest(mainDispatcherRule.dispatcher) {
        seedRemote("a")
        store.setSuras(HAFS, "a", complete = 1..113, partial = listOf(114))

        assertTrue(shownRows().single().isDownloadable)
    }

    @Test
    fun `the list follows the downloads`() = runTest(mainDispatcherRule.dispatcher) {
        seedRemote("a")
        val viewModel = shownViewModel()

        store.setSuras(HAFS, "a", complete = listOf(1))
        runCurrent()

        assertEquals(1, viewModel.uiState.value.downloads.single().downloadedCount)
    }

    @Test
    fun `coming back to the list later doesn't ask the server again`() = runTest(mainDispatcherRule.dispatcher) {
        seedRemote("a")
        val viewModel = createViewModel()
        val shown = viewModel.uiState.launchIn(backgroundScope)
        runCurrent()
        shown.cancel()
        advanceTimeBy(10_000)

        store.setSuras(HAFS, "a", complete = listOf(1))
        viewModel.uiState.launchIn(backgroundScope)
        runCurrent()

        assertEquals(1, viewModel.uiState.value.downloads.single().downloadedCount)
        assertEquals(1, remote.requestedKeys.size)
    }

    @Test
    fun `the listed reciters are stored`() = runTest(mainDispatcherRule.dispatcher) {
        seedRemote("a", "b")

        shownViewModel()

        assertEquals(listOf(reciter("a"), reciter("b")), store.savedReciters)
    }

    // endregion

    // region local fallback

    @Test
    fun `without the server the stored reciters are listed with their downloads`() =
        runTest(mainDispatcherRule.dispatcher) {
            remote.failure = IllegalStateException("offline")
            store.recitersByRecitation[HAFS] = listOf(reciter("l1"), reciter("l2"))
            store.setSuras(HAFS, "l1", complete = listOf(1, 2))

            assertEquals(listOf("Name l1" to 2, "Name l2" to 0), shownRows().map { it.name to it.downloadedCount })
        }

    @Test
    fun `an empty remote result does not fall back to the stored reciters`() = runTest(mainDispatcherRule.dispatcher) {
        store.recitersByRecitation[HAFS] = listOf(reciter("l1"))

        assertTrue(shownRows().isEmpty())
    }

    // endregion

    // region delete

    @Test
    fun `deleting a reciter deletes their audio of this recitation`() = runTest(mainDispatcherRule.dispatcher) {
        seedRemote("a", "b", recitationId = WARSH)

        createViewModel(recitationId = WARSH).deleteReciter("b")
        runCurrent()

        assertEquals(listOf("reciter:1:b"), deletion.calls)
    }

    @Test
    fun `a delete that fails leaves the list as it is`() = runTest(mainDispatcherRule.dispatcher) {
        seedRemote("a")
        store.setSuras(HAFS, "a", complete = listOf(1))
        deletion.failure = IllegalStateException("io error")
        val viewModel = shownViewModel()

        viewModel.deleteReciter("a")
        runCurrent()

        assertTrue(viewModel.uiState.value.downloads.single().isDeletable)
    }

    // endregion

    private companion object {
        const val HAFS = Constants.Recitation.HAFS_ID
        const val WARSH = Constants.Recitation.WARSH_ID
    }
}
