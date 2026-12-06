package com.reimp.music.data.library

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import com.reimp.music.data.download.MusicDownloader
import com.reimp.music.model.LyricLine
import com.reimp.music.model.LyricsResult
import com.reimp.music.model.Track
import com.reimp.music.model.UserPlaylist
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

@Serializable
data class PersistedLibrary(
    val downloads: List<Track> = emptyList(),
    val favorites: List<Track> = emptyList(),
    val playlists: List<UserPlaylist> = emptyList(),
    val recent: List<Track> = emptyList(),
    val searchHistory: List<String> = emptyList(),
    val mornyeApiUrl: String = MusicDownloader.DEFAULT_MORNYE_API_URL,
)

@Serializable
private data class CachedLyrics(
    val synced: Boolean,
    val source: String,
    val lines: List<CachedLyricLine>,
    val plainText: String? = null,
)

@Serializable
private data class CachedLyricLine(val timeMs: Long, val text: String)

class LibraryRepository(private val context: Context) {
    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = false
        encodeDefaults = true
    }

    private val libraryFile: File
        get() = File(context.filesDir, "reimp_library.json")

    private val lyricsDir: File
        get() = File(context.filesDir, "lyrics_cache").apply { mkdirs() }

    suspend fun load(): PersistedLibrary = withContext(Dispatchers.IO) {
        if (!libraryFile.isFile) return@withContext PersistedLibrary()
        runCatching {
            val loaded = json.decodeFromString<PersistedLibrary>(libraryFile.readText())
            if (loaded.mornyeApiUrl.isBlank()) {
                loaded.copy(mornyeApiUrl = MusicDownloader.DEFAULT_MORNYE_API_URL)
            } else {
                loaded
            }
        }.getOrDefault(PersistedLibrary())
    }

    suspend fun save(library: PersistedLibrary) = withContext(Dispatchers.IO) {
        runCatching {
            val tmp = File(context.filesDir, "reimp_library.json.tmp")
            tmp.writeText(json.encodeToString(library))
            tmp.renameTo(libraryFile)
        }
    }

    suspend fun cacheLyrics(trackId: String, result: LyricsResult) = withContext(Dispatchers.IO) {
        if (result.lines.isEmpty()) return@withContext
        runCatching {
            val cached = CachedLyrics(
                synced = result.synced,
                source = "${result.source} (Offline)",
                lines = result.lines.map { CachedLyricLine(it.timeMs, it.text) },
                plainText = result.plainText,
            )
            File(lyricsDir, "${trackId.replace(Regex("[^A-Za-z0-9_-]"), "_")}.json")
                .writeText(json.encodeToString(cached))
        }
    }

    suspend fun loadCachedLyrics(trackId: String): LyricsResult? = withContext(Dispatchers.IO) {
        val file = File(lyricsDir, "${trackId.replace(Regex("[^A-Za-z0-9_-]"), "_")}.json")
        if (!file.isFile) return@withContext null
        runCatching {
            val cached = json.decodeFromString<CachedLyrics>(file.readText())
            LyricsResult(
                synced = cached.synced,
                source = cached.source,
                lines = cached.lines.map { LyricLine(it.timeMs, it.text) },
                plainText = cached.plainText,
            )
        }.getOrNull()
    }

    /**
     * Scans local audio files from MediaStore (both ReiMP downloads and any music on the phone)
     * and merges them with ReiMP's persisted download metadata so artwork & quality badges stay rich.
     */
    suspend fun scanOfflineTracks(existingDownloads: List<Track>): List<Track> =
        withContext(Dispatchers.IO) {
            val byUri = existingDownloads.filter { !it.localUri.isNullOrBlank() }
                .associateBy { it.localUri!! }
                .toMutableMap()

            val scanned = mutableListOf<Track>()
            val projection = arrayOf(
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.ALBUM,
                MediaStore.Audio.Media.ALBUM_ID,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.MIME_TYPE,
                MediaStore.Audio.Media.DISPLAY_NAME,
            )

            runCatching {
                context.contentResolver.query(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    projection,
                    "${MediaStore.Audio.Media.IS_MUSIC} != 0 OR ${MediaStore.Audio.Media.MIME_TYPE} LIKE 'audio/%'",
                    null,
                    "${MediaStore.Audio.Media.DATE_ADDED} DESC",
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                    val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                    val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                    val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                    val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                    val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                    val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                    val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)

                    while (cursor.moveToNext()) {
                        val mediaId = cursor.getLong(idCol)
                        val contentUri = ContentUris.withAppendedId(
                            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                            mediaId,
                        ).toString()

                        val matched = byUri.remove(contentUri)
                        if (matched != null) {
                            scanned.add(matched)
                            continue
                        }

                        val rawName = cursor.getString(nameCol).orEmpty()
                        val rawTitle = cursor.getString(titleCol).orEmpty()
                            .ifBlank { rawName.substringBeforeLast(".") }
                        val rawArtist = cursor.getString(artistCol).orEmpty()
                            .takeIf { it.isNotBlank() && it != "<unknown>" }
                            ?: rawName.substringBefore(" - ", missingDelimiterValue = "Local Audio")
                        val album = cursor.getString(albumCol)
                            ?.takeIf { it.isNotBlank() && it != "<unknown>" }
                        val albumId = cursor.getLong(albumIdCol)
                        val durationMs = cursor.getLong(durationCol).coerceAtLeast(0L)
                        val durationSec = durationMs / 1000L
                        val mime = cursor.getString(mimeCol).orEmpty()
                        val badge = when {
                            mime.contains("flac", true) || rawName.endsWith(".flac", true) -> "FLAC"
                            mime.contains("mp4", true) || rawName.endsWith(".m4a", true) -> "M4A"
                            mime.contains("opus", true) || rawName.endsWith(".webm", true) -> "OPUS"
                            mime.contains("mpeg", true) || rawName.endsWith(".mp3", true) -> "MP3"
                            else -> "LOCAL"
                        }
                        val artUri = ContentUris.withAppendedId(
                            Uri.parse("content://media/external/audio/albumart"),
                            albumId,
                        ).toString()

                        scanned.add(
                            Track(
                                id = "local_$mediaId",
                                title = rawTitle,
                                artist = rawArtist,
                                album = album,
                                durationSec = durationSec,
                                durationText = formatSec(durationSec),
                                artworkUrl = artUri,
                                artworkThumbUrl = artUri,
                                localUri = contentUri,
                                audioQualityBadge = badge,
                            ),
                        )
                    }
                }
            }

            // Keep any app-tracked downloads whose URI is still accessible
            val remaining = byUri.values.filter { isUriReadable(it.localUri) }
            (scanned + remaining).distinctBy { it.localUri ?: it.id }
        }

    private fun isUriReadable(uriStr: String?): Boolean {
        if (uriStr.isNullOrBlank()) return false
        return runCatching {
            val uri = Uri.parse(uriStr)
            if (uri.scheme == "file") {
                File(uri.path.orEmpty()).exists()
            } else {
                context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
            }
        }.getOrDefault(false)
    }

    fun newPlaylist(name: String, initialTrack: Track? = null): UserPlaylist =
        UserPlaylist(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            tracks = listOfNotNull(initialTrack),
        )

    private fun formatSec(sec: Long): String {
        val m = sec / 60
        val s = sec % 60
        return "$m:${s.toString().padStart(2, '0')}"
    }
}
