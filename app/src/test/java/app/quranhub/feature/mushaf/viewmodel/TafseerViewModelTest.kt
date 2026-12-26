package app.quranhub.feature.mushaf.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import app.cash.turbine.test
import app.quranhub.core.data.Constants
import app.quranhub.core.data.local.entity.Translation
import app.quranhub.core.data.local.prefs.AppPreferencesManager
import app.quranhub.core.data.model.TafseerModel
import app.quranhub.feature.mushaf.interactor.TafseerInteractor
import app.quranhub.feature.mushaf.viewmodel.TafseerViewModel.TafseerEvent
import app.quranhub.feature.mushaf.viewmodel.TafseerViewModel.TafseerUiState
import app.quranhub.testutil.InMemoryPreferencesApplication
import app.quranhub.testutil.MainDispatcherRule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TafseerViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(StandardTestDispatcher())

    private val application = InMemoryPreferencesApplication()
    private val interactor = FakeTafseerInteractor()
    private val savedState = SavedStateHandle()

    private fun restoredState() = SavedStateHandle(savedState.keys().associateWith { savedState.get<Any>(it) })

    private fun ayaTafseer(sura: Int, aya: Int) =
        TafseerModel(text = "aya $sura:$aya", tafseer = "default $sura:$aya", pureText = "pure $sura:$aya")

    private fun bookText(sura: Int, aya: Int) = Translation(sura = sura, aya = aya, text = "book $sura:$aya")

    private fun seedSura(sura: Int, ayaCount: Int = 2) {
        interactor.defaultTafseers[sura] = (1..ayaCount).map { ayaTafseer(sura, it) }
        interactor.bookTafseers[sura] = (1..ayaCount).map { bookText(sura, it) }
    }

    private fun selectBookInPrefs(bookId: String = "book-1", language: String = "en") {
        AppPreferencesManager.persistQuranTranslationLanguage(application, language)
        AppPreferencesManager.persistQuranTranslationBook(application, bookId)
    }

    private fun selectLanguageInPrefs(language: String) {
        AppPreferencesManager.persistQuranTranslationLanguage(application, language)
    }

    private fun TestScope.createViewModel(): TafseerViewModel {
        val viewModel = TafseerViewModel(application, savedState, interactor)
        runCurrent()
        return viewModel
    }

    private fun TestScope.load(viewModel: TafseerViewModel, sura: Int) {
        viewModel.onSuraSelected(sura, "Sura sura")
        runCurrent()
    }

    private suspend fun TafseerViewModel.assertNextEvent(expected: TafseerEvent) {
        tafseerEvents.test {
            assertEquals(expected, awaitItem())
            expectNoEvents()
        }
    }

    private suspend fun TafseerViewModel.assertNoEvents() {
        tafseerEvents.test { expectNoEvents() }
    }

    // region sura picker

    @Test
    fun `openSuraPicker opens the sura picker`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()

        viewModel.openSuraPicker()

        assertTrue(viewModel.uiState.value.suraPickerOpen)
    }

    @Test
    fun `dismissSuraPicker closes the sura picker`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()
        viewModel.openSuraPicker()

        viewModel.dismissSuraPicker()

        assertFalse(viewModel.uiState.value.suraPickerOpen)
    }

    @Test
    fun `selecting a sura closes the sura picker`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()
        viewModel.openSuraPicker()

        viewModel.onSuraSelected(2, "Sura 2")

        assertFalse(viewModel.uiState.value.suraPickerOpen)
    }

    @Test
    fun `picking the sura picker's option loads the sura at that position`() = runTest(mainDispatcherRule.dispatcher) {
        selectLanguageInPrefs(Constants.Language.ARABIC_CODE)
        seedSura(3)
        val viewModel = createViewModel()

        viewModel.onSuraPicked(2, "Sura 3")
        runCurrent()

        assertTrue("tafseers:3" in interactor.callLog)
    }

    // endregion

    // region initial state

    @Test
    fun `initial state is loading with no items and no book name`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()

            with(viewModel.uiState.value) {
                assertEquals(Triple(true, emptyList<TafseerModel>(), null), Triple(loading, tafseerItems, bookName))
            }
        }

    // endregion

    // region selected book

    @Test
    fun `with a selected book the aya tafseers are merged with the book translations`() =
        runTest(mainDispatcherRule.dispatcher) {
            selectBookInPrefs()
            seedSura(1)
            val viewModel = createViewModel()
            viewModel.setSelectedBook("book.db", "Book One")

            load(viewModel, 1)

            val expected = listOf(
                TafseerModel("aya 1:1", "book 1:1", "pure 1:1"),
                TafseerModel("aya 1:2", "book 1:2", "pure 1:2")
            )
            assertEquals(false, viewModel.uiState.value.loading)
            assertEquals(expected, viewModel.uiState.value.tafseerItems)
            assertEquals("Book One", viewModel.uiState.value.bookName)
        }

    @Test
    fun `with a selected book its translation database is read`() =
        runTest(mainDispatcherRule.dispatcher) {
            selectBookInPrefs()
            seedSura(1)
            val viewModel = createViewModel()
            viewModel.setSelectedBook("book.db", "Book One")

            load(viewModel, 1)

            assertEquals(listOf("tafseers:1", "book:book.db:1"), interactor.callLog)
        }

    @Test
    fun `selected book with no translations publishes an empty list and DataLoadFailed`() =
        runTest(mainDispatcherRule.dispatcher) {
            selectBookInPrefs()
            interactor.defaultTafseers[1] = listOf(ayaTafseer(1, 1))
            interactor.bookTafseers[1] = emptyList()
            val viewModel = createViewModel()
            viewModel.setSelectedBook("book.db", "Book One")

            load(viewModel, 1)

            assertEquals(false, viewModel.uiState.value.loading)
            assertTrue(viewModel.uiState.value.tafseerItems.isEmpty())
            viewModel.assertNextEvent(TafseerEvent.DataLoadFailed)
        }

    @Test
    fun `selected book with no aya tafseers publishes an empty list and DataLoadFailed`() =
        runTest(mainDispatcherRule.dispatcher) {
            selectBookInPrefs()
            interactor.defaultTafseers[1] = emptyList()
            interactor.bookTafseers[1] = listOf(bookText(1, 1))
            val viewModel = createViewModel()
            viewModel.setSelectedBook("book.db", "Book One")

            load(viewModel, 1)

            assertTrue(viewModel.uiState.value.tafseerItems.isEmpty())
            viewModel.assertNextEvent(TafseerEvent.DataLoadFailed)
        }

    @Test
    fun `selected book with more translations than ayas only maps the common prefix`() =
        runTest(mainDispatcherRule.dispatcher) {
            selectBookInPrefs()
            interactor.defaultTafseers[1] = listOf(ayaTafseer(1, 1))
            interactor.bookTafseers[1] = listOf(bookText(1, 1), bookText(1, 2), bookText(1, 3))
            val viewModel = createViewModel()
            viewModel.setSelectedBook("book.db", "Book One")

            load(viewModel, 1)

            assertEquals(listOf(TafseerModel("aya 1:1", "book 1:1", "pure 1:1")), viewModel.uiState.value.tafseerItems)
        }

    @Test
    fun `failure while reading the book translations stops loading and reports DataLoadFailed`() =
        runTest(mainDispatcherRule.dispatcher) {
            selectBookInPrefs()
            seedSura(1)
            interactor.failOnBookTafseers = IllegalStateException("db not initialised")
            val viewModel = createViewModel()
            viewModel.setSelectedBook("book.db", "Book One")

            load(viewModel, 1)

            assertFalse(viewModel.uiState.value.loading)
            viewModel.assertNextEvent(TafseerEvent.DataLoadFailed)
        }

    // endregion

    // region no selected book

    @Test
    fun `without a book and with Arabic the default tafseers are loaded`() =
        runTest(mainDispatcherRule.dispatcher) {
            selectLanguageInPrefs(Constants.Language.ARABIC_CODE)
            seedSura(2, ayaCount = 3)
            val viewModel = createViewModel()

            load(viewModel, 2)

            assertFalse(viewModel.uiState.value.loading)
            assertEquals(interactor.defaultTafseers[2], viewModel.uiState.value.tafseerItems)
            assertEquals(listOf("tafseers:2"), interactor.callLog)
            viewModel.assertNoEvents()
        }

    @Test
    fun `without a book and with Arabic an empty default result reports DataLoadFailed`() =
        runTest(mainDispatcherRule.dispatcher) {
            selectLanguageInPrefs(Constants.Language.ARABIC_CODE)
            interactor.defaultTafseers[2] = emptyList()
            val viewModel = createViewModel()

            load(viewModel, 2)

            assertFalse(viewModel.uiState.value.loading)
            assertTrue(viewModel.uiState.value.tafseerItems.isEmpty())
            viewModel.assertNextEvent(TafseerEvent.DataLoadFailed)
        }

    @Test
    fun `without a book and with Arabic a failing default load stops loading and reports DataLoadFailed`() =
        runTest(mainDispatcherRule.dispatcher) {
            selectLanguageInPrefs(Constants.Language.ARABIC_CODE)
            interactor.failOnDefaultTafseers = IllegalStateException("boom")
            val viewModel = createViewModel()

            load(viewModel, 2)

            assertFalse(viewModel.uiState.value.loading)
            viewModel.assertNextEvent(TafseerEvent.DataLoadFailed)
        }

    @Test
    fun `without a book and with another language no books are downloaded`() =
        runTest(mainDispatcherRule.dispatcher) {
            selectLanguageInPrefs("en")
            seedSura(1)
            val viewModel = createViewModel()

            load(viewModel, 1)

            with(viewModel.uiState.value) {
                assertEquals(Triple(false, emptyList<TafseerModel>(), null), Triple(loading, tafseerItems, bookName))
            }
            assertTrue(interactor.callLog.isEmpty())
            viewModel.assertNextEvent(TafseerEvent.NoDownloadedBooks)
        }

    @Test
    fun `without a book and with another language previously shown items are cleared`() =
        runTest(mainDispatcherRule.dispatcher) {
            selectLanguageInPrefs(Constants.Language.ARABIC_CODE)
            seedSura(1)
            val viewModel = createViewModel()
            load(viewModel, 1)
            assertEquals(2, viewModel.uiState.value.tafseerItems.size)

            viewModel.onTranslationLanguageChanged("en")
            load(viewModel, 1)

            assertTrue(viewModel.uiState.value.tafseerItems.isEmpty())
        }

    @Test
    fun `changing the translation language to Arabic enables the default tafseers`() =
        runTest(mainDispatcherRule.dispatcher) {
            selectLanguageInPrefs("en")
            seedSura(1)
            val viewModel = createViewModel()
            viewModel.onTranslationLanguageChanged(Constants.Language.ARABIC_CODE)

            load(viewModel, 1)

            assertEquals(interactor.defaultTafseers[1], viewModel.uiState.value.tafseerItems)
        }

    // endregion

    // region loading control

    @Test
    fun `selecting a sura shows loading until the result arrives`() =
        runTest(mainDispatcherRule.dispatcher) {
            selectLanguageInPrefs(Constants.Language.ARABIC_CODE)
            seedSura(1)
            val gate = CompletableDeferred<Unit>()
            interactor.gateDefaultTafseers = gate
            val viewModel = createViewModel()

            viewModel.onSuraSelected(1, "Sura 1")
            runCurrent()
            assertTrue(viewModel.uiState.value.loading)

            gate.complete(Unit)
            runCurrent()
            assertFalse(viewModel.uiState.value.loading)
        }

    @Test
    fun `a newer load cancels the previous one so only the latest result is published`() =
        runTest(mainDispatcherRule.dispatcher) {
            selectLanguageInPrefs(Constants.Language.ARABIC_CODE)
            seedSura(1)
            seedSura(2, ayaCount = 3)
            val firstGate = CompletableDeferred<Unit>()
            interactor.gateForSura[1] = firstGate
            val viewModel = createViewModel()

            viewModel.onSuraSelected(1, "Sura 1")
            runCurrent()
            viewModel.onSuraSelected(2, "Sura 2")
            runCurrent()
            firstGate.complete(Unit)
            runCurrent()

            assertEquals(interactor.defaultTafseers[2], viewModel.uiState.value.tafseerItems)
            assertFalse(viewModel.uiState.value.loading)
        }

    @Test
    fun `a stale result that completes after a newer load started is not published`() =
        runTest(mainDispatcherRule.dispatcher) {
            selectLanguageInPrefs(Constants.Language.ARABIC_CODE)
            seedSura(1)
            seedSura(2, ayaCount = 3)
            val viewModel = createViewModel()
            val gateOne = CompletableDeferred<Unit>()
            val gateTwo = CompletableDeferred<Unit>()
            interactor.gateForSura[1] = gateOne
            interactor.gateForSura[2] = gateTwo

            viewModel.onSuraSelected(1, "Sura 1")
            runCurrent()
            viewModel.onSuraSelected(2, "Sura 2")
            runCurrent()
            gateOne.complete(Unit)
            runCurrent()

            assertTrue(viewModel.uiState.value.tafseerItems.isEmpty())
            gateTwo.complete(Unit)
            runCurrent()
            assertEquals(interactor.defaultTafseers[2], viewModel.uiState.value.tafseerItems)
        }

    @Test
    fun `a cancelled load leaves the newer one loading and reports nothing`() =
        runTest(mainDispatcherRule.dispatcher) {
            selectLanguageInPrefs(Constants.Language.ARABIC_CODE)
            interactor.gateForSura[1] = CompletableDeferred()
            interactor.gateForSura[2] = CompletableDeferred()
            val viewModel = createViewModel()

            viewModel.onSuraSelected(1, "Sura 1")
            runCurrent()
            viewModel.onSuraSelected(2, "Sura 2")
            runCurrent()

            assertTrue(viewModel.uiState.value.loading)
            viewModel.assertNoEvents()
        }

    @Test
    fun `a cancelled load whose read fails later leaves the newer one loading and reports nothing`() =
        runTest(mainDispatcherRule.dispatcher) {
            selectLanguageInPrefs(Constants.Language.ARABIC_CODE)
            val slow = CompletableDeferred<Unit>()
            interactor.onDefaultTafseers = { sura ->
                if (sura == 1) withContext(NonCancellable) { slow.await(); error("broken file") } else awaitCancellation()
            }
            val viewModel = createViewModel()
            viewModel.onSuraSelected(1, "Sura 1")
            runCurrent()
            viewModel.onSuraSelected(2, "Sura 2")

            slow.complete(Unit)
            runCurrent()

            assertTrue(viewModel.uiState.value.loading)
            viewModel.assertNoEvents()
        }

    @Test
    fun `the books are closed with the ViewModel`() = runTest(mainDispatcherRule.dispatcher) {
        val store = ViewModelStore().apply { put("tafseer", createViewModel()) }

        store.clear()

        assertTrue(interactor.closed)
    }

    @Test
    fun `a sura that can't be read doesn't show the one before it`() = runTest(mainDispatcherRule.dispatcher) {
        selectLanguageInPrefs(Constants.Language.ARABIC_CODE)
        seedSura(1)
        val viewModel = createViewModel()
        load(viewModel, 1)
        interactor.failOnDefaultTafseers = IllegalStateException("boom")

        load(viewModel, 2)

        assertTrue(viewModel.uiState.value.tafseerItems.isEmpty())
    }

    @Test
    fun `loadInitialTafseers loads the sura when none is loaded yet`() =
        runTest(mainDispatcherRule.dispatcher) {
            selectLanguageInPrefs(Constants.Language.ARABIC_CODE)
            seedSura(3)
            val viewModel = createViewModel()

            viewModel.loadInitialTafseers(3)
            runCurrent()

            assertEquals(interactor.defaultTafseers[3], viewModel.uiState.value.tafseerItems)
        }

    @Test
    fun `loadInitialTafseers does nothing for the sura that is already loaded`() =
        runTest(mainDispatcherRule.dispatcher) {
            selectLanguageInPrefs(Constants.Language.ARABIC_CODE)
            seedSura(3)
            val viewModel = createViewModel()
            viewModel.loadInitialTafseers(3)
            runCurrent()

            viewModel.loadInitialTafseers(3)
            runCurrent()

            assertEquals(1, interactor.callLog.count { it == "tafseers:3" })
        }

    @Test
    fun `loadInitialTafseers loads again for a different sura`() =
        runTest(mainDispatcherRule.dispatcher) {
            selectLanguageInPrefs(Constants.Language.ARABIC_CODE)
            seedSura(3)
            seedSura(4, ayaCount = 3)
            val viewModel = createViewModel()
            viewModel.loadInitialTafseers(3)
            runCurrent()

            viewModel.loadInitialTafseers(4)
            runCurrent()

            assertEquals(interactor.defaultTafseers[4], viewModel.uiState.value.tafseerItems)
        }

    @Test
    fun `onSuraSelected reloads even when the sura is already loaded`() =
        runTest(mainDispatcherRule.dispatcher) {
            selectLanguageInPrefs(Constants.Language.ARABIC_CODE)
            seedSura(3)
            val viewModel = createViewModel()
            load(viewModel, 3)

            load(viewModel, 3)

            assertEquals(2, interactor.callLog.count { it == "tafseers:3" })
        }

    // endregion

    // region book selection

    @Test
    fun `onBookSelected reloads the loaded sura with the new book`() =
        runTest(mainDispatcherRule.dispatcher) {
            selectLanguageInPrefs("en")
            seedSura(1)
            val viewModel = createViewModel()
            viewModel.loadInitialTafseers(1)
            runCurrent()
            viewModel.assertNextEvent(TafseerEvent.NoDownloadedBooks)

            viewModel.onBookSelected("new.db", "book-9", "New Book")
            runCurrent()

            assertEquals(listOf("new.db"), interactor.readDbNames)
            assertEquals("New Book", viewModel.uiState.value.bookName)
            assertEquals(
                listOf(
                    TafseerModel("aya 1:1", "book 1:1", "pure 1:1"),
                    TafseerModel("aya 1:2", "book 1:2", "pure 1:2")
                ),
                viewModel.uiState.value.tafseerItems
            )
        }

    @Test
    fun `onBookSelected does not load anything while no sura is loaded`() =
        runTest(mainDispatcherRule.dispatcher) {
            selectLanguageInPrefs("en")
            val viewModel = createViewModel()

            viewModel.onBookSelected("new.db", "book-9", "New Book")
            runCurrent()

            assertTrue(interactor.callLog.isEmpty())
            assertEquals("New Book", viewModel.uiState.value.bookName)
            assertTrue(viewModel.uiState.value.loading)
        }

    @Test
    fun `a book chosen before any sura is loaded is used by the first load`() =
        runTest(mainDispatcherRule.dispatcher) {
            selectLanguageInPrefs("en")
            seedSura(5)
            val viewModel = createViewModel()
            viewModel.onBookSelected("new.db", "book-9", "New Book")

            viewModel.loadInitialTafseers(5)
            runCurrent()

            assertEquals(listOf("tafseers:5", "book:new.db:5"), interactor.callLog)
            assertEquals(2, viewModel.uiState.value.tafseerItems.size)
        }

    @Test
    fun `onBookSelected replaces a book that was already selected`() =
        runTest(mainDispatcherRule.dispatcher) {
            selectBookInPrefs("book-1")
            seedSura(1)
            val viewModel = createViewModel()
            viewModel.setSelectedBook("old.db", "Old Book")
            load(viewModel, 1)

            viewModel.onBookSelected("new.db", "book-2", "New Book")
            runCurrent()

            assertEquals(listOf("old.db", "new.db"), interactor.readDbNames)
            assertEquals("New Book", viewModel.uiState.value.bookName)
        }

    @Test
    fun `setSelectedBook only sets the book db name and book name once`() =
        runTest(mainDispatcherRule.dispatcher) {
            selectBookInPrefs()
            seedSura(1)
            val viewModel = createViewModel()

            viewModel.setSelectedBook("first.db", "First")
            viewModel.setSelectedBook("second.db", "Second")
            load(viewModel, 1)

            assertEquals("First", viewModel.uiState.value.bookName)
            assertEquals(listOf("first.db"), interactor.readDbNames)
        }

    @Test
    fun `setSelectedBook ignores null values and keeps waiting for real ones`() =
        runTest(mainDispatcherRule.dispatcher) {
            selectBookInPrefs()
            seedSura(1)
            val viewModel = createViewModel()

            viewModel.setSelectedBook(null, null)
            assertEquals(null, viewModel.uiState.value.bookName)
            viewModel.setSelectedBook("first.db", "First")
            load(viewModel, 1)

            assertEquals("First", viewModel.uiState.value.bookName)
            assertEquals(listOf("first.db"), interactor.readDbNames)
        }

    // endregion

    // region screen state

    private fun TafseerViewModel.startOn(sura: Int, aya: Int = 1) =
        start(suraName = "Sura $sura", suraNumber = sura, ayaNumber = aya, bookDbName = null, bookName = null)

    @Test
    fun `starting loads the argument sura`() = runTest(mainDispatcherRule.dispatcher) {
        selectLanguageInPrefs(Constants.Language.ARABIC_CODE)
        seedSura(3)
        val viewModel = createViewModel()

        viewModel.startOn(3)
        runCurrent()

        assertEquals(listOf("tafseers:3"), interactor.callLog)
    }

    @Test
    fun `starting shows the argument sura name`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()

        viewModel.startOn(3)

        assertEquals("Sura 3", viewModel.uiState.value.suraName)
    }

    @Test
    fun `starting again keeps the sura picked since`() = runTest(mainDispatcherRule.dispatcher) {
        selectLanguageInPrefs(Constants.Language.ARABIC_CODE)
        seedSura(3)
        seedSura(4)
        val viewModel = createViewModel()
        viewModel.startOn(3)
        viewModel.onSuraSelected(4, "Sura 4")
        runCurrent()
        interactor.callLog.clear()

        viewModel.startOn(3)
        runCurrent()

        assertEquals("Sura 4" to emptyList<String>(), viewModel.uiState.value.suraName to interactor.callLog)
    }

    @Test
    fun `starting after process death restores the picked sura`() = runTest(mainDispatcherRule.dispatcher) {
        selectLanguageInPrefs(Constants.Language.ARABIC_CODE)
        seedSura(3)
        seedSura(4)
        createViewModel().onSuraSelected(4, "Sura 4")
        runCurrent()
        interactor.callLog.clear()
        val restored = TafseerViewModel(application, restoredState(), interactor)

        restored.startOn(3)
        runCurrent()

        assertEquals("Sura 4" to listOf("tafseers:4"), restored.uiState.value.suraName to interactor.callLog)
    }

    @Test
    fun `a sura restored after process death opens on its first aya`() = runTest(mainDispatcherRule.dispatcher) {
        createViewModel().onSuraSelected(4, "Sura 4")
        val restored = TafseerViewModel(application, restoredState(), interactor)

        restored.startOn(3, aya = 2)

        assertEquals(1, restored.uiState.value.ayaNumber)
    }

    @Test
    fun `starting after process death restores the picked book`() = runTest(mainDispatcherRule.dispatcher) {
        selectBookInPrefs()
        seedSura(3)
        createViewModel().onBookSelected("new.db", "book-2", "New book")
        val restored = TafseerViewModel(application, restoredState(), interactor)

        restored.start("Sura 3", 3, 1, "book.db", "Book")
        runCurrent()

        assertEquals("New book" to true, restored.uiState.value.bookName to ("book:new.db:3" in interactor.callLog))
    }

    @Test
    fun `the query is restored after process death`() = runTest(mainDispatcherRule.dispatcher) {
        createViewModel().onQueryChange("mercy")

        val restored = TafseerViewModel(application, restoredState(), interactor)

        assertEquals("mercy", restored.uiState.value.query)
    }

    @Test
    fun `picking a sura clears the query`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()
        viewModel.onQueryChange("mercy")

        viewModel.onSuraSelected(2, "Sura 2")

        assertEquals("" to 1, viewModel.uiState.value.query to viewModel.uiState.value.searchResets)
    }

    @Test
    fun `the search field starts again under a new key after process death too`() = runTest(mainDispatcherRule.dispatcher) {
        createViewModel().onSuraSelected(2, "Sura 2")
        val restored = TafseerViewModel(application, restoredState(), interactor)

        restored.onSuraSelected(3, "Sura 3")

        assertEquals(2, restored.uiState.value.searchResets)
    }

    @Test
    fun `picking a sura scrolls to its first aya`() = runTest(mainDispatcherRule.dispatcher) {
        selectLanguageInPrefs(Constants.Language.ARABIC_CODE)
        seedSura(2, ayaCount = 5)
        val viewModel = createViewModel()
        viewModel.startOn(2, aya = 4)

        viewModel.onSuraSelected(2, "Sura 2")
        runCurrent()

        assertEquals(0, viewModel.uiState.value.scrollIndex)
    }

    @Test
    fun `without a downloaded book the book label asks to choose one`() = runTest(mainDispatcherRule.dispatcher) {
        selectLanguageInPrefs("en")
        val viewModel = createViewModel()

        load(viewModel, 1)

        assertTrue(viewModel.uiState.value.chooseBook)
    }

    @Test
    fun `selecting a book stops asking to choose one`() = runTest(mainDispatcherRule.dispatcher) {
        selectLanguageInPrefs("en")
        seedSura(1)
        val viewModel = createViewModel()
        load(viewModel, 1)

        viewModel.onBookSelected("book.db", "book-1", "Book One")

        assertFalse(viewModel.uiState.value.chooseBook)
    }

    @Test
    fun `changing the translation language persists it`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()

        viewModel.onTranslationLanguageChanged("fr")

        assertEquals("fr", AppPreferencesManager.getQuranTranslationLanguage(application))
    }

    @Test
    fun `changing the translation language shows it`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()

        viewModel.onTranslationLanguageChanged("fr")

        assertEquals("fr", viewModel.uiState.value.translationLanguage)
    }

    @Test
    fun `refreshing the languages picks up a translation language changed elsewhere`() =
        runTest(mainDispatcherRule.dispatcher) {
            selectLanguageInPrefs("en")
            val viewModel = createViewModel()
            selectLanguageInPrefs("fr")

            viewModel.refreshLanguages()

            assertEquals("fr", viewModel.uiState.value.translationLanguage)
        }

    private fun TestScope.shownFromBook(): TafseerViewModel {
        selectBookInPrefs()
        seedSura(1)
        val viewModel = createViewModel()
        viewModel.start("Sura 1", 1, 2, "book.db", "Book One")
        runCurrent()
        return viewModel
    }

    @Test
    fun `changing the translation language to Arabic shows the default tafseers`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = shownFromBook()

            viewModel.onTranslationLanguageChanged(Constants.Language.ARABIC_CODE)
            runCurrent()

            assertEquals(interactor.defaultTafseers[1] to null, viewModel.uiState.value.run { tafseerItems to bookName })
        }

    @Test
    fun `changing the translation language to another one asks for a book`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = shownFromBook()

        viewModel.onTranslationLanguageChanged("fr")
        runCurrent()

        assertEquals(true to emptyList<TafseerModel>(), viewModel.uiState.value.run { chooseBook to tafseerItems })
    }

    @Test
    fun `picking the same translation language again keeps the book`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = shownFromBook()
        interactor.callLog.clear()

        viewModel.onTranslationLanguageChanged("en")
        runCurrent()

        assertEquals("Book One" to emptyList<String>(), viewModel.uiState.value.bookName to interactor.callLog)
    }

    @Test
    fun `a translation language changed elsewhere forgets the book of the old one`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = shownFromBook()
            selectLanguageInPrefs(Constants.Language.ARABIC_CODE)

            viewModel.start("Sura 1", 1, 2, "book.db", "Book One")
            viewModel.refreshLanguages()
            runCurrent()

            assertEquals(interactor.defaultTafseers[1] to null, viewModel.uiState.value.run { tafseerItems to bookName })
        }

    @Test
    fun `a book forgotten with its language stays forgotten after process death`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = shownFromBook()
            viewModel.onBookSelected("new.db", "book-2", "New book")
            viewModel.onTranslationLanguageChanged(Constants.Language.ARABIC_CODE)
            runCurrent()
            val restored = TafseerViewModel(application, restoredState(), interactor)

            restored.start("Sura 1", 1, 2, "book.db", "Book One")
            runCurrent()

            assertEquals(interactor.defaultTafseers[1] to null, restored.uiState.value.run { tafseerItems to bookName })
        }

    @Test
    fun `the opened aya is scrolled to only once`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = shownFromBook()
        assertEquals(1, viewModel.uiState.value.scrollIndex)

        viewModel.onListShown()

        assertNull(viewModel.uiState.value.scrollIndex)
    }

    @Test
    fun `another book is scrolled to the opened aya again`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = shownFromBook()
        viewModel.onListShown()

        viewModel.onBookSelected("new.db", "book-2", "New book")
        runCurrent()

        assertEquals(1, viewModel.uiState.value.scrollIndex)
    }

    @Test
    fun `the language name follows the translation language`() {
        val state = TafseerUiState(translationLanguage = "fr")

        assertEquals(
            Constants.Language.NAMES_STR_IDS[Constants.Language.CODES.indexOf("fr")],
            state.languageName,
        )
    }

    @Test
    fun `rows run left to right when neither language is Arabic`() {
        assertTrue(TafseerUiState(appLanguage = "en", translationLanguage = "fr").rowsLeftToRight)
    }

    @Test
    fun `rows run right to left with an Arabic app language`() {
        assertFalse(TafseerUiState(appLanguage = "ar", translationLanguage = "en").rowsLeftToRight)
    }

    @Test
    fun `rows run right to left with an Arabic translation language`() {
        assertFalse(TafseerUiState(appLanguage = "en", translationLanguage = "ar").rowsLeftToRight)
    }

    private val items = listOf(
        TafseerModel("a", "ta", "In the Name of God"),
        TafseerModel("b", "tb", "Praise be to God"),
        TafseerModel("c", "tc", "Most merciful"),
    )

    @Test
    fun `only items whose text contains the query are visible, ignoring case`() {
        val state = TafseerUiState(loading = false, tafseerItems = items, query = "GOD")

        assertEquals(listOf(IndexedValue(0, items[0]), IndexedValue(1, items[1])), state.visibleTafseers)
    }

    @Test
    fun `visible items keep their index in the full list`() {
        val state = TafseerUiState(loading = false, tafseerItems = items, query = "merciful")

        assertEquals(listOf(2), state.visibleTafseers.map { it.index })
    }

    @Test
    fun `the opening aya is scrolled to`() {
        assertEquals(1, TafseerUiState(loading = false, tafseerItems = items, ayaNumber = 2).scrollIndex)
    }

    @Test
    fun `an opening aya past the last item scrolls to the top`() {
        assertEquals(0, TafseerUiState(loading = false, tafseerItems = items, ayaNumber = 7).scrollIndex)
    }

    @Test
    fun `nothing is scrolled to while a search hides part of the list`() {
        val state = TafseerUiState(loading = false, tafseerItems = items, ayaNumber = 2, query = "a")

        assertNull(state.scrollIndex)
    }

    @Test
    fun `nothing is scrolled to while loading`() {
        assertNull(TafseerUiState(loading = true, tafseerItems = items, ayaNumber = 2).scrollIndex)
    }

    @Test
    fun `nothing is scrolled to without items`() {
        assertNull(TafseerUiState(loading = false, ayaNumber = 2).scrollIndex)
    }

    // endregion

    private class FakeTafseerInteractor : TafseerInteractor {
        val defaultTafseers = mutableMapOf<Int, List<TafseerModel>>()
        val bookTafseers = mutableMapOf<Int, List<Translation>>()

        /** Ordered record of calls: `tafseers:<sura>`, `book:<db>:<sura>`. */
        val callLog = mutableListOf<String>()
        val readDbNames = mutableListOf<String>()

        var failOnDefaultTafseers: Exception? = null
        var failOnBookTafseers: Exception? = null
        var gateDefaultTafseers: CompletableDeferred<Unit>? = null
        val gateForSura = mutableMapOf<Int, CompletableDeferred<Unit>>()
        var onDefaultTafseers: suspend (Int) -> Unit = {}
        var closed = false

        override suspend fun getSuraTafseers(suraNumber: Int): List<TafseerModel> {
            callLog += "tafseers:$suraNumber"
            gateDefaultTafseers?.await()
            gateForSura[suraNumber]?.await()
            onDefaultTafseers(suraNumber)
            failOnDefaultTafseers?.let { throw it }
            return defaultTafseers[suraNumber].orEmpty()
        }

        override suspend fun getSuraBookTafseers(bookDbName: String, suraNumber: Int): List<Translation> {
            callLog += "book:$bookDbName:$suraNumber"
            readDbNames += bookDbName
            failOnBookTafseers?.let { throw it }
            return bookTafseers[suraNumber].orEmpty()
        }

        override fun close() {
            closed = true
        }
    }
}
