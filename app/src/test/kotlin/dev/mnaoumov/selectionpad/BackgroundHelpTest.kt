package dev.mnaoumov.selectionpad

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackgroundHelpTest {

  @Test
  fun xiaomiIsKnownByAnyOfItsBrands() {
    for (maker in listOf("Xiaomi", "Redmi", "POCO", "xiaomi ")) assertTrue(maker, BackgroundHelp.isXiaomi(maker))
    for (maker in listOf("OnePlus", "Google", "")) assertFalse(maker, BackgroundHelp.isXiaomi(maker))
  }

  @Test
  fun theSubBrandsOpenXiaomisPage() {
    assertEquals("https://dontkillmyapp.com/xiaomi", BackgroundHelp.helpUrl("POCO"))
    assertEquals("https://dontkillmyapp.com/oneplus", BackgroundHelp.helpUrl("OnePlus"))
    assertEquals("https://dontkillmyapp.com/hmdglobal", BackgroundHelp.helpUrl("HMD Global"))
  }

  @Test
  fun theStepsShowUntilDoneAndComeBackWhileTheServiceIsDown() {
    assertTrue(BackgroundHelp.showsXiaomiSteps(xiaomi = true, done = false, notRunning = false))
    assertFalse(BackgroundHelp.showsXiaomiSteps(xiaomi = true, done = true, notRunning = false))
    assertTrue(BackgroundHelp.showsXiaomiSteps(xiaomi = true, done = true, notRunning = true))
    assertFalse(BackgroundHelp.showsXiaomiSteps(xiaomi = false, done = false, notRunning = true))
  }
}
