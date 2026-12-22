package com.example

import android.app.PictureInPictureParams
import android.app.UiModeManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.data.diagnostics.CrashLog
import com.example.data.iptv.MatchReminderManager
import com.example.data.iptv.MatchReminderReceiver
import com.example.data.iptv.ReminderEvents
import com.example.ui.components.CrashReportDialog
import kotlinx.coroutines.launch
import com.example.data.cloud.authStateFlow
import com.example.ui.AppShortcut
import com.example.ui.AppShortcutEvents
import com.example.ui.LowMemoryImageLoader
import com.example.ui.LuminaAuthenticatedRoot
import com.example.ui.auth.AuthScreen
import com.example.ui.components.LocalAutoPipSetter
import com.example.ui.components.LocalIsInPipMode
import com.example.ui.components.LocalIsTvMode
import com.example.ui.components.ProvideTvFocusIndication
import com.example.ui.theme.LuminaTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    private var isInPipModeState by mutableStateOf(false)
    private var pendingCrashReport by mutableStateOf<String?>(null)
    private var autoPipEnabled: Boolean = false
    private var isHardwareTvDevice: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LowMemoryImageLoader.installIfNeeded(this)
        com.example.data.local.StreamQualityMemory.attach(applicationContext)
        pendingCrashReport = CrashLog.takePendingReport(this)
        // Opened from a reminder notification: play that channel once the catalog is ready.
        if (savedInstanceState == null) handleLaunchIntent(intent)
        // Alarms are cleared by a force-stop or a reboot; restore saved reminders.
        lifecycleScope.launch { runCatching { MatchReminderManager.rescheduleAll(applicationContext) } }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        val isHardwareTv = detectAndroidTv(this)
        isHardwareTvDevice = isHardwareTv
        // Chromecast from the phone (not on a TV, and only where Google Play services exist).
        if (!isHardwareTv) com.example.data.cast.Chromecast.init(this)

        setContent {
            LuminaTheme {
                // Hebrew-first RTL layout with bidirectional support for English/Hebrew channel names
                CompositionLocalProvider(
                    LocalLayoutDirection provides LayoutDirection.Rtl,
                    LocalIsTvMode provides isHardwareTv,
                    LocalIsInPipMode provides isInPipModeState,
                    LocalAutoPipSetter provides ::updateAutoPipEnabled
                ) {
                    ProvideTvFocusIndication(isHardwareTv) {
                        LuminaAppNavigation(isHardwareTv = isHardwareTv)
                        pendingCrashReport?.let { report ->
                            CrashReportDialog(
                                title = "האפליקציה נסגרה בפעם הקודמת",
                                report = report,
                                onDismiss = { pendingCrashReport = null }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLaunchIntent(intent)
    }

    private fun handleLaunchIntent(intent: Intent?) {
        AppShortcut.from(intent)?.let { shortcut ->
            // Signed out: just the sign-in screen, and nothing starts by itself after it.
            if (Firebase.auth.currentUser != null) AppShortcutEvents.post(shortcut)
            intent?.action = Intent.ACTION_MAIN
            return
        }
        // A card in the TV launcher's "continue watching" row (Watch Next).
        com.example.data.tv.WatchNextEvents.itemKeyFrom(intent, MatchReminderReceiver.launchToken(this))?.let { key ->
            com.example.data.tv.WatchNextEvents.post(key)
            intent?.action = Intent.ACTION_MAIN
            return
        }
        // A tap on the home-screen widget.
        if (com.example.widget.FootballLaunch.handle(
                intent, MatchReminderReceiver.launchToken(this), MatchReminderReceiver.EXTRA_LAUNCH_TOKEN
            )
        ) {
            // Signed out: just the sign-in screen, like the icon shortcuts.
            if (Firebase.auth.currentUser == null) com.example.widget.FootballLaunch.consume()
            intent?.action = Intent.ACTION_MAIN
            return
        }
        val reminder = MatchReminderReceiver.reminderFromLaunchIntent(
            intent,
            MatchReminderReceiver.launchToken(this)
        ) ?: return
        ReminderEvents.postLaunchTarget(reminder)
        // Consumed: a later recreation of the activity must not replay it.
        intent?.action = Intent.ACTION_MAIN
    }

    private fun updateAutoPipEnabled(enabled: Boolean) {
        autoPipEnabled = enabled && !isHardwareTvDevice
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !isHardwareTvDevice) {
            runCatching {
                val params = PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(16, 9))
                    .setAutoEnterEnabled(autoPipEnabled)
                    .build()
                setPictureInPictureParams(params)
            }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (autoPipEnabled &&
            !isHardwareTvDevice &&
            Build.VERSION.SDK_INT in Build.VERSION_CODES.O until Build.VERSION_CODES.S
        ) {
            runCatching {
                enterPictureInPictureMode(
                    PictureInPictureParams.Builder()
                        .setAspectRatio(Rational(16, 9))
                        .build()
                )
            }
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipModeState = isInPictureInPictureMode
    }

    private fun detectAndroidTv(context: Context): Boolean {
        val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
        return uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION ||
            (context.resources.configuration.uiMode and Configuration.UI_MODE_TYPE_MASK) == Configuration.UI_MODE_TYPE_TELEVISION
    }
}

@Composable
private fun LuminaAppNavigation(isHardwareTv: Boolean) {
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = { /* authStateFlow emits signed-in FirebaseUser */ })
    } else {
        key(user.uid) {
            LuminaAuthenticatedRoot(
                currentUser = user,
                isHardwareTv = isHardwareTv
            )
        }
    }
}
