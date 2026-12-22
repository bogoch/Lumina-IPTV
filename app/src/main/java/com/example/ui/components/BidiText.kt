package com.example.ui.components

import java.text.NumberFormat
import java.util.Locale

/**
 * Helpers for putting names, numbers and scores inside Hebrew (RTL) text without the
 * Unicode bidi algorithm moving signs, brackets or digits to the wrong side.
 */
object Bidi {
    private const val FSI = '\u2068' // first-strong isolate: direction taken from the text itself
    private const val LRI = '\u2066' // left-to-right isolate
    private const val PDI = '\u2069' // pop directional isolate

    /** Wraps a name or title (Hebrew or Latin) so it never reorders the sentence around it. */
    fun isolate(text: String): String = "$FSI$text$PDI"

    /** Always left-to-right: "+10", "-250", "21:05", "4K". */
    fun ltr(text: String): String = "$LRI$text$PDI"

    /** "+10" / "-10" / "0" with the sign kept in front of the number. */
    fun signed(value: Int): String = ltr(if (value > 0) "+$value" else value.toString())

    /** "+120" / "-80" for long values. */
    fun signed(value: Long): String = ltr(if (value > 0) "+$value" else value.toString())

    /**
     * "home – away", read right to left like the team names: the home side is on the right,
     * for scores and for names alike, so a score always sits under its team.
     */
    fun pair(home: String, away: String): String = "${isolate(home)} – ${isolate(away)}"
}

/** Formats a provider rating ("8.123456", "7,5", "0.0", "N/A") as "8.1"; null when there's nothing to show. */
fun formatRating(raw: String?): String? {
    val v = raw?.trim()?.replace(',', '.')?.toDoubleOrNull() ?: return null
    if (v <= 0.0 || v > 10.0 || v.isNaN()) return null
    return String.format(Locale.US, "%.1f", v).removeSuffix(".0")
}

/** "14,000": a count on its own, with a thousands separator. */
fun formatCount(n: Int): String = NumberFormat.getIntegerInstance(Locale.US).format(n)

/** "ערוץ אחד" / "14,000 ערוצים": Hebrew count with the singular form and a thousands separator. */
fun heCount(n: Int, one: String, many: String): String =
    if (n == 1) one else "${formatCount(n)} $many"
