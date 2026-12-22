package com.example.ui.providers

import androidx.compose.runtime.Composable
import com.example.ui.components.Bidi
import com.example.ui.components.ConfirmDialog

/** Asked before a provider is deleted. */
@Composable
internal fun DeleteProviderDialog(providerName: String, onConfirm: () -> Unit, onDismiss: () -> Unit) = ConfirmDialog(
    title = "למחוק את הספק ${Bidi.isolate(providerName)}?",
    // Keep in step with LuminaViewModel.deleteProvider.
    text = "הספק יימחק מהחשבון, בכל המכשירים. במכשיר הזה יימחקו גם הערוצים ולוח השידורים שלו. " +
        "המועדפים, ההיסטוריה והתזכורות לא יימחקו.",
    confirmLabel = "מחק ספק",
    tag = "delete_provider",
    onConfirm = onConfirm,
    onDismiss = onDismiss
)
