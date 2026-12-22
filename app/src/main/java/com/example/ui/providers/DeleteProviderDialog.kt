package com.example.ui.providers

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.testTag
import com.example.ui.components.Bidi
import com.example.ui.components.LocalIsTvMode
import com.example.ui.theme.LiveCrimsonText

/** Asked before a provider is deleted. On TV the focus starts on "cancel": a repeated OK press is safe. */
@Composable
internal fun DeleteProviderDialog(providerName: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val isTv = LocalIsTvMode.current
    val cancelFocus = remember { FocusRequester() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("למחוק את הספק ${Bidi.isolate(providerName)}?") },
        text = {
            // Keep in step with LuminaViewModel.deleteProvider.
            Text(
                "הספק יימחק מהחשבון, בכל המכשירים. במכשיר הזה יימחקו גם הערוצים, לוח השידורים, " +
                    "ההגדרות והתזכורות שלו. המועדפים וההיסטוריה יישארו שמורים בחשבון."
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm, modifier = Modifier.testTag("delete_provider_confirm")) {
                Text("מחק ספק", color = LiveCrimsonText)
            }
        },
        dismissButton = {
            // From inside the dialog, whose window opens a moment later than the screen's.
            var hasFocus by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                var frames = 0
                while (isTv && !hasFocus && frames++ < 30) {
                    withFrameNanos { }
                    runCatching { cancelFocus.requestFocus() }
                }
            }
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .focusRequester(cancelFocus)
                    .onFocusChanged { if (it.isFocused) hasFocus = true }
                    .testTag("delete_provider_cancel")
            ) { Text("ביטול") }
        }
    )
}
