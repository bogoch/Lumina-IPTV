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

    // "x" (a backup of "b") lives in another category; the zap list is a, b, c.
    private val all = listOf(ch("k"), ch("a"), ch("b"), ch("c"), ch("w"), ch("x"), ch("y"))

    private fun zap(context: List<CachedChannelEntity>, playing: String, anchor: String?, delta: Int) =
        ZapNavigator.next(context, all, playing, anchor, delta)?.streamId

    @Test
    fun afterFailoverZappingGoesOnFromTheChosenChannel() {
        assertEquals("c", zap(list, playing = "x", anchor = "b", delta = 1))
        assertEquals("a", zap(list, playing = "x", anchor = "b", delta = -1))
        // Also when the whole catalog is the zap list.
        assertEquals("c", zap(all, playing = "x", anchor = "b", delta = 1))
    }

    @Test
    fun aBackupNextToTheChosenChannelIsSkipped() {
        // "b" failed over to "c", its neighbour: down must not land on what is already playing.
        assertEquals("w", zap(all, playing = "c", anchor = "b", delta = 1))
        assertEquals("a", zap(all, playing = "c", anchor = "b", delta = -1))
        assertEquals("k", zap(all, playing = "a", anchor = "b", delta = -1))
    }

    @Test
    fun aChannelOutsideTheListZapsAmongAllChannels() {
        assertEquals("y", zap(list, playing = "x", anchor = null, delta = 1))
        assertEquals("w", zap(list, playing = "x", anchor = null, delta = -1))
        assertEquals("c", zap(list, playing = "b", anchor = null, delta = 1))
        assertEquals("a", zap(list, playing = "gone", anchor = null, delta = 1))
    }

    @Test
    fun aChainOfBackupsKeepsTheFirstChannel() {
        val first = ZapNavigator.anchorAfterSwitch(null, playingId = "b", backupId = "x")
        assertEquals("b", first?.chosenFor("x"))
        assertNull(first?.chosenFor("c"))
        val second = ZapNavigator.anchorAfterSwitch(first, playingId = "x", backupId = "y")
        assertEquals("b", second?.chosenFor("y"))
        // Back on the chosen channel: nothing to remember.
        assertNull(ZapNavigator.anchorAfterSwitch(second, playingId = "y", backupId = "b"))
    }

    @Test
    fun returningToLiveKeepsTheListOnlyWhenTheChannelIsInIt() {
        assertEquals(list, ZapNavigator.contextFor(list, "b"))
        assertNull(ZapNavigator.contextFor(list, "x"))
        assertNull(ZapNavigator.contextFor(null, "b"))
    }
}
