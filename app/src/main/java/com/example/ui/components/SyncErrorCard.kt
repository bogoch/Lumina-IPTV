package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PlatinumText
import com.example.ui.theme.SlateMutedText

/**
 * Stays on screen after a failed provider sync (a snackbar disappears after a few seconds and
 * can't be reached with the remote), with a focusable "נסה שוב".
 */
@Composable
fun SyncErrorCard(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(ObsidianSurface, RoundedCornerShape(14.dp))
            .border(1.dp, LiveCrimson.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(imageVector = Icons.Filled.CloudOff, contentDescription = null, tint = LiveCrimson)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "הסנכרון עם הספק נכשל",
                style = MaterialTheme.typography.titleSmall,
                color = PlatinumText
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = SlateMutedText
            )
        }
        Text(
            text = "נסה שוב",
            style = MaterialTheme.typography.labelLarge,
            color = PlatinumText,
            modifier = Modifier
                .luminaInteractive(shape = RoundedCornerShape(14.dp), onClick = onRetry)
                .background(LiveCrimson.copy(alpha = 0.85f), RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}
