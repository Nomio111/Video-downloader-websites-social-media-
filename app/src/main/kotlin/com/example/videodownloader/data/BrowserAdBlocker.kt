package com.example.videodownloader.data

import java.net.URI

/**
 * Identifies third-party ad networks, tracking scripts, popunder domains, and ad redirect URLs
 * so WebView pages load cleaner and avoid ad hijacks.
 */
object BrowserAdBlocker {
  @Volatile var customBlockedDomains: Set<String> = emptySet()

  fun extractNormalizedDomain(rawUrlOrDomain: String?): String? {
    val trimmed = rawUrlOrDomain?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return null
    val withScheme = if ("://" in trimmed) trimmed else "https://$trimmed"
    val host =
      runCatching { URI(withScheme).host }.getOrNull()?.lowercase()?.removePrefix("www.")
        ?: trimmed.substringBefore('/').substringBefore('?').substringBefore('#').substringBefore(':').removePrefix("www.")
    if (host.isBlank() || !host.contains('.') || host.any { it.isWhitespace() }) return null
    return host
  }

  private val blockedDomains =
    setOf(
      // Global ad & tracking networks
      "doubleclick.net",
      "googlesyndication.com",
      "googleadservices.com",
      "google-analytics.com",
      "googletagmanager.com",
      "adservice.google.com",
      "imasdk.googleapis.com",
      "amazon-adsystem.com",
      "adnxs.com",
      "criteo.com",
      "criteo.net",
      "taboola.com",
      "outbrain.com",
      "mgid.com",
      "pubmatic.com",
      "rubiconproject.com",
      "openx.net",
      "casalemedia.com",
      "advertising.com",
      "adcolony.com",
      "moatads.com",
      "scorecardresearch.com",
      "quantserve.com",
      "hotjar.com",
      "mixpanel.com",
      "amplitude.com",
      "smartadserver.com",
      "teads.tv",
      "bidswitch.net",
      "indexww.com",
      "sharethrough.com",
      "33across.com",
      "lijit.com",
      "revcontent.com",
      "zergnet.com",
      "mediavine.com",
      "adthrive.com",
      "ezoic.net",
      "clarity.ms",
      "bat.bing.com",
      // CIS / regional ad & counter networks
      "an.yandex.ru",
      "yandexadexchange.net",
      "adfox.ru",
      "mc.yandex.ru",
      "top-fwz1.mail.ru",
      "ad.mail.ru",
      "tns-counter.ru",
      "counter.yadro.ru",
      // Popunder / redirect ad networks common on streaming sites
      "popads.net",
      "popcash.net",
      "propellerads.com",
      "exoclick.com",
      "juicyads.net",
      "trafficjunky.net",
      "trafficstars.com",
      "hilltopads.net",
      "adsterra.com",
      "highperformanceformat.com",
      "profitablecpmrate.com",
      "a-ads.com",
      "clickadu.com",
      "onclkds.com",
      "realsrv.com",
      "tsyndicate.com",
    )

  private val blockedPathRegex =
    Regex(
      """/(?:pagead|adserver|adsense|popunder|vast|vpaid)/|(?:^|[/_-])(?:prebid|popads|popunder|ad_banner|ads_by_)[._-]""",
      RegexOption.IGNORE_CASE,
    )

  fun shouldBlockSubresource(
    requestUrl: String,
    pageUrl: String?,
  ): Boolean {
    val uri = parseHttpUri(requestUrl) ?: return false
    val host = uri.host?.lowercase()?.removePrefix("www.") ?: return false

    // Never block the top-level document URL itself if the user navigated to it.
    if (pageUrl != null && requestUrl == pageUrl) return false

    if (matchesBlockedDomain(host)) return true

    val pageHost = pageUrl?.let { parseHttpUri(it)?.host?.lowercase()?.removePrefix("www.") }
    val isThirdParty = pageHost != null && host != pageHost && !host.endsWith(".$pageHost")
    if (isThirdParty) {
      val pathAndQuery = "${uri.path.orEmpty()}?${uri.rawQuery.orEmpty()}"
      if (blockedPathRegex.containsMatchIn(pathAndQuery)) {
        return true
      }
    }
    return false
  }

  fun shouldBlockNavigationRedirect(targetUrl: String): Boolean {
    val uri = parseHttpUri(targetUrl) ?: return false
    val host = uri.host?.lowercase()?.removePrefix("www.") ?: return false
    return matchesBlockedDomain(host)
  }

  private fun matchesBlockedDomain(host: String): Boolean =
    blockedDomains.any { domain -> host == domain || host.endsWith(".$domain") } ||
      customBlockedDomains.any { domain -> host == domain || host.endsWith(".$domain") }

  private fun parseHttpUri(url: String): URI? =
    runCatching {
      val uri = URI(url.trim())
      val scheme = uri.scheme?.lowercase()
      if ((scheme == "http" || scheme == "https") && !uri.host.isNullOrBlank()) uri else null
    }.getOrNull()
}
