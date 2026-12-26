package app.quranhub.feature.mushaf.audio_manager

import android.app.PendingIntent
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.core.content.IntentCompat
import androidx.core.net.toUri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingSimpleBasePlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ConcatenatingMediaSource2
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.SilenceMediaSource
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import app.quranhub.R
import app.quranhub.core.common.flowholder.AudioPlaybackStateHolder
import app.quranhub.core.common.util.LocaleUtils.formatNumber
import app.quranhub.core.data.audio.QuranAudioFileUtils
import app.quranhub.core.data.local.db.MushafDatabase
import app.quranhub.core.data.local.db.UserDatabase
import app.quranhub.core.data.local.prefs.AppPreferencesManager
import app.quranhub.core.data.local.prefs.initAppLanguage
import app.quranhub.feature.mushaf.model.RepeatModel
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File

/** Plays ayas with a media session, whose notification and headset buttons drive [AyaPlaylist] too. */
@OptIn(UnstableApi::class)
class AyaAudioService : MediaSessionService() {

    private val scope = MainScope()
    private lateinit var player: ExoPlayer
    private lateinit var playlist: AyaPlaylist
    private lateinit var session: MediaSession

    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(initAppLanguage(newBase))

    override fun onCreate() {
        initAppLanguage(this)
        super.onCreate()
        val speech = AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_SPEECH).build()
        player = ExoPlayer.Builder(this)
            .setAudioAttributes(speech, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
        playlist = AyaPlaylist(scope, DownloadedAyaAudio(this), ExoAyaPlayer(applicationContext, player))
        player.addListener(PlaylistListener(playlist))
        session = MediaSession.Builder(this, SessionPlayer(player, playlist, onStop = ::pauseAllPlayersAndStopSelf))
            .setSessionActivity(readerIntent())
            .setCallback(StopCallback())
            .setMediaButtonPreferences(
                listOf(
                    CommandButton.Builder(CommandButton.ICON_STOP)
                        .setDisplayName(getString(R.string.stop))
                        .setSessionCommand(STOP_COMMAND)
                        .build()
                )
            )
            .build()
        setMediaNotificationProvider(
            DefaultMediaNotificationProvider.Builder(applicationContext)
                .setChannelId(NOTIFICATION_CHANNEL_ID)
                .setChannelName(R.string.audio_playing)
                .build()
                .apply { setSmallIcon(R.drawable.play_ayha_action_white_ic) }
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_PLAY -> {
                addSession(session)
                playlist.play(
                    intent.getIntExtra(EXTRA_AYA_ID, 1),
                    IntentCompat.getParcelableExtra(intent, EXTRA_REPEAT, RepeatModel::class.java),
                )
            }
            ACTION_RESUME -> playlist.resume()
            ACTION_PAUSE -> playlist.pause()
        }
        return START_NOT_STICKY
    }

    // Null when a headset button starts the service with no aya to resume: Media3 then stops it without a crash.
    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo) = session.takeIf(::isSessionAdded)

    override fun onDestroy() {
        scope.cancel()
        AudioPlaybackStateHolder.update(null)
        session.release()
        player.release()
        super.onDestroy()
    }

    private fun readerIntent(): PendingIntent = PendingIntent.getActivity(
        this,
        0,
        // The launch intent itself only brings the task back, with any app opened from the reader still on top.
        Intent().setComponent(packageManager.getLaunchIntentForPackage(packageName)?.component),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /** Adds the notification's stop button. */
    private inner class StopCallback : MediaSession.Callback {
        override fun onConnect(session: MediaSession, controller: MediaSession.ControllerInfo) =
            MediaSession.ConnectionResult.AcceptedResultBuilder(session, controller)
                .setAvailableSessionCommands(
                    MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon().add(STOP_COMMAND).build()
                )
                .build()

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle,
        ): ListenableFuture<SessionResult> {
            pauseAllPlayersAndStopSelf()
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }
    }

    companion object {
        private const val ACTION_PLAY = "PLAY"
        private const val ACTION_RESUME = "RESUME"
        private const val ACTION_PAUSE = "PAUSE"
        private const val EXTRA_AYA_ID = "AYA_ID"
        private const val EXTRA_REPEAT = "REPEAT"
        private const val NOTIFICATION_CHANNEL_ID = "AyaAudioService.NOTIFICATION_CHANNEL_ID"
        private val STOP_COMMAND = SessionCommand("STOP", Bundle.EMPTY)

        fun playIntent(context: Context, ayaId: Int, repeat: RepeatModel?): Intent =
            intent(context, ACTION_PLAY).putExtra(EXTRA_AYA_ID, ayaId).putExtra(EXTRA_REPEAT, repeat)

        fun resumeIntent(context: Context) = intent(context, ACTION_RESUME)

        fun pauseIntent(context: Context) = intent(context, ACTION_PAUSE)

        private fun intent(context: Context, action: String) = Intent(context, AyaAudioService::class.java).setAction(action)
    }
}

private class PlaylistListener(private val playlist: AyaPlaylist) : Player.Listener {
    override fun onPlaybackStateChanged(playbackState: Int) {
        if (playbackState == Player.STATE_ENDED) playlist.onEnded()
    }

    override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
        if (!playWhenReady && reason != Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST) playlist.onInterrupted()
    }

    override fun onPlayerError(error: PlaybackException) {
        Timber.e(error, "Failed to play an aya")
        playlist.onFailed()
    }
}

/** The player the media session controls: each media item is one aya, so its next and previous go to [playlist]. */
@OptIn(UnstableApi::class)
private class SessionPlayer(
    player: Player,
    private val playlist: AyaPlaylist,
    private val onStop: () -> Unit,
) : ForwardingSimpleBasePlayer(player) {

    override fun getState(): State {
        val state = super.getState()
        val commands = state.availableCommands.buildUpon()
            .addAll(
                Player.COMMAND_SEEK_TO_NEXT, Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                Player.COMMAND_SEEK_TO_PREVIOUS, Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
            )
            .build()
        return state.buildUpon().setAvailableCommands(commands).build()
    }

    override fun handleSetPlayWhenReady(playWhenReady: Boolean): ListenableFuture<*> {
        if (playWhenReady) playlist.resume() else playlist.pause()
        return Futures.immediateVoidFuture()
    }

    /** Also how a swiped away notification reaches the player. */
    override fun handleStop(): ListenableFuture<*> {
        onStop()
        return Futures.immediateVoidFuture()
    }

    override fun handleSeek(mediaItemIndex: Int, positionMs: Long, seekCommand: Int): ListenableFuture<*> {
        when (seekCommand) {
            Player.COMMAND_SEEK_TO_NEXT, Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM -> playlist.skip(forward = true)
            Player.COMMAND_SEEK_TO_PREVIOUS, Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM -> playlist.skip(forward = false)
            else -> return super.handleSeek(mediaItemIndex, positionMs, seekCommand)
        }
        return Futures.immediateVoidFuture()
    }
}

@OptIn(UnstableApi::class)
private class ExoAyaPlayer(private val context: Context, private val player: ExoPlayer) : AyaPlayer {

    private val sourceFactory = DefaultMediaSourceFactory(context)

    override fun load(audio: AyaAudio, delaySeconds: Int) {
        player.setMediaSource(mediaSource(mediaItem(audio), delaySeconds))
        player.prepare()
    }

    override fun play() = player.play()

    override fun pause() = player.pause()

    private fun mediaItem(audio: AyaAudio) = MediaItem.Builder()
        .setMediaId(audio.ayaId.toString())
        .setUri(File(audio.path).toUri())
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(context.resources.getStringArray(R.array.sura_name)[audio.sura - 1])
                .setArtist(context.getString(R.string.aya_num, formatNumber(audio.suraAya)))
                .setArtworkUri(logo())
                .build()
        )
        .build()

    // Silence instead of a timer: the wake lock and the notification last through the wait.
    private fun mediaSource(item: MediaItem, delaySeconds: Int): MediaSource {
        val aya = sourceFactory.createMediaSource(item)
        if (delaySeconds == 0) return aya
        val silence = SilenceMediaSource.Factory()
            .setDurationUs(delaySeconds * C.MICROS_PER_SECOND)
            .createMediaSource()
        return ConcatenatingMediaSource2.Builder()
            .setMediaItem(item)
            .add(silence)
            .add(aya, /* initialPlaceholderDurationMs = */ C.MILLIS_PER_SECOND)
            .build()
    }

    private fun logo(): Uri = Uri.Builder()
        .scheme(ContentResolver.SCHEME_ANDROID_RESOURCE)
        .authority(context.packageName)
        .appendPath(R.drawable.quranhub_logo_144dp.toString())
        .build()
}

private class DownloadedAyaAudio(private val context: Context) : AyaAudioSource {
    override suspend fun find(ayaId: Int): AyaAudio? {
        val aya = MushafDatabase.getInstance(context).ayaDao.findAyaById(ayaId) ?: return null
        val relativePath = UserDatabase.getInstance(context).quranAudioDao.getAyaAudioPath(
            ayaId,
            AppPreferencesManager.getRecitationSetting(context),
            AppPreferencesManager.getReciterSheikhSetting(context),
        )
        val path = QuranAudioFileUtils.getAbsolutePath(context, relativePath) ?: return null
        val downloaded = withContext(Dispatchers.IO) { File(path).exists() }
        return if (downloaded) AyaAudio(ayaId, aya.sura, aya.suraAya, path) else null
    }
}
