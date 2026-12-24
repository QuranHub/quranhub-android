package app.quranhub.feature.mushaf.viewmodel

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import app.quranhub.R
import app.quranhub.core.data.local.entity.Note
import app.quranhub.feature.mushaf.interactor.NotesInteractor
import app.quranhub.feature.mushaf.model.DisplayedNote
import app.quranhub.feature.mushaf.viewmodel.NotesViewModel.NotesEvent
import app.quranhub.feature.mushaf.viewmodel.NotesViewModel.NotesUiState
import app.quranhub.testutil.MainDispatcherRule
import app.quranhub.testutil.fakeApplication
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
class NotesViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(StandardTestDispatcher())

    private val errorMessage = "data failed"
    private val application = fakeApplication(strings = mapOf(R.string.data_failed to errorMessage))
    private val interactor = FakeNotesInteractor()
    private val savedState = SavedStateHandle()

    private fun displayedNote(ayaId: Int, text: String? = "note $ayaId") = DisplayedNote(
        ayaId = ayaId, noteType = 1, noteText = text, noteRecorderPath = null, sura = 1,
        suraAya = ayaId, pureText = "pure $ayaId", text = "text $ayaId", page = 1
    )

    private fun seedTwoNotes() {
        interactor.notes = mutableListOf(displayedNote(1), displayedNote(2))
    }

    /** Creates the ViewModel and lets its initial load finish. */
    private fun TestScope.createViewModel(): NotesViewModel {
        val viewModel = NotesViewModel(application, savedState, interactor)
        runCurrent()
        return viewModel
    }

    // region loading

    @Test
    fun `initial state is loading and not editable until the interactor answers`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = NotesViewModel(application, savedState, interactor)

            assertEquals(NotesUiState(loading = true, isListEditable = false), viewModel.uiState.value)
            assertEquals(0, viewModel.uiState.value.filterType)
        }

    @Test
    fun `init loads the notes and stops loading`() = runTest(mainDispatcherRule.dispatcher) {
        seedTwoNotes()

        val state = createViewModel().uiState.value

        assertFalse(state.loading)
        assertEquals(listOf(displayedNote(1), displayedNote(2)), state.notes)
    }

    @Test
    fun `loading stays true while the interactor has not returned`() = runTest(mainDispatcherRule.dispatcher) {
        val pending = CompletableDeferred<List<DisplayedNote>>()
        interactor.onGetNotes = { pending.await() }

        val viewModel = createViewModel()
        assertTrue(viewModel.uiState.value.loading)

        pending.complete(emptyList())
        runCurrent()
        assertFalse(viewModel.uiState.value.loading)
    }

    @Test
    fun `list is not editable when there are no notes`() = runTest(mainDispatcherRule.dispatcher) {
        assertFalse(createViewModel().uiState.value.isListEditable)
    }

    @Test
    fun `list is editable when there are notes`() = runTest(mainDispatcherRule.dispatcher) {
        seedTwoNotes()

        assertTrue(createViewModel().uiState.value.isListEditable)
    }

    @Test
    fun `load failure stops loading and shows an error`() = runTest(mainDispatcherRule.dispatcher) {
        interactor.onGetNotes = { throw IllegalStateException("db closed") }
        val viewModel = NotesViewModel(application, savedState, interactor)

        viewModel.notesEvents.test {
            runCurrent()

            assertEquals(NotesEvent.ShowError(errorMessage), awaitItem())
            assertEquals(
                NotesUiState(loading = false, notes = emptyList(), isListEditable = false),
                viewModel.uiState.value
            )
        }
    }

    // endregion

    // region edit and filter gating

    @Test
    fun `edit click on an empty list emits ListNotEditable and does not enter edit mode`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()

            viewModel.notesEvents.test {
                viewModel.onNoteEditClicked()
                runCurrent()

                assertEquals(NotesEvent.ListNotEditable, awaitItem())
                assertFalse(viewModel.uiState.value.isEditMode)
            }
        }

    @Test
    fun `edit click before the first load finished is rejected like an empty list`() =
        runTest(mainDispatcherRule.dispatcher) {
            seedTwoNotes()
            val viewModel = NotesViewModel(application, savedState, interactor)

            viewModel.notesEvents.test {
                viewModel.onNoteEditClicked()
                runCurrent()

                assertEquals(NotesEvent.ListNotEditable, awaitItem())
                assertFalse(viewModel.uiState.value.isEditMode)
            }
        }

    @Test
    fun `edit click on a non-empty list enters edit mode without an event`() =
        runTest(mainDispatcherRule.dispatcher) {
            seedTwoNotes()
            val viewModel = createViewModel()

            viewModel.notesEvents.test {
                viewModel.onNoteEditClicked()
                runCurrent()

                assertTrue(viewModel.uiState.value.isEditMode)
                expectNoEvents()
            }
        }

    @Test
    fun `finish edit leaves edit mode`() = runTest(mainDispatcherRule.dispatcher) {
        seedTwoNotes()
        val viewModel = createViewModel()
        viewModel.onNoteEditClicked()

        viewModel.onFinishEditClicked()

        assertFalse(viewModel.uiState.value.isEditMode)
    }

    @Test
    fun `filter click on an empty list emits ListNotEditable`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()

        viewModel.notesEvents.test {
            viewModel.onFilterClicked()
            runCurrent()

            assertEquals(NotesEvent.ListNotEditable, awaitItem())
            assertFalse(viewModel.uiState.value.isEditMode)
        }
    }

    @Test
    fun `filter click on a non-empty list emits nothing and changes nothing`() =
        runTest(mainDispatcherRule.dispatcher) {
            seedTwoNotes()
            val viewModel = createViewModel()
            val before = viewModel.uiState.value

            viewModel.notesEvents.test {
                viewModel.onFilterClicked()
                runCurrent()

                expectNoEvents()
                assertEquals(before, viewModel.uiState.value)
            }
        }

    // endregion

    // region search and filter state

    @Test
    fun `search query change only updates the query`() = runTest(mainDispatcherRule.dispatcher) {
        seedTwoNotes()
        val viewModel = createViewModel()
        val before = viewModel.uiState.value

        viewModel.onSearchQueryChanged("ayah")

        assertEquals(before.copy(searchQuery = "ayah"), viewModel.uiState.value)
        assertEquals(1, interactor.getNotesCalls)
    }

    @Test
    fun `filter type selection only updates the filter type`() = runTest(mainDispatcherRule.dispatcher) {
        seedTwoNotes()
        val viewModel = createViewModel()
        val before = viewModel.uiState.value

        viewModel.onFilterTypeSelected(2)

        assertEquals(before.copy(filterType = 2), viewModel.uiState.value)
        assertEquals(1, interactor.getNotesCalls)
    }

    // endregion

    // region visible notes

    private fun typedNote(ayaId: Int, noteType: Int, pureText: String) =
        displayedNote(ayaId).copy(noteType = noteType, pureText = pureText)

    private val listed = listOf(
        typedNote(1, noteType = 0, pureText = "In the Name of Allah"),
        typedNote(2, noteType = 2, pureText = "All praise is for Allah"),
        typedNote(3, noteType = 2, pureText = "Guide us"),
    )

    @Test
    fun `visible notes are all of them without a query or a type`() {
        assertEquals(listed, NotesUiState(notes = listed).visibleNotes)
    }

    @Test
    fun `visible notes are those whose aya text contains the query ignoring case`() {
        val state = NotesUiState(notes = listed, searchQuery = "allah")

        assertEquals(listOf(1, 2), state.visibleNotes.map { it.ayaId })
    }

    @Test
    fun `visible notes are those of the selected type which the filter counts from one`() {
        val state = NotesUiState(notes = listed, filterType = 3)

        assertEquals(listOf(2, 3), state.visibleNotes.map { it.ayaId })
    }

    @Test
    fun `visible notes match both the query and the selected type`() {
        val state = NotesUiState(notes = listed, searchQuery = "allah", filterType = 3)

        assertEquals(listOf(2), state.visibleNotes.map { it.ayaId })
    }

    // endregion

    // region update and delete

    @Test
    fun `updating a note saves it and reloads the list`() = runTest(mainDispatcherRule.dispatcher) {
        seedTwoNotes()
        val viewModel = createViewModel()
        val edited = Note(ayaId = 1, noteType = 1, noteText = "edited", noteRecorderPath = null)

        viewModel.updateNote(edited)
        runCurrent()

        assertEquals(listOf(edited), interactor.editedNotes)
        assertEquals("edited", viewModel.uiState.value.notes.first { it.ayaId == 1 }.noteText)
    }

    @Test
    fun `failed update shows an error and keeps the list without reloading`() =
        runTest(mainDispatcherRule.dispatcher) {
            seedTwoNotes()
            val viewModel = createViewModel()
            val before = viewModel.uiState.value
            interactor.onEdit = { throw IllegalStateException("db closed") }

            viewModel.notesEvents.test {
                viewModel.updateNote(Note(1, 1, "edited", null))
                runCurrent()

                assertEquals(NotesEvent.ShowError(errorMessage), awaitItem())
                assertEquals(before, viewModel.uiState.value)
                assertEquals(1, interactor.getNotesCalls)
            }
        }

    @Test
    fun `deleting a note removes it and reloads the list`() = runTest(mainDispatcherRule.dispatcher) {
        seedTwoNotes()
        val viewModel = createViewModel()

        viewModel.deleteNote(1)
        runCurrent()

        assertEquals(listOf(1), interactor.deletedAyaIds)
        assertEquals(listOf(2), viewModel.uiState.value.notes.map { it.ayaId })
    }

    @Test
    fun `deleting the last note makes the list not editable`() = runTest(mainDispatcherRule.dispatcher) {
        interactor.notes = mutableListOf(displayedNote(1))
        val viewModel = createViewModel()

        viewModel.deleteNote(1)
        runCurrent()

        assertTrue(viewModel.uiState.value.notes.isEmpty())
        assertFalse(viewModel.uiState.value.isListEditable)
    }

    @Test
    fun `KNOWN ISSUE deleting the last note while editing leaves edit mode on for an empty list`() =
        runTest(mainDispatcherRule.dispatcher) {
            interactor.notes = mutableListOf(displayedNote(1))
            val viewModel = createViewModel()
            viewModel.onNoteEditClicked()

            viewModel.deleteNote(1)
            runCurrent()

            assertFalse(viewModel.uiState.value.isListEditable)
            assertTrue(viewModel.uiState.value.isEditMode)
        }

    @Test
    fun `reload after a delete keeps the search query filter type and edit mode`() =
        runTest(mainDispatcherRule.dispatcher) {
            seedTwoNotes()
            val viewModel = createViewModel()
            viewModel.onNoteEditClicked()
            viewModel.onSearchQueryChanged("query")
            viewModel.onFilterTypeSelected(2)

            viewModel.deleteNote(1)
            runCurrent()

            val state = viewModel.uiState.value
            assertEquals("query", state.searchQuery)
            assertEquals(2, state.filterType)
            assertTrue(state.isEditMode)
        }

    @Test
    fun `reload after an update keeps the search query filter type and edit mode`() =
        runTest(mainDispatcherRule.dispatcher) {
            seedTwoNotes()
            val viewModel = createViewModel()
            viewModel.onNoteEditClicked()
            viewModel.onSearchQueryChanged("query")
            viewModel.onFilterTypeSelected(2)

            viewModel.updateNote(Note(ayaId = 1, noteType = 1, noteText = "edited", noteRecorderPath = null))
            runCurrent()

            val state = viewModel.uiState.value
            assertEquals("query", state.searchQuery)
            assertEquals(2, state.filterType)
            assertTrue(state.isEditMode)
            assertEquals("edited", state.notes.first { it.ayaId == 1 }.noteText)
        }

    @Test
    fun `an update followed by a delete once each reload finished shows both changes`() =
        runTest(mainDispatcherRule.dispatcher) {
            seedTwoNotes()
            val viewModel = createViewModel()

            viewModel.updateNote(Note(ayaId = 2, noteType = 1, noteText = "edited", noteRecorderPath = null))
            runCurrent()
            viewModel.deleteNote(1)
            runCurrent()

            val notes = viewModel.uiState.value.notes
            assertEquals(listOf(2), notes.map { it.ayaId })
            assertEquals("edited", notes.single().noteText)
        }

    @Test
    fun `a slower older reload does not overwrite the result of a newer reload`() =
        runTest(mainDispatcherRule.dispatcher) {
            seedTwoNotes()
            val viewModel = createViewModel()
            // The reload started by the update reads its snapshot immediately but returns late.
            val olderReloadMayReturn = CompletableDeferred<Unit>()
            interactor.onGetNotes = {
                if (interactor.getNotesCalls == 2) {
                    val snapshot = interactor.notes.toList()
                    olderReloadMayReturn.await()
                    snapshot
                } else {
                    null
                }
            }

            viewModel.updateNote(Note(ayaId = 2, noteType = 1, noteText = "edited", noteRecorderPath = null))
            runCurrent()
            viewModel.deleteNote(1)
            runCurrent()
            assertEquals(listOf(2), viewModel.uiState.value.notes.map { it.ayaId })

            olderReloadMayReturn.complete(Unit)
            runCurrent()

            // The older reload (whose stale snapshot still contains note 1) was cancelled when
            // the newer one started, so only note 2 remains.
            assertEquals(listOf(2), viewModel.uiState.value.notes.map { it.ayaId })
        }

    @Test
    fun `a superseded reload reports no error`() =
        runTest(mainDispatcherRule.dispatcher) {
            seedTwoNotes()
            val viewModel = createViewModel()
            val olderReloadMayReturn = CompletableDeferred<Unit>()
            interactor.onGetNotes = {
                if (interactor.getNotesCalls == 2) olderReloadMayReturn.await()
                null
            }

            viewModel.notesEvents.test {
                viewModel.updateNote(Note(ayaId = 2, noteType = 1, noteText = "edited", noteRecorderPath = null))
                runCurrent()
                viewModel.deleteNote(1)
                runCurrent()
                olderReloadMayReturn.complete(Unit)
                runCurrent()

                expectNoEvents()
            }
        }

    @Test
    fun `failed delete shows an error keeps the list and does not reload`() =
        runTest(mainDispatcherRule.dispatcher) {
            seedTwoNotes()
            val viewModel = createViewModel()
            interactor.onDelete = { throw IllegalStateException("db closed") }

            viewModel.notesEvents.test {
                viewModel.deleteNote(1)
                runCurrent()

                assertEquals(NotesEvent.ShowError(errorMessage), awaitItem())
                assertEquals(listOf(1, 2), viewModel.uiState.value.notes.map { it.ayaId })
                assertEquals(1, interactor.getNotesCalls)
            }
        }

    @Test
    fun `reload failing after a successful delete shows an error and keeps the previous list`() =
        runTest(mainDispatcherRule.dispatcher) {
            seedTwoNotes()
            val viewModel = createViewModel()
            interactor.onGetNotes = { throw IllegalStateException("db closed") }

            viewModel.notesEvents.test {
                viewModel.deleteNote(1)
                runCurrent()

                assertEquals(NotesEvent.ShowError(errorMessage), awaitItem())
                assertEquals(listOf(1), interactor.deletedAyaIds)
                assertFalse(viewModel.uiState.value.loading)
                assertEquals(listOf(1, 2), viewModel.uiState.value.notes.map { it.ayaId })
            }
        }

    @Test
    fun `the search and filter survive process death`() = runTest(mainDispatcherRule.dispatcher) {
        createViewModel().run {
            onSearchQueryChanged("query")
            onFilterTypeSelected(2)
        }

        val restored = createViewModel().uiState.value

        assertEquals("query" to 2, restored.searchQuery to restored.filterType)
    }

    // endregion

    private class FakeNotesInteractor : NotesInteractor {
        var notes = mutableListOf<DisplayedNote>()

        var getNotesCalls = 0
            private set
        val editedNotes = mutableListOf<Note>()
        val deletedAyaIds = mutableListOf<Int>()

        var onGetNotes: (suspend () -> List<DisplayedNote>?)? = null
        var onEdit: (suspend (Note) -> Unit)? = null
        var onDelete: (suspend (Int) -> Unit)? = null

        override suspend fun getNotes(): List<DisplayedNote> {
            getNotesCalls++
            return onGetNotes?.invoke() ?: notes.toList()
        }

        override suspend fun editNote(note: Note) {
            onEdit?.invoke(note)
            editedNotes += note
            notes.replaceAll { if (it.ayaId == note.ayaId) it.copy(noteText = note.noteText) else it }
        }

        override suspend fun deleteNote(ayaId: Int) {
            onDelete?.invoke(ayaId)
            deletedAyaIds += ayaId
            notes.removeAll { it.ayaId == ayaId }
        }
    }
}
