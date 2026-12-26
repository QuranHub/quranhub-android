package app.quranhub.feature.mushaf.recording

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import timber.log.Timber

/** Records the microphone to a file. */
interface VoiceRecorder {
    /** Starts recording to [path]; false when the microphone is in use, unpermitted or missing. */
    fun start(path: String): Boolean

    /** Finishes the file; false when nothing was recorded. */
    fun stop(): Boolean

    fun release()
}

class MediaVoiceRecorder(private val context: Context) : VoiceRecorder {

    private var recorder: MediaRecorder? = null

    override fun start(path: String): Boolean {
        release()
        return try {
            newRecorder().also { recorder = it }.run {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.THREE_GPP)
                setAudioEncoder(MediaRecorder.AudioEncoder.DEFAULT)
                setOutputFile(path)
                prepare()
                start()
            }
            true
        } catch (e: Exception) {
            Timber.e(e, "Failed to start recording")
            release()
            false
        }
    }

    // stop() throws when no audio was received, e.g. when it follows start() immediately.
    override fun stop(): Boolean = try {
        recorder?.stop()
        recorder != null
    } catch (e: RuntimeException) {
        Timber.e(e, "Failed to stop recording")
        false
    }

    override fun release() {
        recorder?.release()
        recorder = null
    }

    private fun newRecorder() =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context)
        else @Suppress("DEPRECATION") MediaRecorder()
}

/** Records ayas' voice files into [dir], counting the seconds recorded. A recording is a draft until [save]d. */
class AyaRecording(
    private val recorder: VoiceRecorder,
    private val scope: CoroutineScope,
    private val dir: () -> File,
) {
    private val _seconds = MutableStateFlow(0)
    val seconds: StateFlow<Int> = _seconds.asStateFlow()

    private var timer: Job? = null

    private val draft get() = File(dir(), "draft.3gp")

    /** The saved recording of [ayaId]. */
    fun file(ayaId: Int) = File(dir(), "$ayaId.3gp")

    /** The draft if there is one, otherwise the saved recording of [ayaId]. */
    fun latest(ayaId: Int) = draft.takeIf { it.exists() } ?: file(ayaId)

    /** Starts a new draft; false when the microphone can't be used. */
    fun start(): Boolean {
        dir().mkdirs()
        if (!recorder.start(draft.path)) {
            draft.delete()
            return false
        }
        _seconds.value = 0
        timer = scope.launch {
            while (true) {
                delay(1000)
                _seconds.update { it + 1 }
            }
        }
        return true
    }

    /** Finishes the draft; false when nothing was recorded. */
    fun stop(): Boolean {
        timer?.cancel()
        val recorded = recorder.stop()
        recorder.release()
        if (!recorded) draft.delete()
        return recorded
    }

    /** Makes the draft, if there is one, the saved recording of [ayaId]; false when that fails. */
    fun save(ayaId: Int): Boolean = !draft.exists() || draft.renameTo(file(ayaId))

    /** Releases the microphone and deletes the draft. */
    fun discard() {
        release()
        draft.delete()
    }

    /** Releases the microphone, keeping the draft. */
    fun release() {
        timer?.cancel()
        recorder.release()
    }
}
