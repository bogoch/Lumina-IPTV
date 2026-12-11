package com.example.data.iptv

import android.app.ActivityManager
import android.content.Context

/**
 * How much catalog/EPG data this device can hold in memory at once.
 *
 * Cheap Android TV boxes often give an app a 128–192 MB heap. Parsing a full provider
 * XMLTV feed (and reading a whole EPG window back from Room) with the same limits as a
 * phone used to push those boxes into out-of-memory crashes, so they get a smaller budget.
 */
data class MemoryBudget(
    /** Hard cap on programmes kept from one XMLTV source. */
    val epgMaxPrograms: Int,
    /** Fair-share bounds for programmes kept per XMLTV channel. */
    val epgMinPerChannel: Int,
    val epgMaxPerChannel: Int,
    /** Max EPG rows loaded from the database for the live guide window. */
    val epgWindowRowLimit: Int,
    /** Max characters kept from a programme description. */
    val epgDescMaxChars: Int,
    /** Parse window for provider feeds (hours back / ahead of now). */
    val providerLookbackHours: Long,
    val providerLookaheadHours: Long,
    /** Parse window for the small public Israeli feeds (timeline browsing + time shift). */
    val israeliLookbackHours: Long,
    val israeliLookaheadHours: Long
) {
    /**
     * Fair per-channel share of [epgMaxPrograms], so a feed that lists channels one after the
     * other can no longer use the whole budget on its first channels and leave the rest empty.
     */
    fun perChannelCap(channelCount: Int): Int =
        (epgMaxPrograms / channelCount.coerceAtLeast(1)).coerceIn(epgMinPerChannel, epgMaxPerChannel)

    companion object {
        /** Devices whose per-app heap is at or below this (MB) are treated as low-memory. */
        const val LOW_MEMORY_CLASS_MB = 192

        val NORMAL = MemoryBudget(
            epgMaxPrograms = 80_000,
            epgMinPerChannel = 24,
            epgMaxPerChannel = 240,
            epgWindowRowLimit = 60_000,
            epgDescMaxChars = 400,
            providerLookbackHours = 4L,
            providerLookaheadHours = 32L,
            israeliLookbackHours = 26L,
            israeliLookaheadHours = 52L
        )

        val LOW = MemoryBudget(
            epgMaxPrograms = 30_000,
            epgMinPerChannel = 12,
            epgMaxPerChannel = 96,
            epgWindowRowLimit = 20_000,
            epgDescMaxChars = 200,
            providerLookbackHours = 3L,
            providerLookaheadHours = 30L,
            israeliLookbackHours = 6L,
            israeliLookaheadHours = 32L
        )

        fun forMemoryClass(isLowRamDevice: Boolean, memoryClassMb: Int): MemoryBudget =
            if (isLowRamDevice || memoryClassMb in 1..LOW_MEMORY_CLASS_MB) LOW else NORMAL

        fun forDevice(context: Context): MemoryBudget {
            val am = context.applicationContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                ?: return NORMAL
            return forMemoryClass(am.isLowRamDevice, am.memoryClass)
        }
    }
}

/**
 * Keeps at most [maxPrograms] programmes when several EPG sources together go over budget,
 * preferring what is on now and soon over the far past and far future.
 */
internal fun <T> trimToBudget(
    programs: List<T>,
    nowMs: Long,
    maxPrograms: Int,
    startOf: (T) -> Long,
    endOf: (T) -> Long
): List<T> {
    if (programs.size <= maxPrograms) return programs
    return programs.sortedBy { p ->
        val start = startOf(p)
        val end = endOf(p)
        when {
            end < nowMs -> nowMs - end // already over: the older, the later it is kept
            start > nowMs -> start - nowMs // upcoming: the further away, the later it is kept
            else -> 0L // on air now
        }
    }.take(maxPrograms)
}
