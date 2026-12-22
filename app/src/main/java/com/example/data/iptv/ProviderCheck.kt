package com.example.data.iptv

import kotlinx.coroutines.CancellationException
import okhttp3.OkHttpClient
import org.json.JSONException
import java.io.IOException
import java.net.ConnectException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

/** The provider answered and said no. Trying again with the same details won't help. */
class ProviderRefusedException(message: String) : IOException(message)

/** Result of trying a new Xtream login before saving it. Messages are for the viewer: never a link or a login. */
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
                client.authenticate(serverUrl, username, password)
                Ok
            } catch (e: CancellationException) {
                throw e
            } catch (e: ProviderRefusedException) {
                Refused(e.message.orEmpty())
            } catch (e: Exception) {
                Unverified(unverifiedText(e))
            }
        }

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
