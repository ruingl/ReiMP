package com.reimp.music.model

data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val album: String? = null,
    val durationSec: Long = 0L,
    val durationText: String = "0:00",
    val artworkUrl: String = "",
    val artworkThumbUrl: String = "",
)

data class HomeShelf(
    val title: String,
    val tracks: List<Track>,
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
        description = "Fast direct audio from YouTube Music",
    ),
    MORNYE(
        label = "Mornye",
        badge = "Lossless FLAC",
        description = "Hi-Res FLAC via Mornye lossless providers",
    ),
}

sealed interface DownloadState {
    data object Idle : DownloadState
    data class Downloading(val trackTitle: String, val source: DownloadSource) : DownloadState
    data class Success(val message: String) : DownloadState
    data class Error(val message: String, val track: Track? = null) : DownloadState
}
