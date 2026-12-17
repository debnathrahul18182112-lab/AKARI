package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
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
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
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
import com.example.ui.design.GlassPillButton
import com.example.ui.design.softSurface
import com.example.ui.theme.AurisColors
import com.example.ui.theme.AurisPaletteTheme
import com.example.ui.theme.AurisType

@OptIn(ExperimentalLayoutApi::class)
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
    @Suppress("UNUSED_PARAMETER") onOpenTheme: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    hasMiniPlayer: Boolean = false,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val isAmoled = AurisColors.theme == AurisPaletteTheme.AMOLED_BLACK ||
        AurisColors.theme == AurisPaletteTheme.AMOLED_GHOST
    val navBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomContentPadding = (if (hasMiniPlayer) 168.dp else 104.dp) + navBottomPadding

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AurisColors.ScreenCanvas)
            .statusBarsPadding(),
    ) {
        // Clean Top Bar (Theme & Settings >= 48.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Search",
                style = AurisType.WordmarkScript.copy(
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = AurisColors.Ink,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("top_settings_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Settings",
                        tint = AurisColors.Ink,
                    )
                }
            }
        }

        // Clean 16.dp 8% White Search Bar (48.dp+ height)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp)
                .defaultMinSize(minHeight = 52.dp)
                .softSurface(shape = RoundedCornerShape(16.dp), elevated = isAmoled)
                .padding(start = 16.dp, end = 4.dp),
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
                        style = AurisType.TrackTitle.copy(
                            fontSize = 14.sp,
                            color = AurisColors.InkSecondary,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = AurisType.TrackTitle,
                    cursorBrush = SolidColor(AurisColors.Accent),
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
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear search",
                        tint = AurisColors.InkSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("discover_list"),
            contentPadding = PaddingValues(top = 12.dp, bottom = bottomContentPadding),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            // Live query suggestions
            if (suggestions.isNotEmpty()) {
                item(key = "suggestions") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .softSurface(shape = RoundedCornerShape(16.dp), elevated = true)
                            .padding(vertical = 4.dp),
                    ) {
                        suggestions.forEach { suggestion ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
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
                                    tint = AurisColors.InkSecondary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = suggestion,
                                    style = AurisType.TrackTitle,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            // Active Search Results
            if (query.isNotBlank() && (searchState.loading || searchState.data != null || searchState.error != null)) {
                item(key = "search_filters") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(SearchFilter.entries) { f ->
                            val active = f == filter
                            val chipShape = CircleShape
                            Box(
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 44.dp)
                                    .clip(chipShape)
                                    .then(
                                        if (active) {
                                            Modifier.background(AurisColors.AlyaAccentGradient, chipShape)
                                        } else {
                                            Modifier
                                                .background(AurisColors.SurfaceCardToken, chipShape)
                                                .border(1.dp, AurisColors.BorderSubtle, chipShape)
                                        },
                                    )
                                    .clickable { onSelectFilter(f) }
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = f.label,
                                    style = AurisType.CapsuleCaps.copy(
                                        fontSize = 13.sp,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                                        color = if (active) AurisColors.OnAlyaAccent else Color.White.copy(alpha = 0.78f),
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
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
                                color = AurisColors.Accent,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }
                } else {
                    val results = searchState.data
                    if (results != null && results.localMatches.isNotEmpty()) {
                        item(key = "local_search_results") {
                            Column {
                                EditorialSectionHeader(title = "On This Device", strapline = "LOCAL MATCHES")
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
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp)
                                    .softSurface(shape = RoundedCornerShape(16.dp), elevated = isAmoled)
                                    .padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    text = searchState.error ?: "Nothing matched \"$query\".",
                                    style = AurisType.EditorialBody.copy(
                                        fontSize = 14.sp,
                                        color = AurisColors.InkSecondary,
                                    ),
                                )
                                GlassPillButton(
                                    text = "Retry",
                                    leadingIcon = Icons.Rounded.Refresh,
                                    filled = true,
                                    onClick = {
                                        keyboard?.hide()
                                        onSubmitSearch(query)
                                    },
                                    testTag = "discover_retry_button",
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    } else {
                        items(shelves, key = { it.id }) { shelf ->
                            RenderUnifiedShelfRows(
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
                // Quick Portals (Charts + Moods)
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

                // Recent Search Chips
                if (recentSearches.isNotEmpty()) {
                    item(key = "recent_searches") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            EditorialSectionHeader(
                                title = "Recent Searches",
                                actionLabel = "Clear",
                                onAction = onClearRecent,
                            )
                            FlowRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                recentSearches.take(8).forEach { q ->
                                    RecentSearchChip(
                                        query = q,
                                        isAmoled = isAmoled,
                                        onSelect = {
                                            keyboard?.hide()
                                            onSubmitSearch(q)
                                        },
                                        onRemove = { onRemoveRecent(q) },
                                    )
                                }
                            }
                        }
                    }
                }

                // Explore Shelves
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
        }
    }
}

@Composable
private fun RecentSearchChip(
    query: String,
    isAmoled: Boolean,
    onSelect: () -> Unit,
    onRemove: () -> Unit,
) {
    Row(
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .softSurface(shape = RoundedCornerShape(16.dp), elevated = isAmoled)
            .clickable(onClick = onSelect)
            .padding(start = 14.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.History,
            contentDescription = null,
            tint = AurisColors.InkSecondary,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = query,
            style = AurisType.TrackTitle.copy(fontSize = 13.sp, color = AurisColors.Ink),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        IconButton(
            onClick = onRemove,
            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Remove $query",
                tint = AurisColors.InkSecondary,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}
