package com.example.ui.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable

/** The reminder bell was pressed but notifications are blocked. A dialog, so it shows above the hub and the guide. */
@Composable
fun NotificationsOffDialog(onOpenSettings: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ההתראות כבויות") },
        text = { Text("כדי לקבל תזכורות צריך לאפשר התראות לאפליקציה. אחרי שמאפשרים, לוחצים שוב על הפעמון.") },
        confirmButton = { TextButton(onClick = onOpenSettings) { Text("להגדרות") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("סגור") } }
    )
}
