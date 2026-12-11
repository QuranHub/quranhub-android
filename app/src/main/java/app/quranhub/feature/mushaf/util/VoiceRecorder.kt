package app.quranhub.feature.mushaf.util

import android.media.MediaRecorder
import android.util.Log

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
