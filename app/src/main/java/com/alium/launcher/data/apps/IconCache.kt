package com.alium.launcher.data.apps

import android.content.ComponentCallbacks2
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap

/**
 * Memory-bounded LRU icon cache with explicit eviction on package changes and [onTrimMemory].
 */
class IconCache(maxSizeKb: Int = DEFAULT_MAX_SIZE_KB) {

    private var cache: LruCache<String, ImageBitmap> = createCache(maxSizeKb)

    @Synchronized
    fun get(key: String): ImageBitmap? = cache.get(key)

    @Synchronized
    fun put(key: String, bitmap: ImageBitmap) {
        cache.put(key, bitmap)
    }

    @Synchronized
    fun invalidatePackage(packageName: String) {
        val keysToRemove = cache.snapshot().keys.filter { it.startsWith("$packageName/") }
        keysToRemove.forEach { cache.remove(it) }
    }

    @Synchronized
    fun clear() {
        cache.evictAll()
    }

    @Synchronized
    fun onTrimMemory(level: Int) {
        @Suppress("DEPRECATION")
        when {
            level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW ||
                level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND -> {
                cache.evictAll()
            }
            level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_MODERATE -> {
                cache.trimToSize(cache.maxSize() / 2)
            }
        }
    }

    @Synchronized
    fun resizeMaxKb(maxSizeKb: Int) {
        val bounded = maxSizeKb.coerceIn(4 * 1024, 32 * 1024)
        cache.resize(bounded)
    }

    private fun createCache(maxSizeKb: Int): LruCache<String, ImageBitmap> {
        val bounded = maxSizeKb.coerceIn(4 * 1024, 32 * 1024)
        return object : LruCache<String, ImageBitmap>(bounded) {
            override fun sizeOf(key: String, value: ImageBitmap): Int {
                val bytes = value.width * value.height * 4
                return (bytes / 1024).coerceAtLeast(1)
            }
        }
    }

    companion object {
        private const val DEFAULT_MAX_SIZE_KB = 16 * 1024
    }
}
