package com.example.viewmodel

import com.example.data.local.CachedChannelEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ZapNavigatorTest {
    private fun ch(id: String) = CachedChannelEntity(
        uid = id, playlistId = "pl", streamId = id, number = 0, name = id,
        categoryName = "", logoUrl = "", streamUrl = "", epgChannelId = ""
    )

    private val list = listOf(ch("a"), ch("b"), ch("c"))

    @Test
    fun movesAndWraps() {
        assertEquals("b", ZapNavigator.next(list, "a", 1)?.streamId)
        assertEquals("a", ZapNavigator.next(list, "c", 1)?.streamId)
        assertEquals("c", ZapNavigator.next(list, "a", -1)?.streamId)
        assertEquals("b", ZapNavigator.next(list, "b", 3)?.streamId)
    }

    @Test
    fun threeQuickPressesLandThreeAhead() {
        // The view model chains presses from the preview, not from the playing channel.
        var at = "a"
        repeat(3) { at = ZapNavigator.next(list, at, 1)!!.streamId }
        assertEquals("a", at)
    }

    @Test
    fun unknownStartGoesToFirstAndEmptyListIsNull() {
        assertEquals("a", ZapNavigator.next(list, "zz", 1)?.streamId)
        assertNull(ZapNavigator.next(emptyList(), "a", 1))
    }
}
