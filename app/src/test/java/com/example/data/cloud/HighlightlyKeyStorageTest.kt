package com.example.data.cloud

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HighlightlyKeyStorageTest {

    private val keyEntry = PlaylistProfile.HIGHLIGHTLY_KEY_PREFIX + "K1"
    private val favEntry = PlaylistProfile.FAV_ORDER_PREFIX + "123"

    @Test
    fun `key entry is hidden from pinned categories and favourite order`() {
        val pl = PlaylistProfile(pinnedCategories = listOf(keyEntry, "Sport", favEntry))
        assertEquals(listOf("Sport"), pl.realPinnedCategories)
        assertEquals(listOf("123"), pl.cloudFavoriteOrder)
        assertEquals("K1", pl.cloudHighlightlyKey)
    }

    @Test
    fun `playlist without an entry has no account key`() {
        assertNull(PlaylistProfile(pinnedCategories = listOf("Sport")).cloudHighlightlyKey)
    }

    @Test
    fun `deleted key is an empty entry, not a missing one`() {
        val pl = PlaylistProfile(pinnedCategories = listOf(PlaylistProfile.HIGHLIGHTLY_KEY_PREFIX))
        assertEquals("", pl.cloudHighlightlyKey)
    }

    @Test
    fun `category edits keep the key entry`() {
        val pl = PlaylistProfile(pinnedCategories = listOf(keyEntry, "Sport", favEntry))
        val updated = pl.encodePinnedKeepingSettings(listOf("News", "Sport"), pl.cloudFavoriteOrder)
        assertEquals(listOf(keyEntry, "News", "Sport", favEntry), updated)
    }

    @Test
    fun `withHighlightlyKey replaces the old entry and keeps the rest`() {
        val updated = PlaylistProfile.withHighlightlyKey(listOf("Sport", keyEntry, favEntry), " K2 ")
        assertEquals(listOf(PlaylistProfile.HIGHLIGHTLY_KEY_PREFIX + "K2", "Sport", favEntry), updated)
    }

    @Test
    fun `lists stay within the 200 entries the rules allow`() {
        val pinned = (1..80).map { "c$it" }
        val favs = (1..150).map { "f$it" }
        val encoded = PlaylistProfile.encodePinnedAndFavOrder(pinned, favs, "K1")
        assertEquals(PlaylistProfile.MAX_PINNED_ENTRIES, encoded.size)
        assertEquals(keyEntry, encoded.first())
        assertTrue(PlaylistProfile.withHighlightlyKey(encoded, "K2").size <= PlaylistProfile.MAX_PINNED_ENTRIES)
    }

    @Test
    fun `active playlist key wins, then any playlist that has one`() {
        val a = PlaylistProfile(id = "a", active = false, pinnedCategories = listOf(keyEntry))
        val b = PlaylistProfile(id = "b", active = true, pinnedCategories = listOf(PlaylistProfile.HIGHLIGHTLY_KEY_PREFIX + "K2"))
        val c = PlaylistProfile(id = "c", active = true)
        assertEquals(CloudAppSettings("K2"), accountHighlightlyKey(listOf(a, b)))
        assertEquals(CloudAppSettings("K1"), accountHighlightlyKey(listOf(a, c)))
        assertNull(accountHighlightlyKey(listOf(c)))
    }
}
