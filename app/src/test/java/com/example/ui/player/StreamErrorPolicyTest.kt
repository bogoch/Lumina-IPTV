package com.example.ui.player

import androidx.media3.common.PlaybackException
import com.example.data.local.CachedChannelEntity
import com.example.data.local.MeasuredQuality
import com.example.data.local.StreamQualityMemory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamErrorPolicyTest {

    @Test
    fun passingHttpErrorsAreRetriedLikeNetworkDrops() {
        val bad = PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS
        assertFalse(StreamErrorPolicy.isPermanent(bad, 403))
        assertFalse(StreamErrorPolicy.isPermanent(bad, 502))
        assertFalse(StreamErrorPolicy.isPermanent(bad, 509))
        assertTrue(StreamErrorPolicy.isPermanent(bad, 404))
        assertTrue(StreamErrorPolicy.isPermanent(bad, 401))
        assertTrue(StreamErrorPolicy.isPermanent(bad, null))
    }

    @Test
    fun formatAndDecoderErrorsArePermanentNetworkErrorsAreNot() {
        assertTrue(StreamErrorPolicy.isPermanent(PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED, null))
        assertFalse(StreamErrorPolicy.isPermanent(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED, null))
        assertFalse(StreamErrorPolicy.isPermanent(PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW, null))
    }

    private fun ch(id: String) = CachedChannelEntity(
        uid = "pl_$id", playlistId = "pl", streamId = id, number = 0, name = "ערוץ $id",
        categoryName = "", logoUrl = "", streamUrl = "", epgChannelId = ""
    )

    @Test
    fun failoverSkipsTriedSources() {
        val backups = listOf(ch("a"), ch("b"), ch("c"))
        assertEquals("b", StreamErrorPolicy.pickFailover(backups, setOf("main", "a"))?.streamId)
        assertNull(StreamErrorPolicy.pickFailover(backups, setOf("a", "b", "c")))
    }

    @Test
    fun backupsRankByMeasuredQuality() {
        val q = mapOf(
            "sd" to MeasuredQuality(720, 576, 25),
            "hd50" to MeasuredQuality(1280, 720, 50),
            "fhd" to MeasuredQuality(1920, 1080, 25)
        )
        val ranked = StreamQualityMemory.rankByMeasured(
            listOf(ch("sd"), ch("never1"), ch("hd50"), ch("never2"), ch("fhd")),
            streamIdOf = { it.streamId },
            measured = { q[it] }
        ).map { it.streamId }
        assertEquals(listOf("fhd", "hd50", "never1", "never2", "sd"), ranked)
    }
}

class StreamErrorReasonTest {
    @Test
    fun reasonsAreHebrewAndSpecific() {
        val bad = PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS
        assertTrue(StreamErrorPolicy.hebrewReason(bad, 404).contains("לא זמין"))
        assertTrue(StreamErrorPolicy.hebrewReason(bad, 403).contains("הרשאה"))
        assertTrue(StreamErrorPolicy.hebrewReason(bad, 502).contains("לא מגיב"))
        assertTrue(StreamErrorPolicy.hebrewReason(PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED, null).contains("נגן חיצוני"))
        assertFalse(StreamErrorPolicy.hebrewReason(PlaybackException.ERROR_CODE_UNSPECIFIED, null).contains("ERROR_CODE"))
    }
}
