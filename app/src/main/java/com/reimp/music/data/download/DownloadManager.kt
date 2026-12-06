package com.reimp.music.data.download

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.reimp.music.data.innertube.InnertubeService
import com.reimp.music.data.lyrics.LyricsRepository
import com.reimp.music.model.DownloadSource
import com.reimp.music.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder

data class DownloadOutcome(
    val fileName: String,
    val providerLabel: String,
    val qualityLabel: String,
)

object MusicDownloader {
    private val json = Json { ignoreUnknownKeys = true }
    private val hifiMirrors = listOf(
        "https://triton.squid.wtf",
        "https://tidal.kinoplus.online",
        "https://hifi.geeked.wtf",
    )

    suspend fun downloadTrack(
        context: Context,
        track: Track,
        source: DownloadSource,
        customMornyeUrl: String = "",
    ): DownloadOutcome = withContext(Dispatchers.IO) {
        when (source) {
            DownloadSource.YOUTUBE_MUSIC -> downloadFromYouTubeMusic(context, track)
            DownloadSource.MORNYE -> downloadFromMornye(context, track, customMornyeUrl)
        }
    }

    private suspend fun downloadFromYouTubeMusic(context: Context, track: Track): DownloadOutcome {
        val stream = InnertubeService.resolveStream(track.id)
        val fileName = "${sanitize("${track.artist} - ${track.title}")}.${stream.ext}"
        val reqBuilder = Request.Builder().url(stream.url)
        stream.headers.forEach { (k, v) -> reqBuilder.header(k, v) }

        InnertubeService.httpClient.newCall(reqBuilder.build()).execute().use { response ->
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
            providerLabel = "YouTube Music",
            qualityLabel = "${stream.bitrate / 1000} kbps ${stream.ext.uppercase()}",
        )
    }

    private fun downloadFromMornye(
        context: Context,
        track: Track,
        customMornyeUrl: String,
    ): DownloadOutcome {
        val cleanTitle = LyricsRepository.cleanMetadata(track.title)
        val cleanArtist = LyricsRepository.cleanMetadata(track.artist.substringBefore(","))
        val query = "$cleanArtist $cleanTitle".trim()
        val encoded = URLEncoder.encode(query, "UTF-8")

        // 1. Optional custom Mornye-Python server URL
        val customBase = customMornyeUrl.trim().trimEnd('/')
        if (customBase.isNotEmpty()) {
            val res = fetchJson("$customBase/api/v1/search?q=$encoded")
            val first = res?.get("tracks")?.jsonArray?.firstOrNull()?.jsonObject
            val dlUrl = first?.get("download_url")?.jsonPrimitive?.contentOrNull
            if (!dlUrl.isNullOrBlank()) {
                val fileName = "${sanitize("$cleanArtist - $cleanTitle")}.flac"
                streamToDisk(context, dlUrl, fileName, "audio/flac")
                return DownloadOutcome(fileName, "Mornye-Python", "FLAC Lossless")
            }
        }

        // 2. Public Hi-Fi lossless mirrors (Tidal-backed, Mornye extension style)
        for (base in hifiMirrors) {
            try {
                val searchObj = fetchJson("$base/search/?s=$encoded") ?: continue
                val items = searchObj["items"]?.jsonArray
                    ?: searchObj["data"]?.jsonObject?.get("items")?.jsonArray
                    ?: continue
                val best = items.firstOrNull()?.jsonObject ?: continue
                val trackId = best["id"]?.jsonPrimitive?.contentOrNull ?: continue
                val quality = best["audioQuality"]?.jsonPrimitive?.contentOrNull ?: "LOSSLESS"

                val trackObj = fetchJson("$base/track/?id=$trackId&quality=LOSSLESS") ?: continue
                val dlUrl = trackObj["OriginalTrackUrl"]?.jsonPrimitive?.contentOrNull
                    ?: trackObj["url"]?.jsonPrimitive?.contentOrNull
                    ?: trackObj["data"]?.jsonObject?.get("OriginalTrackUrl")?.jsonPrimitive?.contentOrNull
                    ?: trackObj["data"]?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull
                    ?: continue

                val fileName = "${sanitize("$cleanArtist - $cleanTitle")}.flac"
                streamToDisk(context, dlUrl, fileName, "audio/flac")
                val qLabel = if (quality == "HI_RES_LOSSLESS") "24-bit Hi-Res FLAC" else "16-bit/44.1kHz FLAC"
                return DownloadOutcome(fileName, "Mornye", qLabel)
            } catch (_: Exception) {
                // Try next mirror
            }
        }

        throw IllegalStateException(
            "Mornye lossless mirrors are unavailable or rate-limited for this track. Switch the download dropdown to YouTube Music or set a Mornye-Python URL.",
        )
    }

    private fun fetchJson(url: String): JsonObject? {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "ReiMP/0.1.0")
            .build()
        return InnertubeService.httpClient.newCall(req).execute().use { res ->
            if (!res.isSuccessful) return null
            val text = res.body?.string() ?: return null
            json.parseToJsonElement(text) as? JsonObject
        }
    }

    private fun streamToDisk(context: Context, url: String, fileName: String, mimeType: String) {
        val req = Request.Builder().url(url).build()
        InnertubeService.httpClient.newCall(req).execute().use { response ->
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
    ) {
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
        }
    }

    private fun sanitize(value: String): String =
        value.replace(Regex("[\\\\/:*?\"<>|]"), "").replace(Regex("\\s+"), " ").trim()
            .ifBlank { "ReiMP-Track" }
}
