package com.example.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class UpNextLabelTest {
    @Test
    fun phoneShowsOnlyTheTime() {
        assertEquals("הבא \u206615:58\u2069", upNextLabel(isTv = false, startTime = "15:58", title = "האח הגדול"))
    }

    @Test
    fun tvShowsTheTitleToo() {
        assertEquals(
            "הבא \u206615:58\u2069  \u2068האח הגדול\u2069",
            upNextLabel(isTv = true, startTime = "15:58", title = "האח הגדול")
        )
    }
}
