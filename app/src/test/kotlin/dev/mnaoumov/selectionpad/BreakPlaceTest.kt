package dev.mnaoumov.selectionpad

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which of the END's two places after a line break a press tries first. */
class BreakPlaceTest {

  @Test
  fun withNothingKnownOnlyACharacterStepStartsOnItsOwnRow() {
    assertFalse(BreakPlace.aboveFirst(repeated = false, found = null, characterStep = true))
    assertTrue(BreakPlace.aboveFirst(repeated = false, found = null, characterStep = false))
  }

  @Test
  fun theLastLookInTheTextDecidesForEveryCommand() {
    for (characterStep in listOf(true, false)) {
      assertTrue(BreakPlace.aboveFirst(repeated = false, found = true, characterStep))
      assertFalse(BreakPlace.aboveFirst(repeated = false, found = false, characterStep))
    }
  }

  /** A failed look was at another caret. The second announcement is about this one. */
  @Test
  fun aRepeatedAnnouncementOutweighsAFailedLook() {
    assertTrue(BreakPlace.aboveFirst(repeated = true, found = false, characterStep = true))
  }

  @Test
  fun aFailedLookLeavesACharacterStepAllItsPushes() {
    assertEquals(6, BreakPlace.pushesBeforeAbove(found = false, most = 6))
    assertEquals(2, BreakPlace.pushesBeforeAbove(found = null, most = 6))
    assertEquals(2, BreakPlace.pushesBeforeAbove(found = true, most = 6))
  }

  @Test
  fun aRowThatWouldHaveFittedFollowsABreak() {
    assertTrue(BreakPlace.fitsBeside(rowWidth = 300f, room = 300f))
    assertFalse(BreakPlace.fitsBeside(rowWidth = 301f, room = 300f))
  }
}
