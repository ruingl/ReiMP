package com.reimp.music.ui

import android.app.Application
import android.content.ComponentName
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.reimp.music.data.download.MusicDownloader
import com.reimp.music.data.innertube.InnertubeService
import com.reimp.music.data.lyrics.LyricsRepository
import com.reimp.music.model.DownloadSource
import com.reimp.music.model.DownloadState
import com.reimp.music.model.HomeShelf
import com.reimp.music.model.LyricsResult
import com.reimp.music.model.Track
import com.reimp.music.player.PlaybackService
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ReiMPViewModel(application: Application) : AndroidViewModel(application) {
    private var controller: MediaController? = null

    private val _homeShelves = MutableStateFlow<List<HomeShelf>>(emptyList())
    val homeShelves: StateFlow<List<HomeShelf>> = _homeShelves.asStateFlow()

    private val _isLoadingHome = MutableStateFlow(true)
    val isLoadingHome: StateFlow<Boolean> = _isLoadingHome.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchResults = MutableStateFlow<List<Track>>(emptyList())
    val searchResults: StateFlow<List<Track>> = _searchResults.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    private val _currentTrack = MutableStateFlow<Track?>(null)
    val currentTrack: StateFlow<Track?> = _currentTrack.asStateFlow()

    private val _queue = MutableStateFlow<List<Track>>(emptyList())
    val queue: StateFlow<List<Track>> = _queue.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _isBuffering = MutableStateFlow(false)
    val isBuffering: StateFlow<Boolean> = _isBuffering.asStateFlow()

    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    private val _lyrics = MutableStateFlow<LyricsResult?>(null)
    val lyrics: StateFlow<LyricsResult?> = _lyrics.asStateFlow()

    private val _isLoadingLyrics = MutableStateFlow(false)
    val isLoadingLyrics: StateFlow<Boolean> = _isLoadingLyrics.asStateFlow()

    private val _downloadSource = MutableStateFlow(DownloadSource.YOUTUBE_MUSIC)
    val downloadSource: StateFlow<DownloadSource> = _downloadSource.asStateFlow()

    private val _customMornyeUrl = MutableStateFlow("")
    val customMornyeUrl: StateFlow<String> = _customMornyeUrl.asStateFlow()

    private val _downloadState = MutableStateFlow<DownloadState>(DownloadState.Idle)
    val downloadState: StateFlow<DownloadState> = _downloadState.asStateFlow()

    init {
        connectMediaController()
        loadHome()
        startPositionTicker()
    }

    private fun connectMediaController() {
        val ctx = getApplication<Application>()
        val token = SessionToken(ctx, ComponentName(ctx, PlaybackService::class.java))
        val future = MediaController.Builder(ctx, token).buildAsync()
        future.addListener(
            {
                val mc = future.get()
                controller = mc
                mc.addListener(object : Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        _isPlaying.value = isPlaying
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        _isBuffering.value = playbackState == Player.STATE_BUFFERING
                        if (playbackState == Player.STATE_ENDED) {
                            playNext()
                        }
                    }
                })
            },
            ContextCompat.getMainExecutor(ctx),
        )
    }

    private fun startPositionTicker() {
        viewModelScope.launch {
            while (true) {
                controller?.let { mc ->
                    _positionMs.value = mc.currentPosition.coerceAtLeast(0L)
                    val dur = mc.duration
                    if (dur > 0) _durationMs.value = dur
                }
                delay(250L)
            }
        }
    }

    fun loadHome() {
        viewModelScope.launch {
            _isLoadingHome.value = true
            runCatching { InnertubeService.getHomeShelves() }
                .onSuccess { _homeShelves.value = it }
            _isLoadingHome.value = false
        }
    }

    fun updateSearchQuery(q: String) {
        _searchQuery.value = q
        if (q.isBlank()) {
            _searchResults.value = emptyList()
        }
    }

    fun search(songsOnly: Boolean = true) {
        val q = _searchQuery.value.trim()
        if (q.isEmpty()) return
        viewModelScope.launch {
            _isSearching.value = true
            runCatching { InnertubeService.searchSongs(q, songsOnly = songsOnly) }
                .onSuccess { _searchResults.value = it }
            _isSearching.value = false
        }
    }

    /**
     * Streaming is ALWAYS from YouTube Music.
     */
    fun playTrack(track: Track, fetchUpNext: Boolean = true) {
        _currentTrack.value = track
        _positionMs.value = 0L
        _durationMs.value = track.durationSec * 1000L
        _isBuffering.value = true

        viewModelScope.launch {
            runCatching { InnertubeService.resolveStream(track.id) }
                .onSuccess { stream ->
                    val mediaItem = MediaItem.Builder()
                        .setMediaId(track.id)
                        .setUri(stream.url)
                        .setMediaMetadata(
                            MediaMetadata.Builder()
                                .setTitle(track.title)
                                .setArtist(track.artist)
                                .setAlbumTitle(track.album)
                                .setArtworkUri(Uri.parse(track.artworkUrl))
                                .build(),
                        )
                        .build()
                    controller?.apply {
                        setMediaItem(mediaItem)
                        prepare()
                        play()
                    }
                }
                .onFailure {
                    _isBuffering.value = false
                }
        }

        // Load synced lyrics
        viewModelScope.launch {
            _isLoadingLyrics.value = true
            _lyrics.value = LyricsRepository.getLyrics(
                videoId = track.id,
                title = track.title,
                artist = track.artist,
                durationSec = track.durationSec,
            )
            _isLoadingLyrics.value = false
        }

        // Load Up Next queue from YouTube Music
        if (fetchUpNext) {
            viewModelScope.launch {
                runCatching { InnertubeService.getUpNext(track.id) }
                    .onSuccess { _queue.value = it }
            }
        }
    }

    fun togglePlayPause() {
        controller?.let { mc ->
            if (mc.isPlaying) mc.pause() else mc.play()
        }
    }

    fun seekTo(ms: Long) {
        controller?.seekTo(ms.coerceAtLeast(0L))
        _positionMs.value = ms.coerceAtLeast(0L)
    }

    fun playNext() {
        val current = _currentTrack.value ?: return
        val q = _queue.value
        if (q.isEmpty()) return
        val idx = q.indexOfFirst { it.id == current.id }
        val next = if (idx >= 0 && idx + 1 < q.size) q[idx + 1] else q.first()
        playTrack(next, fetchUpNext = false)
    }

    fun playPrevious() {
        if ((controller?.currentPosition ?: 0L) > 3000L) {
            seekTo(0L)
            return
        }
        val q = _queue.value
        val current = _currentTrack.value ?: return
        val idx = q.indexOfFirst { it.id == current.id }
        if (idx > 0) {
            playTrack(q[idx - 1], fetchUpNext = false)
        } else {
            seekTo(0L)
        }
    }

    fun setDownloadSource(source: DownloadSource) {
        _downloadSource.value = source
    }

    fun setCustomMornyeUrl(url: String) {
        _customMornyeUrl.value = url
    }

    fun downloadTrack(track: Track, overrideSource: DownloadSource? = null) {
        val source = overrideSource ?: _downloadSource.value
        viewModelScope.launch {
            _downloadState.value = DownloadState.Downloading(track.title, source)
            runCatching {
                MusicDownloader.downloadTrack(
                    context = getApplication(),
                    track = track,
                    source = source,
                    customMornyeUrl = _customMornyeUrl.value,
                )
            }.onSuccess { outcome ->
                _downloadState.value = DownloadState.Success(
                    "Saved ${outcome.fileName} (${outcome.providerLabel} • ${outcome.qualityLabel})",
                )
            }.onFailure { err ->
                _downloadState.value = DownloadState.Error(
                    err.message ?: "Download failed",
                    track = track,
                )
            }
        }
    }

    fun clearDownloadState() {
        _downloadState.value = DownloadState.Idle
    }

    override fun onCleared() {
        controller?.release()
        controller = null
        super.onCleared()
    }
}
