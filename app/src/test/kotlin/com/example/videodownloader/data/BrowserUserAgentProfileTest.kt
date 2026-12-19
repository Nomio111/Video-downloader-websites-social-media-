package com.example.videodownloader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BrowserUserAgentProfileTest {

  private val mobileUa =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

  @Test
  fun resolveBrowserUserAgent_handlesMobileAndDesktopOverride() {
    assertEquals(
      mobileUa,
      resolveBrowserUserAgent(BrowserUserAgentProfile.MOBILE, isDesktopMode = false, mobileUa, customUserAgent = null),
    )
    assertEquals(
      BrowserUserAgentProfile.DESKTOP.fixedUserAgent,
      resolveBrowserUserAgent(BrowserUserAgentProfile.MOBILE, isDesktopMode = true, mobileUa, customUserAgent = null),
    )
  }

  @Test
  fun resolveBrowserUserAgent_handlesDesktopAndFirefoxToggleOffToMobile() {
    assertEquals(
      BrowserUserAgentProfile.DESKTOP.fixedUserAgent,
      resolveBrowserUserAgent(BrowserUserAgentProfile.DESKTOP, isDesktopMode = true, mobileUa, customUserAgent = null),
    )
    assertEquals(
      mobileUa,
      resolveBrowserUserAgent(BrowserUserAgentProfile.DESKTOP, isDesktopMode = false, mobileUa, customUserAgent = null),
    )
    assertEquals(
      BrowserUserAgentProfile.FIREFOX_DESKTOP.fixedUserAgent,
      resolveBrowserUserAgent(
        BrowserUserAgentProfile.FIREFOX_DESKTOP,
        isDesktopMode = true,
        mobileUa,
        customUserAgent = null,
      ),
    )
    assertEquals(
      mobileUa,
      resolveBrowserUserAgent(
        BrowserUserAgentProfile.FIREFOX_DESKTOP,
        isDesktopMode = false,
        mobileUa,
        customUserAgent = null,
      ),
    )
  }

  @Test
  fun resolveBrowserUserAgent_handlesTabletSafariAndCustomFallback() {
    assertEquals(
      BrowserUserAgentProfile.TABLET.fixedUserAgent,
      resolveBrowserUserAgent(BrowserUserAgentProfile.TABLET, isDesktopMode = false, mobileUa, customUserAgent = null),
    )
    assertEquals(
      BrowserUserAgentProfile.SAFARI_IOS.fixedUserAgent,
      resolveBrowserUserAgent(
        BrowserUserAgentProfile.SAFARI_IOS,
        isDesktopMode = false,
        mobileUa,
        customUserAgent = null,
      ),
    )
    assertEquals(
      "CustomAgent/1.0",
      resolveBrowserUserAgent(
        BrowserUserAgentProfile.CUSTOM,
        isDesktopMode = false,
        mobileUa,
        customUserAgent = "  CustomAgent/1.0  ",
      ),
    )
    assertEquals(
      mobileUa,
      resolveBrowserUserAgent(
        BrowserUserAgentProfile.CUSTOM,
        isDesktopMode = false,
        mobileUa,
        customUserAgent = "   ",
      ),
    )
    assertEquals(
      BrowserUserAgentProfile.DESKTOP.fixedUserAgent,
      resolveBrowserUserAgent(
        BrowserUserAgentProfile.CUSTOM,
        isDesktopMode = true,
        mobileUa,
        customUserAgent = "CustomAgent/1.0",
      ),
    )
  }

  @Test
  fun backupCodec_roundTripsUserAgentProfileAndCustomValue() {
    val snapshot =
      AppBackupSnapshot(
        browserUserAgentProfile = BrowserUserAgentProfile.CUSTOM,
        browserCustomUserAgent = "MyCustomUA/2.0",
      )
    val encoded = AppBackupCodec.encode(snapshot)
    val decoded = requireNotNull(AppBackupCodec.decode(encoded))
    assertEquals(BrowserUserAgentProfile.CUSTOM, decoded.browserUserAgentProfile)
    assertEquals("MyCustomUA/2.0", decoded.browserCustomUserAgent)

    val emptyCustomDecoded =
      requireNotNull(
        AppBackupCodec.decode(
          AppBackupCodec.encode(AppBackupSnapshot(browserUserAgentProfile = BrowserUserAgentProfile.FIREFOX_DESKTOP)),
        ),
      )
    assertEquals(BrowserUserAgentProfile.FIREFOX_DESKTOP, emptyCustomDecoded.browserUserAgentProfile)
    assertNull(emptyCustomDecoded.browserCustomUserAgent)
  }
}
