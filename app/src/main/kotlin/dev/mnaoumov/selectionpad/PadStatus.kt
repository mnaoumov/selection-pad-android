package dev.mnaoumov.selectionpad

import kotlin.math.abs

/**
 * The pad's status line, in words. Each line says what happened or what to do next, never only that
 * something is wrong: a closed tester (2026-11-21) read every line as an error, because most of them
 * named a state of the pad ("lost the handle", "can't see the end") and not an act.
 *
 * Short on purpose. The docked line is a narrow column beside the header's buttons, and it shrinks its
 * text to fit.
 */
internal object PadStatus {

  /** Before the first press: the one thing the pad cannot do for the user. */
  const val START = "long-press text, then use the buttons"

  /** Nothing is selected on screen. */
  const val SELECT_FIRST = "long-press a word to select it first"

  /** Something is selected, and the pad cannot see it: only a new selection is announced. */
  const val RESELECT = "tap elsewhere, then long-press the text again"

  /** Something is selected, a new selection was tried, and the app announced neither: see [ReselectAdvice]. */
  fun unreported(app: String): String = "$app keeps its selection to itself — drag its own handles by hand"

  /** The selection is announced, but with no place on screen a handle could be at. */
  const val UNPLACED = "this app doesn't say where its text is — drag its own handles by hand"

  const val NOTIFICATION = "swipe the notification away, then press again"
  /** A step the pad cannot make in a web page's text field, which the keyboard can. */
  const val TEXT_FIELD = "a text field — use char here, or your keyboard's arrows"
  const val EDGE_ZONE = "drag this handle in from the screen edge by hand once"
  const val OPEN_APP = "open Selection Pad from your app list"
  const val NO_MOVE = "didn't move — press again"
  /** [NO_MOVE] for a press the user stopped, where "press again" would contradict them. */
  const val STOPPED_SHORT = "didn't move"
  const val NEW_SELECTION = "new selection — moving the end"
  const val REPEATING = "repeating — tap to stop"

  fun moving(edge: Edge): String = "moving the ${edge.word()}"

  fun menu(masked: Boolean): String = if (masked) "the copy menu is hidden" else "the copy menu is shown"

  fun describe(outcome: Outcome, edge: Edge, toRight: Boolean): String = when (outcome) {
    is Outcome.Moved -> when {
      // Stopped one short of where it was going: the next caret's handle would be off the screen.
      outcome.stoppedAtScreenEdge -> "stopped at the screen's edge"
      // Two offsets in two different nodes: neither number says anything next to the other.
      outcome.crossedNode -> "moved into the next piece of text"
      outcome.fromOffset == outcome.toOffset -> NO_MOVE
      else -> moved(outcome.toOffset - outcome.fromOffset)
    }
    Outcome.NoSelection -> SELECT_FIRST
    Outcome.HandleLost -> RESELECT
    Outcome.TextField -> TEXT_FIELD
    // The app moved the other end as well; the selection on screen is what the pad steps from now.
    Outcome.AnchorMoved -> "both ends moved — check what is selected"
    // Not "reselect": nothing was touched, and the same long-press on the same wrapped paragraph
    // refuses again. Selecting inside ONE line is the thing that works.
    Outcome.RowUnknown -> "select within one line here"
    // Nothing was touched. A browser often answers the second ask; a hand drag works where it does not.
    Outcome.ColumnUnknown -> "press again, or drag this handle by hand"
    // The selection is untouched. Lower on screen, the toolbar goes above it.
    Outcome.HandleCovered -> "scroll the text lower, clear of the menu"
    Outcome.AtFloor -> "one character left — it can't get shorter"
    Outcome.AtDocumentEdge -> "already at the ${edge.word()} of the text"
    // Nothing was touched; a heads-up goes by itself, and swiping it away works too.
    Outcome.Obstructed -> NOTIFICATION
    // Nothing more was touched. The selection is intact, and the other edge can still be moved.
    Outcome.InEdgeZone -> EDGE_ZONE
    // Nothing was touched. Higher on screen the handle is clear of the system's gesture bar.
    Outcome.InGestureBar -> "scroll the text higher, off the gesture bar"
    // Nothing was touched. Nudging that handle by hand announces where it is.
    Outcome.EdgeUnknown -> "nudge the ${edge.word()} handle by hand once"
    // Nothing was touched. Scrolling the selection back into view makes the next press work.
    Outcome.OffScreen -> "scroll the selection back into view"
    // Nothing was touched, and nothing has scrolled: the app never gave this text a place on screen.
    Outcome.Unplaced -> UNPLACED
    // Nothing was touched. The text beyond the edge is off screen; the next press works once it is not.
    Outcome.BeyondOffScreen -> if (toRight) "scroll down a little for the text after it" else "scroll up a little for the text before it"
    Outcome.NeighbourUnmeasured -> "press again to go on into the ${if (edge == Edge.END) "next" else "previous"} text"
    // Nothing was touched. A handle on that caret would be drawn off the screen, and nothing can grab it there.
    Outcome.PastScreenEdge -> "stopped at the screen's edge"
    is Outcome.Degraded -> "moved one character — this word's edge isn't known yet"
    // The edge moved, but its offsets cannot be compared with the ones before, so there is no count to give.
    Outcome.HandleMoved -> if (toRight) "moved forward" else "moved back"
    Outcome.DrawnStepUnsupported -> "only char and line steps work in this app"
  }

  private fun moved(by: Int): String {
    val count = abs(by)
    return "moved $count ${if (count == 1) "character" else "characters"} ${if (by > 0) "forward" else "back"}"
  }

  private fun Edge.word(): String = if (this == Edge.END) "end" else "start"
}