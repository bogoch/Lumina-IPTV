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
        assertEquals(listOf("m3u_1", "m3u_4"), result.channels.map { it.streamId })
        assertEquals(0, result.vod.size)
        assertEquals(0, result.series.size)
        assertEquals("http://epg.example/guide.xml", result.discoveredEpgUrl)
    }
}
