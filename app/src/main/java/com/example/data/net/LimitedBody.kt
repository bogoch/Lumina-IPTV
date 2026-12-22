package com.example.data.net

import okhttp3.ResponseBody
import java.io.IOException

/** Far above any real API answer the app reads into one text. */
internal const val MAX_TEXT_BODY_BYTES = 16L * 1024 * 1024

/** Like [ResponseBody.string], but throws instead of loading more than [maxBytes] into memory. */
internal fun ResponseBody.stringLimited(maxBytes: Long = MAX_TEXT_BODY_BYTES): String {
    // The announced length may be missing or wrong, so the bytes that arrive are counted too.
    if (contentLength() > maxBytes || source().request(maxBytes + 1)) {
        close()
        throw IOException("Response is larger than $maxBytes bytes")
    }
    return string()
}
