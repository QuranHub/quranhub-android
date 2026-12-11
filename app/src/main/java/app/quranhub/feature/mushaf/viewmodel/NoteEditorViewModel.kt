package app.quranhub.feature.mushaf.viewmodel

import android.app.Application
import android.os.Environment
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.quranhub.R
import app.quranhub.core.data.Constants
import app.quranhub.core.data.local.entity.Note
import app.quranhub.feature.mushaf.util.MediaVoiceRecorder
import app.quranhub.feature.mushaf.util.Playback
import app.quranhub.feature.mushaf.util.RecorderMediaHelper
import app.quranhub.feature.mushaf.util.RecordingPlayback
import app.quranhub.feature.mushaf.util.RecordingPlayer
import app.quranhub.feature.mushaf.util.VoiceRecorder
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

/** The add/edit note dialog: the note's type and text, and a voice recording attached to it. */
class NoteEditorViewModel @JvmOverloads constructor(
    application: Application,
    private val notesDir: () -> File = {
        File(application.getExternalFilesDir(Environment.DIRECTORY_MUSIC), Constants.Directory.NOTE_VOICE_RECORDER)
    },
    private val recorder: VoiceRecorder = MediaVoiceRecorder(),
    newPlayer: () -> RecordingPlayer = ::RecorderMediaHelper,
) : AndroidViewModel(application) {

    enum class NoteAudio { None, Recording, Attached }

    data class NoteEditor(
        val ayaId: Int,
        /** Whether an existing note is edited, rather than a new one added. */
        val editing: Boolean,
        val type: Int = 0,
        val text: String = "",
        val audio: NoteAudio = NoteAudio.None,
        val recordedSeconds: Int = 0,
    )

    sealed interface NoteEditorEvent {
        /** Recording needs the microphone permission; grant it, then call [startRecording]. */
        data object RequestRecordPermission : NoteEditorEvent
        data class Saved(val note: Note, val edited: Boolean) : NoteEditorEvent
        data object Cancelled : NoteEditorEvent
        data class ShowMessage(val message: String) : NoteEditorEvent
    }

    private val context: Application = application
    private val playback = RecordingPlayback(newPlayer)

    private val _state = MutableStateFlow<NoteEditor?>(null)
    val state: StateFlow<NoteEditor?> = _state.asStateFlow()

    val playbackState: StateFlow<Playback?> = playback.state

    private val _events = Channel<NoteEditorEvent>(Channel.BUFFERED)
    val events: Flow<NoteEditorEvent> = _events.receiveAsFlow()

    private var timer: Job? = null

    /** Opens the editor on [ayaId]'s [note], or on a new note when it has none. */
    fun open(ayaId: Int, note: Note?) {
        release()
        val attached = !note?.noteRecorderPath.isNullOrEmpty()
        _state.value = NoteEditor(
            ayaId = ayaId,
            editing = note != null,
            type = note?.noteType ?: 0,
            text = note?.noteText.orEmpty(),
            audio = if (attached) NoteAudio.Attached else NoteAudio.None,
        )
        if (attached) playback.load(recordingFile(ayaId).path)
    }

    fun selectType(type: Int) = update { it.copy(type = type) }

    fun onTextChange(text: String) = update { it.copy(text = text) }

    /** The record button stops a running recording, or asks to start one. */
    fun onRecordClick() {
        val editor = _state.value ?: return
        if (editor.audio == NoteAudio.Recording) stopRecording(editor.ayaId)
        else _events.trySend(NoteEditorEvent.RequestRecordPermission)
    }

    fun startRecording() {
        val editor = _state.value ?: return
        notesDir().mkdirs()
        if (!recorder.start(recordingFile(editor.ayaId).path)) {
            _events.trySend(NoteEditorEvent.ShowMessage(context.getString(R.string.accept_perm)))
            return
        }
        update { it.copy(audio = NoteAudio.Recording, recordedSeconds = 0) }
        timer = viewModelScope.launch {
            while (true) {
                delay(1000)
                update { it.copy(recordedSeconds = it.recordedSeconds + 1) }
            }
        }
    }

    private fun stopRecording(ayaId: Int) {
        timer?.cancel()
        recorder.stop()
        recorder.release()
        update { it.copy(audio = NoteAudio.Attached) }
        playback.load(recordingFile(ayaId).path)
    }

    fun removeRecording() {
        playback.release()
        update { it.copy(audio = NoteAudio.None) }
    }

    fun togglePlay() = playback.togglePlay()

    fun seekTo(position: Int) = playback.seekTo(position)

    /** Saves a note that has text or a recording; a note without a recording loses its file. */
    fun save() {
        val editor = _state.value ?: return
        if (editor.text.isEmpty() && editor.audio == NoteAudio.None) {
            _events.trySend(NoteEditorEvent.ShowMessage(context.getString(R.string.note_empty)))
            return
        }
        if (editor.audio == NoteAudio.Recording) recorder.stop()
        val file = recordingFile(editor.ayaId)
        val path = if (editor.audio == NoteAudio.None) {
            file.delete()
            ""
        } else {
            file.path
        }
        release()
        _events.trySend(NoteEditorEvent.Saved(Note(editor.ayaId, editor.type, editor.text, path), editor.editing))
    }

    fun cancel() {
        if (_state.value == null) return
        release()
        _events.trySend(NoteEditorEvent.Cancelled)
    }

    override fun onCleared() {
        release()
        super.onCleared()
    }

    private fun release() {
        timer?.cancel()
        recorder.release()
        playback.release()
        _state.value = null
    }

    private fun update(change: (NoteEditor) -> NoteEditor) {
        _state.update { it?.let(change) }
    }

    private fun recordingFile(ayaId: Int) = File(notesDir(), "$ayaId.3gp")
}
