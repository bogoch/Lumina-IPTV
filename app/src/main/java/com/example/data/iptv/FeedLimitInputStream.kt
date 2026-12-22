package com.example.data.iptv

import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream

/**
 * Stops reading a guide feed that is not a sane XMLTV file: longer than [maxBytes] in total (after
 * decompression), or with more than [maxTextRun] bytes and no tag, which the XML parser would
 * collect in memory as one text. Every read after the limit throws again, so a caller that
 * swallows one error can't go on.
 */
internal class FeedLimitInputStream(
    source: InputStream,
    private val maxBytes: Long,
    private val maxTextRun: Int = MAX_TEXT_RUN
) : FilterInputStream(source) {
    private var total = 0L
    private var run = 0
    private var failed = false

    override fun read(): Int {
        val one = ByteArray(1)
        return if (read(one, 0, 1) < 0) -1 else one[0].toInt() and 0xFF
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        if (failed) throw tooBig()
        val n = super.read(b, off, len)
        if (n <= 0) return n
        total += n
        for (i in off until off + n) {
            if (b[i] == TAG_START) run = 0 else if (++run > maxTextRun) break
        }
        if (total > maxBytes || run > maxTextRun) {
            failed = true
            throw tooBig()
        }
        return n
    }

    override fun markSupported(): Boolean = false

    private fun tooBig() = IOException("קובץ מדריך השידורים גדול מדי או פגום.")

    companion object {
        const val MAX_TEXT_RUN = 1024 * 1024
        private const val TAG_START = '<'.code.toByte()
    }
}
