package com.example.ui.player

import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorInput
import androidx.media3.extractor.ExtractorOutput
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.PositionHolder
import androidx.media3.extractor.SeekMap
import androidx.media3.extractor.SeekPoint
import androidx.media3.extractor.TrackOutput
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The provider's archive as a stream that can always be moved around in. While a match is still on
 * the provider may not say how long the recording is, and then the player refuses any jump, even to
 * a place it already holds in memory. Here such a stream counts as one that can be jumped in: by
 * what is held in memory, or by going back to its beginning.
 */
@UnstableApi
internal class ArchiveExtractors : ExtractorsFactory {
    /** The provider lets the player ask for the middle of the recording that is loaded now. */
    @Volatile var canJump = false
        private set

    /** Off: the player asks only for the whole recording, from its beginning. */
    @Volatile private var trustsProvider = true

    fun onNewStream(trustProvider: Boolean) {
        canJump = false
        trustsProvider = trustProvider
    }

    override fun createExtractors(): Array<Extractor> =
        DefaultExtractorsFactory().createExtractors().map { SeekableArchive(it) }.toTypedArray()

    private inner class SeekableArchive(private val real: Extractor) : Extractor by real {
        private var out: ExtractorOutput? = null
        @Volatile private var lastSampleUs = 0L
        private var isPretending = false

        override fun getUnderlyingImplementation(): Extractor = real.underlyingImplementation

        override fun init(output: ExtractorOutput) {
            out = output
            real.init(object : ExtractorOutput by output {
                override fun track(id: Int, type: Int): TrackOutput {
                    val track = output.track(id, type)
                    return object : TrackOutput by track {
                        override fun sampleMetadata(timeUs: Long, flags: Int, size: Int, offset: Int, cryptoData: TrackOutput.CryptoData?) {
                            if (timeUs > lastSampleUs) lastSampleUs = timeUs
                            track.sampleMetadata(timeUs, flags, size, offset, cryptoData)
                        }
                    }
                }

                override fun seekMap(seekMap: SeekMap) {
                    isPretending = !seekMap.isSeekable || !trustsProvider
                    canJump = !isPretending
                    output.seekMap(if (isPretending) FromTheStart(LONGEST_US) else seekMap)
                }
            })
        }

        override fun read(input: ExtractorInput, seekPosition: PositionHolder): Int {
            // Knowing the length, it would look at the end of the recording first.
            val result = real.read(if (trustsProvider) input else unmeasured(input), seekPosition)
            // Now its real length is known: the player ends there and not hours later.
            if (result == Extractor.RESULT_END_OF_INPUT && isPretending && lastSampleUs > 0L) {
                isPretending = false
                out?.seekMap(FromTheStart(lastSampleUs))
            }
            return result
        }
    }

    private fun unmeasured(input: ExtractorInput) = object : ExtractorInput by input {
        override fun getLength() = C.LENGTH_UNSET.toLong()
    }

    /** Any place can be reached, by reading from the beginning. */
    private class FromTheStart(private val lengthUs: Long) : SeekMap {
        override fun isSeekable() = true
        override fun getDurationUs() = lengthUs
        override fun getSeekPoints(timeUs: Long) = SeekMap.SeekPoints(SeekPoint.START)
    }

    private companion object {
        /** The longest archive link there is: 360 minutes. */
        const val LONGEST_US = 6 * 60 * 60 * C.MICROS_PER_SECOND
    }
}

/** Moves [player] inside one archive recording at a time, with one connection to the provider. */
@OptIn(UnstableApi::class)
internal class ArchiveStream(private val player: Player, private val archive: ArchiveExtractors) {
    /** The player still holds what comes after this. */
    private var heldFromMs = 0L
    /** The provider announced that parts can be asked for, and then refused one. */
    private var refusesParts = false
    /** A jump back left what is held after all, and only opening the recording anew is quick. */
    private var isLost = false

    /** Opens [url] at [positionMs]. False when it could not. When the provider is slow it may begin a little earlier. */
    suspend fun open(url: String, positionMs: Long): Boolean {
        player.playWhenReady = false
        if (url.isBlank()) return false
        repeat(LOAD_TRIES) { attempt ->
            player.stop()
            player.clearMediaItems()
            if (attempt > 0) delay(RETRY_PAUSE_MS)
            archive.onNewStream(trustProvider = attempt == 0 && !refusesParts)
            heldFromMs = 0L
            isLost = false
            player.setMediaItem(MediaItem.fromUri(url))
            player.prepare()
            if (awaitReady()) {
                if (positionMs < MIN_SKIP_MS || moveTo(positionMs)) return true
                if (archive.canJump) refusesParts = true
            }
        }
        player.stop()
        return false
    }

    /** Whether going to [positionMs] shows a picture right away. */
    fun isAtHand(positionMs: Long): Boolean {
        note()
        return archive.canJump || !isLost && positionMs in heldFromMs..(player.bufferedPosition - EDGE_MS)
    }

    /** Goes to [positionMs]. False when that place is behind what is held, or the stream broke off. */
    suspend fun moveTo(positionMs: Long): Boolean {
        if (isAtHand(positionMs)) {
            jump(positionMs)
            return hasLanded() && awaitReady()
        }
        if (isLost || positionMs < player.currentPosition) return false
        // Forward in steps through what arrives. One jump past it would ask the provider again.
        val isThere = withTimeoutOrNull(WALK_TIMEOUT_MS) {
            while (player.currentPosition < positionMs && isAlive()) {
                val reached = minOf(positionMs, player.bufferedPosition - EDGE_MS)
                val step = reached - player.currentPosition
                // The recording ends before that place.
                if (step <= 0 && !player.isLoading && player.playbackState == Player.STATE_READY) return@withTimeoutOrNull false
                if (reached == positionMs || step >= STEP_MS || (step > 0 && !player.isLoading)) jump(reached) else delay(50L)
            }
            true
        }
        return isThere != false && awaitReady()
    }

    /** Remembers what was already let go of. Must be called now and then during playback. */
    fun note() {
        heldFromMs = maxOf(heldFromMs, player.currentPosition - HELD_BEHIND_MS)
    }

    fun jump(positionMs: Long) {
        note()
        player.seekTo(positionMs)
        note()
    }

    /**
     * Call after [jump]. False when the place was not held any more: on a device with little memory
     * the player gives up what was watched to load on, and would now read from the beginning.
     */
    suspend fun hasLanded(): Boolean {
        if (archive.canJump) return true
        val until = SystemClock.elapsedRealtime() + LANDING_MS
        while (isAlive() && player.playbackState != Player.STATE_READY) {
            if (SystemClock.elapsedRealtime() >= until) {
                isLost = true
                return false
            }
            delay(50L)
        }
        return true
    }

    private fun isAlive() = player.playerError == null && player.playbackState != Player.STATE_ENDED && player.playbackState != Player.STATE_IDLE

    private suspend fun awaitReady(): Boolean {
        val until = SystemClock.elapsedRealtime() + LOAD_TIMEOUT_MS
        while (SystemClock.elapsedRealtime() < until) {
            if (!isAlive()) return false
            if (player.playbackState == Player.STATE_READY) return true
            delay(50L)
        }
        return false
    }

    companion object {
        /** How much watched picture the player keeps, for going back at once. */
        const val HELD_BEHIND_MS = 20_000L

        private const val LOAD_TIMEOUT_MS = 25_000L
        private const val LOAD_TRIES = 2
        /** Before asking again: the provider may still count the last connection. */
        private const val RETRY_PAUSE_MS = 1_500L
        /** A jump shorter than this costs more waiting than it saves. */
        private const val MIN_SKIP_MS = 3_000L
        private const val LANDING_MS = 1_500L
        private const val STEP_MS = 5_000L
        /** After this, better a longer build-up than more waiting. */
        private const val WALK_TIMEOUT_MS = 15_000L
        /** The very end of what has arrived may miss a sound or a picture. */
        private const val EDGE_MS = 500L
    }
}
