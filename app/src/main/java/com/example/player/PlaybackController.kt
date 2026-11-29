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
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.dash.DashMediaSource
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.data.LibraryRepository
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
) {
    private val _state = MutableStateFlow(PlaybackState())
    val state: StateFlow<PlaybackState> = _state.asStateFlow()

    @Volatile
    private var exoPlayer: ExoPlayer? = null
    private var mediaController: MediaController? = null
    private val connecting = AtomicBoolean(false)
    private var loadJob: Job? = null
    private var tickerJob: Job? = null
    private var radioJob: Job? = null
    private var prefetchJob: Job? = null
    private var prefetchedForTrackId: String? = null
    private var consecutiveFailures: Int = 0
    private var lastRecordedTrackId: String? = null
    private var playedAccumulatedMs: Long = 0L

    /** Remembers when playback stopped due to mobile network drop so ConnectivityManager auto-resumes it. */
    @Volatile
    private var interruptedByNetwork: Boolean = false
    @Volatile
    private var networkResumePositionMs: Long = 0L

    /** Tracks automatic recovery attempts per track within [RECOVERY_WINDOW_MS]. */
    private var recoveryState: Triple<String, Int, Long>? = null

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) {
                interruptedByNetwork = false
            }
            _state.update { it.copy(isPlaying = isPlaying) }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val buffering = playbackState == Player.STATE_BUFFERING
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
                // Immediately warm the next 2 tracks once current track starts playing -> 0.1s Next/Auto-Advance!
                prefetchUpcomingTracks()
            } else if (playbackState == Player.STATE_ENDED) {
                onTrackEnded()
            }
        }

        override fun onTracksChanged(tracks: Tracks) {
            extractHeardFormat(tracks)?.let { fmt ->
                _state.update { it.copy(heardFormat = fmt) }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            val track = _state.value.currentTrack
            val player = exoPlayer
            if (track != null && track.source != SourceOrigin.LOCAL) {
                val now = SystemClock.elapsedRealtime()
                val last = recoveryState?.takeIf { it.first == track.id && now - it.third < RECOVERY_WINDOW_MS }
                val attempts = last?.second ?: 0
                val resumeMs = player?.currentPosition?.coerceAtLeast(0L) ?: _state.value.positionMs
                val resumePlay = player?.playWhenReady ?: true

                if (attempts < MAX_RECOVERIES) {
                    recoveryState = Triple(track.id, attempts + 1, now)
                    interruptedByNetwork = true
                    networkResumePositionMs = resumeMs
                    Log.w(TAG, "Playback error (${error.errorCodeName}) for ${track.id}; retrying #${attempts + 1}", error)
                    if (track.source == SourceOrigin.YTMUSIC) {
                        ytStreamResolver.forget(track.id)
                    }
                    scope.launch {
                        // Progressive backoff absorbs 5G/4G tower handoffs smoothly
                        val backoffMs = when (attempts) {
                            0 -> 450L
                            1 -> 1200L
                            2 -> 2500L
                            else -> 4000L
                        }
                        delay(backoffMs)
                        if (_state.value.currentTrack?.id == track.id) {
                            loadCurrentTrack(
                                autoPlay = resumePlay,
                                startPositionMs = resumeMs,
                                isRecovery = true,
                                preferAlternateSource = attempts % 2 == 1,
                            )
                        }
                    }
                    return
                }

                // Mark for instant auto-resume once mobile/Wi-Fi signal returns
                interruptedByNetwork = true
                networkResumePositionMs = resumeMs

                val st = _state.value
                if (st.queue.size > 1 && (st.currentIndex + 1 < st.queue.size || st.repeatMode == RepeatMode.ALL)) {
                    Log.w(TAG, "Skipping unrecoverable track ${track.id} to keep music playing")
                    skipNext(allowRadioFallback = true)
                    return
                }
            }

            _state.update {
                it.copy(
                    isBuffering = false,
                    isPlaying = false,
                    error = friendlyError(error),
                )
            }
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
    }

    fun detachPlayer() {
        exoPlayer?.removeListener(playerListener)
        exoPlayer = null
        mediaController = null
    }

    fun playTrack(track: Track, queue: List<Track> = listOf(track), autoRadio: Boolean = true) {
        val list = if (queue.any { it.id == track.id }) queue else listOf(track) + queue
        val idx = list.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        recoveryState = null
        interruptedByNetwork = false
        _state.update {
            it.copy(
                queue = list,
                currentIndex = idx,
                positionMs = 0L,
                durationMs = track.durationMs,
                heardFormat = HeardFormat(),
                error = null,
            )
        }
        persistQueue(list, idx)
        loadCurrentTrack(autoPlay = true)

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
        _state.update {
            it.copy(
                queue = ordered,
                currentIndex = idx,
                shuffle = if (shuffleFirst) true else it.shuffle,
                positionMs = 0L,
                durationMs = ordered[idx].durationMs,
                heardFormat = HeardFormat(),
                error = null,
            )
        }
        persistQueue(ordered, idx)
        loadCurrentTrack(autoPlay = true)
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
            if (st.error != null && current.source == SourceOrigin.YTMUSIC) {
                ytStreamResolver.forget(current.id)
            }
            recoveryState = null
            interruptedByNetwork = false
            loadCurrentTrack(autoPlay = true, startPositionMs = st.positionMs)
            return
        }
        if (player.isPlaying) {
            interruptedByNetwork = false
            player.pause()
        } else {
            player.play()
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
        val nextIdx = when {
            st.shuffle && st.queue.size > 1 -> {
                (st.queue.indices - st.currentIndex).random()
            }
            st.currentIndex + 1 < st.queue.size -> st.currentIndex + 1
            st.repeatMode == RepeatMode.ALL -> 0
            else -> -1
        }
        if (nextIdx >= 0) {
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
        _state.update {
            it.copy(
                currentIndex = index,
                positionMs = 0L,
                durationMs = st.queue[index].durationMs,
                heardFormat = HeardFormat(),
                error = null,
            )
        }
        persistQueue(st.queue, index)
        loadCurrentTrack(autoPlay = true)
    }

    fun toggleShuffle() {
        _state.update { it.copy(shuffle = !it.shuffle) }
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
    }

    fun playNext(track: Track) {
        val st = _state.value
        if (st.queue.isEmpty()) {
            playTrack(track)
            return
        }
        val insertAt = (st.currentIndex + 1).coerceIn(0, st.queue.size)
        val updated = st.queue.toMutableList().apply { add(insertAt, track) }
        _state.update { it.copy(queue = updated) }
        persistQueue(updated, st.currentIndex)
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
    }

    fun removeFromQueue(index: Int) {
        val st = _state.value
        if (index !in st.queue.indices) return
        val updated = st.queue.toMutableList().apply { removeAt(index) }
        if (updated.isEmpty()) {
            exoPlayer?.stop()
            exoPlayer?.clearMediaItems()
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
        _state.update { it.copy(queue = updated, currentIndex = newIndex) }
        persistQueue(updated, newIndex)
        if (wasCurrent) loadCurrentTrack(autoPlay = st.isPlaying)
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
        _state.update { it.copy(queue = updated, currentIndex = newCurrent) }
        persistQueue(updated, newCurrent)
    }

    fun clearQueue() {
        interruptedByNetwork = false
        exoPlayer?.stop()
        exoPlayer?.clearMediaItems()
        _state.update { PlaybackState() }
        persistQueue(emptyList(), -1)
    }

    fun startRadio(track: Track) {
        playTrack(track, queue = listOf(track), autoRadio = true)
    }

    /**
     * Builds a curated, serial-wise Up Next Radio matching the exact language, artist & vibe
     * (YouTube Music personalized AutoMix + JioSaavn Indian/Hindi curated recommendations).
     */
    private fun fetchAndAppendRadio(seedTrack: Track, jumpToFirstNew: Boolean) {
        radioJob?.cancel()
        radioJob = scope.launch(Dispatchers.IO) {
            if (jumpToFirstNew) {
                _state.update { it.copy(isBuffering = true) }
            }
            val radio = coroutineScope {
                when {
                    com.example.sources.MultiSourceClient.isExternalCatalogId(seedTrack.id) -> {
                        val saavnRec = async { saavnClient.recommendationsByQuery(seedTrack.title, seedTrack.artistText) }
                        val ytSeed = async {
                            val q = listOf(seedTrack.title, seedTrack.primaryArtist?.name.orEmpty())
                                .filter { it.isNotBlank() }.joinToString(" ")
                            val firstYt = ytMusicClient.search(q, SearchFilter.SONGS)
                                .shelves.flatMap { it.items }
                                .filterIsInstance<ShelfItem.SongItem>()
                                .firstOrNull()?.track
                            if (firstYt != null) ytMusicClient.upNextRadio(firstYt.id) else emptyList()
                        }
                        val ytList = ytSeed.await()
                        val saavnList = saavnRec.await()
                        if (ytList.size >= 6) ytList else (ytList + saavnList)
                    }
                    seedTrack.source == SourceOrigin.SAAVN -> {
                        val rec = saavnClient.recommendations(seedTrack.id)
                        val q = seedTrack.primaryArtist?.name?.takeIf { it.isNotBlank() } ?: seedTrack.title
                        rec.ifEmpty { saavnClient.searchSongs(q, 14) }
                            .ifEmpty {
                                ytMusicClient.search(q, SearchFilter.SONGS)
                                    .shelves.flatMap { it.items }
                                    .filterIsInstance<ShelfItem.SongItem>()
                                    .map { it.track }
                            }
                    }
                    else -> {
                        val ytDef = async { ytMusicClient.upNextRadio(seedTrack.id) }
                        val saavnRecDef = async { saavnClient.recommendationsByQuery(seedTrack.title, seedTrack.artistText) }
                        val ytList = ytDef.await()
                        val saavnList = saavnRecDef.await()
                        when {
                            ytList.size >= 8 -> ytList
                            ytList.isNotEmpty() -> ytList + saavnList
                            saavnList.isNotEmpty() -> saavnList
                            else -> {
                                val q = seedTrack.primaryArtist?.name?.takeIf { it.isNotBlank() } ?: seedTrack.title
                                ytMusicClient.search(q, SearchFilter.SONGS)
                                    .shelves.flatMap { it.items }
                                    .filterIsInstance<ShelfItem.SongItem>()
                                    .map { it.track }
                            }
                        }
                    }
                }
            }.let { raw ->
                val existingIds = _state.value.queue.map { it.id }.toHashSet()
                val existingTitles = _state.value.queue.map { com.example.sources.OriginalTrackMatcher.dedupeKey(it) }.toHashSet()
                raw.filter { cand ->
                    existingIds.add(cand.id) && existingTitles.add(com.example.sources.OriginalTrackMatcher.dedupeKey(cand))
                }.take(24)
            }

            if (radio.isNotEmpty()) {
                var targetIdx = -1
                _state.update { st ->
                    if (st.currentTrack?.id == seedTrack.id) {
                        val firstNewIndex = st.queue.size
                        val extended = st.queue + radio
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
                    // Warm the very next track in the newly appended radio right away!
                    prefetchUpcomingTracks(force = true)
                }
            } else if (jumpToFirstNew) {
                _state.update { it.copy(isBuffering = false) }
            }
        }
    }

    private fun onTrackEnded() {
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
    ) {
        val track = _state.value.currentTrack ?: return
        loadJob?.cancel()
        ensureConnected(promoteForeground = autoPlay)
        if (!isRecovery) {
            playedAccumulatedMs = 0L
            lastRecordedTrackId = null
            prefetchedForTrackId = null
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

            val metadata = MediaMetadata.Builder()
                .setTitle(track.title)
                .setArtist(track.artistText)
                .setAlbumTitle(track.albumTitle)
                .apply {
                    track.artworkUrl?.let { setArtworkUri(Uri.parse(it)) }
                }
                .build()

            if (track.source == SourceOrigin.LOCAL && !track.localUri.isNullOrBlank()) {
                val item = MediaItem.Builder()
                    .setMediaId(track.id)
                    .setUri(Uri.parse(track.localUri))
                    .setMediaMetadata(metadata)
                    .build()
                withContext(Dispatchers.Main) {
                    if (_state.value.currentTrack?.id != track.id) return@withContext
                    player.volume = 1f
                    player.setMediaItem(item, startPositionMs)
                    player.prepare()
                    if (autoPlay) player.play()
                }
                return@launch
            }

            val dataSaver = settingsStore.state.value.dataSaver
            // Strictly bounded 10s resolution budget so NO song ever stalls loading
            val stream = withTimeoutOrNull(10_000L) {
                resolveStreamWithCrossFallback(track, dataSaver, preferAlternateSource)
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

            val mediaSource = buildMediaSource(track.id, stream, metadata)

            withContext(Dispatchers.Main) {
                if (_state.value.currentTrack?.id != track.id) return@withContext
                player.volume = 1f
                if (startPositionMs > 0L) {
                    player.setMediaSource(mediaSource, startPositionMs)
                } else {
                    player.setMediaSource(mediaSource)
                }
                player.prepare()
                if (autoPlay) player.play()
            }

            if (stream.bitrateBps > 0 || stream.sampleRateHz > 0) {
                val codecHint = (stream.codec ?: stream.mimeType).orEmpty()
                val codec = when {
                    codecHint.contains("opus", true) -> "OPUS"
                    codecHint.contains("mp4a", true) || codecHint.contains("aac", true) || codecHint.contains("mp4", true) -> "AAC"
                    codecHint.contains("flac", true) -> "FLAC"
                    stream.manifest == StreamManifest.HLS -> "HLS"
                    else -> "AUDIO"
                }
                _state.update { st ->
                    if (!st.heardFormat.isKnown) {
                        st.copy(
                            heardFormat = HeardFormat(
                                codec = codec,
                                sampleRateHz = stream.sampleRateHz,
                                bitrateBps = stream.bitrateBps,
                                isLossless = codec == "FLAC",
                            ),
                        )
                    } else {
                        st
                    }
                }
            }
        }
    }

    /**
     * Ultra-fast parallel multi-source resolver:
     * Races YouTube direct stream and verified studio JioSaavn 320/160 kbps concurrently,
     * giving YouTube a crisp 1.4s preference window before accepting an already-ready JioSaavn
     * original — slashing mobile 5G loading time dramatically.
     */
    private suspend fun resolveStreamWithCrossFallback(
        track: Track,
        dataSaver: Boolean,
        preferAlternateSource: Boolean,
    ): PlayableStream? = coroutineScope {
        if (com.example.sources.MultiSourceClient.isExternalCatalogId(track.id)) {
            val saavnDef = async(Dispatchers.IO) {
                runCatching { saavnClient.resolveByQuery(track.title, track.artistText, track.durationMs, dataSaver) }.getOrNull()
            }
            val ytDef = async(Dispatchers.IO) {
                runCatching { resolveViaYoutubeQuery(track.title, track.artistText, track.durationMs, dataSaver) }.getOrNull()
            }
            val primary = if (preferAlternateSource) saavnDef else ytDef
            val secondary = if (preferAlternateSource) ytDef else saavnDef
            val firstFast = withTimeoutOrNull(1_600L) { primary.await() }
            if (firstFast != null) {
                secondary.cancel()
                return@coroutineScope firstFast
            }
            if (secondary.isCompleted) {
                secondary.await()?.let {
                    primary.cancel()
                    return@coroutineScope it
                }
            }
            secondary.await()?.let {
                primary.cancel()
                return@coroutineScope it
            }
            return@coroutineScope primary.await()
        }

        when (track.source) {
            SourceOrigin.SAAVN -> {
                if (!preferAlternateSource) {
                    saavnClient.resolveStream(track.id, dataSaver)?.let { return@coroutineScope it }
                }
                resolveViaYoutubeQuery(track.title, track.artistText, track.durationMs, dataSaver)
                    ?: saavnClient.resolveStream(track.id, dataSaver)
            }
            else -> {
                val ytDirect = async(Dispatchers.IO) {
                    if (!preferAlternateSource) {
                        runCatching { ytStreamResolver.resolve(track.id, dataSaver) }.getOrNull()
                    } else null
                }
                val saavnBackup = async(Dispatchers.IO) {
                    runCatching { saavnClient.resolveByQuery(track.title, track.artistText, track.durationMs, dataSaver) }.getOrNull()
                }

                if (!preferAlternateSource) {
                    val fastYt = withTimeoutOrNull(1_400L) { ytDirect.await() }
                    if (fastYt != null) {
                        saavnBackup.cancel()
                        return@coroutineScope fastYt
                    }
                    // If verified JioSaavn studio original is already ready while YouTube is slow on mobile 5G, play NOW!
                    if (saavnBackup.isCompleted) {
                        saavnBackup.await()?.let {
                            ytDirect.cancel()
                            return@coroutineScope it
                        }
                    }
                    // Short 1.8s window for YouTube before taking whichever returns next
                    val ytSecond = withTimeoutOrNull(1_800L) { ytDirect.await() }
                    if (ytSecond != null) {
                        saavnBackup.cancel()
                        return@coroutineScope ytSecond
                    }
                    saavnBackup.await()?.let {
                        ytDirect.cancel()
                        return@coroutineScope it
                    }
                    ytDirect.await()?.let { return@coroutineScope it }
                } else {
                    saavnBackup.await()?.let { return@coroutineScope it }
                }

                withTimeoutOrNull(4_000L) {
                    resolveViaYoutubeQuery(track.title, track.artistText, track.durationMs, dataSaver, excludeId = track.id)
                }
            }
        }
    }

    private suspend fun resolveViaYoutubeQuery(
        title: String,
        artist: String,
        durationMs: Long,
        dataSaver: Boolean,
        excludeId: String? = null,
    ): PlayableStream? = coroutineScope {
        val cleanTitle = com.example.sources.OriginalTrackMatcher.normalizeTitle(title).ifBlank { title.trim() }
        val primaryArtist = artist.substringBefore(",").trim()
        val query = listOf(cleanTitle, primaryArtist)
            .filter { it.isNotBlank() && !it.equals("Unknown Artist", ignoreCase = true) && !it.equals("YouTube", ignoreCase = true) }
            .joinToString(" ")
            .trim()
            .ifBlank { title.trim() }
        if (query.isBlank()) return@coroutineScope null

        val triedIds = HashSet<String>().apply { if (excludeId != null) add(excludeId) }

        val ytmDeferred = async(Dispatchers.IO) {
            ytMusicClient.search(query, SearchFilter.SONGS)
                .shelves.flatMap { it.items }
                .filterIsInstance<ShelfItem.SongItem>()
                .map { it.track }
        }
        val ytWebDeferred = async(Dispatchers.IO) {
            ytMusicClient.youtubeSearch("$query audio", limit = 6)
        }

        val combined = (ytmDeferred.await() + ytWebDeferred.await())
            .filter { triedIds.add(it.id) }

        val ranked = com.example.sources.OriginalTrackMatcher.rankOriginals(
            candidates = combined,
            targetTitle = title,
            targetArtist = artist,
            targetDurationMs = durationMs,
        )
        val topCandidates = ranked.ifEmpty {
            combined.filterNot { com.example.sources.OriginalTrackMatcher.isUnwantedVariant(it.title, it.artistText, title) }
        }.take(2)

        for (cand in topCandidates) {
            withTimeoutOrNull(3_000L) {
                ytStreamResolver.resolve(cand.id, dataSaver)
            }?.let { return@coroutineScope it }
        }
        null
    }

    private fun buildMediaSource(
        mediaId: String,
        stream: PlayableStream,
        metadata: MediaMetadata,
    ): androidx.media3.exoplayer.source.MediaSource {
        val userAgent = stream.headers["User-Agent"]
        val extraProps = stream.headers.filterKeys { !it.equals("User-Agent", ignoreCase = true) }
        val okHttpFactory = OkHttpDataSource.Factory(httpClient).apply {
            if (!userAgent.isNullOrBlank()) {
                setUserAgent(userAgent)
            }
            if (extraProps.isNotEmpty()) {
                setDefaultRequestProperties(extraProps)
            }
        }
        val upstreamFactory = DefaultDataSource.Factory(context, okHttpFactory)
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
                val cacheFactory = CacheDataSource.Factory()
                    .setCache(audioCache)
                    .setUpstreamDataSourceFactory(upstreamFactory)
                    .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
                val itemBuilder = MediaItem.Builder()
                    .setMediaId(mediaId)
                    .setUri(stream.url)
                    .setMediaMetadata(metadata)
                stream.cacheKey?.let { itemBuilder.setCustomCacheKey(it) }
                val extractors = DefaultExtractorsFactory().setConstantBitrateSeekingEnabled(true)
                ProgressiveMediaSource.Factory(cacheFactory, extractors)
                    .setLoadErrorHandlingPolicy(loadErrorPolicy)
                    .createMediaSource(itemBuilder.build())
            }
        }
    }

    private fun friendlyError(error: PlaybackException): String {
        val cause = error.cause
        return when {
            cause is HttpDataSource.InvalidResponseCodeException ->
                "Stream temporarily unavailable (${cause.responseCode}). Tap play to retry."
            error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
                error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
                "Weak signal — will auto-resume when network returns."
            else -> "Couldn't play this track right now. Tap play to retry."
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
                    if (fadeSec > 0 && dur > fadeSec * 2000L && player.isPlaying) {
                        val remainMs = dur - pos
                        val fadeMs = fadeSec * 1000L
                        val vol = when {
                            remainMs in 1..fadeMs -> (remainMs.toFloat() / fadeMs).coerceIn(0.05f, 1f)
                            pos in 0..fadeMs -> (pos.toFloat() / fadeMs).coerceIn(0.15f, 1f)
                            else -> 1f
                        }
                        player.volume = vol
                    } else if (player.volume != 1f) {
                        player.volume = 1f
                    }

                    if (player.isPlaying) {
                        playedAccumulatedMs += 250L
                        val current = _state.value.currentTrack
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
                    }
                }
                delay(250L)
            }
        }
    }

    private fun prefetchUpcomingTracks(force: Boolean = false) {
        val st = _state.value
        val current = st.currentTrack ?: return
        if (st.repeatMode == RepeatMode.ONE || st.queue.isEmpty()) return

        val upcoming = buildList {
            for (offset in 1..2) {
                val idx = st.currentIndex + offset
                if (idx in st.queue.indices) {
                    add(st.queue[idx])
                } else if (st.repeatMode == RepeatMode.ALL && st.queue.size > 1) {
                    add(st.queue[idx % st.queue.size])
                }
            }
        }.filter { it.source != SourceOrigin.LOCAL }

        if (upcoming.isEmpty()) {
            if (current.source != SourceOrigin.LOCAL &&
                prefetchedForTrackId != "radio:${current.id}" &&
                radioJob?.isActive != true
            ) {
                prefetchedForTrackId = "radio:${current.id}"
                fetchAndAppendRadio(current, jumpToFirstNew = false)
            }
            return
        }

        val key = "${current.id}->${upcoming.joinToString(",") { it.id }}"
        if (!force && prefetchedForTrackId == key) return
        prefetchedForTrackId = key

        prefetchJob?.cancel()
        prefetchJob = scope.launch(Dispatchers.IO) {
            val dataSaver = settingsStore.state.value.dataSaver
            for (nextTrack in upcoming) {
                runCatching {
                    withTimeoutOrNull(6_000L) {
                        resolveStreamWithCrossFallback(
                            track = nextTrack,
                            dataSaver = dataSaver,
                            preferAlternateSource = false,
                        )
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
        const val MAX_RECOVERIES = 6
        const val MAX_CONSECUTIVE_SKIPS = 3
        const val RECOVERY_WINDOW_MS = 180_000L
    }
}
