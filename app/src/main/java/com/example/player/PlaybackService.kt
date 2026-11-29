package com.example.player

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.os.PowerManager
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSourceBitmapLoader
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.CacheBitmapLoader
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.AurisApp
import com.example.MainActivity
import com.example.R
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.Executors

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

        // Explicit persistent media notification channel for Android & Xiaomi HyperOS Hyper Island
        val notificationProvider = DefaultMediaNotificationProvider.Builder(this)
            .setChannelId(PLAYBACK_CHANNEL_ID)
            .setChannelName(R.string.notification_channel_playback)
            .build()
        setMediaNotificationProvider(notificationProvider)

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

        // Fast 0.9s start threshold + generous 3-minute ahead buffer so weak mobile networks & Doze never drop audio
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                45_000,   // minBufferMs
                180_000,  // maxBufferMs (3 minutes ahead!)
                900,      // bufferForPlaybackMs (snappy start!)
                2_000,    // bufferForPlaybackAfterRebufferMs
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

        // Fast OkHttp-backed cached BitmapLoader so HyperOS Hyper Island & lock screen ALWAYS show crisp artwork
        val bitmapExecutor = MoreExecutors.listeningDecorator(Executors.newFixedThreadPool(2))
        val bitmapLoader = CacheBitmapLoader(DataSourceBitmapLoader(bitmapExecutor, dataSourceFactory))

        mediaSession = MediaSession.Builder(this, sessionPlayer)
            .setSessionActivity(sessionPendingIntent)
            .setBitmapLoader(bitmapLoader)
            .build()

        app.playbackController.attachPlayer(exo)

        // Keep CPU & Wi-Fi awake AND refresh Hyper Island notification whenever playback state changes
        serviceScope.launch {
            app.playbackController.state.collect {
                updateLocks()
                val session = mediaSession
                if (session != null && (it.isPlaying || it.isBuffering)) {
                    runCatching { onUpdateNotification(session, true) }
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        updateLocks()
        return START_STICKY
    }

    override fun onUpdateNotification(session: MediaSession, startInForegroundRequired: Boolean) {
        val exo = player
        val ctrl = (application as? AurisApp)?.playbackController?.state?.value
        // Keep Foreground Media Notification & HyperOS Hyper Island pinned across track changes & buffering!
        val keepForeground = startInForegroundRequired ||
            (exo != null && (exo.isPlaying || exo.playWhenReady || exo.playbackState == Player.STATE_BUFFERING)) ||
            (ctrl != null && (ctrl.isPlaying || ctrl.isBuffering))
        super.onUpdateNotification(session, keepForeground)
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
            // 30-second grace period so track switches & network recovery NEVER lose CPU/Wi-Fi lock
            releaseLocksJob = serviceScope.launch {
                delay(30_000L)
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
     * Bridges MediaSession transport controls & Xiaomi HyperOS Hyper Island metadata
     * with AKARI's multi-source queue in [PlaybackController].
     */
    private class AkariSessionPlayer(
        exo: ExoPlayer,
        private val controller: PlaybackController,
    ) : ForwardingPlayer(exo) {

        override fun getMediaMetadata(): MediaMetadata {
            val track = controller.state.value.currentTrack
            if (track != null) {
                return MediaMetadata.Builder()
                    .setTitle(track.title)
                    .setArtist(track.artistText)
                    .setAlbumTitle(track.albumTitle)
                    .apply {
                        track.artworkUrl?.let { setArtworkUri(Uri.parse(it)) }
                    }
                    .build()
            }
            return super.getMediaMetadata()
        }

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

    private companion object {
        const val PLAYBACK_CHANNEL_ID = "akari_playback_channel"
    }
}
