package com.example.ui.screens

import com.example.data.football.HighlightlyUsage
import org.junit.Assert.assertEquals
import org.junit.Test

class HighlightlyUsageTextTest {
    @Test
    fun usageLines() {
        assertEquals("נשארו היום 63 מתוך 100 בקשות", highlightlyUsageText(true, HighlightlyUsage(100, 63, 1L, HighlightlyUsage.Status.OK)))
        assertEquals("נגמרו הבקשות להיום. מחר המכסה מתחדשת", highlightlyUsageText(true, HighlightlyUsage(100, 0, 1L, HighlightlyUsage.Status.EXHAUSTED)))
        assertEquals("בלי מפתח: ליגת העל תציג משחקים ותוצאות סיום בלבד", highlightlyUsageText(false, HighlightlyUsage()))
    }
}
