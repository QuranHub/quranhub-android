package app.quranhub.feature.mushaf.util

import android.media.MediaRecorder
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

/** Records the microphone to a file. */
interface VoiceRecorder {
    /** Starts recording to [path]; false when the mic is in use, unpermitted or missing. */
    fun start(path: String): Boolean

    /** Stops the recording, finishing its file. */
    fun stop()

    fun release()
}

class MediaVoiceRecorder : VoiceRecorder {

    private var recorder: MediaRecorder? = null

    override fun start(path: String): Boolean {
        release()
        val recorder = try {
            MediaRecorder().apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.THREE_GPP)
                setAudioEncoder(MediaRecorder.AudioEncoder.DEFAULT)
                setOutputFile(path)
            }
        } catch (e: RuntimeException) {
            // setAudioSource throws when the mic is in use, unpermitted or missing.
            Log.e(TAG, "Failed to configure audio recorder", e)
            return false
        }
        this.recorder = recorder
        return try {
            recorder.prepare()
            recorder.start()
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start recording", e)
            release()
            false
        }
    }

    override fun stop() {
        try {
            recorder?.stop()
        } catch (e: RuntimeException) {
            Log.e(TAG, "Failed to stop recording", e)
        }
    }

    override fun release() {
        try {
            recorder?.release()
        } catch (e: RuntimeException) {
            Log.e(TAG, "Failed to release recorder", e)
        } finally {
            recorder = null
        }
    }

    private companion object {
        val TAG: String = MediaVoiceRecorder::class.java.simpleName
    }
}

/** Records an aya's voice file into [dir], counting the seconds recorded. */
class AyaRecording(
    private val recorder: VoiceRecorder,
    private val scope: CoroutineScope,
    private val dir: () -> File,
) {
    private val _seconds = MutableStateFlow(0)
    val seconds: StateFlow<Int> = _seconds.asStateFlow()

    private var timer: Job? = null

    fun file(ayaId: Int) = File(dir(), "$ayaId.3gp")

    /** Starts recording [ayaId]; false when the microphone can't be used. */
    fun start(ayaId: Int): Boolean {
        dir().mkdirs()
        if (!recorder.start(file(ayaId).path)) return false
        _seconds.value = 0
        timer = scope.launch {
            while (true) {
                delay(1000)
                _seconds.update { it + 1 }
            }
        }
        return true
    }

    /** Stops the recording, finishing its file. */
    fun stop() {
        timer?.cancel()
        recorder.stop()
        recorder.release()
    }

    /** Releases the microphone, leaving an unfinished recording behind. */
    fun release() {
        timer?.cancel()
        recorder.release()
    }
}
