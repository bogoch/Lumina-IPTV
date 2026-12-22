package com.example.viewmodel

import com.example.data.local.CachedChannelEntity
import com.example.data.local.CachedEpgEntity
import com.example.data.local.MeasuredQuality
import org.junit.Assert.assertEquals
import org.junit.Test

class EpgSearchTest {
    private val now = 1_800_000_000_000L
    private val hour = 3_600_000L

    private fun channel(id: String, name: String, epgId: String = "") =
        CachedChannelEntity("u$id", "p", id, 0, name, "", "", "", epgId)

    private fun programme(title: String, startsIn: Long = -hour, key: String = "k") =
        CachedEpgEntity(0, "p", key, title, "", now + startsIn, now + startsIn + 2 * hour)

    private fun ids(hits: List<EpgSearchHit>) = hits.map { it.channel.streamId }

    @Test
    fun oneProgrammeOncePerChannel_notPerQuality() {
        val channels = listOf(
            channel("1", "IL: Sport 5 HD", "sport5.il"),
            channel("2", "IL: Sport 5 FHD", "sport5.il"),
            channel("3", "Sport 5 4K"), // no guide id: the same cleaned name
            channel("4", "Sport 5 Plus HD", "sport5plus.il")
        )
        val epg = mapOf(
            "sport5.il" to listOf(programme("דרבי"), programme("דרבי", 3 * hour)),
            "3" to listOf(programme("דרבי")),
            "sport5plus.il" to listOf(programme("דרבי"))
        )
        val hits = EpgSearch.find(channels, epg, " דרבי ", now)
        assertEquals("a repeat later and another channel stay", listOf("1", "4", "1"), ids(hits))
        assertEquals(listOf(true, true, false), hits.map { it.isLiveNow })
    }

    @Test
    fun theFavouriteFeedIsShown_orElseTheBestMeasured() {
        val channels = listOf("HD", "FHD", "4K").mapIndexed { i, q -> channel("$i", "Kan 11 $q", "kan11") }
        val epg = mapOf("kan11" to listOf(programme("חדשות")))
        val measured = mapOf("0" to MeasuredQuality(720, 576), "2" to MeasuredQuality(1920, 1080))
        assertEquals(listOf("2"), ids(EpgSearch.find(channels, epg, "חדשות", now, measured = measured)))
        assertEquals(listOf("0"), ids(EpgSearch.find(channels, epg, "חדשות", now, { it == "0" }, measured)))
        assertEquals("nothing known: the provider's order", listOf("0"), ids(EpgSearch.find(channels, epg, "חדשות", now)))
    }

    @Test
    fun manyFeedsOfOneChannelLeaveRoomForOthers() {
        val channels = List(60) { channel("$it", "News HD", "news") } + channel("x", "Kids", "kids")
        val epg = mapOf("news" to listOf(programme("סרט")), "kids" to listOf(programme("סרט", hour)))
        assertEquals(listOf("0", "x"), ids(EpgSearch.find(channels, epg, "סרט", now)))
        assertEquals("at most 40", 40, EpgSearch.find(List(60) { channel("$it", "Ch $it", "c$it") },
            (0 until 60).associate { "c$it" to listOf(programme("סרט")) }, "סרט", now).size)
    }
}
