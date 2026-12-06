package dev.mnaoumov.selectionpad

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The hidden-selection probe's reading of a node's two traversal answers. The numbers are the rig's
 * (WebView 158, 2026-12-05): `alpha` at 12..17 on a 27-character row went forward `17..18` and back
 * `16..17`, and the next row forward `0..1` and back `26..27`.
 */
class ProbeVerdictTest {

  @Test
  fun aForwardMoveFromPastTheStartIsTheFocus() {
    assertEquals(ProbeVerdict.First.Holds(17), ProbeVerdict.afterForward(17))
  }

  @Test
  fun aForwardMoveFromTheStartCannotTell() {
    assertEquals(ProbeVerdict.First.AskBackward, ProbeVerdict.afterForward(0))
  }

  @Test
  fun aSilentForwardMoveCannotTell() {
    assertEquals(ProbeVerdict.First.AskBackward, ProbeVerdict.afterForward(null))
  }

  @Test
  fun aNodeWithoutTheFocusGoesFromItsStartAndBackToItsEnd() {
    assertNull(ProbeVerdict.afterBackward(27, forwardSilent = false, to = 27))
  }

  @Test
  fun aFocusAtTheStartHasNothingToCrossGoingBack() {
    assertEquals(0, ProbeVerdict.afterBackward(27, forwardSilent = false, to = null))
  }

  @Test
  fun aFocusAtTheEndHasNothingToCrossGoingForward() {
    assertEquals(27, ProbeVerdict.afterBackward(27, forwardSilent = true, to = 27))
  }

  @Test
  fun aNodeThatAnswersNeitherWayHoldsNothing() {
    assertNull(ProbeVerdict.afterBackward(27, forwardSilent = true, to = null))
  }
}
