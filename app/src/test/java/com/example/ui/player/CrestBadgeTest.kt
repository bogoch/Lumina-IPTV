package com.example.ui.player

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.ObsidianSurfaceHighest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CrestBadgeTest {

    private fun contrast(a: Color, b: Color): Float {
        val x = a.luminance() + 0.05f
        val y = b.luminance() + 0.05f
        return maxOf(x, y) / minOf(x, y)
    }

    private fun assertReadable(club: Color) {
        for (panel in listOf(ObsidianSurface, ObsidianSurfaceElevated, ObsidianSurfaceHighest)) {
            val ratio = contrast(crestTextColor(club), crestFill(club).compositeOver(panel))
            assertTrue("contrast $ratio for $club", ratio >= 4.5f)
        }
    }

    // Club colours come from the data provider, so sweep the whole colour range, not a fixed table.
    @Test
    fun `initials are readable for any club colour`() {
        val steps = listOf(0, 51, 102, 153, 204, 255)
        for (r in steps) for (g in steps) for (b in steps) assertReadable(Color(r, g, b))
    }

    @Test
    fun `one word names get two letters`() {
        assertEquals("יו", crestInitials("יובנטוס"))
        assertEquals("הב", crestInitials("הפועל באר שבע"))
        assertEquals("צל", crestInitials("צ'לסי"))
        assertEquals("JUV", crestInitials("יובנטוס", "JUV"))
    }
}
