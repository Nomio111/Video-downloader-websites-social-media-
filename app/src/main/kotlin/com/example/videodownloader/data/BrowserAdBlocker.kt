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
      runCatching { URI(withScheme).host }.getOrNull()?.lowercase()?.removePrefix("www.")?.trimEnd('.')
        ?: trimmed
          .substringAfter("://", trimmed)
          .substringBefore('/')
          .substringBefore('?')
          .substringBefore('#')
          .substringBefore(':')
          .removePrefix("www.")
          .trimEnd('.')
    if (host.isBlank() || !host.contains('.') || host.any { it.isWhitespace() }) return null
    return host
  }

  private val blockedDomains =
    hashSetOf(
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
      // Social trackers & pixels
      "connect.facebook.net",
      "pixel.facebook.com",
      "ads.twitter.com",
      "static.ads-twitter.com",
      "analytics.tiktok.com",
      "ads.tiktok.com",
      "snap.licdn.com",
      "px.ads.linkedin.com",
      // CIS / regional ad & counter networks
      "an.yandex.ru",
      "yandexadexchange.net",
      "adfox.ru",
      "mc.yandex.ru",
      "top-fwz1.mail.ru",
      "ad.mail.ru",
      "tns-counter.ru",
      "counter.yadro.ru",
      "smi2.ru",
      "marketgid.com",
      "trafmag.com",
      // Popunder / redirect / push ad networks common on streaming sites
      "popads.net",
      "popcash.net",
      "propellerads.com",
      "propellerclick.com",
      "exoclick.com",
      "exosrv.com",
      "juicyads.net",
      "trafficjunky.net",
      "trafficstars.com",
      "hilltopads.net",
      "adsterra.com",
      "highperformanceformat.com",
      "profitablecpmrate.com",
      "a-ads.com",
      "clickadu.com",
      "clickaine.com",
      "onclkds.com",
      "realsrv.com",
      "tsyndicate.com",
      "adskeeper.co.uk",
      "galaksion.com",
      "monetag.com",
      "alwingulla.com",
      "evadav.com",
      "richads.com",
      "plugrush.com",
      "adcash.com",
      "bidgear.com",
      "onesignal.com",
      "pushwoosh.com",
    )

  private val blockedPathRegex =
    Regex(
      """/(?:pagead|adserver|adsense|popunder|vast|vpaid)/|(?:^|[/_-])(?:prebid|popads|popunder|ad_banner|ads_by_|clickunder|adrotate)[._-]""",
      RegexOption.IGNORE_CASE,
    )

  private val trackingParamNames =
    setOf(
      "fbclid",
      "gclid",
      "dclid",
      "yclid",
      "ysclid",
      "msclkid",
      "mc_cid",
      "mc_eid",
      "igshid",
      "_hsenc",
      "_hsmi",
      "ref_src",
    )

  /** Cosmetic ad hiding + anti-clickjack overlay cleanup + anti-popunder/push-prompt stub. */
  val cosmeticAndAntiPopupScript: String =
    """
    (function() {
      if (window.__vdAdGuardInstalled) return;
      window.__vdAdGuardInstalled = true;

      try {
        if (window.Notification) {
          window.Notification.requestPermission = function() { return Promise.resolve('denied'); };
        }
      } catch (e) {}

      try {
        var origOpen = window.open;
        window.open = function(url, name, specs) {
          var u = String(url || '').toLowerCase();
          if (!u || u === 'about:blank' || /\b(?:popads|popunder|adserver|exoclick|adsterra|propellerads|monetag|clickadu)\b/.test(u)) {
            return null;
          }
          return origOpen ? origOpen.call(window, url, name, specs) : null;
        };
      } catch (e) {}

      try {
        var styleId = '__vd_cosmetic_adblock_css';
        if (!document.getElementById(styleId)) {
          var st = document.createElement('style');
          st.id = styleId;
          st.textContent = [
            'ins.adsbygoogle',
            '[id^="google_ads_iframe"]',
            '[id^="yandex_rtb_"]',
            '[class*="ad-banner"]',
            '[class*="adsbox"]',
            '[class*="popunder"]',
            '[data-ad-slot]',
            'iframe[src*="doubleclick.net"]',
            'iframe[src*="googlesyndication.com"]',
            'iframe[src*="exoclick.com"]',
            'iframe[src*="adsterra.com"]',
            'iframe[src*="propellerads.com"]'
          ].join(',') + ' { display: none !important; visibility: hidden !important; height: 0 !important; }';
          (document.head || document.documentElement).appendChild(st);
        }
      } catch (e) {}

      function removeInvisibleOverlays() {
        try {
          var vw = window.innerWidth || 0;
          var vh = window.innerHeight || 0;
          if (vw < 100 || vh < 100) return;
          var els = document.querySelectorAll('div,a');
          for (var i = 0; i < els.length; i++) {
            var el = els[i];
            var cs = window.getComputedStyle(el);
            if (!cs) continue;
            var pos = cs.position;
            if (pos !== 'fixed' && pos !== 'absolute') continue;
            var zi = parseInt(cs.zIndex, 10) || 0;
            if (zi < 999) continue;
            var op = parseFloat(cs.opacity);
            var bg = cs.backgroundColor || '';
            var isTransparent = op <= 0.05 || bg === 'rgba(0, 0, 0, 0)' || bg === 'transparent';
            if (!isTransparent) continue;
            var r = el.getBoundingClientRect();
            if (r.width >= vw * 0.7 && r.height >= vh * 0.5 && el.children.length === 0 && !el.innerText.trim()) {
              el.remove();
            }
          }
        } catch (e) {}
      }

      if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', removeInvisibleOverlays, { once: true });
      } else {
        removeInvisibleOverlays();
      }
      setTimeout(removeInvisibleOverlays, 1200);
    })();
    """.trimIndent()

  fun shouldBlockSubresource(
    requestUrl: String,
    pageUrl: String?,
  ): Boolean {
    val uri = parseHttpUri(requestUrl) ?: return false
    val host = uri.host?.lowercase()?.removePrefix("www.") ?: return false

    // Never block the top-level document URL itself if the user navigated to it.
    if (pageUrl != null && normalizeForCompare(requestUrl) == normalizeForCompare(pageUrl)) return false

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

  fun shouldBlockNavigationRedirect(
    targetUrl: String,
    pageUrl: String? = null,
  ): Boolean {
    val uri = parseHttpUri(targetUrl) ?: return false
    val host = uri.host?.lowercase()?.removePrefix("www.") ?: return false
    if (matchesBlockedDomain(host)) return true

    val pageHost = pageUrl?.let { parseHttpUri(it)?.host?.lowercase()?.removePrefix("www.") }
    val isCrossDomain = pageHost != null && host != pageHost && !host.endsWith(".$pageHost")
    if (isCrossDomain) {
      val pathAndQuery = "${uri.path.orEmpty()}?${uri.rawQuery.orEmpty()}"
      if (blockedPathRegex.containsMatchIn(pathAndQuery)) return true
    }
    return false
  }

  /** Strips common advertising/tracking query parameters while preserving functional params. */
  fun stripTrackingParams(rawUrl: String): String {
    val uri = parseHttpUri(rawUrl) ?: return rawUrl
    val rawQuery = uri.rawQuery ?: return rawUrl
    val parts = rawQuery.split('&').filter { it.isNotEmpty() }
    val kept =
      parts.filter { part ->
        val key = part.substringBefore('=').lowercase()
        !key.startsWith("utm_") && key !in trackingParamNames
      }
    if (kept.size == parts.size) return rawUrl
    val fragment = uri.rawFragment?.let { "#$it" }.orEmpty()
    val base = rawUrl.substringBefore('?').substringBefore('#')
    return if (kept.isEmpty()) "$base$fragment" else "$base?${kept.joinToString("&")}$fragment"
  }

  /** Picks a realistic MIME type for empty adblock responses to avoid script parse errors. */
  fun resolveStubMimeType(requestUrl: String): String {
    val path = requestUrl.substringBefore('?').substringBefore('#').lowercase()
    return when {
      path.endsWith(".js") || path.endsWith(".mjs") -> "application/javascript"
      path.endsWith(".css") -> "text/css"
      path.endsWith(".json") -> "application/json"
      path.endsWith(".gif") || path.endsWith(".png") || path.endsWith(".jpg") || path.endsWith(".webp") -> "image/gif"
      else -> "text/plain"
    }
  }

  private fun normalizeForCompare(url: String): String =
    url.trim().substringBefore('#').trimEnd('/')

  private fun matchesBlockedDomain(host: String): Boolean {
    val cleanHost = host.trimEnd('.')
    if (matchesHostInSet(cleanHost, blockedDomains)) return true
    val custom = customBlockedDomains
    if (custom.isNotEmpty() && matchesHostInSet(cleanHost, custom)) return true
    return false
  }

  private fun matchesHostInSet(host: String, domainSet: Set<String>): Boolean {
    var candidate = host
    while (true) {
      if (candidate in domainSet) return true
      val dot = candidate.indexOf('.')
      if (dot < 0 || dot >= candidate.lastIndex) return false
      candidate = candidate.substring(dot + 1)
    }
  }

  private fun parseHttpUri(url: String): URI? {
    val trimmed = url.trim()
    runCatching {
      val uri = URI(trimmed)
      val scheme = uri.scheme?.lowercase()
      if ((scheme == "http" || scheme == "https") && !uri.host.isNullOrBlank()) return uri
    }
    val schemeEnd = trimmed.indexOf("://")
    if (schemeEnd <= 0) return null
    val scheme = trimmed.substring(0, schemeEnd).lowercase()
    if (scheme != "http" && scheme != "https") return null
    val sanitized =
      buildString(trimmed.length + 16) {
        for (ch in trimmed) {
          when (ch) {
            '|' -> append("%7C")
            '[' -> append("%5B")
            ']' -> append("%5D")
            '{' -> append("%7B")
            '}' -> append("%7D")
            '^' -> append("%5E")
            '`' -> append("%60")
            ' ' -> append("%20")
            '\\' -> append("%5C")
            '"' -> append("%22")
            '<' -> append("%3C")
            '>' -> append("%3E")
            else -> append(ch)
          }
        }
      }
    runCatching {
      val uri = URI(sanitized)
      if (!uri.host.isNullOrBlank()) return uri
    }
    val afterScheme = sanitized.substring(schemeEnd + 3)
    val authorityEnd =
      afterScheme.indexOfAny(charArrayOf('/', '?', '#')).let { if (it < 0) afterScheme.length else it }
    val authority = afterScheme.substring(0, authorityEnd)
    if (authority.isBlank()) return null
    return runCatching {
      val uri = URI("$scheme://$authority")
      if (!uri.host.isNullOrBlank()) uri else null
    }.getOrNull()
  }
}
