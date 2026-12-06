package com.reimp.music.data.download

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import com.reimp.music.data.innertube.InnertubeService
import com.reimp.music.data.lyrics.LyricsRepository
import com.reimp.music.model.DownloadSource
import com.reimp.music.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder

data class DownloadOutcome(
    val fileName: String,
    val savedUri: String,
    val providerLabel: String,
    val qualityLabel: String,
    val badge: String,
)

object MusicDownloader {
    const val DEFAULT_MORNYE_API_URL = "https://api.zarz.moe"

    private const val MORNYE_USER_AGENT = "SpotiFLAC-Mobile/4.6.0"
    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    private val json = Json { ignoreUnknownKeys = true }

    private val hifiMirrors = listOf(
        "https://eu-central.monochrome.tf",
        "https://us-west.monochrome.tf",
        "https://api.monochrome.tf",
        "https://monochrome-api.samidy.com",
        "https://tidal-api.binimum.org",
        "https://tidal.kinoplus.online",
        "https://triton.squid.wtf",
        "https://hifi-one.spotisaver.net",
    )

    suspend fun downloadTrack(
        context: Context,
        track: Track,
        source: DownloadSource,
        mornyeApiUrl: String = DEFAULT_MORNYE_API_URL,
    ): DownloadOutcome = withContext(Dispatchers.IO) {
        when (source) {
            DownloadSource.YOUTUBE_MUSIC -> downloadFromYouTubeMusic(context, track)
            DownloadSource.MORNYE -> downloadFromMornye(context, track, mornyeApiUrl)
        }
    }

    private suspend fun downloadFromYouTubeMusic(context: Context, track: Track): DownloadOutcome {
        val stream = InnertubeService.resolveStream(track.id)
        val fileName = "${sanitize("${track.artist} - ${track.title}")}.${stream.ext}"
        val reqBuilder = Request.Builder().url(stream.url)
        stream.headers.forEach { (k, v) -> reqBuilder.header(k, v) }

        val savedUri = InnertubeService.httpClient.newCall(reqBuilder.build()).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("YouTube Music download failed (HTTP ${response.code})")
            }
            val body = response.body ?: throw IllegalStateException("Empty audio response")
            body.byteStream().use { input ->
                saveToMusicFolder(context, fileName, stream.mimeType, input)
            }
        }

        return DownloadOutcome(
            fileName = fileName,
            savedUri = savedUri,
            providerLabel = "YouTube Music",
            qualityLabel = "${stream.bitrate / 1000} kbps ${stream.ext.uppercase()}",
            badge = stream.ext.uppercase(),
        )
    }

    /**
     * Automatically points to Mornye's API (https://api.zarz.moe) first:
     * 1. Cross-platform link resolution via GET {base}/v1/resolve?url=https://music.youtube.com/watch?v={id}
     * 2. Lossless FLAC stream resolution via POST {base}/v1/dl/tid2 (with Base64 manifest decoding)
     * 3. Automatic fallback to Monochrome / SquidWTF / Binimum Hi-Fi mirrors if api.zarz.moe is rate-limited
     */
    private fun downloadFromMornye(
        context: Context,
        track: Track,
        mornyeApiUrl: String,
    ): DownloadOutcome {
        val apiBase = mornyeApiUrl.trim().trimEnd('/').ifBlank { DEFAULT_MORNYE_API_URL }
        val cleanTitle = LyricsRepository.cleanMetadata(track.title)
        val cleanArtist = LyricsRepository.cleanMetadata(track.artist.substringBefore(","))
        val query = "$cleanArtist $cleanTitle".trim()
        val encodedQuery = URLEncoder.encode(query, "UTF-8")

        // Step 1: Resolve Tidal track ID automatically via api.zarz.moe/v1/resolve
        var tidalTrackId: String? = resolveTidalIdViaZarz(apiBase, track.id)

        // If /v1/resolve didn't return a Tidal ID, search Hi-Fi catalogs for the Tidal ID
        if (tidalTrackId == null) {
            tidalTrackId = searchTidalTrackId(encodedQuery)
        }

        // Step 2: Try Mornye API (api.zarz.moe/v1/dl/tid2) directly
        if (tidalTrackId != null) {
            val zarzStream = fetchFromZarzTid2(apiBase, tidalTrackId)
            if (zarzStream != null) {
                val fileName = "${sanitize("$cleanArtist - $cleanTitle")}.flac"
                val savedUri = streamToDisk(context, zarzStream.url, fileName, "audio/flac")
                return DownloadOutcome(
                    fileName = fileName,
                    savedUri = savedUri,
                    providerLabel = "Mornye (api.zarz.moe)",
                    qualityLabel = zarzStream.qualityLabel,
                    badge = "FLAC",
                )
            }
        }

        // Also support custom Mornye-Python server if user set a non-zarz URL
        if (!apiBase.contains("api.zarz.moe", ignoreCase = true)) {
            val res = fetchJson("$apiBase/api/v1/search?q=$encodedQuery")
            val first = res?.get("tracks")?.jsonArray?.firstOrNull()?.jsonObject
            val dlUrl = first?.get("download_url")?.jsonPrimitive?.contentOrNull
            if (!dlUrl.isNullOrBlank()) {
                val fileName = "${sanitize("$cleanArtist - $cleanTitle")}.flac"
                val savedUri = streamToDisk(context, dlUrl, fileName, "audio/flac")
                return DownloadOutcome(fileName, savedUri, "Mornye-Python", "FLAC Lossless", "FLAC")
            }
        }

        // Step 3: Automatic Hi-Fi mirror fallback using resolved tidalTrackId or search
        for (base in hifiMirrors) {
            try {
                val idToUse = tidalTrackId ?: findTrackIdOnMirror(base, encodedQuery) ?: continue
                val trackObj = fetchJson("$base/track/?id=$idToUse&quality=LOSSLESS") ?: continue
                val dlUrl = extractStreamUrlFromPayload(trackObj) ?: continue

                val fileName = "${sanitize("$cleanArtist - $cleanTitle")}.flac"
                val savedUri = streamToDisk(context, dlUrl, fileName, "audio/flac")
                return DownloadOutcome(
                    fileName = fileName,
                    savedUri = savedUri,
                    providerLabel = "Mornye Mirror",
                    qualityLabel = "16-bit/44.1kHz FLAC",
                    badge = "FLAC",
                )
            } catch (_: Exception) {
                // Try next mirror
            }
        }

        throw IllegalStateException(
            "Mornye (api.zarz.moe) could not resolve a lossless FLAC for \"$cleanTitle\" right now (rate-limited or unavailable). Tap \"Use YTM\" to download from YouTube Music.",
        )
    }

    private data class ZarzStream(val url: String, val qualityLabel: String)

    private fun resolveTidalIdViaZarz(apiBase: String, videoId: String): String? {
        if (videoId.isBlank() || videoId.startsWith("local_")) return null
        val ytUrl = URLEncoder.encode("https://music.youtube.com/watch?v=$videoId", "UTF-8")
        val obj = fetchJson(
            url = "$apiBase/v1/resolve?url=$ytUrl",
            headers = mapOf(
                "User-Agent" to MORNYE_USER_AGENT,
                "Referer" to "$apiBase/",
                "Accept" to "application/json",
            ),
        ) ?: return null

        val songUrls = obj["songUrls"]?.jsonObject ?: return null
        val tidalEntry = songUrls["Tidal"] ?: songUrls["tidal"] ?: return null
        val tidalUrl = when (tidalEntry) {
            is JsonObject -> tidalEntry["url"]?.jsonPrimitive?.contentOrNull
                ?: tidalEntry["link"]?.jsonPrimitive?.contentOrNull
            else -> tidalEntry.jsonPrimitive.contentOrNull
        } ?: return null

        return Regex("""/track/(\d+)""").find(tidalUrl)?.groupValues?.getOrNull(1)
    }

    private fun fetchFromZarzTid2(apiBase: String, tidalTrackId: String): ZarzStream? {
        val qualities = listOf("LOSSLESS", "HI_RES_LOSSLESS")
        for (quality in qualities) {
            for (attempt in 1..2) {
                try {
                    val payload = buildJsonObject {
                        put("id", tidalTrackId)
                        put("quality", quality)
                    }
                    val req = Request.Builder()
                        .url("$apiBase/v1/dl/tid2")
                        .header("User-Agent", MORNYE_USER_AGENT)
                        .header("Accept", "application/json")
                        .header("Referer", "$apiBase/")
                        .post(payload.toString().toRequestBody(JSON_MEDIA))
                        .build()

                    InnertubeService.httpClient.newCall(req).execute().use { res ->
                        if (!res.isSuccessful) return@use
                        val text = res.body?.string() ?: return@use
                        val root = json.parseToJsonElement(text) as? JsonObject ?: return@use
                        val url = extractStreamUrlFromPayload(root) ?: return@use
                        val data = root["data"]?.jsonObject
                        val bits = data?.get("bitDepth")?.jsonPrimitive?.intOrNull ?: 16
                        val rate = data?.get("sampleRate")?.jsonPrimitive?.intOrNull ?: 44100
                        val khz = if (rate % 1000 == 0) "${rate / 1000}" else String.format("%.1f", rate / 1000.0)
                        return ZarzStream(url = url, qualityLabel = "$bits-bit/${khz}kHz FLAC")
                    }
                } catch (_: Exception) {
                    // Retry or try next quality
                }
            }
        }
        return null
    }

    private fun searchTidalTrackId(encodedQuery: String): String? {
        for (base in hifiMirrors.take(4)) {
            findTrackIdOnMirror(base, encodedQuery)?.let { return it }
        }
        return null
    }

    private fun findTrackIdOnMirror(base: String, encodedQuery: String): String? {
        return try {
            val searchObj = fetchJson("$base/search/?s=$encodedQuery") ?: return null
            val items = searchObj["items"]?.jsonArray
                ?: searchObj["data"]?.jsonObject?.get("items")?.jsonArray
                ?: return null
            items.firstOrNull()?.jsonObject?.get("id")?.jsonPrimitive?.contentOrNull
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Extracts a direct FLAC URL from either `OriginalTrackUrl` / `url`
     * OR a Base64-encoded Tidal BTS JSON `manifest` (`{"urls": ["..."]}`).
     */
    private fun extractStreamUrlFromPayload(obj: JsonObject): String? {
        val data = obj["data"]?.jsonObject
        val direct = obj["OriginalTrackUrl"]?.jsonPrimitive?.contentOrNull
            ?: obj["url"]?.jsonPrimitive?.contentOrNull
            ?: data?.get("OriginalTrackUrl")?.jsonPrimitive?.contentOrNull
            ?: data?.get("url")?.jsonPrimitive?.contentOrNull
        if (!direct.isNullOrBlank()) return direct

        val manifestB64 = data?.get("manifest")?.jsonPrimitive?.contentOrNull
            ?: obj["manifest"]?.jsonPrimitive?.contentOrNull
            ?: return null

        return runCatching {
            val decoded = String(Base64.decode(manifestB64, Base64.DEFAULT), Charsets.UTF_8).trim()
            if (decoded.startsWith("{")) {
                val manifestObj = json.parseToJsonElement(decoded) as? JsonObject
                manifestObj?.get("urls")?.jsonArray?.firstOrNull()?.jsonPrimitive?.contentOrNull
            } else {
                // XML/DASH manifest fallback: grab first direct https audio URL if present
                Regex("""https://[^"<\s]+""").find(decoded)?.value
            }
        }.getOrNull()
    }

    private fun fetchJson(
        url: String,
        headers: Map<String, String> = mapOf("User-Agent" to MORNYE_USER_AGENT),
    ): JsonObject? {
        val reqBuilder = Request.Builder().url(url)
        headers.forEach { (k, v) -> reqBuilder.header(k, v) }
        return try {
            InnertubeService.httpClient.newCall(reqBuilder.build()).execute().use { res ->
                if (!res.isSuccessful) return null
                val text = res.body?.string() ?: return null
                json.parseToJsonElement(text) as? JsonObject
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun streamToDisk(context: Context, url: String, fileName: String, mimeType: String): String {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", MORNYE_USER_AGENT)
            .build()
        return InnertubeService.httpClient.newCall(req).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("Download failed (HTTP ${response.code})")
            }
            val body = response.body ?: throw IllegalStateException("Empty download body")
            body.byteStream().use { input ->
                saveToMusicFolder(context, fileName, mimeType, input)
            }
        }
    }

    private fun saveToMusicFolder(
        context: Context,
        fileName: String,
        mimeType: String,
        input: java.io.InputStream,
    ): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Audio.Media.MIME_TYPE, mimeType)
                put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/ReiMP")
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Could not create MediaStore entry")

            resolver.openOutputStream(uri)?.use { out ->
                input.copyTo(out)
            } ?: throw IllegalStateException("Could not open output stream")

            values.clear()
            values.put(MediaStore.Audio.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            return uri.toString()
        } else {
            @Suppress("DEPRECATION")
            val dir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC),
                "ReiMP",
            )
            if (!dir.exists()) dir.mkdirs()
            val outFile = File(dir, fileName)
            FileOutputStream(outFile).use { out ->
                input.copyTo(out)
            }
            return Uri.fromFile(outFile).toString()
        }
    }

    private fun sanitize(value: String): String =
        value.replace(Regex("[\\\\/:*?\"<>|]"), "").replace(Regex("\\s+"), " ").trim()
            .ifBlank { "ReiMP-Track" }
}
