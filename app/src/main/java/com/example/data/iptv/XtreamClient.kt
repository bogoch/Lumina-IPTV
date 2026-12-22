package com.example.data.iptv

import com.example.data.local.CachedChannelEntity
import com.example.data.local.CachedEpgEntity
import com.example.data.local.CachedSeriesEntity
import com.example.data.local.CachedVodEntity
import com.example.data.net.stringLimited
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okio.BufferedSource
import org.json.JSONObject
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

class XtreamClient(
    val okHttpClient: OkHttpClient = defaultIptvOkHttpClient()
) {
    companion object {
        /** Category of items whose own category is unknown. */
        const val DEFAULT_LIVE_CATEGORY = "כללי"
        const val DEFAULT_VOD_CATEGORY = "סרטים"
        const val DEFAULT_SERIES_CATEGORY = "סדרות"

        const val USER_AGENT = "LuminaTV/1.0 (Android; IPTV Player)"

        /**
         * One client for every player (single, multi-view, every channel change). Reusing it keeps
         * the open connection to the provider warm, so the next channel skips the TCP/TLS handshake,
         * and opening the player no longer starts a new connection pool and thread pool each time.
         */
        val playbackOkHttpClient: OkHttpClient by lazy { defaultIptvOkHttpClient() }

        fun defaultIptvOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .addInterceptor { chain ->
                val original = chain.request()
                val req = if (original.header("User-Agent").isNullOrBlank()) {
                    original.newBuilder()
                        .header("User-Agent", USER_AGENT)
                        .build()
                } else {
                    original
                }
                chain.proceed(req)
            }
            .build()

        fun normalizeServerUrl(raw: String): String {
            var cleaned = raw.trim().trimEnd('/')
            if (cleaned.isEmpty()) return cleaned
            if (!cleaned.startsWith("http://", ignoreCase = true) &&
                !cleaned.startsWith("https://", ignoreCase = true)
            ) {
                cleaned = "http://$cleaned"
            }
            return cleaned
        }

        /** Link of a movie ([kind] "movie") or an episode ("series"). */
        fun vodStreamUrl(kind: String, serverUrl: String, username: String, password: String, id: String, ext: String): String =
            "${normalizeServerUrl(serverUrl)}/$kind/${username.trim()}/${password.trim()}/$id.$ext"

        /**
         * A saved movie or episode link with the provider's current address and login, or null when
         * [savedUrl] isn't this provider type's [kind] link for [id].
         */
        fun refreshStreamUrl(
            kind: String,
            savedUrl: String,
            id: String,
            serverUrl: String,
            username: String,
            password: String
        ): String? {
            if (id.isBlank() || serverUrl.isBlank() || username.isBlank() || password.isBlank()) return null
            val path = savedUrl.trim().substringBefore('?')
            val fileName = path.substringAfterLast('/')
            if (!path.contains("/$kind/") || !fileName.startsWith("$id.")) return null
            val ext = fileName.removePrefix("$id.")
            if (ext.isEmpty() || !ext.all { it.isLetterOrDigit() }) return null
            return vodStreamUrl(kind, serverUrl, username, password, id, ext)
        }

        fun defaultXmltvUrl(serverUrl: String, username: String, password: String): String {
            val base = normalizeServerUrl(serverUrl)
            return "$base/xmltv.php?username=${urlEncode(username)}&password=${urlEncode(password)}"
        }

        /** The server's zone from its account info ("Europe/Amsterdam"), or null when unknown. */
        fun resolveServerTimeZone(id: String?): java.util.TimeZone? {
            val trimmed = id?.trim().orEmpty()
            if (trimmed.isEmpty()) return null
            if (trimmed !in java.util.TimeZone.getAvailableIDs()) return null
            return java.util.TimeZone.getTimeZone(trimmed)
        }

        fun buildCatchupUrl(
            serverUrl: String,
            username: String,
            password: String,
            streamId: String,
            startTimeMs: Long,
            durationMinutes: Int,
            /** The provider's clock (server_info.timezone). Null = the device's zone. */
            serverTimeZone: java.util.TimeZone? = null
        ): String {
            val base = normalizeServerUrl(serverUrl)
            // Xtream reads the archive start in the server's local time, not the viewer's.
            val startFormatted = SimpleDateFormat("yyyy-MM-dd:HH-mm", Locale.US)
                .apply { if (serverTimeZone != null) timeZone = serverTimeZone }
                .format(Date(startTimeMs))
            val safeDuration = durationMinutes.coerceIn(5, 360)
            return "$base/timeshift/${username.trim()}/${password.trim()}/$safeDuration/$startFormatted/$streamId.ts"
        }

        private const val NO_ITEMS_MAX_BYTES = 64L
        private val CATEGORY_KEYS = setOf("category_id", "category_name")
        private val LIVE_KEYS = setOf(
            "stream_id", "name", "category_id", "stream_icon", "epg_channel_id",
            "num", "tv_archive", "tv_archive_duration"
        )
        private val VOD_KEYS = setOf(
            "stream_id", "name", "category_id", "stream_icon", "container_extension", "rating", "added"
        )
        private val SERIES_KEYS = setOf(
            "series_id", "name", "category_id", "cover", "backdrop_path", "plot", "genre", "rating", "releaseDate"
        )

        private fun urlEncode(value: String): String =
            java.net.URLEncoder.encode(value.trim(), "UTF-8")
    }

    private fun buildApiUrl(
        serverUrl: String,
        username: String,
        password: String,
        action: String?,
        extraParams: Map<String, String>
    ): HttpUrl {
        val base = normalizeServerUrl(serverUrl)
        val parsed = "$base/player_api.php".toHttpUrlOrNull()
            ?: throw ProviderRefusedException("כתובת שרת Xtream אינה תקינה.")
        val urlBuilder = parsed.newBuilder()
            .addQueryParameter("username", username.trim())
            .addQueryParameter("password", password.trim())
        if (!action.isNullOrBlank()) {
            urlBuilder.addQueryParameter("action", action)
        }
        extraParams.forEach { (k, v) -> urlBuilder.addQueryParameter(k, v) }
        return urlBuilder.build()
    }

    private suspend fun fetchJsonText(
        serverUrl: String,
        username: String,
        password: String,
        action: String? = null,
        extraParams: Map<String, String> = emptyMap()
    ): String = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(buildApiUrl(serverUrl, username, password, action, extraParams))
            .get()
            .build()

        okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("השרת החזיר שגיאה (${response.code}). בדוק את פרטי ההתחברות.")
            }
            response.body?.stringLimited() ?: throw IOException("תגובה ריקה משרת ה-IPTV.")
        }
    }

    suspend fun authenticate(
        serverUrl: String,
        username: String,
        password: String
    ): XtreamAccountInfo {
        val raw = fetchJsonText(serverUrl, username, password)
        val root = JSONObject(raw)
        val userInfo = root.optJSONObject("user_info")
            ?: throw IOException("פרטי התחברות שגויים או שרת Xtream לא תקין.")
        val authFlag = userInfo.optString("auth", "0")
        if (authFlag == "0" || authFlag.equals("false", ignoreCase = true)) {
            throw ProviderRefusedException("שם המשתמש או הסיסמה שגויים.")
        }
        val status = userInfo.optString("status", "Active")
        val expRaw = userInfo.optString("exp_date", "")
        val expiryFormatted = expRaw.toLongOrNull()?.let { sec ->
            if (sec > 0L) {
                SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(sec * 1000L))
            } else {
                "ללא הגבלה"
            }
        } ?: "ללא הגבלה"

        val serverInfo = root.optJSONObject("server_info")
        return XtreamAccountInfo(
            status = status,
            expiryDateFormatted = expiryFormatted,
            activeConnections = userInfo.optString("active_cons", "0"),
            maxConnections = userInfo.optString("max_connections", "1"),
            serverTimezone = serverInfo?.optString("timezone", "") ?: ""
        )
    }

    /**
     * Streams a list endpoint item by item (see [XtreamJsonStream]) instead of loading the
     * whole response into memory. Throws when the server answers with something that is not
     * a list (for example an auth error object), so a bad answer never wipes the cached catalog.
     */
    private suspend fun streamList(
        serverUrl: String,
        username: String,
        password: String,
        action: String,
        idKey: String,
        wantedKeys: Set<String>,
        /** Accept `{}` and `null`, which some panels send for a list with nothing in it. */
        allowNoItems: Boolean = false,
        onItem: (fields: Map<String, String>, index: Int) -> Unit
    ): Unit = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(buildApiUrl(serverUrl, username, password, action, emptyMap()))
            .get()
            .build()
        okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("השרת החזיר שגיאה (${response.code}). בדוק את פרטי ההתחברות.")
            }
            val body = response.body ?: throw IOException("תגובה ריקה משרת ה-IPTV.")
            if (allowNoItems && isNoItems(body.source())) return@withContext
            var validItems = 0
            val isArray = XtreamJsonStream.readObjects(body.source(), wantedKeys) { fields, index ->
                if (!fields[idKey].isNullOrBlank()) validItems++
                onItem(fields, index)
            }
            // An error object ({"user_info":{"auth":0}}) is not a list and has no item with an id.
            if (!isArray && validItems == 0) {
                throw IOException("תגובה לא צפויה משרת ה-IPTV ($action).")
            }
        }
    }

    private fun isNoItems(source: BufferedSource): Boolean {
        if (source.request(NO_ITEMS_MAX_BYTES + 1)) return false
        val text = source.buffer.snapshot().utf8().filterNot { it.isWhitespace() }
        return text == "{}" || text == "null"
    }

    /**
     * Category names by id. When the list can't be loaded and [required] is set (there are saved
     * category names to lose), it throws, so the whole section fails and the cached one stays.
     * Otherwise it is empty and every item goes under the default category: a provider whose
     * category list never works must still sync.
     */
    private suspend fun fetchCategoryMap(
        serverUrl: String,
        username: String,
        password: String,
        action: String,
        required: Boolean
    ): Map<String, String> {
        return try {
            val map = HashMap<String, String>()
            streamList(serverUrl, username, password, action, "category_id", CATEGORY_KEYS, allowNoItems = true) { obj, _ ->
                val id = obj["category_id"].orEmpty()
                val name = obj["category_name"].orEmpty().trim()
                if (id.isNotBlank() && name.isNotBlank()) {
                    map[id] = name
                }
            }
            map
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            if (required) throw e
            emptyMap()
        }
    }

    suspend fun fetchLiveChannels(
        playlistId: String,
        serverUrl: String,
        username: String,
        password: String,
        /** Fail when the category list can't be loaded, instead of using the default category. */
        requireCategories: Boolean = true
    ): List<CachedChannelEntity> {
        val base = normalizeServerUrl(serverUrl)
        val categories = fetchCategoryMap(serverUrl, username, password, "get_live_categories", requireCategories)
        val result = ArrayList<CachedChannelEntity>()
        streamList(serverUrl, username, password, "get_live_streams", "stream_id", LIVE_KEYS) { obj, i ->
            val streamId = obj["stream_id"].orEmpty()
            if (streamId.isBlank()) return@streamList
            val name = obj["name"].orEmpty().trim().ifBlank { "Channel $streamId" }
            val catName = categories[obj["category_id"].orEmpty()] ?: DEFAULT_LIVE_CATEGORY
            val logo = obj["stream_icon"].orEmpty().trim()
            val epgId = obj["epg_channel_id"].orEmpty().trim()
            val num = obj["num"]?.toIntOrNull() ?: (i + 1)
            val tvArchiveRaw = obj["tv_archive"] ?: "0"
            val tvArchive = tvArchiveRaw == "1" || tvArchiveRaw.equals("true", ignoreCase = true)
            val tvArchiveDays = obj["tv_archive_duration"]?.toIntOrNull() ?: 0
            val streamUrl = "$base/live/${username.trim()}/${password.trim()}/$streamId.m3u8"

            result.add(
                CachedChannelEntity(
                    uid = "${playlistId}_live_$streamId",
                    playlistId = playlistId,
                    streamId = streamId,
                    number = num,
                    name = name,
                    categoryName = catName,
                    logoUrl = logo,
                    streamUrl = streamUrl,
                    epgChannelId = epgId,
                    tvArchive = tvArchive,
                    tvArchiveDurationDays = tvArchiveDays
                )
            )
        }
        return result
    }

    suspend fun fetchVodMovies(
        playlistId: String,
        serverUrl: String,
        username: String,
        password: String,
        /** Fail when the category list can't be loaded, instead of using the default category. */
        requireCategories: Boolean = true
    ): List<CachedVodEntity> {
        val base = normalizeServerUrl(serverUrl)
        val categories = fetchCategoryMap(serverUrl, username, password, "get_vod_categories", requireCategories)
        val result = ArrayList<CachedVodEntity>()
        streamList(serverUrl, username, password, "get_vod_streams", "stream_id", VOD_KEYS) { obj, _ ->
            val streamId = obj["stream_id"].orEmpty()
            if (streamId.isBlank()) return@streamList
            val name = obj["name"].orEmpty().trim().ifBlank { "Movie $streamId" }
            val catName = categories[obj["category_id"].orEmpty()] ?: DEFAULT_VOD_CATEGORY
            val poster = obj["stream_icon"].orEmpty().trim()
            val ext = obj["container_extension"].orEmpty().ifBlank { "mp4" }
            val rating = obj["rating"].orEmpty().take(5)
            val added = obj["added"]?.toLongOrNull() ?: 0L
            val streamUrl = "$base/movie/${username.trim()}/${password.trim()}/$streamId.$ext"

            result.add(
                CachedVodEntity(
                    uid = "${playlistId}_vod_$streamId",
                    playlistId = playlistId,
                    streamId = streamId,
                    name = name,
                    categoryName = catName,
                    posterUrl = poster,
                    streamUrl = streamUrl,
                    containerExtension = ext,
                    rating = rating,
                    addedTimestamp = added
                )
            )
        }
        return result
    }

    suspend fun fetchSeriesList(
        playlistId: String,
        serverUrl: String,
        username: String,
        password: String,
        /** Fail when the category list can't be loaded, instead of using the default category. */
        requireCategories: Boolean = true
    ): List<CachedSeriesEntity> {
        val categories = fetchCategoryMap(serverUrl, username, password, "get_series_categories", requireCategories)
        val result = ArrayList<CachedSeriesEntity>()
        streamList(serverUrl, username, password, "get_series", "series_id", SERIES_KEYS) { obj, _ ->
            val seriesId = obj["series_id"].orEmpty()
            if (seriesId.isBlank()) return@streamList
            val name = obj["name"].orEmpty().trim().ifBlank { "Series $seriesId" }
            val catName = categories[obj["category_id"].orEmpty()] ?: DEFAULT_SERIES_CATEGORY

            result.add(
                CachedSeriesEntity(
                    uid = "${playlistId}_series_$seriesId",
                    playlistId = playlistId,
                    seriesId = seriesId,
                    name = name,
                    categoryName = catName,
                    posterUrl = obj["cover"].orEmpty().trim(),
                    backdropUrl = obj["backdrop_path"].orEmpty().trim(),
                    plot = obj["plot"].orEmpty().trim(),
                    genre = obj["genre"].orEmpty().trim(),
                    rating = obj["rating"].orEmpty().take(5),
                    releaseDate = obj["releaseDate"].orEmpty().trim(),
                    directStreamUrl = ""
                )
            )
        }
        return result
    }

    suspend fun fetchVodDetails(
        vod: CachedVodEntity,
        serverUrl: String,
        username: String,
        password: String
    ): VodDetails {
        return try {
            val raw = fetchJsonText(
                serverUrl,
                username,
                password,
                action = "get_vod_info",
                extraParams = mapOf("vod_id" to vod.streamId)
            )
            val root = JSONObject(raw)
            val info = root.optJSONObject("info")
            val backdropArr = info?.optJSONArray("backdrop_path")
            val backdrop = if (backdropArr != null && backdropArr.length() > 0) {
                backdropArr.optString(0, "")
            } else {
                info?.optString("movie_image", "") ?: ""
            }
            VodDetails(
                streamId = vod.streamId,
                title = info?.optString("name", "")?.ifBlank { vod.name } ?: vod.name,
                plot = info?.optString("plot", "") ?: "",
                cast = info?.optString("cast", "") ?: "",
                director = info?.optString("director", "") ?: "",
                genre = info?.optString("genre", "")?.ifBlank { vod.categoryName } ?: vod.categoryName,
                releaseDate = info?.optString("releasedate", "")
                    ?.ifBlank { info.optString("releaseDate", "") } ?: "",
                duration = info?.optString("duration", "") ?: "",
                rating = info?.optString("rating", "")?.ifBlank { vod.rating } ?: vod.rating,
                posterUrl = info?.optString("movie_image", "")?.ifBlank { vod.posterUrl } ?: vod.posterUrl,
                backdropUrl = backdrop.ifBlank { vod.posterUrl },
                streamUrl = vod.streamUrl
            )
        } catch (_: Exception) {
            VodDetails(
                streamId = vod.streamId,
                title = vod.name,
                plot = "",
                cast = "",
                director = "",
                genre = vod.categoryName,
                releaseDate = "",
                duration = "",
                rating = vod.rating,
                posterUrl = vod.posterUrl,
                backdropUrl = vod.posterUrl,
                streamUrl = vod.streamUrl
            )
        }
    }

    suspend fun fetchSeriesDetails(
        series: CachedSeriesEntity,
        serverUrl: String,
        username: String,
        password: String
    ): SeriesDetails {
        val raw = fetchJsonText(
            serverUrl,
            username,
            password,
            action = "get_series_info",
            extraParams = mapOf("series_id" to series.seriesId)
        )
        val root = JSONObject(raw)
        val info = root.optJSONObject("info")
        val backdropArr = info?.optJSONArray("backdrop_path")
        val backdrop = if (backdropArr != null && backdropArr.length() > 0) {
            backdropArr.optString(0, "")
        } else {
            series.backdropUrl
        }

        val seasonsMap = linkedMapOf<Int, MutableList<SeriesEpisode>>()
        val episodesObj = root.optJSONObject("episodes")
        if (episodesObj != null) {
            val keys = episodesObj.keys()
            while (keys.hasNext()) {
                val seasonKey = keys.next()
                val seasonNum = seasonKey.toIntOrNull() ?: 1
                val epArray = episodesObj.optJSONArray(seasonKey) ?: continue
                val epList = seasonsMap.getOrPut(seasonNum) { mutableListOf() }
                for (i in 0 until epArray.length()) {
                    val ep = epArray.optJSONObject(i) ?: continue
                    val epId = ep.optString("id", "").ifBlank { continue }
                    val epNum = ep.optString("episode_num", "${i + 1}").toIntOrNull() ?: (i + 1)
                    val epTitle = ep.optString("title", "פרק $epNum").trim()
                    val ext = ep.optString("container_extension", "mp4").ifBlank { "mp4" }
                    val epInfo = ep.optJSONObject("info")
                    val epPlot = epInfo?.optString("plot", "") ?: ""
                    val epDuration = epInfo?.optString("duration", "") ?: ""
                    val epThumb = epInfo?.optString("movie_image", "")?.ifBlank { series.posterUrl }
                        ?: series.posterUrl
                    val epStreamUrl = vodStreamUrl("series", serverUrl, username, password, epId, ext)

                    epList.add(
                        SeriesEpisode(
                            id = epId,
                            episodeNum = epNum,
                            seasonNum = seasonNum,
                            title = epTitle,
                            plot = epPlot,
                            duration = epDuration,
                            thumbnailUrl = epThumb,
                            containerExtension = ext,
                            streamUrl = epStreamUrl
                        )
                    )
                }
                epList.sortBy { it.episodeNum }
            }
        }

        val sortedSeasons = seasonsMap.toSortedMap()
        return SeriesDetails(
            seriesId = series.seriesId,
            title = info?.optString("name", "")?.ifBlank { series.name } ?: series.name,
            plot = info?.optString("plot", "")?.ifBlank { series.plot } ?: series.plot,
            cast = info?.optString("cast", "") ?: "",
            director = info?.optString("director", "") ?: "",
            genre = info?.optString("genre", "")?.ifBlank { series.genre } ?: series.genre,
            releaseDate = info?.optString("releaseDate", "")?.ifBlank { series.releaseDate }
                ?: series.releaseDate,
            rating = info?.optString("rating", "")?.ifBlank { series.rating } ?: series.rating,
            posterUrl = info?.optString("cover", "")?.ifBlank { series.posterUrl } ?: series.posterUrl,
            backdropUrl = backdrop.ifBlank { series.posterUrl },
            seasons = sortedSeasons
        )
    }

    suspend fun fetchShortEpgForChannel(
        playlistId: String,
        channel: CachedChannelEntity,
        serverUrl: String,
        username: String,
        password: String
    ): List<CachedEpgEntity> {
        return try {
            val raw = fetchJsonText(
                serverUrl,
                username,
                password,
                action = "get_short_epg",
                extraParams = mapOf("stream_id" to channel.streamId, "limit" to "6")
            )
            val root = JSONObject(raw)
            val listings = root.optJSONArray("epg_listings") ?: return emptyList()
            val items = mutableListOf<CachedEpgEntity>()
            for (i in 0 until listings.length()) {
                val obj = listings.optJSONObject(i) ?: continue
                val titleRaw = obj.optString("title", "")
                val descRaw = obj.optString("description", "")
                val startSec = obj.optString("start_timestamp", "0").toLongOrNull() ?: 0L
                val stopSec = obj.optString("stop_timestamp", "0").toLongOrNull() ?: 0L
                if (startSec <= 0L || stopSec <= startSec) continue
                items.add(
                    CachedEpgEntity(
                        playlistId = playlistId,
                        channelEpgId = channel.streamId,
                        title = decodeBase64Safe(titleRaw),
                        description = decodeBase64Safe(descRaw),
                        startTimeMs = startSec * 1000L,
                        endTimeMs = stopSec * 1000L
                    )
                )
            }
            items
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun fetchChannelArchiveEpg(
        playlistId: String,
        channel: CachedChannelEntity,
        serverUrl: String,
        username: String,
        password: String
    ): List<CachedEpgEntity> {
        return try {
            val raw = fetchJsonText(
                serverUrl,
                username,
                password,
                action = "get_simple_data_table",
                extraParams = mapOf("stream_id" to channel.streamId)
            )
            val root = JSONObject(raw)
            val listings = root.optJSONArray("epg_listings") ?: return emptyList()
            val nowMs = System.currentTimeMillis()
            val maxLookbackDays = channel.tvArchiveDurationDays.coerceAtLeast(1).coerceAtMost(14)
            val earliestMs = nowMs - maxLookbackDays * 86_400_000L
            val items = mutableListOf<CachedEpgEntity>()
            for (i in 0 until listings.length()) {
                val obj = listings.optJSONObject(i) ?: continue
                val startSec = obj.optString("start_timestamp", "0").toLongOrNull() ?: 0L
                val stopSec = obj.optString("stop_timestamp", "0").toLongOrNull() ?: 0L
                val startMs = if (startSec > 0L) startSec * 1000L else parseXtreamDateTimeMs(obj.optString("start", ""))
                val endMs = if (stopSec > 0L) stopSec * 1000L else parseXtreamDateTimeMs(obj.optString("end", ""))
                if (startMs <= 0L || endMs <= startMs) continue
                val hasArchiveFlag = obj.optInt("has_archive", -1)
                val isPastProgram = endMs <= nowMs && startMs >= earliestMs
                if (hasArchiveFlag == 0) continue
                if (!isPastProgram && hasArchiveFlag != 1) continue

                val titleRaw = obj.optString("title", "")
                val descRaw = obj.optString("description", "")
                items.add(
                    CachedEpgEntity(
                        playlistId = playlistId,
                        channelEpgId = channel.epgChannelId.ifBlank { channel.streamId },
                        title = decodeBase64Safe(titleRaw).ifBlank { "שידור ארכיון" },
                        description = decodeBase64Safe(descRaw),
                        startTimeMs = startMs,
                        endTimeMs = endMs
                    )
                )
            }
            items.sortedByDescending { it.startTimeMs }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun parseXtreamDateTimeMs(raw: String): Long {
        if (raw.isBlank()) return 0L
        return try {
            SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).parse(raw.trim())?.time ?: 0L
        } catch (_: Exception) {
            0L
        }
    }

    private fun decodeBase64Safe(input: String): String {
        if (input.isBlank()) return ""
        return try {
            val decoded = android.util.Base64.decode(input, android.util.Base64.DEFAULT)
            String(decoded, Charsets.UTF_8).trim()
        } catch (_: Exception) {
            input.trim()
        }
    }
}
