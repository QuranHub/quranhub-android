package app.quranhub.feature.mushaf.viewmodel

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import app.quranhub.R
import app.quranhub.core.data.local.entity.Note
import app.quranhub.feature.mushaf.model.DisplayedNote
import app.quranhub.feature.mushaf.viewmodel.NoteEditorViewModel.NoteAudio
import app.quranhub.feature.mushaf.viewmodel.NoteEditorViewModel.NoteEditor
import app.quranhub.feature.mushaf.viewmodel.NoteEditorViewModel.NoteEditorEvent
import app.quranhub.testutil.FakeRecordingPlayer
import app.quranhub.testutil.FakeVoiceRecorder
import app.quranhub.testutil.MainDispatcherRule
import app.quranhub.testutil.fakeApplication
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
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

    private val noMic = "mic unavailable"
    private val empty = "note is empty"
    private val application = fakeApplication(strings = mapOf(R.string.accept_perm to noMic, R.string.note_empty to empty))
    private val recorder = FakeVoiceRecorder()
    private val player = FakeRecordingPlayer()
    private val dir by lazy { File(folder.root, "Note_Recorder") }
    private val savedState = SavedStateHandle()
    private val viewModel by lazy { NoteEditorViewModel(application, savedState, { dir }, recorder, { player }) }

    /** A view model rebuilt from [savedState], as after process death. */
    private fun restoredViewModel() = NoteEditorViewModel(
        application,
        SavedStateHandle(savedState.keys().associateWith { savedState.get<Any>(it) }),
        { dir },
        FakeVoiceRecorder(),
        { player },
    )

    private fun recording(ayaId: Int) = File(dir, "$ayaId.3gp")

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
    fun `startRecording records the aya's note recording`() {
        viewModel.open(7, note = null)

        viewModel.startRecording()

        assertEquals(listOf(recording(7).path), recorder.startedPaths)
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

            assertEquals(NoteEditorEvent.ShowMessage(noMic), awaitItem())
        }
    }

    @Test
    fun `startRecording without a mic keeps the note without audio`() {
        recorder.available = false
        viewModel.open(7, note = null)

        viewModel.startRecording()

        assertEquals(NoteAudio.None, viewModel.state.value?.audio)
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

        assertEquals(recording(7).path, player.path)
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

        viewModel.events.test {
            viewModel.save()

            assertEquals(NoteEditorEvent.Saved(Note(7, 2, "text", ""), edited = false), awaitItem())
        }
    }

    @Test
    fun `saving a note without a recording deletes the aya's recording file`() {
        dir.mkdirs()
        recording(7).writeText("audio")
        viewModel.open(7, note = null)
        viewModel.onTextChange("text")

        viewModel.save()

        assertFalse(recording(7).exists())
    }

    @Test
    fun `saving a voice note saves its recording`() = runTest(mainDispatcherRule.dispatcher) {
        recordVoiceNote()

        viewModel.events.test {
            viewModel.save()

            assertEquals(NoteEditorEvent.Saved(Note(7, 0, "", recording(7).path), edited = false), awaitItem())
        }
    }

    @Test
    fun `saving during a recording finishes it`() {
        viewModel.open(7, note = null)
        viewModel.startRecording()

        viewModel.save()

        assertTrue(recorder.stopped)
    }

    @Test
    fun `saving an edited note reports the edit`() = runTest(mainDispatcherRule.dispatcher) {
        viewModel.open(7, Note(7, 1, "text", ""))

        viewModel.events.test {
            viewModel.save()

            assertEquals(NoteEditorEvent.Saved(Note(7, 1, "text", ""), edited = true), awaitItem())
        }
    }

    @Test
    fun `saving closes the editor`() {
        viewModel.open(7, note = null)
        viewModel.onTextChange("text")

        viewModel.save()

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
}
