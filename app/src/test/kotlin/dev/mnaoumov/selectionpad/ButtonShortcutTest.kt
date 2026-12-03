package dev.mnaoumov.selectionpad

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ButtonShortcutTest {

  private val pkg = "dev.mnaoumov.selectionpad"
  private val cls = "dev.mnaoumov.selectionpad.AscAccessibilityService"

  @Test
  fun anEmptyOrMissingTargetListIsNotAssigned() {
    assertFalse(ButtonShortcut.assigned(pkg, cls, listOf(null, "", null)))
  }

  @Test
  fun theShortFormIsAssigned() {
    assertTrue(ButtonShortcut.assigned(pkg, cls, listOf("$pkg/.AscAccessibilityService")))
  }

  @Test
  fun theFullFormAmongOtherTargetsIsAssigned() {
    val list = "com.x8bit.bitwarden/com.x8bit.bitwarden.Autofill:$pkg/$cls"
    assertTrue(ButtonShortcut.assigned(pkg, cls, listOf(null, list)))
  }

  @Test
  fun aReconnectSaysNothingWhenNoShortcutWasThereAtTheUnbind() {
    assertEquals(ButtonShortcut.Reconnect.NOTHING, ButtonShortcut.reconnect(shortcutAtUnbind = false, assignedNow = false))
    // A shortcut added while the service was off did not turn it off.
    assertEquals(ButtonShortcut.Reconnect.NOTHING, ButtonShortcut.reconnect(shortcutAtUnbind = false, assignedNow = true))
  }

  @Test
  fun aReconnectAfterAShortcutOffSaysWhetherTheShortcutIsStillThere() {
    assertEquals(ButtonShortcut.Reconnect.STILL_ASSIGNED, ButtonShortcut.reconnect(shortcutAtUnbind = true, assignedNow = true))
    assertEquals(ButtonShortcut.Reconnect.REMOVED, ButtonShortcut.reconnect(shortcutAtUnbind = true, assignedNow = false))
  }

  @Test
  fun theShortcutIsBlamedForAnOffWhenItWasOrIsAssigned() {
    assertFalse(ButtonShortcut.blamedForOff(shortcutAtUnbind = false, assignedNow = false))
    assertTrue(ButtonShortcut.blamedForOff(shortcutAtUnbind = true, assignedNow = false))
    assertTrue(ButtonShortcut.blamedForOff(shortcutAtUnbind = false, assignedNow = true))
  }

  @Test
  fun closingThePadSaysTheWayBackOnlyWhereNoneIsInReachOrAShortcutMisleads() {
    assertTrue(ButtonShortcut.needsWayBack(tileInPanel = false, notificationOn = false, assignedNow = false))
    assertFalse(ButtonShortcut.needsWayBack(tileInPanel = true, notificationOn = false, assignedNow = false))
    assertFalse(ButtonShortcut.needsWayBack(tileInPanel = false, notificationOn = true, assignedNow = false))
    assertTrue(ButtonShortcut.needsWayBack(tileInPanel = true, notificationOn = true, assignedNow = true))
  }

  @Test
  fun turningTheServiceOnShowsAPadThatWasClosedAndARestartDoesNot() {
    assertTrue(ServiceStatus.showOnConnect(padVisible = false, offSinceConnect = true))
    assertFalse(ServiceStatus.showOnConnect(padVisible = false, offSinceConnect = false))
    assertTrue(ServiceStatus.showOnConnect(padVisible = true, offSinceConnect = false))
  }

  @Test
  fun anotherServiceOfTheSamePackageOrAnotherPackageIsNot() {
    assertFalse(ButtonShortcut.assigned(pkg, cls, listOf("$pkg/.Other", "other.pkg/.AscAccessibilityService")))
  }
}
