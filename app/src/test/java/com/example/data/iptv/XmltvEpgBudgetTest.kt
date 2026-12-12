package com.example.data.iptv

import com.example.data.local.CachedChannelEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class XmltvEpgBudgetTest {

    private val fmt = SimpleDateFormat("yyyyMMddHHmmss Z", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }

    private fun channel(streamId: String, name: String, epgId: String) =
        CachedChannelEntity("u$streamId", "p", streamId, 1, name, "Documentary", "", "", epgId)

    /** A feed that lists all of channel A's programmes before channel B's, like most provider feeds. */
    private fun feed(aCount: Int, bCount: Int, descLength: Int = 10, startMinutesAgo: Long = 60): String {
        val start = System.currentTimeMillis() - startMinutesAgo * 60_000L
        val sb = StringBuilder("<tv>")
        sb.append("""<channel id="alpha.doc"><display-name>Alpha Docs</display-name></channel>""")
        sb.append("""<channel id="beta.doc"><display-name>Beta Docs</display-name></channel>""")
        fun prog(ch: String, i: Int) {
            val s = start + i * 10 * 60_000L
            sb.append("""<programme channel="$ch" start="${fmt.format(Date(s))}" stop="${fmt.format(Date(s + 10 * 60_000L))}">""")
            sb.append("<title>$ch $i</title><desc>${"x".repeat(descLength)}</desc></programme>")
        }
        repeat(aCount) { prog("alpha.doc", it) }
        repeat(bCount) { prog("beta.doc", it) }
        sb.append("</tv>")
        return sb.toString()
    }

    private val channels = listOf(
        channel("1", "Alpha Docs", "alpha.doc"),
        channel("2", "Beta Docs", "beta.doc")
    )

    @Test
    fun laterChannelsStillGetAGuideWhenTheFirstOneIsHuge() {
        val budget = MemoryBudget.NORMAL.copy(epgMaxPrograms = 100, epgMinPerChannel = 5, epgMaxPerChannel = 50)
        val parser = XmltvEpgParser(budget = budget)
        val rows = parser.parseStream("p", feed(aCount = 150, bCount = 20).byteInputStream(), channels)
        val byChannel = rows.groupingBy { it.channelEpgId }.eachCount()
        assertEquals(50, byChannel["1"])
        assertEquals(20, byChannel["2"])
    }

    @Test
    fun descriptionsAreCutToTheBudget() {
        val budget = MemoryBudget.LOW
        val parser = XmltvEpgParser(budget = budget)
        val rows = parser.parseStream("p", feed(aCount = 3, bCount = 3, descLength = 1000).byteInputStream(), channels)
        assertTrue(rows.isNotEmpty())
        assertTrue(rows.all { it.description.length == budget.epgDescMaxChars })
    }

    @Test
    fun aFullChannelKeepsWhatIsOnNowRatherThanThePast() {
        val budget = MemoryBudget.NORMAL.copy(epgMaxPrograms = 1_000, epgMinPerChannel = 1, epgMaxPerChannel = 10)
        val parser = XmltvEpgParser(budget = budget)
        // 3 hours of 10-minute programmes before now, then more after.
        val rows = parser.parseStream("p", feed(aCount = 60, bCount = 0, startMinutesAgo = 180).byteInputStream(), channels)
        val now = System.currentTimeMillis()
        assertEquals(10, rows.size)
        assertTrue(rows.all { it.endTimeMs >= now - 60_000L })
        assertTrue(rows.any { it.startTimeMs <= now && it.endTimeMs > now })
    }
}
