package com.example.model

import androidx.compose.runtime.Immutable

enum class RepeatMode {
    OFF,
    ALL,
    ONE,
}

enum class ArtworkTreatment(val label: String) {
    ORIGINAL("Original"),
    MONOCHROME("Monochrome"),
    HALFTONE("Halftone"),
    ASCII("ASCII"),
    DITHER("Dither"),
    ;

    fun next(): ArtworkTreatment = entries[(ordinal + 1) % entries.size]
}

enum class LyricsStyle(val label: String, val subtitle: String) {
    VERSE("Verse", "Word-by-word feathered sweep"),
    CONSTELLATIONS("Constellations", "Quiet starfield drifting with the vocal"),
    CONTINUOUS_LINE("Continuous line", "Single pen-traced white line on black"),
}

@Immutable
data class HeardFormat(
    val codec: String = "",
    val sampleRateHz: Int = 0,
    val bitDepth: Int = 0,
    val bitrateBps: Int = 0,
    val isLossless: Boolean = false,
) {
    val isKnown: Boolean
        get() = codec.isNotBlank() || sampleRateHz > 0 || bitrateBps > 0

    val badgeText: String
        get() {
            if (!isKnown) return ""
            val parts = buildList {
                if (isLossless) add("LOSSLESS")
                if (codec.isNotBlank()) add(codec.uppercase())
                if (bitDepth > 0 && sampleRateHz > 0) {
                    val khz = if (sampleRateHz % 1000 == 0) "${sampleRateHz / 1000}" else String.format("%.1f", sampleRateHz / 1000f)
                    add("${bitDepth}-BIT / ${khz} kHz")
                } else if (sampleRateHz > 0) {
                    val khz = if (sampleRateHz % 1000 == 0) "${sampleRateHz / 1000}" else String.format("%.1f", sampleRateHz / 1000f)
                    add("$khz kHz")
                }
                if (!isLossless && bitrateBps > 0) {
                    add("${bitrateBps / 1000} kbps")
                }
            }
            return parts.joinToString(" · ")
        }
}

@Immutable
data class PlaybackState(
    val queue: List<Track> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffle: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val heardFormat: HeardFormat = HeardFormat(),
    val activeSource: SourceOrigin? = null,
    val playbackSpeed: Float = 1.0f,
    val error: String? = null,
) {
    val currentTrack: Track?
        get() = queue.getOrNull(currentIndex)
}

@Immutable
data class FolderSummary(
    val path: String,
    val displayName: String,
    val trackCount: Int,
    val included: Boolean,
)

@Immutable
data class ArtistStat(
    val artistId: String?,
    val name: String,
    val artworkUrl: String?,
    val playCount: Int,
    val totalMs: Long,
)

@Immutable
data class TrackStat(
    val track: Track,
    val playCount: Int,
    val totalMs: Long,
)

@Immutable
data class ListeningStats(
    val totalPlays: Int = 0,
    val totalMs: Long = 0L,
    val uniqueTracks: Int = 0,
    val uniqueArtists: Int = 0,
    val streakDays: Int = 0,
    val peakHour: Int = 22,
    val hourlyDistribution: List<Int> = List(24) { 0 },
    val weekdayDistribution: List<Int> = List(7) { 0 },
    val topArtists: List<ArtistStat> = emptyList(),
    val topTracks: List<TrackStat> = emptyList(),
    val localShare: Float = 0f,
    val likedCount: Int = 0,
    val playlistCount: Int = 0,
)
