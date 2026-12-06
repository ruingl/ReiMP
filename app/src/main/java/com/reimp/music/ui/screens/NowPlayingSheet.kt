package com.reimp.music.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.reimp.music.data.download.MusicDownloader
import com.reimp.music.model.DownloadSource
import com.reimp.music.model.LyricLine
import com.reimp.music.model.LyricsResult
import com.reimp.music.model.Track
import com.reimp.music.ui.components.ArtworkBox
import com.reimp.music.ui.components.DownloadSplitButton
import com.reimp.music.ui.components.WavySeekBar
import com.reimp.music.ui.components.bouncyClickable
import com.reimp.music.ui.theme.LocalPlayerColors
import com.reimp.music.ui.theme.ReiMPTheme

private enum class FullPlayerView {
    PLAYER,
    LYRICS,
    QUEUE,
}

/**
 * PixelPlayer-inspired Full Now Playing Sheet:
 * - Rich saturated album-art monochrome surface (LocalPlayerColors)
 * - Connected Lyrics + Queue top-right pill button pair
 * - Large centered squircle artwork + centered title/artist
 * - Thick animated wavy seekbar
 * - 3-piece sculptural transport row (two large circular skip buttons + giant morphing squircle Play/Pause)
 * - Dark translucent bottom capsule dock (Shuffle, Repeat, Favorite, Download/Playlist)
 * - Dedicated PixelPlayer Full-Screen Lyrics view (Synced/Static pill toggle + floating squircle FAB + dark pill seekbar)
 */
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
    val pColors = LocalPlayerColors.current
    var currentView by remember { mutableStateOf(FullPlayerView.PLAYER) }
    var showDownloadBar by remember { mutableStateOf(false) }

    val safeDuration = durationMs.coerceAtLeast(1L)
    val progress = (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)

    // Spring-physics shape morphing Play/Pause control + breathing artwork scale
    val playCorner by animateDpAsState(
        targetValue = if (isPlaying) 26.dp else 44.dp,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "playCornerMorph",
    )
    val artScale by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0.93f,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "artBreathingScale",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(pColors.surface)
            .pointerInput(currentView) {
                if (currentView == FullPlayerView.PLAYER) {
                    var totalDrag = 0f
                    detectVerticalDragGestures(
                        onDragStart = { totalDrag = 0f },
                        onVerticalDrag = { _, dragAmount -> totalDrag += dragAmount },
                        onDragEnd = {
                            if (totalDrag > 160f) onDismiss()
                        },
                    )
                }
            }
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        AnimatedContent(
            targetState = currentView,
            transitionSpec = {
                (fadeIn() + scaleIn(initialScale = 0.97f)).togetherWith(fadeOut() + scaleOut(targetScale = 0.97f))
            },
            label = "fullPlayerView",
        ) { view ->
            when (view) {
                FullPlayerView.PLAYER -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp),
                    ) {
                        // Top Bar: Circular Close + "Now Playing" + Connected Lyrics|Queue Pill Pair
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp, bottom = 14.dp),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = pColors.dockContainer.copy(alpha = 0.75f),
                                contentColor = pColors.onSurface,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .clickable(onClick = onDismiss),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Close", modifier = Modifier.size(26.dp))
                                }
                            }

                            Text(
                                text = "Now Playing",
                                style = MaterialTheme.typography.titleMedium,
                                color = pColors.onSurface,
                            )

                            // PixelPlayer Connected Button Pair (Lyrics | Queue)
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Surface(
                                    shape = RoundedCornerShape(
                                        topStart = 22.dp,
                                        bottomStart = 22.dp,
                                        topEnd = 6.dp,
                                        bottomEnd = 6.dp,
                                    ),
                                    color = pColors.dockContainer.copy(alpha = 0.75f),
                                    contentColor = pColors.onSurface,
                                    modifier = Modifier
                                        .size(width = 46.dp, height = 44.dp)
                                        .clip(
                                            RoundedCornerShape(
                                                topStart = 22.dp,
                                                bottomStart = 22.dp,
                                                topEnd = 6.dp,
                                                bottomEnd = 6.dp,
                                            ),
                                        )
                                        .clickable { currentView = FullPlayerView.LYRICS },
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.Lyrics, contentDescription = "Lyrics", modifier = Modifier.size(20.dp))
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(
                                        topStart = 6.dp,
                                        bottomStart = 6.dp,
                                        topEnd = 22.dp,
                                        bottomEnd = 22.dp,
                                    ),
                                    color = pColors.dockContainer.copy(alpha = 0.75f),
                                    contentColor = pColors.onSurface,
                                    modifier = Modifier
                                        .size(width = 46.dp, height = 44.dp)
                                        .clip(
                                            RoundedCornerShape(
                                                topStart = 6.dp,
                                                bottomStart = 6.dp,
                                                topEnd = 22.dp,
                                                bottomEnd = 22.dp,
                                            ),
                                        )
                                        .clickable { currentView = FullPlayerView.QUEUE },
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.QueueMusic, contentDescription = "Queue", modifier = Modifier.size(20.dp))
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        // Iconic Centered Squircle Album Artwork with breathing scale & track-change animation
                        AnimatedContent(
                            targetState = track.artworkUrl,
                            transitionSpec = {
                                (fadeIn() + scaleIn(initialScale = 0.92f)).togetherWith(fadeOut() + scaleOut(targetScale = 0.96f))
                            },
                            label = "heroArtTransition",
                        ) { artUrl ->
                            Surface(
                                shape = RoundedCornerShape(30.dp),
                                shadowElevation = 18.dp,
                                color = pColors.dockContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp)
                                    .aspectRatio(1f)
                                    .graphicsLayer {
                                        scaleX = artScale
                                        scaleY = artScale
                                    },
                            ) {
                                ArtworkBox(
                                    url = artUrl,
                                    contentDescription = track.title,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }

                        Spacer(Modifier.height(26.dp))

                        // Centered Crisp Marquee Title + Muted Artist (PixelPlayer Style)
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = pColors.onSurface,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            modifier = Modifier
                                .fillMaxWidth()
                                .basicMarquee(),
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (track.isOffline) {
                                "${track.artist}  •  ${track.audioQualityBadge ?: "Offline"}"
                            } else {
                                track.artist
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Normal,
                            color = pColors.onSurfaceMuted,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Spacer(Modifier.height(24.dp))

                        // Thick Expressive Wavy Seekbar
                        WavySeekBar(
                            progress = progress,
                            isPlaying = isPlaying,
                            onSeekFraction = { frac -> onSeekTo((frac * safeDuration).toLong()) },
                            activeColor = pColors.accent,
                            trackColor = pColors.onSurface.copy(alpha = 0.22f),
                        )
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(formatTime(positionMs), style = MaterialTheme.typography.labelMedium, color = pColors.onSurfaceMuted)
                            Text(formatTime(durationMs), style = MaterialTheme.typography.labelMedium, color = pColors.onSurfaceMuted)
                        }

                        Spacer(Modifier.height(22.dp))

                        // Iconic 3-Piece Sculptural Transport Row with Expressive Spring Squish
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = pColors.controlContainer,
                                contentColor = pColors.onSurface,
                                modifier = Modifier
                                    .size(76.dp)
                                    .clip(CircleShape)
                                    .bouncyClickable(pressedScale = 0.88f, onClick = onPrevious),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", modifier = Modifier.size(30.dp))
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(playCorner),
                                color = pColors.accent,
                                contentColor = pColors.onAccent,
                                modifier = Modifier
                                    .size(86.dp)
                                    .clip(RoundedCornerShape(playCorner))
                                    .bouncyClickable(pressedScale = 0.90f, onClick = onTogglePlayPause),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (isBuffering) {
                                        CircularWavyProgressIndicator(
                                            color = pColors.onAccent,
                                            modifier = Modifier.size(34.dp),
                                        )
                                    } else {
                                        Icon(
                                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                            contentDescription = "Play or Pause",
                                            modifier = Modifier.size(40.dp),
                                        )
                                    }
                                }
                            }

                            Surface(
                                shape = CircleShape,
                                color = pColors.controlContainer,
                                contentColor = pColors.onSurface,
                                modifier = Modifier
                                    .size(76.dp)
                                    .clip(CircleShape)
                                    .bouncyClickable(pressedScale = 0.88f, onClick = onNext),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.SkipNext, contentDescription = "Next", modifier = Modifier.size(30.dp))
                                }
                            }
                        }

                        Spacer(Modifier.weight(1f))

                        // Smoothly Expandable SplitButton Download Drawer (Mornye api.zarz.moe / YTM)
                        AnimatedVisibility(
                            visible = showDownloadBar,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut(),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 10.dp),
                            ) {
                                DownloadSplitButton(
                                    selectedSource = downloadSource,
                                    mornyeApiUrl = mornyeApiUrl,
                                    isOffline = track.isOffline,
                                    onDownloadClick = {
                                        onDownloadClick(track)
                                        showDownloadBar = false
                                    },
                                    onSelectSource = onSelectDownloadSource,
                                    onMornyeApiUrlChange = onMornyeApiUrlChange,
                                    onResetMornyeApiUrl = onResetMornyeApiUrl,
                                )
                            }
                        }

                        // PixelPlayer Signature Dark Translucent Bottom Capsule Dock
                        Surface(
                            shape = RoundedCornerShape(34.dp),
                            color = pColors.dockContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp)
                                .padding(bottom = 16.dp),
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(6.dp),
                            ) {
                                DockTile(
                                    icon = Icons.Rounded.Shuffle,
                                    contentDescription = "Shuffle",
                                    active = shuffleEnabled,
                                    shape = RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp, topEnd = 12.dp, bottomEnd = 12.dp),
                                    onClick = onToggleShuffle,
                                    modifier = Modifier.weight(1f),
                                )
                                DockTile(
                                    icon = if (repeatOneEnabled) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                                    contentDescription = "Repeat",
                                    active = repeatOneEnabled,
                                    shape = RoundedCornerShape(12.dp),
                                    onClick = onToggleRepeatOne,
                                    modifier = Modifier.weight(1f),
                                )
                                DockTile(
                                    icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    contentDescription = "Favorite",
                                    active = isFavorite,
                                    shape = RoundedCornerShape(12.dp),
                                    onClick = { onToggleFavorite(track) },
                                    modifier = Modifier.weight(1f),
                                )
                                DockTile(
                                    icon = if (track.isOffline) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                                    contentDescription = "Download options",
                                    active = showDownloadBar || track.isOffline,
                                    shape = RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp, topEnd = 28.dp, bottomEnd = 28.dp),
                                    onClick = { showDownloadBar = !showDownloadBar },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                FullPlayerView.LYRICS -> {
                    PixelLyricsView(
                        lyrics = lyrics,
                        isLoading = isLoadingLyrics,
                        isPlaying = isPlaying,
                        isBuffering = isBuffering,
                        positionMs = positionMs,
                        durationMs = durationMs,
                        progress = progress,
                        onBack = { currentView = FullPlayerView.PLAYER },
                        onTogglePlayPause = onTogglePlayPause,
                        onSeekTo = onSeekTo,
                    )
                }

                FullPlayerView.QUEUE -> {
                    PixelQueueView(
                        currentTrack = track,
                        queue = queue,
                        onBack = { currentView = FullPlayerView.PLAYER },
                        onAddToPlaylist = { onAddToPlaylist(track) },
                        onPlayTrack = {
                            onPlayQueueTrack(it)
                            currentView = FullPlayerView.PLAYER
                        },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DockTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    active: Boolean,
    shape: RoundedCornerShape,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pColors = LocalPlayerColors.current
    val bg by animateColorAsState(
        targetValue = if (active) pColors.accent else pColors.controlContainer.copy(alpha = 0.45f),
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "dockBg",
    )
    val fg by animateColorAsState(
        targetValue = if (active) pColors.onAccent else pColors.onSurface,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "dockFg",
    )
    val iconScale by animateFloatAsState(
        targetValue = if (active) 1.12f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "dockIconScale",
    )
    Surface(
        shape = shape,
        color = bg,
        contentColor = fg,
        modifier = modifier
            .height(50.dp)
            .clip(shape)
            .bouncyClickable(pressedScale = 0.90f, onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                icon,
                contentDescription = contentDescription,
                modifier = Modifier
                    .size(22.dp)
                    .graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                    },
            )
        }
    }
}

/**
 * PixelPlayer pixel4.jpg Full-Screen Lyrics View:
 * - Dark circular Back button + centered "Lyrics" title
 * - Dual [Synced | Static] pill toggle
 * - Bold left-aligned editorial lyrics
 * - Hovering contrasting pastel squircle Play/Pause FAB above a dark obsidian pill seekbar
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PixelLyricsView(
    lyrics: LyricsResult?,
    isLoading: Boolean,
    isPlaying: Boolean,
    isBuffering: Boolean,
    positionMs: Long,
    durationMs: Long,
    progress: Float,
    onBack: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
) {
    val pColors = LocalPlayerColors.current
    var syncedMode by remember(lyrics) { mutableStateOf(lyrics?.synced ?: true) }
    val safeDuration = durationMs.coerceAtLeast(1L)

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
        ) {
            // Top Bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 14.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF131116),
                    contentColor = Color.White,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onBack),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", modifier = Modifier.size(22.dp))
                    }
                }
                Text(
                    text = "Lyrics",
                    style = MaterialTheme.typography.headlineSmall,
                    color = pColors.onSurface,
                    modifier = Modifier.align(Alignment.Center),
                )
            }

            // Dual Pill Toggle: [ Synced ]  [ Static ]
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 18.dp),
            ) {
                LyricsModePill(
                    label = "Synced",
                    selected = syncedMode,
                    onClick = { syncedMode = true },
                    modifier = Modifier.weight(1f),
                )
                LyricsModePill(
                    label = "Static",
                    selected = !syncedMode,
                    onClick = { syncedMode = false },
                    modifier = Modifier.weight(1f),
                )
            }

            if (isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularWavyProgressIndicator(color = pColors.accent)
                }
            } else if (lyrics == null || lyrics.lines.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "No lyrics found for this track",
                        style = MaterialTheme.typography.titleMedium,
                        color = pColors.onSurfaceMuted,
                    )
                }
            } else {
                val activeIdx = if (syncedMode && lyrics.synced) {
                    lyrics.lines.indexOfLast { it.timeMs <= positionMs }.coerceAtLeast(0)
                } else {
                    -1
                }
                val listState = rememberLazyListState()
                LaunchedEffect(activeIdx) {
                    if (activeIdx >= 0) {
                        listState.animateScrollToItem((activeIdx - 2).coerceAtLeast(0))
                    }
                }

                LazyColumn(
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    contentPadding = PaddingValues(top = 8.dp, bottom = 210.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    itemsIndexed(lyrics.lines) { idx, line ->
                        val isActive = idx == activeIdx
                        val color by animateColorAsState(
                            targetValue = when {
                                !syncedMode || !lyrics.synced -> pColors.onSurface.copy(alpha = 0.90f)
                                isActive -> pColors.onSurface
                                else -> pColors.onSurfaceMuted.copy(alpha = 0.44f)
                            },
                            animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                            label = "pixelLyricColor",
                        )
                        val lineScale by animateFloatAsState(
                            targetValue = if (isActive && syncedMode && lyrics.synced) 1.04f else 0.97f,
                            animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                            label = "pixelLyricScale",
                        )

                        Text(
                            text = line.text.ifBlank { "♪" },
                            fontSize = 23.sp,
                            lineHeight = 30.sp,
                            fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.SemiBold,
                            color = color,
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer {
                                    scaleX = lineScale
                                    scaleY = lineScale
                                    transformOrigin = TransformOrigin(0f, 0.5f)
                                }
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = lyrics.synced) { onSeekTo(line.timeMs) }
                                .padding(vertical = 3.dp),
                        )
                    }
                }
            }
        }

        // PixelPlayer Hovering Tertiary Squircle Play/Pause FAB + Obsidian Pill Seekbar
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
        ) {
            val lyricsPlayCorner by animateDpAsState(
                targetValue = if (isPlaying) 24.dp else 38.dp,
                animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                label = "lyricsPlayCorner",
            )
            Surface(
                shape = RoundedCornerShape(lyricsPlayCorner),
                color = pColors.tertiaryAccent,
                contentColor = pColors.onTertiaryAccent,
                shadowElevation = 10.dp,
                modifier = Modifier
                    .size(76.dp)
                    .clip(RoundedCornerShape(lyricsPlayCorner))
                    .bouncyClickable(pressedScale = 0.90f, onClick = onTogglePlayPause),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (isBuffering) {
                        CircularWavyProgressIndicator(color = pColors.onTertiaryAccent, modifier = Modifier.size(30.dp))
                    } else {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Play/Pause",
                            modifier = Modifier.size(34.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color(0xFF121015),
                shadowElevation = 8.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                ) {
                    Text(formatTime(positionMs), style = MaterialTheme.typography.labelMedium, color = Color.White)
                    WavySeekBar(
                        progress = progress,
                        isPlaying = isPlaying,
                        onSeekFraction = { frac -> onSeekTo((frac * safeDuration).toLong()) },
                        activeColor = pColors.accent,
                        trackColor = Color.White.copy(alpha = 0.22f),
                        modifier = Modifier.weight(1f),
                    )
                    Text(formatTime(durationMs), style = MaterialTheme.typography.labelMedium, color = Color.White)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LyricsModePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pColors = LocalPlayerColors.current
    val bgColor by animateColorAsState(
        targetValue = if (selected) pColors.accent else pColors.controlContainer.copy(alpha = 0.72f),
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "lyricsPillBg",
    )
    val fgColor by animateColorAsState(
        targetValue = if (selected) pColors.onAccent else pColors.onSurface,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "lyricsPillFg",
    )
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bgColor,
        contentColor = fgColor,
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(999.dp))
            .bouncyClickable(pressedScale = 0.94f, onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun PixelQueueView(
    currentTrack: Track,
    queue: List<Track>,
    onBack: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onPlayTrack: (Track) -> Unit,
) {
    val pColors = LocalPlayerColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp, bottom = 14.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = pColors.dockContainer,
                contentColor = pColors.onSurface,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onBack),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
            }
            Text("Up Next", style = MaterialTheme.typography.headlineSmall, color = pColors.onSurface)
            Surface(
                shape = CircleShape,
                color = pColors.dockContainer,
                contentColor = pColors.onSurface,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onAddToPlaylist),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.PlaylistAdd, contentDescription = "Add to playlist")
                }
            }
        }

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 28.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(queue, key = { it.id }) { item ->
                val isCurrent = item.id == currentTrack.id
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (isCurrent) pColors.accent.copy(alpha = 0.24f) else pColors.dockContainer.copy(alpha = 0.72f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .bouncyClickable(pressedScale = 0.97f) { onPlayTrack(item) },
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(10.dp),
                    ) {
                        ArtworkBox(
                            url = item.artworkThumbUrl.ifBlank { item.artworkUrl },
                            contentDescription = item.title,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp)),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isCurrent) pColors.accent else pColors.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = item.artist,
                                style = MaterialTheme.typography.bodyMedium,
                                color = pColors.onSurfaceMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(item.durationText, style = MaterialTheme.typography.labelMedium, color = pColors.onSurfaceMuted)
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
    return "${min.toString().padStart(2, '0')}:${sec.toString().padStart(2, '0')}"
}

@Preview(showBackground = true)
@Composable
private fun NowPlayingSheetPreview() {
    val track = Track("1", "The Emptiness Machine", "Linkin Park", durationSec = 190, durationText = "03:10")
    ReiMPTheme(useDynamicSystemColor = false) {
        NowPlayingSheet(
            track = track,
            queue = listOf(track),
            isPlaying = true,
            isBuffering = false,
            isFavorite = true,
            shuffleEnabled = false,
            repeatOneEnabled = false,
            positionMs = 81_000L,
            durationMs = 190_000L,
            lyrics = LyricsResult(
                synced = true,
                source = "LRCLIB",
                lines = listOf(
                    LyricLine(0, "Already under my skin"),
                    LyricLine(75_000, "Don't know why I'm hoping"),
                ),
            ),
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
