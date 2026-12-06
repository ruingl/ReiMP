package com.reimp.music

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.reimp.music.data.download.ZarzVerifier
import com.reimp.music.model.DownloadSource
import com.reimp.music.model.DownloadState
import com.reimp.music.model.LibraryTab
import com.reimp.music.model.NavTab
import com.reimp.music.model.SearchAlbum
import com.reimp.music.model.SearchArtist
import com.reimp.music.model.SearchFilter
import com.reimp.music.model.Track
import com.reimp.music.ui.ReiMPUiState
import com.reimp.music.ui.ReiMPViewModel
import com.reimp.music.ui.components.PlaylistPickerDialog
import com.reimp.music.ui.components.SpinningDiscArtwork
import com.reimp.music.ui.components.TrackOptionsSheet
import com.reimp.music.ui.components.ZarzVerificationDialog
import com.reimp.music.ui.components.bouncyClickable
import com.reimp.music.ui.screens.HomeScreen
import com.reimp.music.ui.screens.LibraryScreen
import com.reimp.music.ui.screens.NowPlayingSheet
import com.reimp.music.ui.screens.SearchScreen
import com.reimp.music.ui.theme.LocalPlayerColors
import com.reimp.music.ui.theme.ReiMPTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: ReiMPViewModel = viewModel()
            ReiMPRoute(vm = vm)
        }
    }
}

@Composable
private fun ReiMPRoute(vm: ReiMPViewModel) {
    val state by vm.uiState.collectAsState()
    val pendingZarzChallenge by ZarzVerifier.pendingChallengeUrl.collectAsState()

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        vm.refreshOfflineLibrary()
    }

    val requestScanLocal: () -> Unit = {
        val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        audioPermissionLauncher.launch(perm)
    }

    ReiMPTheme(artworkUrl = state.currentTrack?.artworkUrl) {
        ReiMPShell(
            state = state,
            onSelectTab = vm::selectTab,
            onSelectLibraryTab = vm::selectLibraryTab,
            onRetryHome = vm::loadHome,
            onScanLocalMusic = requestScanLocal,
            onSearchQueryChange = vm::updateSearchQuery,
            onSearchSubmit = { q -> vm.executeSearch(q, state.searchFilter) },
            onSearchFilterSelect = vm::selectSearchFilter,
            onClearSearchHistory = vm::clearSearchHistory,
            onOpenAlbum = { album -> vm.openBrowseCollection(album.title, album.browseId) },
            onOpenArtist = { artist -> vm.openBrowseCollection(artist.name, artist.browseId) },
            onCloseBrowse = vm::closeBrowseCollection,
            onPlayTrack = { track, queue -> vm.playTrack(track, customQueue = queue) },
            onShufflePlay = { list ->
                if (list.isNotEmpty()) {
                    val shuffled = list.shuffled()
                    vm.playTrack(shuffled.first(), customQueue = shuffled, fetchUpNext = false)
                }
            },
            onTogglePlayPause = vm::togglePlayPause,
            onSeekTo = vm::seekTo,
            onNext = vm::playNext,
            onPrevious = vm::playPrevious,
            onToggleShuffle = vm::toggleShuffle,
            onToggleRepeatOne = vm::toggleRepeatOne,
            onToggleFavorite = vm::toggleFavorite,
            onCreatePlaylist = { name, initial -> vm.createPlaylist(name, initial) },
            onAddTrackToPlaylist = vm::addTrackToPlaylist,
            onRemoveTrackFromPlaylist = vm::removeTrackFromPlaylist,
            onDeletePlaylist = vm::deletePlaylist,
            onSelectDownloadSource = vm::setDownloadSource,
            onMornyeApiUrlChange = vm::setMornyeApiUrl,
            onResetMornyeApiUrl = vm::resetMornyeApiUrl,
            onDownloadTrack = { track, override -> vm.downloadTrack(track, override) },
            onClearDownloadState = vm::clearDownloadState,
            onRetryCurrentTrack = {
                state.currentTrack?.let { vm.playTrack(it, fetchUpNext = false, forceRefresh = true) }
            },
            onClearPlaybackError = vm::clearPlaybackError,
        )

        pendingZarzChallenge?.let { challengeUrl ->
            ZarzVerificationDialog(
                challengeUrl = challengeUrl,
                onGrantReceived = { grant -> ZarzVerifier.deliver(grant) },
                onDismiss = { ZarzVerifier.deliver(null) },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ReiMPShell(
    state: ReiMPUiState,
    onSelectTab: (NavTab) -> Unit,
    onSelectLibraryTab: (LibraryTab) -> Unit,
    onRetryHome: () -> Unit,
    onScanLocalMusic: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSearchSubmit: (String) -> Unit,
    onSearchFilterSelect: (SearchFilter) -> Unit,
    onClearSearchHistory: () -> Unit,
    onOpenAlbum: (SearchAlbum) -> Unit,
    onOpenArtist: (SearchArtist) -> Unit,
    onCloseBrowse: () -> Unit,
    onPlayTrack: (Track, List<Track>?) -> Unit,
    onShufflePlay: (List<Track>) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeatOne: () -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onCreatePlaylist: (String, Track?) -> Unit,
    onAddTrackToPlaylist: (String, Track) -> Unit,
    onRemoveTrackFromPlaylist: (String, String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onSelectDownloadSource: (DownloadSource) -> Unit,
    onMornyeApiUrlChange: (String) -> Unit,
    onResetMornyeApiUrl: () -> Unit,
    onDownloadTrack: (Track, DownloadSource?) -> Unit,
    onClearDownloadState: () -> Unit,
    onRetryCurrentTrack: () -> Unit,
    onClearPlaybackError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showNowPlaying by remember { mutableStateOf(false) }
    var optionsSheetTrack by remember { mutableStateOf<Track?>(null) }
    var playlistPickerTrack by remember { mutableStateOf<Track?>(null) }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = modifier.fillMaxSize(),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Smoothly Animated Tab Content
            AnimatedContent(
                targetState = state.activeTab,
                transitionSpec = {
                    (fadeIn() + slideInVertically { it / 28 }).togetherWith(fadeOut())
                },
                label = "mainTabContent",
            ) { tab ->
                when (tab) {
                    NavTab.HOME -> HomeScreen(
                        shelves = state.homeShelves,
                        recentTracks = state.recentTracks,
                        offlineTracks = state.offlineTracks,
                        offlineIds = state.offlineIds,
                        isLoading = state.isLoadingHome,
                        errorMessage = state.homeError,
                        downloadSource = state.downloadSource,
                        mornyeApiUrl = state.mornyeApiUrl,
                        onSelectDownloadSource = onSelectDownloadSource,
                        onMornyeApiUrlChange = onMornyeApiUrlChange,
                        onResetMornyeApiUrl = onResetMornyeApiUrl,
                        onPlayTrack = onPlayTrack,
                        onTrackMoreClick = { optionsSheetTrack = it },
                        onOpenOfflineLibrary = {
                            onSelectLibraryTab(LibraryTab.DOWNLOADS)
                            onSelectTab(NavTab.LIBRARY)
                        },
                        onRetry = onRetryHome,
                    )

                    NavTab.SEARCH -> SearchScreen(
                        query = state.searchQuery,
                        activeFilter = state.searchFilter,
                        suggestions = state.searchSuggestions,
                        searchHistory = state.searchHistory,
                        results = state.searchResults,
                        isSearching = state.isSearching,
                        browseTitle = state.browseTitle,
                        browseTracks = state.browseTracks,
                        isLoadingBrowse = state.isLoadingBrowse,
                        currentTrackId = state.currentTrack?.id,
                        isPlaying = state.isPlaying,
                        offlineIds = state.offlineIds,
                        downloadSource = state.downloadSource,
                        mornyeApiUrl = state.mornyeApiUrl,
                        onSelectDownloadSource = onSelectDownloadSource,
                        onMornyeApiUrlChange = onMornyeApiUrlChange,
                        onResetMornyeApiUrl = onResetMornyeApiUrl,
                        onQueryChange = onSearchQueryChange,
                        onSearchSubmit = onSearchSubmit,
                        onFilterSelect = onSearchFilterSelect,
                        onClearHistory = onClearSearchHistory,
                        onOpenAlbum = onOpenAlbum,
                        onOpenArtist = onOpenArtist,
                        onCloseBrowse = onCloseBrowse,
                        onPlayTrack = onPlayTrack,
                        onTrackMoreClick = { optionsSheetTrack = it },
                    )

                    NavTab.LIBRARY -> LibraryScreen(
                        activeTab = state.activeLibraryTab,
                        offlineTracks = state.offlineTracks,
                        isScanningOffline = state.isScanningOffline,
                        favorites = state.favorites,
                        playlists = state.playlists,
                        recentTracks = state.recentTracks,
                        currentTrackId = state.currentTrack?.id,
                        isPlaying = state.isPlaying,
                        offlineIds = state.offlineIds,
                        onSelectTab = onSelectLibraryTab,
                        onScanLocalMusic = onScanLocalMusic,
                        onCreatePlaylist = { name -> onCreatePlaylist(name, null) },
                        onDeletePlaylist = onDeletePlaylist,
                        onRemoveFromPlaylist = onRemoveTrackFromPlaylist,
                        onPlayTrack = onPlayTrack,
                        onShufflePlay = onShufflePlay,
                        onTrackMoreClick = { optionsSheetTrack = it },
                    )
                }
            }

            // Bottom Overlay: Feedback Snackbars + PixelPlayer Album-Tinted MiniPlayer + Rounded-Top Bottom Nav Dock
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(),
            ) {
                state.playbackError?.let { err ->
                    Snackbar(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                        action = {
                            Row {
                                TextButton(onClick = onRetryCurrentTrack) { Text("Retry") }
                                TextButton(onClick = onClearPlaybackError) { Text("Dismiss") }
                            }
                        },
                    ) {
                        Text(err, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }

                when (val ds = state.downloadState) {
                    is DownloadState.Downloading -> {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 4.dp),
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "Downloading ${ds.trackTitle} via ${ds.source.label}...",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(6.dp))
                                LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }
                    is DownloadState.Success -> {
                        Snackbar(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                            action = { TextButton(onClick = onClearDownloadState) { Text("OK") } },
                        ) { Text(ds.message, maxLines = 2) }
                    }
                    is DownloadState.Error -> {
                        Snackbar(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                            action = {
                                Row {
                                    if (ds.track != null) {
                                        TextButton(
                                            onClick = { onDownloadTrack(ds.track, DownloadSource.YOUTUBE_MUSIC) },
                                        ) { Text("Use YTM") }
                                    }
                                    TextButton(onClick = onClearDownloadState) { Text("Dismiss") }
                                }
                            },
                        ) { Text(ds.message, maxLines = 3) }
                    }
                    DownloadState.Idle -> Unit
                }

                // PixelPlayer Floating Album-Art-Tinted MiniPlayer (swipe left/right to skip!)
                state.currentTrack?.let { track ->
                    PixelMiniPlayer(
                        track = track,
                        isPlaying = state.isPlaying,
                        isBuffering = state.isBuffering,
                        progress = (state.positionMs.toFloat() / state.durationMs.coerceAtLeast(1L)).coerceIn(0f, 1f),
                        onTogglePlayPause = onTogglePlayPause,
                        onNext = onNext,
                        onPrevious = onPrevious,
                        onClick = { showNowPlaying = true },
                    )
                    Spacer(Modifier.height(8.dp))
                }

                // PixelPlayer Rounded-Top Bottom Navigation Dock
                PixelBottomNavDock(
                    activeTab = state.activeTab,
                    onSelectTab = onSelectTab,
                )
            }

            // Full-Screen PixelPlayer Now Playing Sheet
            AnimatedVisibility(
                visible = showNowPlaying && state.currentTrack != null,
                enter = slideInVertically(initialOffsetY = { it }),
                exit = slideOutVertically(targetOffsetY = { it }),
            ) {
                state.currentTrack?.let { track ->
                    NowPlayingSheet(
                        track = track,
                        queue = state.queue,
                        isPlaying = state.isPlaying,
                        isBuffering = state.isBuffering,
                        isFavorite = track.id in state.favoriteIds,
                        shuffleEnabled = state.shuffleEnabled,
                        repeatOneEnabled = state.repeatOneEnabled,
                        positionMs = state.positionMs,
                        durationMs = state.durationMs,
                        lyrics = state.lyrics,
                        isLoadingLyrics = state.isLoadingLyrics,
                        downloadSource = state.downloadSource,
                        mornyeApiUrl = state.mornyeApiUrl,
                        onSelectDownloadSource = onSelectDownloadSource,
                        onMornyeApiUrlChange = onMornyeApiUrlChange,
                        onResetMornyeApiUrl = onResetMornyeApiUrl,
                        onDownloadClick = { onDownloadTrack(it, null) },
                        onToggleFavorite = onToggleFavorite,
                        onAddToPlaylist = { playlistPickerTrack = it },
                        onToggleShuffle = onToggleShuffle,
                        onToggleRepeatOne = onToggleRepeatOne,
                        onTogglePlayPause = onTogglePlayPause,
                        onSeekTo = onSeekTo,
                        onNext = onNext,
                        onPrevious = onPrevious,
                        onPlayQueueTrack = { qTrack -> onPlayTrack(qTrack, state.queue) },
                        onDismiss = { showNowPlaying = false },
                    )
                }
            }

            // Expressive Track Options Bottom Sheet (triggered by any ⋮ button)
            optionsSheetTrack?.let { target ->
                TrackOptionsSheet(
                    track = target,
                    isFavorite = target.id in state.favoriteIds,
                    isOffline = target.isOffline || target.id in state.offlineIds,
                    downloadSource = state.downloadSource,
                    mornyeApiUrl = state.mornyeApiUrl,
                    onDismiss = { optionsSheetTrack = null },
                    onToggleFavorite = { onToggleFavorite(target) },
                    onAddToPlaylist = { playlistPickerTrack = target },
                    onDownload = { src -> onDownloadTrack(target, src) },
                    onSelectDownloadSource = onSelectDownloadSource,
                    onMornyeApiUrlChange = onMornyeApiUrlChange,
                    onResetMornyeApiUrl = onResetMornyeApiUrl,
                )
            }

            // Add-to-Playlist Dialog
            playlistPickerTrack?.let { target ->
                PlaylistPickerDialog(
                    track = target,
                    playlists = state.playlists,
                    onDismiss = { playlistPickerTrack = null },
                    onSelectPlaylist = { plId -> onAddTrackToPlaylist(plId, target) },
                    onCreatePlaylist = { name -> onCreatePlaylist(name, target) },
                )
            }
        }
    }
}

/**
 * PixelPlayer-style floating pill MiniPlayer tinted with the current track's album palette:
 * Circular artwork + clean title/artist + pastel Play/Pause circle + tonal Next circle.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PixelMiniPlayer(
    track: Track,
    isPlaying: Boolean,
    isBuffering: Boolean,
    progress: Float,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onClick: () -> Unit,
) {
    val pColors = LocalPlayerColors.current

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = pColors.surface,
        shadowElevation = 10.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .clip(RoundedCornerShape(26.dp))
            .pointerInput(track.id) {
                var dragX = 0f
                detectHorizontalDragGestures(
                    onDragStart = { dragX = 0f },
                    onHorizontalDrag = { _, amt -> dragX += amt },
                    onDragEnd = {
                        if (dragX < -90f) onNext()
                        else if (dragX > 90f) onPrevious()
                    },
                )
            }
            .bouncyClickable(pressedScale = 0.98f, onClick = onClick),
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                SpinningDiscArtwork(
                    url = track.artworkThumbUrl.ifBlank { track.artworkUrl },
                    contentDescription = track.title,
                    isPlaying = isPlaying,
                    modifier = Modifier.size(46.dp),
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = pColors.onSurface,
                        maxLines = 1,
                        modifier = Modifier.basicMarquee(),
                    )
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodyMedium,
                        color = pColors.onSurfaceMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = CircleShape,
                    color = pColors.accent,
                    contentColor = pColors.onAccent,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .bouncyClickable(pressedScale = 0.88f, onClick = onTogglePlayPause),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isBuffering) {
                            CircularWavyProgressIndicator(color = pColors.onAccent, modifier = Modifier.size(22.dp))
                        } else {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = "Play or Pause",
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = CircleShape,
                    color = pColors.controlContainer,
                    contentColor = pColors.onSurface,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .bouncyClickable(pressedScale = 0.88f, onClick = onNext),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = "Next",
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
            // Subtle progress hairline along bottom edge of MiniPlayer
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(pColors.onSurface.copy(alpha = 0.12f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress.coerceIn(0f, 1f))
                        .height(2.5.dp)
                        .background(pColors.accent),
                )
            }
        }
    }
}

/**
 * PixelPlayer-style full-width rounded-top dark navigation dock with expressive spring pill indicator.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PixelBottomNavDock(
    activeTab: NavTab,
    onSelectTab: (NavTab) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shadowElevation = 12.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(top = 12.dp, bottom = 10.dp),
        ) {
            NavTab.entries.forEach { tab ->
                val selected = tab == activeTab
                val icon = when (tab) {
                    NavTab.HOME -> Icons.Rounded.Home
                    NavTab.SEARCH -> Icons.Rounded.Search
                    NavTab.LIBRARY -> Icons.Rounded.LibraryMusic
                }
                val pillWidth by animateDpAsState(
                    targetValue = if (selected) 60.dp else 32.dp,
                    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                    label = "navPillW",
                )
                val pillBg by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                    animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                    label = "navPillBg",
                )
                val tint by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                    label = "navTint",
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .bouncyClickable(pressedScale = 0.92f) { onSelectTab(tab) }
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = pillBg,
                        modifier = Modifier.size(width = pillWidth, height = 32.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = icon,
                                contentDescription = tab.label,
                                tint = tint,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = tab.label,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = tint,
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F16)
@Composable
private fun ReiMPShellPreview() {
    val sampleTrack = Track("1", "The Emptiness Machine", "Linkin Park", durationSec = 190, durationText = "3:10")
    ReiMPTheme(useDynamicSystemColor = false) {
        ReiMPShell(
            state = ReiMPUiState(
                isLoadingHome = false,
                currentTrack = sampleTrack,
                isPlaying = false,
                positionMs = 80_000L,
                durationMs = 190_000L,
                recentTracks = listOf(sampleTrack),
            ),
            onSelectTab = {},
            onSelectLibraryTab = {},
            onRetryHome = {},
            onScanLocalMusic = {},
            onSearchQueryChange = {},
            onSearchSubmit = {},
            onSearchFilterSelect = {},
            onClearSearchHistory = {},
            onOpenAlbum = {},
            onOpenArtist = {},
            onCloseBrowse = {},
            onPlayTrack = { _, _ -> },
            onShufflePlay = {},
            onTogglePlayPause = {},
            onSeekTo = {},
            onNext = {},
            onPrevious = {},
            onToggleShuffle = {},
            onToggleRepeatOne = {},
            onToggleFavorite = {},
            onCreatePlaylist = { _, _ -> },
            onAddTrackToPlaylist = { _, _ -> },
            onRemoveTrackFromPlaylist = { _, _ -> },
            onDeletePlaylist = {},
            onSelectDownloadSource = {},
            onMornyeApiUrlChange = {},
            onResetMornyeApiUrl = {},
            onDownloadTrack = { _, _ -> },
            onClearDownloadState = {},
            onRetryCurrentTrack = {},
            onClearPlaybackError = {},
        )
    }
}
