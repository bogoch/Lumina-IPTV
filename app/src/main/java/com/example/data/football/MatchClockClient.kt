package com.example.data.football

import com.example.data.net.stringLimited
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

/** What the score graphic of a broadcast says: 67:12. */
data class MatchClock(
    val minutes: Int,
    val seconds: Int,
    /** The small clock that runs while the main one stands at 45:00 or 90:00; 0 when there is none. */
    val addedSeconds: Int = 0
)

sealed interface ClockReading {
    data class Read(val clock: MatchClock) : ClockReading

    /** An ad, a replay, or a clock too small to be sure of: another frame may do. */
    data object NotVisible : ClockReading

    /** No sign-in, no network, or today's allowance is used up: asking again won't help. */
    data object Unavailable : ClockReading
}

/**
 * Reads the match clock in a frame, through the owner's own small server (server/lumina-clock),
 * which asks Claude. The server holds the key and knows the owner by the Firebase sign-in, so
 * neither the app nor the repository has a secret.
 */
class MatchClockClient(
    private val okHttpClient: OkHttpClient,
    /** A fresh Firebase ID token, or null when nobody is signed in. */
    private val idToken: suspend () -> String?,
    private val url: String = URL
) {
    suspend fun read(jpeg: ByteArray): ClockReading {
        if (url.isBlank()) return ClockReading.Unavailable
        return try {
            val token = idToken()?.takeIf { it.isNotBlank() } ?: return ClockReading.Unavailable
            withContext(Dispatchers.IO) {
                val request = Request.Builder()
                    .url(url)
                    .header("Authorization", "Bearer $token")
                    .post(jpeg.toRequestBody("image/jpeg".toMediaType()))
                    .build()
                okHttpClient.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) ClockReading.Unavailable
                    else parse(resp.body?.stringLimited().orEmpty())
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            ClockReading.Unavailable
        }
    }

    companion object {
        const val URL = "https://lumina-clock.beitar-alerts.workers.dev/clock"

        internal fun parse(body: String): ClockReading {
            val json = JSONObject(body)
            if (!json.optBoolean("visible", false)) return ClockReading.NotVisible
            val minutes = json.optInt("minutes", -1)
            val seconds = json.optInt("seconds", -1)
            val added = json.optInt("addedMinutes", 0) * 60 + json.optInt("addedSeconds", 0)
            return if (minutes in 0..130 && seconds in 0..59 && added in 0..30 * 60) ClockReading.Read(MatchClock(minutes, seconds, added))
            else ClockReading.NotVisible
        }
    }
}
