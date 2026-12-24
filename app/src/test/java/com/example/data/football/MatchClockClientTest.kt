package com.example.data.football

import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MatchClockClientTest {
    private var asked: Request? = null

    private fun read(code: Int, body: String, token: String? = "t"): ClockReading {
        val http = OkHttpClient.Builder().addInterceptor { chain ->
            asked = chain.request()
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(code).message("")
                .body(body.toResponseBody("application/json".toMediaType())).build()
        }.build()
        return runBlocking { MatchClockClient(http, { token }, "https://clock.example/clock").read(byteArrayOf(1, 2)) }
    }

    @Test fun readsTheClock_asTheSignedInUser() {
        assertEquals(ClockReading.Read(MatchClock(67, 12)), read(200, """{"visible":true,"minutes":67,"seconds":12}"""))
        assertEquals("Bearer t", asked?.header("Authorization"))
    }

    @Test fun readsTheAddedTimeOfAStoppedClock() {
        assertEquals(
            ClockReading.Read(MatchClock(45, 0, 80)),
            read(200, """{"visible":true,"minutes":45,"seconds":0,"addedMinutes":1,"addedSeconds":20}""")
        )
    }

    @Test fun noClockInTheFrameMayBeTriedAgain() {
        assertEquals(ClockReading.NotVisible, read(200, """{"visible":false}"""))
        assertEquals(ClockReading.NotVisible, read(200, """{"visible":true,"minutes":67,"seconds":99}"""))
    }

    @Test fun refusalsAndNonsenseEndTheTries() {
        for (code in listOf(401, 403, 502)) assertEquals(ClockReading.Unavailable, read(code, """{"error":"x"}"""))
        assertEquals(ClockReading.Unavailable, read(200, "<html>"))
    }

    @Test fun nothingIsSentWithoutASignIn() {
        assertEquals(ClockReading.Unavailable, read(200, """{"visible":true,"minutes":1,"seconds":1}""", token = null))
        assertNull(asked)
    }
}
