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
}
