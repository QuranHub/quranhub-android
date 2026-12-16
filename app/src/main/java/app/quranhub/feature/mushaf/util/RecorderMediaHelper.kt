package app.quranhub.feature.mushaf.util

import android.media.MediaPlayer
import android.os.Handler
import android.util.Log
import java.io.IOException
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import android.os.Looper

class RecorderMediaHelper : RecordingPlayer {

    /** States of the recorded-ayah playback handled by this helper. */
    enum class PlaybackState {
        PLAYING,
        PAUSED,
        COMPLETED
    }

    private var mediaPlayer: MediaPlayer?
    private var mediaPlayerCallback: MediaPlayerCallback? = null
    private var progressExecutor: ScheduledExecutorService? = null
    private var seekbarPositionUpdateTask: Runnable? = null
    private var audioTimeRunnable: Runnable? = null
    private var audioUpdatedTimeTask: Handler? = null

    init {
        mediaPlayer = MediaPlayer()
        mediaPlayer!!.setOnCompletionListener { mp: MediaPlayer? ->
            stopUpdatingCallbackWithPosition()
            if (mediaPlayerCallback != null) {
                mediaPlayerCallback!!.onStateChanged(PlaybackState.COMPLETED)
            }
        }
    }

    override fun setMediaPlayerCallback(mediaPlayerCallback: MediaPlayerCallback?) {
        this.mediaPlayerCallback = mediaPlayerCallback
    }

    override fun setAudioPath(path: String?) {
        try {
            mediaPlayer!!.setDataSource(path)
            mediaPlayer!!.prepare()
        } catch (e: IOException) {
            Log.e(TAG, "Failed to set audio path", e)
        }
        initProgressCallback()
    }

    private fun initProgressCallback() {
        val duration = mediaPlayer!!.duration
        if (mediaPlayerCallback != null) {
            mediaPlayerCallback!!.onGetMaxDuration(duration)
            mediaPlayerCallback!!.onPositionChanged(0)
        }
    }

    private fun stopUpdatingCallbackWithPosition() {
        if (progressExecutor != null) {
            progressExecutor!!.shutdown()
            progressExecutor = null
            seekbarPositionUpdateTask = null
            stopAudioUpdatedTime()
            if (mediaPlayerCallback != null) {
                mediaPlayerCallback!!.onPositionChanged(0)
            }
        }
    }

    private fun stopAudioUpdatedTime() {
        if (audioUpdatedTimeTask != null) {
            audioUpdatedTimeTask!!.removeCallbacks(audioTimeRunnable!!)
        }
    }

    override fun release() {
        if (mediaPlayer != null) {
            try {
                mediaPlayer!!.release()
            } catch (e: RuntimeException) {
                Log.e(TAG, "Failed to release media player", e)
            }
            mediaPlayer = null
        }
        // Stop both updaters: the progress executor otherwise keeps posting
        // onPositionChanged to a destroyed dialog (see Crashlytics:
        // AyaRecorderPlayerDialog.onUpdatedTime NPE).
        progressExecutor?.shutdownNow()
        progressExecutor = null
        seekbarPositionUpdateTask = null
        stopAudioUpdatedTime()
        mediaPlayerCallback = null
    }

    override fun play() {
        if (mediaPlayer != null && !mediaPlayer!!.isPlaying) {
            mediaPlayer!!.start()
            if (mediaPlayerCallback != null) {
                mediaPlayerCallback!!.onStateChanged(PlaybackState.PLAYING)
            }
            startUpdatingCallbackWithPosition()
        }
    }

    override fun pause() {
        if (mediaPlayer != null && mediaPlayer!!.isPlaying) {
            mediaPlayer!!.pause()
            if (mediaPlayerCallback != null) {
                mediaPlayerCallback!!.onStateChanged(PlaybackState.PAUSED)
            }
        }
    }

    override fun seekTo(position: Int) {
        if (mediaPlayer != null) {
            mediaPlayer!!.seekTo(position)
        }
    }

    /**
     * Syncs the mMediaPlayer position with Seekbar progress.
     */
    private fun startUpdatingCallbackWithPosition() {
        if (progressExecutor == null) {
            progressExecutor = Executors.newSingleThreadScheduledExecutor()
        }
        if (seekbarPositionUpdateTask == null) {
            seekbarPositionUpdateTask = Runnable {
                if (mediaPlayer != null && mediaPlayerCallback != null && mediaPlayer!!.isPlaying) {
                    val currentPosition = mediaPlayer!!.currentPosition
                    mediaPlayerCallback!!.onPositionChanged(currentPosition)
                }
            }
        }

        //Run a Runnable task every 1 second to update SeekBar with current recorder position
        progressExecutor!!.scheduleAtFixedRate(
            seekbarPositionUpdateTask,
            0,
            PLAYBACK_POSITION_REFRESH_INTERVAL_MS.toLong(),
            TimeUnit.MILLISECONDS
        )
    }

    override fun startUpdatingAudioTime() {
        if (audioUpdatedTimeTask == null) {
            audioUpdatedTimeTask = Handler(Looper.getMainLooper())
            audioTimeRunnable = Runnable {
                val player = mediaPlayer ?: return@Runnable
                try {
                    milliSecondsToTimer(player.currentPosition)
                } catch (e: IllegalStateException) {
                    Log.e(TAG, "Failed to read player position", e)
                }
            }
        }
        audioUpdatedTimeTask!!.postDelayed(audioTimeRunnable!!, 1000)
    }

    private fun milliSecondsToTimer(milliseconds: Int) {
        var timerString = ""
        var secondsString = ""
        val minutes = milliseconds % (1000 * 60 * 60) / (1000 * 60)
        val seconds = milliseconds % (1000 * 60 * 60) % (1000 * 60) / 1000 + 1
        secondsString = if (seconds < 10) {
            "0$seconds"
        } else {
            "" + seconds
        }
        timerString += "$minutes:$secondsString"
        if (mediaPlayerCallback != null) {
            mediaPlayerCallback!!.onUpdatedTime(timerString)
        }
        audioUpdatedTimeTask!!.postDelayed(audioTimeRunnable!!, 1000)
    }

    interface MediaPlayerCallback {
        fun onStateChanged(state: PlaybackState)
        fun onGetMaxDuration(duration: Int)
        fun onPositionChanged(position: Int)
        fun onUpdatedTime(time: String?)
    }

    companion object {
        private val TAG = RecorderMediaHelper::class.java.simpleName
        const val PLAYBACK_POSITION_REFRESH_INTERVAL_MS = 150
        const val TIMER_INTERVAL_MS = 1
    }
}