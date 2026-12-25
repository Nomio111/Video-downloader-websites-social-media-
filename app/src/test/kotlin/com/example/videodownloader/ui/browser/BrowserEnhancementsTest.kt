package com.example.videodownloader.ui.browser

import com.example.videodownloader.data.AppBackupCodec
import com.example.videodownloader.data.AppBackupSnapshot
import com.example.videodownloader.data.BrowserAdBlocker
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowserEnhancementsTest {

  @After
  fun tearDown() {
    BrowserAdBlocker.customBlockedDomains = emptySet()
  }

  @Test
  fun adBlocker_extractsNormalizedDomainAndAppliesCustomBlocklist() {
    assertEquals("ads.example.com", BrowserAdBlocker.extractNormalizedDomain("https://www.ads.example.com/pop?x=1"))
    assertEquals("pop.bad.tv", BrowserAdBlocker.extractNormalizedDomain("  POP.BAD.TV  "))
    assertNull(BrowserAdBlocker.extractNormalizedDomain("not a domain"))
    assertNull(BrowserAdBlocker.extractNormalizedDomain("   "))

    BrowserAdBlocker.customBlockedDomains = setOf("badredirect.example")
    assertTrue(BrowserAdBlocker.shouldBlockNavigationRedirect("https://sub.badredirect.example/go"))
    assertTrue(BrowserAdBlocker.shouldBlockSubresource("https://badredirect.example/script.js", "https://good.site/page"))
    assertFalse(BrowserAdBlocker.shouldBlockNavigationRedirect("https://good.site/watch/1"))
  }

  @Test
  fun backupCodec_roundTripsCustomBlockedDomains() {
    val snapshot = AppBackupSnapshot(browserBlockedDomains = setOf("pop.one.com", "banner.two.net"))
    val decoded = requireNotNull(AppBackupCodec.decode(AppBackupCodec.encode(snapshot)))
    assertEquals(setOf("pop.one.com", "banner.two.net"), decoded.browserBlockedDomains)
  }

  @Test
  fun episodeLinkExtractor_detectsKeywordsAndFiltersNoise() {
    val jsOutput =
      """"[{\"href\":\"https:\/\/anime.example\/login\",\"text\":\"Login\"},{\"href\":\"https:\/\/t.me\/channel\",\"text\":\"Telegram\"},{\"href\":\"https:\/\/anime.example\/show\/s01e01\",\"text\":\"Episode 1\"},{\"href\":\"https:\/\/anime.example\/show\/s01e02\",\"text\":\"2 серия\"},{\"href\":\"https:\/\/anime.example\/poster.jpg\",\"text\":\"Poster\"}]""""
    val episodes = EpisodeLinkExtractor.extractEpisodeLinks(jsOutput, "https://anime.example/show")
    assertEquals(
      listOf(
        "https://anime.example/show/s01e01",
        "https://anime.example/show/s01e02",
      ),
      episodes,
    )
  }

  @Test
  fun episodeLinkExtractor_detectsAndSortsNumberedSiblingClusters() {
    val raw =
      """[{"href":"https://videos.example/watch/10","text":"10"},{"href":"https://videos.example/watch/2","text":"2"},{"href":"https://videos.example/watch/1","text":"1"},{"href":"https://videos.example/about","text":"About"}]"""
    val episodes = EpisodeLinkExtractor.extractEpisodeLinks(raw, "https://videos.example/title/demo")
    assertEquals(
      listOf(
        "https://videos.example/watch/1",
        "https://videos.example/watch/2",
        "https://videos.example/watch/10",
      ),
      episodes,
    )
  }

  @Test
  fun incognitoTabs_skipHistoryAndReportWhenLastIncognitoCloses() {
    val vm = BrowserViewModel()
    vm.recordHistoryVisit("https://normal.example/page", "Normal")
    assertEquals(1, vm.uiState.value.historyItems.size)

    vm.newIncognitoTab()
    val incTab1 = vm.uiState.value.activeTabId
    assertTrue(vm.uiState.value.isIncognito)
    vm.recordHistoryVisit("https://secret.example/ep1", "Secret")
    vm.onPageTitleChanged("Updated Secret Title")
    assertEquals(1, vm.uiState.value.historyItems.size)
    assertEquals("Normal", vm.uiState.value.historyItems.first().title)

    vm.newIncognitoTab()
    val incTab2 = vm.uiState.value.activeTabId
    assertFalse(vm.closeTab(incTab1)) // still one incognito tab left
    assertTrue(vm.closeTab(incTab2)) // last incognito tab closed -> trigger cleanup
    assertFalse(vm.uiState.value.isIncognito)
  }

  @Test
  fun formatEpisodeDisplayLabel_formatsReadableSegmentWithIndex() {
    assertEquals("1. s01e01", formatEpisodeDisplayLabel("https://anime.example/show/s01e01", 0))
    assertEquals("2. watch?ep=02", formatEpisodeDisplayLabel("https://anime.example/watch?ep=02", 1))
  }
}
