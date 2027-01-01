package dev.mnaoumov.selectionpad

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which of the END's two places on a block's first caret a press tries first. */
class OuterCaretPlaceTest {

  @Test
  fun anEndThatCameStraightFromAboveIsLookedForOnItsOwnRow() {
    assertTrue(OuterCaretPlace.ownRowFirst(fromThisText = false, rowBottomBefore = 899, rowTop = 937))
  }

  @Test
  fun anEndDraggedBackIsLookedForAboveFirst() {
    assertFalse(OuterCaretPlace.ownRowFirst(fromThisText = true, rowBottomBefore = 985, rowTop = 937))
    assertFalse(OuterCaretPlace.ownRowFirst(fromThisText = false, rowBottomBefore = 1073, rowTop = 937))
  }

  /** The look above is the one that costs less when it misses. */
  @Test
  fun withNothingKnownItIsLookedForAboveFirst() {
    assertFalse(OuterCaretPlace.ownRowFirst(fromThisText = false, rowBottomBefore = null, rowTop = 937))
    assertFalse(OuterCaretPlace.ownRowFirst(fromThisText = false, rowBottomBefore = 899, rowTop = null))
  }
}
