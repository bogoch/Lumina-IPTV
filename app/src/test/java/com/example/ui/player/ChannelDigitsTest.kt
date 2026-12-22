package com.example.ui.player

import com.example.data.local.CachedChannelEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChannelDigitsTest {
    private fun channel(id: String, number: Int) = CachedChannelEntity(id, "p", id, number, id, "", "", "", "")
    private val shown = listOf(channel("a", 1), channel("c", 3), channel("d", 40))

    @Test
    fun theNumberComesFirstAndThenThePlace() {
        assertEquals("c", channelForDigits(3, shown, emptyList())?.streamId)
        assertEquals("c", channelForDigits(2, shown, emptyList())?.streamId)
        assertNull(channelForDigits(9, shown, emptyList()))
    }

    @Test
    fun aHiddenChannelsNumberDoesNotOpenAnotherChannel() {
        assertNull(channelForDigits(2, shown, listOf(channel("b", 2))))
        // Two channels can share a number; the one that is shown wins.
        assertEquals("a", channelForDigits(1, shown, listOf(channel("a2", 1)))?.streamId)
    }
}
