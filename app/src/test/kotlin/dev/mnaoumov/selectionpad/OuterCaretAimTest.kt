package dev.mnaoumov.selectionpad

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Where a step onto a text's outer caret stops the pointer. */
class OuterCaretAimTest {

  @Test
  fun aNarrowCharacterRestsAQuarterInsideAfterThePullBack() {
    // The comma of `, are common`: a rectangle of 10 px, the next caret 8 px in, a pull back of 1 px.
    val inset = OuterCaretAim.inset(character = 10f, toCaret = 8f, pullBack = 1f)
    assertEquals(2f, inset + 1f, 0.001f)
    assertTrue("nearer the outer caret than the middle", inset + 1f < 8f / 2 - 1f)
  }

  @Test
  fun aShrinkIsNotPulledBack() {
    assertEquals(5f, OuterCaretAim.inset(character = 20f, toCaret = 20f, pullBack = 0f), 0.001f)
  }

  @Test
  fun aCaretOnTheEdgeItselfLeavesTheCharacterToGoBy() {
    assertEquals(4f, OuterCaretAim.inset(character = 20f, toCaret = 0f, pullBack = 1f), 0.001f)
    assertEquals(4f, OuterCaretAim.inset(character = 20f, toCaret = -3f, pullBack = 1f), 0.001f)
  }

  @Test
  fun theAimStaysInsideTheBoxHoweverNarrowTheCharacter() {
    assertEquals(OuterCaretAim.LEAST_PX, OuterCaretAim.inset(character = 4f, toCaret = 4f, pullBack = 1f), 0.001f)
  }
}
