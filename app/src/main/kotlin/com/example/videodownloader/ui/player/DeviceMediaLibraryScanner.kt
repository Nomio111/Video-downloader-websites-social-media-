package com.example.videodownloader.ui.player

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import androidx.core.content.ContextCompat
import com.example.videodownloader.data.DownloadedItem
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class DeviceMediaItem(
  val id: String,
  val title: String,
  val contentUri: String,
  val mimeType: String,
  val sizeBytes: Long,
  val durationMs: Long,
  val dateAddedMs: Long,
  val folderName: String,
  val folderKey: String,
  val isAudio: Boolean,
  val artist: String = "",
  val album: String = "",
) {
  fun toDownloadedItem(): DownloadedItem =
    DownloadedItem(
      id = id,
      fileName = title,
      contentUri = contentUri,
      mimeType = mimeType,
      sizeBytes = sizeBytes,
      savedLocation = folderName,
      dateAddedMs = dateAddedMs,
    )
}

data class MediaFolderSummary(
  val folderKey: String,
  val displayName: String,
  val items: List<DeviceMediaItem>,
  val latestAddedMs: Long,
  val hasNewItems: Boolean,
)

enum class PlayerFolderSortOrder {
  NAME_ASC,
  COUNT_DESC,
  RECENT_DESC;

  fun next(): PlayerFolderSortOrder =
    when (this) {
      NAME_ASC -> COUNT_DESC
      COUNT_DESC -> RECENT_DESC
      RECENT_DESC -> NAME_ASC
    }
}

data class UserMediaPlaylist(
  val id: String,
  val name: String,
  val itemUris: List<String>,
  val createdAtMs: Long,
)

/** Pure Kotlin grouping, sorting, resume-progress, and playlist management helpers. */
object DeviceMediaLibraryHelper {
  const val NEW_BADGE_WINDOW_MS = 48L * 60L * 60L * 1000L
  const val RECENT_WINDOW_MS = 7L * 24L * 60L * 60L * 1000L

  fun extractFolderName(bucketName: String?, relativePath: String?, fallbackName: String): String {
    val cleanBucket = bucketName?.trim()?.takeIf { it.isNotEmpty() }
    if (cleanBucket != null) return cleanBucket
    val cleanRel =
      relativePath
        ?.trim()
        ?.trimEnd('/', '\\')
        ?.substringAfterLast('/')
        ?.substringAfterLast('\\')
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
    return cleanRel ?: fallbackName
  }

  private fun normalizeUriForDedupe(uri: String): String =
    uri
      .trim()
      .replace("://media/external_primary/", "://media/external/", ignoreCase = true)
      .trimEnd('/')

  private fun fileFingerprintForDedupe(item: DeviceMediaItem): String? {
    if (item.sizeBytes <= 0L) return null
    val cleanTitle = item.title.trim().lowercase(Locale.ROOT)
    if (cleanTitle.isEmpty()) return null
    return "${if (item.isAudio) "a" else "v"}|${item.sizeBytes}|$cleanTitle"
  }

  private fun dedupeItems(items: List<DeviceMediaItem>): List<DeviceMediaItem> {
    val result = ArrayList<DeviceMediaItem>(items.size)
    val seenUris = HashSet<String>(items.size)
    val seenFingerprints = HashSet<String>(items.size)
    for (item in items) {
      val uriKey = normalizeUriForDedupe(item.contentUri)
      if (uriKey.isEmpty() || uriKey in seenUris) continue
      val fp = fileFingerprintForDedupe(item)
      if (fp != null && fp in seenFingerprints) continue
      seenUris.add(uriKey)
      if (fp != null) seenFingerprints.add(fp)
      result.add(item)
    }
    return result
  }

  fun mergeAndDedupe(primary: List<DeviceMediaItem>, fallback: List<DeviceMediaItem>): List<DeviceMediaItem> {
    val seenUris = LinkedHashMap<String, DeviceMediaItem>(primary.size + fallback.size)
    val seenFingerprints = HashSet<String>(primary.size + fallback.size)
    primary.forEach { item ->
      val uriKey = normalizeUriForDedupe(item.contentUri)
      if (uriKey.isEmpty() || seenUris.containsKey(uriKey)) return@forEach
      val fp = fileFingerprintForDedupe(item)
      if (fp != null && fp in seenFingerprints) return@forEach
      seenUris[uriKey] = item
      if (fp != null) seenFingerprints.add(fp)
    }
    fallback.forEach { item ->
      val uriKey = normalizeUriForDedupe(item.contentUri)
      if (uriKey.isEmpty() || seenUris.containsKey(uriKey)) return@forEach
      val fp = fileFingerprintForDedupe(item)
      if (fp != null && fp in seenFingerprints) return@forEach
      seenUris[uriKey] = item
      if (fp != null) seenFingerprints.add(fp)
    }
    return seenUris.values.sortedByDescending { it.dateAddedMs }
  }

  fun groupByFolder(
    items: List<DeviceMediaItem>,
    nowMs: Long,
    sortOrder: PlayerFolderSortOrder = PlayerFolderSortOrder.NAME_ASC,
    searchQuery: String = "",
  ): List<MediaFolderSummary> {
    val query = searchQuery.trim().lowercase(Locale.ROOT)
    val filtered =
      if (query.isEmpty()) {
        items
      } else {
        items.filter {
          it.title.lowercase(Locale.ROOT).contains(query) ||
            it.folderName.lowercase(Locale.ROOT).contains(query)
        }
      }
    val groups =
      filtered
        .groupBy { it.folderKey }
        .map { (key, list) ->
          val sortedList = list.sortedByDescending { it.dateAddedMs }
          val latest = sortedList.maxOfOrNull { it.dateAddedMs } ?: 0L
          val hasNew = latest > 0L && (nowMs - latest) in 0L..NEW_BADGE_WINDOW_MS
          MediaFolderSummary(
            folderKey = key,
            displayName = sortedList.first().folderName,
            items = sortedList,
            latestAddedMs = latest,
            hasNewItems = hasNew,
          )
        }
    return when (sortOrder) {
      PlayerFolderSortOrder.NAME_ASC -> groups.sortedBy { it.displayName.lowercase(Locale.ROOT) }
      PlayerFolderSortOrder.COUNT_DESC -> groups.sortedWith(compareByDescending<MediaFolderSummary> { it.items.size }.thenBy { it.displayName.lowercase(Locale.ROOT) })
      PlayerFolderSortOrder.RECENT_DESC -> groups.sortedByDescending { it.latestAddedMs }
    }
  }

  fun recentItems(items: List<DeviceMediaItem>, nowMs: Long, maxCount: Int = 30): List<DeviceMediaItem> {
    val unique = dedupeItems(items)
    val withinWeek = unique.filter { it.dateAddedMs > 0L && (nowMs - it.dateAddedMs) in 0L..RECENT_WINDOW_MS }
    val source = if (withinWeek.isNotEmpty()) withinWeek else unique
    return source.sortedByDescending { it.dateAddedMs }.take(maxCount)
  }

  fun continueWatchingVideos(
    allVideos: List<DeviceMediaItem>,
    recentWatchedUris: List<String>,
    savedPositions: Map<String, Long>,
    positionUpdatedAtMs: Map<String, Long> = emptyMap(),
    excludedUris: Set<String> = emptySet(),
    maxCount: Int = 10,
  ): List<DeviceMediaItem> {
    if (allVideos.isEmpty() || maxCount <= 0) return emptyList()
    val visibleVideos =
      dedupeItems(
        if (excludedUris.isEmpty()) allVideos else allVideos.filterNot { it.contentUri in excludedUris },
      )
    if (visibleVideos.isEmpty()) return emptyList()
    val byUri = visibleVideos.associateBy { it.contentUri }
    val result = linkedMapOf<String, DeviceMediaItem>()
    for (uri in recentWatchedUris) {
      val video = byUri[uri] ?: continue
      result.putIfAbsent(video.contentUri, video)
      if (result.size >= maxCount) return result.values.toList()
    }
    val withProgress =
      visibleVideos
        .filter { (savedPositions[it.contentUri] ?: 0L) > 0L && it.contentUri !in result }
        .sortedWith(
          compareByDescending<DeviceMediaItem> { positionUpdatedAtMs[it.contentUri] ?: 0L }
            .thenByDescending { it.dateAddedMs },
        )
    for (video in withProgress) {
      result.putIfAbsent(video.contentUri, video)
      if (result.size >= maxCount) return result.values.toList()
    }
    for (video in visibleVideos.sortedByDescending { it.dateAddedMs }) {
      result.putIfAbsent(video.contentUri, video)
      if (result.size >= maxCount) return result.values.toList()
    }
    return result.values.toList()
  }

  fun computeResumeProgressFraction(savedPositionMs: Long, durationMs: Long): Float {
    if (savedPositionMs <= 0L || durationMs <= 0L) return 0f
    return (savedPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
  }

  fun createPlaylist(
    existing: List<UserMediaPlaylist>,
    name: String,
    initialUris: List<String> = emptyList(),
    id: String,
    nowMs: Long,
  ): List<UserMediaPlaylist> {
    val cleanName = name.trim()
    if (cleanName.isEmpty()) return existing
    val created =
      UserMediaPlaylist(
        id = id,
        name = cleanName,
        itemUris = initialUris.filter { it.isNotBlank() }.distinct(),
        createdAtMs = nowMs,
      )
    return listOf(created) + existing
  }

  fun addItemsToPlaylist(
    existing: List<UserMediaPlaylist>,
    playlistId: String,
    uris: List<String>,
  ): List<UserMediaPlaylist> {
    val cleanUris = uris.filter { it.isNotBlank() }
    if (cleanUris.isEmpty()) return existing
    return existing.map { pl ->
      if (pl.id == playlistId) {
        pl.copy(itemUris = (pl.itemUris + cleanUris).distinct())
      } else {
        pl
      }
    }
  }

  fun removeItemFromPlaylist(
    existing: List<UserMediaPlaylist>,
    playlistId: String,
    uri: String,
  ): List<UserMediaPlaylist> =
    existing.map { pl ->
      if (pl.id == playlistId) pl.copy(itemUris = pl.itemUris.filterNot { it == uri }) else pl
    }

  fun deletePlaylist(existing: List<UserMediaPlaylist>, playlistId: String): List<UserMediaPlaylist> =
    existing.filterNot { it.id == playlistId }

  fun renamePlaylist(existing: List<UserMediaPlaylist>, playlistId: String, newName: String): List<UserMediaPlaylist> {
    val clean = newName.trim()
    if (clean.isEmpty()) return existing
    return existing.map { pl -> if (pl.id == playlistId) pl.copy(name = clean) else pl }
  }
}

/** Android MediaStore scanner and thumbnail LRU cache for the Player Library Hub. */
object DeviceMediaLibraryScanner {
  private val thumbnailCache = LruCache<String, Bitmap>(48)

  fun requiredMediaPermissions(): Array<String> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      arrayOf(Manifest.permission.READ_MEDIA_VIDEO, Manifest.permission.READ_MEDIA_AUDIO)
    } else {
      arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

  fun hasVideoReadPermission(context: Context): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED
    } else {
      ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
    }

  fun hasAudioReadPermission(context: Context): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_AUDIO) == PackageManager.PERMISSION_GRANTED
    } else {
      ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
    }

  suspend fun scanVideos(
    context: Context,
    appDownloadedItems: List<DownloadedItem>,
    fallbackFolderName: String = "VideoDownloader",
  ): List<DeviceMediaItem> =
    withContext(Dispatchers.IO) {
      val scanned =
        if (hasVideoReadPermission(context)) {
          queryMediaStoreVideos(context, fallbackFolderName)
        } else {
          emptyList()
        }
      val appVideos =
        appDownloadedItems
          .filter { it.mimeType.startsWith("video/", ignoreCase = true) }
          .map { item ->
            val folder = DeviceMediaLibraryHelper.extractFolderName(null, item.savedLocation, fallbackFolderName)
            DeviceMediaItem(
              id = item.id,
              title = item.fileName,
              contentUri = item.contentUri,
              mimeType = item.mimeType,
              sizeBytes = item.sizeBytes,
              durationMs = 0L,
              dateAddedMs = item.dateAddedMs,
              folderName = folder,
              folderKey = folder.lowercase(Locale.ROOT),
              isAudio = false,
            )
          }
      DeviceMediaLibraryHelper.mergeAndDedupe(scanned, appVideos)
    }

  suspend fun scanAudio(
    context: Context,
    appDownloadedItems: List<DownloadedItem>,
    fallbackFolderName: String = "Music",
  ): List<DeviceMediaItem> =
    withContext(Dispatchers.IO) {
      val scanned =
        if (hasAudioReadPermission(context)) {
          queryMediaStoreAudio(context, fallbackFolderName)
        } else {
          emptyList()
        }
      val appAudio =
        appDownloadedItems
          .filter { it.mimeType.startsWith("audio/", ignoreCase = true) }
          .map { item ->
            val folder = DeviceMediaLibraryHelper.extractFolderName(null, item.savedLocation, fallbackFolderName)
            DeviceMediaItem(
              id = item.id,
              title = item.fileName,
              contentUri = item.contentUri,
              mimeType = item.mimeType,
              sizeBytes = item.sizeBytes,
              durationMs = 0L,
              dateAddedMs = item.dateAddedMs,
              folderName = folder,
              folderKey = folder.lowercase(Locale.ROOT),
              isAudio = true,
            )
          }
      DeviceMediaLibraryHelper.mergeAndDedupe(scanned, appAudio)
    }

  suspend fun loadVideoThumbnail(context: Context, contentUri: String): Bitmap? {
    thumbnailCache.get(contentUri)?.let { return it }
    return withContext(Dispatchers.IO) {
      val bitmap =
        runCatching {
          val uri = Uri.parse(contentUri)
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            context.contentResolver.loadThumbnail(uri, Size(320, 180), null)
          } else {
            val retriever = MediaMetadataRetriever()
            try {
              retriever.setDataSource(context, uri)
              retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.frameAtTime
            } finally {
              runCatching { retriever.release() }
            }
          }
        }.getOrNull()
      if (bitmap != null) {
        thumbnailCache.put(contentUri, bitmap)
      }
      bitmap
    }
  }

  private fun queryMediaStoreVideos(context: Context, fallbackFolderName: String): List<DeviceMediaItem> {
    val result = mutableListOf<DeviceMediaItem>()
    val projection =
      buildList {
        add(MediaStore.Video.Media._ID)
        add(MediaStore.Video.Media.DISPLAY_NAME)
        add(MediaStore.Video.Media.MIME_TYPE)
        add(MediaStore.Video.Media.SIZE)
        add(MediaStore.Video.Media.DURATION)
        add(MediaStore.Video.Media.DATE_ADDED)
        add(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          add(MediaStore.Video.Media.RELATIVE_PATH)
        }
      }.toTypedArray()

    runCatching {
      context.contentResolver.query(
        MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
        projection,
        null,
        null,
        "${MediaStore.Video.Media.DATE_ADDED} DESC",
      )?.use { cursor ->
        val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
        val nameCol = cursor.getColumnIndex(MediaStore.Video.Media.DISPLAY_NAME)
        val mimeCol = cursor.getColumnIndex(MediaStore.Video.Media.MIME_TYPE)
        val sizeCol = cursor.getColumnIndex(MediaStore.Video.Media.SIZE)
        val durCol = cursor.getColumnIndex(MediaStore.Video.Media.DURATION)
        val dateCol = cursor.getColumnIndex(MediaStore.Video.Media.DATE_ADDED)
        val bucketCol = cursor.getColumnIndex(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
        val relCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) cursor.getColumnIndex(MediaStore.Video.Media.RELATIVE_PATH) else -1

        while (cursor.moveToNext()) {
          val id = cursor.getLong(idCol)
          val uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)
          val name = if (nameCol >= 0) cursor.getString(nameCol).orEmpty() else ""
          if (name.isBlank()) continue
          val mime = if (mimeCol >= 0) cursor.getString(mimeCol).orEmpty().ifBlank { "video/mp4" } else "video/mp4"
          val size = if (sizeCol >= 0) cursor.getLong(sizeCol).coerceAtLeast(0L) else 0L
          val duration = if (durCol >= 0) cursor.getLong(durCol).coerceAtLeast(0L) else 0L
          val dateAddedMs = if (dateCol >= 0) cursor.getLong(dateCol).coerceAtLeast(0L) * 1000L else 0L
          val bucket = if (bucketCol >= 0) cursor.getString(bucketCol) else null
          val rel = if (relCol >= 0) cursor.getString(relCol) else null
          val folder = DeviceMediaLibraryHelper.extractFolderName(bucket, rel, fallbackFolderName)
          result +=
            DeviceMediaItem(
              id = uri.toString(),
              title = name,
              contentUri = uri.toString(),
              mimeType = mime,
              sizeBytes = size,
              durationMs = duration,
              dateAddedMs = dateAddedMs,
              folderName = folder,
              folderKey = folder.lowercase(Locale.ROOT),
              isAudio = false,
            )
        }
      }
    }
    return result
  }

  private fun queryMediaStoreAudio(context: Context, fallbackFolderName: String): List<DeviceMediaItem> {
    val result = mutableListOf<DeviceMediaItem>()
    val projection =
      buildList {
        add(MediaStore.Audio.Media._ID)
        add(MediaStore.Audio.Media.DISPLAY_NAME)
        add(MediaStore.Audio.Media.MIME_TYPE)
        add(MediaStore.Audio.Media.SIZE)
        add(MediaStore.Audio.Media.DURATION)
        add(MediaStore.Audio.Media.DATE_ADDED)
        add(MediaStore.Audio.Media.ARTIST)
        add(MediaStore.Audio.Media.ALBUM)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          add(MediaStore.Audio.Media.BUCKET_DISPLAY_NAME)
          add(MediaStore.Audio.Media.RELATIVE_PATH)
        }
      }.toTypedArray()

    runCatching {
      context.contentResolver.query(
        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
        projection,
        null,
        null,
        "${MediaStore.Audio.Media.DATE_ADDED} DESC",
      )?.use { cursor ->
        val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
        val nameCol = cursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
        val mimeCol = cursor.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
        val sizeCol = cursor.getColumnIndex(MediaStore.Audio.Media.SIZE)
        val durCol = cursor.getColumnIndex(MediaStore.Audio.Media.DURATION)
        val dateCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
        val artistCol = cursor.getColumnIndex(MediaStore.Audio.Media.ARTIST)
        val albumCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM)
        val bucketCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) cursor.getColumnIndex(MediaStore.Audio.Media.BUCKET_DISPLAY_NAME) else -1
        val relCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH) else -1

        while (cursor.moveToNext()) {
          val id = cursor.getLong(idCol)
          val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
          val name = if (nameCol >= 0) cursor.getString(nameCol).orEmpty() else ""
          if (name.isBlank()) continue
          val mime = if (mimeCol >= 0) cursor.getString(mimeCol).orEmpty().ifBlank { "audio/mpeg" } else "audio/mpeg"
          val size = if (sizeCol >= 0) cursor.getLong(sizeCol).coerceAtLeast(0L) else 0L
          val duration = if (durCol >= 0) cursor.getLong(durCol).coerceAtLeast(0L) else 0L
          val dateAddedMs = if (dateCol >= 0) cursor.getLong(dateCol).coerceAtLeast(0L) * 1000L else 0L
          val artist = if (artistCol >= 0) cursor.getString(artistCol).orEmpty().trim() else ""
          val album = if (albumCol >= 0) cursor.getString(albumCol).orEmpty().trim() else ""
          val bucket = if (bucketCol >= 0) cursor.getString(bucketCol) else null
          val rel = if (relCol >= 0) cursor.getString(relCol) else null
          val folder = DeviceMediaLibraryHelper.extractFolderName(bucket, rel, fallbackFolderName)
          result +=
            DeviceMediaItem(
              id = uri.toString(),
              title = name,
              contentUri = uri.toString(),
              mimeType = mime,
              sizeBytes = size,
              durationMs = duration,
              dateAddedMs = dateAddedMs,
              folderName = folder,
              folderKey = folder.lowercase(Locale.ROOT),
              isAudio = true,
              artist = artist,
              album = album,
            )
        }
      }
    }
    return result
  }
}
