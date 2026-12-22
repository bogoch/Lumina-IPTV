package com.example.ui.providers

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import com.example.ui.components.Bidi
import com.example.ui.components.LocalIsTvMode
import com.example.ui.theme.LiveCrimsonText

/** Asked before a provider is deleted. On TV the focus starts on "cancel": a repeated OK press is safe. */
@Composable
internal fun DeleteProviderDialog(providerName: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val isTv = LocalIsTvMode.current
    val cancelFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        if (isTv) {
            withFrameNanos { }
            runCatching { cancelFocus.requestFocus() }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("למחוק את הספק ${Bidi.isolate(providerName)}?") },
        text = {
            // Keep in step with LuminaViewModel.deleteProvider.
            Text(
                "הספק יימחק מהחשבון, בכל המכשירים. במכשיר הזה יימחקו גם הערוצים ולוח השידורים שלו. " +
                    "המועדפים, ההיסטוריה והתזכורות לא יימחקו."
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm, modifier = Modifier.testTag("delete_provider_confirm")) {
                Text("מחק ספק", color = LiveCrimsonText)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.focusRequester(cancelFocus).testTag("delete_provider_cancel")
            ) { Text("ביטול") }
        }
    )
}
