package com.example.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.football.FootballFixture
import com.example.data.iptv.MatchReminderReceiver
import com.example.data.local.PreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Phone home-screen widget: the next match of a followed team. It only draws what the app last
 * saved ([NextMatchStore]); it makes no requests. On a TV it does nothing
 * and stores nothing.
 */
class NextMatchWidget : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        if (!isForThisDevice(context)) return
        when (intent.action) {
            ACTION_REFRESH, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> refresh(context)
            else -> super.onReceive(context, intent)
        }
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) = refresh(context)

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) =
        refresh(context)

    override fun onDisabled(context: Context) {
        context.getSystemService(AlarmManager::class.java)?.cancel(refreshIntent(context))
    }

    companion object {
        const val ACTION_REFRESH = "com.example.action.REFRESH_NEXT_MATCH"
        private const val WIDE_FROM_DP = 250
        private const val REFRESH_WINDOW_MS = 10 * 60_000L
        private val publishLock = Mutex()

        /** False on a TV. */
        private fun isForThisDevice(context: Context): Boolean =
            context.resources.getBoolean(R.bool.next_match_widget_enabled)

        private fun ids(context: Context): IntArray =
            AppWidgetManager.getInstance(context)
                ?.getAppWidgetIds(ComponentName(context, NextMatchWidget::class.java)) ?: IntArray(0)

        fun isPlaced(context: Context): Boolean = runCatching { isForThisDevice(context) && ids(context).isNotEmpty() }.getOrDefault(false)

        /** Called when the app has new fixtures, channel names or followed teams. */
        suspend fun publish(context: Context, fixtures: List<FootballFixture>, channels: Map<String, String>) {
            val app = context.applicationContext
            if (!isForThisDevice(app)) return
            publishLock.withLock {
                withContext(Dispatchers.IO) {
                    val teams = PreferencesRepository(app).followedTeams.first()
                    val old = NextMatchStore.read(app)
                    val new = NextMatch.merge(old?.matches.orEmpty(), fixtures, teams, channels, System.currentTimeMillis())
                    if (new != old) {
                        NextMatchStore.write(app, new)
                        refresh(app)
                    }
                }
            }
        }

        /** The provider whose guide named the channels was deleted. */
        suspend fun forgetChannels(context: Context) {
            val app = context.applicationContext
            if (!isForThisDevice(app)) return
            publishLock.withLock {
                withContext(Dispatchers.IO) {
                    val old = NextMatchStore.read(app) ?: return@withContext
                    if (old.matches.all { it.channel.isBlank() }) return@withContext
                    NextMatchStore.write(app, old.copy(matches = old.matches.map { it.copy(channel = "") }))
                    refresh(app)
                }
            }
        }

        private fun refresh(context: Context) {
            val ids = ids(context)
            if (ids.isEmpty()) return
            val manager = AppWidgetManager.getInstance(context)
            val snapshot = NextMatchStore.read(context)
            val now = System.currentTimeMillis()
            val state = NextMatch.pick(snapshot, now)
            ids.forEach { id ->
                val width = manager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
                manager.updateAppWidget(id, render(context, state, width >= WIDE_FROM_DP, now))
            }
            // Inexact and without waking the device: no permission, and a few minutes late is fine.
            val alarms = context.getSystemService(AlarmManager::class.java) ?: return
            val next = NextMatch.nextChangeMs(snapshot, now)
            if (next == null) alarms.cancel(refreshIntent(context))
            else alarms.setWindow(AlarmManager.RTC, next, REFRESH_WINDOW_MS, refreshIntent(context))
        }

        private fun refreshIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
            context, 0,
            Intent(context, NextMatchWidget::class.java).setAction(ACTION_REFRESH),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        private fun openAppIntent(context: Context): PendingIntent = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java)
                .setAction(FootballLaunch.ACTION_OPEN_FOOTBALL)
                .putExtra(MatchReminderReceiver.EXTRA_LAUNCH_TOKEN, MatchReminderReceiver.launchToken(context))
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        internal fun render(context: Context, state: WidgetState, wide: Boolean, nowMs: Long): RemoteViews {
            val views = RemoteViews(
                context.packageName,
                if (wide) R.layout.widget_next_match_wide else R.layout.widget_next_match
            )
            views.setOnClickPendingIntent(android.R.id.background, openAppIntent(context))
            val match = when (state) {
                is WidgetState.Live -> state.match
                is WidgetState.Upcoming -> state.match
                else -> null
            }
            views.setViewVisibility(R.id.widget_match, if (match != null) View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.widget_message, if (match == null) View.VISIBLE else View.GONE)
            val live = state is WidgetState.Live
            views.setTextViewText(R.id.widget_title, if (live) "משחק עכשיו" else "המשחק הבא")
            views.setViewVisibility(R.id.widget_title, if (live) View.GONE else View.VISIBLE)
            views.setViewVisibility(R.id.widget_title_live, if (live) View.VISIBLE else View.GONE)
            if (match == null) {
                views.setTextViewText(
                    R.id.widget_message,
                    when (state) {
                        WidgetState.NoTeam -> "אין קבוצה במעקב.\nבוחרים קבוצה במרכז הכדורגל."
                        WidgetState.NoMatch -> "לא ידוע על משחק קרוב.\nפתיחת האפליקציה תעדכן."
                        else -> "צריך לפתוח את Lumina TV כדי לטעון משחקים."
                    }
                )
                return views
            }
            views.setTextViewText(R.id.widget_home, match.homeName)
            views.setTextViewText(R.id.widget_away, match.awayName)
            views.setTextViewText(R.id.widget_time, NextMatch.timeText(match.kickoffMs))
            views.setTextViewText(
                R.id.widget_day,
                if (live) "התחיל" else NextMatch.dayText(match.kickoffMs, nowMs)
            )
            views.setTextViewText(R.id.widget_channel, match.channel)
            views.setViewVisibility(R.id.widget_channel, if (match.channel.isBlank()) View.GONE else View.VISIBLE)
            return views
        }
    }
}
