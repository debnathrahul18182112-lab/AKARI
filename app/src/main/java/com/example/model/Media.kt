package com.example.model

import androidx.compose.runtime.Immutable

enum class SourceOrigin {
    YTMUSIC,
    SAAVN,
    LOCAL,
    ADDON,
}

@Immutable
data class ArtistRef(
    val id: String? = null,
    val name: String,
)

@Immutable
data class Track(
    val id: String,
    val title: String,
    val artists: List<ArtistRef>,
    val albumId: String? = null,
    val albumTitle: String? = null,
    val artworkUrl: String? = null,
    val durationMs: Long = 0L,
    val source: SourceOrigin = SourceOrigin.YTMUSIC,
    val localUri: String? = null,
    val localFolder: String? = null,
    val isExplicit: Boolean = false,
    val genre: String? = null,
    val addedAtMs: Long = 0L,
) {
    val artistText: String
        get() = artists.joinToString(", ") { it.name }.ifBlank { "Unknown Artist" }

    val primaryArtist: ArtistRef?
        get() = artists.firstOrNull()
}

@Immutable
data class AlbumSummary(
    val id: String,
    val title: String,
    val subtitle: String = "",
    val artistId: String? = null,
    val artworkUrl: String? = null,
    val year: String? = null,
    val isExplicit: Boolean = false,
)

@Immutable
data class ArtistSummary(
    val id: String,
    val name: String,
    val subtitle: String = "",
    val artworkUrl: String? = null,
)

@Immutable
data class PlaylistSummary(
    val id: String,
    val title: String,
    val subtitle: String = "",
    val artworkUrl: String? = null,
    val isLocal: Boolean = false,
    val trackCount: Int = 0,
    val previewArtworks: List<String> = emptyList(),
)

enum class StreamManifest {
    NONE,
    HLS,
    DASH,
}

@Immutable
data class PlayableStream(
    val url: String,
    val mimeType: String? = null,
    val codec: String? = null,
    val bitrateBps: Int = 0,
    val sampleRateHz: Int = 0,
    val contentLength: Long? = null,
    val headers: Map<String, String> = emptyMap(),
    val expiresAtMs: Long = Long.MAX_VALUE,
    val isLocal: Boolean = false,
    val manifest: StreamManifest = StreamManifest.NONE,
    val cacheKey: String? = null,
    val resolvedSource: SourceOrigin? = null,
)

