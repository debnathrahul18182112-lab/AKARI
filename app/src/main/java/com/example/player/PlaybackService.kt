package com.example.player

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioManager
import android.media.audiofx.LoudnessEnhancer
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.os.PowerManager
import android.util.LruCache
import kotlin.math.roundToInt
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSourceBitmapLoader
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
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
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.util.concurrent.Executors

@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private var player: ExoPlayer? = null
    private var sessionPlayer: AkariSessionPlayer? = null
    private var cpuWakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var boundAudioSessionId: Int = C.AUDIO_SESSION_ID_UNSET
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var releaseLocksJob: Job? = null
    private var artworkFetchJob: Job? = null
    private var lastSyncedTrackKey: String? = null
    private var lastSyncedPlaying: Boolean? = null
    private var lastSyncedBuffering: Boolean? = null
    private var noisyReceiverRegistered: Boolean = false

    private val artworkBytesCache = object : LruCache<String, ByteArray>(48) {}

    /**
     * Immediately pauses playback when Bluetooth earbuds disconnect or wired headphones
     * are unplugged (ACTION_AUDIO_BECOMING_NOISY), preventing sudden speaker output.
     */
    private val noisyAudioReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                val exo = player
                if (exo != null && (exo.isPlaying || exo.playWhenReady)) {
                    exo.pause()
                    mediaSession?.let { session ->
                        runCatching { onUpdateNotification(session, false) }
                    }
                }
            }
        }
    }

    private val keepAliveListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) {
                (application as? AurisApp)?.playbackController?.ensureNormalVolumeIfNotFading()
            }
            updateLocks()
            refreshSessionNotification()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            updateLocks()
            refreshSessionNotification()
        }

        override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
            refreshSessionNotification()
        }

        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            attachOrUpdateLoudnessEnhancer(audioSessionId)
        }

        override fun onPlayerError(error: PlaybackException) {
            (application as? AurisApp)?.playbackController?.handlePlaybackError(error)
        }
    }

    override fun onCreate() {
        super.onCreate()
        val app = application as AurisApp

        // Register explicit noisy-audio receiver for instant pause on Bluetooth/headphone disconnect
        runCatching {
            ContextCompat.registerReceiver(
                this,
                noisyAudioReceiver,
                IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            noisyReceiverRegistered = true
        }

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

        val httpDataSourceFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(MEDIA3_USER_AGENT)
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(15_000)
        val dataSourceFactory = DefaultDataSource.Factory(this, httpDataSourceFactory)
        val playbackDataSourceFactory = if (app.isAudioCacheEnabled()) {
            CacheDataSource.Factory()
                .setCache(app.audioCache)
                .setUpstreamDataSourceFactory(dataSourceFactory)
                .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
        } else {
            dataSourceFactory
        }
        val mediaSourceFactory = DefaultMediaSourceFactory(playbackDataSourceFactory)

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

        val forwarding = AkariSessionPlayer(exo, app.playbackController)
        sessionPlayer = forwarding

        // Fast OkHttp-backed cached BitmapLoader so HyperOS Hyper Island & lock screen ALWAYS show crisp artwork
        val bitmapExecutor = MoreExecutors.listeningDecorator(Executors.newFixedThreadPool(2))
        val bitmapLoader = CacheBitmapLoader(DataSourceBitmapLoader(bitmapExecutor, dataSourceFactory))

        mediaSession = MediaSession.Builder(this, forwarding)
            .setSessionActivity(sessionPendingIntent)
            .setBitmapLoader(bitmapLoader)
            .build()

        app.playbackController.attachPlayer(exo)
        attachOrUpdateLoudnessEnhancer(exo.audioSessionId)

        serviceScope.launch {
            app.settingsStore.state.collect { s ->
                applyLoudnessBoost(s.volumeBoostDb)
            }
        }

        // Keep CPU & Wi-Fi awake AND sync MediaSession metadata, album art Bitmap & HyperOS Hyper Island immediately
        serviceScope.launch {
            app.playbackController.state.collect { st ->
                updateLocks()
                val track = st.currentTrack
                val trackKey = track?.let { "${it.id}|${it.artworkUrl.orEmpty()}|${st.durationMs}" }
                val trackChanged = trackKey != lastSyncedTrackKey
                val transportChanged = st.isPlaying != lastSyncedPlaying || st.isBuffering != lastSyncedBuffering

                if (trackChanged) {
                    lastSyncedTrackKey = trackKey
                    val artUrl = track?.artworkUrl
                    if (!artUrl.isNullOrBlank()) {
                        val cached = synchronized(artworkBytesCache) { artworkBytesCache.get(artUrl) }
                        forwarding.updateArtworkBytes(artUrl, cached)
                        if (cached == null) {
                            fetchHighResArtworkAsync(app.httpClient, artUrl, forwarding)
                        }
                    } else {
                        forwarding.updateArtworkBytes(null, null)
                    }
                }

                if (trackChanged || transportChanged) {
                    lastSyncedPlaying = st.isPlaying
                    lastSyncedBuffering = st.isBuffering
                    refreshSessionNotification(forceForeground = st.isPlaying || st.isBuffering)
                }
            }
        }
    }

    private fun attachOrUpdateLoudnessEnhancer(audioSessionId: Int) {
        if (audioSessionId == C.AUDIO_SESSION_ID_UNSET || audioSessionId <= 0) return
        val boostDb = (application as? AurisApp)?.settingsStore?.state?.value?.volumeBoostDb ?: 0f
        if (boundAudioSessionId == audioSessionId && loudnessEnhancer != null) {
            applyLoudnessBoost(boostDb)
            return
        }
        runCatching { loudnessEnhancer?.release() }
        loudnessEnhancer = null
        boundAudioSessionId = C.AUDIO_SESSION_ID_UNSET

        val created = runCatching { LoudnessEnhancer(audioSessionId) }.getOrNull() ?: return
        loudnessEnhancer = created
        boundAudioSessionId = audioSessionId
        applyLoudnessBoost(boostDb)
    }

    private fun applyLoudnessBoost(boostDb: Float) {
        val enhancer = loudnessEnhancer ?: return
        val targetGainMb = (boostDb.coerceIn(0f, 6f) * 100f).roundToInt()
        runCatching {
            enhancer.setTargetGain(targetGainMb)
            enhancer.enabled = targetGainMb > 0
        }
    }

    private fun fetchHighResArtworkAsync(
        http: OkHttpClient,
        url: String,
        forwarding: AkariSessionPlayer,
    ) {
        artworkFetchJob?.cancel()
        artworkFetchJob = serviceScope.launch(Dispatchers.IO) {
            val bytes = runCatching {
                val req = Request.Builder().url(url).get().build()
                http.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val raw = resp.body?.bytes() ?: return@use null
                    val decoded = BitmapFactory.decodeByteArray(raw, 0, raw.size) ?: return@use raw
                    val scaled = if (decoded.width > 512 || decoded.height > 512) {
                        Bitmap.createScaledBitmap(decoded, 512, 512, true).also {
                            if (it !== decoded) decoded.recycle()
                        }
                    } else {
                        decoded
                    }
                    ByteArrayOutputStream().use { out ->
                        scaled.compress(Bitmap.CompressFormat.JPEG, 90, out)
                        scaled.recycle()
                        out.toByteArray()
                    }
                }
            }.getOrNull()

            if (bytes != null) {
                synchronized(artworkBytesCache) { artworkBytesCache.put(url, bytes) }
                withContext(Dispatchers.Main.immediate) {
                    forwarding.updateArtworkBytes(url, bytes)
                    refreshSessionNotification()
                }
            }
        }
    }

    private fun refreshSessionNotification(forceForeground: Boolean = false) {
        val session = mediaSession ?: return
        val exo = player
        val ctrl = (application as? AurisApp)?.playbackController?.state?.value
        val active = forceForeground ||
            (exo != null && (exo.isPlaying || exo.playWhenReady || exo.playbackState == Player.STATE_BUFFERING)) ||
            (ctrl != null && (ctrl.isPlaying || ctrl.isBuffering))
        if (ctrl?.currentTrack != null || active) {
            runCatching { onUpdateNotification(session, active) }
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
        // Keep Foreground Media Notification & HyperOS Hyper Island pinned across track changes, buffering & reconnects!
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
        if (noisyReceiverRegistered) {
            runCatching { unregisterReceiver(noisyAudioReceiver) }
            noisyReceiverRegistered = false
        }
        artworkFetchJob?.cancel()
        releaseLocksJob?.cancel()
        releaseLocksNow()
        cpuWakeLock = null
        wifiLock = null
        serviceScope.cancel()
        player?.removeListener(keepAliveListener)
        player?.volume = 1f
        runCatching { loudnessEnhancer?.release() }
        loudnessEnhancer = null
        boundAudioSessionId = C.AUDIO_SESSION_ID_UNSET
        val app = application as? AurisApp
        app?.playbackController?.detachPlayer()
        mediaSession?.release()
        mediaSession = null
        sessionPlayer = null
        player?.release()
        player = null
        super.onDestroy()
    }

    /**
     * Bridges MediaSession transport controls & Xiaomi HyperOS Hyper Island metadata
     * (including high-res artwork Bitmap bytes & duration) with AKARI's multi-source
     * queue in [PlaybackController].
     */
    private class AkariSessionPlayer(
        exo: ExoPlayer,
        private val controller: PlaybackController,
    ) : ForwardingPlayer(exo) {

        @Volatile
        private var cachedArtUrl: String? = null

        @Volatile
        private var cachedArtBytes: ByteArray? = null

        fun updateArtworkBytes(url: String?, bytes: ByteArray?) {
            cachedArtUrl = url
            cachedArtBytes = bytes
        }

        override fun getMediaMetadata(): MediaMetadata {
            val st = controller.state.value
            val track = st.currentTrack
            if (track != null) {
                return MediaMetadata.Builder()
                    .setTitle(track.title)
                    .setDisplayTitle(track.title)
                    .setArtist(track.artistText)
                    .setSubtitle(track.artistText)
                    .setAlbumTitle(track.albumTitle)
                    .apply {
                        val artUrl = track.artworkUrl
                        if (!artUrl.isNullOrBlank()) {
                            setArtworkUri(Uri.parse(artUrl))
                            val bytes = cachedArtBytes
                            if (bytes != null && cachedArtUrl == artUrl) {
                                setArtworkData(bytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
                            }
                        }
                    }
                    .build()
            }
            return super.getMediaMetadata()
        }

        override fun getDuration(): Long {
            val exoDur = super.getDuration()
            if (exoDur > 0L && exoDur != C.TIME_UNSET) return exoDur
            val fallback = controller.state.value.durationMs
            return if (fallback > 0L) fallback else C.TIME_UNSET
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
            controller.ensureNormalVolumeIfNotFading()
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
        const val MEDIA3_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126.0.0.0 Mobile Safari/537.36"
    }
}
