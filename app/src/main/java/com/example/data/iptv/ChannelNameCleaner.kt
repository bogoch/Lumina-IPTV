package com.example.data.iptv

/**
 * Cleans verbose IPTV provider prefixes and noise tags (e.g. "IL | HEBREW VIP RAW: YES SPORT 5 HD"
 * -> "YES SPORT 5 HD") when the user enables Automatic Clean Channel Names.
 */
object ChannelNameCleaner {

    private val leadingBracketOrPipePrefix = Regex(
        """^\s*(?:[•●★☆►▶#\-_=*]+\s*)*(?:(?:\[[^\]]{1,24}\]|\([^)]{1,24}\)|\|[^|]{1,24}\||[A-Z]{2,3}\s*[:|\-/])\s*)+""",
        RegexOption.IGNORE_CASE
    )

    private val leadingNoiseWords = Regex(
        """^\s*(?:(?:HEBREW|ISRAEL|VIP|RAW|HEVC|H265|4K|UHD|FHD|HD|SD|MULTI|BACKUP)\s*[:|\-/]?\s*)+(?=[A-Za-z0-9\u0590-\u05FF])""",
        RegexOption.IGNORE_CASE
    )

    private val trailingNoiseTags = Regex(
        """\s*(?:\[(?:RAW|VIP|HEVC|H265|BACKUP|MULTI)\]|\((?:RAW|VIP|HEVC|H265|BACKUP)\))\s*$""",
        RegexOption.IGNORE_CASE
    )

    private val multiSpaces = Regex("""\s{2,}""")

    fun format(rawName: String, enabled: Boolean): String {
        val trimmed = rawName.trim()
        if (!enabled || trimmed.isBlank()) return trimmed

        var cleaned = trimmed
            .replace(leadingBracketOrPipePrefix, "")
            .replace(trailingNoiseTags, "")
            .trim()

        // Only strip leading quality/VIP buzzwords if a meaningful channel name remains after them
        val withoutNoise = cleaned.replace(leadingNoiseWords, "").trim()
        if (withoutNoise.length >= 2) {
            cleaned = withoutNoise
        }

        // Remove leftover leading separators or bullets
        cleaned = cleaned.trimStart(':', '|', '-', '/', '•', '●', '★', ' ', '_').trim()
        cleaned = cleaned.replace(multiSpaces, " ")

        return if (cleaned.length >= 2) cleaned else trimmed
    }
}
