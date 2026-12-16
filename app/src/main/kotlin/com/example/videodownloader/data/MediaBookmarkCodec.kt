package com.example.videodownloader.data

/**
 * Pure-Kotlin JSON persistence codec and release-tracking helpers for [MediaBookmark].
 * Reuses [PlaylistJsonParser.JsonScanner] so all encoding, decoding, and update comparisons
 * run on standard JVM tests without Android `org.json` dependencies.
 */
object MediaBookmarkCodec {
  const val MAX_BOOKMARKS = 120

  fun encode(bookmarks: List<MediaBookmark>): String {
    val sb = StringBuilder(bookmarks.size * 180 + 8)
    sb.append('[')
    bookmarks.take(MAX_BOOKMARKS).forEachIndexed { index, b ->
      if (index > 0) sb.append(',')
      sb.append('{')
      sb.appendStringField("id", b.id, first = true)
      sb.appendStringField("kind", b.kind.name)
      sb.appendStringField("title", b.title)
      sb.appendNullableStringField("subtitle", b.subtitle)
      sb.appendNullableStringField("thumbnailUrl", b.thumbnailUrl)
      sb.appendStringField("targetUrl", b.targetUrl)
      sb.appendStringField("webUrl", b.webUrl)
      sb.appendStringField("sourceLabel", b.sourceLabel)
      sb.appendNullableStringField("author", b.author)
      sb.appendNullableStringField("authorId", b.authorId)
      sb.appendNumberField("lastKnownCount", b.lastKnownCount.toLong())
      sb.appendNullableStringField("latestReleaseLabel", b.latestReleaseLabel)
      sb.appendNumberField("newUpdatesCount", b.newUpdatesCount.toLong())
      sb.appendNullableStringField("latestUpdateLabel", b.latestUpdateLabel)
      sb.appendNumberField("lastCheckedAtMs", b.lastCheckedAtMs)
      sb.appendNumberField("addedAtMs", b.addedAtMs)
      sb.append('}')
    }
    sb.append(']')
    return sb.toString()
  }

  fun decode(raw: String?): List<MediaBookmark> {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty()) return emptyList()
    val arr =
      runCatching { PlaylistJsonParser.JsonScanner(trimmed).parseValue() as? PlaylistJsonParser.JsonValue.Arr }
        .getOrNull() ?: return emptyList()

    return arr.items
      .mapNotNull { node ->
        val obj = node as? PlaylistJsonParser.JsonValue.Obj ?: return@mapNotNull null
        val id = obj.string("id")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
        val kindName = obj.string("kind")?.trim().orEmpty()
        val kind = SavedMediaKind.entries.firstOrNull { it.name == kindName } ?: return@mapNotNull null
        val title = obj.string("title")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
        val targetUrl = obj.string("targetUrl")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
        val webUrl = obj.string("webUrl")?.trim()?.takeIf { it.isNotEmpty() } ?: targetUrl
        val sourceLabel = obj.string("sourceLabel")?.trim()?.takeIf { it.isNotEmpty() } ?: ""
        MediaBookmark(
          id = id,
          kind = kind,
          title = title,
          subtitle = obj.string("subtitle"),
          thumbnailUrl = obj.string("thumbnailUrl"),
          targetUrl = targetUrl,
          webUrl = webUrl,
          sourceLabel = sourceLabel,
          author = obj.string("author"),
          authorId = obj.string("authorId"),
          lastKnownCount = (obj.int("lastKnownCount") ?: 0).coerceAtLeast(0),
          latestReleaseLabel = obj.string("latestReleaseLabel"),
          newUpdatesCount = (obj.int("newUpdatesCount") ?: 0).coerceAtLeast(0),
          latestUpdateLabel = obj.string("latestUpdateLabel"),
          lastCheckedAtMs = (obj.long("lastCheckedAtMs") ?: 0L).coerceAtLeast(0L),
          addedAtMs = (obj.long("addedAtMs") ?: 0L).coerceAtLeast(0L),
        )
      }
      .take(MAX_BOOKMARKS)
  }

  fun bookmarkIdForBook(item: BookSearchResult): String =
    "book_${item.targetUrl}"

  fun bookmarkIdForCinema(item: CinemaSearchResult): String =
    "movie_${item.downloadUrl}"

  fun forBookOrManga(
    item: BookSearchResult,
    knownChapters: List<MangaChapter> = emptyList(),
    nowMs: Long = System.currentTimeMillis(),
  ): MediaBookmark {
    val kind =
      when {
        item.isAudiobook -> SavedMediaKind.AUDIOBOOK
        item.hasDownloadableChapters || item.isManga -> SavedMediaKind.MANGA
        else -> SavedMediaKind.BOOK
      }
    val subtitle =
      listOfNotNull(item.author, item.year, item.sourceLabel)
        .filter { it.isNotBlank() }
        .joinToString(" • ")
        .takeIf { it.isNotEmpty() }
    val latestChapter = latestMangaChapterLabel(knownChapters)
    return MediaBookmark(
      id = bookmarkIdForBook(item),
      kind = kind,
      title = item.title,
      subtitle = subtitle,
      thumbnailUrl = item.thumbnailUrl,
      targetUrl = item.targetUrl,
      webUrl = item.webUrl,
      sourceLabel = item.sourceLabel,
      author = item.author,
      lastKnownCount = knownChapters.size,
      latestReleaseLabel = latestChapter,
      lastCheckedAtMs = if (knownChapters.isNotEmpty()) nowMs else 0L,
      addedAtMs = nowMs,
    )
  }

  fun forAudiobook(
    item: BookSearchResult,
    knownChapters: List<AudiobookChapter> = emptyList(),
    nowMs: Long = System.currentTimeMillis(),
  ): MediaBookmark {
    val base = forBookOrManga(item.copy(isAudiobook = true), emptyList(), nowMs)
    val latest = latestAudiobookChapterLabel(knownChapters)
    return base.copy(
      kind = SavedMediaKind.AUDIOBOOK,
      lastKnownCount = knownChapters.size,
      latestReleaseLabel = latest,
      lastCheckedAtMs = if (knownChapters.isNotEmpty()) nowMs else 0L,
    )
  }

  fun forCinemaItem(
    item: CinemaSearchResult,
    knownEpisodes: List<CinemaSearchResult> = emptyList(),
    nowMs: Long = System.currentTimeMillis(),
  ): MediaBookmark {
    val subtitle =
      listOfNotNull(item.author, item.categoryLabel, item.year, item.sourceLabel)
        .filter { it.isNotBlank() }
        .joinToString(" • ")
        .takeIf { it.isNotEmpty() }
    val latestEp = latestCinemaEpisodeLabel(knownEpisodes) ?: item.title
    return MediaBookmark(
      id = bookmarkIdForCinema(item),
      kind = SavedMediaKind.MOVIE,
      title = CinemaSeriesHelper.extractSeriesBaseTitle(item.title).ifBlank { item.title },
      subtitle = subtitle,
      thumbnailUrl = item.thumbnailUrl,
      targetUrl = item.downloadUrl,
      webUrl = item.downloadUrl,
      sourceLabel = item.sourceLabel,
      author = item.author,
      authorId = item.authorId,
      lastKnownCount = knownEpisodes.size,
      latestReleaseLabel = latestEp,
      lastCheckedAtMs = if (knownEpisodes.isNotEmpty()) nowMs else 0L,
      addedAtMs = nowMs,
    )
  }

  fun applyMangaFeedUpdate(
    bookmark: MediaBookmark,
    chapters: List<MangaChapter>,
    checkedAtMs: Long = System.currentTimeMillis(),
  ): MediaBookmark =
    applyFeedUpdate(
      bookmark = bookmark,
      itemCount = chapters.size,
      latestLabel = latestMangaChapterLabel(chapters),
      checkedAtMs = checkedAtMs,
    )

  fun applyAudiobookFeedUpdate(
    bookmark: MediaBookmark,
    chapters: List<AudiobookChapter>,
    checkedAtMs: Long = System.currentTimeMillis(),
  ): MediaBookmark =
    applyFeedUpdate(
      bookmark = bookmark,
      itemCount = chapters.size,
      latestLabel = latestAudiobookChapterLabel(chapters),
      checkedAtMs = checkedAtMs,
    )

  fun applyCinemaSeriesUpdate(
    bookmark: MediaBookmark,
    episodes: List<CinemaSearchResult>,
    checkedAtMs: Long = System.currentTimeMillis(),
  ): MediaBookmark =
    applyFeedUpdate(
      bookmark = bookmark,
      itemCount = episodes.size,
      latestLabel = latestCinemaEpisodeLabel(episodes),
      checkedAtMs = checkedAtMs,
    )

  fun latestAudiobookChapterLabel(chapters: List<AudiobookChapter>): String? =
    chapters.lastOrNull()?.let { ch -> "Ch. ${ch.sectionNumber}: ${ch.title}" }

  private fun applyFeedUpdate(
    bookmark: MediaBookmark,
    itemCount: Int,
    latestLabel: String?,
    checkedAtMs: Long,
  ): MediaBookmark {
    if (itemCount <= 0) {
      return bookmark.copy(lastCheckedAtMs = checkedAtMs)
    }
    if (bookmark.lastKnownCount <= 0) {
      return bookmark.copy(
        lastKnownCount = itemCount,
        latestReleaseLabel = latestLabel ?: bookmark.latestReleaseLabel,
        newUpdatesCount = 0,
        latestUpdateLabel = null,
        lastCheckedAtMs = checkedAtMs,
      )
    }
    val delta = itemCount - bookmark.lastKnownCount
    val labelChanged =
      !latestLabel.isNullOrBlank() &&
        !bookmark.latestReleaseLabel.isNullOrBlank() &&
        latestLabel != bookmark.latestReleaseLabel
    val nextNewCount =
      when {
        delta > 0 -> delta
        labelChanged -> bookmark.newUpdatesCount.coerceAtLeast(1)
        else -> 0
      }
    return bookmark.copy(
      newUpdatesCount = nextNewCount,
      latestUpdateLabel = if (nextNewCount > 0) latestLabel else null,
      lastCheckedAtMs = checkedAtMs,
    )
  }

  fun markSeen(
    bookmark: MediaBookmark,
    updatedCount: Int? = null,
    updatedLatestLabel: String? = null,
    seenAtMs: Long = System.currentTimeMillis(),
  ): MediaBookmark {
    val resolvedCount =
      updatedCount
        ?: (bookmark.lastKnownCount + bookmark.newUpdatesCount).coerceAtLeast(bookmark.lastKnownCount)
    val resolvedLatest =
      updatedLatestLabel ?: bookmark.latestUpdateLabel ?: bookmark.latestReleaseLabel
    return bookmark.copy(
      lastKnownCount = resolvedCount,
      latestReleaseLabel = resolvedLatest,
      newUpdatesCount = 0,
      latestUpdateLabel = null,
      lastCheckedAtMs = seenAtMs,
    )
  }

  fun latestMangaChapterLabel(chapters: List<MangaChapter>): String? {
    val latest = chapters.lastOrNull() ?: return null
    val numPart = latest.chapterNumber?.let { "Ch. $it" } ?: latest.title ?: "Chapter"
    val langPart = latest.language?.let { " [$it]" }.orEmpty()
    return "$numPart$langPart"
  }

  fun latestCinemaEpisodeLabel(episodes: List<CinemaSearchResult>): String? {
    if (episodes.isEmpty()) return null
    val withNumbers =
      episodes.mapNotNull { ep ->
        val num = CinemaSeriesHelper.extractEpisodeNumber(ep.title) ?: return@mapNotNull null
        num to ep
      }
    return if (withNumbers.isNotEmpty()) {
      withNumbers.maxByOrNull { it.first }?.second?.title
    } else {
      episodes.lastOrNull()?.title
    }
  }

  private fun StringBuilder.appendStringField(key: String, value: String, first: Boolean = false) {
    if (!first) append(',')
    appendJsonString(key)
    append(':')
    appendJsonString(value)
  }

  private fun StringBuilder.appendNullableStringField(key: String, value: String?, first: Boolean = false) {
    if (!first) append(',')
    appendJsonString(key)
    append(':')
    if (value == null) append("null") else appendJsonString(value)
  }

  private fun StringBuilder.appendNumberField(key: String, value: Long, first: Boolean = false) {
    if (!first) append(',')
    appendJsonString(key)
    append(':')
    append(value)
  }

  private fun StringBuilder.appendJsonString(text: String) {
    append('"')
    text.forEach { ch ->
      when (ch) {
        '\\' -> append("\\\\")
        '"' -> append("\\\"")
        '\b' -> append("\\b")
        '\u000C' -> append("\\f")
        '\n' -> append("\\n")
        '\r' -> append("\\r")
        '\t' -> append("\\t")
        else -> {
          if (ch.code < 0x20) {
            append("\\u")
            append(ch.code.toString(16).padStart(4, '0'))
          } else {
            append(ch)
          }
        }
      }
    }
    append('"')
  }
}

/** Shared persistence helper for reading/updating [MediaBookmark] subsets per screen kind. */
object MediaBookmarkStoreHelper {
  fun loadByKinds(settings: SettingsStore, kinds: Set<SavedMediaKind>): List<MediaBookmark> =
    settings.getMediaBookmarks().filter { it.kind in kinds }

  fun upsert(
    settings: SettingsStore,
    bookmark: MediaBookmark,
    visibleKinds: Set<SavedMediaKind>,
  ): List<MediaBookmark> {
    val all = settings.getMediaBookmarks().toMutableList()
    val idx = all.indexOfFirst { it.id == bookmark.id }
    if (idx >= 0) {
      all[idx] = bookmark
    } else {
      all.add(0, bookmark)
    }
    val bounded = all.take(MediaBookmarkCodec.MAX_BOOKMARKS)
    settings.setMediaBookmarks(bounded)
    return bounded.filter { it.kind in visibleKinds }
  }

  fun removeById(
    settings: SettingsStore,
    id: String,
    visibleKinds: Set<SavedMediaKind>,
  ): List<MediaBookmark> {
    val updated = settings.getMediaBookmarks().filterNot { it.id == id }
    settings.setMediaBookmarks(updated)
    return updated.filter { it.kind in visibleKinds }
  }

  fun replaceMatchingIds(
    settings: SettingsStore,
    updatesById: Map<String, MediaBookmark>,
    visibleKinds: Set<SavedMediaKind>,
  ): List<MediaBookmark> {
    if (updatesById.isEmpty()) return loadByKinds(settings, visibleKinds)
    val updated =
      settings.getMediaBookmarks().map { existing ->
        updatesById[existing.id] ?: existing
      }
    settings.setMediaBookmarks(updated)
    return updated.filter { it.kind in visibleKinds }
  }
}
