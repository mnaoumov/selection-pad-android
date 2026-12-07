package dev.mnaoumov.selectionpad

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Boxes from Moon+ Reader 10.8 on the rig (2026-12-07): 96 x 116 px handles, lines 45 px apart in a paragraph. */
class DrawnHandlesTest {

  private fun box(left: Int, top: Int) = Box(left, top, left + 96, top + 116)

  @Test
  fun handlesOnOneRowAreOrderedByColumn() {
    assertTrue(DrawnHandles.startsFirst(box(61, 399), box(141, 399)))
    assertFalse(DrawnHandles.startsFirst(box(141, 399), box(61, 399)))
  }

  @Test
  fun handlesOnTwoRowsAreOrderedByRowWhateverTheColumn() {
    // After an END dragged up past the START: dot2 at the end of the line above, dot1 at the start of `quick`.
    assertTrue(DrawnHandles.startsFirst(box(553, 322), box(61, 399)))
    assertFalse(DrawnHandles.startsFirst(box(61, 444), box(553, 399)))
  }

  @Test
  fun aCharacterStepMovesTheBoxAlongItsRow() {
    assertTrue(DrawnHandles.moved(box(181, 399), box(198, 399), PadCommand.CHAR_RIGHT))
    assertFalse(DrawnHandles.moved(box(181, 399), box(181, 399), PadCommand.CHAR_RIGHT))
    assertFalse(DrawnHandles.moved(box(181, 399), box(198, 399), PadCommand.CHAR_LEFT))
    assertTrue(DrawnHandles.moved(box(61, 399), box(53, 399), PadCommand.CHAR_LEFT))
  }

  @Test
  fun aCharacterStepAtARowsEndGoesOntoTheNextRow() {
    assertTrue(DrawnHandles.moved(box(560, 399), box(0, 444), PadCommand.CHAR_RIGHT))
    assertTrue(DrawnHandles.moved(box(0, 444), box(560, 399), PadCommand.CHAR_LEFT))
    assertFalse(DrawnHandles.moved(box(0, 444), box(560, 399), PadCommand.CHAR_RIGHT))
  }

  @Test
  fun aLineStepNeedsTheBoxOnAnotherRow() {
    assertTrue(DrawnHandles.moved(box(198, 399), box(201, 444), PadCommand.LINE_DOWN))
    assertTrue(DrawnHandles.moved(box(201, 444), box(198, 399), PadCommand.LINE_UP))
    // A snap of a few pixels within the row is not a line.
    assertFalse(DrawnHandles.moved(box(198, 399), box(201, 401), PadCommand.LINE_DOWN))
    assertFalse(DrawnHandles.moved(box(198, 399), box(198, 444), PadCommand.LINE_UP))
  }

  @Test
  fun onlyCharacterAndLineStepsDragTheHandles() {
    assertTrue(DrawnHandles.handles(PadCommand.CHAR_LEFT))
    assertTrue(DrawnHandles.handles(PadCommand.LINE_DOWN))
    assertFalse(DrawnHandles.handles(PadCommand.WORD_RIGHT))
    assertFalse(DrawnHandles.handles(PadCommand.PAGE_DOWN))
    assertFalse(DrawnHandles.handles(PadCommand.DOC_END))
  }

  @Test
  fun eachAttemptReachesFurther() {
    assertEquals(4f, DrawnHandles.reach(PadCommand.CHAR_RIGHT, 1, 2f))
    assertEquals(8f, DrawnHandles.reach(PadCommand.CHAR_RIGHT, 2, 2f))
    assertEquals(24f, DrawnHandles.reach(PadCommand.LINE_UP, 2, 2f))
  }

  @Test
  fun onlyMoonReaderIsKnown() {
    assertTrue(DrawnHandles.knows("com.flyersoft.moonreader"))
    assertTrue(DrawnHandles.knows("com.flyersoft.moonreaderp"))
    assertFalse(DrawnHandles.knows("org.telegram.messenger"))
    assertFalse(DrawnHandles.knows(null))
  }
}
