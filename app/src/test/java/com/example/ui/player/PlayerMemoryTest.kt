package com.example.ui.player

import androidx.media3.common.C
import com.example.data.iptv.MemoryBudget
import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerMemoryTest {
    private fun cap(isTv: Boolean, budget: MemoryBudget, multi: Boolean) =
        PlayerMemory.targetBufferBytes(isTv, budget, isMultiView = multi)

    @Test
    fun tvAndWeakDevicesAreCapped() {
        assertEquals(PlayerMemory.SINGLE_BYTES, cap(isTv = true, MemoryBudget.NORMAL, multi = false))
        assertEquals(PlayerMemory.PANE_BYTES, cap(isTv = true, MemoryBudget.NORMAL, multi = true))
        assertEquals(PlayerMemory.SINGLE_BYTES, cap(isTv = false, MemoryBudget.LOW, multi = false))
        assertEquals(PlayerMemory.PANE_BYTES, cap(isTv = true, MemoryBudget.LOW, multi = true))
    }

    @Test
    fun aNormalPhoneKeepsThePlayersOwnLimit() {
        assertEquals(C.LENGTH_UNSET, cap(isTv = false, MemoryBudget.NORMAL, multi = false))
        assertEquals(C.LENGTH_UNSET, cap(isTv = false, MemoryBudget.NORMAL, multi = true))
    }
}
