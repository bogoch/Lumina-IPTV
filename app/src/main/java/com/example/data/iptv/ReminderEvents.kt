package com.example.data.iptv

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * In-process bridge from the reminder alarm / notification to the running UI.
 *
 * - [due]: an alarm fired while the app process is alive. The UI shows a "starting now" card
 *   with a short countdown and then switches to the channel (Android TV boxes rarely show
 *   notifications over the video, so the card is what the viewer actually sees).
 * - [launchTarget]: the viewer tapped the reminder notification; open its channel right away.
 */
object ReminderEvents {
    data class Reminder(
        val streamId: String,
        val channelName: String,
        val programTitle: String,
        val startTimeMs: Long
    )

    private val _due = MutableStateFlow<Reminder?>(null)
    val due: StateFlow<Reminder?> = _due.asStateFlow()

    private val _launchTarget = MutableStateFlow<Reminder?>(null)
    val launchTarget: StateFlow<Reminder?> = _launchTarget.asStateFlow()

    fun postDue(reminder: Reminder) {
        _due.value = reminder
    }

    fun clearDue() {
        _due.value = null
    }

    fun postLaunchTarget(reminder: Reminder) {
        // A tap opens the channel at once, so the countdown card for it is no longer needed.
        if (_due.value?.streamId == reminder.streamId) _due.value = null
        _launchTarget.value = reminder
    }

    fun consumeLaunchTarget(): Reminder? {
        val target = _launchTarget.value
        _launchTarget.value = null
        return target
    }

    /** A due card older than this after the start is stale (e.g. the app was in the background). */
    const val DUE_CARD_GRACE_MS = 15 * 60_000L

    fun isFresh(reminder: Reminder, nowMs: Long): Boolean =
        reminder.startTimeMs <= 0L || nowMs <= reminder.startTimeMs + DUE_CARD_GRACE_MS

    /** "בעוד 5 דקות" / "בעוד דקה" / "עכשיו" for the notification title. */
    fun startsInText(startTimeMs: Long, nowMs: Long): String {
        if (startTimeMs <= 0L) return "בקרוב"
        val minutes = ((startTimeMs - nowMs + 30_000L) / 60_000L).toInt()
        return when {
            minutes <= 0 -> "עכשיו"
            minutes == 1 -> "בעוד דקה"
            minutes == 2 -> "בעוד 2 דקות"
            else -> "בעוד $minutes דקות"
        }
    }
}
