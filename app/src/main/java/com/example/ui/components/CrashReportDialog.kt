package com.example.ui.components

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Shows the saved details of the last crash (or caught errors) so the owner can photograph or share
 * them. The stack trace is the part that names the faulty screen and line.
 */
@Composable
fun CrashReportDialog(
    title: String,
    report: String,
    onDismiss: () -> Unit,
    onClear: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val isTv = LocalIsTvMode.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                Text(
                    text = "צלם את המסך הזה ושלח אותו, כדי שנוכל לתקן את התקלה.",
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    SelectionContainer {
                        Text(
                            text = report,
                            fontFamily = FontFamily.Monospace,
                            fontSize = if (isTv) 10.sp else 11.sp,
                            lineHeight = if (isTv) 12.sp else 14.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = if (isTv) 420.dp else 360.dp)
                                // Focusable so the TV remote can scroll the text with up/down.
                                .focusable()
                                .verticalScroll(rememberScrollState())
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("סגור") }
        },
        dismissButton = {
            Column {
                if (!isTv) {
                    TextButton(onClick = { shareReport(context, report) }) { Text("שתף") }
                }
                if (onClear != null) {
                    TextButton(onClick = onClear) { Text("מחק") }
                }
            }
        }
    )
}

private fun shareReport(context: Context, report: String) {
    runCatching {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Lumina TV – דוח קריסה")
            putExtra(Intent.EXTRA_TEXT, report)
        }
        context.startActivity(Intent.createChooser(send, "שליחת דוח קריסה").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
