package dev.mnaoumov.selectionpad

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WebViewHelpTest {

  @Test
  fun theMajorVersionIsTheFirstNumber() {
    assertEquals(158, WebViewHelp.major("158.0.8127.46"))
    assertNull(WebViewHelp.major("custom"))
    assertNull(WebViewHelp.major(null))
  }

  @Test
  fun onlyTheVersionsWithTheFlagOfferAFix() {
    assertEquals(WebViewHelp.Fix.NONE, WebViewHelp.fix(145))
    assertEquals(WebViewHelp.Fix.FLAG, WebViewHelp.fix(146))
    assertEquals(WebViewHelp.Fix.FLAG, WebViewHelp.fix(157))
    assertEquals(WebViewHelp.Fix.NONE, WebViewHelp.fix(158))
    assertEquals(WebViewHelp.Fix.UNKNOWN, WebViewHelp.fix(null))
  }

  @Test
  fun theStatusPromisesAFixOnlyWhereThereMayBeOne() {
    assertTrue(WebViewHelp.status("Outlook", WebViewHelp.Fix.FLAG).endsWith("fix it"))
    assertTrue(WebViewHelp.status("Outlook", WebViewHelp.Fix.UNKNOWN).endsWith("fix it"))
    assertTrue(WebViewHelp.status("Outlook", WebViewHelp.Fix.NONE).endsWith("see why"))
    assertTrue(WebViewHelp.status("Outlook", WebViewHelp.Fix.NONE).startsWith("Outlook "))
  }

  @Test
  fun theStepsGoToDevToolsAndNeverToAFlagsPage() {
    val steps = WebViewHelp.steps("Outlook", WebViewHelp.Fix.FLAG)
    assertTrue(steps.first().contains("WebView DevTools"))
    assertTrue(steps.any { it.contains(WebViewHelp.FLAG_NAME) && it.contains("Disabled") })
    assertTrue(steps.last().contains("Close Outlook"))
    assertFalse(steps.any { it.contains("chrome://") || it.contains("Relaunch") })
  }

  @Test
  fun aWebViewWithNoSettingGetsNoStepsAndIsToldSo() {
    assertTrue(WebViewHelp.steps("Outlook", WebViewHelp.Fix.NONE).isEmpty())
    assertTrue(WebViewHelp.missing(WebViewHelp.Fix.NONE).contains("no setting"))
  }

  @Test
  fun theReasonNamesTheAppAndTheVersion() {
    assertTrue(WebViewHelp.why("Outlook", 158).contains("WebView 158"))
    assertTrue(WebViewHelp.why("Outlook", null).contains("Your version of WebView"))
    assertEquals("This app", WebViewHelp.appName(" "))
  }
}
