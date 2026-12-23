package com.example.videodownloader.ui.main

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class AppLauncherIconHelperTest {
  @Test
  fun componentClassNameUsesRuntimePackageForReleaseAndDebug() {
    val releasePkg = "com.example.videodownloader"
    val debugPkg = "com.example.videodownloader.debug"

    assertEquals(
      "com.example.videodownloader.MainLauncherChibiAlias",
      AppLauncherIconStyle.CHIBI.componentClassName(releasePkg),
    )
    assertEquals(
      "com.example.videodownloader.MainLauncherClassicAlias",
      AppLauncherIconStyle.CLASSIC.componentClassName(releasePkg),
    )
    assertEquals(
      "com.example.videodownloader.debug.MainLauncherChibiAlias",
      AppLauncherIconStyle.CHIBI.componentClassName(debugPkg),
    )
    assertEquals(
      "com.example.videodownloader.debug.MainLauncherClassicAlias",
      AppLauncherIconStyle.CLASSIC.componentClassName(debugPkg),
    )
    assertNotEquals(
      AppLauncherIconStyle.CHIBI.aliasSuffix,
      AppLauncherIconStyle.CLASSIC.aliasSuffix,
    )
  }
}
