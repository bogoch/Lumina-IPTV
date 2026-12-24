package com.example.ui.player

import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.SurfaceView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.coroutines.resume

/** The picture a video view shows now, without anything drawn over it. */
internal object VideoFrame {
    /** Small enough to send, large enough for the digits of the match clock. */
    private const val WIDTH = 1456
    private const val HEIGHT = 819
    private const val QUALITY = 80
    private const val MAX_BYTES = 400_000

    /** The player is ready a moment before the new frame reaches the screen. */
    private const val SETTLE_MS = 300L

    /** Null when the device doesn't give the picture. */
    suspend fun jpeg(view: SurfaceView): ByteArray? {
        delay(SETTLE_MS)
        if (!view.holder.surface.isValid) return null
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val isCopied = suspendCancellableCoroutine { cont ->
            runCatching {
                PixelCopy.request(view, bitmap, { result -> if (cont.isActive) cont.resume(result == PixelCopy.SUCCESS) }, Handler(Looper.getMainLooper()))
            }.onFailure { if (cont.isActive) cont.resume(false) }
        }
        if (!isCopied) return null
        return withContext(Dispatchers.Default) {
            ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.JPEG, QUALITY, it) }
                .toByteArray().takeIf { it.size <= MAX_BYTES }
        }
    }
}
