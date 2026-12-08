package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.example.data.network.LrcLibResponse
import com.example.data.network.MusicApiClient
import com.example.domain.lyrics.LrcParser
import com.example.domain.model.LyricsDocument
import com.example.domain.model.SyncStatus
import com.example.domain.model.TrackItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.max

class MusicRepository {

    private val lrcLib = MusicApiClient.lrcLibApi
    private val itunes = MusicApiClient.itunesApi
    private val deezer = MusicApiClient.deezerApi

    private val lyricsCache = ConcurrentHashMap<String, LyricsDocument>()
    private val bitmapCache = ConcurrentHashMap<String, Bitmap>()

    private val imageHttpClient by lazy { OkHttpClient() }

    suspend fun searchMusic(query: String): Result<List<TrackItem>> = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty()) return@withContext Result.success(emptyList())

        try {
            coroutineScope {
                val itunesDeferred = async {
                    runCatching { itunes.searchTracks(cleanQuery) }.getOrNull()
                }
                val deezerDeferred = async {
                    runCatching { deezer.searchTracks(cleanQuery) }.getOrNull()
                }
                val lrcDeferred = async {
                    runCatching { lrcLib.searchLyrics(cleanQuery) }.getOrDefault(emptyList())
                }

                val itunesTracks = itunesDeferred.await()?.results.orEmpty()
                val deezerTracks = deezerDeferred.await()?.data.orEmpty()
                val lrcResults = lrcDeferred.await()

                val syncedKeys = lrcResults
                    .filter { !it.syncedLyrics.isNullOrBlank() }
                    .map { normalizeKey(it.trackName, it.artistName) }
                    .toSet()

                val merged = mutableListOf<TrackItem>()
                val seenKeys = mutableSetOf<String>()

                itunesTracks.forEach { dto ->
                    val title = dto.trackName?.trim().orEmpty()
                    val artist = dto.artistName?.trim().orEmpty()
                    if (title.isEmpty() || artist.isEmpty()) return@forEach

                    val key = normalizeKey(title, artist)
                    if (seenKeys.add(key)) {
                        val artUrl = dto.artworkUrl100
                            ?.replace("100x100bb", "600x600bb")
                            ?.replace("100x100", "600x600")
                        merged.add(
                            TrackItem(
                                id = "itunes_${dto.trackId ?: key.hashCode()}",
                                title = title,
                                artist = artist,
                                album = dto.collectionName ?: "",
                                durationMs = dto.trackTimeMillis ?: 180_000L,
                                artworkUrl = artUrl,
                                previewUrl = dto.previewUrl,
                                sourceApi = "iTunes + LRCLIB",
                                hasSyncedLyrics = syncedKeys.contains(key)
                            )
                        )
                    }
                }

                deezerTracks.forEach { dto ->
                    val title = dto.title?.trim().orEmpty()
                    val artist = dto.artist?.name?.trim().orEmpty()
                    if (title.isEmpty() || artist.isEmpty()) return@forEach

                    val key = normalizeKey(title, artist)
                    if (seenKeys.add(key)) {
                        merged.add(
                            TrackItem(
                                id = "deezer_${dto.id ?: key.hashCode()}",
                                title = title,
                                artist = artist,
                                album = dto.album?.title ?: "",
                                durationMs = (dto.duration ?: 180L) * 1000L,
                                artworkUrl = dto.album?.coverBig ?: dto.album?.coverMedium,
                                previewUrl = dto.preview,
                                sourceApi = "Deezer + LRCLIB",
                                hasSyncedLyrics = syncedKeys.contains(key)
                            )
                        )
                    }
                }

                // Also add synced LRCLIB-only hits if neither catalog returned them
                lrcResults.filter { !it.syncedLyrics.isNullOrBlank() }.take(8).forEach { lrc ->
                    val title = lrc.trackName?.trim().orEmpty()
                    val artist = lrc.artistName?.trim().orEmpty()
                    if (title.isEmpty() || artist.isEmpty()) return@forEach
                    val key = normalizeKey(title, artist)
                    if (seenKeys.add(key)) {
                        merged.add(
                            TrackItem(
                                id = "lrclib_${lrc.id ?: key.hashCode()}",
                                title = title,
                                artist = artist,
                                album = lrc.albumName ?: "",
                                durationMs = ((lrc.duration ?: 180.0) * 1000.0).toLong(),
                                artworkUrl = null,
                                previewUrl = null,
                                sourceApi = "LRCLIB API",
                                hasSyncedLyrics = true
                            )
                        )
                    }
                }

                // Cache any synced lyrics we already received from search
                lrcResults.forEach { lrc ->
                    val key = normalizeKey(lrc.trackName, lrc.artistName)
                    if (!lrc.syncedLyrics.isNullOrBlank() && !lyricsCache.containsKey(key)) {
                        val doc = LrcParser.parse(
                            syncedLrc = lrc.syncedLyrics,
                            plainLyrics = lrc.plainLyrics,
                            trackDurationMs = ((lrc.duration ?: 180.0) * 1000.0).toLong(),
                            sourceName = "LRCLIB API",
                            isInstrumental = lrc.instrumental == true
                        )
                        if (doc.lines.isNotEmpty()) {
                            lyricsCache[key] = doc
                        }
                    }
                }

                val sorted = merged.sortedByDescending { it.hasSyncedLyrics }
                Result.success(sorted)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchLyricsForTrack(track: TrackItem): LyricsDocument = withContext(Dispatchers.IO) {
        val cacheKey = normalizeKey(track.title, track.artist)
        lyricsCache[cacheKey]?.let { cached ->
            if (cached.status == SyncStatus.SYNCED_WORD_LEVEL || cached.status == SyncStatus.SYNCED_LINE_LEVEL) {
                return@withContext cached
            }
        }

        val durationSec = (track.durationMs / 1000L).toInt().takeIf { it in 20..1200 }

        // 1. Exact get endpoint
        val exact = runCatching {
            lrcLib.getLyrics(
                trackName = track.title,
                artistName = track.artist,
                albumName = track.album.takeIf { it.isNotBlank() },
                durationSeconds = durationSec
            )
        }.getOrNull()

        if (exact != null && (!exact.syncedLyrics.isNullOrBlank() || !exact.plainLyrics.isNullOrBlank() || exact.instrumental == true)) {
            val doc = LrcParser.parse(
                syncedLrc = exact.syncedLyrics,
                plainLyrics = exact.plainLyrics,
                trackDurationMs = track.durationMs,
                sourceName = "LRCLIB API",
                isInstrumental = exact.instrumental == true
            )
            if (doc.lines.isNotEmpty()) {
                lyricsCache[cacheKey] = doc
                return@withContext doc
            }
        }

        // 2. Track + artist search fallback
        val byTrackArtist = runCatching {
            lrcLib.searchByTrackAndArtist(
                trackName = cleanTitleForSearch(track.title),
                artistName = track.artist
            )
        }.getOrDefault(emptyList())

        pickBestLrcMatch(byTrackArtist, track.durationMs)?.let { doc ->
            lyricsCache[cacheKey] = doc
            return@withContext doc
        }

        // 3. Broad query fallback
        val broad = runCatching {
            lrcLib.searchLyrics("${track.artist} ${cleanTitleForSearch(track.title)}")
        }.getOrDefault(emptyList())

        pickBestLrcMatch(broad, track.durationMs)?.let { doc ->
            lyricsCache[cacheKey] = doc
            return@withContext doc
        }

        LyricsDocument(
            lines = emptyList(),
            status = SyncStatus.NONE,
            sourceName = "LRCLIB API"
        )
    }

    private fun pickBestLrcMatch(candidates: List<LrcLibResponse>, trackDurationMs: Long): LyricsDocument? {
        if (candidates.isEmpty()) return null
        val best = candidates.firstOrNull { !it.syncedLyrics.isNullOrBlank() }
            ?: candidates.firstOrNull { !it.plainLyrics.isNullOrBlank() }
            ?: candidates.firstOrNull { it.instrumental == true }
            ?: return null

        val doc = LrcParser.parse(
            syncedLrc = best.syncedLyrics,
            plainLyrics = best.plainLyrics,
            trackDurationMs = max(trackDurationMs, ((best.duration ?: 180.0) * 1000.0).toLong()),
            sourceName = "LRCLIB API",
            isInstrumental = best.instrumental == true
        )
        return doc.takeIf { it.lines.isNotEmpty() }
    }

    suspend fun extractLocalTrackMetadata(context: Context, uri: Uri): TrackItem = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        var title = uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.') ?: "Локальный трек"
        var artist = "Неизвестный исполнитель"
        var album = ""
        var durationMs = 180_000L

        runCatching {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() }?.let {
                title = it
            }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)?.takeIf { it.isNotBlank() }?.let {
                artist = it
            }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)?.takeIf { it.isNotBlank() }?.let {
                album = it
            }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?.let {
                if (it > 0L) durationMs = it
            }
        }
        runCatching { retriever.release() }

        TrackItem(
            id = "local_${uri.toString().hashCode()}",
            title = title,
            artist = artist,
            album = album,
            durationMs = durationMs,
            artworkUrl = null,
            previewUrl = null,
            localUriString = uri.toString(),
            sourceApi = "Локальный файл + LRCLIB"
        )
    }

    suspend fun loadWidgetAlbumBitmap(url: String?): Bitmap? = withContext(Dispatchers.IO) {
        if (url.isNullOrBlank()) return@withContext null
        bitmapCache[url]?.let { return@withContext it }

        runCatching {
            val req = Request.Builder().url(url).build()
            imageHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val bytes = resp.body?.bytes() ?: return@runCatching null
                val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@runCatching null
                val scaled = Bitmap.createScaledBitmap(decoded, 128, 128, true)
                if (scaled != decoded) decoded.recycle()
                bitmapCache[url] = scaled
                scaled
            }
        }.getOrNull()
    }

    fun extractColorsFromBitmap(bitmap: Bitmap?): Pair<Int, Int> {
        if (bitmap == null) return 0xFF0E101C.toInt() to 0xFF00F5D4.toInt()

        var rSum = 0L
        var gSum = 0L
        var bSum = 0L
        var count = 0L

        var bestSat = -1f
        var bestAccent = 0xFF00F5D4.toInt()
        val hsv = FloatArray(3)

        val stepX = max(1, bitmap.width / 16)
        val stepY = max(1, bitmap.height / 16)

        for (x in 0 until bitmap.width step stepX) {
            for (y in 0 until bitmap.height step stepY) {
                val pixel = bitmap.getPixel(x, y)
                val r = Color.red(pixel)
                val g = Color.green(pixel)
                val b = Color.blue(pixel)
                rSum += r
                gSum += g
                bSum += b
                count++

                Color.colorToHSV(pixel, hsv)
                val sat = hsv[1]
                val valLum = hsv[2]
                if (sat > 0.35f && valLum in 0.45f..0.98f && sat > bestSat) {
                    bestSat = sat
                    hsv[2] = max(0.85f, hsv[2])
                    bestAccent = Color.HSVToColor(hsv)
                }
            }
        }

        if (count == 0L) return 0xFF0E101C.toInt() to 0xFF00F5D4.toInt()

        val avgR = (rSum / count).toInt()
        val avgG = (gSum / count).toInt()
        val avgB = (bSum / count).toInt()

        // Deep darkened glass background derived from album cover
        val bgColor = Color.argb(
            235,
            (avgR * 0.28f).toInt().coerceIn(10, 56),
            (avgG * 0.28f).toInt().coerceIn(12, 56),
            (avgB * 0.34f).toInt().coerceIn(20, 74)
        )
        return bgColor to bestAccent
    }

    private fun cleanTitleForSearch(title: String): String {
        return title
            .replace(Regex("""\s*\([^)]*\)"""), "")
            .replace(Regex("""\s*\[[^]]*]"""), "")
            .replace(Regex("""\s*-\s*(Remastered|Live|Radio Edit|Acoustic).*$""", RegexOption.IGNORE_CASE), "")
            .trim()
    }

    private fun normalizeKey(title: String?, artist: String?): String {
        val t = cleanTitleForSearch(title.orEmpty()).lowercase().replace(Regex("""[^\p{L}\p{N}]"""), "")
        val a = artist.orEmpty().lowercase().replace(Regex("""[^\p{L}\p{N}]"""), "")
        return "${a}_$t"
    }
}
