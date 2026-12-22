package com.example.ui.providers

import com.example.ui.components.Bidi
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.cloud.PlaylistProfile
import com.example.data.cloud.PlaylistType
import com.example.ui.components.LuminaFilterPill
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.LiveCrimsonText
import com.example.ui.theme.ObsidianGlassBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.PlatinumText
import com.example.ui.theme.SlateMutedText
import com.example.viewmodel.ProviderSaveResult
import kotlinx.coroutines.Job

@Composable
fun ProviderSetupDialog(
    initialProfile: PlaylistProfile? = null,
    onDismiss: () -> Unit,
    onSubmit: (
        name: String,
        type: PlaylistType,
        serverUrl: String,
        username: String,
        password: String,
        epgUrl: String,
        localFileUri: Uri?,
        editingId: String,
        /** Save without trying the login first. */
        skipCheck: Boolean,
        onResult: (ProviderSaveResult) -> Unit
    ) -> Job?
) {
    val context = LocalContext.current

    var selectedType by remember {
        mutableStateOf(initialProfile?.playlistType ?: PlaylistType.XTREAM)
    }
    var name by remember { mutableStateOf(initialProfile?.name ?: "") }
    var serverUrl by remember { mutableStateOf(initialProfile?.serverUrl ?: "") }
    var username by remember { mutableStateOf(initialProfile?.username ?: "") }
    var password by remember { mutableStateOf(initialProfile?.password ?: "") }
    var epgUrl by remember { mutableStateOf(initialProfile?.epgUrl ?: "") }
    var showPassword by remember { mutableStateOf(false) }
    var pickedFileUri by remember { mutableStateOf<Uri?>(null) }
    var pickedFileLabel by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }
    // The login couldn't be checked (no network, server down): offer to save it as it is.
    var canSaveAnyway by remember { mutableStateOf(false) }
    // From the press until the answer: a second press must not add the provider twice.
    var saving by remember { mutableStateOf(false) }
    // Closing the dialog stops a login check that is still running, so nothing is saved after "cancel".
    val submitJob = remember { arrayOfNulls<Job>(1) }
    val isOpen = remember { booleanArrayOf(true) }
    DisposableEffect(Unit) {
        onDispose {
            isOpen[0] = false
            submitJob[0]?.cancel()
        }
    }

    fun clearError() {
        validationError = null
        if (!saving) canSaveAnyway = false
    }

    fun submit(skipCheck: Boolean) {
        if (saving) return
        val trimmedName = name.trim()
        val trimmedUrl = serverUrl.trim()
        validationError = when {
            trimmedName.isEmpty() -> "נא להזין שם לפרופיל הספק."
            selectedType == PlaylistType.XTREAM &&
                (trimmedUrl.isEmpty() || username.isBlank() || password.isBlank()) ->
                "נא למלא כתובת שרת, שם משתמש וסיסמה."
            selectedType == PlaylistType.M3U_URL && trimmedUrl.isEmpty() -> "נא להזין כתובת URL לרשימת ה-M3U."
            selectedType == PlaylistType.M3U_LOCAL && pickedFileUri == null && initialProfile == null ->
                "נא לבחור קובץ M3U מהמכשיר."
            else -> null
        }
        // "Save anyway" stays while it saves: taking it away would drop the TV remote's focus.
        canSaveAnyway = skipCheck && validationError == null
        if (validationError != null) return
        saving = true
        submitJob[0] = onSubmit(
            trimmedName,
            selectedType,
            trimmedUrl,
            username.trim(),
            password.trim(),
            epgUrl.trim(),
            pickedFileUri,
            initialProfile?.id.orEmpty(),
            skipCheck
        ) { result ->
            saving = false
            when (result) {
                ProviderSaveResult.Saved -> if (isOpen[0]) onDismiss()
                is ProviderSaveResult.NotSaved -> {
                    validationError = result.message
                    canSaveAnyway = result.canSaveAnyway || skipCheck
                }
            }
        }
    }

    // Zero-permission Storage Access Framework picker for .m3u / .m3u8 files
    val m3uFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            pickedFileUri = uri
            pickedFileLabel = uri.lastPathSegment?.substringAfterLast('/') ?: "קובץ M3U נבחר"
            selectedType = PlaylistType.M3U_LOCAL
            if (name.isBlank()) {
                name = pickedFileLabel.substringBeforeLast('.').take(40)
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(ObsidianSurface)
                .border(1.dp, ObsidianGlassBorder, RoundedCornerShape(28.dp))
                .padding(24.dp)
                .testTag("provider_dialog_content")
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (initialProfile == null) "חיבור ספק IPTV חדש" else "עריכת ספק IPTV",
                    style = MaterialTheme.typography.headlineSmall,
                    color = PlatinumText
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "סגור",
                        tint = SlateMutedText
                    )
                }
            }

            // Protocol Mode Tabs
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LuminaFilterPill(
                    label = "Xtream Codes",
                    selected = selectedType == PlaylistType.XTREAM,
                    onClick = { selectedType = PlaylistType.XTREAM; clearError() },
                    testTag = "provider_tab_xtream"
                )
                LuminaFilterPill(
                    label = "קישור M3U",
                    selected = selectedType == PlaylistType.M3U_URL,
                    onClick = { selectedType = PlaylistType.M3U_URL; clearError() },
                    testTag = "provider_tab_m3u_url"
                )
                LuminaFilterPill(
                    label = "קובץ M3U",
                    selected = selectedType == PlaylistType.M3U_LOCAL,
                    onClick = { selectedType = PlaylistType.M3U_LOCAL; clearError() },
                    testTag = "provider_tab_m3u_file"
                )
            }

            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = ObsidianGlassBorder,
                focusedContainerColor = ObsidianSurfaceElevated,
                unfocusedContainerColor = ObsidianSurfaceElevated,
                focusedTextColor = PlatinumText,
                unfocusedTextColor = PlatinumText,
                focusedLabelColor = MaterialTheme.colorScheme.primary,
                unfocusedLabelColor = SlateMutedText
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(80); clearError() },
                label = { Text("שם הפרופיל (לדוגמה: IPTV סלון)") },
                singleLine = true,
                colors = fieldColors,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("provider_name_input")
            )

            when (selectedType) {
                PlaylistType.XTREAM -> {
                    OutlinedTextField(
                        value = serverUrl,
                        onValueChange = { serverUrl = it; clearError() },
                        label = { Text("כתובת שרת (לדוגמה: http://line.server.tv:8080)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        colors = fieldColors,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("provider_server_input")
                    )

                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it; clearError() },
                        label = { Text("שם משתמש") },
                        singleLine = true,
                        colors = fieldColors,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("provider_username_input")
                    )

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it; clearError() },
                        label = { Text("סיסמה") },
                        singleLine = true,
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = "הצג או הסתר סיסמה",
                                    tint = SlateMutedText
                                )
                            }
                        },
                        colors = fieldColors,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("provider_password_input")
                    )
                }

                PlaylistType.M3U_URL -> {
                    OutlinedTextField(
                        value = serverUrl,
                        onValueChange = { serverUrl = it; clearError() },
                        label = { Text("קישור לרשימת M3U / M3U8") },
                        singleLine = true,
                        leadingIcon = {
                            Icon(Icons.Filled.Link, contentDescription = null, tint = SlateMutedText)
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        colors = fieldColors,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("provider_m3u_url_input")
                    )
                }

                PlaylistType.M3U_LOCAL -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(ObsidianSurfaceElevated)
                            .border(1.dp, ObsidianGlassBorder, RoundedCornerShape(14.dp))
                            .padding(16.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = if (pickedFileLabel.isNotBlank()) {
                                    "קובץ נבחר: ${Bidi.isolate(pickedFileLabel)}"
                                } else {
                                    "בחר קובץ .m3u או .m3u8 מהמכשיר (ללא צורך בהרשאות אחסון)"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (pickedFileLabel.isNotBlank()) PlatinumText else SlateMutedText
                            )
                            OutlinedButton(
                                onClick = {
                                    m3uFilePicker.launch(
                                        arrayOf(
                                            "audio/x-mpegurl",
                                            "application/vnd.apple.mpegurl",
                                            "text/plain",
                                            "*/*"
                                        )
                                    )
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.testTag("pick_m3u_file_button")
                            ) {
                                Icon(Icons.Filled.FolderOpen, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("בחר קובץ M3U")
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = epgUrl,
                onValueChange = { epgUrl = it },
                label = { Text("קישור מדריך שידורים XMLTV EPG (אופציונלי)") },
                placeholder = { Text("ב-Xtream מזוהה אוטומטית אם משאירים ריק") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                colors = fieldColors,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            if (validationError != null) {
                Text(
                    text = validationError!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = LiveCrimsonText,
                    modifier = Modifier.testTag("provider_error")
                )
            }
            if (canSaveAnyway) {
                OutlinedButton(
                    onClick = { submit(skipCheck = true) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("save_provider_anyway_button")
                ) {
                    Text("שמור בכל זאת, בלי בדיקה")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("ביטול")
                }
                Button(
                    // Stays focusable while saving: disabling it would drop the TV remote's focus.
                    onClick = { submit(skipCheck = false) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .testTag("save_provider_button")
                        .height(48.dp)
                ) {
                    Text(if (saving) "שומר..." else "שמור וסנכרן", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
