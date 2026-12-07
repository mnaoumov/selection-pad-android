package dev.mnaoumov.selectionpad

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class PadStatusTest {

  private fun describe(outcome: Outcome, edge: Edge = Edge.END, toRight: Boolean = true) =
    PadStatus.describe(outcome, edge, toRight)

  @Test
  fun aMoveSaysHowFarAndWhichWay() {
    assertEquals("moved 1 character forward", describe(Outcome.Moved(16, 17)))
    assertEquals("moved 3 characters back", describe(Outcome.Moved(16, 13)))
    assertEquals("didn't move — press again", describe(Outcome.Moved(16, 16)))
  }

  @Test
  fun aDrawnHandleMoveGivesNoNumber() {
    // The pad reads no text where an app draws its own handles, so it has no offset to count.
    assertEquals("moved forward", describe(Outcome.HandleMoved, toRight = true))
    assertEquals("moved back", describe(Outcome.HandleMoved, toRight = false))
  }

  @Test
  fun aMoveIntoAnotherNodeGivesNoNumber() {
    // The two offsets count different pieces of text, so their difference means nothing.
    assertEquals("moved into the next piece of text", describe(Outcome.Moved(33, 1, crossedNode = true)))
  }

  @Test
  fun theEdgeBeingMovedIsTheOneNamed() {
    assertEquals("nudge the start handle by hand once", describe(Outcome.EdgeUnknown, Edge.START))
    assertEquals("already at the end of the text", describe(Outcome.AtDocumentEdge))
  }

  @Test
  fun textOffScreenSaysWhichWayToScroll() {
    assertEquals("scroll down a little for the text after it", describe(Outcome.BeyondOffScreen, toRight = true))
    assertEquals("scroll up a little for the text before it", describe(Outcome.BeyondOffScreen, toRight = false))
  }

  @Test
  fun noLineReadsAsAFault() {
    val outcomes = listOf(
      Outcome.Moved(1, 1), Outcome.NoSelection, Outcome.HandleLost, Outcome.AnchorMoved, Outcome.RowUnknown,
      Outcome.ColumnUnknown, Outcome.HandleCovered, Outcome.AtFloor, Outcome.AtDocumentEdge, Outcome.Obstructed,
      Outcome.InEdgeZone, Outcome.InGestureBar, Outcome.EdgeUnknown, Outcome.OffScreen, Outcome.Unplaced, Outcome.BeyondOffScreen,
      Outcome.NeighbourUnmeasured, Outcome.PastScreenEdge, Outcome.Degraded("no known word boundary yet"),
      Outcome.HandleMoved, Outcome.DrawnStepUnsupported,
    )
    for (outcome in outcomes) {
      val line = describe(outcome)
      for (fault in listOf("lost", "won't", "can't see", "couldn't", "failed", "error", "block")) {
        assertFalse("'$line' says '$fault'", line.contains(fault))
      }
    }
  }
}