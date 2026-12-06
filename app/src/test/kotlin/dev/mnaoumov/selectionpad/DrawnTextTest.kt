package dev.mnaoumov.selectionpad

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DrawnTextTest {

  @Test
  fun telegramIsNeverAskedToSelectAgain() {
    for (app in listOf("org.telegram.messenger", "org.telegram.messenger.web", "org.telegram.messenger.beta")) {
      assertTrue(DrawnText.cannotHelp(app) { false })
      assertEquals("Telegram", DrawnText.appName(app))
    }
  }

  @Test
  fun moonReaderIsNeverAskedToSelectAgain() {
    for (app in listOf("com.flyersoft.moonreader", "com.flyersoft.moonreaderp")) {
      assertTrue(DrawnText.cannotHelp(app) { false })
      assertEquals("Moon+ Reader", DrawnText.appName(app))
      assertTrue(DrawnText.menuInPage(app))
    }
  }

  @Test
  fun aPageInItsBrowserIsAsked() {
    assertFalse(DrawnText.cannotHelp("org.telegram.messenger") { true })
  }

  @Test
  fun otherAppsAreAskedAndTheirTreeIsNotRead() {
    assertFalse(DrawnText.cannotHelp("com.android.chrome") { error("not asked") })
    assertFalse(DrawnText.cannotHelp(null) { error("not asked") })
    assertNull(DrawnText.appName("com.android.chrome"))
    assertFalse(DrawnText.menuInPage("org.telegram.messenger"))
    assertFalse(DrawnText.menuInPage(null))
  }
}
