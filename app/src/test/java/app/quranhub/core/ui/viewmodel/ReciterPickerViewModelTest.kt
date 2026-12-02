package app.quranhub.core.ui.viewmodel

import app.cash.turbine.test
import app.quranhub.core.data.Constants
import app.quranhub.core.data.local.entity.Reciter
import app.quranhub.core.data.local.prefs.AppPreferencesManager
import app.quranhub.core.data.model.ReciterModel
import app.quranhub.core.ui.viewmodel.ReciterPickerViewModel.ReciterPickerEvent
import app.quranhub.testutil.FakeAudioDownloadsStore
import app.quranhub.testutil.FakeRemoteReciters
import app.quranhub.testutil.InMemoryPreferencesApplication
import app.quranhub.testutil.MainDispatcherRule
import app.quranhub.testutil.fakeApplicationWithPreferences
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.util.Locale

@OptIn(ExperimentalCoroutinesApi::class)
class ReciterPickerViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(StandardTestDispatcher())

    private lateinit var originalLocale: Locale
    private val preferences = InMemoryPreferencesApplication()
    private val application = fakeApplicationWithPreferences(preferences)
    private val remote = FakeRemoteReciters()
    private val store = FakeAudioDownloadsStore()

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

    private fun model(id: String, en: String = "Name $id", ar: String? = null) = ReciterModel(
        id = id,
        name = listOfNotNull("en" to en, ar?.let { "ar" to it }).toMap(),
        nationality = mapOf("en" to "Nation $id"),
        audioBaseUrl = "https://audio/$id"
    )

    private fun TestScope.createViewModel(
        recitationId: Int = 0,
        selectedReciterId: String? = null
    ): ReciterPickerViewModel {
        val viewModel = ReciterPickerViewModel(
            application, recitationId, selectedReciterId, remote, store, mainDispatcherRule.dispatcher
        )
        runCurrent()
        return viewModel
    }

    private fun seedRemote(vararg models: ReciterModel) {
        remote.recitersByKey[hafsKey] = models.toList()
    }

    // region loading remote reciters

    @Test
    fun `initial state is loading with no reciters`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = ReciterPickerViewModel(application, 0, null, remote, store, mainDispatcherRule.dispatcher)

            assertTrue(viewModel.uiState.value.loading)
            assertTrue(viewModel.uiState.value.reciterNames.isEmpty())
            assertFalse(viewModel.uiState.value.isSelectEnabled)
        }

    @Test
    fun `remote reciters are listed by their localized names`() =
        runTest(mainDispatcherRule.dispatcher) {
            seedRemote(model("a", en = "Alafasy"), model("b", en = "Husary"))

            val state = createViewModel().uiState.value

            assertFalse(state.loading)
            assertEquals(listOf("Alafasy", "Husary"), state.reciterNames)
            assertEquals(-1, state.selectedReciterIndex)
            assertFalse(state.isSelectEnabled)
        }

    @Test
    fun `reciter names follow the app language`() =
        runTest(mainDispatcherRule.dispatcher) {
            AppPreferencesManager.persistAppLangSetting(preferences, "ar")
            seedRemote(model("a", en = "Alafasy", ar = "العفاسي"))

            val state = createViewModel().uiState.value

            assertEquals(listOf("العفاسي"), state.reciterNames)
        }

    @Test
    fun `the reciters are requested for the recitation key`() =
        runTest(mainDispatcherRule.dispatcher) {
            remote.recitersByKey[Constants.Recitation.keyForRecitation(1)] = listOf(model("w"))

            val state = createViewModel(recitationId = 1).uiState.value

            assertEquals(listOf(Constants.Recitation.keyForRecitation(1)), remote.requestedKeys)
            assertEquals(listOf("Name w"), state.reciterNames)
        }

    @Test
    fun `the previously selected reciter is preselected and select is enabled`() =
        runTest(mainDispatcherRule.dispatcher) {
            seedRemote(model("a"), model("b"), model("c"))

            val state = createViewModel(selectedReciterId = "b").uiState.value

            assertEquals(1, state.selectedReciterIndex)
            assertTrue(state.isSelectEnabled)
        }

    @Test
    fun `an unknown previously selected reciter leaves nothing selected`() =
        runTest(mainDispatcherRule.dispatcher) {
            seedRemote(model("a"))

            val state = createViewModel(selectedReciterId = "zzz").uiState.value

            assertEquals(-1, state.selectedReciterIndex)
            assertFalse(state.isSelectEnabled)
        }

    @Test
    fun `an empty remote list emits NoReciters`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()

            assertFalse(viewModel.uiState.value.loading)
            assertTrue(viewModel.uiState.value.reciterNames.isEmpty())
            viewModel.events.test {
                assertEquals(ReciterPickerEvent.NoReciters, awaitItem())
                expectNoEvents()
            }
        }

    @Test
    fun `an empty remote list does not fall back to the local reciters`() =
        runTest(mainDispatcherRule.dispatcher) {
            store.recitersByRecitation[0] = listOf(Reciter("l", "Local", "Nation", "url"))

            val viewModel = createViewModel()

            assertTrue(viewModel.uiState.value.reciterNames.isEmpty())
            assertFalse(viewModel.uiState.value.showDownloadedOnlyMessage)
        }

    // endregion

    // region local fallback

    @Test
    fun `a failing remote fetch falls back to the downloaded reciters`() =
        runTest(mainDispatcherRule.dispatcher) {
            remote.failure = IllegalStateException("offline")
            store.recitersByRecitation[0] = listOf(
                Reciter("l1", "Local One", "Nation", "url1"),
                Reciter("l2", "Local Two", "Nation", "url2")
            )

            val viewModel = createViewModel()
            val state = viewModel.uiState.value

            assertFalse(state.loading)
            assertEquals(listOf("Local One", "Local Two"), state.reciterNames)
            assertTrue(state.showDownloadedOnlyMessage)
            assertFalse(state.showNoInternetMessage)
            viewModel.events.test { expectNoEvents() }
        }

    @Test
    fun `a failing remote fetch without downloaded reciters shows the no internet message`() =
        runTest(mainDispatcherRule.dispatcher) {
            remote.failure = IllegalStateException("offline")

            val state = createViewModel().uiState.value

            assertTrue(state.reciterNames.isEmpty())
            assertTrue(state.showNoInternetMessage)
            assertFalse(state.showDownloadedOnlyMessage)
        }

    @Test
    fun `the preselected reciter is found among the local reciters`() =
        runTest(mainDispatcherRule.dispatcher) {
            remote.failure = IllegalStateException("offline")
            store.recitersByRecitation[0] = listOf(
                Reciter("l1", "Local One", "Nation", "url1"),
                Reciter("l2", "Local Two", "Nation", "url2")
            )

            val state = createViewModel(selectedReciterId = "l2").uiState.value

            assertEquals(1, state.selectedReciterIndex)
        }

    @Test
    fun `KNOWN ISSUE a preselected local reciter leaves select disabled unlike a preselected remote one`() =
        runTest(mainDispatcherRule.dispatcher) {
            remote.failure = IllegalStateException("offline")
            store.recitersByRecitation[0] = listOf(Reciter("l1", "Local One", "Nation", "url1"))

            val state = createViewModel(selectedReciterId = "l1").uiState.value

            assertEquals(0, state.selectedReciterIndex)
            assertFalse(state.isSelectEnabled)
        }

    @Test
    fun `reloading after a failure replaces the offline messages with the remote reciters`() =
        runTest(mainDispatcherRule.dispatcher) {
            remote.failure = IllegalStateException("offline")
            val viewModel = createViewModel()
            assertTrue(viewModel.uiState.value.showNoInternetMessage)

            remote.failure = null
            seedRemote(model("a"))
            viewModel.loadReciters()
            runCurrent()

            val state = viewModel.uiState.value
            assertFalse(state.showNoInternetMessage)
            assertEquals(listOf("Name a"), state.reciterNames)
        }

    // endregion

    // region selection

    @Test
    fun `clicking a reciter selects it and enables select`() =
        runTest(mainDispatcherRule.dispatcher) {
            seedRemote(model("a"), model("b"))
            val viewModel = createViewModel()

            viewModel.onReciterClicked(1)

            assertEquals(1, viewModel.uiState.value.selectedReciterIndex)
            assertTrue(viewModel.uiState.value.isSelectEnabled)
        }

    @Test
    fun `select does nothing while no reciter is selected`() =
        runTest(mainDispatcherRule.dispatcher) {
            seedRemote(model("a"))
            val viewModel = createViewModel()

            viewModel.events.test {
                viewModel.onSelectClicked()
                runCurrent()

                expectNoEvents()
            }
            assertTrue(store.insertedReciters.isEmpty())
            assertNull(AppPreferencesManager.getReciterSheikhSetting(preferences))
            assertFalse(viewModel.uiState.value.isSelectEnabled)
        }

    @Test
    fun `select stores a reciter that is missing from the database with its localized details`() =
        runTest(mainDispatcherRule.dispatcher) {
            seedRemote(model("a", en = "Alafasy"))
            val viewModel = createViewModel()
            viewModel.onReciterClicked(0)

            viewModel.onSelectClicked()
            runCurrent()

            assertEquals(
                listOf(Reciter("a", "Alafasy", "Nation a", "https://audio/a")),
                store.insertedReciters
            )
        }

    @Test
    fun `select does not insert a reciter that is already in the database`() =
        runTest(mainDispatcherRule.dispatcher) {
            seedRemote(model("a"))
            store.storedReciters["a"] = Reciter("a", "Old", "Old", "old")
            val viewModel = createViewModel()
            viewModel.onReciterClicked(0)

            viewModel.onSelectClicked()
            runCurrent()

            assertTrue(store.insertedReciters.isEmpty())
        }

    @Test
    fun `select persists the reciter when the picker recitation is the saved recitation`() =
        runTest(mainDispatcherRule.dispatcher) {
            seedRemote(model("a"))
            val viewModel = createViewModel(recitationId = 0)
            viewModel.onReciterClicked(0)

            viewModel.onSelectClicked()
            runCurrent()

            assertEquals("a", AppPreferencesManager.getReciterSheikhSetting(preferences))
        }

    @Test
    fun `select does not persist the reciter for a recitation other than the saved one`() =
        runTest(mainDispatcherRule.dispatcher) {
            remote.recitersByKey[Constants.Recitation.keyForRecitation(1)] = listOf(model("w"))
            val viewModel = createViewModel(recitationId = 1)
            viewModel.onReciterClicked(0)

            viewModel.onSelectClicked()
            runCurrent()

            assertNull(AppPreferencesManager.getReciterSheikhSetting(preferences))
        }

    @Test
    fun `select persists the reciter when the saved recitation was changed to match`() =
        runTest(mainDispatcherRule.dispatcher) {
            AppPreferencesManager.persistRecitationSetting(preferences, 1)
            remote.recitersByKey[Constants.Recitation.keyForRecitation(1)] = listOf(model("w"))
            val viewModel = createViewModel(recitationId = 1)
            viewModel.onReciterClicked(0)

            viewModel.onSelectClicked()
            runCurrent()

            assertEquals("w", AppPreferencesManager.getReciterSheikhSetting(preferences))
        }

    @Test
    fun `select emits ReciterSelected with the chosen reciter and recitation`() =
        runTest(mainDispatcherRule.dispatcher) {
            val chosen = model("b")
            seedRemote(model("a"), chosen)
            val viewModel = createViewModel()
            viewModel.onReciterClicked(1)

            viewModel.events.test {
                viewModel.onSelectClicked()
                runCurrent()

                assertEquals(ReciterPickerEvent.ReciterSelected(0, chosen), awaitItem())
                expectNoEvents()
            }
        }

    @Test
    fun `select disables the select button and keeps it disabled after success`() =
        runTest(mainDispatcherRule.dispatcher) {
            seedRemote(model("a"))
            val viewModel = createViewModel()
            viewModel.onReciterClicked(0)

            viewModel.onSelectClicked()
            runCurrent()

            assertFalse(viewModel.uiState.value.isSelectEnabled)
        }

    @Test
    fun `a failure while saving re-enables select and emits no event`() =
        runTest(mainDispatcherRule.dispatcher) {
            seedRemote(model("a"))
            store.failOnInsert = IllegalStateException("disk full")
            val viewModel = createViewModel()
            viewModel.onReciterClicked(0)

            viewModel.events.test {
                viewModel.onSelectClicked()
                runCurrent()

                expectNoEvents()
            }
            assertTrue(viewModel.uiState.value.isSelectEnabled)
            assertNull(AppPreferencesManager.getReciterSheikhSetting(preferences))
        }

    @Test
    fun `a reciter chosen from the local fallback is selected without re-inserting it`() =
        runTest(mainDispatcherRule.dispatcher) {
            remote.failure = IllegalStateException("offline")
            val local = Reciter("l1", "Local One", "Nation", "url1")
            store.recitersByRecitation[0] = listOf(local)
            store.storedReciters["l1"] = local
            val viewModel = createViewModel()
            viewModel.onReciterClicked(0)

            viewModel.events.test {
                viewModel.onSelectClicked()
                runCurrent()

                val event = awaitItem() as ReciterPickerEvent.ReciterSelected
                assertEquals("l1", event.reciterModel.id)
            }
            assertTrue(store.insertedReciters.isEmpty())
            assertEquals("l1", AppPreferencesManager.getReciterSheikhSetting(preferences))
        }

    // endregion
}
