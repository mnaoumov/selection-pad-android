package dev.mnaoumov.selectionpad

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Steps into text whose near characters have no box: line breaks, and the space a line wraps at. */
class NearEndTest {

  /** `let a = { long: 1 }`, a break, `go`, a break: 23 characters, `go` at 20, its `o` at 21. */
  @Test
  fun thePieceBeforeTheLastBreakIsTheOneWithTheVisibleCharacter() {
    assertTrue(NearEnd.isIn(21, at = 20, length = 2))
    assertFalse(NearEnd.isIn(21, at = 22, length = 1))
    assertFalse(NearEnd.isIn(21, at = 8, length = 11))
  }

  /** `← char` with the END, back out of the next paragraph: onto the end of `go`. */
  @Test
  fun anEndShrinksOntoTheEndOfTheVisibleText() {
    assertEquals(2, NearEnd.target(21, at = 20, length = 2, forward = false, growing = false))
    // The break in the same piece, `go` and a break, and a plain `<pre>` in one piece.
    assertEquals(2, NearEnd.target(21, at = 20, length = 3, forward = false, growing = false))
    assertEquals(12, NearEnd.target(11, at = 0, length = 13, forward = false, growing = false))
  }

  /** `← char` with the START: a break of its own cannot hold the edge, one in the same piece can. */
  @Test
  fun aStartGrowsOntoTheVisibleCharacterOrBesideIt() {
    assertEquals(1, NearEnd.target(21, at = 20, length = 2, forward = false, growing = true))
    assertEquals(12, NearEnd.target(11, at = 0, length = 13, forward = false, growing = true))
    // `, such as ` and the space its line wraps at.
    assertEquals(9, NearEnd.target(8, at = 0, length = 10, forward = false, growing = true))
  }

  /** The mirror: `→ char` with the END off the end of a line. */
  @Test
  fun anEndGrowsOntoTheVisibleCharacterOrBesideIt() {
    assertEquals(1, NearEnd.target(12, at = 12, length = 3, forward = true, growing = true))
    assertEquals(1, NearEnd.target(12, at = 11, length = 5, forward = true, growing = true))
    assertEquals(2, NearEnd.target(13, at = 11, length = 6, forward = true, growing = true))
  }

  @Test
  fun aStartShrinksOntoTheStartOfTheVisibleText() {
    assertEquals(0, NearEnd.target(12, at = 12, length = 3, forward = true, growing = false))
    assertEquals(1, NearEnd.target(12, at = 11, length = 5, forward = true, growing = false))
  }
}
