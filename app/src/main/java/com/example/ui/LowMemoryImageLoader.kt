package com.example.ui

import android.content.Context
import coil.Coil
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.memory.MemoryCache
import com.example.data.iptv.MemoryBudget
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Smaller image memory on weak devices. Coil's default keeps up to a quarter of the app heap in
 * decoded posters and logos, which on a 128–192 MB TV stick leaves little room for the player and
 * the channel list. There it keeps 10% and decodes opaque images at half the bytes (RGB 565).
 */
object LowMemoryImageLoader {
    private const val LOW_MEMORY_CACHE_PERCENT = 0.10

    private val installed = AtomicBoolean(false)

    /** Call before the first image loads (Activity.onCreate). Does nothing on normal devices. */
    fun installIfNeeded(context: Context) {
        if (MemoryBudget.forDevice(context) != MemoryBudget.LOW) return
        if (!installed.compareAndSet(false, true)) return
        val appCtx = context.applicationContext
        Coil.setImageLoader(object : ImageLoaderFactory {
            override fun newImageLoader(): ImageLoader =
                ImageLoader.Builder(appCtx)
                    .memoryCache {
                        MemoryCache.Builder(appCtx)
                            .maxSizePercent(LOW_MEMORY_CACHE_PERCENT)
                            .build()
                    }
                    .allowRgb565(true)
                    .build()
        })
    }
}
