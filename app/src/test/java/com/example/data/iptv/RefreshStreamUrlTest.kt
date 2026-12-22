package com.example.data.iptv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RefreshStreamUrlTest {

    private fun refresh(savedUrl: String, id: String = "55", server: String = "new.example:8080/", user: String = " u2 ", pass: String = "p2", kind: String = "series") =
        XtreamClient.refreshStreamUrl(kind, savedUrl, id, server, user, pass)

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

    @Test
    fun movieLinkGetsTheCurrentAddressAndLogin() {
        fun movie(savedUrl: String) = refresh(savedUrl, kind = "movie")
        assertEquals("http://new.example:8080/movie/u2/p2/55.mkv", movie("http://old.example/movie/u1/p1/55.mkv"))
        // Only the password changed.
        assertEquals("http://new.example:8080/movie/u2/p2/55.mp4", movie("http://new.example:8080/movie/u2/old/55.mp4"))
        assertNull(movie("http://old.example/movie/u1/p1/56.mkv"))
        assertNull(movie("http://old.example/files/55.mkv"))
        assertNull(movie("http://old.example/series/u1/p1/55.mkv"))
    }
}
