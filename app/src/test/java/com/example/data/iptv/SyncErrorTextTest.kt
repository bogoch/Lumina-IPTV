package com.example.data.iptv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class SyncErrorTextTest {
    @Test
    fun networkProblemsGetPlainHebrew() {
        assertTrue(SyncErrorText.friendly(UnknownHostException("x.example")).startsWith("אין חיבור"))
        assertTrue(SyncErrorText.friendly(IOException("wrap", SocketTimeoutException())).contains("לא עונה"))
    }

    @Test
    fun httpCodesInTheMessageAreRecognised() {
        assertTrue(SyncErrorText.friendly(IOException("HTTP 401 Unauthorized")).contains("פרטי הכניסה"))
        assertTrue(SyncErrorText.friendly(IOException("Server returned 503")).contains("תקלה"))
    }

    @Test
    fun appHebrewMessagesAreKeptAndEnglishGetsAGenericLine() {
        val own = "השרת החזיר רשימת ערוצים ריקה. הקטלוג הקיים נשמר."
        assertEquals(own, SyncErrorText.friendly(IOException(own)))
        assertEquals("סנכרון הספק נכשל. נסה שוב בעוד רגע.", SyncErrorText.friendly(IllegalStateException("boom")))
    }

    @Test
    fun aSeriesPageThatFailedNeverShowsEnglishLinksOrTheLogin() {
        val link = "http://provider.test/player_api.php?username=secretuser&password=secretpass"
        listOf(
            IOException("unexpected end of stream on $link"),
            IOException("פרטי הסדרה לא נטענו: $link"),
            org.json.JSONException("Value פאודה secretuser of type java.lang.String cannot be converted to JSONObject"),
            IllegalStateException("closed"),
            RuntimeException()
        ).forEach { assertEquals("הספק לא שלח את פרטי הסדרה. נסה שוב בעוד רגע.", SyncErrorText.seriesDetails(it)) }
        assertTrue(SyncErrorText.seriesDetails(UnknownHostException("provider.test")).startsWith("אין חיבור"))
    }
}
