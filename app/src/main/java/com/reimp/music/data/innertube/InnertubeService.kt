package com.reimp.music.data.innertube

import com.reimp.music.model.HomeShelf
import com.reimp.music.model.SearchAlbum
import com.reimp.music.model.SearchArtist
import com.reimp.music.model.SearchFilter
import com.reimp.music.model.SearchResultsBundle
import com.reimp.music.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

data class ResolvedStream(
    val url: String,
    val mimeType: String,
    val ext: String,
    val bitrate: Int,
    val headers: Map<String, String>,
)

object InnertubeService {
    private const val MUSIC_BASE = "https://music.youtube.com/youtubei/v1"
    private const val MUSIC_ORIGIN = "https://music.youtube.com"
    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    private val json = Json { ignoreUnknownKeys = true }

    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    fun upscaleArtwork(url: String?, size: Int = 1200): String {
        if (url.isNullOrBlank()) return ""
        if (url.contains("lh3.googleusercontent.com") || url.contains("yt3.ggpht.com")) {
            return url.replace(Regex("=[whs]\\d+[^?&#]*"), "=w$size-h$size-l90-rj")
        }
        if (url.contains("i.ytimg.com")) {
            return url.replace(Regex("/(hqdefault|mqdefault|sddefault|default)\\.jpg"), "/maxresdefault.jpg")
        }
        return url
    }

    /**
     * Live search autocomplete suggestions from YouTube Music InnerTube.
     */
    suspend fun getSearchSuggestions(query: String): List<String> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()
        val body = buildJsonObject {
            put("context", webRemixContext())
            put("input", trimmed)
        }
        val root = postMusic("music/get_search_suggestions", body) ?: return@withContext emptyList()
        val suggestions = mutableListOf<String>()
        collectSuggestionsRecursive(root, suggestions)
        suggestions.distinct().take(8)
    }

    /**
     * Full structured YouTube Music search supporting All / Songs / Videos / Albums / Artists.
     */
    suspend fun search(query: String, filter: SearchFilter = SearchFilter.ALL): SearchResultsBundle =
        withContext(Dispatchers.IO) {
            val trimmed = query.trim()
            if (trimmed.isEmpty()) return@withContext SearchResultsBundle()
            val body = buildJsonObject {
                put("context", webRemixContext())
                put("query", trimmed)
                filter.params?.let { put("params", it) }
            }
            val root = postMusic("search", body) ?: return@withContext SearchResultsBundle()
            val tracks = mutableListOf<Track>()
            val albums = mutableListOf<SearchAlbum>()
            val artists = mutableListOf<SearchArtist>()
            val seenTrackIds = mutableSetOf<String>()
            val seenAlbumIds = mutableSetOf<String>()
            val seenArtistIds = mutableSetOf<String>()

            collectSearchResultsRecursive(
                element = root,
                tracks = tracks,
                albums = albums,
                artists = artists,
                seenTrackIds = seenTrackIds,
                seenAlbumIds = seenAlbumIds,
                seenArtistIds = seenArtistIds,
            )

            SearchResultsBundle(
                tracks = tracks,
                albums = albums,
                artists = artists,
            )
        }

    suspend fun searchSongs(query: String, songsOnly: Boolean = true): List<Track> =
        search(query, if (songsOnly) SearchFilter.SONGS else SearchFilter.ALL).tracks

    /**
     * Loads all tracks from a YouTube Music album or artist browseId.
     */
    suspend fun browseTracks(browseId: String): List<Track> = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put("context", webRemixContext())
            put("browseId", browseId)
        }
        val root = postMusic("browse", body) ?: return@withContext emptyList()
        val tracks = mutableListOf<Track>()
        val fallbackArt = findFirstHeaderThumbnail(root)
        collectTracksRecursive(root, tracks, mutableSetOf())
        if (fallbackArt.isNullOrBlank()) {
            tracks
        } else {
            val hd = upscaleArtwork(fallbackArt, 1200)
            val thumb = upscaleArtwork(fallbackArt, 300)
            tracks.map {
                if (it.artworkUrl.isBlank()) it.copy(artworkUrl = hd, artworkThumbUrl = thumb) else it
            }
        }
    }

    suspend fun getHomeShelves(): List<HomeShelf> = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put("context", webRemixContext())
            put("browseId", "FEmusic_home")
        }
        val root = postMusic("browse", body)
        val shelves = mutableListOf<HomeShelf>()
        if (root != null) {
            collectShelvesRecursive(root, shelves)
        }
        if (shelves.isEmpty()) {
            val trending = search("top songs 2026", SearchFilter.SONGS).tracks
            if (trending.isNotEmpty()) {
                shelves.add(HomeShelf(title = "Quick Picks", tracks = trending.take(15)))
            }
            val chill = search("chill lofi pop hits", SearchFilter.SONGS).tracks
            if (chill.isNotEmpty()) {
                shelves.add(HomeShelf(title = "Chill Mix", tracks = chill.take(15)))
            }
        }
        shelves
    }

    suspend fun getUpNext(videoId: String): List<Track> = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put("context", webRemixContext())
            put("videoId", videoId)
            put("isAudioOnly", true)
        }
        val root = postMusic("next", body) ?: return@withContext emptyList()
        val tracks = mutableListOf<Track>()
        val seen = mutableSetOf(videoId)
        collectTracksRecursive(root, tracks, seen)
        tracks.take(25)
    }

    suspend fun getYouTubeMusicLyrics(videoId: String): String? = withContext(Dispatchers.IO) {
        val nextBody = buildJsonObject {
            put("context", webRemixContext())
            put("videoId", videoId)
        }
        val nextRoot = postMusic("next", nextBody) ?: return@withContext null
        val browseId = findLyricsBrowseId(nextRoot) ?: return@withContext null

        val browseBody = buildJsonObject {
            put("context", webRemixContext())
            put("browseId", browseId)
        }
        val browseRoot = postMusic("browse", browseBody) ?: return@withContext null
        findDescriptionText(browseRoot)
    }

    /**
     * Resolves an audio stream via StreamResolver (NewPipeExtractor + direct InnerTube fallback).
     */
    suspend fun resolveStream(videoId: String, forceRefresh: Boolean = false): ResolvedStream =
        StreamResolver.resolve(videoId, forceRefresh)

    /**
     * Direct InnerTube /player fallback used if NewPipeExtractor encounters an error.
     */
    internal suspend fun resolveStreamDirect(videoId: String): ResolvedStream = withContext(Dispatchers.IO) {
        val clients = listOf(
            Triple(PlayerClient.ANDROID_VR, "28", androidVrContext()),
            Triple(PlayerClient.IOS, "5", iosContext()),
            Triple(PlayerClient.ANDROID_MUSIC, "21", androidMusicContext()),
        )

        var lastError = "No playable audio stream found"
        for ((client, clientId, ctx) in clients) {
            try {
                val payload = buildJsonObject {
                    put("context", ctx)
                    put("videoId", videoId)
                    put("contentCheckOk", true)
                    put("racyCheckOk", true)
                }
                val root = postPlayer(client, clientId, payload) ?: continue
                val streaming = root["streamingData"]?.jsonObject ?: continue
                val adaptive = streaming["adaptiveFormats"]?.jsonArray.orEmpty()
                val regular = streaming["formats"]?.jsonArray.orEmpty()

                val candidates = (adaptive + regular)
                    .mapNotNull { it as? JsonObject }
                    .filter { fmt ->
                        val mime = fmt["mimeType"]?.jsonPrimitive?.contentOrNull.orEmpty()
                        val url = fmt["url"]?.jsonPrimitive?.contentOrNull
                        mime.startsWith("audio/") && !url.isNullOrBlank()
                    }
                    .sortedWith(
                        compareByDescending<JsonObject> {
                            it["mimeType"]?.jsonPrimitive?.contentOrNull?.contains("audio/mp4") == true
                        }.thenByDescending {
                            it["bitrate"]?.jsonPrimitive?.intOrNull ?: 0
                        },
                    )

                val best = candidates.firstOrNull() ?: continue
                val streamUrl = best["url"]?.jsonPrimitive?.contentOrNull ?: continue
                val rawMime = best["mimeType"]?.jsonPrimitive?.contentOrNull ?: "audio/mp4"
                val mime = rawMime.substringBefore(";").trim()
                val ext = if (mime.contains("webm")) "webm" else "m4a"
                val bitrate = best["bitrate"]?.jsonPrimitive?.intOrNull ?: 128000
                val matchedClient = PlayerClient.forStreamUrl(streamUrl)

                return@withContext ResolvedStream(
                    url = streamUrl,
                    mimeType = mime,
                    ext = ext,
                    bitrate = bitrate,
                    headers = matchedClient.mediaHeaders(),
                )
            } catch (e: Exception) {
                lastError = e.message ?: lastError
            }
        }
        throw IllegalStateException("Direct InnerTube failed: $lastError")
    }

    private fun postMusic(endpoint: String, payload: JsonObject): JsonObject? {
        val request = Request.Builder()
            .url("$MUSIC_BASE/$endpoint?prettyPrint=false")
            .header("User-Agent", PlayerClient.WEB_REMIX.userAgent)
            .header("Origin", MUSIC_ORIGIN)
            .header("Referer", "$MUSIC_ORIGIN/")
            .header("X-YouTube-Client-Name", "67")
            .header("X-YouTube-Client-Version", PlayerClient.WEB_REMIX.clientVersion)
            .header("Accept-Language", "en-US,en;q=0.9")
            .post(payload.toString().toRequestBody(JSON_MEDIA))
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val text = response.body?.string() ?: return null
            return json.parseToJsonElement(text) as? JsonObject
        }
    }

    private fun postPlayer(client: PlayerClient, clientId: String, payload: JsonObject): JsonObject? {
        val request = Request.Builder()
            .url("https://www.youtube.com/youtubei/v1/player?prettyPrint=false")
            .header("User-Agent", client.userAgent)
            .header("X-YouTube-Client-Name", clientId)
            .header("X-YouTube-Client-Version", client.clientVersion)
            .post(payload.toString().toRequestBody(JSON_MEDIA))
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val text = response.body?.string() ?: return null
            return json.parseToJsonElement(text) as? JsonObject
        }
    }

    private fun webRemixContext(): JsonObject = buildJsonObject {
        putJsonObject("client") {
            put("clientName", "WEB_REMIX")
            put("clientVersion", PlayerClient.WEB_REMIX.clientVersion)
            put("hl", "en")
            put("gl", "US")
        }
    }

    private fun iosContext(): JsonObject = buildJsonObject {
        putJsonObject("client") {
            put("clientName", "IOS")
            put("clientVersion", PlayerClient.IOS.clientVersion)
            put("deviceMake", "Apple")
            put("deviceModel", "iPhone16,2")
            put("osName", "iOS")
            put("osVersion", "18.3.2.22D82")
            put("hl", "en")
            put("gl", "US")
        }
    }

    private fun androidVrContext(): JsonObject = buildJsonObject {
        putJsonObject("client") {
            put("clientName", "ANDROID_VR")
            put("clientVersion", PlayerClient.ANDROID_VR.clientVersion)
            put("deviceMake", "Oculus")
            put("deviceModel", "Quest 3")
            put("osName", "Android")
            put("osVersion", "12L")
            put("androidSdkVersion", 32)
            put("hl", "en")
            put("gl", "US")
        }
    }

    private fun androidMusicContext(): JsonObject = buildJsonObject {
        putJsonObject("client") {
            put("clientName", "ANDROID_MUSIC")
            put("clientVersion", PlayerClient.ANDROID_MUSIC.clientVersion)
            put("osName", "Android")
            put("osVersion", "15")
            put("androidSdkVersion", 35)
            put("hl", "en")
            put("gl", "US")
        }
    }

    private fun collectSuggestionsRecursive(element: JsonElement, out: MutableList<String>) {
        when (element) {
            is JsonObject -> {
                element["searchSuggestionRenderer"]?.jsonObject
                    ?.get("navigationEndpoint")?.jsonObject
                    ?.get("searchEndpoint")?.jsonObject
                    ?.get("query")?.jsonPrimitive?.contentOrNull
                    ?.takeIf { it.isNotBlank() }
                    ?.let { out.add(it) }
                element.values.forEach { collectSuggestionsRecursive(it, out) }
            }
            is JsonArray -> element.forEach { collectSuggestionsRecursive(it, out) }
            is JsonPrimitive -> Unit
        }
    }

    private fun collectSearchResultsRecursive(
        element: JsonElement,
        tracks: MutableList<Track>,
        albums: MutableList<SearchAlbum>,
        artists: MutableList<SearchArtist>,
        seenTrackIds: MutableSet<String>,
        seenAlbumIds: MutableSet<String>,
        seenArtistIds: MutableSet<String>,
    ) {
        when (element) {
            is JsonObject -> {
                // Top result card (musicCardShelfRenderer)
                element["musicCardShelfRenderer"]?.jsonObject?.let { card ->
                    val title = card["title"]?.jsonObject?.let(::extractRunsText)
                    val subtitle = card["subtitle"]?.jsonObject?.let(::extractRunsText).orEmpty()
                    val thumb = extractThumbnail(card["thumbnail"]?.jsonObject)
                    val watchId = card["title"]?.jsonObject
                        ?.get("runs")?.jsonArray?.firstOrNull()?.jsonObject
                        ?.get("navigationEndpoint")?.jsonObject
                        ?.get("watchEndpoint")?.jsonObject
                        ?.get("videoId")?.jsonPrimitive?.contentOrNull
                        ?: card["onTap"]?.jsonObject?.get("watchEndpoint")?.jsonObject
                            ?.get("videoId")?.jsonPrimitive?.contentOrNull
                    val browseId = card["title"]?.jsonObject
                        ?.get("runs")?.jsonArray?.firstOrNull()?.jsonObject
                        ?.get("navigationEndpoint")?.jsonObject
                        ?.get("browseEndpoint")?.jsonObject
                        ?.get("browseId")?.jsonPrimitive?.contentOrNull

                    if (!watchId.isNullOrBlank() && !title.isNullOrBlank() && seenTrackIds.add(watchId)) {
                        val parts = subtitle.split(" • ").map { it.trim() }.filter { it.isNotEmpty() }
                        val durationText = parts.lastOrNull { it.matches(Regex("\\d+:\\d{2}(:\\d{2})?")) } ?: "0:00"
                        val artist = parts.firstOrNull {
                            !it.equals("Song", true) && !it.equals("Video", true) && it != durationText
                        } ?: "YouTube Music"
                        tracks.add(
                            Track(
                                id = watchId,
                                title = title,
                                artist = artist,
                                durationSec = parseDurationSec(durationText),
                                durationText = durationText,
                                artworkUrl = upscaleArtwork(thumb, 1200),
                                artworkThumbUrl = upscaleArtwork(thumb, 300),
                            ),
                        )
                    } else if (!browseId.isNullOrBlank() && !title.isNullOrBlank()) {
                        if (browseId.startsWith("MPRE") && seenAlbumIds.add(browseId)) {
                            albums.add(
                                SearchAlbum(
                                    browseId = browseId,
                                    title = title,
                                    artist = subtitle.substringAfter("•").trim().ifBlank { subtitle },
                                    artworkUrl = upscaleArtwork(thumb, 800),
                                ),
                            )
                        } else if (browseId.startsWith("UC") && seenArtistIds.add(browseId)) {
                            artists.add(
                                SearchArtist(
                                    browseId = browseId,
                                    name = title,
                                    subscribers = subtitle.substringAfter("•").trim().ifBlank { null },
                                    artworkUrl = upscaleArtwork(thumb, 600),
                                ),
                            )
                        }
                    }
                }

                element["musicResponsiveListItemRenderer"]?.jsonObject?.let { item ->
                    val track = parseResponsiveItem(item)
                    if (track != null) {
                        if (seenTrackIds.add(track.id)) tracks.add(track)
                    } else {
                        val browseId = item["navigationEndpoint"]?.jsonObject
                            ?.get("browseEndpoint")?.jsonObject
                            ?.get("browseId")?.jsonPrimitive?.contentOrNull
                        if (!browseId.isNullOrBlank()) {
                            val columns = item["flexColumns"]?.jsonArray.orEmpty()
                            val title = columns.getOrNull(0)?.jsonObject
                                ?.get("musicResponsiveListItemFlexColumnRenderer")?.jsonObject
                                ?.get("text")?.jsonObject?.let(::extractRunsText)
                            val subtitle = columns.getOrNull(1)?.jsonObject
                                ?.get("musicResponsiveListItemFlexColumnRenderer")?.jsonObject
                                ?.get("text")?.jsonObject?.let(::extractRunsText).orEmpty()
                            val thumb = extractThumbnail(item["thumbnail"]?.jsonObject)

                            if (!title.isNullOrBlank()) {
                                when {
                                    browseId.startsWith("MPRE") && seenAlbumIds.add(browseId) -> {
                                        val parts = subtitle.split(" • ").map { it.trim() }.filter { it.isNotEmpty() }
                                        val year = parts.lastOrNull { it.matches(Regex("\\d{4}")) }
                                        val artist = parts.firstOrNull {
                                            !it.equals("Album", true) && !it.equals("Single", true) &&
                                                !it.equals("EP", true) && it != year
                                        } ?: subtitle
                                        albums.add(
                                            SearchAlbum(
                                                browseId = browseId,
                                                title = title,
                                                artist = artist,
                                                year = year,
                                                artworkUrl = upscaleArtwork(thumb, 800),
                                            ),
                                        )
                                    }
                                    browseId.startsWith("UC") && seenArtistIds.add(browseId) -> {
                                        artists.add(
                                            SearchArtist(
                                                browseId = browseId,
                                                name = title,
                                                subscribers = subtitle.split(" • ").lastOrNull()?.takeIf { it != "Artist" },
                                                artworkUrl = upscaleArtwork(thumb, 600),
                                            ),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                element.values.forEach {
                    collectSearchResultsRecursive(
                        it, tracks, albums, artists, seenTrackIds, seenAlbumIds, seenArtistIds,
                    )
                }
            }
            is JsonArray -> element.forEach {
                collectSearchResultsRecursive(
                    it, tracks, albums, artists, seenTrackIds, seenAlbumIds, seenArtistIds,
                )
            }
            is JsonPrimitive -> Unit
        }
    }

    private fun collectShelvesRecursive(element: JsonElement, out: MutableList<HomeShelf>) {
        when (element) {
            is JsonObject -> {
                val shelf = element["musicCarouselShelfRenderer"]?.jsonObject
                if (shelf != null) {
                    val title = shelf["header"]
                        ?.jsonObject?.get("musicCarouselShelfBasicHeaderRenderer")
                        ?.jsonObject?.get("title")
                        ?.jsonObject?.let(::extractRunsText)
                        ?: "Recommended"
                    val tracks = mutableListOf<Track>()
                    collectTracksRecursive(shelf["contents"] ?: JsonArray(emptyList()), tracks, mutableSetOf())
                    if (tracks.isNotEmpty()) {
                        out.add(HomeShelf(title = title, tracks = tracks.take(15)))
                    }
                }
                element.values.forEach { collectShelvesRecursive(it, out) }
            }
            is JsonArray -> element.forEach { collectShelvesRecursive(it, out) }
            is JsonPrimitive -> Unit
        }
    }

    private fun collectTracksRecursive(
        element: JsonElement,
        out: MutableList<Track>,
        seen: MutableSet<String>,
    ) {
        when (element) {
            is JsonObject -> {
                element["musicResponsiveListItemRenderer"]?.jsonObject?.let { item ->
                    parseResponsiveItem(item)?.let { track ->
                        if (seen.add(track.id)) out.add(track)
                    }
                }
                element["musicTwoRowItemRenderer"]?.jsonObject?.let { item ->
                    parseTwoRowItem(item)?.let { track ->
                        if (seen.add(track.id)) out.add(track)
                    }
                }
                element["playlistPanelVideoRenderer"]?.jsonObject?.let { item ->
                    parsePanelVideo(item)?.let { track ->
                        if (seen.add(track.id)) out.add(track)
                    }
                }
                element.values.forEach { collectTracksRecursive(it, out, seen) }
            }
            is JsonArray -> element.forEach { collectTracksRecursive(it, out, seen) }
            is JsonPrimitive -> Unit
        }
    }

    private fun parseResponsiveItem(item: JsonObject): Track? {
        val videoId = item["playlistItemData"]?.jsonObject?.get("videoId")?.jsonPrimitive?.contentOrNull
            ?: item["overlay"]?.jsonObject
                ?.get("musicItemThumbnailOverlayRenderer")?.jsonObject
                ?.get("content")?.jsonObject
                ?.get("musicPlayButtonRenderer")?.jsonObject
                ?.get("playNavigationEndpoint")?.jsonObject
                ?.get("watchEndpoint")?.jsonObject
                ?.get("videoId")?.jsonPrimitive?.contentOrNull
            ?: return null

        val columns = item["flexColumns"]?.jsonArray.orEmpty()
        val title = columns.getOrNull(0)?.jsonObject
            ?.get("musicResponsiveListItemFlexColumnRenderer")?.jsonObject
            ?.get("text")?.jsonObject?.let(::extractRunsText)
            ?: return null

        val subtitle = columns.getOrNull(1)?.jsonObject
            ?.get("musicResponsiveListItemFlexColumnRenderer")?.jsonObject
            ?.get("text")?.jsonObject?.let(::extractRunsText)
            .orEmpty()

        val fixedDuration = item["fixedColumns"]?.jsonArray?.firstOrNull()?.jsonObject
            ?.get("musicResponsiveListItemFixedColumnRenderer")?.jsonObject
            ?.get("text")?.jsonObject?.let(::extractRunsText)

        val parts = subtitle.split(" • ").map { it.trim() }.filter { it.isNotEmpty() }
        val durationText = fixedDuration
            ?: parts.lastOrNull { it.matches(Regex("\\d+:\\d{2}(:\\d{2})?")) }
            ?: "0:00"
        val filtered = parts.filter {
            !it.equals("Song", true) && !it.equals("Video", true) &&
                it != durationText && !it.endsWith("plays", true) && !it.endsWith("views", true)
        }
        val artist = filtered.firstOrNull() ?: "Unknown Artist"
        val album = filtered.getOrNull(1)

        val thumbUrl = extractThumbnail(item["thumbnail"]?.jsonObject)
        return Track(
            id = videoId,
            title = title,
            artist = artist,
            album = album,
            durationSec = parseDurationSec(durationText),
            durationText = durationText,
            artworkUrl = upscaleArtwork(thumbUrl, 1200),
            artworkThumbUrl = upscaleArtwork(thumbUrl, 300),
        )
    }

    private fun parseTwoRowItem(item: JsonObject): Track? {
        val videoId = item["navigationEndpoint"]?.jsonObject
            ?.get("watchEndpoint")?.jsonObject
            ?.get("videoId")?.jsonPrimitive?.contentOrNull
            ?: return null
        val title = item["title"]?.jsonObject?.let(::extractRunsText) ?: return null
        val subtitle = item["subtitle"]?.jsonObject?.let(::extractRunsText).orEmpty()
        val artist = subtitle.split(" • ")
            .firstOrNull { !it.equals("Song", true) && !it.equals("Video", true) }
            ?.trim().orEmpty().ifBlank { "YouTube Music" }
        val thumbUrl = extractThumbnail(item["thumbnailRenderer"]?.jsonObject)
        return Track(
            id = videoId,
            title = title,
            artist = artist,
            artworkUrl = upscaleArtwork(thumbUrl, 1200),
            artworkThumbUrl = upscaleArtwork(thumbUrl, 300),
        )
    }

    private fun parsePanelVideo(item: JsonObject): Track? {
        val videoId = item["videoId"]?.jsonPrimitive?.contentOrNull ?: return null
        val title = item["title"]?.jsonObject?.let(::extractRunsText) ?: return null
        val byline = item["longBylineText"]?.jsonObject?.let(::extractRunsText)
            ?: item["shortBylineText"]?.jsonObject?.let(::extractRunsText).orEmpty()
        val parts = byline.split(" • ").map { it.trim() }
        val artist = parts.firstOrNull().orEmpty().ifBlank { "Unknown Artist" }
        val durationText = item["lengthText"]?.jsonObject?.let(::extractRunsText) ?: "0:00"
        val thumbUrl = extractThumbnail(item["thumbnail"]?.jsonObject)
        return Track(
            id = videoId,
            title = title,
            artist = artist,
            durationSec = parseDurationSec(durationText),
            durationText = durationText,
            artworkUrl = upscaleArtwork(thumbUrl, 1200),
            artworkThumbUrl = upscaleArtwork(thumbUrl, 300),
        )
    }

    private fun findFirstHeaderThumbnail(element: JsonElement): String? {
        when (element) {
            is JsonObject -> {
                element["musicResponsiveHeaderRenderer"]?.jsonObject?.get("thumbnail")?.jsonObject?.let {
                    extractThumbnail(it)?.let { url -> return url }
                }
                element["musicDetailHeaderRenderer"]?.jsonObject?.get("thumbnail")?.jsonObject?.let {
                    extractThumbnail(it)?.let { url -> return url }
                }
                for (v in element.values) {
                    findFirstHeaderThumbnail(v)?.let { return it }
                }
            }
            is JsonArray -> {
                for (item in element) {
                    findFirstHeaderThumbnail(item)?.let { return it }
                }
            }
            is JsonPrimitive -> Unit
        }
        return null
    }

    private fun extractRunsText(obj: JsonObject): String? {
        val runs = obj["runs"]?.jsonArray ?: return obj["simpleText"]?.jsonPrimitive?.contentOrNull
        return runs.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull }.joinToString("")
            .takeIf { it.isNotBlank() }
    }

    private fun extractThumbnail(obj: JsonObject?): String? {
        if (obj == null) return null
        val list = obj["musicThumbnailRenderer"]?.jsonObject
            ?.get("thumbnail")?.jsonObject
            ?.get("thumbnails")?.jsonArray
            ?: obj["croppedSquareThumbnailRenderer"]?.jsonObject
                ?.get("thumbnail")?.jsonObject
                ?.get("thumbnails")?.jsonArray
            ?: obj["thumbnails"]?.jsonArray
            ?: return null
        return list.lastOrNull()?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull
    }

    private fun parseDurationSec(text: String): Long {
        val parts = text.split(":").mapNotNull { it.toLongOrNull() }
        return when (parts.size) {
            2 -> parts[0] * 60 + parts[1]
            3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
            else -> 0L
        }
    }

    private fun findLyricsBrowseId(element: JsonElement): String? {
        when (element) {
            is JsonObject -> {
                val browseId = element["browseEndpoint"]?.jsonObject?.get("browseId")?.jsonPrimitive?.contentOrNull
                if (browseId != null && browseId.startsWith("MPLYt")) return browseId
                for (value in element.values) {
                    findLyricsBrowseId(value)?.let { return it }
                }
            }
            is JsonArray -> {
                for (item in element) {
                    findLyricsBrowseId(item)?.let { return it }
                }
            }
            is JsonPrimitive -> Unit
        }
        return null
    }

    private fun findDescriptionText(element: JsonElement): String? {
        when (element) {
            is JsonObject -> {
                element["musicDescriptionShelfRenderer"]?.jsonObject?.get("description")?.jsonObject?.let {
                    return extractRunsText(it)
                }
                for (value in element.values) {
                    findDescriptionText(value)?.let { return it }
                }
            }
            is JsonArray -> {
                for (item in element) {
                    findDescriptionText(item)?.let { return it }
                }
            }
            is JsonPrimitive -> Unit
        }
        return null
    }
}
