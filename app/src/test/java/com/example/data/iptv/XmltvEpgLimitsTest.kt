package com.example.data.iptv

import com.example.data.local.CachedChannelEntity
import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class XmltvEpgLimitsTest {

    private val fmt = SimpleDateFormat("yyyyMMddHHmmss Z", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
    private val channels = listOf(CachedChannelEntity("u1", "p", "1", 1, "Alpha Docs", "Documentary", "", "", "alpha.doc"))

    private fun feed(prolog: String = "", title: String = "News", desc: String = "Text", programmes: Int = 1): String {
        val now = System.currentTimeMillis()
        return buildString {
            append(prolog).append("""<tv><channel id="alpha.doc"><display-name>Alpha Docs</display-name></channel>""")
            repeat(programmes) { i ->
                val start = now + i * 600_000L
                append("""<programme channel="alpha.doc" start="${fmt.format(Date(start))}" stop="${fmt.format(Date(start + 600_000L))}">""")
                append("<title>$title</title><desc>$desc</desc></programme>")
            }
            append("</tv>")
        }
    }

    private fun parse(xml: String, parser: XmltvEpgParser = XmltvEpgParser()) =
        parser.parseStream("p", xml.byteInputStream(), channels)

    @Test
    fun feedWithAPlainDoctypeStillParses() {
        val prolog = """<?xml version="1.0" encoding="UTF-8"?>${"\n"}<!DOCTYPE tv SYSTEM "xmltv.dtd">${"\n"}"""
        val rows = parse(feed(prolog, title = "Tom &amp; Jerry &#33;"))
        assertEquals(listOf("Tom & Jerry !"), rows.map { it.title })
    }

    @Test
    fun entitiesDeclaredInsideAFeedAreNotExpanded() {
        val rows = runCatching {
            parse(feed("""<!DOCTYPE tv [<!ENTITY name "EXPANDED">]>""", desc = "&name;"))
        }.getOrDefault(emptyList())
        assertTrue(rows.none { it.description.contains("EXPANDED") })
    }

    @Test
    fun feedOverTheSizeLimitIsRefused() {
        val xml = feed(programmes = 50)
        assertThrows(IOException::class.java) { parse(xml, XmltvEpgParser(maxFeedBytes = 2_000)) }
        assertTrue(parse(xml, XmltvEpgParser(maxFeedBytes = xml.toByteArray().size.toLong())).isNotEmpty())
    }

    @Test
    fun endlessTextInOneElementIsRefused() {
        val xml = feed(desc = "x".repeat(FeedLimitInputStream.MAX_TEXT_RUN + 1), programmes = 1)
        assertThrows(IOException::class.java) { parse(xml) }
    }

    @Test
    fun parsingStopsWhenTheSyncIsCancelled() {
        var checks = 0
        assertThrows(CancellationException::class.java) {
            XmltvEpgParser().parseStream("p", feed(programmes = 200).byteInputStream(), channels) {
                if (++checks == 2) throw CancellationException("stop")
            }
        }
        assertEquals(2, checks)
    }
}
