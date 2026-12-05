package dev.mnaoumov.selectionpad

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowserFlagsTest {

  @Test
  fun eachKnownBrowserGetsItsOwnFlagsPage() {
    assertEquals("chrome://flags", BrowserFlags.flagsAddress("com.android.chrome"))
    assertEquals("brave://flags", BrowserFlags.flagsAddress("com.brave.browser"))
    assertEquals("edge://flags", BrowserFlags.flagsAddress("com.microsoft.emmx"))
  }

  @Test
  fun anUnknownBrowserGetsNoGuessedAddress() {
    assertNull(BrowserFlags.flagsAddress("com.example.browser"))
    assertNull(BrowserFlags.flagsAddress(null))
  }

  @Test
  fun theStatusNamesTheBrowserNotChrome() {
    val status = BrowserFlags.status(BrowserFlags.browserName("Brave"))
    assertTrue(status.startsWith("Brave "))
    assertFalse(status.contains("Chrome"))
    assertTrue(status.contains("tap"))
  }

  @Test
  fun aMissingOrBlankLabelReadsAsThisBrowser() {
    assertEquals("This browser", BrowserFlags.browserName(null))
    assertEquals("This browser", BrowserFlags.browserName("  "))
    assertEquals("Edge", BrowserFlags.browserName(" Edge "))
  }

  @Test
  fun theStepsGiveTheAddressTheSearchAndTheSetting() {
    val steps = BrowserFlags.steps("Brave", "brave://flags")
    assertTrue(steps.first().contains("brave://flags"))
    assertTrue(steps.any { it.contains(BrowserFlags.SEARCH) })
    assertTrue(steps.any { it.contains(BrowserFlags.FLAG_TITLE) && it.contains("Disabled") })
    assertTrue(steps.any { it.contains("Relaunch") && it.contains(BrowserFlags.MOVE_PAD_CAPTION) })
  }

  @Test
  fun theStepsForAnUnknownBrowserSayItsFlagsPage() {
    assertTrue(BrowserFlags.steps("This browser", null).first().contains("its flags page"))
  }

  @Test
  fun theLauncherOffersTheDefaultBrowserWhenItsFlagsPageIsKnown() {
    assertEquals("com.brave.browser", BrowserFlags.forLauncher("com.brave.browser") { true })
  }

  @Test
  fun theLauncherFallsBackToAnInstalledChromiumBrowser() {
    assertEquals("com.microsoft.emmx", BrowserFlags.forLauncher("org.mozilla.firefox") { it == "com.microsoft.emmx" })
    assertEquals("com.android.chrome", BrowserFlags.forLauncher(null) { it == "com.android.chrome" })
  }

  @Test
  fun chromeAndEdgeVersionsAreChromiumMajors() {
    assertEquals(158, BrowserFlags.chromiumMajor("com.android.chrome", "158.0.8127.107"))
    assertEquals(157, BrowserFlags.chromiumMajor("com.microsoft.emmx", "157.0.3400.1"))
  }

  @Test
  fun browsersNumberingTheirOwnReleasesHaveNoKnownChromiumMajor() {
    assertNull(BrowserFlags.chromiumMajor("com.brave.browser", "1.85.118"))
    assertNull(BrowserFlags.chromiumMajor("com.sec.android.app.sbrowser", "29.0.1.3"))
    assertNull(BrowserFlags.chromiumMajor(null, "158.0.1"))
  }

  @Test
  fun from158ThereIsNoSettingToOffer() {
    assertEquals(WebViewHelp.Fix.FLAG, BrowserFlags.fix(157))
    assertEquals(WebViewHelp.Fix.NONE, BrowserFlags.fix(158))
    assertEquals(WebViewHelp.Fix.NONE, BrowserFlags.fix(159))
    assertEquals(WebViewHelp.Fix.UNKNOWN, BrowserFlags.fix(null))
  }

  @Test
  fun theStatusPromisesAFixOnlyWhereThereMayBeOne() {
    assertTrue(BrowserFlags.status("Chrome", WebViewHelp.Fix.NONE).endsWith("see why"))
    assertTrue(BrowserFlags.status("Chrome", WebViewHelp.Fix.FLAG).endsWith("fix it"))
    assertTrue(BrowserFlags.status("Brave").endsWith("fix it"))
  }

  @Test
  fun theReasonNamesTheVersionAndOffersNoSetting() {
    val why = BrowserFlags.whyNoFix("Chrome", 158)
    assertTrue(why.startsWith("Chrome 158"))
    assertTrue(why.contains("nothing in Chrome can be switched"))
    assertFalse(BrowserFlags.noFix().contains("flags"))
  }

  @Test
  fun theLauncherOffersNothingWithNoChromiumBrowser() {
    assertEquals(null, BrowserFlags.forLauncher("org.mozilla.firefox") { false })
  }
}
