package dev.mnaoumov.selectionpad

/** Where a held drag to the document's first or last caret takes the finger. */
object DocumentEdge {

  /**
   * The finger's x: the furthest out of [inset] px from the screen's side, the grab at [grabX], and
   * [caretAim], which puts the edge on the outer caret, or null where that is not measured. It stays on
   * the screen.
   */
  fun fingerX(forward: Boolean, screenWidth: Int, inset: Int, grabX: Float, caretAim: Float?): Float {
    val xs = listOfNotNull(if (forward) (screenWidth - inset).toFloat() else inset.toFloat(), grabX, caretAim)
    return (if (forward) xs.max() else xs.min()).coerceIn(0f, (screenWidth - 1).toFloat())
  }
}
