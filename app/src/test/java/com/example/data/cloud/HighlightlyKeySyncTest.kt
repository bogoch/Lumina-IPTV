package com.example.data.cloud

import org.junit.Assert.assertEquals
import org.junit.Test

class HighlightlyKeySyncTest {

    @Test
    fun `new device with no key takes the account key`() {
        assertEquals(
            HighlightlyKeySyncAction.ApplyToDevice("K1"),
            HighlightlyKeySync.decide("", CloudAppSettings("K1"))
        )
    }

    @Test
    fun `device key is uploaded when the account has no settings yet`() {
        assertEquals(
            HighlightlyKeySyncAction.UploadToAccount("K1"),
            HighlightlyKeySync.decide("  K1 ", null)
        )
    }

    @Test
    fun `nothing happens when neither side has a key`() {
        assertEquals(HighlightlyKeySyncAction.None, HighlightlyKeySync.decide("", null))
    }

    @Test
    fun `same key on both sides needs nothing`() {
        assertEquals(HighlightlyKeySyncAction.None, HighlightlyKeySync.decide("K1", CloudAppSettings(" K1")))
    }

    @Test
    fun `account key wins when it changed on another device`() {
        assertEquals(
            HighlightlyKeySyncAction.ApplyToDevice("K2"),
            HighlightlyKeySync.decide("K1", CloudAppSettings("K2"))
        )
    }

    @Test
    fun `deletion on another device is applied here`() {
        assertEquals(
            HighlightlyKeySyncAction.ApplyToDevice(""),
            HighlightlyKeySync.decide("K1", CloudAppSettings(""))
        )
    }

    @Test
    fun `keys longer than the rules limit are cut to fit`() {
        val long = "a".repeat(250)
        assertEquals(
            HighlightlyKeySyncAction.UploadToAccount("a".repeat(CloudAppSettings.MAX_KEY_LENGTH)),
            HighlightlyKeySync.decide(long, null)
        )
    }
}
