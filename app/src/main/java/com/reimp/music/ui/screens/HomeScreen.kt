package com.reimp.music.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.reimp.music.data.download.MusicDownloader
import com.reimp.music.model.DownloadSource
import com.reimp.music.model.HomeShelf
import com.reimp.music.model.Track
import com.reimp.music.ui.components.ArtworkBox
import com.reimp.music.ui.components.DownloadSourceDropdown
import com.reimp.music.ui.components.TrackCardItem
import com.reimp.music.ui.components.bouncyClickable
import com.reimp.music.ui.theme.HeroMixTextStyle
import com.reimp.music.ui.theme.ReiMPTheme

/**
 * PixelPlayer's signature upright-artwork diagonal stadium/capsule clipping shape.
 */
private val DiagonalCapsuleShape = GenericShape { size, _ ->
    val w = size.width
    val h = size.height
    val pillW = w * 1.05f
    val pillH = h * 0.56f
    val rect = Rect(
        left = (w - pillW) / 2f,
        top = (h - pillH) / 2f,
        right = (w + pillW) / 2f,
        bottom = (h + pillH) / 2f,
    )
    val basePath = Path().apply {
        addRoundRect(
            androidx.compose.ui.geometry.RoundRect(
                rect = rect,
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(pillH / 2f, pillH / 2f),
            ),
        )
    }
    val matrix = Matrix().apply {
        translate(w / 2f, h / 2f)
        rotateZ(-42f)
        translate(-w / 2f, -h / 2f)
    }
    basePath.transform(matrix)
    addPath(basePath)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HomeScreen(
    shelves: List<HomeShelf>,
    recentTracks: List<Track>,
    offlineTracks: List<Track>,
    offlineIds: Set<String>,
    isLoading: Boolean,
    errorMessage: String?,
    downloadSource: DownloadSource,
    mornyeApiUrl: String,
    onSelectDownloadSource: (DownloadSource) -> Unit,
    onMornyeApiUrlChange: (String) -> Unit,
    onResetMornyeApiUrl: () -> Unit,
    onPlayTrack: (Track, List<Track>?) -> Unit,
    onTrackMoreClick: (Track) -> Unit,
    onOpenOfflineLibrary: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Pool tracks for PixelPlayer's hero "Your Mix" collage
    val heroPool = (recentTracks + offlineTracks + shelves.flatMap { it.tracks }).distinctBy { it.id }

    LazyColumn(
        contentPadding = PaddingValues(bottom = 175.dp),
        verticalArrangement = Arrangement.spacedBy(26.dp),
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        // Minimal PixelPlayer Top Action Bar
        item(key = "home_top_bar") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Text(
                        text = "ReiMP",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    DownloadSourceDropdown(
                        selected = downloadSource,
                        mornyeApiUrl = mornyeApiUrl,
                        onSelect = onSelectDownloadSource,
                        onMornyeApiUrlChange = onMornyeApiUrlChange,
                        onResetMornyeApiUrl = onResetMornyeApiUrl,
                    )
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onOpenOfflineLibrary),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.OfflinePin,
                                contentDescription = "Offline Library",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }

        // Monumental PixelPlayer "Your Mix" Hero + Large Circular Play FAB
        item(key = "your_mix_hero") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Your\nMix",
                            style = HeroMixTextStyle,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = if (offlineTracks.isNotEmpty()) {
                                "Today's Mix • ${offlineTracks.size} offline"
                            } else {
                                "Today's Mix for you"
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    // Iconic Giant Circular Pastel Play FAB with spring squish
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .size(88.dp)
                            .clip(CircleShape)
                            .bouncyClickable(enabled = heroPool.isNotEmpty(), pressedScale = 0.90f) {
                                val shuffled = heroPool.shuffled()
                                onPlayTrack(shuffled.first(), shuffled)
                            },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Play Your Mix",
                                modifier = Modifier.size(38.dp),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(26.dp))

                // Iconic PixelPlayer Geometric Collage with gentle organic float
                if (heroPool.isNotEmpty()) {
                    val centerTrack = heroPool.getOrNull(0)
                    val topLeftTrack = heroPool.getOrNull(1) ?: centerTrack
                    val bottomRightTrack = heroPool.getOrNull(2) ?: centerTrack

                    val floatTransition = rememberInfiniteTransition(label = "heroFloat")
                    val floatY by floatTransition.animateFloat(
                        initialValue = -5f,
                        targetValue = 5f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 3600, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Reverse,
                        ),
                        label = "floatY",
                    )

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(248.dp),
                    ) {
                        // Upper-Left Satellite Disc
                        if (topLeftTrack != null) {
                            ArtworkBox(
                                url = topLeftTrack.artworkUrl,
                                contentDescription = topLeftTrack.title,
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .offset(x = 6.dp, y = 10.dp)
                                    .graphicsLayer { translationY = floatY }
                                    .size(92.dp)
                                    .clip(CircleShape)
                                    .bouncyClickable(pressedScale = 0.90f) { onPlayTrack(topLeftTrack, heroPool) },
                            )
                        }

                        // Center Diagonal Stadium Pill Artwork
                        if (centerTrack != null) {
                            ArtworkBox(
                                url = centerTrack.artworkUrl,
                                contentDescription = centerTrack.title,
                                modifier = Modifier
                                    .size(240.dp)
                                    .graphicsLayer { translationY = -floatY * 0.6f }
                                    .clip(DiagonalCapsuleShape)
                                    .bouncyClickable(pressedScale = 0.94f) { onPlayTrack(centerTrack, heroPool) },
                            )
                        }

                        // Lower-Right Satellite Disc
                        if (bottomRightTrack != null) {
                            ArtworkBox(
                                url = bottomRightTrack.artworkUrl,
                                contentDescription = bottomRightTrack.title,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .offset(x = (-6).dp, y = (-8).dp)
                                    .graphicsLayer { translationY = floatY * 0.9f }
                                    .size(90.dp)
                                    .clip(CircleShape)
                                    .bouncyClickable(pressedScale = 0.90f) { onPlayTrack(bottomRightTrack, heroPool) },
                            )
                        }
                    }
                } else if (isLoading) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                    ) {
                        CircularWavyProgressIndicator()
                    }
                }
            }
        }

        if (!errorMessage.isNullOrBlank()) {
            item(key = "home_error") {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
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

        if (recentTracks.isNotEmpty()) {
            item(key = "recent_shelf") {
                Column {
                    Text(
                        text = "Jump Back In",
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                    )
                    Spacer(Modifier.height(6.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        items(recentTracks.take(12), key = { "rec_${it.id}" }) { track ->
                            TrackCardItem(
                                track = track,
                                isOffline = track.isOffline || track.id in offlineIds,
                                onPlay = { onPlayTrack(track, recentTracks) },
                                onMoreClick = { onTrackMoreClick(track) },
                            )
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
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                )
                Spacer(Modifier.height(6.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    items(shelf.tracks, key = { "${shelf.title}_${it.id}" }) { track ->
                        TrackCardItem(
                            track = track,
                            isOffline = track.id in offlineIds,
                            onPlay = { onPlayTrack(track, shelf.tracks) },
                            onMoreClick = { onTrackMoreClick(track) },
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F16)
@Composable
private fun HomeScreenPreview() {
    val sample = listOf(
        Track(id = "1", title = "The Emptiness Machine", artist = "Linkin Park", durationText = "3:10"),
        Track(id = "2", title = "Big Me", artist = "Foo Fighters", durationText = "2:12"),
        Track(id = "3", title = "1x1", artist = "Bring Me The Horizon", durationText = "3:29"),
    )
    ReiMPTheme(useDynamicSystemColor = false) {
        HomeScreen(
            shelves = listOf(HomeShelf("Quick Picks", sample)),
            recentTracks = sample,
            offlineTracks = listOf(sample[0]),
            offlineIds = setOf("1"),
            isLoading = false,
            errorMessage = null,
            downloadSource = DownloadSource.MORNYE,
            mornyeApiUrl = MusicDownloader.DEFAULT_MORNYE_API_URL,
            onSelectDownloadSource = {},
            onMornyeApiUrlChange = {},
            onResetMornyeApiUrl = {},
            onPlayTrack = { _, _ -> },
            onTrackMoreClick = {},
            onOpenOfflineLibrary = {},
            onRetry = {},
        )
    }
}
