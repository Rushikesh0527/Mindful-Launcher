package com.lu4p.fokuslauncher.rss

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

/**
 * Lightweight, dependency-free RSS article image loader with memory LruCache, disk cache,
 * redirect handling, and safe power-of-2 downsampling.
 */
object RssImageLoader {
    private const val DISK_CACHE_DIR = "rss_images"
    private const val MAX_MEMORY_BYTES = 24 * 1024 * 1024 // 24 MB
    private const val MAX_DISK_BYTES = 35L * 1024 * 1024 // 35 MB
    private const val CONNECT_TIMEOUT_MS = 8000
    private const val READ_TIMEOUT_MS = 10000
    private const val MAX_REDIRECTS = 4
    private const val USER_AGENT = "MindfulLauncher/1.0 (+RSS-Image)"

    private val memoryCache =
        object : LruCache<String, ImageBitmap>(MAX_MEMORY_BYTES) {
            override fun sizeOf(key: String, value: ImageBitmap): Int =
                value.width * value.height * 4
        }

    private val failedUrls = ConcurrentHashMap.newKeySet<String>()
    private val inFlightMutexes = ConcurrentHashMap<String, Mutex>()

    fun peekMemory(url: String, maxWidthPx: Int): ImageBitmap? {
        if (url.isBlank()) return null
        val upgraded = RssParser.upgradeThumbnailUrl(url.trim())
        return memoryCache.get(cacheKey(upgraded, maxWidthPx))
    }

    suspend fun load(context: Context, url: String, maxWidthPx: Int = 720): ImageBitmap? {
        val rawUrl = url.trim()
        if (rawUrl.isBlank()) return null
        val cleanUrl = RssParser.upgradeThumbnailUrl(rawUrl)
        if (failedUrls.contains(cleanUrl)) return null
        val key = cacheKey(cleanUrl, maxWidthPx)
        memoryCache.get(key)?.let { return it }

        val mutex = inFlightMutexes.getOrPut(cleanUrl) { Mutex() }
        return mutex.withLock {
            memoryCache.get(key)?.let { return@withLock it }
            if (failedUrls.contains(cleanUrl)) return@withLock null
            withContext(Dispatchers.IO) {
                val diskFile = File(cacheDir(context), "${sha256(cleanUrl)}.img")
                val bytes =
                    if (diskFile.isFile && diskFile.length() > 0L) {
                        runCatching {
                            diskFile.setLastModified(System.currentTimeMillis())
                            diskFile.readBytes()
                        }.getOrNull()
                    } else {
                        downloadImageBytes(cleanUrl)?.also { downloaded ->
                            runCatching {
                                diskFile.writeBytes(downloaded)
                                trimDiskCacheIfNeeded(cacheDir(context))
                            }
                        }
                    }

                if (bytes == null || bytes.isEmpty()) {
                    failedUrls.add(cleanUrl)
                    return@withContext null
                }

                val bitmap = decodeSampledBitmap(bytes, maxWidthPx)
                if (bitmap == null) {
                    failedUrls.add(cleanUrl)
                    runCatching { diskFile.delete() }
                    return@withContext null
                }

                val imageBitmap = bitmap.asImageBitmap()
                memoryCache.put(key, imageBitmap)
                imageBitmap
            }
        }
    }

    fun clearDiskCache(context: Context) {
        memoryCache.evictAll()
        failedUrls.clear()
        runCatching {
            cacheDir(context).listFiles()?.forEach { it.delete() }
        }
    }

    private fun cacheDir(context: Context): File =
        File(context.cacheDir, DISK_CACHE_DIR).apply { if (!exists()) mkdirs() }

    private fun cacheKey(url: String, maxWidthPx: Int): String = "$url|w$maxWidthPx"

    private fun downloadImageBytes(rawUrl: String): ByteArray? {
        var currentUrl = rawUrl
        repeat(MAX_REDIRECTS) {
            val conn =
                runCatching {
                    (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        instanceFollowRedirects = false
                        connectTimeout = CONNECT_TIMEOUT_MS
                        readTimeout = READ_TIMEOUT_MS
                        setRequestProperty("User-Agent", USER_AGENT)
                        setRequestProperty("Accept", "image/*,*/*;q=0.8")
                    }
                }.getOrNull() ?: return null
            try {
                val code = conn.responseCode
                if (code in 300..399) {
                    val location = conn.getHeaderField("Location")?.trim().orEmpty()
                    if (location.isBlank()) return null
                    currentUrl = runCatching { URI(currentUrl).resolve(location).toString() }.getOrNull() ?: return null
                    return@repeat
                }
                if (code !in 200..299) return null
                val contentLength = conn.contentLengthLong
                if (contentLength > 10L * 1024 * 1024) return null // Skip absurdly huge files (>10MB)
                return conn.inputStream.use { input ->
                    val out = java.io.ByteArrayOutputStream()
                    val buf = ByteArray(8192)
                    var total = 0L
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        total += read
                        if (total > 10L * 1024 * 1024) return null
                        out.write(buf, 0, read)
                    }
                    out.toByteArray()
                }
            } catch (_: Exception) {
                return null
            } finally {
                conn.disconnect()
            }
        }
        return null
    }

    private fun decodeSampledBitmap(bytes: ByteArray, maxWidthPx: Int): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
        // Reject tiny tracking pixels.
        if (bounds.outWidth < 48 || bounds.outHeight < 48) return@runCatching null

        var sampleSize = 1
        while (bounds.outWidth / (sampleSize * 2) >= maxWidthPx) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888 // Avoid dark-gradient color banding from RGB_565
        }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }.getOrNull()

    private fun trimDiskCacheIfNeeded(dir: File) {
        val files = dir.listFiles()?.toMutableList() ?: return
        var total = files.sumOf { it.length() }
        if (total <= MAX_DISK_BYTES) return
        files.sortBy { it.lastModified() }
        for (file in files) {
            if (total <= MAX_DISK_BYTES * 0.75) break
            val size = file.length()
            if (file.delete()) total -= size
        }
    }

    private fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.take(16).joinToString("") { "%02x".format(it) }
    }
}
