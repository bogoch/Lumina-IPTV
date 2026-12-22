package com.example.ui.screens

import com.example.data.local.CachedEpgEntity
import com.example.ui.components.Bidi
import com.example.ui.components.formatTimeRangeHm
import org.junit.Assert.assertEquals
import org.junit.Test

class MenuNowPlayingLineTest {

    private val prog = CachedEpgEntity(
        playlistId = "p", channelEpgId = "5", title = "Champions League", description = "",
        startTimeMs = 1_765_300_000_000L, endTimeMs = 1_765_307_200_000L
    )

    @Test
    fun `time comes before the title so only the title is cut`() {
        val time = formatTimeRangeHm(prog.startTimeMs, prog.endTimeMs)
        assertEquals("$time • ${Bidi.isolate("Champions League")}", menuNowPlayingLine(prog))
    }

    @Test
    fun `no stray bullet when the times are unknown`() {
        assertEquals(Bidi.isolate("Champions League"), menuNowPlayingLine(prog.copy(startTimeMs = 0L)))
    }
}
