package com.example.data.iptv

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException
import java.io.InterruptedIOException
import java.net.UnknownHostException

/** Trying a new provider's login before it is saved. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProviderCheckTest {

    private fun check(server: String = "http://provider.test", answer: () -> Pair<Int, String>): ProviderCheck = runBlocking {
        val http = OkHttpClient.Builder().addInterceptor { chain ->
            val (code, body) = answer()
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                .code(code).message("x").body(body.toResponseBody()).build()
        }.build()
        ProviderCheck.xtream(http, server, "secretuser", "secretpass")
    }

    @Test
    fun aWorkingLoginPasses() {
        assertEquals(ProviderCheck.Ok, check { 200 to """{"user_info":{"auth":1,"status":"Active"}}""" })
    }

    @Test
    fun aWrongPasswordIsRefused() {
        assertEquals(
            ProviderCheck.Refused("שם המשתמש או הסיסמה שגויים."),
            check { 200 to """{"user_info":{"auth":0}}""" }
        )
        val expired = check { 200 to """{"user_info":{"auth":1,"status":"Expired"}}""" }
        assertTrue((expired as ProviderCheck.Refused).message.contains("הסתיים"))
        assertTrue(check(server = "http://bad address") { 200 to "" } is ProviderCheck.Refused)
    }

    @Test
    fun noClearAnswerIsNotARefusal() {
        val answers = listOf<() -> Pair<Int, String>>(
            { throw UnknownHostException("provider.test") },
            { throw InterruptedIOException("timeout") },
            { throw IOException("http://provider.test/player_api.php?username=secretuser&password=secretpass") },
            { 503 to "" },
            { 403 to "" },
            { 200 to "<html>welcome secretpass</html>" },
            { 200 to "[]" }
        )
        answers.forEach { answer ->
            val result = check(answer = answer)
            assertTrue("$result", result is ProviderCheck.Unverified)
            val message = (result as ProviderCheck.Unverified).message
            assertTrue(message, message.first() in 'א'..'ת')
            assertFalse(message, message.contains("secret"))
        }
    }

    @Test
    fun aTimeoutSaysSo() {
        assertTrue((check { throw InterruptedIOException("timeout") } as ProviderCheck.Unverified).message.contains("לא עונה"))
    }
}
