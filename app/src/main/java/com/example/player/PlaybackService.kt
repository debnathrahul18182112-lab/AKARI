package com.example.player

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.wifi.WifiManager
import android.os.Build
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private var player: ExoPlayer? = null
    private var cpuWakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var releaseLocksJob: Job? = null

    private val keepAliveListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            updateLocks()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            updateLocks()
        }
    }

    override fun onCreate() {
        super.onCreate()
        val app = application as AurisApp

        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
        cpuWakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "akari:audio_playback")?.apply {
            setReferenceCounted(false)
        }

        val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        @Suppress("DEPRECATION")
        val wifiLockMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            WifiManager.WIFI_MODE_FULL_LOW_LATENCY
        } else {
            WifiManager.WIFI_MODE_FULL_HIGH_PERF
        }
        wifiLock = wm?.createWifiLock(wifiLockMode, "akari:audio_wifi")?.apply {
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

        // Generous 2.5-minute ahead buffer prevents MIUI/HyperOS Doze ticks from stalling audio,
        // while 1.0s initial playback threshold starts songs almost immediately
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                35_000,   // minBufferMs
                150_000,  // maxBufferMs
                1_000,    // bufferForPlaybackMs
                2_500,    // bufferForPlaybackAfterRebufferMs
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

        val sessionPlayer = AkariSessionPlayer(exo, app.playbackController)

        mediaSession = MediaSession.Builder(this, sessionPlayer)
            .setSessionActivity(sessionPendingIntent)
            .build()

        app.playbackController.attachPlayer(exo)

        // Keep CPU & Wi-Fi awake while PlaybackController is actively resolving next track
        // in the background so MIUI/Android Doze never drops the network between tracks!
        serviceScope.launch {
            app.playbackController.state.collect {
                updateLocks()
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        updateLocks()
        return START_STICKY
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val exo = player
        val app = application as? AurisApp
        val ctrlState = app?.playbackController?.state?.value
        val keepPlaying = (exo != null && (exo.isPlaying || exo.playWhenReady || exo.playbackState == Player.STATE_BUFFERING)) ||
            (ctrlState != null && (ctrlState.isPlaying || ctrlState.isBuffering))
        if (!keepPlaying) {
            stopSelf()
        }
    }

    private fun updateLocks() {
        val exo = player ?: return
        val app = application as? AurisApp
        val ctrlState = app?.playbackController?.state?.value
        val active = exo.isPlaying ||
            exo.playWhenReady ||
            exo.playbackState == Player.STATE_BUFFERING ||
            (ctrlState?.isPlaying == true) ||
            (ctrlState?.isBuffering == true)

        if (active) {
            releaseLocksJob?.cancel()
            releaseLocksJob = null
            runCatching {
                val wl = cpuWakeLock
                if (wl != null && !wl.isHeld) {
                    wl.acquire(6 * 60 * 60 * 1000L)
                }
            }
            runCatching {
                val wfl = wifiLock
                if (wfl != null && !wfl.isHeld) {
                    wfl.acquire()
                }
            }
        } else if (releaseLocksJob == null) {
            // Grace period of 25 seconds so track transitions & stream re-resolves NEVER lose CPU/Wi-Fi lock
            releaseLocksJob = serviceScope.launch {
                delay(25_000L)
                releaseLocksNow()
                releaseLocksJob = null
            }
        }
    }

    private fun releaseLocksNow() {
        runCatching {
            if (cpuWakeLock?.isHeld == true) cpuWakeLock?.release()
        }
        runCatching {
            if (wifiLock?.isHeld == true) wifiLock?.release()
        }
    }

    override fun onDestroy() {
        releaseLocksJob?.cancel()
        releaseLocksNow()
        cpuWakeLock = null
        wifiLock = null
        serviceScope.cancel()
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
