package com.example.data.iptv

import com.example.data.local.CachedChannelEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChannelClassificationCacheTest {

    private fun ch(name: String, cat: String = "") = CachedChannelEntity(
        uid = "p_live_$name", playlistId = "p", streamId = name, number = 1, name = name,
        categoryName = cat, logoUrl = "", streamUrl = "http://x/$name", epgChannelId = ""
    )

    @Test
    fun `cached bucket answers match the first answer`() {
        val first = IsraeliChannelDictionary.resolveCanonicalBucket("IL: Sport 1 HD", "Israel")
        repeat(3) { assertEquals(first, IsraeliChannelDictionary.resolveCanonicalBucket("IL: Sport 1 HD", "Israel")) }
        assertEquals("il_sport1", first)
        assertEquals(null, IsraeliChannelDictionary.resolveCanonicalBucket("Random Cooking FR", "France"))
        assertEquals(null, IsraeliChannelDictionary.resolveCanonicalBucket("Random Cooking FR", "France"))
    }

    @Test
    fun `Israeli-feed flag is part of the cache key`() {
        // "ONE" needs Israeli context: without it there is no bucket, with the flag there is.
        val plain = IsraeliChannelDictionary.resolveCanonicalBucket("ONE", "")
        val israeli = IsraeliChannelDictionary.resolveCanonicalBucket("ONE", "", assumeIsraeliFeed = true)
        assertEquals(null, plain)
        assertEquals("il_one1", israeli)
    }

    @Test
    fun `sports channel answer is stable when cached`() {
        assertTrue(SportsMatchDetector.isSportsChannel(ch("beIN Sports 1")))
        assertTrue(SportsMatchDetector.isSportsChannel(ch("beIN Sports 1")))
        assertFalse(SportsMatchDetector.isSportsChannel(ch("Cartoon Kids", "Kids")))
        assertFalse(SportsMatchDetector.isSportsChannel(ch("Cartoon Kids", "Kids")))
    }

    @Test
    fun `classifying a big catalog twice is fast the second time`() {
        val channels = (1..20_000).map { ch("Channel $it Sport ${it % 7}", "Cat ${it % 50}") }
        channels.forEach { IsraeliChannelDictionary.isCharltonSportChannel(it.name, it.categoryName) }
        val start = System.nanoTime()
        channels.forEach { IsraeliChannelDictionary.isCharltonSportChannel(it.name, it.categoryName) }
        val ms = (System.nanoTime() - start) / 1_000_000
        assertTrue("second pass took $ms ms", ms < 1_000)
    }
}
