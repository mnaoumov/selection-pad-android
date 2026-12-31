package dev.mnaoumov.selectionpad

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The one-character floor of a shrink, on both edges. */
class ShrinkFloorTest {

  @Test
  fun theFloorIsOneCharacterShortOfTheAnchor() {
    assertEquals(24, ShrinkFloor.of(Edge.END, 23))
    assertEquals(9, ShrinkFloor.of(Edge.START, 10))
  }

  @Test
  fun oneCharacterLeftIsTheFloor() {
    // `a` of `We saw a cat`, `7..8`, and the `.` of `Some text.`, `9..10`.
    assertTrue(ShrinkFloor.reached(Edge.END, moving = 8, anchor = 7))
    assertTrue(ShrinkFloor.reached(Edge.START, moving = 9, anchor = 10))
  }

  @Test
  fun twoCharactersLeaveAStep() {
    assertFalse(ShrinkFloor.reached(Edge.END, moving = 9, anchor = 7))
    assertFalse(ShrinkFloor.reached(Edge.START, moving = 8, anchor = 10))
  }

  @Test
  fun anAnchorBeforeTheNodeIsNotReachedAtItsFirstCharacter() {
    // A piece at 5 of its parent with the anchor at 2 there: `0..1` of the piece still has a step back.
    assertFalse(ShrinkFloor.reached(Edge.END, moving = 1, anchor = -3))
  }
}
