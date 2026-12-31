package dev.mnaoumov.selectionpad

import org.junit.Assert.assertEquals
import org.junit.Test

/** How far one character step goes where the next characters are line breaks. */
class VisibleStepTest {

  private fun step(vararg boxed: Boolean) = VisibleStep.characters(boxed.toList(), forward = true, skipsRowStart = false)

  private fun endStep(forward: Boolean, vararg boxed: Boolean) = VisibleStep.characters(boxed.toList(), forward, skipsRowStart = true)

  @Test
  fun aVisibleCharacterIsOneStep() {
    assertEquals(1, step(true, true, true))
    assertEquals(1, step(true, false, false, true))
  }

  /** The caret after a lone break is at the start of the next line, beside a visible character. */
  @Test
  fun aLoneBreakIsOneStep() {
    assertEquals(1, step(false, true, true))
  }

  /** `let one`, two breaks, `b = two`: from 7 to 9, and back from 9 to 7. */
  @Test
  fun aBlankLineIsSteppedOverWithTheBreakBeforeIt() {
    assertEquals(2, step(false, false, true))
    assertEquals(4, step(false, false, false, false, true, true))
  }

  /** The end of the node, or text the browser does not place: the step is judged as before. */
  @Test
  fun withNothingVisibleAheadItIsOneCharacter() {
    assertEquals(1, step(false, false, false))
    assertEquals(1, step())
  }

  /** The END, whose handle may be drawn on the blank line: from 7 to 10, past the `b`, and back from 10 to 7. */
  @Test
  fun anEndTakesTheCharacterAfterABlankLineWithIt() {
    assertEquals(3, endStep(true, false, false, true))
    assertEquals(3, endStep(false, true, false, false, true))
    // From the caret between them, where a word step can leave it.
    assertEquals(2, endStep(false, false, false, true))
  }

  @Test
  fun anEndStillStopsAfterALoneBreak() {
    assertEquals(1, endStep(true, false, true))
    assertEquals(1, endStep(false, true, false, true))
    assertEquals(1, endStep(false, false, true))
    assertEquals(1, endStep(false, true, true))
    assertEquals(1, endStep(false, true, false, false))
    assertEquals(1, endStep(true))
  }
}
