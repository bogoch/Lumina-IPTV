package com.example.data.iptv

import org.junit.Assert.assertEquals
import org.junit.Test

class M3uParserLiveOnlyTest {

    private val playlist = """
        #EXTM3U url-tvg="http://epg.example/guide.xml"
        #EXTINF:-1 tvg-id="sport5" group-title="Sports",Sport 5
        http://host.example/live/u/p/1.m3u8
        #EXTINF:-1 group-title="Movies",Some Movie
        http://host.example/movie/u/p/2.mp4
        #EXTINF:-1 group-title="Series",Some Show S01E01
        http://host.example/series/u/p/3.mkv
        #EXTINF:-1 group-title="News",Channel 12
        http://host.example/live/u/p/4.m3u8
    """.trimIndent()

    private fun parse(liveOnly: Boolean) =
        M3uParser().parseInputStream("pl", playlist.byteInputStream(), liveOnly)

    @Test
    fun `full mode keeps channels, movies and series`() {
        val result = parse(liveOnly = false)
        assertEquals(listOf("Sport 5", "Channel 12"), result.channels.map { it.name })
        assertEquals(1, result.vod.size)
        assertEquals(1, result.series.size)
        assertEquals("http://epg.example/guide.xml", result.discoveredEpgUrl)
    }

    @Test
    fun `live only skips movies and series but keeps channel numbering and EPG link`() {
        val result = parse(liveOnly = true)
        assertEquals(listOf("Sport 5", "Channel 12"), result.channels.map { it.name })
        // Same ids as in full mode, so favourites and history keep matching after switching.
        assertEquals(listOf("m3u_s1", "m3u_s4"), result.channels.map { it.streamId })
        assertEquals(0, result.vod.size)
        assertEquals(0, result.series.size)
        assertEquals("http://epg.example/guide.xml", result.discoveredEpgUrl)
    }

    @Test
    fun `ids stay the same when the provider adds an entry at the top`() {
        val before = parse(liveOnly = false).channels.associate { it.name to it.streamId }
        val withNewTop = "#EXTM3U\n#EXTINF:-1 group-title=\"News\",New Channel\nhttp://host.example/live/u/p/99.m3u8\n" +
            playlist.substringAfter("\n")
        val after = M3uParser().parseInputStream("pl", withNewTop.byteInputStream(), false)
            .channels.associate { it.name to it.streamId }
        assertEquals(before["Sport 5"], after["Sport 5"])
        assertEquals(before["Channel 12"], after["Channel 12"])
    }

    @Test
    fun `plain links get a login-free hash and duplicates get distinct keys`() {
        val used = HashSet<String>()
        val a = M3uParser.stableItemKey("http://u:p@cdn.example/hls/sport.m3u8", "s", "Sport", used)
        val b = M3uParser.stableItemKey("http://u:p@cdn.example/hls/sport.m3u8", "s", "Sport", used)
        val c = M3uParser.stableItemKey("http://other:pw@cdn.example/hls/sport.m3u8", "s", "Sport", HashSet())
        assertEquals(a, c)
        assertEquals("${a}_2", b)
    }

    @Test
    fun `live and movie with the same id and generic trailing numbers get different keys`() {
        val used = HashSet<String>()
        val live = M3uParser.stableItemKey("http://h/live/u/p/500.ts", "", "A", used)
        val movie = M3uParser.stableItemKey("http://h/movie/u/p/500.mp4", "", "B", used)
        val ch5 = M3uParser.stableItemKey("http://cdn/ch5/1080.m3u8", "", "C", used)
        val ch6 = M3uParser.stableItemKey("http://cdn/ch6/1080.m3u8", "", "D", used)
        assertEquals("m3u_s500", live)
        assertEquals("m3u_v500", movie)
        assertEquals(false, ch5 == ch6)
        assertEquals(false, ch5.endsWith("_2") || ch6.endsWith("_2"))
    }

    @Test
    fun `m3u_plus live links without live in the path use the stream id, not a login hash`() {
        val a = M3uParser.stableItemKey("http://host:8080/user/pass/1234", "", "A", HashSet())
        val b = M3uParser.stableItemKey("http://host:8080/user/newpass/1234.ts", "", "A", HashSet())
        assertEquals("m3u_s1234", a)
        assertEquals(a, b)
    }
}
