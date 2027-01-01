package dev.mnaoumov.selectionpad

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which of the END's two places after a line break a press tries first. */
class BreakPlaceTest {

  @Test
  fun withNothingKnownOnlyACharacterStepStartsOnItsOwnRow() {
    assertFalse(BreakPlace.aboveFirst(repeated = false, found = null, characterStep = true) { true })
    assertTrue(BreakPlace.aboveFirst(repeated = false, found = null, characterStep = false) { true })
  }

  /** A miss is a touch on the page, so wrapped prose gets none. */
  @Test
  fun aRowThatMayBeAWrapIsNotLookedAbove() {
    assertFalse(BreakPlace.aboveFirst(repeated = false, found = null, characterStep = false) { false })
    assertFalse(BreakPlace.worthALook(found = null, everFound = false) { false })
  }

  @Test
  fun theLastLookInTheTextDecidesForEveryCommand() {
    for (characterStep in listOf(true, false)) {
      assertTrue(BreakPlace.aboveFirst(repeated = false, found = true, characterStep) { false })
      assertFalse(BreakPlace.aboveFirst(repeated = false, found = false, characterStep) { true })
    }
  }

  /** A failed look was at another caret. The second announcement is about this one. */
  @Test
  fun aRepeatedAnnouncementOutweighsAFailedLook() {
    assertTrue(BreakPlace.aboveFirst(repeated = true, found = false, characterStep = true) { false })
  }

  @Test
  fun aTextWhereNoLookSucceededIsNotLookedAtAgain() {
    assertTrue(BreakPlace.worthALook(found = null, everFound = false) { true })
    assertTrue(BreakPlace.worthALook(found = true, everFound = true) { false })
    assertFalse(BreakPlace.worthALook(found = false, everFound = false) { true })
  }

  /** Highlighted code: one break ends its text node, the next one is inside one. */
  @Test
  fun aTextWithBothKindsOfBreakIsLookedAtAgain() {
    assertTrue(BreakPlace.worthALook(found = false, everFound = true) { false })
  }

  @Test
  fun aCharacterStepMakesAllItsPushesWhereALookIsNotWorthIt() {
    assertEquals(6, BreakPlace.pushesBeforeAbove(worthALook = false, most = 6))
    assertEquals(2, BreakPlace.pushesBeforeAbove(worthALook = true, most = 6))
  }

  @Test
  fun aRowThatWouldHaveFittedFollowsABreak() {
    assertTrue(BreakPlace.fitsBeside(rowWidth = 300f, room = 300f))
    assertFalse(BreakPlace.fitsBeside(rowWidth = 301f, room = 300f))
  }
}
