package com.reimp.music.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NorthWest
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.reimp.music.model.SearchAlbum
import com.reimp.music.model.SearchArtist
import com.reimp.music.model.SearchFilter
import com.reimp.music.model.SearchResultsBundle
import com.reimp.music.model.Track
import com.reimp.music.ui.components.ArtworkBox
import com.reimp.music.ui.components.TrackRowItem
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
    favoriteIds: Set<String>,
    offlineIds: Set<String>,
    onQueryChange: (String) -> Unit,
    onSearchSubmit: (String) -> Unit,
    onFilterSelect: (SearchFilter) -> Unit,
    onClearHistory: () -> Unit,
    onOpenAlbum: (SearchAlbum) -> Unit,
    onOpenArtist: (SearchArtist) -> Unit,
    onCloseBrowse: () -> Unit,
    onPlayTrack: (Track, List<Track>?) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onDownloadTrack: (Track) -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current

    Column(modifier = modifier.fillMaxSize()) {
        if (browseTitle != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    IconButton(onClick = onCloseBrowse) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "Back")
                    }
                    Text(
                        text = browseTitle,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (browseTracks.isNotEmpty()) {
                    FilledTonalButton(
                        onClick = { onPlayTrack(browseTracks.first(), browseTracks) },
                        shape = RoundedCornerShape(999.dp),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Play All")
                    }
                }
            }

            if (isLoadingBrowse) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularWavyProgressIndicator()
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 140.dp),
                ) {
                    items(browseTracks, key = { it.id }) { track ->
                        TrackRowItem(
                            track = track,
                            isCurrent = track.id == currentTrackId,
                            isFavorite = track.id in favoriteIds,
                            isOffline = track.id in offlineIds,
                            onPlay = { onPlayTrack(track, browseTracks) },
                            onToggleFavorite = { onToggleFavorite(track) },
                            onAddToPlaylist = { onAddToPlaylist(track) },
                            onDownload = { onDownloadTrack(track) },
                        )
                    }
                }
            }
            return
        }

        // Expressive Pill Search Bar
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text("Songs, albums, artists, lyrics...") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(999.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(
                onSearch = {
                    focusManager.clearFocus()
                    onSearchSubmit(query)
                },
            ),
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(10.dp))

        // Filter Chips
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            items(SearchFilter.entries, key = { it.name }) { filter ->
                FilterChip(
                    selected = filter == activeFilter,
                    onClick = {
                        focusManager.clearFocus()
                        onFilterSelect(filter)
                    },
                    label = { Text(filter.label) },
                    shape = RoundedCornerShape(999.dp),
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        when {
            isSearching -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularWavyProgressIndicator()
                }
            }

            suggestions.isNotEmpty() -> {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    contentPadding = PaddingValues(bottom = 140.dp),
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
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                        ) {
                            Icon(
                                Icons.Rounded.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(12.dp))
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
                Column(modifier = Modifier.fillMaxSize()) {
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
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            searchHistory.forEach { term ->
                                AssistChip(
                                    onClick = {
                                        focusManager.clearFocus()
                                        onSearchSubmit(term)
                                    },
                                    label = { Text(term) },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.History, null, Modifier.size(16.dp))
                                    },
                                    shape = RoundedCornerShape(999.dp),
                                )
                            }
                        }
                    } else {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = "Search YouTube Music tracks, albums, or artists",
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
                        contentPadding = PaddingValues(bottom = 140.dp),
                    ) {
                        if (results.artists.isNotEmpty()) {
                            item(key = "artists_section") {
                                Column {
                                    Text(
                                        "Artists",
                                        style = MaterialTheme.typography.titleLarge,
                                        modifier = Modifier.padding(bottom = 8.dp),
                                    )
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        items(results.artists, key = { it.browseId }) { artist ->
                                            Surface(
                                                shape = RoundedCornerShape(22.dp),
                                                color = MaterialTheme.colorScheme.surfaceContainer,
                                                modifier = Modifier
                                                    .width(120.dp)
                                                    .clip(RoundedCornerShape(22.dp))
                                                    .clickable { onOpenArtist(artist) },
                                            ) {
                                                Column(
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    modifier = Modifier.padding(10.dp),
                                                ) {
                                                    ArtworkBox(
                                                        url = artist.artworkUrl,
                                                        contentDescription = artist.name,
                                                        modifier = Modifier
                                                            .size(80.dp)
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
                        }

                        if (results.albums.isNotEmpty()) {
                            item(key = "albums_section") {
                                Column {
                                    Text(
                                        "Albums",
                                        style = MaterialTheme.typography.titleLarge,
                                        modifier = Modifier.padding(bottom = 8.dp),
                                    )
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        items(results.albums, key = { it.browseId }) { album ->
                                            Surface(
                                                shape = RoundedCornerShape(22.dp),
                                                color = MaterialTheme.colorScheme.surfaceContainer,
                                                modifier = Modifier
                                                    .width(148.dp)
                                                    .clip(RoundedCornerShape(22.dp))
                                                    .clickable { onOpenAlbum(album) },
                                            ) {
                                                Column(modifier = Modifier.padding(10.dp)) {
                                                    ArtworkBox(
                                                        url = album.artworkUrl,
                                                        contentDescription = album.title,
                                                        modifier = Modifier
                                                            .size(128.dp)
                                                            .clip(RoundedCornerShape(16.dp)),
                                                    )
                                                    Spacer(Modifier.height(8.dp))
                                                    Text(
                                                        text = album.title,
                                                        style = MaterialTheme.typography.titleMedium,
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
                        }

                        if (results.tracks.isNotEmpty()) {
                            item(key = "songs_header") {
                                Text("Songs", style = MaterialTheme.typography.titleLarge)
                            }
                            items(results.tracks, key = { it.id }) { track ->
                                TrackRowItem(
                                    track = track,
                                    isCurrent = track.id == currentTrackId,
                                    isFavorite = track.id in favoriteIds,
                                    isOffline = track.id in offlineIds,
                                    onPlay = { onPlayTrack(track, results.tracks) },
                                    onToggleFavorite = { onToggleFavorite(track) },
                                    onAddToPlaylist = { onAddToPlaylist(track) },
                                    onDownload = { onDownloadTrack(track) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF121016)
@Composable
private fun SearchScreenPreview() {
    ReiMPTheme {
        SearchScreen(
            query = "daft punk",
            activeFilter = SearchFilter.ALL,
            suggestions = emptyList(),
            searchHistory = listOf("daft punk", "weeknd"),
            results = SearchResultsBundle(
                tracks = listOf(Track("1", "Instant Crush", "Daft Punk", durationText = "5:37")),
                albums = listOf(SearchAlbum("MPRE1", "Random Access Memories", "Daft Punk", "2013")),
                artists = listOf(SearchArtist("UC1", "Daft Punk")),
            ),
            isSearching = false,
            browseTitle = null,
            browseTracks = emptyList(),
            isLoadingBrowse = false,
            currentTrackId = "1",
            favoriteIds = setOf("1"),
            offlineIds = emptySet(),
            onQueryChange = {},
            onSearchSubmit = {},
            onFilterSelect = {},
            onClearHistory = {},
            onOpenAlbum = {},
            onOpenArtist = {},
            onCloseBrowse = {},
            onPlayTrack = { _, _ -> },
            onToggleFavorite = {},
            onAddToPlaylist = {},
            onDownloadTrack = {},
            modifier = Modifier.padding(16.dp),
        )
    }
}
