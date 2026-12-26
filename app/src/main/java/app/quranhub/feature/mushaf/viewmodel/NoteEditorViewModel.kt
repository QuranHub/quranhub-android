package app.quranhub.feature.mushaf.viewmodel

import android.app.Application
import android.os.Environment
import android.os.Parcelable
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import app.quranhub.R
import app.quranhub.core.data.Constants
import app.quranhub.core.data.local.entity.Note
import app.quranhub.feature.mushaf.interactor.NotesInteractor
import app.quranhub.feature.mushaf.interactor.NotesInteractorImp
import app.quranhub.feature.mushaf.model.DisplayedNote
import app.quranhub.feature.mushaf.util.AyaRecording
import app.quranhub.feature.mushaf.util.MediaRecordingPlayer
import app.quranhub.feature.mushaf.util.MediaVoiceRecorder
import app.quranhub.feature.mushaf.util.RecordingPlayback
import app.quranhub.feature.mushaf.util.RecordingPlayer
import app.quranhub.feature.mushaf.util.VoiceRecorder
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.parcelize.Parcelize
import timber.log.Timber
import java.io.File
import java.io.IOException

/** The add/edit note dialog: the note's type and text, and a voice recording attached to it. */
class NoteEditorViewModel @JvmOverloads constructor(
    application: Application,
    private val savedState: SavedStateHandle,
    notesDir: () -> File = {
        File(application.getExternalFilesDir(Environment.DIRECTORY_MUSIC), Constants.Directory.NOTE_VOICE_RECORDER)
    },
    recorder: VoiceRecorder = MediaVoiceRecorder(application),
    newPlayer: () -> RecordingPlayer = ::MediaRecordingPlayer,
    private val interactor: NotesInteractor = NotesInteractorImp(application),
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
        data class Saved(val edited: Boolean) : NoteEditorEvent
        data object Cancelled : NoteEditorEvent
        data class ShowMessage(val message: String) : NoteEditorEvent
    }

    private val context: Application = application
    private val recording = AyaRecording(recorder, viewModelScope, notesDir)
    val playback = RecordingPlayback(viewModelScope, newPlayer)

    val state: StateFlow<NoteEditor?> = savedState.getStateFlow(KEY_EDITOR, null)

    val recordedSeconds: StateFlow<Int> = recording.seconds

    private val _events = Channel<NoteEditorEvent>(Channel.BUFFERED)
    val events: Flow<NoteEditorEvent> = _events.receiveAsFlow()

    private var saving: Job? = null

    init {
        // A recording does not survive process death; an attached one is reloaded.
        state.value?.let { restored ->
            if (restored.audio == NoteAudio.Recording) removeRecording()
            if (restored.audio == NoteAudio.Attached) playback.load(recording.latest(restored.ayaId).path)
        }
    }

    /** Opens the editor on [ayaId]'s [note], or on a new note when it has none. */
    fun open(ayaId: Int, note: Note?) {
        close()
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
        if (editor.audio == NoteAudio.Recording) stopRecording()
        else _events.trySend(NoteEditorEvent.RequestRecordPermission)
    }

    fun startRecording() {
        if (state.value == null) return
        if (!recording.start()) {
            showMessage(R.string.recording_failed)
            return
        }
        update { it.copy(audio = NoteAudio.Recording) }
    }

    /** Attaches the running recording; false when nothing was recorded. */
    private fun stopRecording(): Boolean {
        val editor = state.value ?: return false
        val recorded = recording.stop()
        update { it.copy(audio = if (recorded) NoteAudio.Attached else NoteAudio.None) }
        if (recorded) playback.load(recording.latest(editor.ayaId).path)
        else showMessage(R.string.recording_failed)
        return recorded
    }

    fun removeRecording() {
        if (saving?.isActive == true) return
        playback.release()
        recording.discard()
        update { it.copy(audio = NoteAudio.None) }
    }

    /** Saves a note that has text or a recording; a note without a recording loses its file. */
    fun save() {
        if (saving?.isActive == true) return
        if (state.value?.audio == NoteAudio.Recording && !stopRecording()) return
        val editor = state.value ?: return
        if (editor.text.isEmpty() && editor.audio == NoteAudio.None) {
            showMessage(R.string.note_empty)
            return
        }
        saving = viewModelScope.launch {
            try {
                // Leaving the screen must not save the note without its recording.
                withContext(NonCancellable) { save(editor) }
            } catch (e: Exception) {
                Timber.e(e, "Failed to save the note")
                showMessage(R.string.note_not_saved)
                return@launch
            }
            close()
            _events.trySend(NoteEditorEvent.Saved(editor.editing))
        }
    }

    private suspend fun save(editor: NoteEditor) {
        val file = recording.file(editor.ayaId)
        if (editor.audio == NoteAudio.Attached) {
            // The note first: if it can't be saved, the old recording must stay.
            interactor.saveNote(Note(editor.ayaId, editor.type, editor.text, file.path))
            if (!recording.save(editor.ayaId)) throw IOException("Can't move the recording to $file")
        } else {
            interactor.saveNote(Note(editor.ayaId, editor.type, editor.text, ""))
            file.delete()
        }
    }

    fun cancel() {
        if (state.value == null || saving?.isActive == true) return
        close()
        _events.trySend(NoteEditorEvent.Cancelled)
    }

    override fun onCleared() {
        recording.release()
        playback.release()
    }

    private fun close() {
        recording.discard()
        playback.release()
        savedState[KEY_EDITOR] = null
    }

    private fun showMessage(@StringRes message: Int) {
        _events.trySend(NoteEditorEvent.ShowMessage(context.getString(message)))
    }

    private fun update(change: (NoteEditor) -> NoteEditor) {
        state.value?.let { savedState[KEY_EDITOR] = change(it) }
    }

    private companion object {
        const val KEY_EDITOR = "note_editor"
    }
}
