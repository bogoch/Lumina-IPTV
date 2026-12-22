package com.example.data.cast

import android.content.Context
import android.net.Uri
import androidx.annotation.Keep
import androidx.mediarouter.media.MediaRouteSelector
import androidx.mediarouter.media.MediaRouter
import com.example.data.diagnostics.CrashLog
import com.google.android.gms.cast.CastMediaControlIntent
import com.google.android.gms.cast.MediaInfo
import com.google.android.gms.cast.MediaLoadRequestData
import com.google.android.gms.cast.MediaMetadata
import com.google.android.gms.cast.MediaSeekOptions
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.cast.framework.CastOptions
import com.google.android.gms.cast.framework.CastSession
import com.google.android.gms.cast.framework.OptionsProvider
import com.google.android.gms.cast.framework.SessionManagerListener
import com.google.android.gms.cast.framework.SessionProvider
import com.google.android.gms.common.images.WebImage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.Executors

/** Google's default media receiver: plays HLS and MP4 with no receiver app of our own. */
@Keep
class CastOptionsProvider : OptionsProvider {
    override fun getCastOptions(context: Context): CastOptions =
        CastOptions.Builder()
            .setReceiverApplicationId(CastMediaControlIntent.DEFAULT_MEDIA_RECEIVER_APPLICATION_ID)
            .build()

    override fun getAdditionalSessionProviders(context: Context): List<SessionProvider>? = null
}

/** What to send to the Chromecast. */
data class CastMedia(
    val url: String,
    val title: String,
    val subtitle: String,
    val posterUrl: String,
    val isLive: Boolean,
    val positionMs: Long
)

data class CastDevice(val id: String, val name: String)

/**
 * Chromecast from the phone: find devices on the network, connect, and hand over the stream link.
 * Without Google Play services (some TV boxes) it simply reports that casting isn't available.
 */
object Chromecast {
    private var castContext: CastContext? = null
    private var router: MediaRouter? = null
    private var pending: CastMedia? = null

    private val _available = MutableStateFlow(false)
    val available: StateFlow<Boolean> = _available.asStateFlow()

    private val _devices = MutableStateFlow<List<CastDevice>>(emptyList())
    val devices: StateFlow<List<CastDevice>> = _devices.asStateFlow()

    private val _connectedTo = MutableStateFlow<String?>(null)
    val connectedTo: StateFlow<String?> = _connectedTo.asStateFlow()

    private val _startFailures = MutableStateFlow(0)
    /** Goes up each time connecting to a device failed, so the player can carry on here. */
    val startFailures: StateFlow<Int> = _startFailures.asStateFlow()

    private val selector by lazy {
        MediaRouteSelector.Builder()
            .addControlCategory(CastMediaControlIntent.categoryForCast(CastMediaControlIntent.DEFAULT_MEDIA_RECEIVER_APPLICATION_ID))
            .build()
    }

    private val routerCallback = object : MediaRouter.Callback() {
        override fun onRouteAdded(router: MediaRouter, route: MediaRouter.RouteInfo) = refreshRoutes()
        override fun onRouteRemoved(router: MediaRouter, route: MediaRouter.RouteInfo) = refreshRoutes()
        override fun onRouteChanged(router: MediaRouter, route: MediaRouter.RouteInfo) = refreshRoutes()
    }

    private val sessionListener = object : SessionManagerListener<CastSession> {
        override fun onSessionStarted(session: CastSession, sessionId: String) {
            _connectedTo.value = session.castDevice?.friendlyName ?: "Chromecast"
            pending?.let { load(session, it) }
            pending = null
        }
        override fun onSessionResumed(session: CastSession, wasSuspended: Boolean) {
            _connectedTo.value = session.castDevice?.friendlyName ?: "Chromecast"
        }
        override fun onSessionEnded(session: CastSession, error: Int) { _connectedTo.value = null }
        override fun onSessionStartFailed(session: CastSession, error: Int) {
            pending = null
            _startFailures.value += 1
        }
        override fun onSessionStarting(session: CastSession) = Unit
        override fun onSessionEnding(session: CastSession) = Unit
        override fun onSessionResuming(session: CastSession, sessionId: String) = Unit
        override fun onSessionResumeFailed(session: CastSession, error: Int) = Unit
        override fun onSessionSuspended(session: CastSession, reason: Int) = Unit
    }

    /** Call on the main thread (phone only). Safe to call more than once. */
    fun init(context: Context) {
        if (castContext != null) return
        val app = context.applicationContext
        runCatching {
            CastContext.getSharedInstance(app, Executors.newSingleThreadExecutor())
                .addOnSuccessListener { ctx ->
                    castContext = ctx
                    ctx.sessionManager.addSessionManagerListener(sessionListener, CastSession::class.java)
                    router = MediaRouter.getInstance(app)
                    _available.value = true
                }
                .addOnFailureListener { _available.value = false }
        }.onFailure { _available.value = false }
    }

    /** Look for devices while the picker is open. */
    fun startDiscovery() {
        val r = router ?: return
        r.addCallback(selector, routerCallback, MediaRouter.CALLBACK_FLAG_PERFORM_ACTIVE_SCAN)
        refreshRoutes()
    }

    fun stopDiscovery() {
        router?.removeCallback(routerCallback)
    }

    private fun refreshRoutes() {
        val r = router ?: return
        _devices.value = r.routes
            .filter { !it.isDefault && it.isEnabled && it.matchesSelector(selector) }
            .map { CastDevice(it.id, it.name) }
    }

    /** Connects to [deviceId] (if needed) and plays [media] there. */
    fun play(deviceId: String, media: CastMedia) {
        val r = router ?: return
        val session = castContext?.sessionManager?.currentCastSession
        if (session != null && session.isConnected && r.selectedRoute.id == deviceId) {
            load(session, media)
            return
        }
        pending = media
        r.routes.firstOrNull { it.id == deviceId }?.select()
    }

    /** Where the Chromecast is in [url] right now, or null when it isn't playing it. Main thread. */
    fun positionMs(url: String): Long? = runCatching {
        castContext?.sessionManager?.currentCastSession?.remoteMediaClient
            ?.takeIf { it.mediaInfo?.contentId == url }
            ?.approximateStreamPosition
            ?.takeIf { it > 0L }
    }.getOrNull()

    /** Moves the Chromecast in [url]; nothing happens when it isn't playing it. Main thread. */
    fun seekTo(url: String, positionMs: Long) {
        runCatching {
            castContext?.sessionManager?.currentCastSession?.remoteMediaClient
                ?.takeIf { it.mediaInfo?.contentId == url }
                ?.seek(MediaSeekOptions.Builder().setPosition(positionMs).build())
        }
    }

    fun stop() {
        pending = null
        castContext?.sessionManager?.endCurrentSession(true)
    }

    private fun load(session: CastSession, media: CastMedia) {
        runCatching {
            val metadata = MediaMetadata(MediaMetadata.MEDIA_TYPE_MOVIE).apply {
                putString(MediaMetadata.KEY_TITLE, media.title)
                if (media.subtitle.isNotBlank()) putString(MediaMetadata.KEY_SUBTITLE, media.subtitle)
                if (media.posterUrl.startsWith("http")) addImage(WebImage(Uri.parse(media.posterUrl)))
            }
            val info = MediaInfo.Builder(media.url)
                .setStreamType(if (media.isLive) MediaInfo.STREAM_TYPE_LIVE else MediaInfo.STREAM_TYPE_BUFFERED)
                .setContentType(CastLinks.contentType(media.url))
                .setMetadata(metadata)
                .build()
            val request = MediaLoadRequestData.Builder()
                .setMediaInfo(info)
                .setAutoplay(true)
                .setCurrentTime(if (media.isLive) 0L else media.positionMs)
                .build()
            session.remoteMediaClient?.load(request)
        }.onFailure { CrashLog.recordNonFatal(it, "Chromecast.load") }
    }
}

/** Link rules for the default receiver, which plays HLS and MP4 but not raw MPEG-TS. */
object CastLinks {
    fun contentType(url: String): String {
        val path = url.substringBefore('?').lowercase()
        return when {
            path.endsWith(".m3u8") -> "application/x-mpegURL"
            path.endsWith(".mpd") -> "application/dash+xml"
            path.endsWith(".mkv") -> "video/x-matroska"
            path.endsWith(".webm") -> "video/webm"
            else -> "video/mp4"
        }
    }

    /** Raw .ts (catch-up links) can't play on the default receiver. */
    fun isCastable(url: String): Boolean = !url.substringBefore('?').lowercase().endsWith(".ts")
}
