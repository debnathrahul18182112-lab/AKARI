package com.example

import android.app.Application
import com.example.data.AurisDatabase
import com.example.data.EqualiserStore
import com.example.data.LibraryRepository
import com.example.data.SettingsStore
import com.example.data.YtAccountStore
import com.example.data.YtHistorySync
import com.example.lyrics.LyricsRepository
import com.example.player.EqualiserProcessor
import com.example.player.PlaybackController
import com.example.player.StudioAudioConfig
import com.example.sources.LocalAudioSource
import com.example.sources.MultiSourceClient
import com.example.sources.RemoteConfigClient
import com.example.ytmusic.YtMusicClient
import com.example.ytmusic.YtStreamResolver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class AurisApp : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    lateinit var httpClient: OkHttpClient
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
    lateinit var playbackController: PlaybackController
        private set

    override fun onCreate() {
        super.onCreate()
        httpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .pingInterval(30, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .followRedirects(true)
            .build()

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
        multiSourceClient = MultiSourceClient(httpClient)
        remoteConfigClient = RemoteConfigClient(httpClient)
        lyricsRepository = LyricsRepository(this, httpClient, ytMusicClient)
        playbackController = PlaybackController(
            context = this,
            scope = appScope,
            httpClient = httpClient,
            ytStreamResolver = ytStreamResolver,
            ytMusicClient = ytMusicClient,
            saavnClient = saavnClient,
            libraryRepository = libraryRepository,
            settingsStore = settingsStore,
        )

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
}
