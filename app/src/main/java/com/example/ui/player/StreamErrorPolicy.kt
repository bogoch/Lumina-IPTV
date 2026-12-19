package com.example.ui.player

import androidx.media3.common.PlaybackException
import androidx.media3.datasource.HttpDataSource
import com.example.data.local.CachedChannelEntity

/** How the live player reacts to a playback error: retry the same link, or give up on it. */
object StreamErrorPolicy {

    /** Played this long without an error = healthy again; the retry counter starts over. */
    const val STEADY_PLAYBACK_MS = 10_000L

    /** Passing errors in a row, with no playback between them, before moving to a backup source. */
    const val TRANSIENT_FAILOVER_AFTER = 6

    /** HTTP answers that mean the link itself is wrong or gone. Anything else (403 connection limit,
     *  5xx, 509 bandwidth) is usually a passing provider hiccup and is retried like a network drop. */
    private val PERMANENT_HTTP_STATUS = setOf(400, 401, 404, 410)

    private val PERMANENT_ERRORS = setOf(
        PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
        PlaybackException.ERROR_CODE_IO_NO_PERMISSION,
        PlaybackException.ERROR_CODE_IO_CLEARTEXT_NOT_PERMITTED,
        PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
        PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED,
        PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
        PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED
    )

    fun isPermanent(errorCode: Int, httpStatus: Int?): Boolean = when (errorCode) {
        PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> httpStatus == null || httpStatus in PERMANENT_HTTP_STATUS
        else -> errorCode in PERMANENT_ERRORS
    }

    fun httpStatusOf(error: Throwable): Int? =
        generateSequence(error) { it.cause }
            .filterIsInstance<HttpDataSource.InvalidResponseCodeException>()
            .firstOrNull()
            ?.responseCode

    /** The first backup source not tried yet in this failover chain (list is already best-first). */
    fun pickFailover(backups: List<CachedChannelEntity>, tried: Set<String>): CachedChannelEntity? =
        backups.firstOrNull { it.streamId !in tried }
}
