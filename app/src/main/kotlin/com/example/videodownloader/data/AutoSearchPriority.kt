package com.example.videodownloader.data

enum class QueryScript {
  CYRILLIC,
  LATIN,
}

data class CinemaAutoPlan(
  val script: QueryScript,
  val primarySources: List<CinemaSource>,
  val fallbackSources: List<CinemaSource>,
)

/** Detects query script (Cyrillic vs Latin) and chooses optimal AUTO source priorities. */
object AutoSearchPriority {
  fun detectQueryScript(query: String): QueryScript =
    if (query.any { ch -> ch in '\u0400'..'\u04FF' }) {
      QueryScript.CYRILLIC
    } else {
      QueryScript.LATIN
    }

  fun planCinemaAuto(
    query: String,
    category: CinemaCategory,
  ): CinemaAutoPlan {
    val script = detectQueryScript(query)
    return when (script) {
      QueryScript.CYRILLIC ->
        when (category) {
          CinemaCategory.ANIME ->
            CinemaAutoPlan(
              script = script,
              primarySources = listOf(CinemaSource.ANILIBRIA, CinemaSource.RUTUBE, CinemaSource.VK_VIDEO),
              fallbackSources = listOf(CinemaSource.ARCHIVE, CinemaSource.YOUTUBE),
            )
          CinemaCategory.MOVIES, CinemaCategory.ALL ->
            CinemaAutoPlan(
              script = script,
              primarySources = listOf(CinemaSource.RUTUBE, CinemaSource.VK_VIDEO),
              fallbackSources = listOf(CinemaSource.ARCHIVE, CinemaSource.YOUTUBE),
            )
        }
      QueryScript.LATIN ->
        when (category) {
          // English / Latin anime: skip RU-only sources (AniLibria, Rutube, VK Video) completely.
          CinemaCategory.ANIME ->
            CinemaAutoPlan(
              script = script,
              primarySources = listOf(CinemaSource.DAILYMOTION, CinemaSource.YOUTUBE, CinemaSource.ARCHIVE),
              fallbackSources = emptyList(),
            )
          CinemaCategory.MOVIES, CinemaCategory.ALL ->
            CinemaAutoPlan(
              script = script,
              primarySources = listOf(CinemaSource.DAILYMOTION, CinemaSource.ARCHIVE, CinemaSource.YOUTUBE),
              fallbackSources = emptyList(),
            )
        }
    }
  }

  fun enrichYouTubeCinemaQuery(
    query: String,
    category: CinemaCategory,
  ): String {
    val lower = query.lowercase()
    val script = detectQueryScript(query)
    return when (category) {
      CinemaCategory.ANIME ->
        when {
          script == QueryScript.CYRILLIC ->
            if (lower.contains("аниме") || lower.contains("anime")) query else "$query аниме"
          lower.contains("english") || lower.contains("sub") || lower.contains("dub") -> query
          lower.contains("anime") -> "$query english sub"
          else -> "$query anime english sub"
        }
      CinemaCategory.MOVIES ->
        when {
          script == QueryScript.CYRILLIC ->
            if (lower.contains("фильм") || lower.contains("movie")) query else "$query фильм"
          lower.contains("movie") || lower.contains("film") -> query
          else -> "$query movie"
        }
      CinemaCategory.ALL -> query
    }
  }
}
