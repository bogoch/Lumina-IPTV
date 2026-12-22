package com.example.ui.components

import com.example.ui.player.trackLanguageHe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BidiTextTest {

    @Test
    fun signedKeepsSignInFrontInsideLtrIsolate() {
        assertEquals("\u2066+10\u2069", Bidi.signed(10))
        assertEquals("\u2066-10\u2069", Bidi.signed(-10))
        assertEquals("\u20660\u2069", Bidi.signed(0))
    }

    @Test
    fun pairIsolatesEachSideSoHomeStaysOnTheRight() {
        // No outer LTR isolate: in an RTL line the first (home) item is drawn on the right.
        assertEquals("\u20682\u2069 – \u20681\u2069", Bidi.pair("2", "1"))
        assertEquals("\u2068מכבי\u2069 – \u2068Juventus\u2069", Bidi.pair("מכבי", "Juventus"))
    }

    @Test
    fun formatRatingCleansProviderValues() {
        assertEquals("8.1", formatRating("8.123456"))
        assertEquals("7.5", formatRating("7,5"))
        assertEquals("7", formatRating("7.0"))
        assertNull(formatRating("0"))
        assertNull(formatRating("0.0"))
        assertNull(formatRating("N/A"))
        assertNull(formatRating(""))
        assertNull(formatRating(null))
        assertNull(formatRating("85"))
    }

    @Test
    fun heCountUsesSingularAndThousandsSeparator() {
        assertEquals("עונה אחת", heCount(1, "עונה אחת", "עונות"))
        assertEquals("3 עונות", heCount(3, "עונה אחת", "עונות"))
        assertEquals("14,000 ערוצים", heCount(14000, "ערוץ אחד", "ערוצים"))
        assertEquals("0 ערוצים", heCount(0, "ערוץ אחד", "ערוצים"))
        assertEquals("14,000", formatCount(14000))
    }

    @Test
    fun trackLanguageIsHebrewAndSkipsUnknownCodes() {
        assertNull(trackLanguageHe("und"))
        assertNull(trackLanguageHe("mul"))
        assertNull(trackLanguageHe(null))
        assertNull(trackLanguageHe(""))
        val en = trackLanguageHe("en")
        // JVM locale data: Hebrew name for English.
        assertEquals("אנגלית", en)
    }
}
