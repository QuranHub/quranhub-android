package app.quranhub.feature.mushaf.viewmodel

import android.app.Application
import android.os.Environment
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.quranhub.R
import app.quranhub.core.data.Constants
import app.quranhub.core.data.local.prefs.AppPreferencesManager.getRecitationSetting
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

/** The reader's own recitation of an aya: recording it, and playing or deleting the recording. */
class VoiceRecorderViewModel @JvmOverloads constructor(
    application: Application,
    /** The current recitation's aya recordings folder. */
    private val recordingsDir: () -> File = {
        File(
            application.getExternalFilesDir(Environment.DIRECTORY_MUSIC),
            Constants.Directory.AYA_VOICE_RECORDER + File.separator + getRecitationSetting(application),
        )
    },
    private val recorder: VoiceRecorder = MediaVoiceRecorder(),
    newPlayer: () -> RecordingPlayer = ::RecorderMediaHelper,
) : AndroidViewModel(application) {

    sealed interface AyaRecorder {
        val ayaId: Int

        data class Recording(override val ayaId: Int, val seconds: Int = 0) : AyaRecorder
        data class Player(override val ayaId: Int) : AyaRecorder
    }

    sealed interface RecorderEvent {
        data class RecordingSaved(val ayaId: Int, val path: String) : RecorderEvent
        data class RecordingRemoved(val ayaId: Int) : RecorderEvent
        data class ShowMessage(val message: String) : RecorderEvent
    }

    private val context: Application = application
    private val playback = RecordingPlayback(newPlayer)

    private val _state = MutableStateFlow<AyaRecorder?>(null)
    val state: StateFlow<AyaRecorder?> = _state.asStateFlow()

    val playbackState: StateFlow<Playback?> = playback.state

    private val _events = Channel<RecorderEvent>(Channel.BUFFERED)
    val events: Flow<RecorderEvent> = _events.receiveAsFlow()

    private var timer: Job? = null

    fun startRecording(ayaId: Int) {
        val dir = recordingsDir()
        dir.mkdirs()
        if (!recorder.start(recordingFile(dir, ayaId).path)) {
            _events.trySend(RecorderEvent.ShowMessage(context.getString(R.string.accept_perm)))
            return
        }
        _state.value = AyaRecorder.Recording(ayaId)
        timer = viewModelScope.launch {
            while (true) {
                delay(1000)
                _state.update { (it as? AyaRecorder.Recording)?.copy(seconds = it.seconds + 1) ?: it }
            }
        }
    }

    fun stopRecording() {
        val recording = _state.value as? AyaRecorder.Recording ?: return
        recorder.stop()
        close()
        _events.trySend(
            RecorderEvent.RecordingSaved(recording.ayaId, recordingFile(recordingsDir(), recording.ayaId).path)
        )
    }

    /** Opens the player on [ayaId]'s recording; a missing file drops the recording. */
    fun openPlayer(ayaId: Int) {
        val file = recordingFile(recordingsDir(), ayaId)
        if (!file.exists()) {
            _events.trySend(RecorderEvent.RecordingRemoved(ayaId))
            _events.trySend(RecorderEvent.ShowMessage(context.getString(R.string.file_not_exist)))
            return
        }
        playback.load(file.path)
        _state.value = AyaRecorder.Player(ayaId)
    }

    fun togglePlay() = playback.togglePlay()

    fun seekTo(position: Int) = playback.seekTo(position)

    fun deleteRecording() {
        val player = _state.value as? AyaRecorder.Player ?: return
        close()
        _events.trySend(RecorderEvent.RecordingRemoved(player.ayaId))
    }

    /** Closes the recorder or player, discarding an unfinished recording. */
    fun close() {
        timer?.cancel()
        recorder.release()
        playback.release()
        _state.value = null
    }

    override fun onCleared() {
        close()
        super.onCleared()
    }

    private fun recordingFile(dir: File, ayaId: Int) = File(dir, "$ayaId.3gp")
}
