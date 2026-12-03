package app.quranhub.feature.downloads.viewmodel

import app.cash.turbine.test
import app.quranhub.R
import app.quranhub.core.data.Constants
import app.quranhub.core.data.local.entity.Reciter
import app.quranhub.core.data.model.ReciterModel
import app.quranhub.core.data.util.AudioDownloadsStore
import app.quranhub.feature.downloads.viewmodel.BaseDownloadsViewModel.DownloadsEvent
import app.quranhub.testutil.FakeAudioDownloadsStore
import app.quranhub.testutil.FakeQuranAudioDeletion
import app.quranhub.testutil.FakeQuranAudioDownloads
import app.quranhub.testutil.FakeRemoteReciters
import app.quranhub.testutil.InMemoryPreferencesApplication
import app.quranhub.testutil.MainDispatcherRule
import app.quranhub.testutil.fakeApplicationWithPreferences
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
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
import kotlin.coroutines.CoroutineContext

@OptIn(ExperimentalCoroutinesApi::class)
class DownloadsRecitersViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(StandardTestDispatcher())

    private lateinit var originalLocale: Locale
    private val application = fakeApplicationWithPreferences(
        InMemoryPreferencesApplication(),
        strings = mapOf(R.string.downloaded_amount_suras to "%d suras")
    )
    private val remote = FakeRemoteReciters()
    private val store = FakeAudioDownloadsStore()
    private val deletion = FakeQuranAudioDeletion()
    private val downloads = FakeQuranAudioDownloads()

    private val hafsKey = Constants.Recitation.keyForRecitation(0)

    @Before
    fun setUp() {
        originalLocale = Locale.getDefault()
        Locale.setDefault(Locale.ENGLISH)
    }

    @After
    fun tearDown() {
        Locale.setDefault(originalLocale)
    }

    private fun model(id: String) = ReciterModel(
        id = id, name = mapOf("en" to "Name $id"), nationality = mapOf("en" to "Nation $id"),
        audioBaseUrl = "https://audio/$id"
    )

    private fun reciter(id: String) = Reciter(id, "Name $id", "Nation $id", "https://audio/$id")

    private fun seedRemote(vararg ids: String) {
        remote.recitersByKey[hafsKey] = ids.map { model(it) }
    }

    private fun TestScope.createViewModel(recitationId: Int = 0): DownloadsRecitersViewModel {
        val viewModel = DownloadsRecitersViewModel(
            application, recitationId, remote, store, deletion, downloads, mainDispatcherRule.dispatcher
        )
        runCurrent()
        return viewModel
    }

    private fun DownloadsRecitersViewModel.items() = uiState.value.downloads

    // region listing

    @Test
    fun `the state is loading until the list is loaded`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = DownloadsRecitersViewModel(
                application, 0, remote, store, deletion, downloads, mainDispatcherRule.dispatcher
            )

            assertTrue(viewModel.uiState.value.loading)
        }

    @Test
    fun `remote reciters are listed with their localized names`() =
        runTest(mainDispatcherRule.dispatcher) {
            seedRemote("a", "b")

            val viewModel = createViewModel()

            assertFalse(viewModel.uiState.value.loading)
            assertEquals(listOf("Name a", "Name b"), viewModel.items().map { it.name })
        }

    @Test
    fun `reciters are requested for the recitation key`() =
        runTest(mainDispatcherRule.dispatcher) {
            remote.recitersByKey[Constants.Recitation.keyForRecitation(1)] = listOf(model("w"))

            val viewModel = createViewModel(recitationId = 1)

            assertEquals(listOf(Constants.Recitation.keyForRecitation(1)), remote.requestedKeys)
            assertEquals(listOf("Name w"), viewModel.items().map { it.name })
        }

    @Test
    fun `a reciter without downloads is downloadable and not deletable`() =
        runTest(mainDispatcherRule.dispatcher) {
            seedRemote("a")

            val item = createViewModel().items().single()

            assertEquals("0 suras", item.downloadedAmount)
            assertTrue(item.isDownloadable)
            assertFalse(item.isDeletable)
        }

    @Test
    fun `a reciter with some suras downloaded is downloadable and deletable`() =
        runTest(mainDispatcherRule.dispatcher) {
            seedRemote("a")
            store.downloadedSuras[0 to "a"] = listOf(1, 2, 3)

            val item = createViewModel().items().single()

            assertEquals("3 suras", item.downloadedAmount)
            assertTrue(item.isDownloadable)
            assertTrue(item.isDeletable)
        }

    @Test
    fun `a reciter with 113 suras is still downloadable`() =
        runTest(mainDispatcherRule.dispatcher) {
            seedRemote("a")
            store.downloadedSuras[0 to "a"] = (1..113).toList()

            val item = createViewModel().items().single()

            assertTrue(item.isDownloadable)
            assertTrue(item.isDeletable)
        }

    @Test
    fun `a reciter with all 114 suras is deletable but no longer downloadable`() =
        runTest(mainDispatcherRule.dispatcher) {
            seedRemote("a")
            store.downloadedSuras[0 to "a"] = (1..114).toList()

            val item = createViewModel().items().single()

            assertEquals("114 suras", item.downloadedAmount)
            assertFalse(item.isDownloadable)
            assertTrue(item.isDeletable)
        }

    @Test
    fun `each reciter gets its own downloaded amount`() =
        runTest(mainDispatcherRule.dispatcher) {
            seedRemote("a", "b")
            store.downloadedSuras[0 to "b"] = listOf(5)

            val items = createViewModel().items()

            assertEquals(listOf("0 suras", "1 suras"), items.map { it.downloadedAmount })
            assertEquals(listOf(false, true), items.map { it.isDeletable })
        }

    @Test
    fun `downloaded suras are looked up for the view model's recitation`() =
        runTest(mainDispatcherRule.dispatcher) {
            remote.recitersByKey[Constants.Recitation.keyForRecitation(1)] = listOf(model("w"))
            store.downloadedSuras[1 to "w"] = listOf(1)
            store.downloadedSuras[0 to "w"] = listOf(1, 2, 3, 4)

            val item = createViewModel(recitationId = 1).items().single()

            assertEquals("1 suras", item.downloadedAmount)
        }

    // endregion

    // region local fallback

    @Test
    fun `a failing remote fetch falls back to the local reciters`() =
        runTest(mainDispatcherRule.dispatcher) {
            remote.failure = IllegalStateException("offline")
            store.recitersByRecitation[0] = listOf(reciter("l1"), reciter("l2"))

            val viewModel = createViewModel()

            assertEquals(listOf("Name l1", "Name l2"), viewModel.items().map { it.name })
        }

    @Test
    fun `an empty remote result does not fall back to the local reciters`() =
        runTest(mainDispatcherRule.dispatcher) {
            store.recitersByRecitation[0] = listOf(reciter("l1"))

            val viewModel = createViewModel()

            assertTrue(viewModel.items().isEmpty())
        }

    @Test
    fun `local fallback reciters still show their downloaded amount`() =
        runTest(mainDispatcherRule.dispatcher) {
            remote.failure = IllegalStateException("offline")
            store.recitersByRecitation[0] = listOf(reciter("l1"))
            store.downloadedSuras[0 to "l1"] = listOf(1, 2)

            val item = createViewModel().items().single()

            assertEquals("2 suras", item.downloadedAmount)
        }

    @Test
    fun `reciterAt returns the loaded reciter at that position`() =
        runTest(mainDispatcherRule.dispatcher) {
            seedRemote("a", "b")
            val viewModel = createViewModel()

            assertEquals(reciter("b"), viewModel.reciterAt(1))
        }

    // endregion

    // region delete

    @Test
    fun `deleting a reciter deletes the one at that position and refreshes the list`() =
        runTest(mainDispatcherRule.dispatcher) {
            seedRemote("a", "b")
            store.downloadedSuras[0 to "b"] = listOf(1, 2)
            deletion.onDelete = { store.downloadedSuras[0 to "b"] = emptyList() }
            val viewModel = createViewModel()
            assertTrue(viewModel.items()[1].isDeletable)

            viewModel.deleteReciter(1)
            runCurrent()

            assertEquals(listOf("reciter:0:b"), deletion.calls)
            assertFalse(viewModel.items()[1].isDeletable)
            assertEquals("0 suras", viewModel.items()[1].downloadedAmount)
        }

    @Test
    fun `deleting at an invalid position is swallowed and deletes nothing`() =
        runTest(mainDispatcherRule.dispatcher) {
            seedRemote("a")
            val viewModel = createViewModel()

            viewModel.deleteReciter(5)
            runCurrent()

            assertTrue(deletion.calls.isEmpty())
            assertEquals(1, viewModel.items().size)
        }

    @Test
    fun `a failing delete is swallowed and the list is not refreshed`() =
        runTest(mainDispatcherRule.dispatcher) {
            seedRemote("a")
            store.downloadedSuras[0 to "a"] = listOf(1)
            deletion.failure = IllegalStateException("io error")
            val viewModel = createViewModel()
            store.downloadedSuras[0 to "a"] = listOf(1, 2, 3)

            viewModel.deleteReciter(0)
            runCurrent()

            assertEquals("1 suras", viewModel.items().single().downloadedAmount)
        }

    // endregion

    // region download item

    @Test
    fun `downloading an item registers the reciter and opens the amount dialog`() =
        runTest(mainDispatcherRule.dispatcher) {
            seedRemote("a", "b")
            val viewModel = createViewModel()

            viewModel.events.test {
                viewModel.onDownloadItem(1)
                runCurrent()

                assertEquals(DownloadsEvent.OpenAudioDownloadAmountDialog(0, "b"), awaitItem())
                expectNoEvents()
            }
            assertEquals(listOf("register:0:b"), downloads.calls)
        }

    @Test
    fun `the amount dialog is opened for the view model's recitation`() =
        runTest(mainDispatcherRule.dispatcher) {
            remote.recitersByKey[Constants.Recitation.keyForRecitation(1)] = listOf(model("w"))
            val viewModel = createViewModel(recitationId = 1)

            viewModel.events.test {
                viewModel.onDownloadItem(0)
                runCurrent()

                assertEquals(DownloadsEvent.OpenAudioDownloadAmountDialog(1, "w"), awaitItem())
            }
            assertEquals(listOf("register:1:w"), downloads.calls)
        }

    @Test
    fun `downloading an item inserts the reciter into the database when it is missing`() =
        runTest(mainDispatcherRule.dispatcher) {
            seedRemote("a")
            val viewModel = createViewModel()

            viewModel.onDownloadItem(0)
            runCurrent()

            assertEquals(listOf(reciter("a")), store.insertedReciters)
        }

    @Test
    fun `downloading an item does not insert a reciter that is already stored`() =
        runTest(mainDispatcherRule.dispatcher) {
            seedRemote("a")
            store.storedReciters["a"] = reciter("a")
            val viewModel = createViewModel()

            viewModel.onDownloadItem(0)
            runCurrent()

            assertTrue(store.insertedReciters.isEmpty())
        }

    @Test
    fun `a failing registration emits no event`() =
        runTest(mainDispatcherRule.dispatcher) {
            seedRemote("a")
            downloads.failOnRegister = IllegalStateException("db closed")
            val viewModel = createViewModel()

            viewModel.events.test {
                viewModel.onDownloadItem(0)
                runCurrent()

                expectNoEvents()
            }
        }

    @Test
    fun `a failing reciter insert registers nothing and emits no event`() =
        runTest(mainDispatcherRule.dispatcher) {
            seedRemote("a")
            store.failOnInsert = IllegalStateException("disk full")
            val viewModel = createViewModel()

            viewModel.events.test {
                viewModel.onDownloadItem(0)
                runCurrent()

                expectNoEvents()
            }
            assertTrue(downloads.calls.isEmpty())
        }

    @Test
    fun `downloading at an invalid position emits no event`() =
        runTest(mainDispatcherRule.dispatcher) {
            seedRemote("a")
            val viewModel = createViewModel()

            viewModel.events.test {
                viewModel.onDownloadItem(3)
                runCurrent()

                expectNoEvents()
            }
        }

    // endregion

    // region threading

    /** Runs everything it dispatches on [delegate] and flags that it is doing so, see [isRunning]. */
    private class WorkMarkingDispatcher(private val delegate: CoroutineDispatcher) :
        CoroutineDispatcher() {
        var isRunning = false
            private set

        override fun dispatch(context: CoroutineContext, block: Runnable) {
            delegate.dispatch(context, Runnable {
                isRunning = true
                try {
                    block.run()
                } finally {
                    isRunning = false
                }
            })
        }
    }

    /** Records, for each blocking DAO-backed call, whether it ran on the work dispatcher. */
    private class ThreadRecordingStore(
        private val delegate: AudioDownloadsStore,
        private val onWorkDispatcher: () -> Boolean
    ) : AudioDownloadsStore by delegate {
        val calls = mutableListOf<Pair<String, Boolean>>()

        override fun reciterById(reciterId: String): Reciter? {
            calls += "reciterById" to onWorkDispatcher()
            return delegate.reciterById(reciterId)
        }

        override fun insertReciter(reciter: Reciter) {
            calls += "insertReciter" to onWorkDispatcher()
            delegate.insertReciter(reciter)
        }
    }

    @Test
    fun `downloading an item does its blocking reciter lookup and insert on the work dispatcher`() =
        runTest(mainDispatcherRule.dispatcher) {
            seedRemote("a")
            val workDispatcher = WorkMarkingDispatcher(StandardTestDispatcher(testScheduler))
            val recordingStore = ThreadRecordingStore(store) { workDispatcher.isRunning }
            val viewModel = DownloadsRecitersViewModel(
                application, 0, remote, recordingStore, deletion, downloads, workDispatcher
            )
            runCurrent()

            viewModel.onDownloadItem(0)
            runCurrent()

            assertEquals(
                listOf("reciterById" to true, "insertReciter" to true),
                recordingStore.calls
            )
        }

    @Test
    fun `downloading an item still opens the amount dialog when the work runs on another dispatcher`() =
        runTest(mainDispatcherRule.dispatcher) {
            seedRemote("a")
            val workDispatcher = WorkMarkingDispatcher(StandardTestDispatcher(testScheduler))
            val viewModel = DownloadsRecitersViewModel(
                application, 0, remote, store, deletion, downloads, workDispatcher
            )
            runCurrent()

            viewModel.events.test {
                viewModel.onDownloadItem(0)
                runCurrent()

                assertEquals(DownloadsEvent.OpenAudioDownloadAmountDialog(0, "a"), awaitItem())
            }
        }

    // endregion
}
