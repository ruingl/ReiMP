package com.reimp.music.ui

import com.reimp.music.data.download.MusicDownloader
import com.reimp.music.model.DownloadSource
import com.reimp.music.model.DownloadState
import com.reimp.music.model.HomeShelf
import com.reimp.music.model.LibraryTab
import com.reimp.music.model.LyricsResult
import com.reimp.music.model.NavTab
import com.reimp.music.model.SearchFilter
import com.reimp.music.model.SearchResultsBundle
import com.reimp.music.model.Track
import com.reimp.music.model.UserPlaylist

/**
 * Immutable UI state for strict Unidirectional Data Flow (UDF).
 */
data class ReiMPUiState(
    val activeTab: NavTab = NavTab.HOME,
    val activeLibraryTab: LibraryTab = LibraryTab.DOWNLOADS,

    // Home
    val homeShelves: List<HomeShelf> = emptyList(),
    val isLoadingHome: Boolean = true,
    val homeError: String? = null,

    // Search
    val searchQuery: String = "",
    val searchFilter: SearchFilter = SearchFilter.ALL,
    val searchSuggestions: List<String> = emptyList(),
    val searchHistory: List<String> = emptyList(),
    val searchResults: SearchResultsBundle = SearchResultsBundle(),
    val isSearching: Boolean = false,
    val browseTitle: String? = null,
    val browseTracks: List<Track> = emptyList(),
    val isLoadingBrowse: Boolean = false,

    // Library (Offline + Favorites + Playlists + Recent)
    val offlineTracks: List<Track> = emptyList(),
    val isScanningOffline: Boolean = false,
    val favorites: List<Track> = emptyList(),
    val playlists: List<UserPlaylist> = emptyList(),
    val recentTracks: List<Track> = emptyList(),

    // Playback
    val currentTrack: Track? = null,
    val queue: List<Track> = emptyList(),
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val shuffleEnabled: Boolean = false,
    val repeatOneEnabled: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackError: String? = null,
    val lyrics: LyricsResult? = null,
    val isLoadingLyrics: Boolean = false,

    // Downloads
    val downloadSource: DownloadSource = DownloadSource.MORNYE,
    val mornyeApiUrl: String = MusicDownloader.DEFAULT_MORNYE_API_URL,
    val downloadState: DownloadState = DownloadState.Idle,
) {
    val favoriteIds: Set<String> get() = favorites.map { it.id }.toSet()
    val offlineIds: Set<String> get() = offlineTracks.map { it.id }.toSet()
}
