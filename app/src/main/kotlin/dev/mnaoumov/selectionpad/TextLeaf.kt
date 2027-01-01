package dev.mnaoumov.selectionpad

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo

/**
 * The text next to a node, as [HandleLocator]'s leaf walk finds it: the characters [from] until [until]
 * of [node]. That is the whole node, except where the walk started inside one of its hidden pieces.
 *
 * **Chrome hides the pieces of an element that holds nothing but text.** Such an element is a leaf of
 * the tree: it answers for all of its text and lists no children, while a selection is announced from
 * the text nodes inside it, which name it as their parent. Measured 2026-12-31 on the rig (Chrome 145):
 * `<sup><a><span>[</span>4<span>]</span></a></sup>` is one node of 3 characters, announced as `[`, `4`
 * and `]` (with an `href` on the `<a>` the three are listed). `<p>Plain words and <span>marked</span>
 * ones here.</p>` is one node of 33, announced as 16, 6 and 11. The walk used to go on from the parent,
 * so `→ char` from the end of `and ` stepped over the rest of the paragraph into the next one.
 *
 * [box] and [boxLength] are the part of it on the row nearest the walk's start, for a caller that sizes
 * by an average or compares rows. For a whole node they are the node's own.
 */
class TextLeaf(
  val node: AccessibilityNodeInfo,
  val from: Int,
  val until: Int,
  val box: Rect,
  val boxLength: Int,
  // False where the platform would not measure the pieces, and the range was worked out from their boxes.
  val measured: Boolean = true,
)

/** Where a hidden piece starts in the node that holds it. */
sealed interface PieceOffset {
  class At(val offset: Int) : PieceOffset

  /** The platform measures both, and the piece's characters are not the node's: a label, say. */
  data object NotThere : PieceOffset

  /** The platform has not measured one of them. It may on a later ask. */
  data object Unmeasured : PieceOffset
}

/**
 * The near end of a neighbour whose outer characters have no box, a line break or the space a line wraps
 * at: [visible] is the index, in the neighbour's text, of the first character past them that has one.
 */
object NearEnd {
  /** Whether a piece of [length] characters that starts at [at] is the one with [visible] in it. */
  fun isIn(visible: Int, at: Int, length: Int): Boolean = visible in at until at + length

  /**
   * Where a step ends, counted in the piece [isIn] accepts.
   *
   * A grow stops between the characters without a box and the visible one where they share a piece: the
   * handle is drawn there. Where the piece starts with the visible one, that caret is announced from a
   * break that is a text node of its own, which has no width to aim at, so the grow takes the visible
   * character too. A shrink ends beside the visible character either way.
   */
  fun target(visible: Int, at: Int, length: Int, forward: Boolean, growing: Boolean): Int {
    val index = visible - at
    val stopsBeside = !growing || (if (forward) index > 0 else index < length - 1)
    return if (forward == stopsBeside) index else index + 1
  }
}

/** Where a row begins inside one text. */
object RowStart {
  /**
   * The index at which the row of [glyphs]' last character begins, or null where the row does not begin in
   * them after a character without a box: the space a line wraps at, or a line break. Where the last one has
   * no box itself, the row is the one of the character before it. Bottoms up to half of [lineHeight] apart are
   * one row, because a superscript's sits above its line.
   */
  fun afterBlank(glyphs: List<Glyph?>, lineHeight: Float): Int? {
    val last = glyphs.indices.reversed().take(2).firstOrNull { glyphs[it] != null } ?: return null
    val bottom = glyphs[last]!!.bottom
    var start = last
    for (i in last - 1 downTo 0) {
      val glyph = glyphs[i] ?: continue
      if (kotlin.math.abs(glyph.bottom - bottom) > lineHeight / 2) return start.takeIf { it > i + 1 }
      start = i
    }
    return null
  }
}

/** How many characters one step takes where some of the next ones have no box. */
object VisibleStep {
  /**
   * [boxed] says, for the characters from the moving edge on in the direction of travel, whether each has a
   * box. A caret with a character without a box on both sides cannot be aimed at and has no handle to grab:
   * the blank line of a code block. So the step goes on to the near side of the first visible character, and
   * one break is still one step. With nothing visible in sight it is one character.
   *
   * With [skipsRowStart] the caret after such a run is no stop either, and the visible character after the run
   * belongs to the same step, [forward] and back. That is for the END: see [HandleLocator.charactersToNextCaret].
   */
  fun characters(boxed: List<Boolean>, forward: Boolean, skipsRowStart: Boolean): Int {
    val run = boxed.indexOf(true)
    if (!skipsRowStart) return run.coerceAtLeast(1)
    if (forward) return if (run >= 2) run + 1 else 1
    if (run != 0) return run.coerceAtLeast(1)
    val before = boxed.drop(1).indexOf(true)
    return if (before >= 2) before + 1 else 1
  }
}

/** One measured character's place on the screen. */
data class Glyph(val left: Float, val right: Float, val bottom: Float) {
  fun isAt(other: Glyph, tolerance: Float): Boolean =
    kotlin.math.abs(left - other.left) <= tolerance && kotlin.math.abs(right - other.right) <= tolerance &&
      kotlin.math.abs(bottom - other.bottom) <= tolerance

  companion object {
    /**
     * The index in [whole] at which [piece] starts, or null. Null entries are characters without a box,
     * such as the space a line wraps at, and are passed over. No text is compared: a character of a page
     * is told from every other by where it is, give or take [tolerance].
     */
    fun startOf(piece: List<Glyph?>, whole: List<Glyph?>, tolerance: Float): Int? {
      val first = piece.indexOfFirst { it != null }
      if (first < 0) return null
      return (0..whole.size - piece.size).firstOrNull { start ->
        whole[start + first] != null && piece.indices.all { i ->
          val mine = piece[i]
          val theirs = whole[start + i]
          mine == null || theirs == null || mine.isAt(theirs, tolerance)
        }
      }
    }

    /**
     * The index in [whole] at which a piece of [length] characters starts whose box is one glyph's, [box], or
     * null: the glyph is where the box is, and every other character of the piece has no box. `;` and the
     * breaks of a blank line, a line break and `}`, or `}` between breaks. Where the piece could start at
     * more than one place, the glyph is taken for its first character, or as near to that as it fits.
     */
    fun aloneIn(box: Glyph, whole: List<Glyph?>, length: Int, tolerance: Float): Int? {
      val at = whole.indexOfFirst { it?.isAt(box, tolerance) == true }
      if (at < 0) return null
      return (at downTo maxOf(at - length + 1, 0)).firstOrNull { start ->
        start + length <= whole.size && (start until start + length).all { it == at || whole[it] == null }
      }
    }

    /**
     * About how many of [whole] characters come before a piece that starts [gap] px into the node, by the
     * piece's own [average]. For a node that will not measure.
     */
    fun estimatedStart(gap: Int, average: Float, length: Int, whole: Int): Int {
      if (gap <= 0 || average <= 0f) return 0
      return kotlin.math.round(gap / average).toInt().coerceIn(1, maxOf(whole - length, 1))
    }
  }
}
