package dev.mnaoumov.selectionpad

/** Where to look for the END just after a line break, which Chrome draws in one of two places: see [HandleLocator.endAboveBreak]. */
internal object BreakPlace {

  /**
   * Whether a press looks on the row above before the start of the row: the END was announced there twice
   * ([repeated]), or the last look in this text [found] it there. With no look yet (null) a character step
   * starts at the row's start, where its silence tells, and any other command looks above where the row is
   * [surelyAfterABreak]. Not at any other row: a look that misses is a touch on the page, and it is not free.
   */
  fun aboveFirst(repeated: Boolean, found: Boolean?, characterStep: Boolean, surelyAfterABreak: () -> Boolean): Boolean =
    repeated || (found ?: (!characterStep && surelyAfterABreak()))

  /**
   * Whether silence at the start of a row is worth a look above. In a plain `<pre>` the handle is at the start of the
   * row and the first move of a step is silent anyway, so there one failed look is enough. Highlighted code has both
   * kinds of break in one text, and where a look has [everFound] the END, the next break gets its own. With no look
   * yet it is worth one only where the row is [surelyAfterABreak], because a row that wraps is silent too.
   */
  fun worthALook(found: Boolean?, everFound: Boolean, surelyAfterABreak: () -> Boolean): Boolean =
    everFound || (found == null && surelyAfterABreak())

  /** How many silent pushes along the row a character step makes before it looks above: all of [most] where that is hardly worth it. */
  fun pushesBeforeAbove(worthALook: Boolean, most: Int): Int = if (worthALook) PUSHES_BEFORE_ABOVE else most

  /** Whether a row [rowWidth] wide would have fitted in the [room] left on the row before it, so that only a break can part them. */
  fun fitsBeside(rowWidth: Float, room: Float): Boolean = rowWidth <= room

  /**
   * The distance from one row to the next where [breaks] line breaks part two texts whose rows are [drop] apart, or
   * null where there is no blank row between the two. Every break is taken for one row, and not every [lineHeight] of
   * the drop: that is the height of a character's rectangle, and a page with a generous line height has its rows
   * further apart.
   */
  fun blankRowPitch(breaks: Int, drop: Float, lineHeight: Float): Float? =
    if (breaks > 1 && lineHeight > 0f && drop >= lineHeight * MIN_ROWS_WITH_A_BLANK) drop / breaks else null

  /**
   * The x at which a blank row starts between a row [above] it and one [below] it. In centred text that is the middle
   * the two share, and in text aligned to the right their right side. Rows that share nothing are taken for
   * left-aligned ones with an indent. Chrome rounds its rectangles to whole CSS pixels, so the two sides are compared
   * with a part of [lineHeight] to spare: on the handset profile, 3.5 px to a CSS one, two middles were 2 px apart.
   */
  fun blankRowX(above: ClosedFloatingPointRange<Float>, below: ClosedFloatingPointRange<Float>, lineHeight: Float): Float {
    fun same(one: Float, other: Float) = kotlin.math.abs(one - other) <= lineHeight * SAME_PLACE
    val middle = (below.start + below.endInclusive) / 2
    return when {
      same(above.start, below.start) -> below.start
      same((above.start + above.endInclusive) / 2, middle) -> middle
      same(above.endInclusive, below.endInclusive) -> below.endInclusive
      else -> below.start
    }
  }

  private const val PUSHES_BEFORE_ABOVE = 2
  private const val MIN_ROWS_WITH_A_BLANK = 1.5f
  private const val SAME_PLACE = 0.125f
}
