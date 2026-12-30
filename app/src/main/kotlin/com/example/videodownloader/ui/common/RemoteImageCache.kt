package com.example.videodownloader.ui.common

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.videodownloader.data.NetworkProxyHelper
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Bounded in-memory LRU + disk cache for remote thumbnails and cover art with two-pass
 * `inSampleSize` downsampling and in-flight request deduplication.
 */
object RemoteImageCache {
  private const val MAX_MEMORY_BYTES = 16 * 1024 * 1024 // 16 MB
  private const val MAX_DISK_BYTES = 30L * 1024L * 1024L // 30 MB
  private const val MAX_IMAGE_DOWNLOAD_BYTES = 5 * 1024 * 1024
  private const val TARGET_MAX_DIMENSION = 420

  private val memoryCache =
    object : LruCache<String, ImageBitmap>(MAX_MEMORY_BYTES) {
      override fun sizeOf(key: String, value: ImageBitmap): Int =
        (value.width * value.height * 2).coerceAtLeast(1)
    }

  private val inFlight = ConcurrentHashMap<String, CompletableDeferred<ImageBitmap?>>()
  private val diskTrimLock = Any()

  suspend fun load(
    url: String,
    context: Context? = null,
  ): ImageBitmap? {
    val cleanUrl = url.trim()
    if (cleanUrl.isEmpty()) return null
    memoryCache.get(cleanUrl)?.let { return it }

    val existingDeferred = inFlight[cleanUrl]
    if (existingDeferred != null) {
      return existingDeferred.await()
    }

    val newDeferred = CompletableDeferred<ImageBitmap?>()
    val race = inFlight.putIfAbsent(cleanUrl, newDeferred)
    if (race != null) {
      return race.await()
    }

    return try {
      val bitmap =
        withContext(Dispatchers.IO) {
          val cacheFile = context?.let { diskFileFor(it, cleanUrl) }
          if (cacheFile != null && cacheFile.isFile && cacheFile.length() > 0L) {
            val fromDisk = runCatching { cacheFile.readBytes() }.getOrNull()?.let(::decodeBounded)
            if (fromDisk != null) {
              runCatching { cacheFile.setLastModified(System.currentTimeMillis()) }
              return@withContext fromDisk
            }
          }

          val downloadedBytes = fetchImageBytes(cleanUrl) ?: return@withContext null
          val decoded = decodeBounded(downloadedBytes) ?: return@withContext null
          if (cacheFile != null) {
            runCatching {
              cacheFile.parentFile?.mkdirs()
              cacheFile.writeBytes(downloadedBytes)
              trimDiskCacheIfNeeded(cacheFile.parentFile)
            }
          }
          decoded
        }
      if (bitmap != null) {
        memoryCache.put(cleanUrl, bitmap)
      }
      newDeferred.complete(bitmap)
      bitmap
    } catch (e: CancellationException) {
      newDeferred.cancel(e)
      throw e
    } catch (e: Exception) {
      newDeferred.complete(null)
      null
    } finally {
      inFlight.remove(cleanUrl, newDeferred)
    }
  }

  private fun fetchImageBytes(imageUrl: String): ByteArray? =
    runCatching {
      val conn =
        NetworkProxyHelper.openConnection(imageUrl).apply {
          connectTimeout = 6_000
          readTimeout = 8_000
          instanceFollowRedirects = true
          setRequestProperty("User-Agent", "Mozilla/5.0 (Android)")
        }
      try {
        if (conn.responseCode !in 200..299) return@runCatching null
        conn.inputStream.use { input ->
          val out = ByteArrayOutputStream()
          val buf = ByteArray(8 * 1024)
          var total = 0
          while (true) {
            val read = input.read(buf)
            if (read < 0) break
            total += read
            if (total > MAX_IMAGE_DOWNLOAD_BYTES) return@runCatching null
            out.write(buf, 0, read)
          }
          out.toByteArray()
        }
      } finally {
        conn.disconnect()
      }
    }.getOrNull()

  private fun decodeBounded(bytes: ByteArray): ImageBitmap? {
    if (bytes.isEmpty()) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    var sampleSize = 1
    while (bounds.outWidth / sampleSize > TARGET_MAX_DIMENSION * 2 ||
      bounds.outHeight / sampleSize > TARGET_MAX_DIMENSION * 2
    ) {
      sampleSize *= 2
    }
    val decodeOpts =
      BitmapFactory.Options().apply {
        inSampleSize = sampleSize
        inPreferredConfig = Bitmap.Config.RGB_565
      }
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)?.asImageBitmap()
  }

  private fun diskFileFor(context: Context, url: String): File {
    val digest = MessageDigest.getInstance("SHA-256").digest(url.toByteArray(Charsets.UTF_8))
    val key = digest.joinToString("") { "%02x".format(it) }
    return File(File(context.cacheDir, "img_cache"), "$key.img")
  }

  private fun trimDiskCacheIfNeeded(dir: File?) {
    if (dir == null || !dir.isDirectory) return
    synchronized(diskTrimLock) {
      val files = dir.listFiles()?.filter { it.isFile } ?: return
      var total = files.sumOf { it.length() }
      if (total <= MAX_DISK_BYTES) return
      val sortedOldestFirst = files.sortedBy { it.lastModified() }
      for (file in sortedOldestFirst) {
        if (total <= MAX_DISK_BYTES * 8 / 10) break
        val len = file.length()
        if (file.delete()) {
          total -= len
        }
      }
    }
  }
}
