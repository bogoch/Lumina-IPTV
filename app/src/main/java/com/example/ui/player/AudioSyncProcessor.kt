package com.example.ui.player

import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.example.ui.components.luminaInteractive
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.ElectricSapphire
import com.example.ui.theme.ObsidianCanvas
import com.example.ui.theme.ObsidianGlassBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.ObsidianSurfaceHighest
import com.example.ui.theme.PlatinumText
import com.example.ui.theme.SlateMutedText
import java.nio.ByteBuffer
import kotlin.math.min

/**
 * Real-time PCM ring-buffer AudioProcessor for Media3/ExoPlayer that applies
 * user-configurable audio delay (0ms..+2000ms) to fix IPTV lip-sync drift.
 */
@OptIn(UnstableApi::class)
class AudioSyncProcessor : BaseAudioProcessor() {

    @Volatile
    var delayMs: Int = 0
        set(value) {
            field = value.coerceIn(0, 2000)
        }

    private var ringBuffer: ByteArray = ByteArray(0)
    private var ringCapacity: Int = 0
    private var writePos: Int = 0
    private var readPos: Int = 0
    private var bufferedBytes: Int = 0
    private var activeDelayBytes: Int = 0
    private var bytesPerMs: Int = 0

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT ||
            inputAudioFormat.sampleRate <= 0 ||
            inputAudioFormat.channelCount <= 0
        ) {
            return AudioFormat.NOT_SET
        }
        val frameSize = inputAudioFormat.bytesPerFrame.coerceAtLeast(2)
        bytesPerMs = ((inputAudioFormat.sampleRate * frameSize) / 1000).coerceAtLeast(frameSize)
        val maxBufferBytes = bytesPerMs * 2100 + frameSize * 8
        ringBuffer = ByteArray(maxBufferBytes)
        ringCapacity = maxBufferBytes
        resetRing()
        return inputAudioFormat
    }

    private fun resetRing() {
        writePos = 0
        readPos = 0
        bufferedBytes = 0
        activeDelayBytes = 0
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining <= 0) return

        val desiredDelayMs = delayMs
        if (desiredDelayMs <= 0 || ringCapacity == 0 || bytesPerMs == 0) {
            // Passthrough with zero latency when offset is 0ms
            if (bufferedBytes > 0) resetRing()
            val out = replaceOutputBuffer(remaining)
            out.put(inputBuffer)
            out.flip()
            return
        }

        val frameSize = inputAudioFormat.bytesPerFrame.coerceAtLeast(2)
        val targetDelayBytes = ((desiredDelayMs * bytesPerMs) / frameSize) * frameSize
        val clampedTarget = min(targetDelayBytes, ringCapacity - frameSize * 2)

        // If user lowered delay, drop oldest excess buffered samples cleanly
        if (bufferedBytes > clampedTarget + remaining) {
            val excess = ((bufferedBytes - clampedTarget) / frameSize) * frameSize
            readPos = (readPos + excess) % ringCapacity
            bufferedBytes -= excess
        }

        // Write incoming PCM bytes into ring buffer
        var toWrite = remaining
        while (toWrite > 0) {
            if (bufferedBytes >= ringCapacity) {
                // Prevent overflow by advancing read pointer by one frame
                readPos = (readPos + frameSize) % ringCapacity
                bufferedBytes -= frameSize
            }
            val spaceToEnd = ringCapacity - writePos
            val chunk = min(toWrite, min(spaceToEnd, ringCapacity - bufferedBytes))
            if (chunk <= 0) break
            inputBuffer.get(ringBuffer, writePos, chunk)
            writePos = (writePos + chunk) % ringCapacity
            bufferedBytes += chunk
            toWrite -= chunk
        }

        val out = replaceOutputBuffer(remaining)
        var toEmit = remaining
        // Output silence while filling up the requested delay buffer
        while (toEmit > 0 && bufferedBytes <= clampedTarget) {
            val zeroChunk = min(toEmit, clampedTarget - bufferedBytes + frameSize)
            val alignedZero = min(toEmit, (zeroChunk / frameSize).coerceAtLeast(1) * frameSize)
            repeat(alignedZero) { out.put(0) }
            toEmit -= alignedZero
            break
        }

        // Emit delayed PCM bytes from ring buffer
        while (toEmit > 0 && bufferedBytes > clampedTarget) {
            val available = bufferedBytes - clampedTarget
            val chunk = min(toEmit, min(available, ringCapacity - readPos))
            if (chunk <= 0) break
            out.put(ringBuffer, readPos, chunk)
            readPos = (readPos + chunk) % ringCapacity
            bufferedBytes -= chunk
            toEmit -= chunk
        }

        // Pad any remaining bytes with silence to preserve frame alignment
        while (toEmit > 0) {
            out.put(0)
            toEmit--
        }
        out.flip()
    }

    override fun onFlush() {
        resetRing()
    }

    override fun onReset() {
        ringBuffer = ByteArray(0)
        ringCapacity = 0
        resetRing()
    }
}

@Composable
fun AudioSyncDialog(
    audioDelayMs: Int,
    onChangeAudioDelayMs: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianCanvas.copy(alpha = 0.78f))
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(ObsidianSurface)
                    .border(1.dp, ObsidianGlassBorder, RoundedCornerShape(22.dp))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.GraphicEq,
                            contentDescription = null,
                            tint = ElectricSapphire,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = "תיקון סנכרון שמע",
                            style = MaterialTheme.typography.titleMedium,
                            color = PlatinumText,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Surface(
                        color = ObsidianSurfaceHighest,
                        shape = CircleShape,
                        modifier = Modifier
                            .size(36.dp)
                            .luminaInteractive(shape = CircleShape, onClick = onDismiss)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.Close, contentDescription = "סגור", tint = PlatinumText, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                Text(
                    text = "אם השמע מקדים את התמונה בשידור חי או בסרט, הוסף השהיה קלה בשמע עד לסנכרון מושלם.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateMutedText
                )

                // Current Delay Readout
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(ObsidianSurfaceElevated)
                        .border(1.dp, if (audioDelayMs > 0) CinemaGold.copy(alpha = 0.55f) else ObsidianGlassBorder, RoundedCornerShape(16.dp))
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (audioDelayMs == 0) "ללא השהיה (0 מ״ש)" else "+$audioDelayMs מ״ש",
                        style = MaterialTheme.typography.headlineSmall,
                        color = if (audioDelayMs > 0) CinemaGold else PlatinumText,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                }

                // Stepper Buttons (-250 / -100 / +100 / +250)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(-250 to "-250", -100 to "-100", 100 to "+100", 250 to "+250").forEach { (delta, label) ->
                        Surface(
                            color = ObsidianSurfaceElevated,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("audio_sync_step_$delta")
                                .luminaInteractive(
                                    shape = RoundedCornerShape(12.dp),
                                    unfocusedBorderColor = ObsidianGlassBorder,
                                    onClick = { onChangeAudioDelayMs((audioDelayMs + delta).coerceIn(0, 2000)) }
                                )
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = PlatinumText,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 12.dp)
                            )
                        }
                    }
                }

                // Reset Button
                Surface(
                    color = ElectricSapphire.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("audio_sync_reset_button")
                        .luminaInteractive(
                            shape = RoundedCornerShape(12.dp),
                            unfocusedBorderColor = ElectricSapphire.copy(alpha = 0.5f),
                            onClick = { onChangeAudioDelayMs(0) }
                        )
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.RestartAlt,
                            contentDescription = "אפס",
                            tint = ElectricSapphire,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "  אפס לברירת מחדל (0 מ״ש)",
                            style = MaterialTheme.typography.labelLarge,
                            color = PlatinumText
                        )
                    }
                }
            }
        }
    }
}
