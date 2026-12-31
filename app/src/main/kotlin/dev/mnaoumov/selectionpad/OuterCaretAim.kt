package dev.mnaoumov.selectionpad

/**
 * How far inside a text's box a step onto its outer caret stops the pointer, kept free of Android types so
 * it can be tested on its own. See `SelectionDriver.insideTheNode`.
 */
internal object OuterCaretAim {

  /** The part of a character the pointer rests inside the box: inside it, and still nearer the outer caret than the next. */
  const val FRACTION = 0.25f

  /** The least the pointer is aimed inside the box, however narrow the character: on the edge itself is outside. */
  const val LEAST_PX = 0.5f

  /**
   * The aim's distance inside the box, for a pointer that is pulled back a further [pullBack] px toward the
   * next caret before it lifts, so that it RESTS a quarter of a character inside.
   *
   * [toCaret] is the distance from the box's edge to the caret the step starts from, and that is what the
   * middle between the two carets goes by. The character's own rectangle, [character] px wide, can be wider.
   * Measured 2026-12-31 on the rig, Chrome 145: a comma whose rectangle was 10 px wide with the next caret
   * 8 px in. A quarter of 10 px and the 1 px pull back left the pointer half a pixel from the middle, and the
   * lift put the edge back on the caret it came from, on every press.
   */
  fun inset(character: Float, toCaret: Float, pullBack: Float): Float {
    val gap = if (toCaret > 0f) minOf(character, toCaret) else character
    return maxOf(gap * FRACTION - pullBack, LEAST_PX)
  }
}
