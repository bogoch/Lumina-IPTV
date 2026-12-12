package com.example.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.CachedChannelEntity
import com.example.data.local.MeasuredQuality
import com.example.data.local.StreamQualityMemory
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.ElectricSapphire

/** The quality this stream really had last time it was watched, or null if never watched. */
@Composable
fun rememberMeasuredQuality(channel: CachedChannelEntity): MeasuredQuality? {
    val context = LocalContext.current
    val key = StreamQualityMemory.key(channel.playlistId, channel.streamId)
    // Each card follows only its own stream's value, so a new measurement redraws one card,
    // not every card on screen.
    val flow = remember(key) {
        StreamQualityMemory.entries(context).map { it[key] }.distinctUntilChanged()
    }
    val quality by flow.collectAsState(initial = StreamQualityMemory.all.value[key])
    return quality
}

/**
 * Small chip with the measured quality of a stream ("1080p50", "720p", "4K").
 * Shows nothing for streams that were never watched: no guessing from the channel name.
 */
@Composable
fun StreamQualityChip(channel: CachedChannelEntity, modifier: Modifier = Modifier) {
    val quality = rememberMeasuredQuality(channel) ?: return
    MeasuredQualityChip(quality, modifier)
}

@Composable
fun MeasuredQualityChip(quality: MeasuredQuality, modifier: Modifier = Modifier) {
    val label = quality.shortLabel
    val tint = if (label.startsWith("4K") || label.startsWith("1080") || label.startsWith("2160")) CinemaGold else ElectricSapphire
    Surface(
        color = tint.copy(alpha = 0.18f),
        shape = RoundedCornerShape(6.dp),
        modifier = modifier
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}
