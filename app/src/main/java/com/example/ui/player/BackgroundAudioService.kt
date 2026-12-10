package com.example.ui.player

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

enum class BackgroundAudioCommand {
    TOGGLE_PLAY_PAUSE,
    STOP_AUDIO_MODE
}

/**
 * Play-policy-compliant Foreground Service (foregroundServiceType="mediaPlayback")
 * that keeps Lumina TV audio playing reliably when the user switches to Audio-Only Mode
 * and turns off the phone screen or switches apps.
 */
class BackgroundAudioService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TOGGLE_PLAY -> {
                _commands.tryEmit(BackgroundAudioCommand.TOGGLE_PLAY_PAUSE)
                return START_NOT_STICKY
            }
            ACTION_STOP -> {
                _commands.tryEmit(BackgroundAudioCommand.STOP_AUDIO_MODE)
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            else -> {
                val title = intent?.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { "Lumina TV" }
                val subtitle = intent?.getStringExtra(EXTRA_SUBTITLE).orEmpty().ifBlank { "האזנה ברקע פעילה" }
                val isPlaying = intent?.getBooleanExtra(EXTRA_IS_PLAYING, true) ?: true
                ensureChannel()
                val notification = buildNotification(title, subtitle, isPlaying)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ServiceCompat.startForeground(
                        this,
                        NOTIFICATION_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                    )
                } else {
                    startForeground(NOTIFICATION_ID, notification)
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "האזנה ברקע",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "שליטה בניגון שמע ברקע עם מסך כבוי ב-Lumina TV"
                    setShowBadge(false)
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    private fun buildNotification(
        title: String,
        subtitle: String,
        isPlaying: Boolean
    ): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val contentPi = PendingIntent.getActivity(
            this,
            101,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleIntent = Intent(this, BackgroundAudioService::class.java).apply {
            action = ACTION_TOGGLE_PLAY
        }
        val togglePi = PendingIntent.getService(
            this,
            102,
            toggleIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, BackgroundAudioService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPi = PendingIntent.getService(
            this,
            103,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setContentIntent(contentPi)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .addAction(
                if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                if (isPlaying) "השהה" else "נגן",
                togglePi
            )
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                "עצור",
                stopPi
            )
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "lumina_background_audio"
        private const val NOTIFICATION_ID = 4401
        private const val ACTION_TOGGLE_PLAY = "com.example.lumina.BG_AUDIO_TOGGLE"
        private const val ACTION_STOP = "com.example.lumina.BG_AUDIO_STOP"
        private const val EXTRA_TITLE = "extra_title"
        private const val EXTRA_SUBTITLE = "extra_subtitle"
        private const val EXTRA_IS_PLAYING = "extra_is_playing"

        private val _commands = MutableSharedFlow<BackgroundAudioCommand>(extraBufferCapacity = 8)
        val commands: SharedFlow<BackgroundAudioCommand> = _commands.asSharedFlow()

        fun startOrUpdate(
            context: Context,
            title: String,
            subtitle: String,
            isPlaying: Boolean
        ) {
            runCatching {
                val intent = Intent(context, BackgroundAudioService::class.java).apply {
                    putExtra(EXTRA_TITLE, title)
                    putExtra(EXTRA_SUBTITLE, subtitle)
                    putExtra(EXTRA_IS_PLAYING, isPlaying)
                }
                ContextCompat.startForegroundService(context, intent)
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.stopService(Intent(context, BackgroundAudioService::class.java))
            }
        }
    }
}
