package com.reimp.music.data.lyrics

import com.reimp.music.data.innertube.InnertubeService
import com.reimp.music.model.LyricLine
import com.reimp.music.model.LyricWord
import com.reimp.music.model.LyricsResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import kotlin.math.abs

/**
 * Fetches synced lyrics from LRCLIB (exact match + fuzzy duration-matched search)
 * with fallback to YouTube Music's built-in lyrics tab (modeled after BitChord's LrcLib.kt).
 */
object LyricsRepository {
    private const val LRCLIB_BASE = "https://lrclib.net/api"
    private const val AGENT = "ReiMP/0.1.0 (https://github.com/reimp)"

    private val json = Json { ignoreUnknownKeys = true }
    private val stampRegex = Regex("""\[(\d{1,2}):(\d{2})[.:](\d{2,3})]""")
    private val wordStampRegex = Regex("""<(\d{1,3}):(\d{2})[.:](\d{2,3})>""")
    private val noiseRegex = Regex(
        """\((?:from|feat\.?|ft\.?|official|lyrical|video|audio|remix|live|visualizer)[^)]*\)|\[[^]]*]|""" +
            """\b(?:official (?:video|audio|music video)|lyrical|full song|4k video|hd)\b""",
        RegexOption.IGNORE_CASE,
    )

    fun cleanMetadata(value: String): String =
        value
            .replace(noiseRegex, " ")
            .substringBefore(" | ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .ifBlank { value.trim() }

    suspend fun getLyrics(
        videoId: String,
        title: String,
        artist: String,
        durationSec: Long,
    ): LyricsResult = withContext(Dispatchers.IO) {
        val cleanTitle = cleanMetadata(title)
        val cleanArtist = cleanMetadata(artist.substringBefore(","))

        // 1. Exact LRCLIB match
        val exactUrl = "$LRCLIB_BASE/get".toHttpUrl().newBuilder()
            .addQueryParameter("track_name", cleanTitle)
            .addQueryParameter("artist_name", cleanArtist)
            .apply { if (durationSec > 0) addQueryParameter("duration", durationSec.toString()) }
            .build()

        val exactObj = getJson(exactUrl.toString()) as? JsonObject
        val exactSynced = exactObj?.get("syncedLyrics")?.jsonPrimitive?.contentOrNull
        if (!exactSynced.isNullOrBlank()) {
            val parsed = parseLrc(exactSynced)
            if (parsed.isNotEmpty()) {
                return@withContext LyricsResult(synced = true, source = "LRCLIB", lines = parsed)
            }
        }

        // 2. Fuzzy LRCLIB search
        val searchUrl = "$LRCLIB_BASE/search".toHttpUrl().newBuilder()
            .addQueryParameter("track_name", cleanTitle)
            .addQueryParameter("artist_name", cleanArtist)
            .build()

        val hits = getJson(searchUrl.toString()) as? JsonArray
        if (hits != null && hits.isNotEmpty()) {
            val bestSynced = hits.mapNotNull { it as? JsonObject }
                .filter { !it["syncedLyrics"]?.jsonPrimitive?.contentOrNull.isNullOrBlank() }
                .minByOrNull {
                    val d = it["duration"]?.jsonPrimitive?.doubleOrNull ?: 0.0
                    abs(d - durationSec.toDouble())
                }
                ?.get("syncedLyrics")?.jsonPrimitive?.contentOrNull

            if (!bestSynced.isNullOrBlank()) {
                val parsed = parseLrc(bestSynced)
                if (parsed.isNotEmpty()) {
                    return@withContext LyricsResult(synced = true, source = "LRCLIB", lines = parsed)
                }
            }

            val plain = hits.mapNotNull { it as? JsonObject }
                .firstNotNullOfOrNull { it["plainLyrics"]?.jsonPrimitive?.contentOrNull?.takeIf { p -> p.isNotBlank() } }
            if (plain != null) {
                return@withContext LyricsResult(
                    synced = false,
                    source = "LRCLIB",
                    lines = plain.lines().map { LyricLine(0L, it) },
                    plainText = plain,
                )
            }
        }

        // 3. YouTube Music lyrics fallback
        val ytLyrics = InnertubeService.getYouTubeMusicLyrics(videoId)
        if (!ytLyrics.isNullOrBlank()) {
            return@withContext LyricsResult(
                synced = false,
                source = "YouTube Music",
                lines = ytLyrics.lines().map { LyricLine(0L, it) },
                plainText = ytLyrics,
            )
        }

        LyricsResult(synced = false, source = "None", lines = emptyList())
    }

    private fun getJson(url: String): kotlinx.serialization.json.JsonElement? {
        return try {
            val req = Request.Builder().url(url).header("User-Agent", AGENT).build()
            InnertubeService.httpClient.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return null
                val body = res.body?.string() ?: return null
                json.parseToJsonElement(body)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun toMs(min: String, sec: String, frac: String): Long {
        val m = min.toLongOrNull() ?: 0L
        val s = sec.toLongOrNull() ?: 0L
        val f = when (frac.length) {
            2 -> (frac.toLongOrNull() ?: 0L) * 10L
            3 -> frac.toLongOrNull() ?: 0L
            else -> 0L
        }
        return m * 60_000L + s * 1_000L + f
    }

    fun parseLrc(lrc: String): List<LyricLine> {
        val result = mutableListOf<LyricLine>()
        for (rawLine in lrc.lineSequence()) {
            val stamps = stampRegex.findAll(rawLine).toList()
            if (stamps.isEmpty()) continue
            val body = rawLine.substring(stamps.last().range.last + 1).removePrefix("<R>")
            val cleanText = body.replace(wordStampRegex, "").trim()

            val wordMarks = wordStampRegex.findAll(body).toList()
            val words = if (wordMarks.isNotEmpty()) {
                wordMarks.mapIndexedNotNull { idx, match ->
                    val startMs = toMs(match.groupValues[1], match.groupValues[2], match.groupValues[3])
                    val next = wordMarks.getOrNull(idx + 1)
                    val endMs = if (next != null) {
                        toMs(next.groupValues[1], next.groupValues[2], next.groupValues[3])
                    } else {
                        startMs + 450L
                    }
                    val text = body.substring(match.range.last + 1, next?.range?.first ?: body.length)
                    if (text.isBlank()) null else LyricWord(startMs, endMs, text)
                }
            } else {
                emptyList()
            }

            for (stamp in stamps) {
                result.add(
                    LyricLine(
                        timeMs = toMs(stamp.groupValues[1], stamp.groupValues[2], stamp.groupValues[3]),
                        text = cleanText,
                        words = words,
                    ),
                )
            }
        }
        return result.sortedBy { it.timeMs }
    }
}
