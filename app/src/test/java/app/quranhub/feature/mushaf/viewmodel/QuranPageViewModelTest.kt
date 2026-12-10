package app.quranhub.feature.mushaf.viewmodel

import app.cash.turbine.test
import app.quranhub.R
import app.quranhub.core.data.local.entity.Aya
import app.quranhub.core.data.local.entity.AyaBookmark
import app.quranhub.core.data.local.entity.BookmarkType
import app.quranhub.core.data.local.entity.Note
import app.quranhub.core.data.model.BookmarkModel
import app.quranhub.feature.mushaf.interactor.QuranPageInteractor
import app.quranhub.feature.mushaf.viewmodel.QuranPageViewModel.QuranPageEvent
import app.quranhub.testutil.MainDispatcherRule
import app.quranhub.testutil.fakeApplication
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class QuranPageViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(StandardTestDispatcher())

    private val pageInfoFailed = "page info failed"
    private val bookmarkSaved = "bookmark saved"
    private val bookmarkFailed = "bookmark failed"
    private val bookmarkRemoveFailed = "bookmark remove failed"
    private val application = fakeApplication(
        strings = mapOf(
            R.string.page_info_failed to pageInfoFailed,
            R.string.success_insert_bookmark to bookmarkSaved,
            R.string.insert_bookmark_failed to bookmarkFailed,
            R.string.bookmark_failed_removed to bookmarkRemoveFailed,
        )
    )
    private val interactor = FakeQuranPageInteractor()

    private fun aya(id: Int, page: Int = 5) = Aya(
        id = id, sura = 1, suraAya = id, text = "text $id", pureText = "pure $id", page = page,
        amount = 0.0, juz = 1, x = 0, y = 0, xw = 0, yw = 0, tafseer = ""
    )

    /** Creates the ViewModel for [page] and lets its initial load finish. */
    private fun TestScope.createViewModel(page: Int = 5): QuranPageViewModel {
        val viewModel = QuranPageViewModel(application, page, interactor)
        runCurrent()
        return viewModel
    }

    /** Creates a ViewModel with [selected] as its selected aya. */
    private fun TestScope.createViewModelWithSelectedAya(selected: Aya = aya(7)): QuranPageViewModel {
        val viewModel = createViewModel()
        viewModel.selectAya(selected)
        return viewModel
    }

    /**
     * Records every `saving` value [viewModel] publishes from now on. The collector is unconfined,
     * so even a transient `true` that is reset before the test body resumes is captured.
     */
    private fun TestScope.recordSavingStates(viewModel: QuranPageViewModel): List<Boolean> {
        val states = mutableListOf<Boolean>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect { states += it.saving }
        }
        return states
    }

    private suspend fun QuranPageViewModel.assertNoEvents() {
        events.test { expectNoEvents() }
    }

    // region init

    @Test
    fun `init loads the ayas of the page the ViewModel was created for`() =
        runTest(mainDispatcherRule.dispatcher) {
            interactor.pageAyas[5] = listOf(aya(1), aya(2))
            interactor.pageAyas[6] = listOf(aya(3))

            val viewModel = createViewModel(page = 5)

            assertEquals(listOf(5), interactor.requestedPages)
            assertEquals(listOf(aya(1), aya(2)), viewModel.uiState.value.pageAyas)
        }

    @Test
    fun `initial state has no selection and is not saving`() = runTest(mainDispatcherRule.dispatcher) {
        val state = createViewModel().uiState.value

        assertNull(state.selectedAya)
        assertNull(state.selectedAyaBookmarkType)
        assertNull(state.selectedAyaNote)
        assertFalse(state.saving)
        assertEquals(emptyList<BookmarkType>(), state.bookmarkTypes)
    }

    @Test
    fun `init failure shows the page info message and leaves the page empty`() =
        runTest(mainDispatcherRule.dispatcher) {
            interactor.onGetPageAyas = { throw IllegalStateException("db closed") }
            val viewModel = QuranPageViewModel(application, 5, interactor)

            viewModel.events.test {
                runCurrent()

                assertEquals(QuranPageEvent.ShowMessage(pageInfoFailed), awaitItem())
                assertEquals(emptyList<Aya>(), viewModel.uiState.value.pageAyas)
            }
        }

    // endregion

    // region loadInitAya

    @Test
    fun `loadInitAya selects the aya and emits InitAyaLoaded with the previous aya`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()
            interactor.ayaWithPrevious = aya(10) to aya(9)

            viewModel.events.test {
                viewModel.loadInitAya(pageNumber = 5, ayaId = 10)
                runCurrent()

                assertEquals(QuranPageEvent.InitAyaLoaded(aya(10), aya(9)), awaitItem())
                assertEquals(aya(10), viewModel.uiState.value.selectedAya)
            }
        }

    @Test
    fun `loadInitAya emits InitAyaLoaded with no previous aya for the first aya`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()
            interactor.ayaWithPrevious = aya(1) to null

            viewModel.events.test {
                viewModel.loadInitAya(pageNumber = 1, ayaId = 1)
                runCurrent()

                assertEquals(QuranPageEvent.InitAyaLoaded(aya(1), null), awaitItem())
            }
        }

    @Test
    fun `loadInitAya queries the interactor with the page and aya it was given`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel(page = 5)

            viewModel.loadInitAya(pageNumber = 8, ayaId = 42)
            runCurrent()

            assertEquals(listOf(8 to 42), interactor.requestedInitAyas)
        }

    @Test
    fun `loadInitAya does nothing when the aya is not found`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()
        interactor.ayaWithPrevious = null to aya(9)

        viewModel.loadInitAya(pageNumber = 5, ayaId = 10)
        runCurrent()

        assertNull(viewModel.uiState.value.selectedAya)
        viewModel.assertNoEvents()
    }

    @Test
    fun `loadInitAya failure is swallowed without selecting or emitting`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()
            interactor.onGetPageAyaWithPrevious = { _, _ -> throw IllegalStateException("db closed") }

            viewModel.loadInitAya(pageNumber = 5, ayaId = 10)
            runCurrent()

            assertNull(viewModel.uiState.value.selectedAya)
            viewModel.assertNoEvents()
        }

    // endregion

    // region selectAya / loadAyaState

    @Test
    fun `selectAya selects the aya`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()

        viewModel.selectAya(aya(7))

        assertEquals(aya(7), viewModel.uiState.value.selectedAya)
    }

    @Test
    fun `selectAya resets the previous aya's bookmark type and note`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()
            interactor.bookmarkTypeByAya[7] = BookmarkModel(bookmarkTypeId = 2, colorIndex = 3)
            interactor.notes[7] = note(7)
            viewModel.selectAya(aya(7))
            viewModel.loadAyaState(7)
            runCurrent()

            viewModel.selectAya(aya(8))

            val state = viewModel.uiState.value
            assertEquals(aya(8), state.selectedAya)
            assertNull(state.selectedAyaBookmarkType)
            assertNull(state.selectedAyaNote)
        }

    @Test
    fun `loadAyaState loads the bookmark type and note of the aya`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()
            interactor.bookmarkTypeByAya[7] = BookmarkModel(bookmarkTypeId = 2, colorIndex = 3)
            interactor.notes[7] = note(7)

            viewModel.loadAyaState(7)
            runCurrent()

            val state = viewModel.uiState.value
            assertEquals(BookmarkModel(bookmarkTypeId = 2, colorIndex = 3), state.selectedAyaBookmarkType)
            assertEquals(note(7), state.selectedAyaNote)
        }

    @Test
    fun `loadAyaState leaves both null for an aya without bookmark or note`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()

            viewModel.loadAyaState(7)
            runCurrent()

            assertNull(viewModel.uiState.value.selectedAyaBookmarkType)
            assertNull(viewModel.uiState.value.selectedAyaNote)
        }

    @Test
    fun `loadAyaState clears the previous aya's state before the new one is loaded`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()
            interactor.bookmarkTypeByAya[7] = BookmarkModel(1, 1)
            interactor.notes[7] = note(7)
            viewModel.loadAyaState(7)
            runCurrent()
            val pending = CompletableDeferred<Unit>()
            interactor.onGetBookmarkType = {
                pending.await()
                null
            }

            viewModel.loadAyaState(8)
            runCurrent()

            assertNull(viewModel.uiState.value.selectedAyaBookmarkType)
            assertNull(viewModel.uiState.value.selectedAyaNote)
            pending.complete(Unit)
        }

    @Test
    fun `loadAyaState failure keeps the cleared state`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()
        interactor.bookmarkTypeByAya[7] = BookmarkModel(1, 1)
        interactor.notes[7] = note(7)
        viewModel.loadAyaState(7)
        runCurrent()
        interactor.onGetBookmarkType = { throw IllegalStateException("db closed") }

        viewModel.loadAyaState(8)
        runCurrent()

        assertNull(viewModel.uiState.value.selectedAyaBookmarkType)
        assertNull(viewModel.uiState.value.selectedAyaNote)
        viewModel.assertNoEvents()
    }

    // endregion

    // region insertAyaBookmark

    @Test
    fun `insertAyaBookmark saves the bookmark for the selected aya and shows the success message`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModelWithSelectedAya(aya(7))

            viewModel.events.test {
                viewModel.insertAyaBookmark(bookmarkTypeId = 3)
                runCurrent()

                assertEquals(QuranPageEvent.ShowMessage(bookmarkSaved), awaitItem())
                assertEquals(listOf(AyaBookmark(7, 3, aya(7))), interactor.insertedBookmarks)
            }
        }

    @Test
    fun `insertAyaBookmark is saving until the interactor returns`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModelWithSelectedAya()
            val pending = CompletableDeferred<Unit>()
            interactor.onInsertAyaBookmark = { pending.await() }

            viewModel.insertAyaBookmark(1)
            runCurrent()
            assertTrue(viewModel.uiState.value.saving)

            pending.complete(Unit)
            runCurrent()
            assertFalse(viewModel.uiState.value.saving)
        }

    @Test
    fun `insertAyaBookmark failure shows the failure message and stops saving`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModelWithSelectedAya()
            val pending = CompletableDeferred<Unit>()
            interactor.onInsertAyaBookmark = {
                pending.await()
                throw IllegalStateException("db closed")
            }

            viewModel.events.test {
                viewModel.insertAyaBookmark(1)
                runCurrent()
                assertTrue(viewModel.uiState.value.saving)

                pending.complete(Unit)
                runCurrent()

                assertEquals(QuranPageEvent.ShowMessage(bookmarkFailed), awaitItem())
                assertFalse(viewModel.uiState.value.saving)
                assertEquals(emptyList<AyaBookmark>(), interactor.insertedBookmarks)
            }
        }

    @Test
    fun `insertAyaBookmark does nothing when no aya is selected`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()
            val savingStates = recordSavingStates(viewModel)

            viewModel.insertAyaBookmark(1)
            runCurrent()

            assertEquals(emptyList<AyaBookmark>(), interactor.insertedBookmarks)
            assertEquals(listOf(false), savingStates) // never became true
            viewModel.assertNoEvents()
        }

    // endregion

    // region addCustomBookmark

    @Test
    fun `addCustomBookmark saves a new type for the selected aya and shows the success message`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModelWithSelectedAya(aya(7))
            interactor.bookmarkTypes = listOf(type(1), type(2))
            viewModel.loadBookmarkTypes()
            runCurrent()

            viewModel.events.test {
                skipItems(1) // ShowBookmarkTypePicker from loadBookmarkTypes

                viewModel.addCustomBookmark("Memorize", colorIndex = 4)
                runCurrent()

                assertEquals(QuranPageEvent.ShowMessage(bookmarkSaved), awaitItem())
                assertEquals(
                    listOf(aya(7) to BookmarkType(3, "Memorize", 4)),
                    interactor.insertedCustomBookmarks
                )
            }
        }

    @Test
    fun `addCustomBookmark is saving until the interactor returns`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModelWithSelectedAya()
            val pending = CompletableDeferred<Unit>()
            interactor.onInsertCustomBookmark = { _, _ -> pending.await() }

            viewModel.addCustomBookmark("Memorize", 1)
            runCurrent()
            assertTrue(viewModel.uiState.value.saving)

            pending.complete(Unit)
            runCurrent()
            assertFalse(viewModel.uiState.value.saving)
        }

    @Test
    fun `addCustomBookmark failure shows the failure message and stops saving`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModelWithSelectedAya()
            val pending = CompletableDeferred<Unit>()
            interactor.onInsertCustomBookmark = { _, _ ->
                pending.await()
                throw IllegalStateException("db closed")
            }

            viewModel.events.test {
                viewModel.addCustomBookmark("Memorize", 1)
                runCurrent()
                assertTrue(viewModel.uiState.value.saving)

                pending.complete(Unit)
                runCurrent()

                assertEquals(QuranPageEvent.ShowMessage(bookmarkFailed), awaitItem())
                assertFalse(viewModel.uiState.value.saving)
            }
        }

    @Test
    fun `addCustomBookmark does nothing when no aya is selected`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()
            val savingStates = recordSavingStates(viewModel)

            viewModel.addCustomBookmark("Memorize", 1)
            runCurrent()

            assertEquals(emptyList<Pair<Aya, BookmarkType>>(), interactor.insertedCustomBookmarks)
            assertEquals(listOf(false), savingStates) // never became true
            viewModel.assertNoEvents()
        }

    @Test
    fun `KNOWN ISSUE addCustomBookmark derives the type id from stale state when types were never loaded`() =
        runTest(mainDispatcherRule.dispatcher) {
            // Three types already exist, but the ViewModel never loaded them, so it believes
            // there are none and proposes id 1, which collides with the existing type 1.
            interactor.bookmarkTypes = listOf(type(1), type(2), type(3))
            val viewModel = createViewModelWithSelectedAya()

            viewModel.addCustomBookmark("Memorize", 1)
            runCurrent()

            assertEquals(1, interactor.insertedCustomBookmarks.single().second.typeId)
        }

    @Test
    fun `KNOWN ISSUE addCustomBookmark reuses the same type id when called twice without reloading types`() =
        runTest(mainDispatcherRule.dispatcher) {
            interactor.bookmarkTypes = listOf(type(1), type(2))
            val viewModel = createViewModelWithSelectedAya()
            viewModel.loadBookmarkTypes()
            runCurrent()

            viewModel.addCustomBookmark("First", 1)
            runCurrent()
            viewModel.addCustomBookmark("Second", 2)
            runCurrent()

            assertEquals(listOf(3, 3), interactor.insertedCustomBookmarks.map { it.second.typeId })
        }

    // endregion

    // region loadBookmarkTypes

    @Test
    fun `loadBookmarkTypes updates the types and then asks to show the picker`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()
            interactor.bookmarkTypes = listOf(type(1), type(2))
            val typesSeenWhenPickerRequested = mutableListOf<List<BookmarkType>>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.events.collect {
                    if (it == QuranPageEvent.ShowBookmarkTypePicker) {
                        typesSeenWhenPickerRequested += viewModel.uiState.value.bookmarkTypes
                    }
                }
            }

            viewModel.loadBookmarkTypes()
            runCurrent()

            assertEquals(listOf(listOf(type(1), type(2))), typesSeenWhenPickerRequested)
        }

    @Test
    fun `loadBookmarkTypes failure keeps the types and does not show the picker`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()
            interactor.onGetBookmarkTypes = { throw IllegalStateException("db closed") }

            viewModel.loadBookmarkTypes()
            runCurrent()

            assertEquals(emptyList<BookmarkType>(), viewModel.uiState.value.bookmarkTypes)
            viewModel.assertNoEvents()
        }

    // endregion

    // region removeBookmark

    @Test
    fun `removeBookmark removes the selected aya's bookmark and emits BookmarkRemoved`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModelWithSelectedAya(aya(7))

            viewModel.events.test {
                viewModel.removeBookmark()
                runCurrent()

                assertEquals(QuranPageEvent.BookmarkRemoved, awaitItem())
                assertEquals(listOf(7), interactor.removedBookmarkAyaIds)
            }
        }

    @Test
    fun `removeBookmark is saving until the interactor returns`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModelWithSelectedAya()
            val pending = CompletableDeferred<Unit>()
            interactor.onRemoveBookmark = { pending.await() }

            viewModel.removeBookmark()
            runCurrent()
            assertTrue(viewModel.uiState.value.saving)

            pending.complete(Unit)
            runCurrent()
            assertFalse(viewModel.uiState.value.saving)
        }

    @Test
    fun `removeBookmark failure shows the removal failure message and stops saving`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModelWithSelectedAya()
            val pending = CompletableDeferred<Unit>()
            interactor.onRemoveBookmark = {
                pending.await()
                throw IllegalStateException("db closed")
            }

            viewModel.events.test {
                viewModel.removeBookmark()
                runCurrent()
                assertTrue(viewModel.uiState.value.saving)

                pending.complete(Unit)
                runCurrent()

                assertEquals(QuranPageEvent.ShowMessage(bookmarkRemoveFailed), awaitItem())
                assertFalse(viewModel.uiState.value.saving)
            }
        }

    @Test
    fun `removeBookmark does nothing when no aya is selected`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()
        val savingStates = recordSavingStates(viewModel)

        viewModel.removeBookmark()
        runCurrent()

        assertEquals(emptyList<Int>(), interactor.removedBookmarkAyaIds)
        assertEquals(listOf(false), savingStates) // never became true
        viewModel.assertNoEvents()
    }

    // endregion

    // region saveNote

    @Test
    fun `saveNote hands the note to the interactor`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()

        viewModel.saveNote(note(7, "remember"))
        runCurrent()

        assertEquals(listOf(note(7, "remember")), interactor.addedNotes)
    }

    @Test
    fun `saveNote is saving until the interactor returns`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()
        val pending = CompletableDeferred<Unit>()
        interactor.onAddNote = { pending.await() }

        viewModel.saveNote(note(7))
        runCurrent()
        assertTrue(viewModel.uiState.value.saving)

        pending.complete(Unit)
        runCurrent()
        assertFalse(viewModel.uiState.value.saving)
    }

    @Test
    fun `saveNote failure stops saving and shows no message`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()
        val pending = CompletableDeferred<Unit>()
        interactor.onAddNote = {
            pending.await()
            throw IllegalStateException("db closed")
        }

        viewModel.saveNote(note(7))
        runCurrent()
        assertTrue(viewModel.uiState.value.saving)

        pending.complete(Unit)
        runCurrent()

        assertFalse(viewModel.uiState.value.saving)
        viewModel.assertNoEvents()
    }

    // endregion

    private fun type(id: Int) = BookmarkType(id, "type $id", id)

    private fun note(ayaId: Int, text: String? = "note $ayaId") = Note(ayaId, 1, text, null)
}

/**
 * In-memory [QuranPageInteractor]. Every operation records its input and can be overridden with
 * a hook (`onX`) to suspend or throw.
 */
private class FakeQuranPageInteractor : QuranPageInteractor {

    val pageAyas = mutableMapOf<Int, List<Aya>>()
    var ayaWithPrevious: Pair<Aya?, Aya?> = null to null
    val bookmarkTypeByAya = mutableMapOf<Int, BookmarkModel>()
    val notes = mutableMapOf<Int, Note>()
    var bookmarkTypes: List<BookmarkType> = emptyList()

    val requestedPages = mutableListOf<Int>()
    val requestedInitAyas = mutableListOf<Pair<Int, Int>>()
    val insertedBookmarks = mutableListOf<AyaBookmark>()
    val insertedCustomBookmarks = mutableListOf<Pair<Aya, BookmarkType>>()
    val removedBookmarkAyaIds = mutableListOf<Int>()
    val addedNotes = mutableListOf<Note>()

    var onGetPageAyas: suspend (Int) -> List<Aya> = { pageAyas[it].orEmpty() }
    var onGetPageAyaWithPrevious: suspend (Int, Int) -> Pair<Aya?, Aya?> = { _, _ -> ayaWithPrevious }
    var onGetBookmarkType: suspend (Int) -> BookmarkModel? = { bookmarkTypeByAya[it] }
    var onInsertAyaBookmark: suspend (AyaBookmark) -> Unit = {}
    var onRemoveBookmark: suspend (Int) -> Unit = {}
    var onAddNote: suspend (Note) -> Unit = {}
    var onGetBookmarkTypes: suspend () -> List<BookmarkType> = { bookmarkTypes }
    var onInsertCustomBookmark: suspend (Aya, BookmarkType) -> Unit = { _, _ -> }

    override suspend fun getPageAyaWithPrevious(pageNumber: Int, ayaId: Int): Pair<Aya?, Aya?> {
        requestedInitAyas += pageNumber to ayaId
        return onGetPageAyaWithPrevious(pageNumber, ayaId)
    }

    override suspend fun getPageAyas(page: Int): List<Aya> {
        requestedPages += page
        return onGetPageAyas(page)
    }

    override suspend fun getBookmarkType(ayaId: Int): BookmarkModel? = onGetBookmarkType(ayaId)

    override suspend fun insertAyaBookmark(ayaBookmark: AyaBookmark) {
        onInsertAyaBookmark(ayaBookmark)
        insertedBookmarks += ayaBookmark
    }

    override suspend fun removeBookmark(ayaId: Int) {
        onRemoveBookmark(ayaId)
        removedBookmarkAyaIds += ayaId
    }

    override suspend fun addNote(note: Note) {
        onAddNote(note)
        addedNotes += note
    }

    override suspend fun checkAyaNote(ayaId: Int): Note? = notes[ayaId]

    override suspend fun getBookmarkTypes(): List<BookmarkType> = onGetBookmarkTypes()

    override suspend fun insertCustomBookmark(currentAya: Aya, type: BookmarkType) {
        onInsertCustomBookmark(currentAya, type)
        insertedCustomBookmarks += currentAya to type
    }
}
