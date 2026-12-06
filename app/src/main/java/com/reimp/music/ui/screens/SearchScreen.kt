package com.reimp.music.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NorthWest
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.reimp.music.data.download.MusicDownloader
import com.reimp.music.model.DownloadSource
import com.reimp.music.model.SearchAlbum
import com.reimp.music.model.SearchArtist
import com.reimp.music.model.SearchFilter
import com.reimp.music.model.SearchResultsBundle
import com.reimp.music.model.Track
import com.reimp.music.ui.components.ArtworkBox
import com.reimp.music.ui.components.DownloadSourceDropdown
import com.reimp.music.ui.components.TrackRowItem
import com.reimp.music.ui.components.bouncyClickable
import com.reimp.music.ui.theme.ReiMPTheme

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    query: String,
    activeFilter: SearchFilter,
    suggestions: List<String>,
    searchHistory: List<String>,
    results: SearchResultsBundle,
    isSearching: Boolean,
    browseTitle: String?,
    browseTracks: List<Track>,
    isLoadingBrowse: Boolean,
    currentTrackId: String?,
    isPlaying: Boolean,
    offlineIds: Set<String>,
    downloadSource: DownloadSource,
    mornyeApiUrl: String,
    onSelectDownloadSource: (DownloadSource) -> Unit,
    onMornyeApiUrlChange: (String) -> Unit,
    onResetMornyeApiUrl: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSearchSubmit: (String) -> Unit,
    onFilterSelect: (SearchFilter) -> Unit,
    onClearHistory: () -> Unit,
    onOpenAlbum: (SearchAlbum) -> Unit,
    onOpenArtist: (SearchArtist) -> Unit,
    onCloseBrowse: () -> Unit,
    onPlayTrack: (Track, List<Track>?) -> Unit,
    onTrackMoreClick: (Track) -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.background,
                    ),
                    endY = 640f,
                ),
            )
            .statusBarsPadding(),
    ) {
        if (browseTitle != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .bouncyClickable(pressedScale = 0.90f, onClick = onCloseBrowse),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = browseTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (browseTracks.isNotEmpty()) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier
                            .clip(CircleShape)
                            .bouncyClickable(pressedScale = 0.94f) {
                                onPlayTrack(browseTracks.first(), browseTracks)
                            },
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Play All", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp),
            ) {
                if (isLoadingBrowse) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularWavyProgressIndicator()
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 16.dp, bottom = 175.dp),
                    ) {
                        items(browseTracks, key = { it.id }) { track ->
                            TrackRowItem(
                                track = track,
                                isCurrent = track.id == currentTrackId,
                                isPlaying = isPlaying,
                                isOffline = track.id in offlineIds,
                                onPlay = { onPlayTrack(track, browseTracks) },
                                onMoreClick = { onTrackMoreClick(track) },
                            )
                        }
                    }
                }
            }
            return
        }

        // Bold PixelPlayer Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 14.dp),
        ) {
            Text(
                text = "Search",
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.primary,
            )
            DownloadSourceDropdown(
                selected = downloadSource,
                mornyeApiUrl = mornyeApiUrl,
                onSelect = onSelectDownloadSource,
                onMornyeApiUrlChange = onMornyeApiUrlChange,
                onResetMornyeApiUrl = onResetMornyeApiUrl,
            )
        }

        // Borderless Soft Pill Search Bar
        TextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = {
                Text(
                    "Search YouTube Music...",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            leadingIcon = {
                Icon(
                    Icons.Rounded.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(999.dp),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(
                onSearch = {
                    focusManager.clearFocus()
                    onSearchSubmit(query)
                },
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp),
        )

        Spacer(Modifier.height(12.dp))

        // PixelPlayer ALL-CAPS Pill Filter Strip
        LazyRow(
            contentPadding = PaddingValues(horizontal = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            items(SearchFilter.entries, key = { it.name }) { filter ->
                val selected = filter == activeFilter
                val containerColor by animateColorAsState(
                    targetValue = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLowest
                    },
                    animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                    label = "searchFilterBg",
                )
                val contentColor by animateColorAsState(
                    targetValue = if (selected) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                    label = "searchFilterFg",
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = containerColor,
                    contentColor = contentColor,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .bouncyClickable(pressedScale = 0.93f) {
                            focusManager.clearFocus()
                            onFilterSelect(filter)
                        },
                ) {
                    Text(
                        text = filter.label.uppercase(),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Rounded Top Sheet Results Area
        Surface(
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
        ) {
            when {
                isSearching -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularWavyProgressIndicator()
                    }
                }

                suggestions.isNotEmpty() -> {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 175.dp),
                    ) {
                        items(suggestions, key = { it }) { suggestion ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable {
                                        focusManager.clearFocus()
                                        onSearchSubmit(suggestion)
                                    }
                                    .padding(horizontal = 14.dp, vertical = 14.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(14.dp))
                                Text(
                                    text = suggestion,
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(
                                    Icons.Rounded.NorthWest,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }

                query.isBlank() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                    ) {
                        if (searchHistory.isNotEmpty()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("Recent Searches", style = MaterialTheme.typography.titleMedium)
                                TextButton(onClick = onClearHistory) { Text("Clear") }
                            }
                            Spacer(Modifier.height(6.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                searchHistory.forEach { term ->
                                    AssistChip(
                                        onClick = {
                                            focusManager.clearFocus()
                                            onSearchSubmit(term)
                                        },
                                        label = { Text(term) },
                                        leadingIcon = { Icon(Icons.Rounded.History, null, Modifier.size(16.dp)) },
                                        shape = RoundedCornerShape(999.dp),
                                    )
                                }
                            }
                        } else {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(
                                    text = "Discover songs, albums, and artists",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                else -> {
                    val hasResults = results.tracks.isNotEmpty() || results.albums.isNotEmpty() || results.artists.isNotEmpty()
                    if (!hasResults) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = "No results found for \"$query\"",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 16.dp, bottom = 175.dp),
                        ) {
                            if (results.artists.isNotEmpty()) {
                                item(key = "artists_row") {
                                    Column {
                                        Text("Artists", style = MaterialTheme.typography.titleLarge)
                                        Spacer(Modifier.height(10.dp))
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                            items(results.artists, key = { it.browseId }) { artist ->
                                                Column(
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    modifier = Modifier
                                                        .width(100.dp)
                                                        .clip(RoundedCornerShape(18.dp))
                                                        .bouncyClickable(pressedScale = 0.94f) { onOpenArtist(artist) }
                                                        .padding(vertical = 4.dp),
                                                ) {
                                                    ArtworkBox(
                                                        url = artist.artworkUrl,
                                                        contentDescription = artist.name,
                                                        modifier = Modifier
                                                            .size(86.dp)
                                                            .clip(CircleShape),
                                                    )
                                                    Spacer(Modifier.height(8.dp))
                                                    Text(
                                                        text = artist.name,
                                                        style = MaterialTheme.typography.labelLarge,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            if (results.albums.isNotEmpty()) {
                                item(key = "albums_row") {
                                    Column {
                                        Text("Albums", style = MaterialTheme.typography.titleLarge)
                                        Spacer(Modifier.height(10.dp))
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                            items(results.albums, key = { it.browseId }) { album ->
                                                Column(
                                                    modifier = Modifier
                                                        .width(138.dp)
                                                        .clip(RoundedCornerShape(20.dp))
                                                        .bouncyClickable(pressedScale = 0.95f) { onOpenAlbum(album) },
                                                ) {
                                                    ArtworkBox(
                                                        url = album.artworkUrl,
                                                        contentDescription = album.title,
                                                        modifier = Modifier
                                                            .size(138.dp)
                                                            .clip(RoundedCornerShape(20.dp)),
                                                    )
                                                    Spacer(Modifier.height(8.dp))
                                                    Text(
                                                        text = album.title,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    Text(
                                                        text = album.artist,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            if (results.tracks.isNotEmpty()) {
                                item(key = "songs_title") {
                                    Text("Songs", style = MaterialTheme.typography.titleLarge)
                                }
                                items(results.tracks, key = { it.id }) { track ->
                                    TrackRowItem(
                                        track = track,
                                        isCurrent = track.id == currentTrackId,
                                        isPlaying = isPlaying,
                                        isOffline = track.id in offlineIds,
                                        onPlay = { onPlayTrack(track, results.tracks) },
                                        onMoreClick = { onTrackMoreClick(track) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F16)
@Composable
private fun SearchScreenPreview() {
    ReiMPTheme(useDynamicSystemColor = false) {
        SearchScreen(
            query = "linkin park",
            activeFilter = SearchFilter.ALL,
            suggestions = emptyList(),
            searchHistory = listOf("linkin park", "daft punk"),
            results = SearchResultsBundle(
                tracks = listOf(Track("1", "The Emptiness Machine", "Linkin Park", durationText = "3:10")),
                albums = listOf(SearchAlbum("MPRE1", "From Zero", "Linkin Park", "2024")),
                artists = listOf(SearchArtist("UC1", "Linkin Park")),
            ),
            isSearching = false,
            browseTitle = null,
            browseTracks = emptyList(),
            isLoadingBrowse = false,
            currentTrackId = "1",
            isPlaying = true,
            offlineIds = emptySet(),
            downloadSource = DownloadSource.MORNYE,
            mornyeApiUrl = MusicDownloader.DEFAULT_MORNYE_API_URL,
            onSelectDownloadSource = {},
            onMornyeApiUrlChange = {},
            onResetMornyeApiUrl = {},
            onQueryChange = {},
            onSearchSubmit = {},
            onFilterSelect = {},
            onClearHistory = {},
            onOpenAlbum = {},
            onOpenArtist = {},
            onCloseBrowse = {},
            onPlayTrack = { _, _ -> },
            onTrackMoreClick = {},
        )
    }
}
