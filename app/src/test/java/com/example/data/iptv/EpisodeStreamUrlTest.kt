package com.example.data.iptv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EpisodeStreamUrlTest {

    private fun refresh(savedUrl: String, id: String = "55", server: String = "new.example:8080/", user: String = " u2 ", pass: String = "p2") =
        XtreamClient.refreshEpisodeStreamUrl(savedUrl, id, server, user, pass)

    @Test
    fun savedLinkGetsTheCurrentAddressAndLogin() {
        assertEquals("http://new.example:8080/series/u2/p2/55.mkv", refresh("http://old.example/series/u1/p1/55.mkv"))
        assertEquals("http://new.example:8080/series/u2/p2/55.mp4", refresh("http://old.example/series/u1/p1/55.mp4?token=1"))
    }

    @Test
    fun unknownLinksAreLeftAlone() {
        assertNull(refresh("http://old.example/series/u1/p1/56.mkv"))
        assertNull(refresh("http://old.example/files/55.mkv"))
        assertNull(refresh("http://old.example/series/u1/p1/55"))
        assertNull(refresh(""))
        assertNull(refresh("http://old.example/series/u1/p1/55.mkv", server = ""))
        assertNull(refresh("http://old.example/series/u1/p1/55.mkv", pass = ""))
    }
}
