package dev.mnaoumov.selectionpad

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The hidden-selection anchor read from a WORD move and checked against a pushed-in toolbar. The
 * toolbars are API 35's (WebView 158, 2026-12-06): 558 px on a 720 px screen, held 16 dp (32 px) in,
 * `130..688` from the right and `32..590` from the left. The slack is 10 dp (20 px).
 */
class WordAnchorTest {

  @Test
  fun aWordEndingAtTheFocusGivesItsStart() {
    assertEquals(18, WordVerdict.startEndingAt(focus = 23, from = 18, to = 23))
  }

  @Test
  fun aWordEndingElsewhereGivesNothing() {
    // A focus inside `here` (24..28) at 27 crosses the whole word.
    assertNull(WordVerdict.startEndingAt(focus = 27, from = 24, to = 28))
  }

  @Test
  fun anEmptyOrInvertedWordGivesNothing() {
    assertNull(WordVerdict.startEndingAt(focus = 23, from = 23, to = 23))
    assertNull(WordVerdict.startEndingAt(focus = 23, from = -1, to = 23))
  }

  private fun fits(anchorX: Float, focusX: Float, left: Float, right: Float, fromLeft: Boolean) =
    PushedToolbarFit.fits(anchorX, focusX, left, right, slack = 20f, pushedFromLeft = fromLeft)

  @Test
  fun aWordNearTheRightFitsAToolbarPushedFromTheRight() {
    // `bravo` with its centre at 423, against the toolbar's 409.
    assertTrue(fits(395f, 451f, 130f, 688f, fromLeft = false))
  }

  @Test
  fun aSelectionCentredLeftOfAToolbarPushedFromTheRightDoesNotFit() {
    assertFalse(fits(300f, 340f, 130f, 688f, fromLeft = false))
  }

  @Test
  fun aSelectionCentredJustLeftOfTheSlackDoesNotFit() {
    // Centred at 386, 23 px left of the toolbar's 409: a toolbar centred there would not have been held in.
    assertFalse(fits(370f, 402f, 130f, 688f, fromLeft = false))
  }

  @Test
  fun aWordNearTheLeftFitsAToolbarPushedFromTheLeft() {
    assertTrue(fits(170f, 214f, 32f, 590f, fromLeft = true))
    assertFalse(fits(330f, 400f, 32f, 590f, fromLeft = true))
  }

  @Test
  fun anAnchorRightOfTheFocusNeverFits() {
    assertFalse(fits(451f, 395f, 130f, 688f, fromLeft = false))
  }
}
