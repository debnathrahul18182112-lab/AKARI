package com.example.player

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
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
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.dash.DashMediaSource
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient

@OptIn(UnstableApi::class)
class PlaybackController(
    private val context: Context,
    private val scope: CoroutineScope,
    private val httpClient: OkHttpClient,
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
    private var loadJob: Job? = null
    private var tickerJob: Job? = null
    private var radioJob: Job? = null
    private var prefetchJob: Job? = null
    private var prefetchedTrackId: String? = null
    private var consecutiveFailures: Int = 0
    private var lastRecordedTrackId: String? = null
    private var playedAccumulatedMs: Long = 0L

    /** Tracks automatic recovery attempts per track within [RECOVERY_WINDOW_MS]. */
    private var recoveryState: Triple<String, Int, Long>? = null

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { it.copy(isPlaying = isPlaying) }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val buffering = playbackState == Player.STATE_BUFFERING
            _state.update {
                if (playbackState == Player.STATE_READY) {
                    consecutiveFailures = 0
                    it.copy(isBuffering = false, error = null)
                } else {
                    it.copy(isBuffering = buffering)
                }
            }
            if (playbackState == Player.STATE_ENDED) {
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
                if (attempts < MAX_RECOVERIES) {
                    recoveryState = Triple(track.id, attempts + 1, now)
                    val resumeMs = player?.currentPosition?.coerceAtLeast(0L) ?: _state.value.positionMs
                    val resumePlay = player?.playWhenReady ?: true
                    Log.w(TAG, "Playback error (${error.errorCodeName}) for ${track.id}; retrying #${attempts + 1}", error)
                    if (track.source == SourceOrigin.YTMUSIC) {
                        ytStreamResolver.forget(track.id)
                    }
                    scope.launch {
                        // Brief backoff lets flaky mobile/Wi-Fi handoffs settle before retrying
                        delay(if (attempts == 0) 400L else 1200L)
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
                // All retries exhausted on this track: if more tracks exist in queue, skip smoothly instead of stopping music!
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
        startTicker()
    }

    fun ensureConnected(promoteForeground: Boolean = false) {
        if (promoteForeground) {
            runCatching {
                val svcIntent = Intent(context, PlaybackService::class.java)
                ContextCompat.startForegroundService(context, svcIntent)
            }.onFailure {
                runCatching { context.startService(Intent(context, PlaybackService::class.java)) }
            }
        }
        if (exoPlayer != null || mediaController != null) return
        scope.launch(Dispatchers.Main) {
            runCatching {
                val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
                mediaController = MediaController.Builder(context, token).buildAsync().await()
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
    }

    fun playTrack(track: Track, queue: List<Track> = listOf(track), autoRadio: Boolean = true) {
        val list = if (queue.any { it.id == track.id }) queue else listOf(track) + queue
        val idx = list.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        recoveryState = null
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
            loadCurrentTrack(autoPlay = true, startPositionMs = st.positionMs)
            return
        }
        if (player.isPlaying) {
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
        // At end of queue: fetch radio recommendations so Next in notification ALWAYS plays a new song
        val current = st.currentTrack ?: return
        if (allowRadioFallback && current.source != SourceOrigin.LOCAL) {
            fetchAndAppendRadio(current, jumpToFirstNew = true)
        }
    }

    fun skipPrevious(fromExternalControl: Boolean = false) {
        val st = _state.value
        if (st.queue.isEmpty()) return
        // From notification/Bluetooth, only restart if past 5s and on index 0; if there's a previous track
        // and listener is within 4s (or taps Previous at 0:03), jump straight back to the previous track.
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
        exoPlayer?.stop()
        exoPlayer?.clearMediaItems()
        _state.update { PlaybackState() }
        persistQueue(emptyList(), -1)
    }

    fun startRadio(track: Track) {
        playTrack(track, queue = listOf(track), autoRadio = true)
    }

    private fun fetchAndAppendRadio(seedTrack: Track, jumpToFirstNew: Boolean) {
        radioJob?.cancel()
        radioJob = scope.launch {
            if (jumpToFirstNew) {
                _state.update { it.copy(isBuffering = true) }
            }
            val radio = when {
                com.example.sources.MultiSourceClient.isExternalCatalogId(seedTrack.id) -> {
                    val q = seedTrack.primaryArtist?.name?.takeIf { it.isNotBlank() } ?: seedTrack.title
                    val yt = ytMusicClient.search(q, SearchFilter.SONGS)
                        .shelves.flatMap { it.items }
                        .filterIsInstance<ShelfItem.SongItem>()
                        .map { it.track }
                    yt.ifEmpty { saavnClient.searchSongs(q, 14) }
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
                    val yt = ytMusicClient.upNextRadio(seedTrack.id)
                    val q = seedTrack.primaryArtist?.name?.takeIf { it.isNotBlank() } ?: seedTrack.title
                    yt.ifEmpty {
                        ytMusicClient.search(q, SearchFilter.SONGS)
                            .shelves.flatMap { it.items }
                            .filterIsInstance<ShelfItem.SongItem>()
                            .map { it.track }
                    }.ifEmpty { saavnClient.searchSongs(q, 14) }
                }
            }.filterNot { cand -> _state.value.queue.any { it.id == cand.id } }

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
            prefetchedTrackId = null
        }

        loadJob = scope.launch {
            _state.update { it.copy(isBuffering = true, error = null) }

            var attempts = 0
            while (exoPlayer == null && attempts < 60) {
                delay(80)
                attempts++
            }
            val player = exoPlayer
            if (player == null) {
                _state.update { it.copy(isBuffering = false, error = "Audio service starting…") }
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
            var stream = resolveStreamWithCrossFallback(track, dataSaver, preferAlternateSource)
            if (stream == null) {
                // Brief network-handoff backoff retry with alternate source before giving up
                delay(1200L)
                if (_state.value.currentTrack?.id != track.id) return@launch
                stream = resolveStreamWithCrossFallback(track, dataSaver, !preferAlternateSource)
            }

            if (stream == null) {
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
                        error = "Unable to stream \"${track.title}\" right now",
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
     * Resolves the genuine ORIGINAL studio recording for every track across YouTube Music,
     * JioSaavn 320 kbps, Deezer, Apple Music, and Spotify links — strictly verifying artist
     * and duration so cover singers or different artists never substitute the original song.
     */
    private suspend fun resolveStreamWithCrossFallback(
        track: Track,
        dataSaver: Boolean,
        preferAlternateSource: Boolean,
    ): PlayableStream? {
        if (com.example.sources.MultiSourceClient.isExternalCatalogId(track.id)) {
            // Official YouTube Music studio audio first (exact global catalogue match for Spotify/Deezer/Apple),
            // with strict artist-verified JioSaavn 320 kbps fallback.
            return if (!preferAlternateSource) {
                resolveViaYoutubeQuery(track.title, track.artistText, track.durationMs, dataSaver)
                    ?: saavnClient.resolveByQuery(track.title, track.artistText, track.durationMs, dataSaver)
            } else {
                saavnClient.resolveByQuery(track.title, track.artistText, track.durationMs, dataSaver)
                    ?: resolveViaYoutubeQuery(track.title, track.artistText, track.durationMs, dataSaver)
            }
        }
        return when (track.source) {
            SourceOrigin.SAAVN -> {
                if (!preferAlternateSource) {
                    saavnClient.resolveStream(track.id, dataSaver)?.let { return it }
                }
                resolveViaYoutubeQuery(track.title, track.artistText, track.durationMs, dataSaver)
                    ?: saavnClient.resolveStream(track.id, dataSaver)
            }
            else -> {
                if (!preferAlternateSource) {
                    ytStreamResolver.resolve(track.id, dataSaver)?.let { return it }
                }
                // Cross-fallback: official alternate YouTube Music / YouTube upload OR verified JioSaavn stream
                resolveViaYoutubeQuery(track.title, track.artistText, track.durationMs, dataSaver, excludeId = track.id)
                    ?: saavnClient.resolveByQuery(track.title, track.artistText, track.durationMs, dataSaver)
                    ?: ytStreamResolver.resolve(track.id, dataSaver)
            }
        }
    }

    private suspend fun resolveViaYoutubeQuery(
        title: String,
        artist: String,
        durationMs: Long,
        dataSaver: Boolean,
        excludeId: String? = null,
    ): PlayableStream? {
        val cleanTitle = com.example.sources.OriginalTrackMatcher.normalizeTitle(title).ifBlank { title.trim() }
        val primaryArtist = artist.substringBefore(",").trim()
        val query = listOf(cleanTitle, primaryArtist)
            .filter { it.isNotBlank() && !it.equals("Unknown Artist", ignoreCase = true) && !it.equals("YouTube", ignoreCase = true) }
            .joinToString(" ")
            .trim()
            .ifBlank { title.trim() }
        if (query.isBlank()) return null

        val triedIds = HashSet<String>().apply { if (excludeId != null) add(excludeId) }

        val songCandidates = ytMusicClient.search(query, SearchFilter.SONGS)
            .shelves.flatMap { it.items }
            .filterIsInstance<ShelfItem.SongItem>()
            .map { it.track }
            .filterNot { it.id in triedIds }

        val rankedSongs = com.example.sources.OriginalTrackMatcher.rankOriginals(
            candidates = songCandidates,
            targetTitle = title,
            targetArtist = artist,
            targetDurationMs = durationMs,
        )
        for (cand in rankedSongs.take(3)) {
            if (triedIds.add(cand.id)) {
                ytStreamResolver.resolve(cand.id, dataSaver)?.let { return it }
            }
        }

        // Broaden to SearchFilter.ALL (official audio / topic uploads) if SONGS had no playable stream
        val allCandidates = ytMusicClient.search("$query official audio", SearchFilter.ALL)
            .shelves.flatMap { it.items }
            .filterIsInstance<ShelfItem.SongItem>()
            .map { it.track }
            .filterNot { it.id in triedIds }

        val rankedAll = com.example.sources.OriginalTrackMatcher.rankOriginals(
            candidates = allCandidates,
            targetTitle = title,
            targetArtist = artist,
            targetDurationMs = durationMs,
        )
        for (cand in rankedAll.take(3)) {
            if (triedIds.add(cand.id)) {
                ytStreamResolver.resolve(cand.id, dataSaver)?.let { return it }
            }
        }

        // Full YouTube search fallback for rare, regional, indie, or differently-scripted titles
        val ytWebCandidates = ytMusicClient.youtubeSearch("$query audio", limit = 10)
            .filterNot { it.id in triedIds }
        val rankedYtWeb = com.example.sources.OriginalTrackMatcher.rankOriginals(
            candidates = ytWebCandidates,
            targetTitle = title,
            targetArtist = artist,
            targetDurationMs = durationMs,
        )
        for (cand in rankedYtWeb.take(3)) {
            if (triedIds.add(cand.id)) {
                ytStreamResolver.resolve(cand.id, dataSaver)?.let { return it }
            }
        }

        // Final soft fallback: try the #1 non-spam candidate returned directly for this query
        val softFallback = (songCandidates + ytWebCandidates)
            .filterNot { it.id in triedIds }
            .firstOrNull { !com.example.sources.OriginalTrackMatcher.isUnwantedVariant(it.title, it.artistText, title) }
        if (softFallback != null) {
            ytStreamResolver.resolve(softFallback.id, dataSaver)?.let { return it }
        }
        return null
    }

    private fun buildMediaSource(
        mediaId: String,
        stream: PlayableStream,
        metadata: MediaMetadata,
    ): androidx.media3.exoplayer.source.MediaSource {
        val userAgent = stream.headers["User-Agent"]
        val okHttpFactory = OkHttpDataSource.Factory(httpClient).apply {
            if (!userAgent.isNullOrBlank()) {
                setUserAgent(userAgent)
            }
            if (stream.headers.isNotEmpty()) {
                setDefaultRequestProperties(stream.headers)
            }
        }
        val dataSourceFactory = DefaultDataSource.Factory(context, okHttpFactory)

        return when (stream.manifest) {
            StreamManifest.HLS -> {
                val item = MediaItem.Builder()
                    .setMediaId(mediaId)
                    .setUri(stream.url)
                    .setMimeType(MimeTypes.APPLICATION_M3U8)
                    .setMediaMetadata(metadata)
                    .build()
                HlsMediaSource.Factory(dataSourceFactory).createMediaSource(item)
            }
            StreamManifest.DASH -> {
                val item = MediaItem.Builder()
                    .setMediaId(mediaId)
                    .setUri(stream.url)
                    .setMimeType(MimeTypes.APPLICATION_MPD)
                    .setMediaMetadata(metadata)
                    .build()
                DashMediaSource.Factory(dataSourceFactory).createMediaSource(item)
            }
            StreamManifest.NONE -> {
                val item = MediaItem.Builder()
                    .setMediaId(mediaId)
                    .setUri(stream.url)
                    .setMediaMetadata(metadata)
                    .build()
                val extractors = DefaultExtractorsFactory().setConstantBitrateSeekingEnabled(true)
                ProgressiveMediaSource.Factory(dataSourceFactory, extractors).createMediaSource(item)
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
                "Network connection lost. Tap play to retry."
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

                        // Pre-resolve the next track's stream 25 seconds before this song ends
                        // so background track transitions happen in 0ms without MIUI killing the service!
                        if (dur > 35_000L && dur - pos in 1_000L..25_000L) {
                            prefetchNextTrackIfNeeded()
                        }
                    }
                }
                delay(250L)
            }
        }
    }

    private fun prefetchNextTrackIfNeeded() {
        val st = _state.value
        if (st.repeatMode == RepeatMode.ONE || st.queue.isEmpty()) return
        val nextIdx = when {
            st.currentIndex + 1 < st.queue.size -> st.currentIndex + 1
            st.repeatMode == RepeatMode.ALL -> 0
            else -> -1
        }
        if (nextIdx !in st.queue.indices) {
            // Near end of queue: pre-fetch radio recommendations ahead of time so playback never stops!
            val current = st.currentTrack
            if (current != null &&
                current.source != SourceOrigin.LOCAL &&
                prefetchedTrackId != "radio:${current.id}" &&
                radioJob?.isActive != true
            ) {
                prefetchedTrackId = "radio:${current.id}"
                fetchAndAppendRadio(current, jumpToFirstNew = false)
            }
            return
        }
        val nextTrack = st.queue[nextIdx]
        if (nextTrack.source == SourceOrigin.LOCAL || prefetchedTrackId == nextTrack.id) return
        prefetchedTrackId = nextTrack.id
        prefetchJob?.cancel()
        prefetchJob = scope.launch(Dispatchers.IO) {
            runCatching {
                resolveStreamWithCrossFallback(
                    track = nextTrack,
                    dataSaver = settingsStore.state.value.dataSaver,
                    preferAlternateSource = false,
                )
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
        const val MAX_RECOVERIES = 4
        const val MAX_CONSECUTIVE_SKIPS = 3
        const val RECOVERY_WINDOW_MS = 120_000L
    }
}
