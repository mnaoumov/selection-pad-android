package dev.mnaoumov.selectionpad

/** Where to look for the END just after a line break, which Chrome draws in one of two places: see [HandleLocator.endAboveBreak]. */
internal object BreakPlace {

  /**
   * Whether a press looks on the row above before the start of the row: the END was announced there twice
   * ([repeated]), or the last look in this text [found] it there. With no look yet (null) a character step
   * starts at the row's start, where its silence tells, and any other command looks above.
   */
  fun aboveFirst(repeated: Boolean, found: Boolean?, characterStep: Boolean): Boolean = repeated || (found ?: !characterStep)

  /** How many silent pushes along the row a character step makes before it looks above: all of [most] where a look has failed. */
  fun pushesBeforeAbove(found: Boolean?, most: Int): Int = if (found == false) most else PUSHES_BEFORE_ABOVE

  /** Whether a row [rowWidth] wide would have fitted in the [room] left on the row before it, so that only a break can part them. */
  fun fitsBeside(rowWidth: Float, room: Float): Boolean = rowWidth <= room

  private const val PUSHES_BEFORE_ABOVE = 2
}
