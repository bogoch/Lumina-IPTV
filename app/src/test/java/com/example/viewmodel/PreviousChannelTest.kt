package com.example.viewmodel

import com.example.data.cloud.MediaContentType
import com.example.data.local.CachedChannelEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Which channel "back to the previous channel" returns to. */
class PreviousChannelTest {

    private val channels = listOf("a", "a_backup", "b", "c").associateWith {
        CachedChannelEntity(it, "p", it, 1, it, "", "", "", "")
    }
    private val previous = PreviousChannel()
    private var active: PlaybackRequest? = null

    private fun request(id: String, type: MediaContentType = MediaContentType.LIVE, catchup: Boolean = false) =
        PlaybackRequest("p", id, type, id, "", "", "", isCatchup = catchup)

    private fun open(id: String, playlistId: String = "p") {
        previous.onOpen(active, playlistId, id) { channels[it] }
        active = request(id)
    }

    private fun close() {
        previous.onClose(active)
        active = null
    }

    private val id get() = previous.channel.value?.streamId

    @Test
    fun zapping_pingPongsBetweenTwoChannels() {
        open("a")
        assertNull(id)
        open("b")
        assertEquals("a", id)
        open("a")
        assertEquals("b", id)
    }

    @Test
    fun switchingToABackupSource_keepsThePreviousChannel() {
        open("b")
        open("a")
        previous.keepDuring { open("a_backup") }
        assertEquals("b", id)
        // And from there the ping-pong goes on with the source that works.
        open("b")
        assertEquals("a_backup", id)
    }

    @Test
    fun closingThePlayerAndOpeningAnotherChannel_remembersTheClosedOne() {
        open("a")
        close()
        open("b")
        assertEquals("a", id)
    }

    @Test
    fun reopeningTheSameChannel_keepsWhatWasBeforeIt() {
        open("a")
        open("b")
        close()
        open("b")
        assertEquals("a", id)
    }

    @Test
    fun aFilmOrAnArchiveProgrammeClosed_isNotAPreviousChannel() {
        active = request("a", MediaContentType.MOVIE)
        close()
        open("b")
        assertNull(id)
        active = request("catchup_a_1", catchup = true)
        close()
        open("c")
        assertNull(id)
    }

    @Test
    fun aChannelClosedOnAnotherProvider_doesNotCount() {
        open("a")
        close()
        open("b", playlistId = "other")
        assertNull(id)
    }

    @Test
    fun anArchiveReplayOfAnotherChannel_remembersTheChannelLeft() {
        open("c")
        open("a")
        // As a goal replay does: channel b's archive opens over a, then b goes back to live.
        previous.onOpen(active, "p", "b") { channels[it] }
        active = request("catchup_b_1", catchup = true)
        assertEquals("a", id)
        open("b")
        assertEquals("a", id)
    }

    @Test
    fun anArchiveProgrammeOfTheSameChannel_changesNothing() {
        open("b")
        open("a")
        previous.onOpen(active, "p", "a") { channels[it] }
        active = request("catchup_a_1", catchup = true)
        assertEquals("b", id)
    }

    @Test
    fun aChannelPickedFromTheSplitScreen_remembersWhatPlayedBeforeIt() {
        open("a")
        previous.onSplitScreen(active)
        active = null
        open("b")
        assertEquals("a", id)
        // Opened from a menu after the player was closed.
        close()
        previous.onSplitScreen(null)
        open("c")
        assertEquals("b", id)
    }
}
