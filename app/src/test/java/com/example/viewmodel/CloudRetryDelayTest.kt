package com.example.viewmodel

import org.junit.Assert.assertEquals
import org.junit.Test

class CloudRetryDelayTest {
    @Test
    fun backOffDoublesUpToOneMinute() {
        assertEquals(2_000L, cloudRetryDelayMs(0))
        assertEquals(4_000L, cloudRetryDelayMs(1))
        assertEquals(32_000L, cloudRetryDelayMs(4))
        assertEquals(60_000L, cloudRetryDelayMs(5))
        assertEquals(60_000L, cloudRetryDelayMs(40))
    }
}
