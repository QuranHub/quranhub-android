package app.quranhub.feature.mushaf.viewmodel

import app.cash.turbine.test
import app.quranhub.R
import app.quranhub.feature.mushaf.viewmodel.VoiceRecorderViewModel.RecorderDialog
import app.quranhub.feature.mushaf.viewmodel.VoiceRecorderViewModel.RecorderEvent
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
class VoiceRecorderViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(StandardTestDispatcher())

    @get:Rule
    val folder = TemporaryFolder()

    private val recordingFailed = "recording failed"
    private val missing = "file missing"
    private val application = fakeApplication(
        strings = mapOf(R.string.recording_failed to recordingFailed, R.string.file_not_exist to missing)
    )
    private val recorder = FakeVoiceRecorder()
    private val player = FakeRecordingPlayer()
    private val dir by lazy { File(folder.root, "Aya_Recorder/1") }
    private val viewModel by lazy { VoiceRecorderViewModel(application, { dir }, recorder, { player }) }

    private val draft by lazy { File(dir, "draft.3gp") }

    private fun recording(ayaId: Int) = File(dir, "$ayaId.3gp")

    private fun record(ayaId: Int) {
        viewModel.requestRecording(ayaId)
        viewModel.onRecordPermissionGranted()
    }

    private fun saveRecording(ayaId: Int) {
        dir.mkdirs()
        recording(ayaId).writeText("audio")
    }

    @Test
    fun `requestRecording asks for the microphone first`() = runTest(mainDispatcherRule.dispatcher) {
        viewModel.events.test {
            viewModel.requestRecording(7)

            assertEquals(RecorderEvent.RequestRecordPermission, awaitItem())
        }
    }

    @Test
    fun `requestRecording waits for the permission before recording`() {
        viewModel.requestRecording(7)

        assertFalse(draft.exists())
    }

    @Test
    fun `recording records a draft into the recitation's folder`() {
        record(7)

        assertTrue(draft.exists())
    }

    @Test
    fun `recording opens the recorder`() {
        record(7)

        assertEquals(RecorderDialog.Recording(7), viewModel.state.value)
    }

    @Test
    // Not runTest: draining the scheduler at its end would spin on the endless ticker.
    fun `the recorder counts the seconds recorded`() {
        record(7)

        mainDispatcherRule.dispatcher.scheduler.advanceTimeBy(3001)

        assertEquals(3, viewModel.recordedSeconds.value)
    }

    @Test
    fun `recording without a mic says so`() = runTest(mainDispatcherRule.dispatcher) {
        recorder.available = false

        viewModel.events.test {
            record(7)

            skipItems(1)
            assertEquals(RecorderEvent.ShowMessage(recordingFailed), awaitItem())
        }
    }

    @Test
    fun `recording without a mic leaves the recorder closed`() = runTest(mainDispatcherRule.dispatcher) {
        recorder.available = false

        record(7)

        assertNull(viewModel.state.value)
    }

    @Test
    fun `stopRecording finishes the file`() = runTest(mainDispatcherRule.dispatcher) {
        record(7)

        viewModel.stopRecording()

        assertTrue(recorder.stopped)
    }

    @Test
    fun `stopRecording saves the recording`() = runTest(mainDispatcherRule.dispatcher) {
        record(7)

        viewModel.events.test {
            skipItems(1)
            viewModel.stopRecording()

            assertEquals(RecorderEvent.RecordingSaved(7, recording(7).path), awaitItem())
        }
    }

    @Test
    fun `stopRecording makes the draft the aya's recording`() {
        record(7)

        viewModel.stopRecording()

        assertEquals("new audio" to false, recording(7).readText() to draft.exists())
    }

    @Test
    fun `stopRecording with nothing recorded says so`() = runTest(mainDispatcherRule.dispatcher) {
        recorder.recorded = false
        record(7)

        viewModel.events.test {
            skipItems(1)
            viewModel.stopRecording()

            assertEquals(RecorderEvent.ShowMessage(recordingFailed), awaitItem())
        }
    }

    @Test
    fun `stopRecording with nothing recorded saves no file`() {
        recorder.recorded = false
        record(7)

        viewModel.stopRecording()

        assertEquals(false to false, recording(7).exists() to draft.exists())
    }

    @Test
    fun `closing while recording deletes the draft`() {
        record(7)

        viewModel.close()

        assertFalse(draft.exists())
    }

    @Test
    fun `stopRecording closes the recorder`() = runTest(mainDispatcherRule.dispatcher) {
        record(7)

        viewModel.stopRecording()

        assertNull(viewModel.state.value)
    }

    @Test
    fun `closing while recording releases the recorder without saving`() = runTest(mainDispatcherRule.dispatcher) {
        record(7)

        viewModel.events.test {
            skipItems(1)
            viewModel.close()

            assertTrue(recorder.released)
            expectNoEvents()
        }
    }

    @Test
    fun `openPlayer plays the aya's recording`() = runTest(mainDispatcherRule.dispatcher) {
        saveRecording(7)

        viewModel.openPlayer(7)

        assertEquals(recording(7).path, player.path)
    }

    @Test
    fun `openPlayer opens the player`() = runTest(mainDispatcherRule.dispatcher) {
        saveRecording(7)

        viewModel.openPlayer(7)

        assertEquals(RecorderDialog.Player(7), viewModel.state.value)
    }

    @Test
    fun `openPlayer on a missing file removes the recording`() = runTest(mainDispatcherRule.dispatcher) {
        viewModel.events.test {
            viewModel.openPlayer(7)

            assertEquals(RecorderEvent.RecordingRemoved(7), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `openPlayer on a missing file says so`() = runTest(mainDispatcherRule.dispatcher) {
        viewModel.events.test {
            viewModel.openPlayer(7)

            skipItems(1)
            assertEquals(RecorderEvent.ShowMessage(missing), awaitItem())
        }
    }

    @Test
    fun `openPlayer on a missing file leaves the player closed`() = runTest(mainDispatcherRule.dispatcher) {
        viewModel.openPlayer(7)

        assertNull(viewModel.state.value)
    }

    @Test
    fun `deleteRecording removes the played recording`() = runTest(mainDispatcherRule.dispatcher) {
        saveRecording(7)
        viewModel.openPlayer(7)

        viewModel.events.test {
            viewModel.deleteRecording()

            assertEquals(RecorderEvent.RecordingRemoved(7), awaitItem())
        }
    }

    @Test
    fun `deleteRecording closes the player`() = runTest(mainDispatcherRule.dispatcher) {
        saveRecording(7)
        viewModel.openPlayer(7)

        viewModel.deleteRecording()

        assertNull(viewModel.state.value)
    }

    @Test
    fun `closing the player releases it`() = runTest(mainDispatcherRule.dispatcher) {
        saveRecording(7)
        viewModel.openPlayer(7)

        viewModel.close()

        assertTrue(player.released)
    }
}
