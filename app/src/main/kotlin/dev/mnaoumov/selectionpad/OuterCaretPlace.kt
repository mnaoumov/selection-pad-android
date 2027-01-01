package dev.mnaoumov.selectionpad

/**
 * Which of the two places Chrome draws the END's handle in a press tries first, where the END is on a block's
 * first caret: see `SelectionDriver.offTheOuterCaret`.
 */
internal object OuterCaretPlace {

  /**
   * Whether to start under the block's own first letter, and not at the end of the text above: the END came straight
   * from a row that ends ([rowBottomBefore]) above the block's top ([rowTop]). One that was inside the block before
   * ([fromThisText]) or below it can be in either place and is more often above, where a miss also costs less: that
   * look moves along its row, and the other one moves across rows, which scrolls the page.
   */
  fun ownRowFirst(fromThisText: Boolean, rowBottomBefore: Int?, rowTop: Int?): Boolean =
    !fromThisText && rowBottomBefore != null && rowTop != null && rowBottomBefore <= rowTop
}
