package com.example.ui.player

import com.example.ui.theme.LiveCrimsonText
import com.example.ui.components.Bidi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.cast.CastMedia
import com.example.data.cast.Chromecast
import com.example.ui.components.luminaInteractive
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.ObsidianGlassBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.PlatinumText
import com.example.ui.theme.SlateMutedText

/** Picks a Chromecast on the network and plays [media] there. */
@Composable
internal fun CastPickerDialog(
    media: CastMedia,
    onCastStarted: () -> Unit,
    onDismiss: () -> Unit
) {
    val devices by Chromecast.devices.collectAsStateWithLifecycle()
    val connectedTo by Chromecast.connectedTo.collectAsStateWithLifecycle()
    DisposableEffect(Unit) {
        Chromecast.startDiscovery()
        onDispose { Chromecast.stopDiscovery() }
    }
    PlayerInlineDialog(onDismiss = onDismiss, maxWidth = 440.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(ObsidianSurface, RoundedCornerShape(20.dp))
                .border(1.dp, ObsidianGlassBorder, RoundedCornerShape(20.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("שידור ל־Chromecast", style = MaterialTheme.typography.titleMedium, color = PlatinumText, fontWeight = FontWeight.Bold)
            if (devices.isEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = CinemaGold)
                    Text("מחפש מכשירים ברשת הביתית...", style = MaterialTheme.typography.bodyMedium, color = SlateMutedText)
                }
            }
            devices.forEach { device ->
                val isCurrent = connectedTo == device.name
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .luminaInteractive(shape = RoundedCornerShape(14.dp), tvScale = 1f, onClick = {
                            Chromecast.play(device.id, media)
                            onCastStarted()
                            onDismiss()
                        })
                        .background(ObsidianSurfaceElevated)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = if (isCurrent) Icons.Filled.CastConnected else Icons.Filled.Cast,
                        contentDescription = null,
                        tint = if (isCurrent) CinemaGold else PlatinumText
                    )
                    Text(device.name, style = MaterialTheme.typography.titleSmall, color = PlatinumText)
                }
            }
            if (connectedTo != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .luminaInteractive(shape = RoundedCornerShape(14.dp), tvScale = 1f, onClick = {
                            Chromecast.stop()
                            onDismiss()
                        })
                        .background(ObsidianSurfaceElevated)
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Text("עצור את השידור ב־${Bidi.isolate(connectedTo.orEmpty())}", style = MaterialTheme.typography.titleSmall, color = LiveCrimsonText)
                }
            }
            Text(
                "הטלפון ומכשיר ה־Chromecast צריכים להיות באותה רשת Wi-Fi.",
                style = MaterialTheme.typography.labelSmall,
                color = SlateMutedText
            )
        }
    }
}
