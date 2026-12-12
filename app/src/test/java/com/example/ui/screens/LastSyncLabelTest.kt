package com.example.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LastSyncLabelTest {
    @Test
    fun showsNeverSyncedAndAFormattedTime() {
        assertEquals("עדיין לא בוצע סנכרון במכשיר הזה", lastSyncLabel(0L))
        val label = lastSyncLabel(1_765_000_000_000L)
        assertTrue(label.startsWith("סנכרון אחרון: "))
        assertTrue(Regex("""\d{2}/\d{2}/\d{4} \d{2}:\d{2}$""").containsMatchIn(label))
    }
}
