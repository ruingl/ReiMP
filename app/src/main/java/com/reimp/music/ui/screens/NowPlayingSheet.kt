package com.reimp.music.ui.screens

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.reimp.music.data.download.MusicDownloader
import com.reimp.music.model.DownloadSource
import com.reimp.music.model.LyricsResult
import com.reimp.music.model.Track
import com.reimp.music.ui.components.ArtworkBox
import com.reimp.music.ui.components.DownloadSplitButton
import com.reimp.music.ui.components.LyricsPanel
import com.reimp.music.ui.components.WavySeekBar
import com.reimp.music.ui.theme.ReiMPTheme

private enum class NowPlayingTab(val label: String) {
    PLAYER("Player"),
    LYRICS("Lyrics"),
    QUEUE("Up Next"),
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun NowPlayingSheet(
    track: Track,
    queue: List<Track>,
    isPlaying: Boolean,
    isBuffering: Boolean,
    isFavorite: Boolean,
    shuffleEnabled: Boolean,
    repeatOneEnabled: Boolean,
    positionMs: Long,
    durationMs: Long,
    lyrics: LyricsResult?,
    isLoadingLyrics: Boolean,
    downloadSource: DownloadSource,
    mornyeApiUrl: String,
    onSelectDownloadSource: (DownloadSource) -> Unit,
    onMornyeApiUrlChange: (String) -> Unit,
    onResetMornyeApiUrl: () -> Unit,
    onDownloadClick: (Track) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeatOne: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onPlayQueueTrack: (Track) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedTab by remember { mutableIntStateOf(0) }

    // Material 3 Expressive spring-physics shape morphing Play/Pause control
    val playCorner by animateDpAsState(
        targetValue = if (isPlaying) 22.dp else 40.dp,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "playMorph",
    )

    val safeDuration = durationMs.coerceAtLeast(1L)
    val progress = (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.58f),
                        MaterialTheme.colorScheme.surface,
                        MaterialTheme.colorScheme.surface,
                    ),
                ),
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Close")
                }

                SingleChoiceSegmentedButtonRow {
                    NowPlayingTab.entries.forEachIndexed { index, tab ->
                        SegmentedButton(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            shape = SegmentedButtonDefaults.itemShape(index, NowPlayingTab.entries.size),
                            icon = {
                                when (tab) {
                                    NowPlayingTab.PLAYER -> Unit
                                    NowPlayingTab.LYRICS -> Icon(Icons.Rounded.Lyrics, null, Modifier.size(16.dp))
                                    NowPlayingTab.QUEUE -> Icon(Icons.Rounded.QueueMusic, null, Modifier.size(16.dp))
                                }
                            },
                        ) {
                            Text(tab.label)
                        }
                    }
                }

                IconButton(onClick = { onAddToPlaylist(track) }) {
                    Icon(Icons.Rounded.PlaylistAdd, contentDescription = "Add to playlist")
                }
            }

            when (NowPlayingTab.entries[selectedTab]) {
                NowPlayingTab.PLAYER -> {
                    Spacer(Modifier.height(8.dp))

                    // Expressive Squircle Album Art
                    Surface(
                        shape = RoundedCornerShape(32.dp),
                        shadowElevation = 18.dp,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f),
                    ) {
                        ArtworkBox(
                            url = track.artworkUrl,
                            contentDescription = track.title,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    Spacer(Modifier.height(18.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.padding(bottom = 6.dp),
                            ) {
                                Text(
                                    text = if (track.isOffline) {
                                        "Offline • ${track.audioQualityBadge ?: "LOCAL"}"
                                    } else {
                                        "Streaming • YouTube Music"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                )
                            }
                            Text(
                                text = track.title,
                                style = MaterialTheme.typography.headlineMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = track.artist,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        IconButton(onClick = { onToggleFavorite(track) }) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = "Favorite",
                                tint = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    WavySeekBar(
                        progress = progress,
                        isPlaying = isPlaying,
                        onSeekFraction = { frac -> onSeekTo((frac * safeDuration).toLong()) },
                    )

                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(formatTime(positionMs), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(formatTime(durationMs), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    Spacer(Modifier.height(14.dp))

                    // Expressive Playback Controls
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        IconButton(onClick = onToggleShuffle) {
                            Icon(
                                imageVector = Icons.Rounded.Shuffle,
                                contentDescription = "Shuffle",
                                tint = if (shuffleEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        FilledTonalIconButton(
                            onClick = onPrevious,
                            modifier = Modifier.size(54.dp),
                        ) {
                            Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", modifier = Modifier.size(28.dp))
                        }

                        FilledIconButton(
                            onClick = onTogglePlayPause,
                            shape = RoundedCornerShape(playCorner),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            modifier = Modifier.size(76.dp),
                        ) {
                            if (isBuffering) {
                                CircularWavyProgressIndicator(
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(32.dp),
                                )
                            } else {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = "Play or Pause",
                                    modifier = Modifier.size(38.dp),
                                )
                            }
                        }

                        FilledTonalIconButton(
                            onClick = onNext,
                            modifier = Modifier.size(54.dp),
                        ) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = "Next", modifier = Modifier.size(28.dp))
                        }

                        IconButton(onClick = onToggleRepeatOne) {
                            Icon(
                                imageVector = if (repeatOneEnabled) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                                contentDescription = "Repeat",
                                tint = if (repeatOneEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Spacer(Modifier.weight(1f))

                    // Expressive SplitButtonLayout for Download + Source Dropdown
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp),
                    ) {
                        DownloadSplitButton(
                            selectedSource = downloadSource,
                            mornyeApiUrl = mornyeApiUrl,
                            isOffline = track.isOffline,
                            onDownloadClick = { onDownloadClick(track) },
                            onSelectSource = onSelectDownloadSource,
                            onMornyeApiUrlChange = onMornyeApiUrlChange,
                            onResetMornyeApiUrl = onResetMornyeApiUrl,
                        )
                    }
                }

                NowPlayingTab.LYRICS -> {
                    LyricsPanel(
                        lyrics = lyrics,
                        isLoading = isLoadingLyrics,
                        positionMs = positionMs,
                        onSeekTo = onSeekTo,
                        modifier = Modifier
                            .weight(1f)
                            .padding(top = 8.dp),
                    )
                }

                NowPlayingTab.QUEUE -> {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .padding(top = 8.dp),
                    ) {
                        items(queue, key = { it.id }) { qTrack ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(
                                        if (qTrack.id == track.id) {
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainer
                                        },
                                    )
                                    .clickable { onPlayQueueTrack(qTrack) }
                                    .padding(10.dp),
                            ) {
                                ArtworkBox(
                                    url = qTrack.artworkThumbUrl.ifBlank { qTrack.artworkUrl },
                                    contentDescription = qTrack.title,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(12.dp)),
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        qTrack.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        qTrack.artist,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text(
                                    qTrack.durationText,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "$min:${sec.toString().padStart(2, '0')}"
}

@Preview(showBackground = true, backgroundColor = 0xFF121016)
@Composable
private fun NowPlayingSheetPreview() {
    val track = Track("1", "After Hours", "The Weeknd", durationSec = 361, durationText = "6:01")
    ReiMPTheme {
        NowPlayingSheet(
            track = track,
            queue = listOf(track),
            isPlaying = true,
            isBuffering = false,
            isFavorite = true,
            shuffleEnabled = false,
            repeatOneEnabled = false,
            positionMs = 124_000L,
            durationMs = 361_000L,
            lyrics = null,
            isLoadingLyrics = false,
            downloadSource = DownloadSource.MORNYE,
            mornyeApiUrl = MusicDownloader.DEFAULT_MORNYE_API_URL,
            onSelectDownloadSource = {},
            onMornyeApiUrlChange = {},
            onResetMornyeApiUrl = {},
            onDownloadClick = {},
            onToggleFavorite = {},
            onAddToPlaylist = {},
            onToggleShuffle = {},
            onToggleRepeatOne = {},
            onTogglePlayPause = {},
            onSeekTo = {},
            onNext = {},
            onPrevious = {},
            onPlayQueueTrack = {},
            onDismiss = {},
        )
    }
}
