package app.quranhub.feature.mushaf.reader

import android.app.Application
import android.os.Environment
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.quranhub.R
import app.quranhub.core.data.Constants
import app.quranhub.core.data.local.prefs.AppPreferencesManager.getRecitationSetting
import app.quranhub.feature.mushaf.recording.AyaRecording
import app.quranhub.feature.mushaf.recording.MediaRecordingPlayer
import app.quranhub.feature.mushaf.recording.MediaVoiceRecorder
import app.quranhub.feature.mushaf.recording.RecordingPlayback
import app.quranhub.feature.mushaf.recording.RecordingPlayer
import app.quranhub.feature.mushaf.recording.VoiceRecorder
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import java.io.File

/** Opens an aya's recording, or asks to record one. */
interface RecordingPrompt {
    fun openPlayer(ayaId: Int)

    fun requestRecording(ayaId: Int)
}

/** The reader's own recitation of an aya: recording it, and playing or deleting the recording. */
class VoiceRecorderViewModel @JvmOverloads constructor(
    application: Application,
    /** The current recitation's aya recordings folder. */
    recordingsDir: () -> File = {
        File(
            application.getExternalFilesDir(Environment.DIRECTORY_MUSIC),
            Constants.Directory.AYA_VOICE_RECORDER + File.separator + getRecitationSetting(application),
        )
    },
    recorder: VoiceRecorder = MediaVoiceRecorder(application),
    newPlayer: () -> RecordingPlayer = ::MediaRecordingPlayer,
) : AndroidViewModel(application), RecordingPrompt {

    sealed interface RecorderDialog {
        val ayaId: Int

        data class Recording(override val ayaId: Int) : RecorderDialog
        data class Player(override val ayaId: Int) : RecorderDialog
    }

    sealed interface RecorderEvent {
        /** Recording needs the microphone permission; grant it, then call [onRecordPermissionGranted]. */
        data object RequestRecordPermission : RecorderEvent
        data class RecordingSaved(val ayaId: Int, val path: String) : RecorderEvent
        data class RecordingRemoved(val ayaId: Int) : RecorderEvent
        data class ShowMessage(val message: String) : RecorderEvent
    }

    private val context: Application = application
    private val recording = AyaRecording(recorder, viewModelScope, recordingsDir)
    val playback = RecordingPlayback(viewModelScope, newPlayer)

    private val _state = MutableStateFlow<RecorderDialog?>(null)
    val state: StateFlow<RecorderDialog?> = _state.asStateFlow()

    val recordedSeconds: StateFlow<Int> = recording.seconds

    private val _events = Channel<RecorderEvent>(Channel.BUFFERED)
    val events: Flow<RecorderEvent> = _events.receiveAsFlow()

    private var pendingAyaId: Int? = null

    /** Asks for the microphone, then records [ayaId]. */
    override fun requestRecording(ayaId: Int) {
        pendingAyaId = ayaId
        _events.trySend(RecorderEvent.RequestRecordPermission)
    }

    fun onRecordPermissionGranted() {
        val ayaId = pendingAyaId ?: return
        pendingAyaId = null
        if (!recording.start()) {
            _events.trySend(RecorderEvent.ShowMessage(context.getString(R.string.recording_failed)))
            return
        }
        _state.value = RecorderDialog.Recording(ayaId)
    }

    fun stopRecording() {
        val current = _state.value as? RecorderDialog.Recording ?: return
        val saved = recording.stop() && recording.save(current.ayaId)
        close()
        _events.trySend(
            if (saved) RecorderEvent.RecordingSaved(current.ayaId, recording.file(current.ayaId).path)
            else RecorderEvent.ShowMessage(context.getString(R.string.recording_failed))
        )
    }

    /** Opens the player on [ayaId]'s recording; a missing file drops the recording. */
    override fun openPlayer(ayaId: Int) {
        val file = recording.file(ayaId)
        if (!file.exists()) {
            _events.trySend(RecorderEvent.RecordingRemoved(ayaId))
            _events.trySend(RecorderEvent.ShowMessage(context.getString(R.string.file_not_exist)))
            return
        }
        playback.load(file.path)
        _state.value = RecorderDialog.Player(ayaId)
    }

    fun deleteRecording() {
        val player = _state.value as? RecorderDialog.Player ?: return
        close()
        _events.trySend(RecorderEvent.RecordingRemoved(player.ayaId))
    }

    /** Closes the recorder or player, discarding an unfinished recording. */
    fun close() {
        recording.discard()
        playback.release()
        _state.value = null
    }

    override fun onCleared() {
        close()
    }
}
