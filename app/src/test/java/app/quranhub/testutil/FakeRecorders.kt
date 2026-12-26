package app.quranhub.testutil

import app.quranhub.feature.mushaf.recording.RecordingPlayer
import app.quranhub.feature.mushaf.recording.VoiceRecorder
import java.io.File

/** [VoiceRecorder] writing [audio] to the files it starts, and keeping whether it was stopped or released. */
class FakeVoiceRecorder : VoiceRecorder {
    var available = true
    var audio = "new audio"
    var stopped = false
    var released = false

    /** Whether [stop] finds something recorded. */
    var recorded = true

    override fun start(path: String): Boolean {
        // MediaRecorder creates the file before it fails to start.
        File(path).writeText(if (available) audio else "")
        return available
    }

    override fun stop(): Boolean {
        stopped = true
        return recorded
    }

    override fun release() {
        released = true
    }
}

/** [RecordingPlayer] that records calls; tests move [position] and end the playback with [complete]. */
class FakeRecordingPlayer : RecordingPlayer {
    var path: String? = null
    var playing = false
    var seekedTo: Int? = null
    var released = false

    /** The duration of the loaded file; null when it can't be played. */
    var duration: Int? = 5000
    var complete: () -> Unit = {}

    override var position = 0

    override fun load(path: String, onCompletion: () -> Unit): Int? {
        this.path = path
        complete = onCompletion
        return duration
    }

    override fun play() {
        playing = true
    }

    override fun pause() {
        playing = false
    }

    override fun seekTo(position: Int) {
        seekedTo = position
    }

    override fun release() {
        released = true
    }
}
