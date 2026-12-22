package com.example.ui.components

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
import com.example.ui.theme.LiveCrimsonText

/**
 * Asked before something that is hard to undo. On TV the focus starts on "cancel": a repeated OK
 * press is safe. The buttons are tagged [tag]_confirm and [tag]_cancel.
 */
@Composable
internal fun ConfirmDialog(
    title: String,
    text: String,
    confirmLabel: String,
    tag: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val isTv = LocalIsTvMode.current
    val cancelFocus = remember { FocusRequester() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = {
            TextButton(onClick = onConfirm, modifier = Modifier.testTag("${tag}_confirm")) {
                Text(confirmLabel, color = LiveCrimsonText)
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
                    .testTag("${tag}_cancel")
            ) { Text("ביטול") }
        }
    )
}

/** Asked before "sign out of Google": without an account the app shows only the sign-in screen. */
@Composable
internal fun SignOutDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) = ConfirmDialog(
    title = "להתנתק מחשבון Google?",
    text = "כדי לצפות שוב במכשיר הזה תצטרך להתחבר מחדש. הספקים, המועדפים וההיסטוריה נשמרים בחשבון.",
    confirmLabel = "התנתק",
    tag = "sign_out",
    onConfirm = onConfirm,
    onDismiss = onDismiss
)
