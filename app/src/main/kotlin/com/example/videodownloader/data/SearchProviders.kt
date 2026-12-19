package com.example.videodownloader.data

/**
 * Lightweight provider contracts for Music, Cinema, and Book search sources so new APIs or catalogs
 * can be registered cleanly without expanding [YoutubeDlVideoRepository].
 */
interface MusicSearchProvider {
  val source: MusicSource
  suspend fun search(query: String): List<MusicSearchResult>
}

interface CinemaSearchProvider {
  val source: CinemaSource
  fun supportsCategory(category: CinemaCategory): Boolean = true
  suspend fun search(
    query: String,
    category: CinemaCategory,
    fullLengthOnly: Boolean,
  ): List<CinemaSearchResult>
}

interface BookSearchProvider {
  val source: BookSource
  fun supportsCategory(category: BookCategory): Boolean = true
  suspend fun search(
    query: String,
    category: BookCategory,
    preferredFormat: BookFormat,
  ): List<BookSearchResult>
}

object SearchProviderRegistry {
  fun enabledOpdsCatalogs(settingsStore: SettingsStore?): List<OpdsCatalogEntry> {
    if (settingsStore == null) return emptyList()
    val migrated =
      OpdsCatalogCodec.migrateIfNeeded(
        existing = settingsStore.getOpdsCatalogs(),
        legacyUrl = settingsStore.getOpdsCatalogUrl(),
      )
    return migrated.filter { it.enabled }
  }

  fun builtInBookProviders(settingsStore: SettingsStore?): List<BookSearchProvider> =
    listOf(
      object : BookSearchProvider {
        override val source: BookSource = BookSource.MANGADEX
        override fun supportsCategory(category: BookCategory): Boolean =
          category == BookCategory.ALL || category == BookCategory.MANGA
        override suspend fun search(
          query: String,
          category: BookCategory,
          preferredFormat: BookFormat,
        ): List<BookSearchResult> = BookMetadataClient.searchMangaDex(query)
      },
      object : BookSearchProvider {
        override val source: BookSource = BookSource.LIBRIVOX
        override fun supportsCategory(category: BookCategory): Boolean =
          category == BookCategory.ALL || category == BookCategory.AUDIOBOOKS
        override suspend fun search(
          query: String,
          category: BookCategory,
          preferredFormat: BookFormat,
        ): List<BookSearchResult> = BookMetadataClient.searchLibriVox(query)
      },
      object : BookSearchProvider {
        override val source: BookSource = BookSource.OPEN_LIBRARY
        override fun supportsCategory(category: BookCategory): Boolean =
          category == BookCategory.ALL || category == BookCategory.BOOKS
        override suspend fun search(
          query: String,
          category: BookCategory,
          preferredFormat: BookFormat,
        ): List<BookSearchResult> = BookMetadataClient.searchOpenLibrary(query)
      },
      object : BookSearchProvider {
        override val source: BookSource = BookSource.GUTENDEX
        override fun supportsCategory(category: BookCategory): Boolean =
          category == BookCategory.ALL || category == BookCategory.BOOKS
        override suspend fun search(
          query: String,
          category: BookCategory,
          preferredFormat: BookFormat,
        ): List<BookSearchResult> = BookMetadataClient.searchGutendex(query)
      },
      object : BookSearchProvider {
        override val source: BookSource = BookSource.OPDS
        override fun supportsCategory(category: BookCategory): Boolean =
          category == BookCategory.ALL || category == BookCategory.BOOKS || category == BookCategory.AUDIOBOOKS
        override suspend fun search(
          query: String,
          category: BookCategory,
          preferredFormat: BookFormat,
        ): List<BookSearchResult> = searchEnabledOpdsCatalogs(query, preferredFormat, settingsStore)
      },
    )

  suspend fun searchEnabledOpdsCatalogs(
    query: String,
    preferredFormat: BookFormat,
    settingsStore: SettingsStore?,
  ): List<BookSearchResult> {
    val active = enabledOpdsCatalogs(settingsStore)
    if (active.isEmpty()) {
      return OpdsCatalogClient.searchCatalog(
        query = query,
        catalogUrl = null,
        preferredFormat = preferredFormat,
      )
    }
    if (active.size == 1) {
      return OpdsCatalogClient.searchCatalog(
        query = query,
        catalogUrl = active.first().url,
        preferredFormat = preferredFormat,
      )
    }
    return MultiSourceSearchHelper.searchInParallel(
      sources = active,
      labelOf = { it.name },
      dedupeKey = { it.targetUrl },
      fetch = { entry ->
        OpdsCatalogClient.searchCatalog(
          query = query,
          catalogUrl = entry.url,
          preferredFormat = preferredFormat,
        )
      },
    ).items
  }
}
