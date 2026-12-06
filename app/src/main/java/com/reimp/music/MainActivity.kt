package com.reimp.music

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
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
import com.reimp.music.ui.components.ArtworkBox
import com.reimp.music.ui.components.DownloadSourceDropdown
import com.reimp.music.ui.components.PlaylistPickerDialog
import com.reimp.music.ui.screens.HomeScreen
import com.reimp.music.ui.screens.LibraryScreen
import com.reimp.music.ui.screens.NowPlayingSheet
import com.reimp.music.ui.screens.SearchScreen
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
    var playlistPickerTrack by remember { mutableStateOf<Track?>(null) }

    Box(modifier = modifier.fillMaxSize()) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp),
            ) {
                // Expressive ReiMP Top App Bar
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(40.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.GraphicEq,
                                    contentDescription = "ReiMP",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("ReiMP", style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = "Stream: YouTube Music",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    DownloadSourceDropdown(
                        selected = state.downloadSource,
                        mornyeApiUrl = state.mornyeApiUrl,
                        onSelect = onSelectDownloadSource,
                        onMornyeApiUrlChange = onMornyeApiUrlChange,
                        onResetMornyeApiUrl = onResetMornyeApiUrl,
                    )
                }

                // Active Tab Content
                when (state.activeTab) {
                    NavTab.HOME -> HomeScreen(
                        shelves = state.homeShelves,
                        recentTracks = state.recentTracks,
                        offlineTracks = state.offlineTracks,
                        offlineIds = state.offlineIds,
                        isLoading = state.isLoadingHome,
                        errorMessage = state.homeError,
                        onPlayTrack = onPlayTrack,
                        onDownloadTrack = { onDownloadTrack(it, null) },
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
                        favoriteIds = state.favoriteIds,
                        offlineIds = state.offlineIds,
                        onQueryChange = onSearchQueryChange,
                        onSearchSubmit = onSearchSubmit,
                        onFilterSelect = onSearchFilterSelect,
                        onClearHistory = onClearSearchHistory,
                        onOpenAlbum = onOpenAlbum,
                        onOpenArtist = onOpenArtist,
                        onCloseBrowse = onCloseBrowse,
                        onPlayTrack = onPlayTrack,
                        onToggleFavorite = onToggleFavorite,
                        onAddToPlaylist = { playlistPickerTrack = it },
                        onDownloadTrack = { onDownloadTrack(it, null) },
                    )

                    NavTab.LIBRARY -> LibraryScreen(
                        activeTab = state.activeLibraryTab,
                        offlineTracks = state.offlineTracks,
                        isScanningOffline = state.isScanningOffline,
                        favorites = state.favorites,
                        playlists = state.playlists,
                        recentTracks = state.recentTracks,
                        currentTrackId = state.currentTrack?.id,
                        favoriteIds = state.favoriteIds,
                        offlineIds = state.offlineIds,
                        onSelectTab = onSelectLibraryTab,
                        onScanLocalMusic = onScanLocalMusic,
                        onCreatePlaylist = { name -> onCreatePlaylist(name, null) },
                        onDeletePlaylist = onDeletePlaylist,
                        onRemoveFromPlaylist = onRemoveTrackFromPlaylist,
                        onPlayTrack = onPlayTrack,
                        onShufflePlay = onShufflePlay,
                        onToggleFavorite = onToggleFavorite,
                        onAddToPlaylist = { playlistPickerTrack = it },
                        onDownloadTrack = { onDownloadTrack(it, null) },
                    )
                }
            }
        }

        // Bottom Dock: Snackbars + Expressive Mini Player + HorizontalFloatingToolbar Navigation
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 10.dp),
        ) {
            // Playback Error Snackbar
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

            // Download Status Feedback
            when (val ds = state.downloadState) {
                is DownloadState.Downloading -> {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(18.dp),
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

            // Persistent Mini Player
            state.currentTrack?.let { track ->
                MiniPlayerBar(
                    track = track,
                    isPlaying = state.isPlaying,
                    isBuffering = state.isBuffering,
                    progress = (state.positionMs.toFloat() / state.durationMs.coerceAtLeast(1L)).coerceIn(0f, 1f),
                    onTogglePlayPause = onTogglePlayPause,
                    onDownload = { onDownloadTrack(track, null) },
                    onClick = { showNowPlaying = true },
                )
            }

            Spacer(Modifier.height(6.dp))

            // Material 3 Expressive HorizontalFloatingToolbar Navigation
            HorizontalFloatingToolbar(
                expanded = true,
            ) {
                NavTab.entries.forEach { tab ->
                    val selected = tab == state.activeTab
                    val icon = when (tab) {
                        NavTab.HOME -> Icons.Rounded.Home
                        NavTab.SEARCH -> Icons.Rounded.Search
                        NavTab.LIBRARY -> Icons.Rounded.LibraryMusic
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0f)
                        },
                        contentColor = if (selected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { onSelectTab(tab) },
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        ) {
                            Icon(icon, contentDescription = tab.label, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(tab.label, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        // Full-Screen Expressive Now Playing Sheet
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MiniPlayerBar(
    track: Track,
    isPlaying: Boolean,
    isBuffering: Boolean,
    progress: Float,
    onTogglePlayPause: () -> Unit,
    onDownload: () -> Unit,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 8.dp,
        shadowElevation = 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick),
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            ) {
                ArtworkBox(
                    url = track.artworkThumbUrl.ifBlank { track.artworkUrl },
                    contentDescription = track.title,
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp)),
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (track.isOffline) "${track.artist} • Offline" else track.artist,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onDownload) {
                    Icon(Icons.Rounded.Download, contentDescription = "Download")
                }
                FilledIconButton(
                    onClick = onTogglePlayPause,
                    shape = RoundedCornerShape(16.dp),
                ) {
                    if (isBuffering) {
                        CircularWavyProgressIndicator(
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(22.dp),
                        )
                    } else {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Play/Pause",
                        )
                    }
                }
            }
            LinearWavyProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 4.dp),
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF121016)
@Composable
private fun ReiMPShellPreview() {
    val sampleTrack = Track("1", "Midnight City", "M83", durationSec = 243, durationText = "4:03")
    ReiMPTheme {
        ReiMPShell(
            state = ReiMPUiState(
                isLoadingHome = false,
                currentTrack = sampleTrack,
                isPlaying = true,
                positionMs = 80_000L,
                durationMs = 243_000L,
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
