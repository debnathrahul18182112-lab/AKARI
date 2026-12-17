package com.example.data

import com.example.model.AlbumSummary
import com.example.model.ArtistStat
import com.example.model.ArtistSummary
import com.example.model.ListeningStats
import com.example.model.PlaylistSummary
import com.example.model.SourceOrigin
import com.example.model.Track
import com.example.model.TrackStat
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.Calendar
import java.util.UUID

data class BackupPlaylistData(
    val id: String,
    val title: String,
    val note: String,
    val createdAtMs: Long,
    val tracks: List<Track>,
)

data class LibraryBackupSnapshot(
    val playlists: List<BackupPlaylistData>,
    val favourites: List<Track>,
)

class LibraryRepository(private val dao: AurisDao) {

    val likedTracks: Flow<List<Track>> = dao.observeLikedTracks().map { list ->
        list.map { it.toDomain() }
    }

    val likedIds: Flow<Set<String>> = dao.observeLikedIds().map { it.toSet() }

    val recentTracks: Flow<List<Track>> = dao.observeRecentTracks().map { list ->
        list.map { it.toDomain() }
    }

    val savedAlbums: Flow<List<AlbumSummary>> = dao.observeSavedByKind("ALBUM").map { list ->
        list.map {
            AlbumSummary(
                id = it.itemId,
                title = it.title,
                subtitle = it.subtitle,
                artworkUrl = it.artworkUrl,
            )
        }
    }

    val savedArtists: Flow<List<ArtistSummary>> = dao.observeSavedByKind("ARTIST").map { list ->
        list.map {
            ArtistSummary(
                id = it.itemId,
                name = it.title,
                subtitle = it.subtitle,
                artworkUrl = it.artworkUrl,
            )
        }
    }

    val savedKeys: Flow<Set<String>> = dao.observeSavedKeys().map { it.toSet() }

    val recentSearches: Flow<List<String>> = dao.observeRecentSearches().map { list ->
        list.map { it.query }
    }

    val playlists: Flow<List<PlaylistSummary>> = combine(
        dao.observePlaylists(),
        dao.observeAllPlaylistEntries(),
        dao.observeAllTracks(),
    ) { playlists, entries, tracks ->
        val trackMap = tracks.associateBy { it.id }
        val entriesByPlaylist = entries.groupBy { it.playlistId }
        playlists.map { p ->
            val items = entriesByPlaylist[p.id].orEmpty().mapNotNull { trackMap[it.trackId] }
            val previews = items.mapNotNull { it.artworkUrl }.distinct().take(4)
            PlaylistSummary(
                id = p.id,
                title = p.title,
                subtitle = p.note.ifBlank { "${items.size} ${if (items.size == 1) "song" else "songs"}" },
                artworkUrl = previews.firstOrNull(),
                isLocal = true,
                trackCount = items.size,
                previewArtworks = previews,
            )
        }
    }

    val listeningStats: Flow<ListeningStats> = combine(
        dao.observeHistoryEntries(),
        dao.observeAllTracks(),
        dao.observeLikedIds(),
        dao.observePlaylists(),
    ) { history, allTracks, liked, playlists ->
        computeStats(history, allTracks, liked.size, playlists.size)
    }

    fun observePlaylistTracks(playlistId: String): Flow<List<Track>> =
        dao.observePlaylistTracks(playlistId).map { list -> list.map { it.toDomain() } }

    suspend fun toggleLike(track: Track, currentlyLiked: Boolean) {
        dao.upsertTrack(TrackEntity.fromDomain(track))
        if (currentlyLiked) {
            dao.unlikeTrack(track.id)
        } else {
            dao.likeTrack(LikedTrackEntity(trackId = track.id))
        }
    }

    suspend fun recordPlay(track: Track, listenedMs: Long) {
        dao.upsertTrack(TrackEntity.fromDomain(track))
        dao.insertHistory(
            PlayHistoryEntity(
                trackId = track.id,
                playedAtMs = System.currentTimeMillis(),
                listenedMs = listenedMs.coerceAtLeast(track.durationMs.coerceAtMost(30_000L)),
            ),
        )
    }

    suspend fun createPlaylist(title: String, note: String = "", initialTrack: Track? = null): String {
        val id = "local_pl_${UUID.randomUUID().toString().take(8)}"
        dao.upsertPlaylist(PlaylistEntity(id = id, title = title.trim(), note = note.trim()))
        if (initialTrack != null) {
            addTrackToPlaylist(id, initialTrack)
        }
        return id
    }

    suspend fun upsertPlaylistWithTracks(
        playlistId: String,
        title: String,
        note: String,
        tracks: List<Track>,
    ): String {
        dao.upsertPlaylist(PlaylistEntity(id = playlistId, title = title.trim(), note = note.trim()))
        dao.clearPlaylistTracks(playlistId)
        if (tracks.isNotEmpty()) {
            dao.upsertTracks(tracks.map { TrackEntity.fromDomain(it) })
            tracks.forEachIndexed { idx, track ->
                dao.insertPlaylistTrack(
                    PlaylistTrackEntity(
                        playlistId = playlistId,
                        trackId = track.id,
                        position = idx,
                    ),
                )
            }
        }
        return playlistId
    }

    suspend fun renamePlaylist(playlistId: String, newTitle: String, newNote: String = "") {
        dao.upsertPlaylist(PlaylistEntity(id = playlistId, title = newTitle.trim(), note = newNote.trim()))
    }

    suspend fun deletePlaylist(playlistId: String) {
        dao.clearPlaylistTracks(playlistId)
        dao.deletePlaylist(playlistId)
    }

    suspend fun addTrackToPlaylist(playlistId: String, track: Track) {
        dao.upsertTrack(TrackEntity.fromDomain(track))
        val nextPos = dao.maxPlaylistPosition(playlistId) + 1
        dao.insertPlaylistTrack(
            PlaylistTrackEntity(
                playlistId = playlistId,
                trackId = track.id,
                position = nextPos,
            ),
        )
    }

    suspend fun removeTrackFromPlaylist(playlistId: String, trackId: String) {
        dao.removeTrackFromPlaylist(playlistId, trackId)
    }

    suspend fun toggleSaveAlbum(album: AlbumSummary, currentlySaved: Boolean) {
        val key = "album:${album.id}"
        if (currentlySaved) {
            dao.deleteSavedCollection(key)
        } else {
            dao.upsertSavedCollection(
                SavedCollectionEntity(
                    key = key,
                    kind = "ALBUM",
                    itemId = album.id,
                    title = album.title,
                    subtitle = album.subtitle,
                    artworkUrl = album.artworkUrl,
                ),
            )
        }
    }

    suspend fun toggleSaveArtist(artist: ArtistSummary, currentlySaved: Boolean) {
        val key = "artist:${artist.id}"
        if (currentlySaved) {
            dao.deleteSavedCollection(key)
        } else {
            dao.upsertSavedCollection(
                SavedCollectionEntity(
                    key = key,
                    kind = "ARTIST",
                    itemId = artist.id,
                    title = artist.name,
                    subtitle = artist.subtitle,
                    artworkUrl = artist.artworkUrl,
                ),
            )
        }
    }

    suspend fun addRecentSearch(query: String) {
        val clean = query.trim()
        if (clean.isNotBlank()) {
            dao.upsertSearch(RecentSearchEntity(query = clean))
        }
    }

    suspend fun removeRecentSearch(query: String) {
        dao.deleteSearch(query)
    }

    suspend fun clearRecentSearches() {
        dao.clearSearches()
    }

    suspend fun clearHistory() {
        dao.clearHistory()
    }

    /**
     * Imports a play history entry from YouTube Music without duplicating rows on re-sync.
     * Returns true if a new history row was inserted.
     */
    suspend fun recordImportedPlay(track: Track, playedAtMs: Long): Boolean {
        dao.upsertTrack(TrackEntity.fromDomain(track))
        if (dao.countHistoryForTrack(track.id) > 0) return false
        val duration = track.durationMs.takeIf { it > 0L } ?: 180_000L
        dao.insertHistory(
            PlayHistoryEntity(
                trackId = track.id,
                playedAtMs = playedAtMs,
                listenedMs = duration,
            ),
        )
        return true
    }

    /**
     * Imports a Liked Song from YouTube Music using OnConflictStrategy.IGNORE.
     */
    suspend fun saveImportedLike(track: Track) {
        dao.upsertTrack(TrackEntity.fromDomain(track))
        dao.insertLikeIfAbsent(LikedTrackEntity(trackId = track.id))
    }

    suspend fun saveQueue(tracks: List<Track>) {
        if (tracks.isEmpty()) {
            dao.clearSavedQueue()
            return
        }
        dao.upsertTracks(tracks.map { TrackEntity.fromDomain(it) })
        dao.clearSavedQueue()
        dao.insertSavedQueue(tracks.mapIndexed { index, track ->
            SavedQueueEntity(position = index, trackId = track.id)
        })
    }

    suspend fun loadQueue(): List<Track> = dao.loadSavedQueue().map { it.toDomain() }

    suspend fun getBackupSnapshot(): LibraryBackupSnapshot {
        val playlists = dao.observePlaylists().first()
        val allEntries = dao.observeAllPlaylistEntries().first()
        val allTracks = dao.observeAllTracks().first().associateBy { it.id }
        val entriesByPlaylist = allEntries.groupBy { it.playlistId }
        val backupPlaylists = playlists.map { pl ->
            val tracks = entriesByPlaylist[pl.id].orEmpty()
                .mapNotNull { allTracks[it.trackId]?.toDomain() }
            BackupPlaylistData(
                id = pl.id,
                title = pl.title,
                note = pl.note,
                createdAtMs = pl.createdAtMs,
                tracks = tracks,
            )
        }
        val favourites = dao.observeLikedTracks().first().map { it.toDomain() }
        return LibraryBackupSnapshot(
            playlists = backupPlaylists,
            favourites = favourites,
        )
    }

    /**
     * Safely merges backed-up playlists & favourites without wiping existing data.
     */
    suspend fun mergeBackupData(
        playlistsToMerge: List<BackupPlaylistData>,
        favouritesToMerge: List<Track>,
    ): Pair<Int, Int> {
        var favouritesAdded = 0
        val existingLiked = dao.observeLikedIds().first().toHashSet()
        favouritesToMerge.forEach { track ->
            dao.upsertTrack(TrackEntity.fromDomain(track))
            if (existingLiked.add(track.id)) {
                dao.insertLikeIfAbsent(LikedTrackEntity(trackId = track.id))
                favouritesAdded++
            }
        }

        val existingPlaylists = dao.observePlaylists().first()
        val existingById = existingPlaylists.associateBy { it.id }
        val existingByTitle = existingPlaylists.associateBy { it.title.trim().lowercase() }
        val existingEntries = dao.observeAllPlaylistEntries().first().groupBy { it.playlistId }
        var playlistsMerged = 0

        playlistsToMerge.forEach { incoming ->
            val cleanTitle = incoming.title.trim().ifBlank { "Imported Playlist" }
            val matched = existingById[incoming.id] ?: existingByTitle[cleanTitle.lowercase()]
            val targetId = if (matched != null) {
                matched.id
            } else {
                val newId = incoming.id.takeIf { it.isNotBlank() } ?: "local_pl_${UUID.randomUUID().toString().take(8)}"
                dao.upsertPlaylist(
                    PlaylistEntity(
                        id = newId,
                        title = cleanTitle,
                        note = incoming.note.trim(),
                        createdAtMs = incoming.createdAtMs.takeIf { it > 0L } ?: System.currentTimeMillis(),
                    ),
                )
                newId
            }

            val currentTrackIds = existingEntries[targetId].orEmpty().map { it.trackId }.toHashSet()
            var nextPos = dao.maxPlaylistPosition(targetId) + 1
            if (incoming.tracks.isNotEmpty()) {
                dao.upsertTracks(incoming.tracks.map { TrackEntity.fromDomain(it) })
                incoming.tracks.forEach { track ->
                    if (currentTrackIds.add(track.id)) {
                        dao.insertPlaylistTrack(
                            PlaylistTrackEntity(
                                playlistId = targetId,
                                trackId = track.id,
                                position = nextPos++,
                            ),
                        )
                    }
                }
            }
            playlistsMerged++
        }

        return playlistsMerged to favouritesAdded
    }

    private fun computeStats(
        history: List<PlayHistoryEntity>,
        allTracks: List<TrackEntity>,
        likedCount: Int,
        playlistCount: Int,
    ): ListeningStats {
        if (history.isEmpty()) {
            return ListeningStats(likedCount = likedCount, playlistCount = playlistCount)
        }
        val trackMap = allTracks.associateBy { it.id }
        val hourly = IntArray(24)
        val weekday = IntArray(7) // Mon..Sun
        val cal = Calendar.getInstance()
        val uniqueDays = mutableSetOf<Int>()
        var totalMs = 0L
        var localPlays = 0

        val artistCounts = mutableMapOf<String, MutableList<Pair<TrackEntity, Long>>>()
        val trackCounts = mutableMapOf<String, Pair<Int, Long>>()

        for (entry in history) {
            val t = trackMap[entry.trackId] ?: continue
            val duration = entry.listenedMs.coerceAtLeast(if (t.durationMs > 0) t.durationMs else 180_000L)
            totalMs += duration
            if (t.source == SourceOrigin.LOCAL.name) localPlays++

            cal.timeInMillis = entry.playedAtMs
            hourly[cal.get(Calendar.HOUR_OF_DAY)]++
            val dow = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7 // Mon=0 .. Sun=6
            weekday[dow]++
            val dayStamp = cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR)
            uniqueDays.add(dayStamp)

            val primaryArtist = t.artistName.substringBefore(",").trim().ifBlank { "Unknown" }
            artistCounts.getOrPut(primaryArtist) { mutableListOf() }.add(t to duration)

            val prev = trackCounts[t.id]
            trackCounts[t.id] = ((prev?.first ?: 0) + 1) to ((prev?.second ?: 0L) + duration)
        }

        val topArtists = artistCounts.entries
            .sortedByDescending { it.value.size }
            .take(8)
            .map { (name, list) ->
                val sample = list.first().first
                ArtistStat(
                    artistId = sample.artistId,
                    name = name,
                    artworkUrl = list.firstNotNullOfOrNull { it.first.artworkUrl },
                    playCount = list.size,
                    totalMs = list.sumOf { it.second },
                )
            }

        val topTracks = trackCounts.entries
            .sortedByDescending { it.value.first }
            .take(10)
            .mapNotNull { (id, stat) ->
                trackMap[id]?.let { entity ->
                    TrackStat(
                        track = entity.toDomain(),
                        playCount = stat.first,
                        totalMs = stat.second,
                    )
                }
            }

        val peakHour = hourly.indices.maxByOrNull { hourly[it] } ?: 22

        return ListeningStats(
            totalPlays = history.size,
            totalMs = totalMs,
            uniqueTracks = trackCounts.size,
            uniqueArtists = artistCounts.size,
            streakDays = uniqueDays.size.coerceAtLeast(1),
            peakHour = peakHour,
            hourlyDistribution = hourly.toList(),
            weekdayDistribution = weekday.toList(),
            topArtists = topArtists,
            topTracks = topTracks,
            localShare = if (history.isNotEmpty()) localPlays.toFloat() / history.size else 0f,
            likedCount = likedCount,
            playlistCount = playlistCount,
        )
    }
}
