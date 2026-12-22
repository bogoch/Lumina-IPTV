package com.example.ui.providers

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.HiddenChannel
import com.example.ui.components.LocalIsTvMode
import com.example.ui.components.luminaInteractive
import com.example.ui.components.rememberFocusAfterHide
import com.example.ui.theme.ElectricSapphire
import com.example.ui.theme.ObsidianCanvas
import com.example.ui.theme.ObsidianGlassBorder
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.PlatinumText
import com.example.ui.theme.SlateMutedText

/** The channels hidden one by one in the active provider; pressing one shows it again. */
@Composable
fun HiddenChannelsDialog(
    channels: List<HiddenChannel>,
    onRestore: (String) -> Unit,
    onRestoreAll: () -> Unit,
    onDismiss: () -> Unit
) {
    val isTv = LocalIsTvMode.current
    var restoredId by remember { mutableStateOf<String?>(null) }
    // A restored row leaves this list just like a hidden one leaves the channel list.
    val focusNext = rememberFocusAfterHide(channels, restoredId, { it.streamId })
    val closeFocus = remember { FocusRequester() }
    LaunchedEffect(channels.isEmpty()) {
        if (isTv && channels.isEmpty()) {
            withFrameNanos { }
            runCatching { closeFocus.requestFocus() }
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .widthIn(max = 580.dp)
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.84f)
                .clip(RoundedCornerShape(28.dp))
                .background(ObsidianCanvas)
                .border(1.dp, ObsidianGlassBorder, RoundedCornerShape(28.dp))
                .padding(20.dp)
                .testTag("hidden_channels_dialog"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "ערוצים מוסתרים (${channels.size})",
                style = MaterialTheme.typography.titleLarge,
                color = PlatinumText
            )
            Text(
                text = if (channels.isEmpty()) "ההסתרה חלה רק על המכשיר הזה."
                else "לחיצה על ערוץ מחזירה אותו לרשימות. ההסתרה חלה רק על המכשיר הזה.",
                style = MaterialTheme.typography.bodySmall,
                color = SlateMutedText
            )
            if (channels.isEmpty()) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "אין ערוצים מוסתרים. כדי להסתיר ערוץ, לחץ עליו לחיצה ארוכה ובחר \"הסתרת הערוץ\".",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateMutedText,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(channels, key = { it.streamId }) { channel ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("hidden_channel_${channel.streamId}")
                                .then(focusNext.modifierFor(channel.streamId))
                                .luminaInteractive(
                                    shape = RoundedCornerShape(14.dp),
                                    tvScale = 1f,
                                    unfocusedBorderColor = ObsidianGlassBorder,
                                    onClick = {
                                        focusNext.menuOpened(channels, channel.streamId) { it.streamId }
                                        restoredId = channel.streamId
                                        onRestore(channel.streamId)
                                    }
                                )
                                .background(ObsidianSurfaceElevated)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = channel.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = PlatinumText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(Icons.Filled.Visibility, contentDescription = null, tint = ElectricSapphire)
                            Text(
                                text = "החזר",
                                style = MaterialTheme.typography.labelLarge,
                                color = ElectricSapphire
                            )
                        }
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (channels.size > 1) {
                    OutlinedButton(
                        onClick = onRestoreAll,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("hidden_channels_restore_all")
                    ) { Text("החזר את כולם") }
                }
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .focusRequester(closeFocus)
                        .testTag("hidden_channels_done")
                ) { Text("סיום") }
            }
        }
    }
}
