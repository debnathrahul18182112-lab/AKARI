package com.example.model

import androidx.compose.runtime.Immutable

@Immutable
sealed interface ShelfItem {
    @Immutable
    data class SongItem(val track: Track) : ShelfItem

    @Immutable
    data class AlbumItem(val album: AlbumSummary) : ShelfItem

    @Immutable
    data class ArtistItem(val artist: ArtistSummary) : ShelfItem

    @Immutable
    data class PlaylistItem(val playlist: PlaylistSummary) : ShelfItem

    @Immutable
    data class MoodItem(val tile: MoodGenreTile) : ShelfItem
}

enum class ShelfStyle {
    CARDS,
    QUICK_PICKS,
    RANKED_SONGS,
    MOODS,
}

@Immutable
data class Shelf(
    val id: String,
    val title: String,
    val strapline: String? = null,
    val items: List<ShelfItem>,
    val style: ShelfStyle = ShelfStyle.CARDS,
    val moreBrowseId: String? = null,
    val moreParams: String? = null,
)

@Immutable
data class MoodChip(
    val label: String,
    val browseId: String,
    val params: String,
)

@Immutable
data class HomePage(
    val chips: List<MoodChip> = emptyList(),
    val shelves: List<Shelf> = emptyList(),
    val continuation: String? = null,
)

@Immutable
data class MoodGenreTile(
    val title: String,
    val browseId: String,
    val params: String? = null,
    val accentHex: Long = 0xFF222222L,
)

@Immutable
data class MoodsSection(
    val title: String,
    val tiles: List<MoodGenreTile>,
)

enum class SearchFilter(val label: String, val ytParams: String?) {
    ALL("All", null),
    SONGS("Songs", "EgWKAQIIAWoKEAkQBRAKEAMQBA%3D%3D"),
    VIDEOS("Videos", "EgWKAQIQAWoKEAkQBRAKEAMQBA%3D%3D"),
    ALBUMS("Albums", "EgWKAQIYAWoKEAkQBRAKEAMQBA%3D%3D"),
    ARTISTS("Artists", "EgWKAQIgAWoKEAkQBRAKEAMQBA%3D%3D"),
    PLAYLISTS("Playlists", "EgeKAQQoAEABagoQAxAEEAoQCRAF"),
}

@Immutable
data class SearchResults(
    val query: String,
    val shelves: List<Shelf> = emptyList(),
    val localMatches: List<Track> = emptyList(),
)

@Immutable
data class AlbumPage(
    val id: String,
    val title: String,
    val artistName: String,
    val artistId: String? = null,
    val year: String? = null,
    val description: String? = null,
    val artworkUrl: String? = null,
    val tracks: List<Track> = emptyList(),
    val otherVersions: List<AlbumSummary> = emptyList(),
)

@Immutable
data class ArtistPage(
    val id: String,
    val name: String,
    val description: String? = null,
    val subscribers: String? = null,
    val artworkUrl: String? = null,
    val topSongs: List<Track> = emptyList(),
    val shelves: List<Shelf> = emptyList(),
)

@Immutable
data class PlaylistPage(
    val id: String,
    val title: String,
    val subtitle: String? = null,
    val author: String? = null,
    val artworkUrl: String? = null,
    val tracks: List<Track> = emptyList(),
    val isLocal: Boolean = false,
)

@Immutable
data class CountryOption(
    val code: String,
    val name: String,
)

@Immutable
data class ChartsPage(
    val selectedCountry: CountryOption,
    val countries: List<CountryOption> = emptyList(),
    val shelves: List<Shelf> = emptyList(),
)

@Immutable
data class BrowsePage(
    val title: String,
    val shelves: List<Shelf> = emptyList(),
)
