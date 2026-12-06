package com.reimp.music.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.reimp.music.model.LibraryTab
import com.reimp.music.model.Track
import com.reimp.music.model.UserPlaylist
import com.reimp.music.ui.components.TrackRowItem
import com.reimp.music.ui.theme.ReiMPTheme

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LibraryScreen(
    activeTab: LibraryTab,
    offlineTracks: List<Track>,
    isScanningOffline: Boolean,
    favorites: List<Track>,
    playlists: List<UserPlaylist>,
    recentTracks: List<Track>,
    currentTrackId: String?,
    favoriteIds: Set<String>,
    offlineIds: Set<String>,
    onSelectTab: (LibraryTab) -> Unit,
    onScanLocalMusic: () -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onRemoveFromPlaylist: (String, String) -> Unit,
    onPlayTrack: (Track, List<Track>?) -> Unit,
    onShufflePlay: (List<Track>) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onDownloadTrack: (Track) -> Unit,
    modifier: Modifier = Modifier,
) {
    var openPlaylistId by remember { mutableStateOf<String?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    val openedPlaylist = playlists.firstOrNull { it.id == openPlaylistId }

    Column(modifier = modifier.fillMaxSize()) {
        if (openedPlaylist != null) {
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
                    IconButton(onClick = { openPlaylistId = null }) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "Back")
                    }
                    Column {
                        Text(
                            text = openedPlaylist.name,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${openedPlaylist.tracks.size} tracks",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (openedPlaylist.tracks.isNotEmpty()) {
                    FilledTonalButton(
                        onClick = { onPlayTrack(openedPlaylist.tracks.first(), openedPlaylist.tracks) },
                        shape = RoundedCornerShape(999.dp),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Play")
                    }
                }
            }

            if (openedPlaylist.tracks.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        "Empty playlist — tap + on any song to add it here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 140.dp),
                ) {
                    items(openedPlaylist.tracks, key = { it.id }) { track ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TrackRowItem(
                                track = track,
                                isCurrent = track.id == currentTrackId,
                                isFavorite = track.id in favoriteIds,
                                isOffline = track.isOffline || track.id in offlineIds,
                                onPlay = { onPlayTrack(track, openedPlaylist.tracks) },
                                onToggleFavorite = { onToggleFavorite(track) },
                                onAddToPlaylist = { onAddToPlaylist(track) },
                                onDownload = { onDownloadTrack(track) },
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(onClick = { onRemoveFromPlaylist(openedPlaylist.id, track.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove")
                            }
                        }
                    }
                }
            }
            return
        }

        // Expressive Segmented Library Tabs
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            LibraryTab.entries.forEachIndexed { idx, tab ->
                SegmentedButton(
                    selected = tab == activeTab,
                    onClick = { onSelectTab(tab) },
                    shape = SegmentedButtonDefaults.itemShape(idx, LibraryTab.entries.size),
                ) {
                    Text(tab.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        when (activeTab) {
            LibraryTab.DOWNLOADS -> {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                ) {
                    FilledTonalButton(
                        onClick = onScanLocalMusic,
                        shape = RoundedCornerShape(999.dp),
                    ) {
                        Icon(Icons.Rounded.FolderOpen, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Scan Device")
                    }
                    if (offlineTracks.isNotEmpty()) {
                        OutlinedButton(
                            onClick = { onShufflePlay(offlineTracks) },
                            shape = RoundedCornerShape(999.dp),
                        ) {
                            Icon(Icons.Rounded.Shuffle, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Shuffle All")
                        }
                    }
                }

                if (isScanningOffline) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularWavyProgressIndicator()
                    }
                } else if (offlineTracks.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                "No offline music yet",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Download songs via Mornye (FLAC) or YouTube Music, or tap Scan Device to load your phone's music.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 140.dp),
                    ) {
                        items(offlineTracks, key = { it.localUri ?: it.id }) { track ->
                            TrackRowItem(
                                track = track,
                                isCurrent = track.id == currentTrackId,
                                isFavorite = track.id in favoriteIds,
                                isOffline = true,
                                onPlay = { onPlayTrack(track, offlineTracks) },
                                onToggleFavorite = { onToggleFavorite(track) },
                                onAddToPlaylist = { onAddToPlaylist(track) },
                                onDownload = { onDownloadTrack(track) },
                            )
                        }
                    }
                }
            }

            LibraryTab.FAVORITES -> {
                if (favorites.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            "Tap the heart icon on any track to save it here.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 140.dp),
                    ) {
                        item(key = "fav_actions") {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                FilledTonalButton(
                                    onClick = { onPlayTrack(favorites.first(), favorites) },
                                    shape = RoundedCornerShape(999.dp),
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Play All (${favorites.size})")
                                }
                                OutlinedButton(
                                    onClick = { onShufflePlay(favorites) },
                                    shape = RoundedCornerShape(999.dp),
                                ) {
                                    Icon(Icons.Rounded.Shuffle, null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Shuffle")
                                }
                            }
                        }
                        items(favorites, key = { it.id }) { track ->
                            TrackRowItem(
                                track = track,
                                isCurrent = track.id == currentTrackId,
                                isFavorite = true,
                                isOffline = track.isOffline || track.id in offlineIds,
                                onPlay = { onPlayTrack(track, favorites) },
                                onToggleFavorite = { onToggleFavorite(track) },
                                onAddToPlaylist = { onAddToPlaylist(track) },
                                onDownload = { onDownloadTrack(track) },
                            )
                        }
                    }
                }
            }

            LibraryTab.PLAYLISTS -> {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                ) {
                    Text("${playlists.size} Playlists", style = MaterialTheme.typography.titleMedium)
                    FilledTonalButton(
                        onClick = { showCreateDialog = true },
                        shape = RoundedCornerShape(999.dp),
                    ) {
                        Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New Playlist")
                    }
                }

                if (playlists.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            "Create custom playlists for your streaming and offline tracks.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 140.dp),
                    ) {
                        items(playlists, key = { it.id }) { pl ->
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(22.dp))
                                    .clickable { openPlaylistId = pl.id },
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(14.dp),
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        modifier = Modifier.size(48.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                Icons.Rounded.QueueMusic,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(pl.name, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "${pl.tracks.size} tracks",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    IconButton(onClick = { onDeletePlaylist(pl.id) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete playlist")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            LibraryTab.RECENT -> {
                if (recentTracks.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            "Songs you play will show up here.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 140.dp),
                    ) {
                        items(recentTracks, key = { "rec_${it.id}" }) { track ->
                            TrackRowItem(
                                track = track,
                                isCurrent = track.id == currentTrackId,
                                isFavorite = track.id in favoriteIds,
                                isOffline = track.isOffline || track.id in offlineIds,
                                onPlay = { onPlayTrack(track, recentTracks) },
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

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Create Playlist") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = { Text("Late Night Drives") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (name.isNotBlank()) {
                            onCreatePlaylist(name.trim())
                            showCreateDialog = false
                        }
                    },
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF121016)
@Composable
private fun LibraryScreenPreview() {
    val track = Track(
        id = "1",
        title = "Blinding Lights",
        artist = "The Weeknd",
        durationText = "3:20",
        localUri = "content://local/1",
        audioQualityBadge = "FLAC",
    )
    ReiMPTheme {
        LibraryScreen(
            activeTab = LibraryTab.DOWNLOADS,
            offlineTracks = listOf(track),
            isScanningOffline = false,
            favorites = listOf(track),
            playlists = listOf(UserPlaylist("p1", "Lossless Favorites", listOf(track))),
            recentTracks = listOf(track),
            currentTrackId = "1",
            favoriteIds = setOf("1"),
            offlineIds = setOf("1"),
            onSelectTab = {},
            onScanLocalMusic = {},
            onCreatePlaylist = {},
            onDeletePlaylist = {},
            onRemoveFromPlaylist = { _, _ -> },
            onPlayTrack = { _, _ -> },
            onShufflePlay = {},
            onToggleFavorite = {},
            onAddToPlaylist = {},
            onDownloadTrack = {},
            modifier = Modifier.padding(16.dp),
        )
    }
}
