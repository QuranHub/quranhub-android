package app.quranhub.feature.mushaf.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import app.cash.turbine.test
import app.quranhub.R
import app.quranhub.core.data.local.entity.Note
import app.quranhub.feature.mushaf.interactor.NotesInteractor
import app.quranhub.feature.mushaf.model.DisplayedNote
import app.quranhub.feature.mushaf.viewmodel.NoteEditorViewModel.NoteAudio
import app.quranhub.feature.mushaf.viewmodel.NoteEditorViewModel.NoteEditor
import app.quranhub.feature.mushaf.viewmodel.NoteEditorViewModel.NoteEditorEvent
import app.quranhub.testutil.FakeRecordingPlayer
import app.quranhub.testutil.FakeVoiceRecorder
import app.quranhub.testutil.MainDispatcherRule
import app.quranhub.testutil.fakeApplication
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class NoteEditorViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(StandardTestDispatcher())

    @get:Rule
    val folder = TemporaryFolder()

    private val recordingFailed = "recording failed"
    private val empty = "note is empty"
    private val notSaved = "note not saved"
    private val application = fakeApplication(
        strings = mapOf(
            R.string.recording_failed to recordingFailed,
            R.string.note_empty to empty,
            R.string.note_not_saved to notSaved,
        )
    )
    private val recorder = FakeVoiceRecorder()
    private val player = FakeRecordingPlayer()
    private val dir by lazy { File(folder.root, "Note_Recorder") }
    private val savedState = SavedStateHandle()
    private val notes = FakeNotesInteractor()
    private val viewModel by lazy { NoteEditorViewModel(application, savedState, { dir }, recorder, { player }, notes) }

    /** A view model rebuilt from [savedState], as after process death. */
    private fun restoredViewModel() = NoteEditorViewModel(
        application,
        SavedStateHandle(savedState.keys().associateWith { savedState.get<Any>(it) }),
        { dir },
        FakeVoiceRecorder(),
        { player },
        notes,
    )

    private val draft by lazy { File(dir, "draft.3gp") }

    private fun recording(ayaId: Int) = File(dir, "$ayaId.3gp")

    /** Opens the note on aya 7, which has the recording "old audio". */
    private fun openVoiceNote() {
        dir.mkdirs()
        recording(7).writeText("old audio")
        viewModel.open(7, Note(7, 0, "", recording(7).path))
    }

    /** Replaces the recording of the open note with "new audio". */
    private fun recordAgain() {
        viewModel.removeRecording()
        viewModel.startRecording()
        viewModel.onRecordClick()
    }

    /** Opens a new note on aya 7 and records a voice note for it. */
    private fun recordVoiceNote() {
        viewModel.open(7, note = null)
        viewModel.startRecording()
        viewModel.onRecordClick()
    }

    @Test
    fun `nothing is edited at first`() {
        assertNull(viewModel.state.value)
    }

    @Test
    fun `opening without a note adds a new one`() {
        viewModel.open(7, note = null)

        assertEquals(NoteEditor(ayaId = 7, editing = false), viewModel.state.value)
    }

    @Test
    fun `opening a note edits its type and text`() {
        viewModel.open(7, Note(7, 2, "text", ""))

        assertEquals(NoteEditor(ayaId = 7, editing = true, type = 2, text = "text"), viewModel.state.value)
    }

    @Test
    fun `opening a note with a recording attaches it`() {
        viewModel.open(7, Note(7, 0, null, "voice.3gp"))

        assertEquals(NoteAudio.Attached, viewModel.state.value?.audio)
    }

    @Test
    fun `opening a note with a recording loads the aya's note recording`() {
        viewModel.open(7, Note(7, 0, null, "voice.3gp"))

        assertEquals(recording(7).path, player.path)
    }

    @Test
    fun `selectType changes the note type`() {
        viewModel.open(7, note = null)

        viewModel.selectType(1)

        assertEquals(1, viewModel.state.value?.type)
    }

    @Test
    fun `onTextChange changes the note text`() {
        viewModel.open(7, note = null)

        viewModel.onTextChange("text")

        assertEquals("text", viewModel.state.value?.text)
    }

    @Test
    fun `the record button asks for the microphone first`() = runTest(mainDispatcherRule.dispatcher) {
        viewModel.open(7, note = null)

        viewModel.events.test {
            viewModel.onRecordClick()

            assertEquals(NoteEditorEvent.RequestRecordPermission, awaitItem())
        }
    }

    @Test
    fun `startRecording records a draft`() {
        viewModel.open(7, note = null)

        viewModel.startRecording()

        assertEquals(true to false, draft.exists() to recording(7).exists())
    }

    @Test
    fun `startRecording shows the recording`() {
        viewModel.open(7, note = null)

        viewModel.startRecording()

        assertEquals(NoteAudio.Recording, viewModel.state.value?.audio)
    }

    @Test
    // Not runTest: draining the scheduler at its end would spin on the endless ticker.
    fun `the recording counts its seconds`() {
        viewModel.open(7, note = null)
        viewModel.startRecording()

        mainDispatcherRule.dispatcher.scheduler.advanceTimeBy(2001)

        assertEquals(2, viewModel.recordedSeconds.value)
    }

    @Test
    fun `startRecording without a mic says so`() = runTest(mainDispatcherRule.dispatcher) {
        recorder.available = false
        viewModel.open(7, note = null)

        viewModel.events.test {
            viewModel.startRecording()

            assertEquals(NoteEditorEvent.ShowMessage(recordingFailed), awaitItem())
        }
    }

    @Test
    fun `startRecording without a mic keeps the note without audio`() {
        recorder.available = false
        viewModel.open(7, note = null)

        viewModel.startRecording()

        assertEquals(NoteAudio.None to false, viewModel.state.value?.audio to draft.exists())
    }

    @Test
    fun `the record button during a recording stops it`() {
        recordVoiceNote()

        assertTrue(recorder.stopped)
    }

    @Test
    fun `a stopped recording is attached`() {
        recordVoiceNote()

        assertEquals(NoteAudio.Attached, viewModel.state.value?.audio)
    }

    @Test
    fun `a stopped recording can be played`() {
        recordVoiceNote()

        assertEquals(draft.path, player.path)
    }

    @Test
    fun `stopping with nothing recorded says so`() = runTest(mainDispatcherRule.dispatcher) {
        recorder.recorded = false
        viewModel.open(7, note = null)
        viewModel.startRecording()

        viewModel.events.test {
            viewModel.onRecordClick()

            assertEquals(NoteEditorEvent.ShowMessage(recordingFailed), awaitItem())
        }
    }

    @Test
    fun `stopping with nothing recorded attaches no recording`() {
        recorder.recorded = false

        recordVoiceNote()

        assertEquals(NoteAudio.None to false, viewModel.state.value?.audio to draft.exists())
    }

    @Test
    fun `removeRecording detaches the recording`() {
        recordVoiceNote()

        viewModel.removeRecording()

        assertEquals(NoteAudio.None, viewModel.state.value?.audio)
    }

    @Test
    fun `saving an empty note says so`() = runTest(mainDispatcherRule.dispatcher) {
        viewModel.open(7, note = null)

        viewModel.events.test {
            viewModel.save()

            assertEquals(NoteEditorEvent.ShowMessage(empty), awaitItem())
        }
    }

    @Test
    fun `saving an empty note keeps the editor open`() {
        viewModel.open(7, note = null)

        viewModel.save()

        assertEquals(NoteEditor(ayaId = 7, editing = false), viewModel.state.value)
    }

    @Test
    fun `saving a text note saves it without a recording`() = runTest(mainDispatcherRule.dispatcher) {
        viewModel.open(7, note = null)
        viewModel.selectType(2)
        viewModel.onTextChange("text")

        viewModel.save()
        runCurrent()

        assertEquals(listOf(Note(7, 2, "text", "")), notes.saved)
    }

    @Test
    fun `saving a note without its recording deletes the file`() = runTest(mainDispatcherRule.dispatcher) {
        openVoiceNote()
        viewModel.removeRecording()
        viewModel.onTextChange("text")

        viewModel.save()
        runCurrent()

        assertFalse(recording(7).exists())
    }

    @Test
    fun `saving a voice note saves its recording`() = runTest(mainDispatcherRule.dispatcher) {
        recordVoiceNote()

        viewModel.save()
        runCurrent()

        assertEquals(listOf(Note(7, 0, "", recording(7).path)), notes.saved)
    }

    @Test
    fun `saving a new recording replaces the old one`() = runTest(mainDispatcherRule.dispatcher) {
        openVoiceNote()
        recordAgain()

        viewModel.save()
        runCurrent()

        assertEquals("new audio" to false, recording(7).readText() to draft.exists())
    }

    @Test
    fun `cancelling a new recording keeps the old one`() {
        openVoiceNote()
        recordAgain()

        viewModel.cancel()

        assertEquals("old audio" to false, recording(7).readText() to draft.exists())
    }

    @Test
    fun `saving during a recording saves it`() = runTest(mainDispatcherRule.dispatcher) {
        viewModel.open(7, note = null)
        viewModel.startRecording()

        viewModel.save()
        runCurrent()

        assertEquals(true to "new audio", recorder.stopped to recording(7).readText())
    }

    @Test
    fun `saving during a recording that failed keeps the editor open`() = runTest(mainDispatcherRule.dispatcher) {
        recorder.recorded = false
        viewModel.open(7, note = null)
        viewModel.onTextChange("text")
        viewModel.startRecording()

        viewModel.save()
        runCurrent()

        assertEquals(NoteEditor(ayaId = 7, editing = false, text = "text"), viewModel.state.value)
    }

    @Test
    fun `saving a new note reports it once it is saved`() = runTest(mainDispatcherRule.dispatcher) {
        val saved = CompletableDeferred<Unit>()
        notes.onSave = { saved.await() }
        viewModel.open(7, note = null)
        viewModel.onTextChange("text")

        viewModel.events.test {
            viewModel.save()
            runCurrent()
            expectNoEvents()
            saved.complete(Unit)

            assertEquals(NoteEditorEvent.Saved(edited = false), awaitItem())
        }
    }

    @Test
    fun `saving an edited note reports the edit`() = runTest(mainDispatcherRule.dispatcher) {
        viewModel.open(7, Note(7, 1, "text", ""))

        viewModel.events.test {
            viewModel.save()

            assertEquals(NoteEditorEvent.Saved(edited = true), awaitItem())
        }
    }

    @Test
    fun `saving twice saves the note once`() = runTest(mainDispatcherRule.dispatcher) {
        viewModel.open(7, note = null)
        viewModel.onTextChange("text")

        viewModel.save()
        viewModel.save()
        runCurrent()

        assertEquals(1, notes.saved.size)
    }

    @Test
    fun `cancel waits for a running save`() = runTest(mainDispatcherRule.dispatcher) {
        viewModel.open(7, note = null)
        viewModel.onTextChange("text")

        viewModel.events.test {
            viewModel.save()
            viewModel.cancel()

            assertEquals(NoteEditorEvent.Saved(edited = false), awaitItem())
        }
    }

    @Test
    fun `a recording can't be removed during a save`() = runTest(mainDispatcherRule.dispatcher) {
        recordVoiceNote()

        viewModel.save()
        viewModel.removeRecording()
        runCurrent()

        assertEquals("new audio", recording(7).readText())
    }

    @Test
    fun `leaving the screen during a save still saves the note`() = runTest(mainDispatcherRule.dispatcher) {
        val inserted = CompletableDeferred<Unit>()
        notes.onSave = { inserted.await() }
        recordVoiceNote()
        viewModel.save()
        runCurrent()

        viewModel.viewModelScope.cancel()
        inserted.complete(Unit)
        runCurrent()

        assertEquals(1 to true, notes.saved.size to recording(7).exists())
    }

    @Test
    fun `a failed save says so`() = runTest(mainDispatcherRule.dispatcher) {
        notes.onSave = { throw IllegalStateException("db closed") }
        viewModel.open(7, note = null)
        viewModel.onTextChange("text")

        viewModel.events.test {
            viewModel.save()

            assertEquals(NoteEditorEvent.ShowMessage(notSaved), awaitItem())
        }
    }

    @Test
    fun `a failed save keeps the editor open`() = runTest(mainDispatcherRule.dispatcher) {
        notes.onSave = { throw IllegalStateException("db closed") }
        viewModel.open(7, note = null)
        viewModel.onTextChange("text")

        viewModel.save()
        runCurrent()

        assertEquals(NoteEditor(ayaId = 7, editing = false, text = "text"), viewModel.state.value)
    }

    @Test
    fun `cancelling after a failed save keeps the old recording`() = runTest(mainDispatcherRule.dispatcher) {
        notes.onSave = { throw IllegalStateException("disk full") }
        openVoiceNote()
        recordAgain()
        viewModel.save()
        runCurrent()

        viewModel.cancel()

        assertEquals("old audio" to false, recording(7).readText() to draft.exists())
    }

    @Test
    fun `a recording that can't be moved keeps the editor open with it`() = runTest(mainDispatcherRule.dispatcher) {
        recordVoiceNote()
        File(recording(7), "in the way").mkdirs()

        viewModel.save()
        runCurrent()

        assertEquals(NoteAudio.Attached to "new audio", viewModel.state.value?.audio to draft.readText())
    }

    @Test
    fun `saving closes the editor`() = runTest(mainDispatcherRule.dispatcher) {
        viewModel.open(7, note = null)
        viewModel.onTextChange("text")

        viewModel.save()
        runCurrent()

        assertNull(viewModel.state.value)
    }

    @Test
    fun `cancel reports the cancellation`() = runTest(mainDispatcherRule.dispatcher) {
        viewModel.open(7, note = null)

        viewModel.events.test {
            viewModel.cancel()

            assertEquals(NoteEditorEvent.Cancelled, awaitItem())
        }
    }

    @Test
    fun `cancel releases the recorder and player`() {
        recordVoiceNote()

        viewModel.cancel()

        assertTrue(recorder.released && player.released)
    }

    @Test
    fun `opening a listed note edits it`() {
        viewModel.open(DisplayedNote(7, 1, "text", "", sura = 1, suraAya = 7, pureText = null, text = null, page = 1))

        assertEquals(NoteEditor(ayaId = 7, editing = true, type = 1, text = "text"), viewModel.state.value)
    }

    @Test
    fun `an open note and its draft survive process death`() {
        viewModel.open(7, note = null)
        viewModel.onTextChange("draft")

        assertEquals(NoteEditor(ayaId = 7, editing = false, text = "draft"), restoredViewModel().state.value)
    }

    @Test
    fun `a recording cut off by process death is dropped`() {
        viewModel.open(7, note = null)
        viewModel.startRecording()

        assertEquals(NoteAudio.None, restoredViewModel().state.value?.audio)
    }

    @Test
    fun `a new recording not yet saved reloads after process death`() {
        openVoiceNote()
        recordAgain()
        player.path = null

        restoredViewModel()

        assertEquals(draft.path, player.path)
    }

    @Test
    fun `an attached recording reloads after process death`() {
        viewModel.open(7, Note(7, 0, null, "voice.3gp"))
        player.path = null

        restoredViewModel()

        assertEquals(recording(7).path, player.path)
    }

    @Test
    fun `a closed editor stays closed after process death`() {
        viewModel.open(7, note = null)
        viewModel.cancel()

        assertNull(restoredViewModel().state.value)
    }

    private class FakeNotesInteractor : NotesInteractor {
        val saved = mutableListOf<Note>()
        var onSave: suspend () -> Unit = {}

        override suspend fun getNotes(): List<DisplayedNote> = error("The editor lists no notes")

        override suspend fun saveNote(note: Note) {
            onSave()
            saved += note
        }

        override suspend fun deleteNote(ayaId: Int) = error("The editor deletes no notes")
    }
}
