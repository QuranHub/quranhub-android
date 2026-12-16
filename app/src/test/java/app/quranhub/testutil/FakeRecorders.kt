package app.quranhub.testutil

import app.quranhub.feature.mushaf.util.RecorderMediaHelper.MediaPlayerCallback
import app.quranhub.feature.mushaf.util.RecordingPlayer
import app.quranhub.feature.mushaf.util.VoiceRecorder

/** In-memory [VoiceRecorder] recording the paths it started and whether it was stopped or released. */
class FakeVoiceRecorder : VoiceRecorder {
    var available = true
    val startedPaths = mutableListOf<String>()
    var stopped = false
    var released = false

    override fun start(path: String): Boolean {
        if (available) startedPaths += path
        return available
    }

    override fun stop() {
        stopped = true
    }

    override fun release() {
        released = true
    }
}

/** [RecordingPlayer] that records calls; tests drive playback through [callback]. */
class FakeRecordingPlayer : RecordingPlayer {
    var callback: MediaPlayerCallback? = null
    var path: String? = null
    var playing = false
    var seekedTo: Int? = null
    var released = false

    override fun setMediaPlayerCallback(mediaPlayerCallback: MediaPlayerCallback?) {
        callback = mediaPlayerCallback
    }

    override fun setAudioPath(path: String?) {
        this.path = path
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

    override fun startUpdatingAudioTime() = Unit

    override fun release() {
        released = true
    }
}
