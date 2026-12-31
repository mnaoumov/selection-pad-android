package dev.mnaoumov.selectionpad

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RowShapeTest {

  /** Measured 2026-12-30: `. ` before the space its line wraps at, on the OnePlus 15 and on the rig. */
  @Test
  fun aStopAndTheSpaceItsLineWrapsAtAreOneGlyph() {
    assertTrue(SelectionObserver.isOneGlyph(14, 70, 2))
    assertTrue(SelectionObserver.isOneGlyph(12, 44, 2))
  }

  @Test
  fun twoVisibleCharactersAreNot() {
    assertFalse(SelectionObserver.isOneGlyph(26, 44, 2))
  }

  @Test
  fun twoLinesOfOneThinCharacterEachAreNot() {
    assertFalse(SelectionObserver.isOneGlyph(10, 100, 2))
  }

  /** `[` of a citation on the OnePlus 15, a thin `i`, and a block's box around one character. */
  @Test
  fun aLoneCharacterIsOneOnlyWhereItsBoxHugsIt() {
    assertTrue(SelectionObserver.isOneGlyph(21, 53, 1))
    assertTrue(SelectionObserver.isOneGlyph(8, 41, 1))
    assertFalse(SelectionObserver.isOneGlyph(640, 44, 1))
  }

  @Test
  fun aBoxWithNoSizeIsNoGlyph() {
    assertFalse(SelectionObserver.isOneGlyph(0, 0, 1))
    assertFalse(SelectionObserver.isOneGlyph(12, 44, 0))
  }

  /** The link that starts a row, 44 px tall and ending at 953, and the wrapped text after it. */
  @Test
  fun aWrappedNodeThatStartsOnTheRowMayGoOnWithIt() {
    assertTrue(TextRow.boxReachesRow(953f, 44f, 909, 1121))
  }

  @Test
  fun aWrappedNodeThatEndsOnTheRowMayGoOnWithItToo() {
    assertTrue(TextRow.boxReachesRow(953f, 44f, 797, 953))
  }

  /** Tight lines overlap by a few pixels, so touching the row is not enough. */
  @Test
  fun aNodeOnTheNextRowsDoesNot() {
    assertFalse(TextRow.boxReachesRow(953f, 44f, 965, 1121))
    assertFalse(TextRow.boxReachesRow(953f, 44f, 945, 1033))
  }

  @Test
  fun aOneLineNodeIsJudgedByItsOwnBottom() {
    assertFalse(TextRow.boxReachesRow(953f, 44f, 909, 953))
  }
}
