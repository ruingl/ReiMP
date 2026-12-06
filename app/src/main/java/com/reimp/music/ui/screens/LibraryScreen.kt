package com.reimp.music.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.reimp.music.model.LibraryTab
import com.reimp.music.model.Track
import com.reimp.music.model.UserPlaylist
import com.reimp.music.ui.components.TrackRowItem
import com.reimp.music.ui.components.bouncyClickable
import com.reimp.music.ui.theme.ReiMPTheme

/**
 * PixelPlayer-inspired Library screen:
 * Deep tonal Material You gradient header + ALL-CAPS pill tab strip with tiny underline indicator
 * + rounded top obsidian sheet containing Shuffle pill + clean rounded track cards.
 */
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
    isPlaying: Boolean,
    offlineIds: Set<String>,
    onSelectTab: (LibraryTab) -> Unit,
    onScanLocalMusic: () -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onRemoveFromPlaylist: (String, String) -> Unit,
    onPlayTrack: (Track, List<Track>?) -> Unit,
    onShufflePlay: (List<Track>) -> Unit,
    onTrackMoreClick: (Track) -> Unit,
    modifier: Modifier = Modifier,
) {
    var openPlaylistId by remember { mutableStateOf<String?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    val openedPlaylist = playlists.firstOrNull { it.id == openPlaylistId }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.background,
                    ),
                    endY = 720f,
                ),
            )
            .statusBarsPadding(),
    ) {
        if (openedPlaylist != null) {
            // Playlist Detail Header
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
                            .clickable { openPlaylistId = null },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = openedPlaylist.name,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${openedPlaylist.tracks.size} tracks",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (openedPlaylist.tracks.isNotEmpty()) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { onPlayTrack(openedPlaylist.tracks.first(), openedPlaylist.tracks) },
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Play", style = MaterialTheme.typography.labelLarge)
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
                if (openedPlaylist.tracks.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "No tracks yet — tap ⋮ on any song to add it here.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 16.dp, bottom = 175.dp),
                    ) {
                        items(openedPlaylist.tracks, key = { it.id }) { track ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TrackRowItem(
                                    track = track,
                                    isCurrent = track.id == currentTrackId,
                                    isOffline = track.isOffline || track.id in offlineIds,
                                    isPlaying = isPlaying,
                                    onPlay = { onPlayTrack(track, openedPlaylist.tracks) },
                                    onMoreClick = { onTrackMoreClick(track) },
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(onClick = { onRemoveFromPlaylist(openedPlaylist.id, track.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove")
                                }
                            }
                        }
                    }
                }
            }
            return
        }

        // PixelPlayer Bold Tinted Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 16.dp),
        ) {
            Text(
                text = "Library",
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onScanLocalMusic),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.FolderOpen,
                        contentDescription = "Scan device audio",
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }

        // PixelPlayer Horizontal ALL-CAPS Expressive Pill Tabs
        LazyRow(
            contentPadding = PaddingValues(horizontal = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            items(LibraryTab.entries, key = { it.name }) { tab ->
                val selected = tab == activeTab
                val bg by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLowest,
                    animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                    label = "libTabBg",
                )
                val fg by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                    label = "libTabFg",
                )
                val indicatorW by animateDpAsState(
                    targetValue = if (selected) 26.dp else 0.dp,
                    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                    label = "libIndW",
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = bg,
                        contentColor = fg,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .bouncyClickable(pressedScale = 0.93f) { onSelectTab(tab) },
                    ) {
                        Text(
                            text = tab.label.uppercase(),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp,
                            modifier = Modifier.padding(horizontal = 22.dp, vertical = 13.dp),
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .width(indicatorW)
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        // Rounded Top Obsidian Sheet Container (PixelPlayer Signature)
        Surface(
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
        ) {
            val activeTrackList = when (activeTab) {
                LibraryTab.DOWNLOADS -> offlineTracks
                LibraryTab.FAVORITES -> favorites
                LibraryTab.RECENT -> recentTracks
                LibraryTab.PLAYLISTS -> emptyList()
            }

            Column(modifier = Modifier.fillMaxSize()) {
                // Sheet Action Bar: Expressive Shuffle Pill + Circular Secondary Action
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                ) {
                    if (activeTab == LibraryTab.PLAYLISTS) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { showCreateDialog = true },
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 11.dp),
                            ) {
                                Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("New Playlist", style = MaterialTheme.typography.titleSmall)
                            }
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable(enabled = activeTrackList.isNotEmpty()) {
                                    onShufflePlay(activeTrackList)
                                },
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 11.dp),
                            ) {
                                Icon(Icons.Rounded.Shuffle, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Shuffle", style = MaterialTheme.typography.titleSmall)
                            }
                        }
                    }

                    Text(
                        text = when (activeTab) {
                            LibraryTab.DOWNLOADS -> "${offlineTracks.size} offline"
                            LibraryTab.FAVORITES -> "${favorites.size} liked"
                            LibraryTab.PLAYLISTS -> "${playlists.size} lists"
                            LibraryTab.RECENT -> "${recentTracks.size} played"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                AnimatedContent(
                    targetState = activeTab,
                    transitionSpec = {
                        (fadeIn() + slideInVertically { it / 16 }).togetherWith(fadeOut())
                    },
                    label = "libContent",
                ) { tab ->
                    when (tab) {
                        LibraryTab.DOWNLOADS -> {
                            if (isScanningOffline) {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    CircularWavyProgressIndicator()
                                }
                            } else if (offlineTracks.isEmpty()) {
                                EmptyLibraryState(
                                    title = "No offline songs yet",
                                    subtitle = "Download tracks via Mornye FLAC or YouTube Music, or tap the folder icon above to scan your phone.",
                                )
                            } else {
                                TrackListContent(
                                    tracks = offlineTracks,
                                    currentTrackId = currentTrackId,
                                    isPlaying = isPlaying,
                                    offlineIds = offlineIds,
                                    forceOfflineBadge = true,
                                    onPlay = { t -> onPlayTrack(t, offlineTracks) },
                                    onMore = onTrackMoreClick,
                                )
                            }
                        }

                        LibraryTab.FAVORITES -> {
                            if (favorites.isEmpty()) {
                                EmptyLibraryState(
                                    title = "No favorites yet",
                                    subtitle = "Heart your favorite tracks in the player or via ⋮ to collect them here.",
                                )
                            } else {
                                TrackListContent(
                                    tracks = favorites,
                                    currentTrackId = currentTrackId,
                                    isPlaying = isPlaying,
                                    offlineIds = offlineIds,
                                    forceOfflineBadge = false,
                                    onPlay = { t -> onPlayTrack(t, favorites) },
                                    onMore = onTrackMoreClick,
                                )
                            }
                        }

                        LibraryTab.RECENT -> {
                            if (recentTracks.isEmpty()) {
                                EmptyLibraryState(
                                    title = "Nothing played yet",
                                    subtitle = "Tracks you stream or play offline will appear here.",
                                )
                            } else {
                                TrackListContent(
                                    tracks = recentTracks,
                                    currentTrackId = currentTrackId,
                                    isPlaying = isPlaying,
                                    offlineIds = offlineIds,
                                    forceOfflineBadge = false,
                                    onPlay = { t -> onPlayTrack(t, recentTracks) },
                                    onMore = onTrackMoreClick,
                                )
                            }
                        }

                        LibraryTab.PLAYLISTS -> {
                            if (playlists.isEmpty()) {
                                EmptyLibraryState(
                                    title = "No playlists yet",
                                    subtitle = "Tap New Playlist to organize both streaming and offline tracks.",
                                )
                            } else {
                                LazyColumn(
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 175.dp),
                                ) {
                                    items(playlists, key = { it.id }) { pl ->
                                        Surface(
                                            shape = RoundedCornerShape(20.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainer,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(20.dp))
                                                .bouncyClickable(pressedScale = 0.97f) { openPlaylistId = pl.id },
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(12.dp),
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(14.dp),
                                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                                    modifier = Modifier.size(50.dp),
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Icon(
                                                            Icons.Rounded.QueueMusic,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                        )
                                                    }
                                                }
                                                Spacer(Modifier.width(14.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(pl.name, style = MaterialTheme.typography.titleMedium)
                                                    Text(
                                                        "${pl.tracks.size} tracks",
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                                IconButton(onClick = { onDeletePlaylist(pl.id) }) {
                                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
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

@Composable
private fun TrackListContent(
    tracks: List<Track>,
    currentTrackId: String?,
    isPlaying: Boolean,
    offlineIds: Set<String>,
    forceOfflineBadge: Boolean,
    onPlay: (Track) -> Unit,
    onMore: (Track) -> Unit,
) {
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 175.dp),
    ) {
        items(tracks, key = { it.localUri ?: it.id }) { track ->
            TrackRowItem(
                track = track,
                isCurrent = track.id == currentTrackId,
                isOffline = forceOfflineBadge || track.isOffline || track.id in offlineIds,
                isPlaying = isPlaying,
                onPlay = { onPlay(track) },
                onMoreClick = { onMore(track) },
            )
        }
    }
}

@Composable
private fun EmptyLibraryState(title: String, subtitle: String) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F16)
@Composable
private fun LibraryScreenPreview() {
    val tracks = listOf(
        Track("1", "1x1 (feat. Nova Twins)", "Bring Me The Horizon", localUri = "content://1", audioQualityBadge = "FLAC"),
        Track("2", "Be Yourself", "Audioslave", localUri = "content://2", audioQualityBadge = "FLAC"),
        Track("3", "Breaking the Habit", "Linkin Park", localUri = "content://3", audioQualityBadge = "M4A"),
    )
    ReiMPTheme(useDynamicSystemColor = false) {
        LibraryScreen(
            activeTab = LibraryTab.DOWNLOADS,
            offlineTracks = tracks,
            isScanningOffline = false,
            favorites = tracks,
            playlists = listOf(UserPlaylist("p1", "Lossless Favorites", tracks)),
            recentTracks = tracks,
            currentTrackId = "1",
            isPlaying = true,
            offlineIds = setOf("1", "2", "3"),
            onSelectTab = {},
            onScanLocalMusic = {},
            onCreatePlaylist = {},
            onDeletePlaylist = {},
            onRemoveFromPlaylist = { _, _ -> },
            onPlayTrack = { _, _ -> },
            onShufflePlay = {},
            onTrackMoreClick = {},
        )
    }
}
