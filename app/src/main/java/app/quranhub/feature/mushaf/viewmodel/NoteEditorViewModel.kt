package app.quranhub.feature.mushaf.viewmodel

import android.app.Application
import android.os.Environment
import android.os.Parcelable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import app.quranhub.R
import app.quranhub.core.data.Constants
import app.quranhub.core.data.local.entity.Note
import app.quranhub.feature.mushaf.model.DisplayedNote
import app.quranhub.feature.mushaf.util.AyaRecording
import app.quranhub.feature.mushaf.util.MediaVoiceRecorder
import app.quranhub.feature.mushaf.util.RecorderMediaHelper
import app.quranhub.feature.mushaf.util.RecordingPlayback
import app.quranhub.feature.mushaf.util.RecordingPlayer
import app.quranhub.feature.mushaf.util.VoiceRecorder
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.parcelize.Parcelize
import java.io.File

/** The add/edit note dialog: the note's type and text, and a voice recording attached to it. */
class NoteEditorViewModel @JvmOverloads constructor(
    application: Application,
    // Second so the (Application, SavedStateHandle) overload the default factory looks for exists.
    private val savedState: SavedStateHandle = SavedStateHandle(),
    notesDir: () -> File = {
        File(application.getExternalFilesDir(Environment.DIRECTORY_MUSIC), Constants.Directory.NOTE_VOICE_RECORDER)
    },
    recorder: VoiceRecorder = MediaVoiceRecorder(),
    newPlayer: () -> RecordingPlayer = ::RecorderMediaHelper,
) : AndroidViewModel(application) {

    enum class NoteAudio { None, Recording, Attached }

    @Parcelize
    data class NoteEditor(
        val ayaId: Int,
        /** Whether an existing note is edited, rather than a new one added. */
        val editing: Boolean,
        val type: Int = 0,
        val text: String = "",
        val audio: NoteAudio = NoteAudio.None,
    ) : Parcelable

    sealed interface NoteEditorEvent {
        /** Recording needs the microphone permission; grant it, then call [startRecording]. */
        data object RequestRecordPermission : NoteEditorEvent
        data class Saved(val note: Note, val edited: Boolean) : NoteEditorEvent
        data object Cancelled : NoteEditorEvent
        data class ShowMessage(val message: String) : NoteEditorEvent
    }

    private val context: Application = application
    private val recording = AyaRecording(recorder, viewModelScope, notesDir)
    val playback = RecordingPlayback(newPlayer)

    val state: StateFlow<NoteEditor?> = savedState.getStateFlow(KEY_EDITOR, null)

    val recordedSeconds: StateFlow<Int> = recording.seconds

    private val _events = Channel<NoteEditorEvent>(Channel.BUFFERED)
    val events: Flow<NoteEditorEvent> = _events.receiveAsFlow()

    init {
        // A recording does not survive process death; an attached one is reloaded.
        state.value?.let { restored ->
            if (restored.audio == NoteAudio.Recording) update { it.copy(audio = NoteAudio.None) }
            if (restored.audio == NoteAudio.Attached) playback.load(recording.file(restored.ayaId).path)
        }
    }

    /** Opens the editor on [ayaId]'s [note], or on a new note when it has none. */
    fun open(ayaId: Int, note: Note?) {
        release()
        val attached = !note?.noteRecorderPath.isNullOrEmpty()
        savedState[KEY_EDITOR] = NoteEditor(
            ayaId = ayaId,
            editing = note != null,
            type = note?.noteType ?: 0,
            text = note?.noteText.orEmpty(),
            audio = if (attached) NoteAudio.Attached else NoteAudio.None,
        )
        if (attached) playback.load(recording.file(ayaId).path)
    }

    fun open(note: DisplayedNote) =
        open(note.ayaId, Note(note.ayaId, note.noteType, note.noteText, note.noteRecorderPath))

    fun selectType(type: Int) = update { it.copy(type = type) }

    fun onTextChange(text: String) = update { it.copy(text = text) }

    /** The record button stops a running recording, or asks to start one. */
    fun onRecordClick() {
        val editor = state.value ?: return
        if (editor.audio == NoteAudio.Recording) stopRecording(editor.ayaId)
        else _events.trySend(NoteEditorEvent.RequestRecordPermission)
    }

    fun startRecording() {
        val editor = state.value ?: return
        if (!recording.start(editor.ayaId)) {
            _events.trySend(NoteEditorEvent.ShowMessage(context.getString(R.string.accept_perm)))
            return
        }
        update { it.copy(audio = NoteAudio.Recording) }
    }

    private fun stopRecording(ayaId: Int) {
        recording.stop()
        update { it.copy(audio = NoteAudio.Attached) }
        playback.load(recording.file(ayaId).path)
    }

    fun removeRecording() {
        playback.release()
        update { it.copy(audio = NoteAudio.None) }
    }

    /** Saves a note that has text or a recording; a note without a recording loses its file. */
    fun save() {
        val editor = state.value ?: return
        if (editor.text.isEmpty() && editor.audio == NoteAudio.None) {
            _events.trySend(NoteEditorEvent.ShowMessage(context.getString(R.string.note_empty)))
            return
        }
        if (editor.audio == NoteAudio.Recording) recording.stop()
        val file = recording.file(editor.ayaId)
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
        if (state.value == null) return
        release()
        _events.trySend(NoteEditorEvent.Cancelled)
    }

    override fun onCleared() {
        recording.release()
        playback.release()
        super.onCleared()
    }

    private fun release() {
        recording.release()
        playback.release()
        savedState[KEY_EDITOR] = null
    }

    private fun update(change: (NoteEditor) -> NoteEditor) {
        state.value?.let { savedState[KEY_EDITOR] = change(it) }
    }

    private companion object {
        const val KEY_EDITOR = "note_editor"
    }
}
