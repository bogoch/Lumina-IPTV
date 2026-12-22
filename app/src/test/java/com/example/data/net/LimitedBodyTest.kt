package com.example.data.net

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.asResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException

class LimitedBodyTest {

    /** A body that does not announce its length, like a chunked answer. */
    private fun unknownLength(text: String): ResponseBody = Buffer().writeUtf8(text).asResponseBody(null, -1L)

    @Test
    fun readsABodyUpToTheLimit() {
        assertEquals("שלום", "שלום".toResponseBody().stringLimited(8))
        assertEquals("12345678", unknownLength("12345678").stringLimited(8))
        assertEquals("", unknownLength("").stringLimited(8))
    }

    @Test
    fun keepsTheCharsetOfTheAnswer() {
        val type = "text/plain; charset=ISO-8859-8".toMediaType()
        assertEquals("שלום", "שלום".toResponseBody(type).stringLimited())
    }

    @Test
    fun refusesALargerBodyWithOrWithoutALength() {
        assertThrows(IOException::class.java) { "123456789".toResponseBody().stringLimited(8) }
        assertThrows(IOException::class.java) { unknownLength("123456789").stringLimited(8) }
    }
}
