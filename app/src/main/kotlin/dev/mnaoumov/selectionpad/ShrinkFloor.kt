package dev.mnaoumov.selectionpad

/**
 * How short a dragged handle can make a selection, kept free of Android types so it can be tested on
 * its own: one character. Offsets are both in one node's frame. See [Outcome.AtFloor].
 */
internal object ShrinkFloor {

  /** Where [edge] stops when it is shrunk toward [anchor]: one character short of it. */
  fun of(edge: Edge, anchor: Int): Int = if (edge == Edge.END) anchor + 1 else anchor - 1

  /** Whether [edge], at [moving], is on that floor already, or past it. */
  fun reached(edge: Edge, moving: Int, anchor: Int): Boolean =
    if (edge == Edge.END) moving <= of(edge, anchor) else moving >= of(edge, anchor)
}
