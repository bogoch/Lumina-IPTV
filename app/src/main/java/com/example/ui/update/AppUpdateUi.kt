package com.example.ui.update

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.data.update.AppUpdateInfo
import com.example.data.update.AppUpdateManager
import com.example.data.update.AppUpdateState
import com.example.ui.components.LocalIsTvMode
import com.example.ui.components.LuminaProgressBar
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.ElectricSapphire
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.LiveCrimsonText
import com.example.ui.theme.ObsidianCanvas
import com.example.ui.theme.ObsidianGlassBorder
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.PlatinumText
import com.example.ui.theme.SlateMutedText
import kotlinx.coroutines.delay
import java.text.DateFormat
import java.util.Date

/**
 * Checks for updates on every app open, when the app returns to the screen, and hourly while it stays open (TV boxes can run
 * for days), and shows the update dialog. The automatic prompt waits while a player is open so
 * it never covers live playback; a check started from Settings shows it right away.
 */
@Composable
fun AppUpdateHost(suppressAutoPrompt: Boolean) {
    if (!AppUpdateManager.isConfigured) return
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val state by AppUpdateManager.state.collectAsStateWithLifecycle()
    val dialogVisible by AppUpdateManager.dialogVisible.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        while (true) {
            AppUpdateManager.checkIfDue(context)
            delay(60 * 60 * 1000L)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) AppUpdateManager.onAppResumed(context)
            // Coming back to the app (e.g. TV woke up, back from another app) also checks.
            if (event == Lifecycle.Event.ON_START) AppUpdateManager.checkIfDue(context)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val busy = state is AppUpdateState.Downloading || state is AppUpdateState.ReadyToInstall
    if (dialogVisible && (!suppressAutoPrompt || busy)) {
        AppUpdateDialog(
            state = state,
            onUpdate = { AppUpdateManager.downloadAndInstall(context) },
            onDismiss = { AppUpdateManager.snooze(context) }
        )
    }
}

private fun infoOf(state: AppUpdateState): AppUpdateInfo? = when (state) {
    is AppUpdateState.Available -> state.info
    is AppUpdateState.Downloading -> state.info
    is AppUpdateState.ReadyToInstall -> state.info
    is AppUpdateState.Failed -> state.info
    else -> null
}

@Composable
fun AppUpdateDialog(
    state: AppUpdateState,
    onUpdate: () -> Unit,
    onDismiss: () -> Unit
) {
    val info = infoOf(state) ?: return
    val isTv = LocalIsTvMode.current
    val primaryFocus = remember { FocusRequester() }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = ObsidianCanvas,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .fillMaxWidth(if (isTv) 0.5f else 0.92f)
                .widthIn(max = 520.dp)
                .border(1.dp, ObsidianGlassBorder, RoundedCornerShape(20.dp))
                .testTag("app_update_dialog")
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.SystemUpdate,
                        contentDescription = null,
                        tint = CinemaGold,
                        modifier = Modifier.size(30.dp)
                    )
                    Column {
                        Text(
                            text = "גרסה חדשה זמינה",
                            style = MaterialTheme.typography.titleLarge,
                            color = PlatinumText
                        )
                        Text(
                            text = "גרסה ${info.versionName} (בנייה ${info.versionCode}) • מותקנת כעת: בנייה ${BuildConfig.VERSION_CODE}",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateMutedText
                        )
                    }
                }

                if (info.notes.isNotBlank()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 180.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(ObsidianSurfaceElevated)
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp)
                    ) {
                        Text(
                            text = info.notes,
                            style = MaterialTheme.typography.bodyMedium,
                            color = PlatinumText
                        )
                    }
                }

                when (state) {
                    is AppUpdateState.Downloading -> {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            val progress = state.progress
                            if (progress != null) {
                                LuminaProgressBar(
                                    progress = { progress },
                                    modifier = Modifier.fillMaxWidth(),
                                    color = ElectricSapphire
                                )
                                Text(
                                    text = "מוריד… ${(progress * 100).toInt()}%",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateMutedText
                                )
                            } else {
                                LinearProgressIndicator(
                                    modifier = Modifier.fillMaxWidth(),
                                    color = ElectricSapphire,
                                    gapSize = 0.dp
                                )
                                Text("מוריד…", style = MaterialTheme.typography.bodySmall, color = SlateMutedText)
                            }
                        }
                    }
                    is AppUpdateState.ReadyToInstall -> Text(
                        text = "ההורדה הסתיימה. אשר את ההתקנה בחלון שנפתח.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateMutedText
                    )
                    is AppUpdateState.Failed -> Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = LiveCrimsonText
                    )
                    else -> Unit
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val downloading = state is AppUpdateState.Downloading
                    Button(
                        onClick = onUpdate,
                        enabled = !downloading,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricSapphire),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .focusRequester(primaryFocus)
                            .testTag("app_update_install_button")
                    ) {
                        Text(
                            when (state) {
                                is AppUpdateState.ReadyToInstall -> "התקן"
                                is AppUpdateState.Failed -> "נסה שוב"
                                else -> "עדכן עכשיו"
                            }
                        )
                    }
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("app_update_later_button")
                    ) {
                        Text(if (downloading) "בטל" else "לא עכשיו", color = PlatinumText)
                    }
                }
            }
            LaunchedEffect(Unit) {
                runCatching { primaryFocus.requestFocus() }
            }
        }
    }
}

/** Settings row: current version, last check result and a "check now" button. */
@Composable
fun AppUpdateSettingsContent() {
    val context = LocalContext.current
    val state by AppUpdateManager.state.collectAsStateWithLifecycle()

    val statusText = when (val s = state) {
        AppUpdateState.NotConfigured -> "בדיקת עדכונים לא זמינה בבנייה הזו."
        AppUpdateState.Idle -> "האפליקציה בודקת עדכונים אוטומטית כמה פעמים ביום."
        AppUpdateState.Checking -> "בודק אם יש גרסה חדשה…"
        is AppUpdateState.UpToDate ->
            "יש לך את הגרסה העדכנית. נבדק לאחרונה: ${DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(s.checkedAtMs))}"
        is AppUpdateState.Available -> "גרסה ${s.info.versionName} (בנייה ${s.info.versionCode}) זמינה להתקנה."
        is AppUpdateState.Downloading -> "מוריד את הגרסה החדשה…"
        is AppUpdateState.ReadyToInstall -> "הגרסה החדשה הורדה ומוכנה להתקנה."
        is AppUpdateState.Failed -> s.message
    }
    val hasUpdate = infoOf(state) != null

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = statusText,
            style = MaterialTheme.typography.bodyMedium,
            color = if (state is AppUpdateState.Failed) LiveCrimsonText else SlateMutedText
        )
        if (AppUpdateManager.isConfigured) {
            Button(
                onClick = {
                    if (hasUpdate) AppUpdateManager.showDialog()
                    else AppUpdateManager.check(context, userInitiated = true)
                },
                enabled = state !is AppUpdateState.Checking,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (hasUpdate) CinemaGold else ElectricSapphire
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("app_update_check_button")
            ) {
                Icon(Icons.Filled.SystemUpdate, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(if (hasUpdate) "התקן את הגרסה החדשה" else "בדוק עדכונים עכשיו")
            }
        }
    }
}
