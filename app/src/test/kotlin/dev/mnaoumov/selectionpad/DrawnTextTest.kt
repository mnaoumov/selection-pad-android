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
  fun moonReaderIsDrivenByItsHandlesInstead() {
    for (app in listOf("com.flyersoft.moonreader", "com.flyersoft.moonreaderp")) {
      assertFalse(DrawnText.cannotHelp(app) { false })
      assertTrue(DrawnHandles.knows(app))
    }
  }

  /** Measured on the rig, 320 dpi: the field at 320..411, its own menu at 228..324, the message's at 566..662. */
  @Test
  fun aMenuAwayFromTheFieldThatCameUpLastIsTheDrawnTexts() {
    val own = DrawnText.Menu(228, 324, 371_723)
    val far = DrawnText.Menu(566, 662, 368_458)
    assertTrue(DrawnText.selectedAfterField(listOf(own, far), 320, 411, fieldAtMs = 366_000, reach = 112))
    // The field was selected in again since, with the message's menu still up.
    assertFalse(DrawnText.selectedAfterField(listOf(own, far), 320, 411, fieldAtMs = 370_000, reach = 112))
    assertFalse(DrawnText.selectedAfterField(listOf(own), 320, 411, fieldAtMs = 366_000, reach = 112))
    assertFalse(DrawnText.selectedAfterField(emptyList(), 320, 411, fieldAtMs = 366_000, reach = 112))
    // Below Android 14 a window does not say when it came up.
    assertTrue(DrawnText.selectedAfterField(listOf(DrawnText.Menu(566, 662, null)), 320, 411, fieldAtMs = 366_000, reach = 112))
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
  }
}
