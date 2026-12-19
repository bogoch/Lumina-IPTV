package com.example.data.iptv

import android.content.Context
import android.net.Uri
import com.example.data.local.CachedChannelEntity
import com.example.data.local.CachedSeriesEntity
import com.example.data.local.CachedVodEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStream
import java.io.InputStreamReader

data class M3uParseResult(
    val channels: List<CachedChannelEntity>,
    val vod: List<CachedVodEntity>,
    val series: List<CachedSeriesEntity>,
    val discoveredEpgUrl: String
)

class M3uParser(
    private val okHttpClient: OkHttpClient = XtreamClient.defaultIptvOkHttpClient()
) {
    private val attrRegex = Regex("""([a-zA-Z0-9_-]+)="([^"]*)"""")

    suspend fun parseFromUrl(playlistId: String, m3uUrl: String, liveOnly: Boolean = false): M3uParseResult =
        withContext(Dispatchers.IO) {
            val normalized = XtreamClient.normalizeServerUrl(m3uUrl)
            val request = Request.Builder().url(normalized).get().build()
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("לא ניתן להוריד את רשימת ה-M3U (קוד שגיאה ${response.code}).")
                }
                val stream = response.body?.byteStream()
                    ?: throw IOException("קובץ ה-M3U שהתקבל ריק.")
                parseInputStream(playlistId, stream, liveOnly)
            }
        }

    suspend fun parseFromContentUri(
        context: Context,
        playlistId: String,
        uri: Uri,
        liveOnly: Boolean = false
    ): M3uParseResult = withContext(Dispatchers.IO) {
        val stream = context.contentResolver.openInputStream(uri)
            ?: throw IOException("לא ניתן לפתוח את קובץ ה-M3U שנבחר.")
        stream.use { parseInputStream(playlistId, it, liveOnly) }
    }

    /** With [liveOnly], movie and series entries are skipped instead of kept in memory. */
    fun parseInputStream(playlistId: String, inputStream: InputStream, liveOnly: Boolean = false): M3uParseResult {
        val channels = mutableListOf<CachedChannelEntity>()
        val vod = mutableListOf<CachedVodEntity>()
        val series = mutableListOf<CachedSeriesEntity>()
        var discoveredEpgUrl = ""

        val reader = BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8))
        var pendingName = ""
        var pendingLogo = ""
        var pendingGroup = "כללי"
        var pendingTvgId = ""
        var pendingExtInf = false
        var index = 0
        val usedKeys = HashSet<String>()

        reader.forEachLine { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty()) return@forEachLine

            if (line.startsWith("#EXTM3U", ignoreCase = true)) {
                val attrs = extractAttributes(line)
                discoveredEpgUrl = attrs["url-tvg"]
                    ?: attrs["x-tvg-url"]
                    ?: attrs["tvg-url"]
                    ?: discoveredEpgUrl
                return@forEachLine
            }

            if (line.startsWith("#EXTINF", ignoreCase = true)) {
                val attrs = extractAttributes(line)
                pendingTvgId = attrs["tvg-id"].orEmpty().trim()
                pendingLogo = attrs["tvg-logo"].orEmpty().trim()
                pendingGroup = attrs["group-title"].orEmpty().trim().ifBlank { "כללי" }
                val commaIdx = line.lastIndexOf(',')
                val fallbackName = attrs["tvg-name"].orEmpty().trim()
                pendingName = if (commaIdx in 0 until line.length - 1) {
                    line.substring(commaIdx + 1).trim()
                } else {
                    fallbackName
                }.ifBlank { "Channel ${index + 1}" }
                pendingExtInf = true
                return@forEachLine
            }

            if (line.startsWith("#")) return@forEachLine

            if (pendingExtInf && (line.startsWith("http://", true) ||
                    line.startsWith("https://", true) ||
                    line.startsWith("rtmp://", true) ||
                    line.startsWith("rtsp://", true))
            ) {
                index++
                val lowerUrl = line.lowercase()
                val lowerGroup = pendingGroup.lowercase()
                val isMovie = lowerUrl.contains("/movie/") ||
                    lowerUrl.endsWith(".mp4") ||
                    lowerUrl.endsWith(".mkv") ||
                    lowerUrl.endsWith(".avi") ||
                    lowerGroup.contains("vod") ||
                    lowerGroup.contains("movie") ||
                    lowerGroup.contains("סרטים")
                val isSeries = lowerUrl.contains("/series/") ||
                    lowerGroup.contains("series") ||
                    lowerGroup.contains("סדרות")

                // Stable across list changes: the provider's stream id from the link when there is
                // one, else a hash of the link without its login (see stableItemKey).
                val itemKey = stableItemKey(line, pendingTvgId, pendingName, usedKeys)
                when {
                    liveOnly && (isSeries || isMovie) -> Unit
                    isSeries -> {
                        series.add(
                            CachedSeriesEntity(
                                uid = "${playlistId}_series_$itemKey",
                                playlistId = playlistId,
                                seriesId = itemKey,
                                name = pendingName,
                                categoryName = pendingGroup,
                                posterUrl = pendingLogo,
                                backdropUrl = pendingLogo,
                                plot = "",
                                genre = pendingGroup,
                                rating = "",
                                releaseDate = "",
                                directStreamUrl = line
                            )
                        )
                    }
                    isMovie -> {
                        val ext = line.substringAfterLast('.', "mp4").take(5)
                        vod.add(
                            CachedVodEntity(
                                uid = "${playlistId}_vod_$itemKey",
                                playlistId = playlistId,
                                streamId = itemKey,
                                name = pendingName,
                                categoryName = pendingGroup,
                                posterUrl = pendingLogo,
                                streamUrl = line,
                                containerExtension = ext,
                                rating = "",
                                addedTimestamp = index.toLong()
                            )
                        )
                    }
                    else -> {
                        channels.add(
                            CachedChannelEntity(
                                uid = "${playlistId}_live_$itemKey",
                                playlistId = playlistId,
                                streamId = itemKey,
                                number = index,
                                name = pendingName,
                                categoryName = pendingGroup,
                                logoUrl = pendingLogo,
                                streamUrl = line,
                                epgChannelId = pendingTvgId
                            )
                        )
                    }
                }
                pendingExtInf = false
            }
        }

        return M3uParseResult(
            channels = channels,
            vod = vod,
            series = series,
            discoveredEpgUrl = discoveredEpgUrl.split(",").firstOrNull()?.trim().orEmpty()
        )
    }

    private fun extractAttributes(line: String): Map<String, String> {
        val result = HashMap<String, String>()
        attrRegex.findAll(line).forEach { match ->
            result[match.groupValues[1].lowercase()] = match.groupValues[2]
        }
        return result
    }

    companion object {
        private val XTREAM_PATH = Regex("""/(live|movie|series)/[^/]+/[^/]+/(\d+)(?:\.[a-z0-9]+)?$""", RegexOption.IGNORE_CASE)
        /** Xtream "m3u_plus" live links have no "/live/": "http://host:port/user/pass/1234". */
        private val XTREAM_SHORT_LIVE = Regex("""^[a-z]+://[^/]+/[^/]+/[^/]+/(\d+)(?:\.(?:ts|m3u8))?$""", RegexOption.IGNORE_CASE)

        /** Keys from before stable keys ("m3u_<position in list>"), moved over once (M3uKeyMigration). */
        val LEGACY_KEY = Regex("""^m3u_\d+$""")

        /**
         * A key that stays the same when the provider adds, removes or reorders entries, so
         * favourites, reminders and remembered quality keep pointing at the same channel:
         * - the stream id inside an Xtream-style link, with its type, since a live channel and a
         *   movie can share an id ("/live/user/pass/1234.ts" -> "m3u_s1234", movie "m3u_v1234",
         *   series "m3u_r1234");
         * - else a hash of the whole link with its user name and password removed (a bare number at
         *   the end, like "/ch5/1080.m3u8", is not an id). The same link listed twice gets "_2".
         */
        fun stableItemKey(url: String, tvgId: String, name: String, used: MutableSet<String>): String {
            val path = url.substringBefore('?')
            val base = XTREAM_PATH.find(path)?.let { m ->
                val prefix = when (m.groupValues[1].lowercase()) {
                    "movie" -> "m3u_v"
                    "series" -> "m3u_r"
                    else -> "m3u_s"
                }
                prefix + m.groupValues[2]
            } ?: XTREAM_SHORT_LIVE.find(path)?.let { "m3u_s" + it.groupValues[1] } ?: run {
                val noLogin = path
                    .replace(Regex("""^([a-z]+://)[^/@]*@""", RegexOption.IGNORE_CASE), "$1")
                    .replace(Regex("""/(live|movie|series)/[^/]+/[^/]+/""", RegexOption.IGNORE_CASE), "/$1/")
                "m3u_h" + Integer.toHexString(noLogin.hashCode())
            }
            var key = base
            var n = 2
            while (!used.add(key)) key = "${base}_${n++}"
            return key
        }
    }
}
