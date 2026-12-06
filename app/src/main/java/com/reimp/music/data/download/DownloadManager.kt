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
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipInputStream
import kotlin.math.abs

data class DownloadOutcome(
    val fileName: String,
    val savedUri: String,
    val providerLabel: String,
    val qualityLabel: String,
    val badge: String,
)

/**
 * Downloads tracks from either:
 * 1. YouTube Music (direct audio stream via StreamResolver)
 * 2. Mornye (`https://api.zarz.moe/v2`) using the official Mornye v2 protocol:
 *    - Cross-platform resolution via `POST https://api.zarz.moe/v1/resolve` + Deezer ISRC lookup
 *    - Signed session (`ZARZ-HMAC-V1`) with one-time user verification via visible WebView when required
 *    - Single-use `/v2/tickets` -> `/v2/dl/qbz` (Qobuz direct FLAC) & `/v2/dl/tid` (Tidal lossless FLAC)
 */
object MusicDownloader {
    const val DEFAULT_MORNYE_API_URL = "https://api.zarz.moe"
    private const val REGISTRY_URL =
        "https://raw.githubusercontent.com/mornyeapp/Mornye-Extension/main/registry.json"
    private const val MORNYE_USER_AGENT = "SpotiFLAC-Mobile/4.6.0"
    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

    private const val DEFAULT_QOBUZ_APP_ID = "712109809"
    private const val DEFAULT_TIDAL_TOKEN = "CzET4vdadNUFQ5JU"
    private const val DEFAULT_QOBUZ_VERSION = "qobuz-web@1.2.21"
    private const val DEFAULT_TIDAL_VERSION = "tidal-web@1.2.5"

    private data class ExtensionConf(
        val qobuzVersion: String = DEFAULT_QOBUZ_VERSION,
        val tidalVersion: String = DEFAULT_TIDAL_VERSION,
        val qobuzAppId: String = DEFAULT_QOBUZ_APP_ID,
        val tidalToken: String = DEFAULT_TIDAL_TOKEN,
    )

    @Volatile
    private var cachedConf: ExtensionConf? = null
    private val sessions = ConcurrentHashMap<String, ZarzSession>()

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
            qualityLabel = "${stream.bitrate / 1000} kbps ${stream.ext.uppercase(Locale.US)}",
            badge = stream.ext.uppercase(Locale.US),
        )
    }

    private fun downloadFromMornye(
        context: Context,
        track: Track,
        mornyeApiUrl: String,
    ): DownloadOutcome {
        val rawBase = mornyeApiUrl.trim().trimEnd('/').ifBlank { DEFAULT_MORNYE_API_URL }
        val v2Base = if (rawBase.endsWith("/v2")) rawBase else "$rawBase/v2"
        val v1Root = rawBase.removeSuffix("/v2")

        val cleanTitle = LyricsRepository.cleanMetadata(track.title)
        val cleanArtist = LyricsRepository.cleanMetadata(track.artist.substringBefore(","))

        // Optional custom self-hosted Mornye-Python server
        if (!rawBase.contains("api.zarz.moe", ignoreCase = true)) {
            val encodedQ = URLEncoder.encode("$cleanArtist $cleanTitle", "UTF-8")
            val json = getJson("$rawBase/api/v1/search?q=$encodedQ")
            val first = json?.optJSONArray("tracks")?.optJSONObject(0)
            val dlUrl = first?.optString("download_url").orEmpty()
            if (dlUrl.startsWith("http")) {
                val fileName = "${sanitize("$cleanArtist - $cleanTitle")}.flac"
                val savedUri = streamToDisk(context, dlUrl, fileName, "audio/flac")
                return DownloadOutcome(fileName, savedUri, "Mornye-Python", "Lossless FLAC", "FLAC")
            }
        }

        val conf = loadExtensionConf()
        val resolved = resolveViaZarzPost(v1Root, track.id)
        val isrc = resolved.isrc.ifBlank { findDeezerIsrc(cleanArtist, cleanTitle).orEmpty() }
        val errors = mutableListOf<String>()

        // 1. Primary: Qobuz via Mornye v2 (/v2/dl/qbz returns a direct plain .flac URL!)
        val qobuzTrackId = resolved.qobuzId ?: findQobuzTrackId(
            appId = conf.qobuzAppId,
            isrc = isrc,
            artist = cleanArtist,
            title = cleanTitle,
            durationSec = track.durationSec.toInt(),
        )
        if (!qobuzTrackId.isNullOrBlank()) {
            try {
                val session = getSession(context, v2Base, conf.qobuzVersion)
                val flacUrl = withZarzSession(session) {
                    val trackUrl = "https://open.qobuz.com/track/$qobuzTrackId"
                    val ticket = session.mintTicket("qbz", trackUrl)
                    val res = session.post(
                        path = "/dl/qbz",
                        body = JSONObject()
                            .put("quality", "cd")
                            .put("upload_to_r2", false)
                            .put("id", qobuzTrackId)
                            .put("type", "track")
                            .put("url", trackUrl),
                        extraHeaders = mapOf("X-Zarz-Ticket" to ticket),
                    )
                    if (!res.ok) throw IllegalStateException("Qobuz HTTP ${res.code}")
                    val j = res.json()
                    val data = j.optJSONObject("data") ?: JSONObject()
                    listOf(j, data)
                        .flatMap { o -> listOf("download_url", "url", "link").map { o.optString(it) } }
                        .firstOrNull { it.startsWith("http") }
                        ?: throw IllegalStateException("No Qobuz FLAC link returned")
                }
                if (!flacUrl.isNullOrBlank()) {
                    val fileName = "${sanitize("$cleanArtist - $cleanTitle")}.flac"
                    val savedUri = streamToDisk(context, flacUrl, fileName, "audio/flac")
                    return DownloadOutcome(
                        fileName = fileName,
                        savedUri = savedUri,
                        providerLabel = "Mornye Qobuz",
                        qualityLabel = "16-bit/44.1kHz FLAC",
                        badge = "FLAC",
                    )
                }
            } catch (e: Exception) {
                errors.add("Qobuz: ${e.message}")
            }
        }

        // 2. Secondary: Tidal via Mornye v2 (/v2/dl/tid)
        val tidalTrackId = resolved.tidalId ?: if (isrc.isNotBlank()) {
            findTidalTrackIdByIsrc(conf.tidalToken, isrc, track.durationSec.toInt())
        } else {
            null
        }
        if (!tidalTrackId.isNullOrBlank()) {
            try {
                val session = getSession(context, v2Base, conf.tidalVersion)
                val flacUrl = withZarzSession(session) {
                    val ticket = session.mintTicket("tid", tidalTrackId)
                    val res = session.post(
                        path = "/dl/tid",
                        body = JSONObject()
                            .put("id", tidalTrackId)
                            .put("quality", "LOSSLESS"),
                        extraHeaders = mapOf("X-Zarz-Ticket" to ticket),
                    )
                    if (!res.ok) throw IllegalStateException("Tidal HTTP ${res.code}")
                    val j = res.json()
                    val data = j.optJSONObject("data") ?: JSONObject()
                    val b64 = data.optString("manifest").ifBlank { j.optString("manifest") }
                    if (b64.isNotBlank()) {
                        val decoded = String(Base64.decode(b64, Base64.DEFAULT), Charsets.UTF_8).trim()
                        if (decoded.startsWith("{")) {
                            JSONObject(decoded).optJSONArray("urls")?.optString(0)
                        } else {
                            null
                        }
                    } else {
                        data.optString("OriginalTrackUrl").ifBlank { data.optString("url") }.takeIf { it.startsWith("http") }
                    } ?: throw IllegalStateException("Tidal returned segmented/unsupported manifest")
                }
                if (!flacUrl.isNullOrBlank()) {
                    val fileName = "${sanitize("$cleanArtist - $cleanTitle")}.flac"
                    val savedUri = streamToDisk(context, flacUrl, fileName, "audio/flac")
                    return DownloadOutcome(
                        fileName = fileName,
                        savedUri = savedUri,
                        providerLabel = "Mornye Tidal",
                        qualityLabel = "Lossless FLAC",
                        badge = "FLAC",
                    )
                }
            } catch (e: Exception) {
                errors.add("Tidal: ${e.message}")
            }
        }

        val detail = errors.joinToString("; ").ifBlank { "Track not matched on Qobuz/Tidal or verification dismissed" }
        throw IllegalStateException("Mornye (api.zarz.moe): $detail. Tap \"Use YTM\" for YouTube Music.")
    }

    private fun getSession(context: Context, v2Base: String, appVersion: String): ZarzSession =
        sessions.getOrPut("$v2Base|$appVersion") {
            ZarzSession(
                context = context,
                config = ZarzSession.Config(baseUrl = v2Base, appVersion = appVersion),
            )
        }

    private fun <T> withZarzSession(session: ZarzSession, block: () -> T): T? {
        repeat(2) {
            if (!session.ensure { challengeUrl -> ZarzVerifier.requestGrant(challengeUrl) }) {
                throw IllegalStateException("Verification cancelled or unavailable")
            }
            try {
                return block()
            } catch (_: ZarzSession.VerifyRequired) {
                // Retry once after refreshing verification
            }
        }
        return null
    }

    private data class ResolvedLinks(
        val isrc: String = "",
        val qobuzId: String? = null,
        val tidalId: String? = null,
    )

    /**
     * Uses Mornye's official POST /v1/resolve endpoint (not GET!) to map a YouTube Music URL
     * to its Qobuz / Tidal track IDs and ISRC.
     */
    private fun resolveViaZarzPost(v1Root: String, videoId: String): ResolvedLinks {
        if (videoId.isBlank() || videoId.startsWith("local_")) return ResolvedLinks()
        return runCatching {
            val body = JSONObject().put("url", "https://music.youtube.com/watch?v=$videoId")
            val req = Request.Builder()
                .url("$v1Root/v1/resolve")
                .header("User-Agent", MORNYE_USER_AGENT)
                .header("Accept", "application/json")
                .header("Referer", "$v1Root/")
                .post(body.toString().toRequestBody(JSON_MEDIA))
                .build()

            InnertubeService.httpClient.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@use ResolvedLinks()
                val j = JSONObject(res.body?.string().orEmpty())
                val isrc = j.optString("isrc")
                val songUrls = j.optJSONObject("songUrls") ?: JSONObject()

                fun urlFor(vararg keys: String): String {
                    for (k in keys) {
                        val v = songUrls.opt(k) ?: continue
                        val s = if (v is JSONObject) v.optString("url").ifBlank { v.optString("link") } else v.toString()
                        if (s.startsWith("http")) return s
                    }
                    return ""
                }

                val qUrl = urlFor("Qobuz", "qobuz")
                val tUrl = urlFor("Tidal", "tidal")
                val qId = Regex("""/track/(\d+)""").find(qUrl)?.groupValues?.getOrNull(1)
                val tId = Regex("""/track/(\d+)""").find(tUrl)?.groupValues?.getOrNull(1)
                ResolvedLinks(isrc = isrc, qobuzId = qId, tidalId = tId)
            }
        }.getOrDefault(ResolvedLinks())
    }

    private fun findDeezerIsrc(artist: String, title: String): String? {
        return runCatching {
            val q = URLEncoder.encode("$artist $title", "UTF-8")
            val search = getJson("https://api.deezer.com/search?q=$q&limit=3") ?: return null
            val firstId = search.optJSONArray("data")?.optJSONObject(0)?.optLong("id") ?: return null
            val detail = getJson("https://api.deezer.com/track/$firstId") ?: return null
            detail.optString("isrc").takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    private fun findQobuzTrackId(
        appId: String,
        isrc: String,
        artist: String,
        title: String,
        durationSec: Int,
    ): String? {
        fun search(q: String): List<JSONObject> {
            val enc = URLEncoder.encode(q, "UTF-8")
            val j = getJson("https://www.qobuz.com/api.json/0.2/track/search?query=$enc&limit=10&app_id=$appId")
                ?: return emptyList()
            val arr = j.optJSONObject("tracks")?.optJSONArray("items") ?: return emptyList()
            return (0 until arr.length()).map { arr.getJSONObject(it) }
                .filter { it.optBoolean("streamable", true) }
        }

        if (isrc.isNotBlank()) {
            search(isrc).firstOrNull { it.optString("isrc").equals(isrc, true) }
                ?.optString("id")?.takeIf { it.isNotBlank() }?.let { return it }
        }

        fun norm(s: String) = s.lowercase(Locale.US).filter { it.isLetterOrDigit() }
        val wantTitle = norm(title.substringBefore(" ("))
        val wantArtist = norm(artist)

        val candidates = search("$artist $title")
        val best = candidates.firstOrNull { item ->
            val dur = item.optInt("duration", 0)
            val durOk = durationSec <= 0 || dur <= 0 || abs(dur - durationSec) <= 8
            durOk && norm(item.optString("title")).contains(wantTitle) &&
                norm(item.optJSONObject("performer")?.optString("name").orEmpty()).contains(wantArtist)
        } ?: candidates.firstOrNull { item ->
            norm(item.optString("title")).contains(wantTitle)
        } ?: candidates.firstOrNull()

        return best?.optString("id")?.takeIf { it.isNotBlank() }
    }

    private fun findTidalTrackIdByIsrc(token: String, isrc: String, durationSec: Int): String? {
        return runCatching {
            val enc = URLEncoder.encode(isrc, "UTF-8")
            val j = getJson(
                url = "https://tidal.com/v1/tracks?isrc=$enc&countryCode=US",
                headers = mapOf("x-tidal-token" to token),
            ) ?: return null
            val arr = j.optJSONArray("items") ?: return null
            val tracks = (0 until arr.length()).map { arr.getJSONObject(it) }
                .filter { it.optBoolean("streamReady", true) }
            val pick = tracks.firstOrNull {
                val dur = it.optInt("duration", 0)
                durationSec <= 0 || dur <= 0 || abs(dur - durationSec) <= 6
            } ?: tracks.firstOrNull()
            pick?.optString("id")?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    /**
     * Reads latest Mornye extension versions from the official registry so signed sessions
     * stay up-to-date automatically, with safe defaults if GitHub is unreachable.
     */
    private fun loadExtensionConf(): ExtensionConf {
        cachedConf?.let { return it }
        val fetched = runCatching {
            val reg = getJson(REGISTRY_URL) ?: return@runCatching ExtensionConf()
            val exts = reg.optJSONArray("extensions") ?: return@runCatching ExtensionConf()

            fun manifestAppVersion(id: String, fallback: String): String {
                val entry = (0 until exts.length()).map { exts.getJSONObject(it) }
                    .firstOrNull { it.optString("id") == id } ?: return fallback
                val dlUrl = entry.optString("download_url").ifBlank { return fallback }
                val bytes = getBytes(dlUrl) ?: return fallback
                ZipInputStream(bytes.inputStream()).use { zip ->
                    var entry = zip.nextEntry
                    while (entry != null) {
                        if (entry.name == "manifest.json") {
                            val m = JSONObject(zip.readBytes().decodeToString())
                            val v = m.optJSONObject("signedSession")?.optString("appVersion").orEmpty()
                            if (v.isNotBlank()) return v
                        }
                        entry = zip.nextEntry
                    }
                }
                return fallback
            }

            ExtensionConf(
                qobuzVersion = manifestAppVersion("qobuz-web", DEFAULT_QOBUZ_VERSION),
                tidalVersion = manifestAppVersion("tidal-web", DEFAULT_TIDAL_VERSION),
            )
        }.getOrDefault(ExtensionConf())
        cachedConf = fetched
        return fetched
    }

    private fun getJson(url: String, headers: Map<String, String> = emptyMap()): JSONObject? {
        val bytes = getBytes(url, headers) ?: return null
        return runCatching { JSONObject(bytes.decodeToString()) }.getOrNull()
    }

    private fun getBytes(url: String, headers: Map<String, String> = emptyMap()): ByteArray? {
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", MORNYE_USER_AGENT)
        headers.forEach { (k, v) -> builder.header(k, v) }
        return runCatching {
            InnertubeService.httpClient.newCall(builder.build()).execute().use { res ->
                if (!res.isSuccessful) null else res.body?.bytes()
            }
        }.getOrNull()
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
        input: InputStream,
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
