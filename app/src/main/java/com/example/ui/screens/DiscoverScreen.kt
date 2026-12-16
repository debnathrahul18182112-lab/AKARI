package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AlbumSummary
import com.example.model.ArtistSummary
import com.example.model.MoodGenreTile
import com.example.model.PlaylistSummary
import com.example.model.SearchFilter
import com.example.model.SearchResults
import com.example.model.Shelf
import com.example.model.Track
import com.example.ui.DetailLoadState
import com.example.ui.design.AurisColophon
import com.example.ui.design.GlassPillButton
import com.example.ui.design.aurisGlass
import com.example.ui.theme.AurisColors
import com.example.ui.theme.AurisType

@Composable
fun DiscoverScreen(
    query: String,
    filter: SearchFilter,
    suggestions: List<String>,
    recentSearches: List<String>,
    searchState: DetailLoadState<SearchResults>,
    exploreShelves: List<Shelf>,
    currentTrackId: String?,
    onQueryChange: (String) -> Unit,
    onSubmitSearch: (String) -> Unit,
    onSelectFilter: (SearchFilter) -> Unit,
    onRemoveRecent: (String) -> Unit,
    onClearRecent: () -> Unit,
    onOpenCharts: () -> Unit,
    onOpenMoods: () -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onTrackMore: (Track) -> Unit,
    onOpenAlbum: (AlbumSummary) -> Unit,
    onOpenArtist: (ArtistSummary) -> Unit,
    onOpenPlaylist: (PlaylistSummary) -> Unit,
    onOpenMood: (MoodGenreTile) -> Unit,
    onOpenBrowse: (String, String?, String) -> Unit,
) {
    val keyboard = LocalSoftwareKeyboardController.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(AurisColors.ScreenCanvas)
            .statusBarsPadding()
            .testTag("discover_list"),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        item(key = "header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 56.dp),
            ) {
                Text(text = "AKARI · ROOM II", style = AurisType.MicroCaps)
                Text(text = "Discover", style = AurisType.RoomScript)
            }
        }

        // Glass Search Field with Neon Midnight cyan-to-magenta gradient rim
        item(key = "search_bar") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .height(54.dp)
                    .aurisGlass(CircleShape, neonBorder = AurisColors.IsGlowy)
                    .padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Search",
                    tint = AurisColors.InkSecondary,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(12.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            text = stringResource(R.string.search_placeholder),
                            style = AurisType.TrackTitle.copy(color = AurisColors.InkTertiary),
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = AurisType.TrackTitle,
                        cursorBrush = SolidColor(AurisColors.Ink),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                keyboard?.hide()
                                onSubmitSearch(query)
                            },
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("discover_search_input"),
                    )
                }
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear search",
                            tint = AurisColors.InkSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        // Live suggestions while typing
        if (suggestions.isNotEmpty()) {
            item(key = "suggestions") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .aurisGlass(RoundedCornerShape(18.dp))
                        .padding(vertical = 6.dp),
                ) {
                    suggestions.forEach { suggestion ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    keyboard?.hide()
                                    onSubmitSearch(suggestion)
                                }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = AurisColors.InkTertiary,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(text = suggestion, style = AurisType.TrackTitle)
                        }
                    }
                }
            }
        }

        // Active Search Results
        if (query.isNotBlank() && (searchState.loading || searchState.data != null)) {
            item(key = "search_filters") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(SearchFilter.entries) { f ->
                        val active = f == filter
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .then(
                                    if (active) Modifier.background(AurisColors.Accent, CircleShape)
                                    else Modifier.aurisGlass(CircleShape),
                                )
                                .clickable { onSelectFilter(f) }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                        ) {
                            Text(
                                text = f.label.uppercase(),
                                style = AurisType.MicroCaps.copy(
                                    color = if (active) MaterialTheme.colorScheme.onPrimary else AurisColors.Ink,
                                ),
                            )
                        }
                    }
                }
            }

            if (searchState.loading) {
                item(key = "search_loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            color = AurisColors.Ink,
                            strokeWidth = 1.5.dp,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }
            } else {
                val results = searchState.data
                if (results != null && results.localMatches.isNotEmpty()) {
                    item(key = "local_search_results") {
                        Column {
                            EditorialSectionHeader(title = "On this phone", strapline = "LOCAL MATCHES")
                            Spacer(Modifier.height(8.dp))
                            results.localMatches.forEach { t ->
                                TrackListRow(
                                    track = t,
                                    isPlaying = t.id == currentTrackId,
                                    onClick = { onPlayTrack(t, results.localMatches) },
                                    onMoreClick = { onTrackMore(t) },
                                )
                            }
                        }
                    }
                }
                val shelves = results?.shelves.orEmpty()
                if (shelves.isEmpty() && results?.localMatches.isNullOrEmpty()) {
                    item(key = "no_results") {
                        Text(
                            text = "Nothing matched \"$query\".",
                            style = AurisType.EditorialBody,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 20.dp),
                        )
                    }
                } else {
                    items(shelves, key = { it.id }) { shelf ->
                        RenderShelf(
                            shelf = shelf,
                            currentTrackId = currentTrackId,
                            onPlayTrack = { track, _ -> onPlayTrack(track, listOf(track)) },
                            onTrackMore = onTrackMore,
                            onOpenAlbum = onOpenAlbum,
                            onOpenArtist = onOpenArtist,
                            onOpenPlaylist = onOpenPlaylist,
                            onOpenMood = onOpenMood,
                            onMoreShelf = onOpenBrowse,
                        )
                    }
                }
            }
        } else {
            // Quick Editorial Portals (Charts + Moods)
            item(key = "portals") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    GlassPillButton(
                        text = "Charts",
                        leadingIcon = Icons.Rounded.Leaderboard,
                        onClick = onOpenCharts,
                        testTag = "discover_charts_button",
                        modifier = Modifier.weight(1f),
                    )
                    GlassPillButton(
                        text = "Moods",
                        leadingIcon = Icons.Rounded.Explore,
                        onClick = onOpenMoods,
                        testTag = "discover_moods_button",
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Recent Searches
            if (recentSearches.isNotEmpty()) {
                item(key = "recent_searches") {
                    Column {
                        EditorialSectionHeader(
                            title = "Recent searches",
                            actionLabel = "Clear",
                            onAction = onClearRecent,
                        )
                        Spacer(Modifier.height(10.dp))
                        recentSearches.take(6).forEach { q ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSubmitSearch(q) }
                                    .padding(horizontal = 20.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.History,
                                    contentDescription = null,
                                    tint = AurisColors.InkTertiary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(14.dp))
                                Text(
                                    text = q,
                                    style = AurisType.TrackTitle,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(onClick = { onRemoveRecent(q) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Remove search",
                                        tint = AurisColors.InkTertiary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Live Explore Shelves
            items(exploreShelves, key = { it.id }) { shelf ->
                RenderShelf(
                    shelf = shelf,
                    currentTrackId = currentTrackId,
                    onPlayTrack = onPlayTrack,
                    onTrackMore = onTrackMore,
                    onOpenAlbum = onOpenAlbum,
                    onOpenArtist = onOpenArtist,
                    onOpenPlaylist = onOpenPlaylist,
                    onOpenMood = onOpenMood,
                    onMoreShelf = onOpenBrowse,
                )
            }
        }

        item(key = "colophon") {
            AurisColophon()
        }
    }
}
