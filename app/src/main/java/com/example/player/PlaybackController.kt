package com.example.player

import android.content.ComponentName
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.dash.DashMediaSource
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.data.LibraryRepository
import com.example.data.OfflineDownloadManager
import com.example.data.SettingsStore
import com.example.model.HeardFormat
import com.example.model.PlayableStream
import com.example.model.PlaybackState
import com.example.model.RepeatMode
import com.example.model.SearchFilter
import com.example.model.ShelfItem
import com.example.model.SourceOrigin
import com.example.model.StreamManifest
import com.example.model.Track
import com.example.remote.EclipseRemoteManager
import com.example.sources.MultiSourceClient
import com.example.sources.SaavnClient
import com.example.ytmusic.YtMusicClient
import com.example.ytmusic.YtStreamResolver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

@OptIn(UnstableApi::class)
class PlaybackController(
    private val context: Context,
    private val scope: CoroutineScope,
    private val httpClient: OkHttpClient,
    private val audioCache: SimpleCache,
    private val ytStreamResolver: YtStreamResolver,
    private val ytMusicClient: YtMusicClient,
    private val saavnClient: SaavnClient,
    private val libraryRepository: LibraryRepository,
    private val settingsStore: SettingsStore,
    private val equaliserProcessor: EqualiserProcessor,
    private val offlineDownloadManager: OfflineDownloadManager,
    private val sponsorBlockClient: SponsorBlockClient,
    private val multiSourceClient: MultiSourceClient? = null,
    private val smartRadioEngine: SmartRadioEngine? = null,
) {
    private val _state = MutableStateFlow(PlaybackState())
    val state: StateFlow<PlaybackState> = _state.asStateFlow()
    val visualizerLevels: StateFlow<FloatArray> = equaliserProcessor.visualizerLevels

    private val _sleepTimerRemainingMs = MutableStateFlow<Long?>(null)
    val sleepTimerRemainingMs: StateFlow<Long?> = _sleepTimerRemainingMs.asStateFlow()

    private val _sleepTimerEndOfTrack = MutableStateFlow(false)
    val sleepTimerEndOfTrack: StateFlow<Boolean> = _sleepTimerEndOfTrack.asStateFlow()

    private data class CachedResolution(
        val stream: PlayableStream,
        val resolvedAtMs: Long,
        val dataSaver: Boolean,
        val audioQuality: String,
    )

    private val resolvedStreamCache = ConcurrentHashMap<String, CachedResolution>()

    fun clearResolvedStreamCache() {
        resolvedStreamCache.clear()
    }

    @Volatile
    private var exoPlayer: ExoPlayer? = null
    private var mediaController: MediaController? = null
    private val connecting = AtomicBoolean(false)
    private var loadJob: Job? = null
    private var tickerJob: Job? = null
    private var radioJob: Job? = null
    private var prefetchJob: Job? = null
    private var stageNextJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var sponsorFetchJob: Job? = null
    @Volatile
    private var sleepTimerFadeMultiplier: Float = 1f
    @Volatile
    private var sponsorSegmentsTrackId: String? = null
    @Volatile
    private var activeSponsorSegments: List<SponsorSegment> = emptyList()
    private val skippedSponsorSegments = ConcurrentHashMap.newKeySet<String>()
    private var prefetchedForTrackId: String? = null
    private var consecutiveFailures: Int = 0
    private var lastRecordedTrackId: String? = null
    private var playedAccumulatedMs: Long = 0L
    private var bufferingStallMs: Long = 0L
    private var stallRecoveryTrackId: String? = null

    /** Direct ExoPlayer zero-gap lookahead staging state for the immediate next track. */
    @Volatile
    private var stagedNextTrackId: String? = null
    @Volatile
    private var stagedNextQueueIndex: Int = -1
    @Volatile
    private var stagedNextStream: PlayableStream? = null
    @Volatile
    private var stagingNextTrackId: String? = null
    private var plannedShuffleNextIndex: Int = -1

    /** Remembers when playback stopped due to mobile network drop so ConnectivityManager auto-resumes it. */
    @Volatile
    private var interruptedByNetwork: Boolean = false
    @Volatile
    private var networkResumePositionMs: Long = 0L

    /** Tracks automatic recovery attempts per track within [RECOVERY_WINDOW_MS]. */
    private var recoveryState: Triple<String, Int, Long>? = null
    @Volatile
    private var lastHandledException: PlaybackException? = null

    /** Session history & SmartRadio tracking for deduplicated, vibe-locked Autoplay. */
    private val sessionPlayedIds = ConcurrentHashMap.newKeySet<String>()
    private val sessionPlayedKeys = ConcurrentHashMap.newKeySet<String>()
    private val autoRadioTrackIds = ConcurrentHashMap.newKeySet<String>()
    @Volatile
    private var activeRadioProfile: TrackVibeProfile? = null

    private fun recordSessionTrack(track: Track) {
        if (sessionPlayedIds.size > 450) sessionPlayedIds.clear()
        if (sessionPlayedKeys.size > 450) sessionPlayedKeys.clear()
        sessionPlayedIds.add(track.id)
        sessionPlayedKeys.add(com.example.sources.OriginalTrackMatcher.dedupeKey(track))
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) {
                interruptedByNetwork = false
                bufferingStallMs = 0L
                ensureNormalVolumeIfNotFading()
            } else {
                equaliserProcessor.resetVisualizer()
            }
            _state.update { it.copy(isPlaying = isPlaying) }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val buffering = playbackState == Player.STATE_BUFFERING
            if (!buffering) {
                bufferingStallMs = 0L
            }
            _state.update {
                if (playbackState == Player.STATE_READY) {
                    consecutiveFailures = 0
                    interruptedByNetwork = false
                    it.copy(isBuffering = false, error = null)
                } else {
                    it.copy(isBuffering = buffering)
                }
            }
            if (playbackState == Player.STATE_READY) {
                // Immediately pre-resolve the next 2 tracks once current track is ready -> zero-gap transitions!
                prefetchUpcomingTracks()
            } else if (playbackState == Player.STATE_ENDED) {
                onTrackEnded()
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (mediaItem == null) return
            if (reason != Player.MEDIA_ITEM_TRANSITION_REASON_AUTO &&
                reason != Player.MEDIA_ITEM_TRANSITION_REASON_SEEK
            ) {
                return
            }
            val transitionedId = mediaItem.mediaId
            val expectedId = stagedNextTrackId
            if (expectedId != null && transitionedId == expectedId) {
                handleZeroGapTransition(transitionedId)
            }
        }

        override fun onTracksChanged(tracks: Tracks) {
            extractHeardFormat(tracks)?.let { fmt ->
                _state.update { it.copy(heardFormat = fmt) }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            handlePlaybackError(error)
        }
    }

    fun handlePlaybackError(error: PlaybackException) {
        if (lastHandledException === error) return
        lastHandledException = error

        val player = exoPlayer
        val failingMediaId = player?.currentMediaItem?.mediaId
        val stagedId = stagedNextTrackId
        val stagedIdx = stagedNextQueueIndex

        // Case 1: Error occurred while advancing to the staged next track in ExoPlayer
        if (failingMediaId != null && stagedId != null && failingMediaId == stagedId) {
            val st = _state.value
            val nextIdx = if (stagedIdx in st.queue.indices && st.queue[stagedIdx].id == stagedId) {
                stagedIdx
            } else {
                st.queue.indexOfFirst { it.id == stagedId }
            }
            if (nextIdx in st.queue.indices) {
                val nextTrack = st.queue[nextIdx]
                clearStagedNextState()
                plannedShuffleNextIndex = -1
                evictStreamCache(nextTrack)
                _state.update {
                    it.copy(
                        currentIndex = nextIdx,
                        positionMs = 0L,
                        durationMs = nextTrack.durationMs,
                        heardFormat = HeardFormat(),
                        activeSource = if (nextTrack.source == SourceOrigin.LOCAL) SourceOrigin.LOCAL else null,
                        isBuffering = true,
                        error = null,
                    )
                }
                persistQueue(st.queue, nextIdx)
                if (nextTrack.source != SourceOrigin.LOCAL) {
                    val now = SystemClock.elapsedRealtime()
                    recoveryState = Triple(nextTrack.id, 1, now)
                    Log.w(TAG, "Transition error (${error.errorCodeName}) advancing to ${nextTrack.id}; re-resolving via alternate source", error)
                    scope.launch {
                        delay(80L)
                        if (_state.value.currentTrack?.id == nextTrack.id) {
                            loadCurrentTrack(
                                autoPlay = true,
                                startPositionMs = 0L,
                                isRecovery = true,
                                preferAlternateSource = isAlternateRetryError(error),
                                bypassCache = true,
                            )
                        }
                    }
                    return
                }
            }
        }

        // Case 2: Mid-song error (HTTP 403/410, IO bad status/connection failed, or PlaybackException)
        val track = _state.value.currentTrack
        if (track != null && track.source != SourceOrigin.LOCAL) {
            val now = SystemClock.elapsedRealtime()
            val last = recoveryState?.takeIf { it.first == track.id && now - it.third < RECOVERY_WINDOW_MS }
            val attempts = last?.second ?: 0
            val resumeMs = player?.currentPosition?.coerceAtLeast(0L) ?: _state.value.positionMs
            val resumePlay = player?.playWhenReady ?: true
            val expiredOrIo = isAlternateRetryError(error)
            val recoverable = isRecoverableStreamError(error)

            // Drop any pre-staged next item that could have triggered a pre-buffer exception
            if (stagedId != null) {
                _state.value.queue.firstOrNull { it.id == stagedId }?.let { evictStreamCache(it) }
                clearStagedNextState()
            }

            if (recoverable && attempts < MAX_RECOVERIES) {
                recoveryState = Triple(track.id, attempts + 1, now)
                interruptedByNetwork = true
                networkResumePositionMs = resumeMs
                bufferingStallMs = 0L
                Log.w(TAG, "Playback error (${error.errorCodeName}) for ${track.id}; automatic retry #${attempts + 1}/$MAX_RECOVERIES at ${resumeMs}ms", error)
                evictStreamCache(track)
                scope.launch {
                    val backoffMs = if (attempts == 0 && expiredOrIo) 60L else if (attempts == 0) 180L else 420L
                    delay(backoffMs)
                    if (_state.value.currentTrack?.id == track.id) {
                        val tryAlternate = expiredOrIo || attempts >= 1
                        loadCurrentTrack(
                            autoPlay = resumePlay,
                            startPositionMs = resumeMs,
                            isRecovery = true,
                            preferAlternateSource = tryAlternate,
                            bypassCache = true,
                        )
                    }
                }
                return
            }

            // Mark for instant auto-resume once mobile/Wi-Fi signal returns
            interruptedByNetwork = true
            networkResumePositionMs = resumeMs
        }

        _state.update {
            it.copy(
                isBuffering = false,
                isPlaying = false,
                error = friendlyError(error),
            )
        }
    }

    init {
        scope.launch {
            val saved = libraryRepository.loadQueue()
            if (saved.isNotEmpty()) {
                val idx = settingsStore.getLastQueueIndex().coerceIn(0, saved.lastIndex)
                _state.update { it.copy(queue = saved, currentIndex = idx) }
            }
        }
        registerNetworkAutoResume()
        startTicker()
    }

    private fun registerNetworkAutoResume() {
        runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
            val req = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(
                req,
                object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) {
                        if (!interruptedByNetwork) return
                        val st = _state.value
                        val track = st.currentTrack ?: return
                        if (track.source == SourceOrigin.LOCAL || st.isPlaying) {
                            interruptedByNetwork = false
                            return
                        }
                        val resumeAt = networkResumePositionMs.coerceAtLeast(st.positionMs)
                        interruptedByNetwork = false
                        recoveryState = null
                        scope.launch {
                            delay(500L)
                            if (_state.value.currentTrack?.id == track.id && !_state.value.isPlaying) {
                                loadCurrentTrack(
                                    autoPlay = true,
                                    startPositionMs = resumeAt,
                                    isRecovery = true,
                                    preferAlternateSource = false,
                                    bypassCache = true,
                                )
                            }
                        }
                    }
                },
            )
        }
    }

    fun ensureConnected(promoteForeground: Boolean = false) {
        if (exoPlayer != null) return
        if (!connecting.compareAndSet(false, true)) return
        scope.launch(Dispatchers.Main) {
            try {
                val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
                mediaController = MediaController.Builder(context, token).buildAsync().await()
            } catch (e: Exception) {
                Log.w(TAG, "Failed to bind PlaybackService MediaController", e)
                mediaController = null
            } finally {
                connecting.set(false)
            }
        }
    }

    fun attachPlayer(player: ExoPlayer) {
        exoPlayer?.removeListener(playerListener)
        exoPlayer = player
        player.addListener(playerListener)
        val speed = _state.value.playbackSpeed
        if (speed != 1.0f) {
            player.setPlaybackParameters(PlaybackParameters(speed))
        }
        ensureNormalVolumeIfNotFading()
    }

    fun detachPlayer() {
        exoPlayer?.removeListener(playerListener)
        exoPlayer = null
        mediaController = null
        equaliserProcessor.resetVisualizer()
    }

    fun playTrack(track: Track, queue: List<Track> = listOf(track), autoRadio: Boolean = true) {
        val list = if (queue.any { it.id == track.id }) queue else listOf(track) + queue
        val idx = list.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        recoveryState = null
        interruptedByNetwork = false
        plannedShuffleNextIndex = -1
        autoRadioTrackIds.clear()
        radioJob?.cancel()
        recordSessionTrack(track)
        activeRadioProfile = smartRadioEngine?.analyzeProfile(track)
        clearStagedNextState()
        _state.update {
            it.copy(
                queue = list,
                currentIndex = idx,
                positionMs = 0L,
                durationMs = track.durationMs,
                heardFormat = HeardFormat(),
                activeSource = if (track.source == SourceOrigin.LOCAL) SourceOrigin.LOCAL else null,
                error = null,
            )
        }
        persistQueue(list, idx)
        loadCurrentTrack(autoPlay = true)
        prefetchUpcomingTracks(force = true)

        if (autoRadio && list.size == 1 && track.source != SourceOrigin.LOCAL) {
            fetchAndAppendRadio(track, jumpToFirstNew = false)
        }
    }

    fun playQueue(tracks: List<Track>, startIndex: Int = 0, shuffleFirst: Boolean = false) {
        if (tracks.isEmpty()) return
        val ordered = if (shuffleFirst) tracks.shuffled() else tracks
        val idx = startIndex.coerceIn(0, ordered.lastIndex)
        recoveryState = null
        interruptedByNetwork = false
        plannedShuffleNextIndex = -1
        autoRadioTrackIds.clear()
        radioJob?.cancel()
        recordSessionTrack(ordered[idx])
        activeRadioProfile = smartRadioEngine?.analyzeProfile(ordered[idx])
        clearStagedNextState()
        _state.update {
            it.copy(
                queue = ordered,
                currentIndex = idx,
                shuffle = if (shuffleFirst) true else it.shuffle,
                positionMs = 0L,
                durationMs = ordered[idx].durationMs,
                heardFormat = HeardFormat(),
                activeSource = if (ordered[idx].source == SourceOrigin.LOCAL) SourceOrigin.LOCAL else null,
                error = null,
            )
        }
        persistQueue(ordered, idx)
        loadCurrentTrack(autoPlay = true)
        prefetchUpcomingTracks(force = true)
    }

    fun togglePlayPause() {
        val st = _state.value
        val player = exoPlayer
        if (player == null) {
            ensureConnected()
            if (st.currentTrack != null) loadCurrentTrack(autoPlay = true)
            return
        }
        val current = st.currentTrack
        if (current != null && (st.error != null || player.mediaItemCount == 0 || player.playbackState == Player.STATE_IDLE)) {
            val hadError = st.error != null
            if (hadError && current.source != SourceOrigin.LOCAL) {
                evictStreamCache(current)
            }
            recoveryState = null
            interruptedByNetwork = false
            loadCurrentTrack(autoPlay = true, startPositionMs = st.positionMs, bypassCache = hadError)
            return
        }
        if (player.isPlaying) {
            interruptedByNetwork = false
            player.pause()
        } else {
            ensureNormalVolumeIfNotFading()
            player.play()
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        _state.update { it.copy(playbackSpeed = clamped) }
        scope.launch(Dispatchers.Main) {
            exoPlayer?.setPlaybackParameters(PlaybackParameters(clamped))
        }
    }

    fun ensureNormalVolumeIfNotFading() {
        val rem = _sleepTimerRemainingMs.value
        val fadingSleep = (_sleepTimerEndOfTrack.value || rem != null) && (rem != null && rem <= SLEEP_FADE_MS)
        if (!fadingSleep) {
            sleepTimerFadeMultiplier = 1f
            exoPlayer?.volume = 1f
        }
    }

    fun setSleepTimerMinutes(minutes: Int) {
        if (minutes <= 0) {
            cancelSleepTimer()
            return
        }
        sleepTimerJob?.cancel()
        sleepTimerFadeMultiplier = 1f
        _sleepTimerEndOfTrack.value = false
        val totalMs = minutes.toLong() * 60_000L
        _sleepTimerRemainingMs.value = totalMs

        sleepTimerJob = scope.launch(Dispatchers.Main) {
            exoPlayer?.volume = 1f
            val deadlineMs = SystemClock.elapsedRealtime() + totalMs
            while (isActive) {
                val remaining = (deadlineMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                _sleepTimerRemainingMs.value = remaining
                if (remaining <= 0L) break
                if (remaining <= SLEEP_FADE_MS) {
                    val frac = (remaining.toFloat() / SLEEP_FADE_MS.toFloat()).coerceIn(0f, 1f)
                    sleepTimerFadeMultiplier = frac
                    exoPlayer?.volume = frac
                    delay(50L)
                } else {
                    if (sleepTimerFadeMultiplier != 1f) {
                        sleepTimerFadeMultiplier = 1f
                        exoPlayer?.volume = 1f
                    }
                    delay(minOf(250L, remaining - SLEEP_FADE_MS))
                }
            }
            completeSleepTimerExpiry()
        }
    }

    fun setSleepTimerEndOfTrack() {
        val track = _state.value.currentTrack
        if (track == null) {
            cancelSleepTimer()
            return
        }
        sleepTimerJob?.cancel()
        sleepTimerFadeMultiplier = 1f
        _sleepTimerEndOfTrack.value = true
        removeStagedNextFromPlayer()

        sleepTimerJob = scope.launch(Dispatchers.Main) {
            exoPlayer?.volume = 1f
            while (isActive) {
                val st = _state.value
                val activeTrack = st.currentTrack
                if (activeTrack == null || activeTrack.id != track.id) {
                    cancelSleepTimer()
                    return@launch
                }
                val player = exoPlayer
                val dur = (player?.duration?.takeIf { it > 0L && it != C.TIME_UNSET } ?: st.durationMs).coerceAtLeast(0L)
                val pos = (player?.currentPosition ?: st.positionMs).coerceAtLeast(0L)
                if (dur > 0L) {
                    val rem = (dur - pos).coerceAtLeast(0L)
                    _sleepTimerRemainingMs.value = rem
                    if (rem <= SLEEP_FADE_MS && dur > SLEEP_FADE_MS + 500L && (player?.isPlaying == true || st.isPlaying)) {
                        val frac = (rem.toFloat() / SLEEP_FADE_MS.toFloat()).coerceIn(0f, 1f)
                        sleepTimerFadeMultiplier = frac
                        player?.volume = frac
                        if (rem <= 80L) {
                            completeSleepTimerExpiry()
                            return@launch
                        }
                        delay(50L)
                    } else {
                        if (sleepTimerFadeMultiplier != 1f) {
                            sleepTimerFadeMultiplier = 1f
                        }
                        delay(250L)
                    }
                } else {
                    _sleepTimerRemainingMs.value = null
                    delay(250L)
                }
            }
        }
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        sleepTimerFadeMultiplier = 1f
        _sleepTimerRemainingMs.value = null
        _sleepTimerEndOfTrack.value = false
        scope.launch(Dispatchers.Main) {
            exoPlayer?.volume = 1f
        }
    }

    private suspend fun completeSleepTimerExpiry() {
        withContext(Dispatchers.Main) {
            sleepTimerFadeMultiplier = 0f
            exoPlayer?.volume = 0f
            interruptedByNetwork = false
            exoPlayer?.pause()
            _state.update { it.copy(isPlaying = false) }
            sleepTimerFadeMultiplier = 1f
            exoPlayer?.volume = 1f
            _sleepTimerRemainingMs.value = null
            _sleepTimerEndOfTrack.value = false
            sleepTimerJob = null
        }
    }

    fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceAtLeast(0L)
        exoPlayer?.seekTo(clamped)
        _state.update { it.copy(positionMs = clamped) }
    }

    fun skipNext(allowRadioFallback: Boolean = true) {
        val st = _state.value
        if (st.queue.isEmpty()) return
        val target = resolveNextTarget(st, allowNewShufflePick = true)
        if (target != null) {
            val (nextIdx, nextTrack) = target
            val player = exoPlayer
            val stagedStream = stagedNextStream
            val streamStillFresh = nextTrack.source == SourceOrigin.LOCAL ||
                (stagedStream != null && isStreamFresh(stagedStream, System.currentTimeMillis()))
            // If the exact next track is ALREADY staged in ExoPlayer, seek directly for instant 0ms skip!
            if (player != null &&
                streamStillFresh &&
                stagedNextTrackId == nextTrack.id &&
                stagedNextQueueIndex == nextIdx &&
                player.currentMediaItemIndex + 1 < player.mediaItemCount &&
                player.getMediaItemAt(player.currentMediaItemIndex + 1).mediaId == nextTrack.id
            ) {
                player.seekToNextMediaItem()
                player.play()
                return
            }
            selectQueueIndex(nextIdx)
            return
        }
        val current = st.currentTrack ?: return
        if (allowRadioFallback && current.source != SourceOrigin.LOCAL) {
            fetchAndAppendRadio(current, jumpToFirstNew = true)
        }
    }

    fun skipPrevious(fromExternalControl: Boolean = false) {
        val st = _state.value
        if (st.queue.isEmpty()) return
        val restartThreshold = if (fromExternalControl) 4500L else 3500L
        if (st.positionMs > restartThreshold || (st.currentIndex == 0 && st.repeatMode != RepeatMode.ALL)) {
            seekTo(0L)
            exoPlayer?.play()
            return
        }
        val prevIdx = when {
            st.currentIndex > 0 -> st.currentIndex - 1
            st.repeatMode == RepeatMode.ALL -> st.queue.lastIndex
            else -> 0
        }
        selectQueueIndex(prevIdx)
    }

    fun selectQueueIndex(index: Int) {
        val st = _state.value
        if (index !in st.queue.indices) return
        recoveryState = null
        interruptedByNetwork = false
        plannedShuffleNextIndex = -1
        clearStagedNextState()
        val target = st.queue[index]
        recordSessionTrack(target)

        val wasAutoRadioTrack = autoRadioTrackIds.remove(target.id)
        val newProfile = smartRadioEngine?.analyzeProfile(target)
        val vibeChanged = !wasAutoRadioTrack &&
            newProfile != null &&
            newProfile.differsSignificantlyFrom(activeRadioProfile)

        val updatedQueue = if (vibeChanged && index + 1 < st.queue.size) {
            val head = st.queue.subList(0, index + 1)
            val tailKept = st.queue.subList(index + 1, st.queue.size).filter { cand ->
                val isStaleRadio = cand.id in autoRadioTrackIds
                if (isStaleRadio) autoRadioTrackIds.remove(cand.id)
                !isStaleRadio
            }
            head + tailKept
        } else {
            st.queue
        }
        if (!wasAutoRadioTrack || activeRadioProfile == null) {
            activeRadioProfile = newProfile
        }

        _state.update {
            it.copy(
                queue = updatedQueue,
                currentIndex = index,
                positionMs = 0L,
                durationMs = target.durationMs,
                heardFormat = HeardFormat(),
                activeSource = if (target.source == SourceOrigin.LOCAL) SourceOrigin.LOCAL else null,
                error = null,
            )
        }
        persistQueue(updatedQueue, index)
        loadCurrentTrack(autoPlay = true)
        if (vibeChanged && target.source != SourceOrigin.LOCAL && index == updatedQueue.lastIndex) {
            fetchAndAppendRadio(target, jumpToFirstNew = false)
        } else {
            prefetchUpcomingTracks(force = true)
        }
    }

    fun toggleShuffle() {
        plannedShuffleNextIndex = -1
        _state.update { it.copy(shuffle = !it.shuffle) }
        onQueueTopologyChanged()
    }

    fun cycleRepeat() {
        _state.update {
            val next = when (it.repeatMode) {
                RepeatMode.OFF -> RepeatMode.ALL
                RepeatMode.ALL -> RepeatMode.ONE
                RepeatMode.ONE -> RepeatMode.OFF
            }
            it.copy(repeatMode = next)
        }
        onQueueTopologyChanged()
    }

    fun playNext(track: Track) {
        val st = _state.value
        if (st.queue.isEmpty()) {
            playTrack(track)
            return
        }
        val insertAt = (st.currentIndex + 1).coerceIn(0, st.queue.size)
        val updated = st.queue.toMutableList().apply { add(insertAt, track) }
        plannedShuffleNextIndex = -1
        _state.update { it.copy(queue = updated) }
        persistQueue(updated, st.currentIndex)
        onQueueTopologyChanged()
    }

    fun addToQueue(track: Track) {
        val st = _state.value
        if (st.queue.isEmpty()) {
            playTrack(track)
            return
        }
        val updated = st.queue + track
        _state.update { it.copy(queue = updated) }
        persistQueue(updated, st.currentIndex)
        onQueueTopologyChanged()
    }

    fun removeFromQueue(index: Int) {
        val st = _state.value
        if (index !in st.queue.indices) return
        val updated = st.queue.toMutableList().apply { removeAt(index) }
        if (updated.isEmpty()) {
            clearStagedNextState()
            plannedShuffleNextIndex = -1
            exoPlayer?.stop()
            exoPlayer?.clearMediaItems()
            equaliserProcessor.resetVisualizer()
            _state.update { PlaybackState() }
            persistQueue(emptyList(), -1)
            return
        }
        val newIndex = when {
            index < st.currentIndex -> st.currentIndex - 1
            index == st.currentIndex -> index.coerceAtMost(updated.lastIndex)
            else -> st.currentIndex
        }
        val wasCurrent = index == st.currentIndex
        plannedShuffleNextIndex = -1
        _state.update { it.copy(queue = updated, currentIndex = newIndex) }
        persistQueue(updated, newIndex)
        if (wasCurrent) {
            clearStagedNextState()
            loadCurrentTrack(autoPlay = st.isPlaying)
            prefetchUpcomingTracks(force = true)
        } else {
            onQueueTopologyChanged()
        }
    }

    fun moveQueueItem(from: Int, to: Int) {
        val st = _state.value
        if (from !in st.queue.indices || to !in st.queue.indices || from == to) return
        val updated = st.queue.toMutableList()
        val moved = updated.removeAt(from)
        updated.add(to, moved)
        val newCurrent = when {
            st.currentIndex == from -> to
            from < st.currentIndex && to >= st.currentIndex -> st.currentIndex - 1
            from > st.currentIndex && to <= st.currentIndex -> st.currentIndex + 1
            else -> st.currentIndex
        }
        plannedShuffleNextIndex = -1
        _state.update { it.copy(queue = updated, currentIndex = newCurrent) }
        persistQueue(updated, newCurrent)
        onQueueTopologyChanged()
    }

    fun clearQueue() {
        interruptedByNetwork = false
        plannedShuffleNextIndex = -1
        autoRadioTrackIds.clear()
        activeRadioProfile = null
        radioJob?.cancel()
        clearStagedNextState()
        exoPlayer?.stop()
        exoPlayer?.clearMediaItems()
        equaliserProcessor.resetVisualizer()
        _state.update { PlaybackState() }
        persistQueue(emptyList(), -1)
    }

    fun startRadio(track: Track) {
        playTrack(track, queue = listOf(track), autoRadio = true)
    }

    /**
     * Builds a curated, vibe-, language-, and era-matched Up Next Radio via [SmartRadioEngine]
     * (JioSaavn recommendations + YouTube Music AutoMix + targeted mood/era queries, with
     * strict language/era scoring, session deduplication, and artist diversity).
     */
    private fun fetchAndAppendRadio(seedTrack: Track, jumpToFirstNew: Boolean) {
        radioJob?.cancel()
        radioJob = scope.launch(Dispatchers.IO) {
            if (jumpToFirstNew) {
                _state.update { it.copy(isBuffering = true) }
            }
            recordSessionTrack(seedTrack)
            activeRadioProfile = smartRadioEngine?.analyzeProfile(seedTrack)

            val queueSnapshot = _state.value.queue
            val existingIds = queueSnapshot.map { it.id }.toSet()
            val radio = if (smartRadioEngine != null) {
                smartRadioEngine.generateAutoplayTracks(
                    seedTrack = seedTrack,
                    sessionPlayedIds = sessionPlayedIds.toSet(),
                    sessionPlayedKeys = sessionPlayedKeys.toSet(),
                    queueExistingIds = existingIds,
                    limit = 24,
                )
            } else {
                coroutineScope {
                    val ytDef = async { ytMusicClient.upNextRadio(seedTrack.id) }
                    val saavnRecDef = async { saavnClient.recommendationsByQuery(seedTrack.title, seedTrack.artistText) }
                    val combined = (ytDef.await() + saavnRecDef.await())
                    val seenIds = existingIds.toHashSet()
                    val seenKeys = queueSnapshot.map { com.example.sources.OriginalTrackMatcher.dedupeKey(it) }.toHashSet()
                    combined.filter { cand ->
                        seenIds.add(cand.id) && seenKeys.add(com.example.sources.OriginalTrackMatcher.dedupeKey(cand))
                    }.take(24)
                }
            }

            if (radio.isNotEmpty()) {
                var targetIdx = -1
                _state.update { st ->
                    if (st.currentTrack?.id == seedTrack.id) {
                        val dedupeIds = st.queue.map { it.id }.toHashSet()
                        val filteredNew = radio.filter { dedupeIds.add(it.id) }
                        if (filteredNew.isEmpty()) return@update st
                        autoRadioTrackIds.addAll(filteredNew.map { it.id })
                        val firstNewIndex = st.queue.size
                        val extended = st.queue + filteredNew
                        if (jumpToFirstNew) targetIdx = firstNewIndex
                        persistQueue(extended, if (jumpToFirstNew) firstNewIndex else st.currentIndex)
                        st.copy(queue = extended)
                    } else {
                        st
                    }
                }
                if (jumpToFirstNew && targetIdx >= 0) {
                    selectQueueIndex(targetIdx)
                } else {
                    // Warm the next 2 tracks in the newly appended radio right away!
                    onQueueTopologyChanged()
                }
            } else if (jumpToFirstNew) {
                _state.update { it.copy(isBuffering = false) }
            }
        }
    }

    private fun onTrackEnded() {
        if (_sleepTimerEndOfTrack.value) {
            sleepTimerJob?.cancel()
            sleepTimerJob = null
            sleepTimerFadeMultiplier = 1f
            _sleepTimerRemainingMs.value = null
            _sleepTimerEndOfTrack.value = false
            exoPlayer?.let { p ->
                p.pause()
                p.seekTo(0L)
                p.volume = 1f
            }
            _state.update { it.copy(isPlaying = false, positionMs = 0L) }
            return
        }
        val st = _state.value
        if (st.repeatMode == RepeatMode.ONE) {
            exoPlayer?.seekTo(0L)
            exoPlayer?.play()
            return
        }
        skipNext(allowRadioFallback = true)
    }

    private fun loadCurrentTrack(
        autoPlay: Boolean,
        startPositionMs: Long = 0L,
        isRecovery: Boolean = false,
        preferAlternateSource: Boolean = false,
        bypassCache: Boolean = false,
    ) {
        val track = _state.value.currentTrack ?: return
        loadJob?.cancel()
        stageNextJob?.cancel()
        clearStagedNextState()
        ensureConnected(promoteForeground = autoPlay)
        if (!isRecovery) {
            playedAccumulatedMs = 0L
            lastRecordedTrackId = null
            prefetchedForTrackId = null
            bufferingStallMs = 0L
            stallRecoveryTrackId = null
            sponsorFetchJob?.cancel()
            sponsorSegmentsTrackId = null
            activeSponsorSegments = emptyList()
            skippedSponsorSegments.clear()
        }

        loadJob = scope.launch {
            _state.update { it.copy(isBuffering = true, error = null) }

            var attempts = 0
            while (exoPlayer == null && attempts < 40) {
                if (attempts == 10 || attempts == 25) ensureConnected()
                delay(80)
                attempts++
            }
            val player = exoPlayer
            if (player == null) {
                _state.update { it.copy(isBuffering = false, error = "Audio service starting… tap play again") }
                return@launch
            }

            val metadata = buildMediaMetadata(track)

            // 1. Offline downloaded file takes highest priority (instant zero-network playback)
            val offlineFile = offlineDownloadManager.getOfflineFile(track.id)
            if (offlineFile != null) {
                val offlineItem = MediaItem.Builder()
                    .setMediaId(track.id)
                    .setUri(Uri.fromFile(offlineFile))
                    .setMediaMetadata(metadata)
                    .build()
                val extractors = DefaultExtractorsFactory().setConstantBitrateSeekingEnabled(true)
                val offlineSource = ProgressiveMediaSource.Factory(DefaultDataSource.Factory(context), extractors)
                    .createMediaSource(offlineItem)
                _state.update { it.copy(activeSource = SourceOrigin.LOCAL) }
                withContext(Dispatchers.Main) {
                    if (_state.value.currentTrack?.id != track.id) return@withContext
                    ensureNormalVolumeIfNotFading()
                    player.setMediaSource(offlineSource, startPositionMs)
                    player.prepare()
                    if (autoPlay) player.play()
                }
                if (track.source == SourceOrigin.YTMUSIC) {
                    refreshSponsorSegmentsIfNeeded(track, SourceOrigin.YTMUSIC)
                }
                prefetchUpcomingTracks()
                return@launch
            }

            val localOrUri = track.localUri?.takeIf { it.isNotBlank() }
            val isDirectLocalUri = track.source == SourceOrigin.LOCAL ||
                localOrUri?.startsWith("content://") == true ||
                localOrUri?.startsWith("file://") == true
            if (isDirectLocalUri && localOrUri != null) {
                val item = MediaItem.Builder()
                    .setMediaId(track.id)
                    .setUri(Uri.parse(localOrUri))
                    .setMediaMetadata(metadata)
                    .build()
                val extractors = DefaultExtractorsFactory().setConstantBitrateSeekingEnabled(true)
                val localSource = ProgressiveMediaSource.Factory(DefaultDataSource.Factory(context), extractors)
                    .createMediaSource(item)
                _state.update { it.copy(activeSource = SourceOrigin.LOCAL) }
                withContext(Dispatchers.Main) {
                    if (_state.value.currentTrack?.id != track.id) return@withContext
                    ensureNormalVolumeIfNotFading()
                    player.setMediaSource(localSource, startPositionMs)
                    player.prepare()
                    if (autoPlay) player.play()
                }
                prefetchUpcomingTracks()
                return@launch
            }

            val s = settingsStore.state.value
            val dataSaver = s.dataSaver
            val audioQuality = effectiveAudioQuality(dataSaver, s.audioQuality)
            // Bounded resolution budget covering YT waterfall + strict cross-source verification
            val stream = withTimeoutOrNull(14_000L) {
                resolveStreamWithCrossFallback(
                    track = track,
                    dataSaver = dataSaver,
                    audioQuality = audioQuality,
                    preferAlternateSource = preferAlternateSource,
                    bypassCache = bypassCache,
                )
            }

            if (stream == null) {
                interruptedByNetwork = true
                networkResumePositionMs = startPositionMs
                val st = _state.value
                val hasNext = st.queue.size > 1 && (st.currentIndex + 1 < st.queue.size || st.repeatMode == RepeatMode.ALL)
                if (autoPlay && hasNext && consecutiveFailures < MAX_CONSECUTIVE_SKIPS) {
                    consecutiveFailures++
                    Log.w(TAG, "Stream unavailable for ${track.id}; skipping to next track ($consecutiveFailures/$MAX_CONSECUTIVE_SKIPS)")
                    skipNext(allowRadioFallback = true)
                    return@launch
                }
                consecutiveFailures = 0
                _state.update {
                    it.copy(
                        isBuffering = false,
                        isPlaying = false,
                        error = "Unable to stream \"${track.title}\" right now. Tap play to retry.",
                    )
                }
                return@launch
            }

            val resolvedSource = stream.resolvedSource ?: track.source
            val mediaSource = buildMediaSource(track.id, stream, metadata)

            withContext(Dispatchers.Main) {
                if (_state.value.currentTrack?.id != track.id) return@withContext
                ensureNormalVolumeIfNotFading()
                if (startPositionMs > 0L) {
                    player.setMediaSource(mediaSource, startPositionMs)
                } else {
                    player.setMediaSource(mediaSource)
                }
                player.prepare()
                if (autoPlay) player.play()
            }

            val inferredFormat = heardFormatFromStream(stream)
            _state.update { st ->
                if (st.currentTrack?.id != track.id) {
                    st
                } else {
                    st.copy(
                        activeSource = resolvedSource,
                        heardFormat = if (!st.heardFormat.isKnown && inferredFormat.isKnown) inferredFormat else st.heardFormat,
                    )
                }
            }
            refreshSponsorSegmentsIfNeeded(track, resolvedSource)
            // Start lookahead pre-resolve of next 2 tracks immediately
            prefetchUpcomingTracks()
        }
    }

    suspend fun resolveStreamForDownload(track: Track): PlayableStream? {
        val s = settingsStore.state.value
        val quality = effectiveAudioQuality(s.dataSaver, s.audioQuality)
        val isExternal = com.example.sources.MultiSourceClient.isExternalCatalogId(track.id)
        val primary = withTimeoutOrNull(15_000L) {
            resolveStreamWithCrossFallback(
                track = track,
                dataSaver = s.dataSaver,
                audioQuality = quality,
                preferAlternateSource = false,
                bypassCache = false,
            )
        }
        if (primary != null && primary.manifest == StreamManifest.NONE && primary.url.isNotBlank()) {
            return primary
        }
        // If primary returned HLS (not directly downloadable), re-resolve progressive direct stream in strict order
        if (track.source == SourceOrigin.YTMUSIC && !isExternal) {
            val ytDirect = withTimeoutOrNull(8_000L) {
                runCatching {
                    ytStreamResolver.resolve(track.id, s.dataSaver, bypassCache = true, audioQuality = quality)
                }.getOrNull()
            }
            if (ytDirect != null && ytDirect.manifest == StreamManifest.NONE) return ytDirect
        }
        val saavnFallback = withTimeoutOrNull(5_000L) {
            runCatching {
                saavnClient.resolveByQuery(
                    title = track.title,
                    artist = track.artistText,
                    durationMs = track.durationMs,
                    dataSaver = s.dataSaver,
                    bypassCache = false,
                    audioQuality = quality,
                    targetAlbum = track.albumTitle,
                )
            }.getOrNull()
        }
        if (saavnFallback != null && saavnFallback.manifest == StreamManifest.NONE) return saavnFallback
        return null
    }

    private fun refreshSponsorSegmentsIfNeeded(track: Track, resolvedSource: SourceOrigin) {
        sponsorFetchJob?.cancel()
        activeSponsorSegments = emptyList()
        skippedSponsorSegments.clear()
        sponsorSegmentsTrackId = track.id

        val s = settingsStore.state.value
        if (!s.sponsorBlockEnabled || !sponsorBlockClient.isFeatureEnabled()) return
        if (resolvedSource != SourceOrigin.YTMUSIC) return
        if (com.example.sources.MultiSourceClient.isExternalCatalogId(track.id)) return

        sponsorFetchJob = scope.launch(Dispatchers.IO) {
            val segments = sponsorBlockClient.fetchSkipSegments(track.id)
            if (segments.isNotEmpty() &&
                sponsorSegmentsTrackId == track.id &&
                _state.value.currentTrack?.id == track.id
            ) {
                activeSponsorSegments = segments
            }
        }
    }

    private fun buildMediaMetadata(track: Track): MediaMetadata = MediaMetadata.Builder()
        .setTitle(track.title)
        .setArtist(track.artistText)
        .setAlbumTitle(track.albumTitle)
        .apply {
            track.artworkUrl?.let { setArtworkUri(Uri.parse(it)) }
        }
        .build()

    private fun heardFormatFromStream(stream: PlayableStream): HeardFormat {
        if (stream.bitrateBps <= 0 && stream.sampleRateHz <= 0) return HeardFormat()
        val codecHint = (stream.codec ?: stream.mimeType).orEmpty()
        val codec = when {
            codecHint.contains("opus", true) -> "OPUS"
            codecHint.contains("mp4a", true) || codecHint.contains("aac", true) || codecHint.contains("mp4", true) -> "AAC"
            codecHint.contains("flac", true) -> "FLAC"
            stream.manifest == StreamManifest.HLS -> "HLS"
            else -> "AUDIO"
        }
        return HeardFormat(
            codec = codec,
            sampleRateHz = stream.sampleRateHz,
            bitrateBps = stream.bitrateBps,
            isLossless = codec == "FLAC",
        )
    }

    private fun isStreamFresh(stream: PlayableStream, nowMs: Long, resolvedAtMs: Long = nowMs): Boolean {
        val maxAge = if (stream.resolvedSource == SourceOrigin.SAAVN) MAX_SAAVN_CACHE_AGE_MS else MAX_YT_CACHE_AGE_MS
        val ageOk = nowMs - resolvedAtMs < maxAge
        val expiryOk = nowMs < stream.expiresAtMs - STREAM_EXPIRY_SAFETY_MS
        return ageOk && expiryOk
    }

    private fun effectiveAudioQuality(dataSaver: Boolean, audioQuality: String): String =
        if (dataSaver) "low" else audioQuality

    private fun getFreshCachedStream(trackId: String, dataSaver: Boolean, audioQuality: String): PlayableStream? {
        val cached = resolvedStreamCache[trackId] ?: return null
        if (cached.dataSaver != dataSaver || cached.audioQuality != audioQuality) return null
        val nowMs = System.currentTimeMillis()
        return if (isStreamFresh(cached.stream, nowMs, cached.resolvedAtMs)) {
            cached.stream
        } else {
            resolvedStreamCache.remove(trackId)
            null
        }
    }

    private fun cacheResolvedStream(
        trackId: String,
        stream: PlayableStream,
        dataSaver: Boolean,
        audioQuality: String,
    ) {
        resolvedStreamCache[trackId] = CachedResolution(
            stream = stream,
            resolvedAtMs = System.currentTimeMillis(),
            dataSaver = dataSaver,
            audioQuality = audioQuality,
        )
    }

    private fun evictStreamCache(track: Track) {
        resolvedStreamCache.remove(track.id)
        saavnClient.invalidateCachedStream(track.id, track.title, track.artistText)
        ytStreamResolver.invalidate(track.id)
    }

    private fun isExpiredOrForbiddenHttpError(error: PlaybackException): Boolean {
        var cur: Throwable? = error
        while (cur != null) {
            if (cur is HttpDataSource.InvalidResponseCodeException &&
                (cur.responseCode == 403 || cur.responseCode == 410)
            ) {
                return true
            }
            cur = cur.cause
        }
        return false
    }

    private fun isAlternateRetryError(error: PlaybackException): Boolean {
        if (isExpiredOrForbiddenHttpError(error)) return true
        return error.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ||
            error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
            error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT
    }

    private fun isRecoverableStreamError(error: PlaybackException): Boolean {
        if (isExpiredOrForbiddenHttpError(error)) return true
        return when (error.errorCode) {
            PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
            PlaybackException.ERROR_CODE_IO_UNSPECIFIED -> true
            else -> true
        }
    }

    /**
     * Alya Beat / AKARI Source-Exact Stream Resolver with timestamped cache:
     * 1. YouTube / YouTube Music tracks (`videoId`): ALWAYS resolves the exact YouTube `videoId`
     *    stream FIRST via [YtStreamResolver] (`ANDROID_VR` -> `IOS` -> `TVHTML5` -> Piped/Invidious).
     *    Only if ALL YouTube resolvers fail for that `videoId`, falls back to strict
     *    [SaavnClient.resolveByQuery] + [com.example.sources.OriginalTrackMatcher] verification.
     * 2. Deezer (`dz:`) / Apple Music (`am:`) external catalog tracks: resolves YouTube Music
     *    (`"<title> <artist> official audio"` / Topic) IN PARALLEL with strict JioSaavn verification.
     * 3. JioSaavn tracks: resolves direct JioSaavn track stream FIRST, falling back to strict YT search.
     */
    private suspend fun resolveStreamWithCrossFallback(
        track: Track,
        dataSaver: Boolean,
        audioQuality: String,
        preferAlternateSource: Boolean,
        bypassCache: Boolean = false,
    ): PlayableStream? = coroutineScope {
        if (!bypassCache && !preferAlternateSource) {
            getFreshCachedStream(track.id, dataSaver, audioQuality)?.let { return@coroutineScope it }
        } else if (bypassCache) {
            resolvedStreamCache.remove(track.id)
        }

        val isExternal = com.example.sources.MultiSourceClient.isExternalCatalogId(track.id)

        fun tag(stream: PlayableStream, defaultOrigin: SourceOrigin): PlayableStream =
            if (stream.resolvedSource == null) stream.copy(resolvedSource = defaultOrigin) else stream

        if (multiSourceClient != null) {
            val resolved = multiSourceClient.resolvePlaybackStream(
                track = track,
                dataSaver = dataSaver,
                audioQuality = audioQuality,
                preferAlternateSource = preferAlternateSource,
                bypassCache = bypassCache,
                secondaryQueryFallback = {
                    resolveViaYoutubeQuery(
                        title = track.title,
                        artist = track.artistText,
                        durationMs = track.durationMs,
                        dataSaver = dataSaver,
                        audioQuality = audioQuality,
                        excludeId = if (!isExternal && track.source != SourceOrigin.SAAVN) track.id else null,
                        preferOfficialAudio = true,
                        targetAlbum = track.albumTitle,
                        bypassCache = bypassCache,
                    )
                },
            )
            if (resolved != null) {
                val tagged = tag(resolved, track.source)
                cacheResolvedStream(track.id, tagged, dataSaver, audioQuality)
                return@coroutineScope tagged
            }
            return@coroutineScope null
        }

        if (isExternal) {
            // Deezer (dz:) / Apple Music (am:): race YouTube Official Audio + strict JioSaavn in parallel
            val winner = kotlinx.coroutines.CompletableDeferred<PlayableStream?>()
            val remaining = java.util.concurrent.atomic.AtomicInteger(2)

            val ytJob = launch(Dispatchers.IO) {
                val res = withTimeoutOrNull(8_500L) {
                    runCatching {
                        resolveViaYoutubeQuery(
                            title = track.title,
                            artist = track.artistText,
                            durationMs = track.durationMs,
                            dataSaver = dataSaver,
                            audioQuality = audioQuality,
                            preferOfficialAudio = true,
                            targetAlbum = track.albumTitle,
                            bypassCache = bypassCache,
                        )
                    }.getOrNull()
                }?.let { tag(it, SourceOrigin.YTMUSIC) }
                if (res != null) {
                    winner.complete(res)
                } else if (remaining.decrementAndGet() == 0) {
                    winner.complete(null)
                }
            }

            val saavnJob = launch(Dispatchers.IO) {
                val res = withTimeoutOrNull(6_000L) {
                    runCatching {
                        saavnClient.resolveByQuery(
                            title = track.title,
                            artist = track.artistText,
                            durationMs = track.durationMs,
                            dataSaver = dataSaver,
                            bypassCache = bypassCache,
                            audioQuality = audioQuality,
                            targetAlbum = track.albumTitle,
                        )
                    }.getOrNull()
                }?.let { tag(it, SourceOrigin.SAAVN) }
                if (res != null) {
                    winner.complete(res)
                } else if (remaining.decrementAndGet() == 0) {
                    winner.complete(null)
                }
            }

            val resolved = winner.await()
            ytJob.cancel()
            saavnJob.cancel()
            if (resolved != null) {
                cacheResolvedStream(track.id, resolved, dataSaver, audioQuality)
                return@coroutineScope resolved
            }
            return@coroutineScope null
        }

        if (track.source == SourceOrigin.SAAVN) {
            if (!preferAlternateSource) {
                val saavnDirect = withTimeoutOrNull(5_000L) {
                    runCatching {
                        saavnClient.resolveStream(track.id, dataSaver, bypassCache = bypassCache, audioQuality = audioQuality)
                    }.getOrNull()
                }
                if (saavnDirect != null) {
                    val tagged = tag(saavnDirect, SourceOrigin.SAAVN)
                    cacheResolvedStream(track.id, tagged, dataSaver, audioQuality)
                    return@coroutineScope tagged
                }
            }

            val ytAlt = withTimeoutOrNull(8_500L) {
                runCatching {
                    resolveViaYoutubeQuery(
                        title = track.title,
                        artist = track.artistText,
                        durationMs = track.durationMs,
                        dataSaver = dataSaver,
                        audioQuality = audioQuality,
                        preferOfficialAudio = true,
                        targetAlbum = track.albumTitle,
                        bypassCache = bypassCache,
                    )
                }.getOrNull()
            }
            if (ytAlt != null) {
                val tagged = tag(ytAlt, SourceOrigin.YTMUSIC)
                cacheResolvedStream(track.id, tagged, dataSaver, audioQuality)
                return@coroutineScope tagged
            }

            if (preferAlternateSource) {
                val saavnRetry = withTimeoutOrNull(5_000L) {
                    runCatching {
                        saavnClient.resolveStream(track.id, dataSaver, bypassCache = true, audioQuality = audioQuality)
                    }.getOrNull()
                }
                if (saavnRetry != null) {
                    val tagged = tag(saavnRetry, SourceOrigin.SAAVN)
                    cacheResolvedStream(track.id, tagged, dataSaver, audioQuality)
                    return@coroutineScope tagged
                }
            }
            return@coroutineScope null
        }

        // YouTube / YouTube Music track (exact videoId): ALWAYS resolve direct videoId stream FIRST
        if (!preferAlternateSource) {
            val ytDirect = withTimeoutOrNull(10_500L) {
                runCatching {
                    ytStreamResolver.resolve(track.id, dataSaver, bypassCache = bypassCache, audioQuality = audioQuality)
                }.getOrNull()
            }
            if (ytDirect != null) {
                val tagged = tag(ytDirect, SourceOrigin.YTMUSIC)
                cacheResolvedStream(track.id, tagged, dataSaver, audioQuality)
                return@coroutineScope tagged
            }
        } else {
            // During error recovery (`preferAlternateSource = true`): try another verified client/alternate YT upload or strict JioSaavn
            val ytRecovered = withTimeoutOrNull(6_500L) {
                runCatching {
                    ytStreamResolver.resolve(track.id, dataSaver, bypassCache = true, audioQuality = audioQuality)
                }.getOrNull()
            }
            if (ytRecovered != null) {
                val tagged = tag(ytRecovered, SourceOrigin.YTMUSIC)
                cacheResolvedStream(track.id, tagged, dataSaver, audioQuality)
                return@coroutineScope tagged
            }
        }

        // ALL YouTube videoId resolvers failed -> fall back ONLY to strictly verified original-vocal JioSaavn match
        val saavnStrict = withTimeoutOrNull(4_500L) {
            runCatching {
                saavnClient.resolveByQuery(
                    title = track.title,
                    artist = track.artistText,
                    durationMs = track.durationMs,
                    dataSaver = dataSaver,
                    bypassCache = bypassCache,
                    audioQuality = audioQuality,
                    targetAlbum = track.albumTitle,
                )
            }.getOrNull()
        }
        if (saavnStrict != null) {
            val tagged = tag(saavnStrict, SourceOrigin.SAAVN)
            cacheResolvedStream(track.id, tagged, dataSaver, audioQuality)
            return@coroutineScope tagged
        }

        // Optional alternate official YouTube Music upload of the exact same verified original track
        val ytByQuery = withTimeoutOrNull(6_500L) {
            runCatching {
                resolveViaYoutubeQuery(
                    title = track.title,
                    artist = track.artistText,
                    durationMs = track.durationMs,
                    dataSaver = dataSaver,
                    audioQuality = audioQuality,
                    excludeId = track.id,
                    preferOfficialAudio = true,
                    targetAlbum = track.albumTitle,
                    bypassCache = bypassCache,
                )
            }.getOrNull()
        }
        if (ytByQuery != null) {
            val tagged = tag(ytByQuery, SourceOrigin.YTMUSIC)
            cacheResolvedStream(track.id, tagged, dataSaver, audioQuality)
            return@coroutineScope tagged
        }

        null
    }

    private suspend fun resolveViaYoutubeQuery(
        title: String,
        artist: String,
        durationMs: Long,
        dataSaver: Boolean,
        audioQuality: String,
        excludeId: String? = null,
        preferOfficialAudio: Boolean = false,
        targetAlbum: String? = null,
        bypassCache: Boolean = false,
    ): PlayableStream? = coroutineScope {
        val cleanTitle = com.example.sources.OriginalTrackMatcher.normalizeTitle(title).ifBlank { title.trim() }
        val primaryArtist = com.example.sources.OriginalTrackMatcher.extractPrimaryArtist(artist)
        val baseQuery = listOf(cleanTitle, primaryArtist)
            .filter { it.isNotBlank() && !it.equals("Unknown Artist", ignoreCase = true) && !it.equals("YouTube", ignoreCase = true) }
            .joinToString(" ")
            .trim()
            .ifBlank { title.trim() }
        if (baseQuery.isBlank()) return@coroutineScope null

        val triedIds = HashSet<String>().apply { if (excludeId != null) add(excludeId) }
        val ytmQuery = if (preferOfficialAudio) "$baseQuery official audio" else baseQuery
        val webQuery = if (preferOfficialAudio) "$baseQuery official audio" else "$baseQuery audio"

        val ytmDeferred = async(Dispatchers.IO) {
            ytMusicClient.search(baseQuery, SearchFilter.SONGS)
                .shelves.flatMap { it.items }
                .filterIsInstance<ShelfItem.SongItem>()
                .map { it.track }
        }
        val ytmOfficialDeferred = async(Dispatchers.IO) {
            if (preferOfficialAudio && ytmQuery != baseQuery) {
                ytMusicClient.search(ytmQuery, SearchFilter.SONGS)
                    .shelves.flatMap { it.items }
                    .filterIsInstance<ShelfItem.SongItem>()
                    .map { it.track }
            } else {
                emptyList()
            }
        }
        val ytWebDeferred = async(Dispatchers.IO) {
            ytMusicClient.youtubeSearch(webQuery, limit = 8)
        }

        val combined = (ytmDeferred.await() + ytmOfficialDeferred.await() + ytWebDeferred.await())
            .filter { triedIds.add(it.id) }

        val ranked = com.example.sources.OriginalTrackMatcher.rankOriginals(
            candidates = combined,
            targetTitle = title,
            targetArtist = artist,
            targetDurationMs = durationMs,
            targetAlbum = targetAlbum,
        )

        // Never fall back to unverified artist/duration mismatches or instrumental/BGM variants
        for (cand in ranked.take(3)) {
            withTimeoutOrNull(6_000L) {
                ytStreamResolver.resolve(cand.id, dataSaver, bypassCache = bypassCache, audioQuality = audioQuality)
            }?.let { return@coroutineScope it }
        }
        null
    }

    private fun buildMediaSource(
        mediaId: String,
        stream: PlayableStream,
        metadata: MediaMetadata,
    ): androidx.media3.exoplayer.source.MediaSource {
        val isLocalUri = stream.isLocal ||
            stream.url.startsWith("content://") ||
            stream.url.startsWith("file://")
        if (isLocalUri) {
            val localItem = MediaItem.Builder()
                .setMediaId(mediaId)
                .setUri(Uri.parse(stream.url))
                .setMediaMetadata(metadata)
                .build()
            val extractors = DefaultExtractorsFactory().setConstantBitrateSeekingEnabled(true)
            return ProgressiveMediaSource.Factory(DefaultDataSource.Factory(context), extractors)
                .createMediaSource(localItem)
        }

        val userAgent = stream.headers["User-Agent"]?.takeIf { it.isNotBlank() } ?: MEDIA3_USER_AGENT
        val extraProps = stream.headers.filterKeys { !it.equals("User-Agent", ignoreCase = true) }
        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(userAgent)
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(15_000)
            .apply {
                if (extraProps.isNotEmpty()) {
                    setDefaultRequestProperties(extraProps)
                }
            }
        val upstreamFactory = DefaultDataSource.Factory(context, httpFactory)
        val loadErrorPolicy = DefaultLoadErrorHandlingPolicy(6)

        return when (stream.manifest) {
            StreamManifest.HLS -> {
                val item = MediaItem.Builder()
                    .setMediaId(mediaId)
                    .setUri(stream.url)
                    .setMimeType(MimeTypes.APPLICATION_M3U8)
                    .setMediaMetadata(metadata)
                    .build()
                HlsMediaSource.Factory(upstreamFactory)
                    .setLoadErrorHandlingPolicy(loadErrorPolicy)
                    .createMediaSource(item)
            }
            StreamManifest.DASH -> {
                val item = MediaItem.Builder()
                    .setMediaId(mediaId)
                    .setUri(stream.url)
                    .setMimeType(MimeTypes.APPLICATION_MPD)
                    .setMediaMetadata(metadata)
                    .build()
                DashMediaSource.Factory(upstreamFactory)
                    .setLoadErrorHandlingPolicy(loadErrorPolicy)
                    .createMediaSource(item)
            }
            StreamManifest.NONE -> {
                // Disk-backed CacheDataSource absorbs 5G/4G signal dropouts and makes replays instant!
                val cacheEnabled = EclipseRemoteManager.isFeatureEnabled("audio_cache_enabled", true)
                val dataFactory = if (cacheEnabled) {
                    CacheDataSource.Factory()
                        .setCache(audioCache)
                        .setUpstreamDataSourceFactory(upstreamFactory)
                        .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
                } else {
                    upstreamFactory
                }
                val itemBuilder = MediaItem.Builder()
                    .setMediaId(mediaId)
                    .setUri(stream.url)
                    .setMediaMetadata(metadata)
                stream.cacheKey?.let { itemBuilder.setCustomCacheKey(it) }
                val extractors = DefaultExtractorsFactory().setConstantBitrateSeekingEnabled(true)
                ProgressiveMediaSource.Factory(dataFactory, extractors)
                    .setLoadErrorHandlingPolicy(loadErrorPolicy)
                    .createMediaSource(itemBuilder.build())
            }
        }
    }

    private fun friendlyError(error: PlaybackException): String {
        val cause = error.cause
        return when {
            cause is HttpDataSource.InvalidResponseCodeException ->
                "Stream unavailable (HTTP ${cause.responseCode}). Tap play to retry."
            error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
                error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
                "Weak connection. Check your network or tap play to retry."
            error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED ->
                "Audio format not supported for this stream. Tap play to try another source."
            else -> "Unable to play this track right now. Tap play to retry."
        }
    }

    private fun extractHeardFormat(tracks: Tracks): HeardFormat? {
        for (group in tracks.groups) {
            if (group.type != C.TRACK_TYPE_AUDIO || !group.isSelected) continue
            for (i in 0 until group.length) {
                if (!group.isTrackSelected(i)) continue
                val f = group.getTrackFormat(i)
                val mime = f.sampleMimeType.orEmpty()
                val codec = when {
                    mime.contains("flac", true) -> "FLAC"
                    mime.contains("alac", true) -> "ALAC"
                    mime.contains("opus", true) -> "OPUS"
                    mime.contains("vorbis", true) -> "OGG"
                    mime.contains("mp4a", true) || mime.contains("aac", true) -> "AAC"
                    mime.contains("mpeg", true) -> "MP3"
                    mime.contains("raw", true) -> "PCM"
                    else -> mime.substringAfter("/").uppercase()
                }
                val lossless = codec == "FLAC" || codec == "ALAC" || codec == "PCM"
                val bitDepth = when (f.pcmEncoding) {
                    C.ENCODING_PCM_16BIT -> 16
                    C.ENCODING_PCM_24BIT, C.ENCODING_PCM_24BIT_BIG_ENDIAN -> 24
                    C.ENCODING_PCM_32BIT, C.ENCODING_PCM_FLOAT -> 32
                    else -> if (lossless) 16 else 0
                }
                val sr = f.sampleRate.takeIf { it > 0 } ?: 0
                val br = f.bitrate.takeIf { it > 0 } ?: f.averageBitrate.takeIf { it > 0 } ?: 0
                return HeardFormat(
                    codec = codec,
                    sampleRateHz = sr,
                    bitDepth = bitDepth,
                    bitrateBps = br,
                    isLossless = lossless,
                )
            }
        }
        return null
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch(Dispatchers.Main) {
            while (isActive) {
                val player = exoPlayer
                if (player != null) {
                    val pos = player.currentPosition.coerceAtLeast(0L)
                    val dur = player.duration.takeIf { it > 0L && it != C.TIME_UNSET }
                        ?: _state.value.currentTrack?.durationMs ?: 0L
                    _state.update {
                        if (it.positionMs != pos || it.durationMs != dur) {
                            it.copy(positionMs = pos, durationMs = dur)
                        } else {
                            it
                        }
                    }

                    val fadeSec = settingsStore.state.value.crossfadeSeconds
                    val baseVol = if (fadeSec > 0 && dur > fadeSec * 2000L && player.isPlaying) {
                        val remainMs = dur - pos
                        val fadeMs = fadeSec * 1000L
                        when {
                            remainMs in 1..fadeMs -> (remainMs.toFloat() / fadeMs).coerceIn(0.05f, 1f)
                            pos in 0..fadeMs -> (pos.toFloat() / fadeMs).coerceIn(0.15f, 1f)
                            else -> 1f
                        }
                    } else {
                        1f
                    }
                    val targetVol = (baseVol * sleepTimerFadeMultiplier).coerceIn(0f, 1f)
                    if (player.volume != targetVol) {
                        player.volume = targetVol
                    }

                    val current = _state.value.currentTrack
                    // Mid-song network stall watchdog: auto force-refresh & resume at exact position if buffering stalls
                    if (player.playbackState == Player.STATE_BUFFERING &&
                        player.playWhenReady &&
                        current != null &&
                        current.source != SourceOrigin.LOCAL &&
                        loadJob?.isActive != true
                    ) {
                        bufferingStallMs += 250L
                        if (bufferingStallMs >= STALL_RECOVERY_TIMEOUT_MS && stallRecoveryTrackId != current.id) {
                            bufferingStallMs = 0L
                            stallRecoveryTrackId = current.id
                            val resumeAt = pos.coerceAtLeast(0L)
                            Log.w(TAG, "Mid-song network stall detected for ${current.id} at ${resumeAt}ms; force-refreshing stream")
                            evictStreamCache(current)
                            loadCurrentTrack(
                                autoPlay = true,
                                startPositionMs = resumeAt,
                                isRecovery = true,
                                preferAlternateSource = false,
                                bypassCache = true,
                            )
                        }
                    } else {
                        bufferingStallMs = 0L
                    }

                    if (player.isPlaying) {
                        // SponsorBlock non-music auto-skip (once per segment)
                        if (current != null &&
                            sponsorSegmentsTrackId == current.id &&
                            activeSponsorSegments.isNotEmpty() &&
                            settingsStore.state.value.sponsorBlockEnabled &&
                            sponsorBlockClient.isFeatureEnabled()
                        ) {
                            val match = activeSponsorSegments.firstOrNull { seg ->
                                seg.uuid !in skippedSponsorSegments &&
                                    pos >= seg.startMs &&
                                    pos < seg.endMs - 250L
                            }
                            if (match != null) {
                                skippedSponsorSegments.add(match.uuid)
                                val seekTarget = if (dur > 0L && match.endMs >= dur - 500L) {
                                    (dur - 200L).coerceAtLeast(pos)
                                } else {
                                    match.endMs
                                }
                                player.seekTo(seekTarget)
                                _state.update { it.copy(positionMs = seekTarget) }
                            }
                        }

                        playedAccumulatedMs += 250L
                        if (current != null &&
                            playedAccumulatedMs >= 10_000L &&
                            lastRecordedTrackId != current.id
                        ) {
                            lastRecordedTrackId = current.id
                            scope.launch(Dispatchers.IO) {
                                libraryRepository.recordPlay(current, dur.coerceAtLeast(30_000L))
                            }
                        }

                        // Ensure radio is pre-fetched well ahead if near the end of the queue
                        if (dur > 30_000L && dur - pos in 1_000L..45_000L) {
                            prefetchUpcomingTracks()
                        }

                        // Zero-gap ExoPlayer lookahead staging: at least 35s before end OR once 50% played
                        if (dur > 0L) {
                            maybeStageNextInExoPlayer(posMs = pos, durMs = dur)
                        }
                    }
                }
                delay(250L)
            }
        }
    }

    private fun clearStagedNextState() {
        stageNextJob?.cancel()
        stageNextJob = null
        stagedNextTrackId = null
        stagedNextQueueIndex = -1
        stagedNextStream = null
        stagingNextTrackId = null
    }

    private fun removeStagedNextFromPlayer() {
        clearStagedNextState()
        scope.launch(Dispatchers.Main) {
            val player = exoPlayer ?: return@launch
            val curIdx = player.currentMediaItemIndex
            while (player.mediaItemCount > curIdx + 1) {
                player.removeMediaItem(player.mediaItemCount - 1)
            }
        }
    }

    private fun onQueueTopologyChanged() {
        val st = _state.value
        val expectedNext = resolveNextTarget(st, allowNewShufflePick = false)
        if (expectedNext == null || expectedNext.second.id != stagedNextTrackId || expectedNext.first != stagedNextQueueIndex) {
            removeStagedNextFromPlayer()
        }
        prefetchUpcomingTracks(force = true)
    }

    private fun resolveNextTarget(
        st: PlaybackState,
        allowNewShufflePick: Boolean,
    ): Pair<Int, Track>? {
        if (st.repeatMode == RepeatMode.ONE || st.queue.isEmpty()) return null
        if (st.shuffle && st.queue.size > 1) {
            val validPlanned = plannedShuffleNextIndex.takeIf { it in st.queue.indices && it != st.currentIndex }
            val chosen = validPlanned ?: if (allowNewShufflePick) {
                (st.queue.indices - st.currentIndex).random().also { plannedShuffleNextIndex = it }
            } else {
                return null
            }
            return chosen to st.queue[chosen]
        }
        val nextIdx = when {
            st.currentIndex + 1 < st.queue.size -> st.currentIndex + 1
            st.repeatMode == RepeatMode.ALL && st.queue.size > 1 -> 0
            else -> -1
        }
        return if (nextIdx in st.queue.indices) nextIdx to st.queue[nextIdx] else null
    }

    private fun upcomingTwoTracks(st: PlaybackState): List<Pair<Int, Track>> {
        if (st.repeatMode == RepeatMode.ONE || st.queue.isEmpty()) return emptyList()
        if (st.shuffle && st.queue.size > 1) {
            val first = resolveNextTarget(st, allowNewShufflePick = true) ?: return emptyList()
            val secondIdx = (st.queue.indices - st.currentIndex - first.first).firstOrNull()
            return buildList {
                add(first)
                if (secondIdx != null) add(secondIdx to st.queue[secondIdx])
            }
        }
        return buildList {
            for (offset in 1..2) {
                val idx = st.currentIndex + offset
                if (idx in st.queue.indices) {
                    add(idx to st.queue[idx])
                } else if (st.repeatMode == RepeatMode.ALL && st.queue.size > 1) {
                    val wrapped = idx % st.queue.size
                    if (wrapped != st.currentIndex) add(wrapped to st.queue[wrapped])
                }
            }
        }.distinctBy { it.second.id }
    }

    /**
     * Prepares/updates the next track's resolved MediaSource directly in ExoPlayer
     * at least 35 seconds before the current track ends (or once 50% played)
     * so track-to-track transitions happen with ZERO silence or delay — even when screen is off.
     */
    private fun maybeStageNextInExoPlayer(posMs: Long, durMs: Long) {
        val st = _state.value
        val current = st.currentTrack ?: return
        if (st.repeatMode == RepeatMode.ONE || st.queue.isEmpty() || _sleepTimerEndOfTrack.value) {
            if (stagedNextTrackId != null) removeStagedNextFromPlayer()
            return
        }
        val shouldStage = durMs <= 40_000L || (durMs - posMs) <= ZERO_GAP_LEAD_MS || (posMs * 2L >= durMs)
        if (!shouldStage) return

        val target = resolveNextTarget(st, allowNewShufflePick = true) ?: return
        val (nextIdx, nextTrack) = target
        val nowMs = System.currentTimeMillis()
        val alreadyStaged = stagedNextTrackId == nextTrack.id && stagedNextQueueIndex == nextIdx
        if (alreadyStaged) {
            val stagedStream = stagedNextStream
            if (nextTrack.source == SourceOrigin.LOCAL || (stagedStream != null && isStreamFresh(stagedStream, nowMs))) {
                return
            }
        }
        if (stagingNextTrackId == nextTrack.id && stageNextJob?.isActive == true) return

        stagingNextTrackId = nextTrack.id
        stageNextJob?.cancel()
        stageNextJob = scope.launch(Dispatchers.IO) {
            try {
                val s = settingsStore.state.value
                val dataSaver = s.dataSaver
                val audioQuality = effectiveAudioQuality(dataSaver, s.audioQuality)
                val offlineNextFile = offlineDownloadManager.getOfflineFile(nextTrack.id)
                val resolvedStream = if (offlineNextFile != null || nextTrack.source == SourceOrigin.LOCAL) {
                    null
                } else {
                    getFreshCachedStream(nextTrack.id, dataSaver, audioQuality)
                        ?: withTimeoutOrNull(8_000L) {
                            resolveStreamWithCrossFallback(
                                track = nextTrack,
                                dataSaver = dataSaver,
                                audioQuality = audioQuality,
                                preferAlternateSource = false,
                                bypassCache = false,
                            )
                        }
                }
                if (offlineNextFile == null && nextTrack.source != SourceOrigin.LOCAL && resolvedStream == null) return@launch

                val nextMeta = buildMediaMetadata(nextTrack)
                val nextOfflineSource = offlineNextFile?.let { file ->
                    val item = MediaItem.Builder()
                        .setMediaId(nextTrack.id)
                        .setUri(Uri.fromFile(file))
                        .setMediaMetadata(nextMeta)
                        .build()
                    val extractors = DefaultExtractorsFactory().setConstantBitrateSeekingEnabled(true)
                    ProgressiveMediaSource.Factory(DefaultDataSource.Factory(context), extractors)
                        .createMediaSource(item)
                }
                val nextMediaSource = nextOfflineSource ?: resolvedStream?.let { buildMediaSource(nextTrack.id, it, nextMeta) }
                val nextLocalItem = if (offlineNextFile == null && nextTrack.source == SourceOrigin.LOCAL && !nextTrack.localUri.isNullOrBlank()) {
                    MediaItem.Builder()
                        .setMediaId(nextTrack.id)
                        .setUri(Uri.parse(nextTrack.localUri))
                        .setMediaMetadata(nextMeta)
                        .build()
                } else {
                    null
                }

                withContext(Dispatchers.Main) {
                    val player = exoPlayer ?: return@withContext
                    val latest = _state.value
                    if (latest.currentTrack?.id != current.id || latest.repeatMode == RepeatMode.ONE) return@withContext
                    if (nextIdx !in latest.queue.indices || latest.queue[nextIdx].id != nextTrack.id) return@withContext
                    if (player.mediaItemCount == 0) return@withContext

                    val curPlayerIdx = player.currentMediaItemIndex
                    while (player.mediaItemCount > curPlayerIdx + 1) {
                        player.removeMediaItem(player.mediaItemCount - 1)
                    }
                    when {
                        nextLocalItem != null -> player.addMediaItem(curPlayerIdx + 1, nextLocalItem)
                        nextMediaSource != null -> player.addMediaSource(curPlayerIdx + 1, nextMediaSource)
                        else -> return@withContext
                    }
                    stagedNextTrackId = nextTrack.id
                    stagedNextQueueIndex = nextIdx
                    stagedNextStream = resolvedStream
                }
            } finally {
                if (stagingNextTrackId == nextTrack.id) {
                    stagingNextTrackId = null
                }
            }
        }
    }

    private fun handleZeroGapTransition(transitionedId: String) {
        val st = _state.value
        val nextIdx = if (stagedNextQueueIndex in st.queue.indices && st.queue[stagedNextQueueIndex].id == transitionedId) {
            stagedNextQueueIndex
        } else {
            st.queue.indexOfFirst { it.id == transitionedId }
        }
        if (nextIdx !in st.queue.indices) return
        val nextTrack = st.queue[nextIdx]
        recordSessionTrack(nextTrack)
        autoRadioTrackIds.remove(nextTrack.id)
        val usedStream = stagedNextStream
        val isOfflineFile = offlineDownloadManager.getOfflineFile(nextTrack.id) != null
        val resolvedSource = when {
            isOfflineFile -> SourceOrigin.LOCAL
            usedStream?.resolvedSource != null -> usedStream.resolvedSource
            nextTrack.source == SourceOrigin.LOCAL -> SourceOrigin.LOCAL
            else -> nextTrack.source
        }
        val inferredFormat = usedStream?.let(::heardFormatFromStream) ?: HeardFormat()

        clearStagedNextState()
        plannedShuffleNextIndex = -1
        playedAccumulatedMs = 0L
        lastRecordedTrackId = null
        prefetchedForTrackId = null
        recoveryState = null
        consecutiveFailures = 0
        bufferingStallMs = 0L
        stallRecoveryTrackId = null

        _state.update {
            it.copy(
                currentIndex = nextIdx,
                positionMs = 0L,
                durationMs = nextTrack.durationMs,
                heardFormat = inferredFormat,
                activeSource = resolvedSource,
                isBuffering = false,
                error = null,
            )
        }
        persistQueue(st.queue, nextIdx)
        refreshSponsorSegmentsIfNeeded(
            track = nextTrack,
            resolvedSource = if (isOfflineFile && nextTrack.source == SourceOrigin.YTMUSIC) SourceOrigin.YTMUSIC else resolvedSource,
        )

        // Trim finished item(s) before currentMediaItemIndex without interrupting playback
        exoPlayer?.let { player ->
            val curPlayerIdx = player.currentMediaItemIndex
            if (curPlayerIdx > 0) {
                player.removeMediaItems(0, curPlayerIdx)
            }
        }

        // Immediately look ahead and pre-resolve the NEW next 2 tracks!
        prefetchUpcomingTracks(force = true)
    }

    private fun prefetchUpcomingTracks(force: Boolean = false) {
        val st = _state.value
        val current = st.currentTrack ?: return
        if (st.repeatMode == RepeatMode.ONE || st.queue.isEmpty()) return

        val upcomingPairs = upcomingTwoTracks(st)
        val upcomingRemote = upcomingPairs.map { it.second }.filter { it.source != SourceOrigin.LOCAL }

        if (upcomingPairs.isEmpty()) {
            if (current.source != SourceOrigin.LOCAL &&
                prefetchedForTrackId != "radio:${current.id}" &&
                radioJob?.isActive != true
            ) {
                prefetchedForTrackId = "radio:${current.id}"
                fetchAndAppendRadio(current, jumpToFirstNew = false)
            }
            return
        }

        val key = "${current.id}->${upcomingPairs.joinToString(",") { it.second.id }}"
        if (!force && prefetchedForTrackId == key) return
        prefetchedForTrackId = key

        prefetchJob?.cancel()
        prefetchJob = scope.launch(Dispatchers.IO) {
            val s = settingsStore.state.value
            val dataSaver = s.dataSaver
            val audioQuality = effectiveAudioQuality(dataSaver, s.audioQuality)
            upcomingRemote.forEachIndexed { idx, nextTrack ->
                runCatching {
                    withTimeoutOrNull(7_000L) {
                        resolveStreamWithCrossFallback(
                            track = nextTrack,
                            dataSaver = dataSaver,
                            audioQuality = audioQuality,
                            preferAlternateSource = false,
                            bypassCache = false,
                        )
                    }
                }
                // As soon as the immediate next track is resolved, stage it in ExoPlayer if we're in the lead window!
                if (idx == 0) {
                    val curState = _state.value
                    if (curState.currentTrack?.id == current.id && curState.durationMs > 0L) {
                        maybeStageNextInExoPlayer(posMs = curState.positionMs, durMs = curState.durationMs)
                    }
                }
            }
        }
    }

    private fun persistQueue(tracks: List<Track>, index: Int) {
        settingsStore.setLastQueueIndex(index.coerceAtLeast(0))
        scope.launch(Dispatchers.IO) {
            libraryRepository.saveQueue(tracks)
        }
    }

    private companion object {
        const val TAG = "PlaybackController"
        const val MAX_RECOVERIES = 2
        const val MAX_CONSECUTIVE_SKIPS = 3
        const val RECOVERY_WINDOW_MS = 180_000L
        const val ZERO_GAP_LEAD_MS = 35_000L
        const val STALL_RECOVERY_TIMEOUT_MS = 12_000L
        const val SLEEP_FADE_MS = 3_000L
        const val STREAM_EXPIRY_SAFETY_MS = 90_000L
        const val MAX_SAAVN_CACHE_AGE_MS = 45 * 60_000L
        const val MAX_YT_CACHE_AGE_MS = 20 * 60_000L
        const val MEDIA3_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126.0.0.0 Mobile Safari/537.36"
    }
}
