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

/** One measured character's place on the screen. */
data class Glyph(val left: Float, val right: Float, val bottom: Float) {
  fun isAt(other: Glyph): Boolean =
    kotlin.math.abs(left - other.left) <= TOLERANCE && kotlin.math.abs(right - other.right) <= TOLERANCE &&
      kotlin.math.abs(bottom - other.bottom) <= TOLERANCE

  companion object {
    /** Both rectangles are rounded out to whole page pixels, from boxes of their own. */
    private const val TOLERANCE = 2f

    /**
     * The index in [whole] at which [piece] starts, or null. Null entries are characters without a box,
     * such as the space a line wraps at, and are passed over. No text is compared: a character of a page
     * is told from every other by where it is.
     */
    fun startOf(piece: List<Glyph?>, whole: List<Glyph?>): Int? {
      val first = piece.indexOfFirst { it != null }
      if (first < 0) return null
      return (0..whole.size - piece.size).firstOrNull { start ->
        whole[start + first] != null && piece.indices.all { i ->
          val mine = piece[i]
          val theirs = whole[start + i]
          mine == null || theirs == null || mine.isAt(theirs)
        }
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
