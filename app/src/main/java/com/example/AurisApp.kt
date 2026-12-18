package com.example

import android.app.Application
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import com.example.data.AurisDatabase
import com.example.data.EqualiserStore
import com.example.data.LibraryRepository
import com.example.data.OfflineDownloadManager
import com.example.data.SettingsStore
import com.example.data.YtAccountStore
import com.example.data.YtHistorySync
import com.example.lyrics.LyricsRepository
import com.example.player.EqualiserProcessor
import com.example.player.PlaybackController
import com.example.player.SmartRadioEngine
import com.example.player.SponsorBlockClient
import com.example.player.StudioAudioConfig
import com.example.remote.EclipseRemoteManager
import com.example.sources.LocalAudioSource
import com.example.sources.MultiSourceClient
import com.example.sources.RemoteConfigClient
import com.example.ytmusic.YtMusicClient
import com.example.ytmusic.YtStreamResolver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.Dns
import okhttp3.OkHttpClient
import java.io.File
import java.net.Inet4Address
import java.net.InetAddress
import java.util.concurrent.TimeUnit

@OptIn(UnstableApi::class)
class AurisApp : Application() {
    companion object {
        @Volatile
        var hasPlayedSplash: Boolean = false
    }

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    lateinit var httpClient: OkHttpClient
        private set
    lateinit var audioCache: SimpleCache
        private set
    lateinit var database: AurisDatabase
        private set
    lateinit var libraryRepository: LibraryRepository
        private set
    lateinit var settingsStore: SettingsStore
        private set
    lateinit var equaliserStore: EqualiserStore
        private set
    lateinit var equaliserProcessor: EqualiserProcessor
        private set
    lateinit var ytAccountStore: YtAccountStore
        private set
    lateinit var ytMusicClient: YtMusicClient
        private set
    lateinit var ytHistorySync: YtHistorySync
        private set
    lateinit var ytStreamResolver: YtStreamResolver
        private set
    lateinit var localAudioSource: LocalAudioSource
        private set
    lateinit var saavnClient: com.example.sources.SaavnClient
        private set
    lateinit var spotifyBridge: com.example.sources.SpotifyBridge
        private set
    lateinit var multiSourceClient: MultiSourceClient
        private set
    lateinit var remoteConfigClient: RemoteConfigClient
        private set
    lateinit var lyricsRepository: LyricsRepository
        private set
    lateinit var sponsorBlockClient: SponsorBlockClient
        private set
    lateinit var smartRadioEngine: SmartRadioEngine
        private set
    lateinit var offlineDownloadManager: OfflineDownloadManager
        private set
    lateinit var playbackController: PlaybackController
        private set

    override fun onCreate() {
        super.onCreate()

        // Prefer IPv4 ahead of IPv6 (with full IPv6 fallback) to eliminate 3–5s mobile 5G/CGNAT IPv6 stalls,
        // and expand concurrency so audio stream resolution NEVER queues behind artwork downloads.
        val ipv4FirstDns = object : Dns {
            override fun lookup(hostname: String): List<InetAddress> {
                val all = Dns.SYSTEM.lookup(hostname)
                if (all.size <= 1) return all
                val v4 = all.filterIsInstance<Inet4Address>()
                val others = all.filterNot { it is Inet4Address }
                return v4 + others
            }
        }
        val dispatcher = Dispatcher().apply {
            maxRequests = 64
            maxRequestsPerHost = 16
        }

        httpClient = OkHttpClient.Builder()
            .dns(ipv4FirstDns)
            .dispatcher(dispatcher)
            .connectionPool(ConnectionPool(16, 5, TimeUnit.MINUTES))
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(12, TimeUnit.SECONDS)
            .pingInterval(25, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .followRedirects(true)
            .build()

        EclipseRemoteManager.init(this)

        // 300 MB on-device Media3 SimpleCache in cacheDir/audio_cache
        val audioCacheDir = File(cacheDir, "audio_cache").apply { mkdirs() }
        audioCache = SimpleCache(
            audioCacheDir,
            LeastRecentlyUsedCacheEvictor(300L * 1024L * 1024L),
            StandaloneDatabaseProvider(this),
        )

        database = AurisDatabase.get(this)
        libraryRepository = LibraryRepository(database.dao())
        settingsStore = SettingsStore(this)
        equaliserStore = EqualiserStore(this, appScope)
        equaliserProcessor = EqualiserProcessor()
        ytAccountStore = YtAccountStore(this)
        ytMusicClient = YtMusicClient(httpClient, ytAccountStore)
        ytHistorySync = YtHistorySync(ytAccountStore, ytMusicClient, libraryRepository)
        ytStreamResolver = YtStreamResolver(httpClient, accountStore = ytAccountStore)
        localAudioSource = LocalAudioSource(this)
        saavnClient = com.example.sources.SaavnClient(httpClient)
        spotifyBridge = com.example.sources.SpotifyBridge(httpClient, ytMusicClient, saavnClient)
        multiSourceClient = MultiSourceClient(httpClient, ytStreamResolver = ytStreamResolver, saavnClient = saavnClient)
        remoteConfigClient = RemoteConfigClient(httpClient)
        lyricsRepository = LyricsRepository(this, httpClient, ytMusicClient)
        sponsorBlockClient = SponsorBlockClient()
        smartRadioEngine = SmartRadioEngine(ytMusicClient, saavnClient)
        offlineDownloadManager = OfflineDownloadManager(
            context = this,
            scope = appScope,
            streamResolver = { track -> playbackController.resolveStreamForDownload(track) },
        )
        playbackController = PlaybackController(
            context = this,
            scope = appScope,
            httpClient = httpClient,
            audioCache = audioCache,
            ytStreamResolver = ytStreamResolver,
            ytMusicClient = ytMusicClient,
            saavnClient = saavnClient,
            multiSourceClient = multiSourceClient,
            smartRadioEngine = smartRadioEngine,
            libraryRepository = libraryRepository,
            settingsStore = settingsStore,
            equaliserProcessor = equaliserProcessor,
            offlineDownloadManager = offlineDownloadManager,
            sponsorBlockClient = sponsorBlockClient,
        )

        // Pre-warm InnerTube visitor tokens on startup so the first song tap starts immediately
        appScope.launch(Dispatchers.IO) {
            ytStreamResolver.prewarm()
        }

        // Bind live EQ profile updates straight to the Media3 audio processor
        appScope.launch {
            equaliserStore.activeProfile.collect { profile ->
                equaliserProcessor.setProfile(profile)
            }
        }

        // Bind live Studio Audio & Voice Clarity DSP settings to the audio processor
        appScope.launch {
            settingsStore.state.collect { s ->
                equaliserProcessor.setStudioConfig(
                    StudioAudioConfig(
                        enabled = s.studioAudioEnabled,
                        vocalClarityDb = s.vocalClarityDb,
                        bassDepthDb = s.bassDepthDb,
                        stereoWidth = s.stereoWidth,
                    ),
                )
            }
        }
    }

    fun isAudioCacheEnabled(): Boolean =
        EclipseRemoteManager.isFeatureEnabled("audio_cache_enabled", default = true)

    fun getAudioCacheBytes(): Long {
        val dir = File(cacheDir, "audio_cache")
        if (!dir.exists()) return 0L
        return runCatching {
            val indexed = audioCache.cacheSpace
            if (indexed > 0L) indexed
            else dir.walkTopDown().filter { it.isFile && !it.name.endsWith(".uid") }.sumOf { it.length() }
        }.getOrDefault(0L)
    }

    fun clearAudioCache() {
        runCatching {
            val keys = audioCache.keys.toList()
            keys.forEach { key -> audioCache.removeResource(key) }
        }
        runCatching {
            playbackController.clearResolvedStreamCache()
        }
    }
}
