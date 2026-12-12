package com.example.data.iptv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class MemoryBudgetTest {

    @Test
    fun weakBoxesGetTheLowBudget() {
        assertSame(MemoryBudget.LOW, MemoryBudget.forMemoryClass(isLowRamDevice = true, memoryClassMb = 512))
        assertSame(MemoryBudget.LOW, MemoryBudget.forMemoryClass(isLowRamDevice = false, memoryClassMb = 128))
        assertSame(MemoryBudget.LOW, MemoryBudget.forMemoryClass(isLowRamDevice = false, memoryClassMb = 192))
        assertSame(MemoryBudget.NORMAL, MemoryBudget.forMemoryClass(isLowRamDevice = false, memoryClassMb = 256))
        assertSame(MemoryBudget.NORMAL, MemoryBudget.forMemoryClass(isLowRamDevice = false, memoryClassMb = 0))
    }

    @Test
    fun lowBudgetIsSmallerEverywhere() {
        val low = MemoryBudget.LOW
        val normal = MemoryBudget.NORMAL
        assertTrue(low.epgMaxPrograms < normal.epgMaxPrograms)
        assertTrue(low.epgWindowRowLimit < normal.epgWindowRowLimit)
        assertTrue(low.epgDescMaxChars < normal.epgDescMaxChars)
        assertTrue(low.israeliLookbackHours < normal.israeliLookbackHours)
    }

    @Test
    fun perChannelCapSharesTheBudgetFairly() {
        val b = MemoryBudget.NORMAL
        assertEquals(b.epgMaxPerChannel, b.perChannelCap(10))
        assertEquals(b.epgMaxPrograms / 1000, b.perChannelCap(1000))
        assertEquals(b.epgMinPerChannel, b.perChannelCap(100_000))
        assertEquals(b.epgMaxPerChannel, b.perChannelCap(0))
    }

    @Test
    fun trimKeepsWhatIsOnNowAndSoon() {
        val now = 1_000_000L
        // (start, end)
        val onNow = 900_000L to 1_100_000L
        val soon = 1_200_000L to 1_300_000L
        val farFuture = 9_000_000L to 9_100_000L
        val justEnded = 800_000L to 950_000L
        val longAgo = 10_000L to 20_000L
        val all = listOf(longAgo, farFuture, soon, onNow, justEnded)
        val kept = trimToBudget(all, now, 3, startOf = { it.first }, endOf = { it.second })
        assertEquals(setOf(onNow, soon, justEnded), kept.toSet())
        assertSame(all, trimToBudget(all, now, 10, { it.first }, { it.second }))
    }
}
