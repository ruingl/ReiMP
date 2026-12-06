package com.reimp.music.model

import kotlinx.serialization.Serializable

@Serializable
data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val album: String? = null,
    val durationSec: Long = 0L,
    val durationText: String = "0:00",
    val artworkUrl: String = "",
    val artworkThumbUrl: String = "",
    val localUri: String? = null,
    val audioQualityBadge: String? = null,
) {
    val isOffline: Boolean get() = !localUri.isNullOrBlank()
}

data class HomeShelf(
    val title: String,
    val tracks: List<Track>,
)

data class SearchAlbum(
    val browseId: String,
    val title: String,
    val artist: String,
    val year: String? = null,
    val artworkUrl: String = "",
)

data class SearchArtist(
    val browseId: String,
    val name: String,
    val subscribers: String? = null,
    val artworkUrl: String = "",
)

data class SearchResultsBundle(
    val tracks: List<Track> = emptyList(),
    val albums: List<SearchAlbum> = emptyList(),
    val artists: List<SearchArtist> = emptyList(),
)

enum class SearchFilter(val label: String, val params: String?) {
    ALL("All", null),
    SONGS("Songs", "EgWKAQIIAWoMEAMQBBAJEAoQBRAV"),
    VIDEOS("Videos", "EgWKAQIQAWoMEAMQBBAJEAoQBRAV"),
    ALBUMS("Albums", "EgWKAQIYAWoMEAMQBBAJEAoQBRAV"),
    ARTISTS("Artists", "EgWKAQIgAWoMEAMQBBAJEAoQBRAV"),
}

@Serializable
data class UserPlaylist(
    val id: String,
    val name: String,
    val tracks: List<Track> = emptyList(),
    val createdAtMs: Long = System.currentTimeMillis(),
)

data class LyricWord(
    val startMs: Long,
    val endMs: Long,
    val text: String,
)

data class LyricLine(
    val timeMs: Long,
    val text: String,
    val words: List<LyricWord> = emptyList(),
)

data class LyricsResult(
    val synced: Boolean,
    val source: String,
    val lines: List<LyricLine>,
    val plainText: String? = null,
)

enum class DownloadSource(
    val label: String,
    val badge: String,
    val description: String,
) {
    YOUTUBE_MUSIC(
        label = "YouTube Music",
        badge = "M4A / Opus",
        description = "Direct audio from YouTube Music",
    ),
    MORNYE(
        label = "Mornye",
        badge = "Lossless FLAC",
        description = "Auto-connected to api.zarz.moe Hi-Res FLAC",
    ),
}

enum class NavTab(val label: String) {
    HOME("Home"),
    SEARCH("Search"),
    LIBRARY("Library"),
}

enum class LibraryTab(val label: String) {
    DOWNLOADS("Offline"),
    FAVORITES("Favorites"),
    PLAYLISTS("Playlists"),
    RECENT("Recent"),
}

sealed interface DownloadState {
    data object Idle : DownloadState
    data class Downloading(val trackTitle: String, val source: DownloadSource) : DownloadState
    data class Success(val message: String) : DownloadState
    data class Error(val message: String, val track: Track? = null) : DownloadState
}
