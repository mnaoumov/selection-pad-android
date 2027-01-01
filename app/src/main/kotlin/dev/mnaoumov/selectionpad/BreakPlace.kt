package dev.mnaoumov.selectionpad

/** Where to look for the END just after a line break, which Chrome draws in one of two places: see [HandleLocator.endAboveBreak]. */
internal object BreakPlace {

  /**
   * Whether a press looks on the row above before the start of the row: the END was announced there twice
   * ([repeated]), or the last look in this text [found] it there. With no look yet (null) a character step
   * starts at the row's start, where its silence tells, and any other command looks above.
   */
  fun aboveFirst(repeated: Boolean, found: Boolean?, characterStep: Boolean): Boolean = repeated || (found ?: !characterStep)

  /**
   * Whether silence at the start of a row is worth a look above. In a plain `<pre>` the handle is at the start of the
   * row and the first move of a step is silent anyway, so there one failed look is enough. Highlighted code has both
   * kinds of break in one text, and where a look has [everFound] the END, the next break gets its own.
   */
  fun worthALook(found: Boolean?, everFound: Boolean): Boolean = found != false || everFound

  /** How many silent pushes along the row a character step makes before it looks above: all of [most] where that is hardly worth it. */
  fun pushesBeforeAbove(worthALook: Boolean, most: Int): Int = if (worthALook) PUSHES_BEFORE_ABOVE else most

  /** Whether a row [rowWidth] wide would have fitted in the [room] left on the row before it, so that only a break can part them. */
  fun fitsBeside(rowWidth: Float, room: Float): Boolean = rowWidth <= room

  private const val PUSHES_BEFORE_ABOVE = 2
}
