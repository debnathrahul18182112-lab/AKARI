package com.example.player

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.AurisApp
import com.example.MainActivity

@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private var player: ExoPlayer? = null
    private var cpuWakeLock: PowerManager.WakeLock? = null

    private val keepAliveListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            updateWakeLock()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            updateWakeLock()
        }
    }

    override fun onCreate() {
        super.onCreate()
        val app = application as AurisApp

        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
        cpuWakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "akari:audio_playback")?.apply {
            setReferenceCounted(false)
        }

        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean,
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(true)
                    .setAudioProcessors(arrayOf(app.equaliserProcessor))
                    .build()
            }
        }

        // Generous 2-minute ahead buffer prevents MIUI/Doze network ticks from cutting off songs
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                30_000,   // minBufferMs
                120_000,  // maxBufferMs
                1_500,    // bufferForPlaybackMs
                3_000,    // bufferForPlaybackAfterRebufferMs
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val okHttpFactory = OkHttpDataSource.Factory(app.httpClient)
        val dataSourceFactory = DefaultDataSource.Factory(this, okHttpFactory)
        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)

        val exo = ExoPlayer.Builder(this, renderersFactory)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(loadControl)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()

        exo.addListener(keepAliveListener)
        player = exo

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val sessionPendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        // Wrap ExoPlayer in a ForwardingPlayer that exposes Previous / Next / Play-Pause
        // commands to Android System Media Notification, MIUI Control Center, Lock Screen,
        // and Bluetooth headsets, delegating queue skips directly to PlaybackController.
        val sessionPlayer = AkariSessionPlayer(exo, app.playbackController)

        mediaSession = MediaSession.Builder(this, sessionPlayer)
            .setSessionActivity(sessionPendingIntent)
            .build()

        app.playbackController.attachPlayer(exo)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        return START_STICKY
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val exo = player
        val keepPlaying = exo != null && (exo.isPlaying || exo.playWhenReady || exo.playbackState == Player.STATE_BUFFERING)
        if (!keepPlaying) {
            stopSelf()
        }
    }

    private fun updateWakeLock() {
        val exo = player ?: return
        val active = exo.isPlaying || (exo.playWhenReady && exo.playbackState == Player.STATE_BUFFERING)
        runCatching {
            val wl = cpuWakeLock ?: return
            if (active && !wl.isHeld) {
                // Hold CPU awake while actively streaming/playing (auto-timeout safety cap of 4 hours)
                wl.acquire(4 * 60 * 60 * 1000L)
            } else if (!active && wl.isHeld) {
                wl.release()
            }
        }
    }

    override fun onDestroy() {
        runCatching {
            if (cpuWakeLock?.isHeld == true) cpuWakeLock?.release()
        }
        cpuWakeLock = null
        player?.removeListener(keepAliveListener)
        val app = application as? AurisApp
        app?.playbackController?.detachPlayer()
        mediaSession?.release()
        mediaSession = null
        player?.release()
        player = null
        super.onDestroy()
    }

    /**
     * Bridges MediaSession transport controls (Notification shade, Lock Screen, Bluetooth)
     * with AKARI's multi-source queue in [PlaybackController].
     */
    private class AkariSessionPlayer(
        exo: ExoPlayer,
        private val controller: PlaybackController,
    ) : ForwardingPlayer(exo) {

        override fun getAvailableCommands(): Player.Commands {
            return super.getAvailableCommands()
                .buildUpon()
                .addAll(
                    Player.COMMAND_PLAY_PAUSE,
                    Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
                    Player.COMMAND_SEEK_TO_PREVIOUS,
                    Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
                    Player.COMMAND_SEEK_TO_NEXT,
                    Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                    Player.COMMAND_SEEK_BACK,
                    Player.COMMAND_SEEK_FORWARD,
                    Player.COMMAND_STOP,
                    Player.COMMAND_GET_CURRENT_MEDIA_ITEM,
                    Player.COMMAND_GET_METADATA,
                    Player.COMMAND_GET_TIMELINE,
                )
                .build()
        }

        override fun isCommandAvailable(command: Int): Boolean {
            return when (command) {
                Player.COMMAND_SEEK_TO_NEXT,
                Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                Player.COMMAND_SEEK_TO_PREVIOUS,
                Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
                Player.COMMAND_PLAY_PAUSE,
                Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
                Player.COMMAND_STOP -> true
                else -> super.isCommandAvailable(command)
            }
        }

        override fun hasNextMediaItem(): Boolean = controller.state.value.currentTrack != null

        override fun hasPreviousMediaItem(): Boolean = controller.state.value.currentTrack != null

        override fun seekToNext() {
            controller.skipNext(allowRadioFallback = true)
        }

        override fun seekToNextMediaItem() {
            controller.skipNext(allowRadioFallback = true)
        }

        override fun seekToPrevious() {
            controller.skipPrevious(fromExternalControl = true)
        }

        override fun seekToPreviousMediaItem() {
            controller.skipPrevious(fromExternalControl = true)
        }

        override fun play() {
            if (playbackState == Player.STATE_IDLE ||
                mediaItemCount == 0 ||
                controller.state.value.error != null
            ) {
                controller.togglePlayPause()
            } else {
                super.play()
            }
        }
    }
}
