package com.example.data.iptv

import com.example.data.cloud.PlaylistProfile
import com.example.data.cloud.PlaylistType
import kotlinx.coroutines.CancellationException
import okhttp3.OkHttpClient
import org.json.JSONException
import java.io.IOException
import java.net.ConnectException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

/** The provider answered and said no. Trying again with the same details won't help. */
class ProviderRefusedException(message: String, val accountInfo: XtreamAccountInfo? = null) : IOException(message)

/**
 * Stops when the provider says in clear words that the account is over. Any other status counts as
 * working: some panels send an odd one, or none, for an account that plays fine.
 */
internal fun XtreamAccountInfo.requireUsable(): XtreamAccountInfo {
    val problem = when (status.trim().lowercase()) {
        "expired" -> "המנוי אצל הספק הסתיים. צריך לחדש אותו אצל הספק."
        "banned" -> "הספק חסם את החשבון הזה. צריך לפנות לספק."
        "disabled" -> "הספק השבית את החשבון הזה. צריך לפנות לספק."
        else -> return this
    }
    throw ProviderRefusedException(problem, this)
}

/** Result of trying a new or changed Xtream login before saving it. Messages are for the viewer: never a link or a login. */
sealed interface ProviderCheck {
    data object Ok : ProviderCheck
    data class Refused(val message: String) : ProviderCheck
    /** No clear answer (no network, server down, odd reply): the details may still be right. */
    data class Unverified(val message: String) : ProviderCheck

    companion object {
        /** The viewer waits for this in the dialog, so it gives up well before a sync would. */
        private const val TIMEOUT_SEC = 20L

        suspend fun xtream(
            httpClient: OkHttpClient,
            serverUrl: String,
            username: String,
            password: String
        ): ProviderCheck {
            val client = XtreamClient(httpClient.newBuilder().callTimeout(TIMEOUT_SEC, TimeUnit.SECONDS).build())
            return try {
                client.authenticate(serverUrl, username, password).requireUsable()
                Ok
            } catch (e: CancellationException) {
                throw e
            } catch (e: ProviderRefusedException) {
                Refused(e.message.orEmpty())
            } catch (e: Exception) {
                Unverified(unverifiedText(e))
            }
        }

        /**
         * Is the login about to be saved new? Always for a new provider ([saved] is null); for a saved
         * one only when its server, user name or password changed, not for a new name or guide link.
         */
        fun isNeeded(
            saved: PlaylistProfile?,
            type: PlaylistType,
            serverUrl: String,
            username: String,
            password: String
        ): Boolean = type == PlaylistType.XTREAM && (
            saved == null || saved.playlistType != type ||
                saved.serverUrl.trim() != serverUrl.trim() ||
                saved.username.trim() != username.trim() ||
                saved.password.trim() != password.trim()
            )

        private fun unverifiedText(error: Exception): String {
            val causes = generateSequence<Throwable>(error) { it.cause }
            return when {
                causes.any { it is UnknownHostException || it is ConnectException } ->
                    "אין חיבור לשרת הזה. בדוק את כתובת השרת ואת האינטרנט."
                causes.any { it is JSONException } ->
                    "הכתובת הזו לא ענתה כמו שרת Xtream. בדוק את כתובת השרת."
                else -> SyncErrorText.friendly(error)
            }
        }
    }
}
