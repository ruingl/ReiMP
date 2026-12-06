package com.reimp.music.ui

import android.app.Application
import android.content.ComponentName
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.reimp.music.data.download.MusicDownloader
import com.reimp.music.data.innertube.InnertubeService
import com.reimp.music.data.innertube.StreamResolver
import com.reimp.music.data.library.LibraryRepository
import com.reimp.music.data.library.PersistedLibrary
import com.reimp.music.data.lyrics.LyricsRepository
import com.reimp.music.model.DownloadSource
import com.reimp.music.model.DownloadState
import com.reimp.music.model.LibraryTab
import com.reimp.music.model.NavTab
import com.reimp.music.model.SearchFilter
import com.reimp.music.model.SearchResultsBundle
import com.reimp.music.model.Track
import com.reimp.music.player.PlaybackService
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ReiMPViewModel(application: Application) : AndroidViewModel(application) {
    private val libraryRepo = LibraryRepository(application)
    private var controller: MediaController? = null
    private var pendingMediaItem: MediaItem? = null
    private var retriedTrackId: String? = null
    private var playJob: Job? = null
    private var suggestionJob: Job? = null

    private val _uiState = MutableStateFlow(ReiMPUiState())
    val uiState: StateFlow<ReiMPUiState> = _uiState.asStateFlow()

    init {
        connectMediaController()
        loadInitialData()
        startPositionTicker()
    }

    private fun connectMediaController() {
        val ctx = getApplication<Application>()
        val token = SessionToken(ctx, ComponentName(ctx, PlaybackService::class.java))
        val future = MediaController.Builder(ctx, token).buildAsync()
        future.addListener(
            {
                runCatching { future.get() }.onSuccess { mc ->
                    controller = mc
                    mc.addListener(object : Player.Listener {
                        override fun onIsPlayingChanged(isPlaying: Boolean) {
                            _uiState.update { it.copy(isPlaying = isPlaying) }
                        }

                        override fun onPlaybackStateChanged(playbackState: Int) {
                            _uiState.update {
                                it.copy(
                                    isBuffering = playbackState == Player.STATE_BUFFERING,
                                )
                            }
                            if (playbackState == Player.STATE_ENDED) {
                                handleTrackEnded()
                            }
                        }

                        override fun onPlayerError(error: PlaybackException) {
                            val current = _uiState.value.currentTrack
                            if (current != null && !current.isOffline && retriedTrackId != current.id) {
                                // Auto-retry once with fresh URL in case stream expired
                                retriedTrackId = current.id
                                StreamResolver.invalidate(current.id)
                                playTrack(current, fetchUpNext = false, forceRefresh = true)
                            } else {
                                _uiState.update {
                                    it.copy(
                                        isBuffering = false,
                                        isPlaying = false,
                                        playbackError = "Playback failed: ${error.localizedMessage ?: "Unable to play stream"}",
                                    )
                                }
                            }
                        }
                    })

                    // Flush any track tapped before MediaController finished connecting
                    pendingMediaItem?.let { item ->
                        pendingMediaItem = null
                        mc.setMediaItem(item)
                        mc.prepare()
                        mc.play()
                    }
                }
            },
            ContextCompat.getMainExecutor(ctx),
        )
    }

    private fun startPositionTicker() {
        viewModelScope.launch {
            while (true) {
                controller?.let { mc ->
                    val pos = mc.currentPosition.coerceAtLeast(0L)
                    val dur = mc.duration
                    _uiState.update { state ->
                        state.copy(
                            positionMs = pos,
                            durationMs = if (dur > 0) dur else state.durationMs,
                        )
                    }
                }
                delay(250L)
            }
        }
    }

    private fun loadInitialData() {
        viewModelScope.launch {
            val saved = libraryRepo.load()
            _uiState.update {
                it.copy(
                    offlineTracks = saved.downloads,
                    favorites = saved.favorites,
                    playlists = saved.playlists,
                    recentTracks = saved.recent,
                    searchHistory = saved.searchHistory,
                    mornyeApiUrl = saved.mornyeApiUrl.ifBlank { MusicDownloader.DEFAULT_MORNYE_API_URL },
                )
            }
            refreshOfflineLibrary()
        }
        loadHome()
    }

    private fun persistLibrary() {
        val s = _uiState.value
        viewModelScope.launch {
            libraryRepo.save(
                PersistedLibrary(
                    downloads = s.offlineTracks.filter { !it.id.startsWith("local_") },
                    favorites = s.favorites,
                    playlists = s.playlists,
                    recent = s.recentTracks,
                    searchHistory = s.searchHistory,
                    mornyeApiUrl = s.mornyeApiUrl,
                ),
            )
        }
    }

    fun selectTab(tab: NavTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun selectLibraryTab(tab: LibraryTab) {
        _uiState.update { it.copy(activeLibraryTab = tab) }
    }

    fun loadHome() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingHome = true, homeError = null) }
            runCatching { InnertubeService.getHomeShelves() }
                .onSuccess { shelves ->
                    _uiState.update {
                        it.copy(
                            homeShelves = shelves,
                            isLoadingHome = false,
                            homeError = if (shelves.isEmpty()) "Offline mode — browse your Library tab for saved music." else null,
                        )
                    }
                }
                .onFailure {
                    _uiState.update {
                        it.copy(
                            isLoadingHome = false,
                            homeError = "Couldn't reach YouTube Music. Your Offline Library is still ready to play.",
                        )
                    }
                }
        }
    }

    fun refreshOfflineLibrary() {
        viewModelScope.launch {
            _uiState.update { it.copy(isScanningOffline = true) }
            val merged = libraryRepo.scanOfflineTracks(_uiState.value.offlineTracks)
            _uiState.update { it.copy(offlineTracks = merged, isScanningOffline = false) }
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query, browseTitle = null, browseTracks = emptyList()) }
        suggestionJob?.cancel()
        if (query.isBlank()) {
            _uiState.update { it.copy(searchSuggestions = emptyList(), searchResults = SearchResultsBundle()) }
            return
        }
        suggestionJob = viewModelScope.launch {
            delay(260L)
            runCatching { InnertubeService.getSearchSuggestions(query) }
                .onSuccess { suggestions ->
                    _uiState.update { it.copy(searchSuggestions = suggestions) }
                }
        }
    }

    fun selectSearchFilter(filter: SearchFilter) {
        _uiState.update { it.copy(searchFilter = filter) }
        if (_uiState.value.searchQuery.isNotBlank()) {
            executeSearch(_uiState.value.searchQuery, filter)
        }
    }

    fun executeSearch(query: String = _uiState.value.searchQuery, filter: SearchFilter = _uiState.value.searchFilter) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        suggestionJob?.cancel()

        val updatedHistory = (listOf(trimmed) + _uiState.value.searchHistory.filterNot { it.equals(trimmed, true) })
            .take(15)

        _uiState.update {
            it.copy(
                searchQuery = trimmed,
                searchSuggestions = emptyList(),
                searchHistory = updatedHistory,
                isSearching = true,
                browseTitle = null,
                browseTracks = emptyList(),
            )
        }
        persistLibrary()

        viewModelScope.launch {
            runCatching { InnertubeService.search(trimmed, filter) }
                .onSuccess { bundle ->
                    _uiState.update { it.copy(searchResults = bundle, isSearching = false) }
                }
                .onFailure {
                    _uiState.update {
                        it.copy(
                            isSearching = false,
                            playbackError = "Search failed. Check your connection.",
                        )
                    }
                }
        }
    }

    fun clearSearchHistory() {
        _uiState.update { it.copy(searchHistory = emptyList()) }
        persistLibrary()
    }

    fun openBrowseCollection(title: String, browseId: String) {
        _uiState.update { it.copy(browseTitle = title, isLoadingBrowse = true, browseTracks = emptyList()) }
        viewModelScope.launch {
            runCatching { InnertubeService.browseTracks(browseId) }
                .onSuccess { tracks ->
                    _uiState.update { it.copy(browseTracks = tracks, isLoadingBrowse = false) }
                }
                .onFailure {
                    _uiState.update { it.copy(isLoadingBrowse = false) }
                }
        }
    }

    fun closeBrowseCollection() {
        _uiState.update { it.copy(browseTitle = null, browseTracks = emptyList()) }
    }

    /**
     * Plays an offline track directly from local storage if available,
     * otherwise ALWAYS streams from YouTube Music via StreamResolver.
     */
    fun playTrack(
        track: Track,
        customQueue: List<Track>? = null,
        fetchUpNext: Boolean = true,
        forceRefresh: Boolean = false,
    ) {
        playJob?.cancel()
        if (!forceRefresh) retriedTrackId = null

        // If user already downloaded this track, prefer offline local file automatically!
        val offlineVersion = if (track.isOffline) {
            track
        } else {
            _uiState.value.offlineTracks.firstOrNull { it.id == track.id && it.isOffline }
        }
        val effectiveTrack = offlineVersion ?: track

        val updatedRecent = (listOf(effectiveTrack) + _uiState.value.recentTracks.filterNot { it.id == effectiveTrack.id })
            .take(30)

        _uiState.update { state ->
            state.copy(
                currentTrack = effectiveTrack,
                queue = customQueue ?: state.queue,
                recentTracks = updatedRecent,
                positionMs = 0L,
                durationMs = effectiveTrack.durationSec * 1000L,
                isBuffering = !effectiveTrack.isOffline,
                playbackError = null,
            )
        }
        persistLibrary()

        playJob = viewModelScope.launch {
            runCatching {
                val playUri = if (effectiveTrack.isOffline) {
                    Uri.parse(effectiveTrack.localUri!!)
                } else {
                    Uri.parse(InnertubeService.resolveStream(effectiveTrack.id, forceRefresh = forceRefresh).url)
                }

                val mediaItem = MediaItem.Builder()
                    .setMediaId(effectiveTrack.id)
                    .setUri(playUri)
                    .setMediaMetadata(
                        MediaMetadata.Builder()
                            .setTitle(effectiveTrack.title)
                            .setArtist(effectiveTrack.artist)
                            .setAlbumTitle(effectiveTrack.album)
                            .setArtworkUri(
                                effectiveTrack.artworkUrl.takeIf { it.isNotBlank() }?.let(Uri::parse),
                            )
                            .build(),
                    )
                    .build()

                val mc = controller
                if (mc != null) {
                    mc.setMediaItem(mediaItem)
                    mc.prepare()
                    mc.play()
                } else {
                    pendingMediaItem = mediaItem
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isBuffering = false,
                        isPlaying = false,
                        playbackError = err.message ?: "Failed to start track",
                    )
                }
            }
        }

        // Load synced lyrics (check offline cache first, then LRCLIB + YouTube Music)
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingLyrics = true, lyrics = null) }
            val cached = libraryRepo.loadCachedLyrics(effectiveTrack.id)
            if (cached != null) {
                _uiState.update { it.copy(lyrics = cached, isLoadingLyrics = false) }
            }
            val online = runCatching {
                LyricsRepository.getLyrics(
                    videoId = effectiveTrack.id,
                    title = effectiveTrack.title,
                    artist = effectiveTrack.artist,
                    durationSec = effectiveTrack.durationSec,
                )
            }.getOrNull()
            if (online != null && online.lines.isNotEmpty()) {
                _uiState.update { it.copy(lyrics = online, isLoadingLyrics = false) }
                if (effectiveTrack.isOffline) {
                    libraryRepo.cacheLyrics(effectiveTrack.id, online)
                }
            } else {
                _uiState.update { it.copy(isLoadingLyrics = false) }
            }
        }

        // Populate Up Next queue from YouTube Music for streaming tracks
        if (fetchUpNext && customQueue == null && !effectiveTrack.isOffline) {
            viewModelScope.launch {
                runCatching { InnertubeService.getUpNext(effectiveTrack.id) }
                    .onSuccess { upNext ->
                        if (upNext.isNotEmpty()) {
                            _uiState.update { it.copy(queue = listOf(effectiveTrack) + upNext) }
                        }
                    }
            }
        }
    }

    fun togglePlayPause() {
        val mc = controller
        if (mc != null) {
            if (mc.isPlaying) mc.pause() else mc.play()
        } else {
            _uiState.value.currentTrack?.let { playTrack(it, fetchUpNext = false) }
        }
    }

    fun seekTo(ms: Long) {
        val target = ms.coerceAtLeast(0L)
        controller?.seekTo(target)
        _uiState.update { it.copy(positionMs = target) }
    }

    fun toggleShuffle() {
        _uiState.update { it.copy(shuffleEnabled = !it.shuffleEnabled) }
    }

    fun toggleRepeatOne() {
        _uiState.update { it.copy(repeatOneEnabled = !it.repeatOneEnabled) }
    }

    private fun handleTrackEnded() {
        if (_uiState.value.repeatOneEnabled) {
            seekTo(0L)
            controller?.play()
        } else {
            playNext()
        }
    }

    fun playNext() {
        val state = _uiState.value
        val q = state.queue
        if (q.isEmpty()) return
        val current = state.currentTrack
        val next = if (state.shuffleEnabled && q.size > 1) {
            q.filterNot { it.id == current?.id }.random()
        } else {
            val idx = q.indexOfFirst { it.id == current?.id }
            if (idx >= 0 && idx + 1 < q.size) q[idx + 1] else q.first()
        }
        playTrack(next, customQueue = q, fetchUpNext = false)
    }

    fun playPrevious() {
        if ((controller?.currentPosition ?: 0L) > 3000L) {
            seekTo(0L)
            return
        }
        val state = _uiState.value
        val q = state.queue
        val current = state.currentTrack ?: return
        val idx = q.indexOfFirst { it.id == current.id }
        if (idx > 0) {
            playTrack(q[idx - 1], customQueue = q, fetchUpNext = false)
        } else {
            seekTo(0L)
        }
    }

    fun clearPlaybackError() {
        _uiState.update { it.copy(playbackError = null) }
    }

    // Library mutations
    fun toggleFavorite(track: Track) {
        _uiState.update { state ->
            val exists = state.favorites.any { it.id == track.id }
            val updated = if (exists) {
                state.favorites.filterNot { it.id == track.id }
            } else {
                listOf(track) + state.favorites
            }
            state.copy(favorites = updated)
        }
        persistLibrary()
    }

    fun createPlaylist(name: String, initialTrack: Track? = null) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        val created = libraryRepo.newPlaylist(clean, initialTrack)
        _uiState.update { it.copy(playlists = listOf(created) + it.playlists) }
        persistLibrary()
    }

    fun addTrackToPlaylist(playlistId: String, track: Track) {
        _uiState.update { state ->
            val updated = state.playlists.map { pl ->
                if (pl.id == playlistId && pl.tracks.none { it.id == track.id }) {
                    pl.copy(tracks = pl.tracks + track)
                } else {
                    pl
                }
            }
            state.copy(playlists = updated)
        }
        persistLibrary()
    }

    fun removeTrackFromPlaylist(playlistId: String, trackId: String) {
        _uiState.update { state ->
            val updated = state.playlists.map { pl ->
                if (pl.id == playlistId) pl.copy(tracks = pl.tracks.filterNot { it.id == trackId }) else pl
            }
            state.copy(playlists = updated)
        }
        persistLibrary()
    }

    fun deletePlaylist(playlistId: String) {
        _uiState.update { state ->
            state.copy(playlists = state.playlists.filterNot { it.id == playlistId })
        }
        persistLibrary()
    }

    // Download source & Mornye api.zarz.moe configuration
    fun setDownloadSource(source: DownloadSource) {
        _uiState.update { it.copy(downloadSource = source) }
    }

    fun setMornyeApiUrl(url: String) {
        _uiState.update { it.copy(mornyeApiUrl = url) }
        persistLibrary()
    }

    fun resetMornyeApiUrl() {
        setMornyeApiUrl(MusicDownloader.DEFAULT_MORNYE_API_URL)
    }

    fun downloadTrack(track: Track, overrideSource: DownloadSource? = null) {
        val source = overrideSource ?: _uiState.value.downloadSource
        val apiUrl = _uiState.value.mornyeApiUrl.ifBlank { MusicDownloader.DEFAULT_MORNYE_API_URL }

        viewModelScope.launch {
            _uiState.update { it.copy(downloadState = DownloadState.Downloading(track.title, source)) }
            runCatching {
                MusicDownloader.downloadTrack(
                    context = getApplication(),
                    track = track,
                    source = source,
                    mornyeApiUrl = apiUrl,
                )
            }.onSuccess { outcome ->
                val offlineTrack = track.copy(
                    localUri = outcome.savedUri,
                    audioQualityBadge = outcome.badge,
                )
                _uiState.update { state ->
                    val updatedOffline = listOf(offlineTrack) + state.offlineTracks.filterNot {
                        it.id == offlineTrack.id || it.localUri == offlineTrack.localUri
                    }
                    state.copy(
                        offlineTracks = updatedOffline,
                        downloadState = DownloadState.Success(
                            "Saved ${outcome.fileName} (${outcome.providerLabel} • ${outcome.qualityLabel})",
                        ),
                    )
                }
                persistLibrary()

                // Cache lyrics for offline playback
                runCatching {
                    val lyr = LyricsRepository.getLyrics(track.id, track.title, track.artist, track.durationSec)
                    if (lyr.lines.isNotEmpty()) libraryRepo.cacheLyrics(track.id, lyr)
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        downloadState = DownloadState.Error(
                            err.message ?: "Download failed",
                            track = track,
                        ),
                    )
                }
            }
        }
    }

    fun clearDownloadState() {
        _uiState.update { it.copy(downloadState = DownloadState.Idle) }
    }

    override fun onCleared() {
        controller?.release()
        controller = null
        super.onCleared()
    }
}
