package com.cherryclip.app.data

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * 剪贴板图片缩略图内存缓存与按目标尺寸降采样解码器：
 * 1. 基于 1/8 最大堆（4~24MB）的线程安全 LRU 缓存；
 * 2. Single-Flight 请求合并（相同 path+尺寸 在途解码共享同一个 Deferred）；
 * 3. Semaphore(2) 并发解码限流，防止快速 Fling 滑过大量图片卡时多路并发解码引发 GC 抖动。
 */
object ClipImageCache {

    private const val MAX_CONCURRENT_DECODES = 2

    private val maxCacheBytes: Int = run {
        val maxKb = (Runtime.getRuntime().maxMemory() / 1024L).toInt()
        (maxKb / 8).coerceIn(4 * 1024, 24 * 1024) * 1024
    }

    private val cache = object : LruCache<String, ImageBitmap>(maxCacheBytes) {
        override fun sizeOf(key: String, value: ImageBitmap): Int {
            return (value.width * value.height * 4).coerceAtLeast(1)
        }
    }

    private val decodeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val decodeSemaphore = Semaphore(MAX_CONCURRENT_DECODES)
    private val inFlight = ConcurrentHashMap<String, Deferred<ImageBitmap?>>()

    fun getCached(path: String, reqWidth: Int, reqHeight: Int): ImageBitmap? {
        return cache.get(cacheKey(path, reqWidth, reqHeight))
    }

    suspend fun loadSampled(path: String, reqWidth: Int, reqHeight: Int): ImageBitmap? {
        val key = cacheKey(path, reqWidth, reqHeight)
        cache.get(key)?.let { return it }

        val task = inFlight[key] ?: synchronized(inFlight) {
            inFlight[key] ?: decodeScope.async {
                try {
                    cache.get(key)?.let { return@async it }
                    decodeSemaphore.withPermit {
                        cache.get(key)?.let { return@withPermit it }
                        decodeSampledFromDisk(path, reqWidth, reqHeight)?.also { bmp ->
                            cache.put(key, bmp)
                        }
                    }
                } finally {
                    inFlight.remove(key)
                }
            }.also { created ->
                inFlight[key] = created
            }
        }
        return task.await()
    }

    private fun decodeSampledFromDisk(path: String, reqWidth: Int, reqHeight: Int): ImageBitmap? {
        return runCatching {
            val file = File(path)
            if (!file.exists()) return@runCatching null

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, reqWidth, reqHeight)
            }
            BitmapFactory.decodeFile(file.absolutePath, decodeOpts)?.asImageBitmap()
        }.getOrNull()
    }

    fun evict(path: String) {
        val snapshot = cache.snapshot()
        snapshot.keys.filter { it.startsWith("$path#") }.forEach { cache.remove(it) }
    }

    private fun cacheKey(path: String, reqWidth: Int, reqHeight: Int): String = "$path#${reqWidth}x$reqHeight"

    /** 计算 2 的幂降采样倍率，使解码尺寸不小于目标视图尺寸且尽可能紧凑。 */
    internal fun calculateInSampleSize(rawWidth: Int, rawHeight: Int, reqWidth: Int, reqHeight: Int): Int {
        if (rawWidth <= 0 || rawHeight <= 0 || reqWidth <= 0 || reqHeight <= 0) return 1
        var inSampleSize = 1
        if (rawHeight > reqHeight || rawWidth > reqWidth) {
            val halfHeight = rawHeight / 2
            val halfWidth = rawWidth / 2
            while ((halfHeight / inSampleSize) >= reqHeight && (halfWidth / inSampleSize) >= reqWidth) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }
}
