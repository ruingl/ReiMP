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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.reimp.music.model.HomeShelf
import com.reimp.music.model.Track
import com.reimp.music.ui.components.TrackCardItem
import com.reimp.music.ui.theme.ReiMPTheme

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HomeScreen(
    shelves: List<HomeShelf>,
    recentTracks: List<Track>,
    offlineTracks: List<Track>,
    offlineIds: Set<String>,
    isLoading: Boolean,
    errorMessage: String?,
    onPlayTrack: (Track, List<Track>?) -> Unit,
    onDownloadTrack: (Track) -> Unit,
    onOpenOfflineLibrary: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (isLoading && shelves.isEmpty()) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularWavyProgressIndicator()
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Loading YouTube Music...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        return
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(22.dp),
        contentPadding = PaddingValues(bottom = 140.dp, top = 4.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        if (offlineTracks.isNotEmpty()) {
            item(key = "offline_hero") {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(28.dp))
                        .clickable(onClick = onOpenOfflineLibrary),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.OfflinePin,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(28.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Offline Library Ready",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                                Text(
                                    text = "${offlineTracks.size} saved & local tracks",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                )
                            }
                        }
                        FilledTonalButton(
                            onClick = { onPlayTrack(offlineTracks.first(), offlineTracks) },
                            shape = RoundedCornerShape(999.dp),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Play")
                        }
                    }
                }
            }
        }

        if (recentTracks.isNotEmpty()) {
            item(key = "recent_shelf") {
                Column {
                    Text(
                        text = "Jump Back In",
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.padding(bottom = 10.dp),
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(recentTracks.take(12), key = { "recent_${it.id}" }) { track ->
                            TrackCardItem(
                                track = track,
                                isOffline = track.isOffline || track.id in offlineIds,
                                onPlay = { onPlayTrack(track, recentTracks) },
                                onDownload = { onDownloadTrack(track) },
                            )
                        }
                    }
                }
            }
        }

        if (!errorMessage.isNullOrBlank()) {
            item(key = "home_error") {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(16.dp),
                    ) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = onRetry) {
                            Icon(Icons.Rounded.Refresh, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Retry")
                        }
                    }
                }
            }
        }

        items(shelves, key = { it.title }) { shelf ->
            Column {
                Text(
                    text = shelf.title,
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.padding(bottom = 10.dp),
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(shelf.tracks, key = { "${shelf.title}_${it.id}" }) { track ->
                        TrackCardItem(
                            track = track,
                            isOffline = track.id in offlineIds,
                            onPlay = { onPlayTrack(track, shelf.tracks) },
                            onDownload = { onDownloadTrack(track) },
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF121016)
@Composable
private fun HomeScreenPreview() {
    val sample = listOf(
        Track(id = "1", title = "Starboy", artist = "The Weeknd", durationText = "3:50"),
        Track(id = "2", title = "Midnight City", artist = "M83", durationText = "4:03", localUri = "content://a", audioQualityBadge = "FLAC"),
    )
    ReiMPTheme {
        HomeScreen(
            shelves = listOf(HomeShelf("Quick Picks", sample)),
            recentTracks = sample,
            offlineTracks = listOf(sample[1]),
            offlineIds = setOf("2"),
            isLoading = false,
            errorMessage = null,
            onPlayTrack = { _, _ -> },
            onDownloadTrack = {},
            onOpenOfflineLibrary = {},
            onRetry = {},
            modifier = Modifier.padding(16.dp),
        )
    }
}
