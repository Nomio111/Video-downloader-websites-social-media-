package com.example.videodownloader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowserAdBlockerTest {
  @Test
  fun blocksKnownGlobalRegionalAndPopunderAdDomains() {
    val pageUrl = "https://vkvideo.ru/video-123_456"

    assertTrue(BrowserAdBlocker.shouldBlockSubresource("https://securepubads.g.doubleclick.net/tag/js/gpt.js", pageUrl))
    assertTrue(BrowserAdBlocker.shouldBlockSubresource("https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js", pageUrl))
    assertTrue(BrowserAdBlocker.shouldBlockSubresource("https://an.yandex.ru/system/context.js", pageUrl))
    assertTrue(BrowserAdBlocker.shouldBlockSubresource("https://ads.adfox.ru/2456/getCode", pageUrl))
    assertTrue(BrowserAdBlocker.shouldBlockSubresource("https://c1.popads.net/pop.js", pageUrl))
    assertTrue(BrowserAdBlocker.shouldBlockSubresource("https://syndication.exoclick.com/splash.php", pageUrl))
  }

  @Test
  fun blocksThirdPartyAdScriptPathsWithoutBlockingNormalContentOrFirstPartyAssets() {
    val pageUrl = "https://movies.example.com/watch/10"

    assertTrue(BrowserAdBlocker.shouldBlockSubresource("https://cdn.partner-net.org/pagead/banner.js", pageUrl))
    assertTrue(BrowserAdBlocker.shouldBlockSubresource("https://scripts.thirdparty.net/static/prebid.min.js", pageUrl))
    assertTrue(BrowserAdBlocker.shouldBlockSubresource("https://promo.helper.io/popunder/trigger.js", pageUrl))

    // Normal site resources and video streams should load cleanly.
    assertFalse(BrowserAdBlocker.shouldBlockSubresource("https://cdn.movies.example.com/hls/720p/index.m3u8", pageUrl))
    assertFalse(BrowserAdBlocker.shouldBlockSubresource("https://ya.ru/video/preview/sample.mp4", "https://ya.ru/"))
    // First-party endpoints matching generic path tokens shouldn't be blocked blindly.
    assertFalse(BrowserAdBlocker.shouldBlockSubresource("https://movies.example.com/vast/player.json", pageUrl))
    // Top-level document URL itself is never blocked as a subresource.
    assertFalse(BrowserAdBlocker.shouldBlockSubresource(pageUrl, pageUrl))
  }

  @Test
  fun blocksMainFrameAdRedirectDomainsAndAllowsNormalPages() {
    assertTrue(BrowserAdBlocker.shouldBlockNavigationRedirect("https://www.popads.net/click?id=99"))
    assertTrue(BrowserAdBlocker.shouldBlockNavigationRedirect("https://go.propellerads.com/redirect"))
    assertTrue(BrowserAdBlocker.shouldBlockNavigationRedirect("https://adclick.g.doubleclick.net/pcs/click"))

    assertFalse(BrowserAdBlocker.shouldBlockNavigationRedirect("https://rutube.ru/video/abcdef/"))
    assertFalse(BrowserAdBlocker.shouldBlockNavigationRedirect("https://ya.ru/search/?text=music"))
  }

  @Test
  fun blocksNewTrackersCrossDomainRedirectPathsAndStripsTrackingParams() {
    val pageUrl = "https://stream.example.org/watch/1"
    assertTrue(BrowserAdBlocker.shouldBlockSubresource("https://connect.facebook.net/en_US/fbevents.js", pageUrl))
    assertTrue(BrowserAdBlocker.shouldBlockSubresource("https://cdn.monetag.com/tag.min.js", pageUrl))
    assertTrue(BrowserAdBlocker.shouldBlockNavigationRedirect("https://random-ad.xyz/popunder/go", pageUrl))
    assertFalse(BrowserAdBlocker.shouldBlockNavigationRedirect("https://stream.example.org/popunder/help", pageUrl))

    assertEquals(
      "https://example.com/video?id=42#t=10",
      BrowserAdBlocker.stripTrackingParams("https://example.com/video?utm_source=tg&id=42&fbclid=abc#t=10"),
    )
    assertEquals("application/javascript", BrowserAdBlocker.resolveStubMimeType("https://ads.example/a.js?v=1"))
    assertEquals("text/css", BrowserAdBlocker.resolveStubMimeType("https://ads.example/a.css"))
    assertEquals("application/json", BrowserAdBlocker.resolveStubMimeType("https://ads.example/a.json"))

    assertTrue(BrowserAdBlocker.shouldBlockNavigationRedirect("https://doubleclick.net./click"))
    assertEquals("example.org", BrowserAdBlocker.extractNormalizedDomain("https://www.example.org./path with space"))
  }

  @Test
  fun blocksAdDomainsEvenWhenQueryContainsUnencodedSpecialCharacters() {
    val pageUrl = "https://movies.example.com/watch/1"
    assertTrue(
      BrowserAdBlocker.shouldBlockSubresource(
        "https://c1.popads.net/pop.js?a=1|2&b=[x]&c={y}^z",
        pageUrl,
      ),
    )
    assertTrue(
      BrowserAdBlocker.shouldBlockNavigationRedirect(
        "https://www.popads.net/click?meta=a|b[0]{1}^2",
        pageUrl,
      ),
    )
    assertTrue(
      BrowserAdBlocker.shouldBlockSubresource(
        "https://cdn.partner-net.org/pagead/banner.js?q=a|b[0]{1}^2",
        pageUrl,
      ),
    )
  }
}
