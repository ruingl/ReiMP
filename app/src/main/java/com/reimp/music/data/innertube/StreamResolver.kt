package com.reimp.music.data.innertube

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.StreamInfo
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Reliable YouTube Music audio stream resolver modeled on BitChord's StreamResolver:
 * 1. NewPipeExtractor (handles cipher / n-parameter / client rotation automatically)
 *    with BitChord's fast /youtubei/v1/next short-circuit so extraction takes ~400ms.
 * 2. Direct InnerTube /player fallback (ANDROID_VR, IOS, ANDROID_MUSIC).
 * 3. In-memory TTL cache so repeated plays/seeks start instantly.
 */
object StreamResolver {
    private const val NEXT_ENDPOINT = "/youtubei/v1/next"
    private const val EMPTY_NEXT_RESPONSE =
        """{"responseContext":{},"contents":{},"currentVideoEndpoint":{},"trackingParams":""}"""
    private const val CACHE_TTL_MS = 15 * 60 * 1000L

    private data class CachedStream(val stream: ResolvedStream, val expiresAtMs: Long)

    private val cache = ConcurrentHashMap<String, CachedStream>()

    @Volatile
    private var initialized = false

    private val extractorClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private class OkHttpNewPipeDownloader : Downloader() {
        override fun execute(request: Request): Response {
            // Short-circuit /next exactly like BitChord to prevent 10s+ hangs
            if (NEXT_ENDPOINT in request.url()) {
                return Response(200, "OK", emptyMap(), EMPTY_NEXT_RESPONSE, request.url())
            }

            val builder = okhttp3.Request.Builder()
                .method(request.httpMethod(), request.dataToSend()?.toRequestBody())
                .url(request.url())

            var hasUserAgent = false
            request.headers().forEach { (name, values) ->
                if (name.equals("User-Agent", ignoreCase = true) && values.isNotEmpty()) {
                    hasUserAgent = true
                }
                if (values.size > 1) {
                    builder.removeHeader(name)
                    values.forEach { builder.addHeader(name, it) }
                } else if (values.size == 1) {
                    builder.header(name, values[0])
                }
            }
            if (!hasUserAgent) {
                builder.header(
                    "User-Agent",
                    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
                        "(KHTML, like Gecko) Chrome/141.0.0.0 Safari/537.36",
                )
            }

            extractorClient.newCall(builder.build()).execute().use { res ->
                val body = res.body?.string() ?: ""
                return Response(
                    res.code,
                    res.message,
                    res.headers.toMultimap(),
                    body,
                    res.request.url.toString(),
                )
            }
        }
    }

    private fun ensureInit() {
        if (!initialized) {
            synchronized(this) {
                if (!initialized) {
                    NewPipe.init(OkHttpNewPipeDownloader())
                    initialized = true
                }
            }
        }
    }

    fun invalidate(videoId: String) {
        cache.remove(videoId)
    }

    suspend fun resolve(videoId: String, forceRefresh: Boolean = false): ResolvedStream =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            if (!forceRefresh) {
                cache[videoId]?.takeIf { it.expiresAtMs > now }?.let { return@withContext it.stream }
            }

            val errors = mutableListOf<String>()

            // 1. Primary: NewPipeExtractor (handles JS player n-param & signature deciphering)
            runCatching { extractViaNewPipe(videoId) }
                .onSuccess { resolved ->
                    cache[videoId] = CachedStream(resolved, now + CACHE_TTL_MS)
                    return@withContext resolved
                }
                .onFailure { errors.add("NewPipe: ${it.message}") }

            // 2. Fallback: Direct InnerTube /player clients
            runCatching { InnertubeService.resolveStreamDirect(videoId) }
                .onSuccess { resolved ->
                    cache[videoId] = CachedStream(resolved, now + CACHE_TTL_MS)
                    return@withContext resolved
                }
                .onFailure { errors.add("InnerTube: ${it.message}") }

            throw IllegalStateException("Could not start stream (${errors.joinToString(" | ")})")
        }

    private fun extractViaNewPipe(videoId: String): ResolvedStream {
        ensureInit()
        val watchUrl = "https://www.youtube.com/watch?v=$videoId"
        val info = StreamInfo.getInfo(ServiceList.YouTube, watchUrl)

        val candidates = info.audioStreams
            .filter {
                !it.content.isNullOrBlank() &&
                    it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP
            }
            .sortedWith(
                compareByDescending<org.schabi.newpipe.extractor.stream.AudioStream> {
                    it.format?.mimeType?.contains("mp4", ignoreCase = true) == true
                }.thenByDescending { it.averageBitrate },
            )

        val best = candidates.firstOrNull()
            ?: info.audioStreams.firstOrNull { !it.content.isNullOrBlank() }
            ?: throw IllegalStateException("No audio streams returned")

        val streamUrl = best.content ?: throw IllegalStateException("Empty stream URL")
        val mime = best.format?.mimeType ?: "audio/mp4"
        val ext = when {
            mime.contains("webm", ignoreCase = true) -> "webm"
            mime.contains("mp4", ignoreCase = true) || mime.contains("m4a", ignoreCase = true) -> "m4a"
            else -> best.format?.suffix ?: "m4a"
        }
        val bitrate = if (best.averageBitrate > 0) best.averageBitrate * 1000 else 128_000
        val matchedClient = PlayerClient.forStreamUrl(streamUrl)

        return ResolvedStream(
            url = streamUrl,
            mimeType = mime,
            ext = ext,
            bitrate = bitrate,
            headers = matchedClient.mediaHeaders(),
        )
    }
}
