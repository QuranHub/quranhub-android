package app.quranhub.feature.mushaf.viewmodel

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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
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
class TafseerViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(StandardTestDispatcher())

    private val application = InMemoryPreferencesApplication()
    private val interactor = FakeTafseerInteractor()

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
        val viewModel = TafseerViewModel(application, interactor)
        runCurrent()
        return viewModel
    }

    private fun TestScope.load(viewModel: TafseerViewModel, sura: Int) {
        viewModel.onSuraSelected(sura)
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

    // region initial state

    @Test
    fun `initial state is loading with no items and no book name`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()

            assertEquals(TafseerUiState(loading = true, tafseerItems = emptyList(), bookName = null), viewModel.uiState.value)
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
    fun `with a selected book the translation database is initialised with the book db name first`() =
        runTest(mainDispatcherRule.dispatcher) {
            selectBookInPrefs()
            seedSura(1)
            val viewModel = createViewModel()
            viewModel.setSelectedBook("book.db", "Book One")

            load(viewModel, 1)

            assertEquals(listOf<String?>("book.db"), interactor.initializedDbNames)
            assertEquals(listOf("tafseers:1", "init:book.db", "book:1"), interactor.callLog)
        }

    @Test
    fun `selected book with no translations publishes an empty list and DataLoadFailed`() =
        runTest(mainDispatcherRule.dispatcher) {
            selectBookInPrefs()
            interactor.defaultTafseers[1] = listOf(ayaTafseer(1, 1))
            interactor.bookTafseers[1] = emptyList()
            val viewModel = createViewModel()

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

            load(viewModel, 1)

            assertFalse(viewModel.uiState.value.loading)
            viewModel.assertNextEvent(TafseerEvent.DataLoadFailed)
        }

    @Test
    fun `failure while opening the translation database stops loading and reports DataLoadFailed`() =
        runTest(mainDispatcherRule.dispatcher) {
            selectBookInPrefs()
            seedSura(1)
            interactor.failOnInit = IllegalStateException("cannot open db")
            val viewModel = createViewModel()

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

            assertEquals(TafseerUiState(loading = false, tafseerItems = emptyList(), bookName = null), viewModel.uiState.value)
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

            viewModel.onSuraSelected(1)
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

            viewModel.onSuraSelected(1)
            runCurrent()
            viewModel.onSuraSelected(2)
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

            viewModel.onSuraSelected(1)
            runCurrent()
            viewModel.onSuraSelected(2)
            runCurrent()
            gateOne.complete(Unit)
            runCurrent()

            assertTrue(viewModel.uiState.value.tafseerItems.isEmpty())
            gateTwo.complete(Unit)
            runCurrent()
            assertEquals(interactor.defaultTafseers[2], viewModel.uiState.value.tafseerItems)
        }

    @Test
    fun `KNOWN ISSUE a cancelled in-flight load reports DataLoadFailed and clears loading while the newer load is still running`() =
        runTest(mainDispatcherRule.dispatcher) {
            // loadDefaultTafseers/loadBookTafseers catch Exception, which also swallows the
            // CancellationException of the cancelled job and routes it to onLoadFailed().
            selectLanguageInPrefs(Constants.Language.ARABIC_CODE)
            seedSura(1)
            seedSura(2)
            interactor.gateForSura[1] = CompletableDeferred()
            interactor.gateForSura[2] = CompletableDeferred()
            val viewModel = createViewModel()

            viewModel.onSuraSelected(1)
            runCurrent()
            viewModel.onSuraSelected(2)
            runCurrent()

            assertFalse("loading is cleared although sura 2 is still loading", viewModel.uiState.value.loading)
            viewModel.assertNextEvent(TafseerEvent.DataLoadFailed)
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

            assertEquals(listOf<String?>("new.db"), interactor.initializedDbNames)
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

            assertEquals(listOf("tafseers:5", "init:new.db", "book:5"), interactor.callLog)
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

            assertEquals(listOf<String?>("old.db", "new.db"), interactor.initializedDbNames)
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
            assertEquals(listOf<String?>("first.db"), interactor.initializedDbNames)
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
            assertEquals(listOf<String?>("first.db"), interactor.initializedDbNames)
        }

    // endregion

    private class FakeTafseerInteractor : TafseerInteractor {
        val defaultTafseers = mutableMapOf<Int, List<TafseerModel>>()
        val bookTafseers = mutableMapOf<Int, List<Translation>>()

        /** Ordered record of calls: `tafseers:<sura>`, `init:<db>`, `book:<sura>`. */
        val callLog = mutableListOf<String>()
        val initializedDbNames = mutableListOf<String?>()

        var failOnDefaultTafseers: Exception? = null
        var failOnBookTafseers: Exception? = null
        var failOnInit: Exception? = null
        var gateDefaultTafseers: CompletableDeferred<Unit>? = null
        val gateForSura = mutableMapOf<Int, CompletableDeferred<Unit>>()

        override suspend fun initTranslationDB(dbName: String?) {
            callLog += "init:$dbName"
            initializedDbNames += dbName
            failOnInit?.let { throw it }
        }

        override fun getSuraTafseers(suraNumber: Int): Flow<List<TafseerModel>> = flow {
            callLog += "tafseers:$suraNumber"
            gateDefaultTafseers?.await()
            gateForSura[suraNumber]?.await()
            failOnDefaultTafseers?.let { throw it }
            emit(defaultTafseers[suraNumber].orEmpty())
        }

        override fun getSuraBookTafseers(suraNumber: Int): Flow<List<Translation>> = flow {
            callLog += "book:$suraNumber"
            failOnBookTafseers?.let { throw it }
            emit(bookTafseers[suraNumber].orEmpty())
        }
    }
}
