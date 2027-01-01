package dev.mnaoumov.selectionpad

import android.graphics.PointF
import android.graphics.Rect
import android.graphics.RectF
import android.os.Bundle
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo

/** Which end of the selection the pad is currently moving. */
enum class Edge { START, END }

/**
 * Which of the caret's two neighbouring characters a step is about to cross.
 *
 * A caret at offset *k* has a character on each side and they are **different widths**, so "how wide
 * is the character here?" has no answer until the direction of travel is known. Asked the wrong way
 * round it measures the character the step is walking away from: a leftward step from offset 24 of
 * `alpha bravo charlie delta echo` crosses the `t` at index 23 and would be sized by the `a` at 24 —
 * which is most of a character of error in the one place a step cannot afford it.
 *
 * The caret's own x is the same number either way — the left edge of the next character is the right
 * edge of the previous one — so this changes which width comes back, never where the handle is.
 */
enum class Crossing { RIGHTWARD, LEFTWARD }

/**
 * One character of the source node as the platform itself measures it.
 *
 * The point of this over interpolation is [lineBottom]: it is the moving edge's **own line**, not the
 * bottom of a box that may cover four of them. A caret x can be estimated; a row cannot.
 *
 * [characterWidth] is the character on the side named by the [Crossing] that was asked for, which is
 * the one a step of one character has to travel across.
 *
 * [lineHeight] is the measured character's own height, 0 where the numbers come from a box.
 */
data class CharacterGeometry(
  val caretX: Float,
  val lineBottom: Float,
  val characterWidth: Float,
  val lineHeight: Float = 0f,
)

/**
 * A caret in the node next to the selection's, and that node as far as an announcement can name it:
 * its length and its box. An announcement's source is not always the node the tree walk found (a
 * `<p>`'s inline text node is not listed under it), so [holds] compares the two by length and column
 * rather than by identity.
 *
 * Not by row. Measured 2026-10-05 on the rig, one-line `<p>` rows: the walk read row 002's `<p>` at
 * y 479..517, and the announcement from inside it a moment later gave its text node y 525..563, one
 * row lower, for the same 33 characters. Two inline nodes of one row are told apart by their length
 * or their columns, and the defect this exists for was a 3-character node against a 58-character one.
 */
data class NeighbourCaret(
  val geometry: CharacterGeometry,
  val length: Int,
  val bounds: Rect,
  // The text the walk found, and which way it went, for [HandleLocator.holds].
  val leaf: TextLeaf? = null,
  val forward: Boolean = true,
  // Where the outer characters have no box: the first one past them that has, and its rectangle. See [NearEnd].
  val visible: Int? = null,
  val glyph: RectF? = null,
) {
  fun holds(snapshot: SelectionObserver.Snapshot): Boolean =
    snapshot.sourceLength == length &&
      snapshot.bounds?.let { it.left < bounds.right && bounds.left < it.right } == true

  /**
   * Whether [snapshot] is this block's own text node beside the box the walk found: the same length
   * and the same rows, but other columns. A heading's text node reports the heading as its parent,
   * and the walk then has the heading's PADDING box, which an indented heading's text is right of.
   * Measured 2026-10-14 on the rig, Chrome 145, an `<h2>` with `padding-left: 420px`: the walk read
   * `Rect(21, 909 - 576, 991)`, and the landing's text node was `Rect(576, 909 - 720, 991)`.
   */
  fun isTextBesideBox(snapshot: SelectionObserver.Snapshot): Boolean {
    val box = snapshot.bounds ?: return false
    return snapshot.sourceLength == length && !holds(snapshot) &&
      kotlin.math.abs(box.top - bounds.top) <= HandleLocator.LIE_TOLERANCE &&
      kotlin.math.abs(box.bottom - bounds.bottom) <= HandleLocator.LIE_TOLERANCE
  }
}

/**
 * A run of the source node's characters as the platform measures them: each glyph's width, and the
 * run's outer edges, [left] and [right].
 *
 * The distance across the run is [span], NOT the sum of [widths]. Chrome's rectangles overlap their
 * neighbours: on the rig every width came back a whole even number, which is whole page pixels at
 * 2x, so each looks rounded OUT, and a sum over ten glyphs overstated the run by 12 px (162 against
 * the 150 between its carets). The outer edges carry that rounding once each rather than ten times.
 * The debug target's `TextView` walk-backs landed in one drag with either answer.
 */
class CharacterRun(val widths: FloatArray, val left: Float, val right: Float) {
  val span: Float get() = right - left
}

/**
 * A visual row of text, as [HandleLocator.nextRow] found it: its bottom, its outermost characters, and
 * whether those are their node's own first and last.
 */
class TextRow(
  val lineBottom: Float,
  val first: AccessibilityNodeInfo,
  val firstRect: RectF,
  val startsNode: Boolean,
  val last: AccessibilityNodeInfo,
  val lastRect: RectF,
  val endsNode: Boolean,
) {
  /** Whether a character with [rect] is on this row: their bottoms are within half a line. */
  fun holds(rect: RectF): Boolean =
    kotlin.math.abs(rect.bottom - lineBottom) <= minOf(rect.height(), maxOf(firstRect.height(), lastRect.height())) / 2

  /** Whether a node's [box], whose own rows are not known, may hold more of this row: see [boxReachesRow]. */
  fun mayGoOnIn(box: Rect): Boolean =
    boxReachesRow(lineBottom, maxOf(firstRect.height(), lastRect.height()), box.top, box.bottom)

  companion object {
    /**
     * Whether a box from [top] to [bottom] holds the middle of a row [rowHeight] tall that ends at
     * [rowBottom], and more lines besides. The middle, because tight lines overlap by a few pixels. A box
     * no taller than the row is on it or not by its own bottom.
     */
    fun boxReachesRow(rowBottom: Float, rowHeight: Float, top: Int, bottom: Int): Boolean {
      val middle = rowBottom - rowHeight / 2
      return bottom - top > rowHeight * 3 / 2 && top < middle && bottom > middle
    }
  }

  /** This row with one more character of it, which becomes its outermost where it is. */
  fun with(node: AccessibilityNodeInfo, rect: RectF, startsNode: Boolean, endsNode: Boolean): TextRow {
    val leftmost = rect.left < firstRect.left
    val rightmost = rect.right > lastRect.right
    return TextRow(
      // A superscript's box sits above its line, so the lowest bottom is the line's.
      maxOf(lineBottom, rect.bottom),
      if (leftmost) node else first,
      if (leftmost) rect else firstRect,
      if (leftmost) startsNode else this.startsNode,
      if (rightmost) node else last,
      if (rightmost) rect else lastRect,
      if (rightmost) endsNode else this.endsNode,
    )
  }
}

/** What [HandleLocator.nextRow] found. */
sealed interface RowSearch {
  data class Found(val row: TextRow) : RowSearch

  /** No text lies that way on screen. */
  data object None : RowSearch

  /**
   * Text lies that way, but the platform will not say where its rows are yet. [soFar] is the row as far
   * as it did answer, where a later node that is still unmeasured may hold more of it.
   */
  data class Unmeasured(val soFar: TextRow? = null) : RowSearch
}

/**
 * Where on screen the handle being moved is.
 *
 * Five rungs, in the order the pad build measured them to be reliable. Each is used only where it
 * is known to hold, because the failure mode is not a wrong number but a **destroyed selection**:
 * a drag that misses a handle lands on the page and collapses the range.
 *
 * 1. **Interpolate** across the source node's bounds — accurate to about a character where the node
 *    hugs its text, which is Chrome's per-phrase inline nodes. Only valid when the box is one line:
 *    a phrase that wraps reports the union of its line boxes, and interpolating across that put the
 *    handle ~130 px out in x and ~76 px in y. The column comes from rung 2's rectangle whenever it
 *    answers, and from the node's average character only where it does not.
 * 2. **Ask the platform for the character's own rectangle** — the only rung that answers with a ROW
 *    rather than assuming one. It is also the only rung that can be caught lying, which is what
 *    makes it safe to try; Chrome page content is measured to lie. See [characterGeometry].
 * 3. **Descend the tree for a child that hugs one line** — the same row, from the node tree instead
 *    of from the platform's refused answer, for the surfaces that expose a text node finer than the
 *    paragraph. Guarded by a partition check, so a child list that is not a map of the parent's
 *    offsets refuses instead of aiming into the wrong node. See [lineNodeGeometry].
 * 4. **Mirror about the floating toolbar's centre** — the toolbar tracks the selection's centre to
 *    ~6 px, and the handles are symmetric about it, so the moving one is `2·centre − anchor`. Needs
 *    a known anchor, and holds only while both handles are on the same row. Its row is the scan's,
 *    so it is gated on [scanRowIsKnown] too.
 * 5. **Acquire by scanning** outward from that centre — one probe found a word's handle in 454 ms,
 *    but a miss destroys the selection, so this is the last resort, never the first guess. It is
 *    driven from `SelectionDriver`, and gated on [scanRowIsKnown].
 */
class HandleLocator(val density: () -> Float) {

  /**
   * How far below the text's bottom the moving handle's centre sits, in raw screen pixels. Read
   * through [density] on every call, so a display-density change is followed rather than cached.
   */
  val handleDrop: Float get() = HANDLE_DROP_DP * density()

  /** How far outside the caret the moving handle's centre sits, in raw screen pixels. */
  val handleInset: Float get() = HANDLE_INSET_DP * density()

  /** How much of a handle must stay on screen for the clamped aim to land inside it, in raw pixels. */
  val screenEdgeHandleMargin: Float get() = SCREEN_EDGE_HANDLE_DP * density()

  /** The last anchor-handle x we were confident about, for the mirror rung. */
  private var knownAnchorX: Float? = null

  /**
   * One remembered answer from [characterGeometry], so a step that needs both the caret and the
   * character's width pays one IPC rather than two.
   *
   * Keyed on the announcement's timestamp, which is unique per event, so it cannot outlive the
   * geometry it describes: the next announcement is a different key and the memo simply misses.
   */
  private var memoKey: String? = null
  private var memoValue: CharacterGeometry? = null

  /**
   * The same one-remembered-answer trick for [lineNodeGeometry], which `locate` and the driver's
   * step sizing both ask for on the same snapshot. Its walk is several IPCs rather than one, so the
   * memo matters more here than it does above.
   */
  private var lineMemoKey: String? = null
  private var lineMemoValue: CharacterGeometry? = null

  /**
   * Debug-only: refuse every per-character ask, as Chrome did twice running on a heading on the
   * handset, so the rig reproduces that phone case. The service sets it from a marker file that only `run-as` on
   * a debuggable build can write.
   */
  var forceRefuseCharacterRects = false

  /**
   * Whether the selection's other edge, the anchor, is known to be in the snapshot's own node. The
   * driver knows which node a fresh selection was made in, and sets this to ask it.
   */
  var anchorInSource: (SelectionObserver.Snapshot) -> Boolean = { false }

  /** The target app's floating toolbar right now, and the screen's width, for [averageOutrunsToolbar]. */
  var toolbarNow: () -> Rect? = { null }
  var screenWidthNow: () -> Int = { Int.MAX_VALUE }

  /**
   * Whether [locate] has placed a one-line caret by the node's average since the service last cleared
   * this, at a press's start. A grab aimed that way can simply miss, and the silence that follows says
   * nothing about a side gesture zone.
   */
  var aimedByAverage = false

  fun forgetAnchor() {
    knownAnchorX = null
  }

  fun rememberAnchor(x: Float) {
    knownAnchorX = x
  }

  /**
   * The moving edge's character as the platform measures it, or null where it will not say.
   *
   * **Why this is worth an IPC.** A wrapped node's bounds are the union of its line boxes, so every
   * other rung here puts the handle on the LAST line whatever line the edge is actually on — which
   * is the whole of the wrapped-node defect, and why a probe along that row destroys the selection
   * rather than finding anything. A character rectangle carries the row.
   *
   * **It reads rectangles, never characters.** `EXTRA_DATA_TEXT_CHARACTER_LOCATION_KEY` is answered
   * with `RectF`s and asked for with indices, so the project's trust property is untouched — the
   * same standing as `text?.length`, which is a count rather than a look.
   *
   * **And it lies, detectably, which is what makes trying it safe.** On Chrome page content it
   * returns `true` with a correctly-sized array in which every rectangle is just the node's own
   * bounds (docs/agents/character-rects.md records the control: the editable omnibox returns real per-character rects).
   * A rectangle the size of the whole node is therefore discarded and the caller falls through to
   * the rungs that exist today — so the worst case is one wasted round trip on a path that fails
   * outright without it.
   *
   * Asked for exactly ONE character on purpose. The array is as long as the requested span, and
   * Docs announces a single 12,997-character node.
   *
   * [crossing] names which side of the caret the answer's width should describe — see [Crossing].
   * It defaults to the character after the caret, which is what a caller that only wants the caret's
   * x and row gets either way.
   *
   * [at] reads the caret at another offset of the same node instead of the moving edge's, for a step
   * that has to know which ROW its destination is on before it travels there.
   */
  fun characterGeometry(
    snapshot: SelectionObserver.Snapshot,
    edge: Edge,
    crossing: Crossing = Crossing.RIGHTWARD,
    at: Int? = null,
    quiet: Boolean = false,
  ): CharacterGeometry? {
    val source = snapshot.source ?: return null
    val bounds = snapshot.bounds ?: return null
    val length = snapshot.sourceLength
    if (length <= 0) return null

    val offset = (at ?: if (edge == Edge.START) snapshot.low() else snapshot.high()).coerceIn(0, length)
    // The bounds are in the key because a scroll moves every rectangle without announcing anything:
    // a page step re-reads the node after its scroll, and the memo from before it is screen pixels
    // where the text used to be.
    val key = "${snapshot.atMs}|${snapshot.bounds}|$offset|$crossing"
    if (key == memoKey) return memoValue
    memoKey = null
    memoValue = null

    /*
     * An offset's caret sits at the LEFT edge of the character it indexes — offset 3 is "before the
     * fourth character". At `offset == length` there is no such character, so the caret is the RIGHT
     * edge of the last one instead. Getting this wrong is a whole character of error at exactly the
     * end of a node, which is where a growing selection spends its time.
     *
     * A LEFTWARD crossing wants the character BEFORE the caret, which is the same rectangle read
     * from its other side: index `offset - 1`, caret at its right edge. At offset 0 there is no such
     * character, so that case keeps the rightward reading rather than clamping onto index 0 and
     * reporting its right edge as the caret — which would be a whole character out.
     */
    val previous = offset >= length || (crossing == Crossing.LEFTWARD && offset > 0)
    val index = (if (previous) offset - 1 else offset).coerceIn(0, length - 1)
    val caretIsRightEdge = previous

    /*
     * The caret has a character on each side, and either one's rectangle places it: the left edge of
     * the one after, the right edge of the one before. So a refusal of the one asked for is not yet a
     * refusal of the caret, and the other side is asked before giving up.
     *
     * That is not symmetry for its own sake. A whitespace character that a line WRAPS at has no box
     * on any line, and Chrome answers for it with the node's own bounds for as long as it is asked,
     * while the characters either side of it answer honestly. Measured 2026-09-24 on one 259-character
     * seven-line paragraph, loaded and asked again: offsets 12, 53 and 243, each followed by a space
     * inside a line, were answered, and offset 62, followed by the space line 2 wraps at, was refused
     * on every ask, and that is exactly where a word grow parks the end edge. Its width then
     * describes the neighbour rather than the character crossed, which is the right proxy: a wrap's
     * space has no width of its own to cross.
     */
    val other = if (caretIsRightEdge) offset.takeIf { it < length } else (offset - 1).takeIf { it >= 0 }
    var rect = characterRect(source, bounds, index, length)
    var caretFromRight = caretIsRightEdge
    if (rect == null && other != null) {
      rect = characterRect(source, bounds, other, length)
      caretFromRight = !caretIsRightEdge
      if (rect != null) Diag.log("  locate: index $index has no box of its own — the caret was read from $other")
    }
    if (rect == null) {
      if (!quiet) Diag.log("  locate: per-character rects are the node's own bounds here — the platform is not answering")
      return null
    }

    memoKey = key
    memoValue = CharacterGeometry(
      caretX = if (caretFromRight) rect.right else rect.left,
      lineBottom = rect.bottom,
      characterWidth = rect.width(),
      lineHeight = rect.height(),
    )
    return memoValue
  }

  /**
   * Whether [snapshot]'s box is too tall for one line of the character in [geometry], although its shape
   * passes for one ([SelectionObserver.Snapshot.sourceIsOneLine]). Short lines do that: the box is as wide
   * as the longest, and its average character is not far from a real one. Measured 2026-12-31 on the rig,
   * Chrome 145: `let a = { on`, a break and `}` in a `<pre>`, 14 characters in `Rect(40, 851 - 330, 945)`.
   * A generous line height passes too, so this only says that the rows are worth asking for.
   */
  fun boxMayHoldRows(snapshot: SelectionObserver.Snapshot, geometry: CharacterGeometry): Boolean {
    val bounds = snapshot.bounds ?: return false
    return geometry.lineHeight > 0f && bounds.height() >= geometry.lineHeight * MIN_TWO_LINES
  }

  /**
   * How many characters a step from [offset] takes in [snapshot]'s node: one, or more where the caret one on
   * lies between characters without a box ([VisibleStep]). Measured 2026-12-31 on the rig, Chrome 145:
   * `let one`, two line breaks and `b = two` in a plain `<pre>`. The caret after the first break has a break
   * on each side, so `→ char` from 7 found no row to go to and moved nothing, on every press.
   *
   * **The [edge] END does not stop after such a run**, only past the next visible character. Where the last
   * break ends its text node (highlighted code, a `<br>`), Chrome draws the END at the end of that break's
   * highlight, a row above the caret, and announces the same offset as where it draws it at the row's start.
   * Measured the same day on the handset profile, Chrome 155, which announces the whole block and so does not
   * say which it is: the next press missed the handle and scrolled the page. The START is drawn at the text.
   * [byWord] keeps the stop, because a word grow starts from the row's first caret.
   */
  fun charactersToNextCaret(
    snapshot: SelectionObserver.Snapshot,
    offset: Int,
    forward: Boolean,
    edge: Edge,
    byWord: Boolean = false,
  ): Int {
    if (!snapshot.isBlink) return 1
    val source = snapshot.source ?: return 1
    val bounds = snapshot.bounds ?: return 1
    val length = snapshot.sourceLength
    val low = if (forward) offset else maxOf(offset - MAX_BLANKS - 1, 0)
    val high = if (forward) minOf(offset + MAX_BLANKS, length - 1) else offset - 1
    if (low < 0 || high >= length || high <= low) return 1
    val rects = rowRects(source, bounds, low, high, length) ?: return 1
    val boxed = (if (forward) rects else rects.asReversed()).map { it != null }
    return VisibleStep.characters(boxed, forward, skipsRowStart = edge == Edge.END && !byWord)
  }

  /**
   * The END's other place just after [breaks] line breaks: see [endAboveBreak]. [handle] is where it is drawn, and
   * [backX] is the x of the caret one break back on that row. [textEnd] is the caret after the text before the breaks.
   */
  class AboveBreak(val handle: PointF, val backX: Float, val breaks: Int, val textEnd: PointF)

  /**
   * The other place Chrome can have drawn the END's handle: on the row above, at the end of a line break's
   * highlight, or null where the END is not just after characters without a box.
   *
   * Chrome announces one offset for the caret after a break. Where the break is in the same text node as the
   * next character, the handle is at the start of the next row, where [locate] puts it. Where the break ends its
   * text node (`<br>`, highlighted code), it is here. Measured 2026-12-31 on the handset profile, Chrome 155,
   * which announces the whole block: the block's characters, the break included, answer with the same rectangles
   * in both cases, so only a touch can tell. The highlight of a break is as wide as a space, about a quarter of
   * the line's height.
   *
   * After several breaks the row above is a blank one, and the highlight is at its start. Measured 2027-01-01 on the
   * same profile, `First line here<br><br>second one` with the END on 17: a screenshot shows the handle under the
   * blank row, 17 px right of the text's left side. No rectangle says where that row is, so it is taken to be one
   * break's share of the way up, and to be aligned as the rows beside it are ([blankRowX]).
   */
  fun endAboveBreak(snapshot: SelectionObserver.Snapshot, edge: Edge): AboveBreak? {
    if (edge != Edge.END || !snapshot.isBlink) return null
    val source = snapshot.source ?: return null
    val bounds = snapshot.bounds ?: return null
    val at = snapshot.high()
    val from = maxOf(snapshot.low(), at - 1 - MAX_BLANKS)
    if (at - 2 < from || at >= snapshot.sourceLength) return null
    val rects = rowRects(source, bounds, from, at, snapshot.sourceLength) ?: return null
    val first = rects.last() ?: return null
    val before = rects.dropLast(1)
    val last = before.lastOrNull { it != null } ?: return null
    val breaks = before.size - 1 - before.lastIndexOf(last)
    if (breaks < 1 || !onAnotherRow(first, last.bottom, forward = true)) return null
    val textEnd = PointF(last.right, last.bottom)
    val highlight = last.height() * BREAK_WIDTH
    if (breaks == 1) return AboveBreak(PointF(last.right + highlight + handleInset, last.bottom + handleDrop), last.right, breaks, textEnd)
    // A cold piece has no box either.
    val pitch = (if (isSettled(source)) BreakPlace.blankRowPitch(breaks, first.bottom - last.bottom, first.height()) else null) ?: return null
    val x = blankRowX(source, bounds, snapshot.sourceLength, at - breaks - 1, at, first.height()) ?: first.left
    return AboveBreak(PointF(x + highlight + handleInset, first.bottom - pitch + handleDrop), x, breaks, textEnd)
  }

  /**
   * Where the blank row between the characters [last] and [first] of [node] starts ([BreakPlace.blankRowX]), or null
   * where either of the rows beside it is not measured whole.
   */
  private fun blankRowX(node: AccessibilityNodeInfo, bounds: Rect, length: Int, last: Int, first: Int, lineHeight: Float): Float? {
    fun row(rects: List<RectF?>, forward: Boolean): ClosedFloatingPointRange<Float>? {
      val bottom = rects.first()?.bottom ?: return null
      val row = rects.takeWhile { it == null || !onAnotherRow(it, bottom, forward) }
      if (row.size == MAX_SPAN) return null
      return row.filterNotNull().let { glyphs -> glyphs.minOf { it.left }..glyphs.maxOf { it.right } }
    }
    val above = rowRects(node, bounds, maxOf(last - MAX_SPAN + 1, 0), last, length)?.let { row(it.asReversed(), forward = false) }
    val below = rowRects(node, bounds, first, minOf(first + MAX_SPAN, length) - 1, length)?.let { row(it, forward = true) }
    return if (above == null || below == null) null else BreakPlace.blankRowX(above, below, lineHeight)
  }

  /**
   * The END's handle at the near side of the text before [snapshot]'s block, where the END is on the block's first
   * caret: one of the two places Chrome draws it (`SelectionDriver.offTheOuterCaret`). [before] is that text's last
   * caret. After a line break it is the break's highlight further on, and after several it is on the blank row above.
   */
  fun endBeforeItsBlock(snapshot: SelectionObserver.Snapshot, before: NeighbourCaret): PointF? {
    val own = characterGeometry(snapshot, Edge.END, at = 0, quiet = true) ?: return null
    val end = before.geometry
    if (!inTheSameBlock(snapshot, before)) return PointF(end.caretX + handleInset, end.lineBottom + handleDrop)
    val line = own.lineHeight
    val blankRowBetween = own.lineBottom - line - end.lineBottom > line / 2
    return if (blankRowBetween) {
      PointF(own.caretX + line * BREAK_WIDTH + handleInset, own.lineBottom - line + handleDrop)
    } else {
      PointF(end.caretX + line * BREAK_WIDTH + handleInset, end.lineBottom + handleDrop)
    }
  }

  /**
   * Whether only line breaks part [snapshot]'s text from [neighbour]: it is a hidden piece ([TextLeaf]) of an element,
   * and the neighbour is the rest of that element. Two texts with one parent are not enough, because newer
   * Chromes announce from the `<p>` itself, and the parent of two of those is the page.
   */
  fun inTheSameBlock(snapshot: SelectionObserver.Snapshot, neighbour: NeighbourCaret): Boolean {
    val parent = runCatching { snapshot.source?.parent }.getOrNull() ?: return false
    return neighbour.leaf?.node == parent
  }

  /**
   * Whether the END of [snapshot], just after a character without a box, is after a line break and not after
   * the space a line wraps at: the whole row after it would have fitted beside the row before it, by the box of
   * the node or its parent (a `<code>` is only as wide as its text, its `<pre>` as wide as the column). False is no answer, because a break can come at the end of a full row too.
   * A blank row before it is always made by breaks.
   */
  fun isSurelyABreak(snapshot: SelectionObserver.Snapshot): Boolean {
    endAboveBreak(snapshot, Edge.END)?.let { if (it.breaks > 1) return true }
    val source = snapshot.source ?: return false
    val bounds = snapshot.bounds ?: return false
    val at = snapshot.high()
    val length = snapshot.sourceLength
    if (at < 2 || at >= length) return false
    val rects = rowRects(source, bounds, at - 2, minOf(at + MAX_SPAN, length) - 1, length) ?: return false
    val before = rects[0] ?: return false
    val first = rects[2] ?: return false
    val row = rects.drop(2).takeWhile { it == null || !onAnotherRow(it, first.bottom, forward = true) }
    // A row longer than what was read may not have fitted.
    if (row.size == MAX_SPAN) return false
    val parent = Rect().also { box -> source.parent?.getBoundsInScreen(box) }
    return BreakPlace.fitsBeside(row.filterNotNull().maxOf { it.right } - first.left, maxOf(bounds.right, parent.right) - before.right)
  }

  /**
   * Whether the platform could measure the [edge]'s caret in [snapshot]'s node and declines to, right
   * now. False where there is nothing to ask (no node, no box, no length), so a caller waiting on it
   * never waits for an answer that cannot come.
   */
  fun caretRefused(snapshot: SelectionObserver.Snapshot, edge: Edge): Boolean {
    if (snapshot.source == null || snapshot.bounds == null || snapshot.sourceLength <= 0) return false
    return characterGeometry(snapshot, edge, quiet = true) == null || piecesRefused(snapshot, edge)
  }

  /**
   * Whether the [edge] is at an end of a hidden piece ([TextLeaf]) whose place in its node the platform
   * has not measured yet. A step from there needs the text beyond the piece, so it waits as for a caret.
   * So does an edge with nothing but characters without a box beyond it, or with a run of them right beside
   * it ([charactersToNextCaret]), until they are believed ([isSettled]).
   */
  private fun piecesRefused(snapshot: SelectionObserver.Snapshot, edge: Edge): Boolean {
    if (!snapshot.isBlink) return false
    val source = snapshot.source ?: return false
    val offset = if (edge == Edge.START) snapshot.low() else snapshot.high()
    fun refused(forward: Boolean): Boolean {
      val leaf = adjacentTextLeaf(source, forward) ?: return false
      return !leaf.measured || (!isSettled(leaf.node) && adjacentNodeCaret(snapshot, forward)?.visible != null)
    }
    return (offset >= snapshot.sourceLength - 1 && refused(forward = true)) || (offset <= 1 && refused(forward = false)) ||
      (!isSettled(source) && listOf(true, false).any { forward ->
        onlyBlanksBeyond(snapshot, offset, forward) || charactersToNextCaret(snapshot, offset, forward, edge) > 1
      })
  }

  /**
   * Whether the character at [index] has a box of its own. The whitespace a line wraps at has none
   * (see [characterGeometry]), so on a node already answering for its neighbours a refusal here says
   * the line wraps at a SPACE, and the character after it starts a word.
   */
  fun hasOwnBox(snapshot: SelectionObserver.Snapshot, index: Int): Boolean {
    val source = snapshot.source ?: return false
    val bounds = snapshot.bounds ?: return false
    if (index !in 0 until snapshot.sourceLength) return false
    return characterRect(source, bounds, index, snapshot.sourceLength) != null
  }

  /**
   * Whether the last character of [snapshot]'s text has no box where the one before it has: the space its line
   * wraps at, or a line break. The caret after it is then the first one of the row below. False while the node
   * is not measured, and the platform is asked again on the next call.
   */
  fun endsInBlank(snapshot: SelectionObserver.Snapshot): Boolean =
    snapshot.source?.let { endsInBlank(it, snapshot.sourceLength) } == true

  /** The same of the first [until] characters of [node]'s text, or null while they are not measured. */
  private fun endsInBlank(node: AccessibilityNodeInfo, until: Int): Boolean? {
    val length = runCatching { node.text?.length }.getOrNull() ?: return false
    if (until !in 2..length) return false
    val rects = rowRects(node, Rect().also { node.getBoundsInScreen(it) }, until - 2, until - 1, length) ?: return null
    return rects[0] != null && rects[1] == null
  }

  /**
   * Whether the text in [node], whose box is [box], starts a row, and the text before it ends in the space the
   * line wraps at or in a line break. Its first caret is then also the last one of that text, and Chrome can
   * leave the START there without a handle: see `SelectionDriver.drawTheHandle`.
   *
   * True as well while the text before is not measured: the answer raises the finger a little, which costs
   * nothing on a row of any other kind. On a cold Chrome the first press here came before the measurement.
   */
  fun startsRowAfterBlank(node: AccessibilityNodeInfo, box: Rect): Boolean {
    val before = textLeafBefore(node) ?: return false
    return before.box.bottom - box.top < minOf(before.box.height(), box.height()) / 2 && endsInBlank(before.node, before.until) != false
  }

  /** The same of [leaf], which can be a part of its node ([TextLeaf]) with the row's start inside it. */
  fun startsRowAfterBlank(leaf: TextLeaf): Boolean {
    val row = leaf.until - leaf.boxLength
    if (leaf.from == 0 && row <= 0) return startsRowAfterBlank(leaf.node, leaf.box)
    // [nearRow] counts the space the row above wraps at to the row below it.
    return row > leaf.from && endsInBlank(leaf.node, row + 1) != false
  }

  /**
   * The offset at which the row of the caret at [offset] begins in [snapshot]'s node, where that is no more
   * than a long word away and follows the space the line wraps at, or null.
   *
   * For an element that may be made of several texts, and only for one. Chrome 155 announces a paragraph with
   * a `<span>` in it in the paragraph's own frame, and so does not say whether a row begins with a text of its
   * own, whose first caret can leave the START without a handle. A text node is one text, and has the handle.
   */
  fun rowStartAfterBlank(snapshot: SelectionObserver.Snapshot, offset: Int): Int? {
    val source = snapshot.source ?: return null
    val bounds = snapshot.bounds ?: return null
    val length = snapshot.sourceLength
    if (!snapshot.isBlink || offset !in 1 until length || isOneText(source)) return null
    val low = maxOf(offset - MAX_TO_ROW_START, 0)
    val rects = rowRects(source, bounds, low, offset, length) ?: return null
    val height = rects.last()?.height() ?: rects[rects.size - 2]?.height() ?: return null
    return RowStart.afterBlank(rects.map(::glyph), height)?.let { low + it }
  }

  /** Whether Chrome says [node] is a text node, not an element that can hold several. */
  fun isOneText(node: AccessibilityNodeInfo): Boolean =
    runCatching { node.extras?.getCharSequence(SelectionObserver.CHROME_ROLE_KEY)?.toString() }.getOrNull() in TEXT_ROLES

  /**
   * Whether [snapshot]'s node has text past [offset] ([forward]) or before it, and none of it has a box:
   * line breaks, or the space a line wraps at. The character on the other side of [offset] has to have
   * one, and the outer one is asked again after it answers, as in [adjacentNodeCaret]. A node that hides
   * its pieces can still pass while one is cold, so a press waits for it first ([caretRefused]).
   */
  fun onlyBlanksBeyond(snapshot: SelectionObserver.Snapshot, offset: Int, forward: Boolean): Boolean {
    val length = snapshot.sourceLength
    val source = snapshot.source ?: return false
    val bounds = snapshot.bounds ?: return false
    val beyond = if (forward) offset until length else 0 until offset
    if (beyond.isEmpty() || beyond.count() >= length || beyond.count() > MAX_BLANKS) return false
    val outer = if (forward) length - 1 else 0
    if (hasOwnBox(snapshot, outer)) return false
    if (beyond.count() == 1) return hasOwnBox(snapshot, if (forward) offset - 1 else offset) && !hasOwnBox(snapshot, outer)
    val rects = rowRects(source, bounds, beyond.first, beyond.last, length)
      ?: ofGlyphAndBreaks(source, bounds, beyond.first, beyond.last, length)
    return rects?.all { it == null } == true
  }

  /**
   * A caret in the text node after [snapshot]'s source ([forward]) or before it: ONE character into
   * it when [oneIn], else its outer caret on the near side. Null where the tree has no such node on
   * screen or its geometry cannot be read.
   *
   * For a step from the very end of a node, whose next character is in another block: a reach along
   * the row has nothing to enter there. Measured 2026-10-01 on the rig, one-line `<p>` rows, END at
   * the end of `delta` (`28..33`): `word →` grew sideways eight times and `char →` pushed six times,
   * all silent, on Chrome 143 and on Chromium r1709360 alike.
   *
   * A grow goes one character in, not onto the node's first caret, because Chrome announces that
   * caret as an empty range. A hand drag of the END handle onto the next row's caret 0 was announced
   * `0..0` in that row's frame, which the pad reads as no selection at all; the same drag onto
   * caret 1 was announced `0..1`, exactly. The START edge is the mirror: the previous node's last
   * character, announced `0..len-1` and read through the START frame as `len-1..len`. A shrink back
   * out of the block wants the outer caret instead (`oneIn = false`): the END of the previous block.
   *
   * Read by geometry and length only: the node is found by walking siblings and parents, and its
   * character is asked for as a rectangle. Where Chrome has not yet laid the node's text out the
   * first ask returns its bounds ([characterGeometry]'s note), so it is asked twice, and a ONE-line
   * node that still declines is placed by its average character instead, as [locate] does. The node
   * the walk finds is the `<p>` itself, whose box is the block's and wider than its text, so that
   * average is coarse: good for the row, and the caller re-aims along the row once it is there.
   * Where a block's first row holds several inline nodes the walk finds the first of them, and the
   * answer carries that node's length and box so the caller can tell whether a landing is in it.
   *
   * A node whose near character is the space a line wraps at has no box for it, so the caret is read
   * from the character inside it. For the outer caret that is one in, past the space, because an END
   * on the caret after a wrap space has no handle drawn (see [SelectionDriver]'s block step), and the
   * answer names that character ([NeighbourCaret.visible]).
   *
   * A line break has no box either, and a code block ends in one, or in several. Where the breaks are
   * text nodes of their own, an edge left beside one is announced from a node with no width, and nothing
   * can be aimed at from there. Measured 2026-12-31 on the rig, Chrome 145: `→ char` off the end of a
   * line of highlighted code left the END on `0..1` of the break, `Rect(304, 911 - 304, 959)`, and every
   * press after it was refused. So [oneIn] is one VISIBLE character in ([NearEnd]).
   */
  fun adjacentNodeCaret(
    snapshot: SelectionObserver.Snapshot,
    forward: Boolean,
    oneIn: Boolean = true,
  ): NeighbourCaret? {
    val source = snapshot.source ?: return null
    val key = "${snapshot.atMs}|${snapshot.bounds}|${snapshot.sourceLength}|$forward|$oneIn"
    // Only an answer is memoised, never a refusal, for the reason under "do not cache the no" in docs/agents/character-rects.md.
    if (key == adjacentMemoKey) return adjacentMemoValue

    val leaf = adjacentTextLeaf(source, forward) ?: return null.also {
      Diag.log("  adjacent: no text node ${if (forward) "after" else "before"} this one on screen")
    }
    val node = leaf.node
    val length = node.text?.length ?: return null
    val whole = Rect().also { node.getBoundsInScreen(it) }
    val bounds = leaf.box
    val index = if (forward) leaf.from else leaf.until - 1
    fun ask(at: Int) = if (leaf.measured) characterRect(node, whole, at, length) else null
    val asked = ask(index) ?: ask(index)
    // The outer character refused while the one inside it answers: the line wraps at that outer
    // character, a space with no box, and the caret one in is read from the inner one's near edge.
    // The outer one is asked once more after the inner answers, because a cold node can start
    // answering between two asks, and only a refusal from a node that answers is a wrap space.
    val side = if (forward) 1 else -1
    var visible = index + side
    var inside = if (asked == null && leaf.until - leaf.from >= 2) ask(visible) else null
    if (asked == null && inside == null && leaf.measured && leaf.until - leaf.from >= 3) {
      val near = nearRects(node, whole, leaf.from, leaf.until, length, forward)
      val first = near?.indexOfFirst { it != null } ?: -1
      if (first >= 0) {
        inside = near?.get(first)
        visible = index + side * first
      }
    }
    val rect = asked ?: inside?.let { ask(index) }
    val inner = inside.takeIf { rect == null }
    val seam = if (rect == null && inner == null) seamCaret(snapshot, bounds, forward, oneIn) else null
    val geometry = when {
      rect != null -> CharacterGeometry(
        caretX = if (forward == oneIn) rect.right else rect.left,
        lineBottom = rect.bottom,
        characterWidth = rect.width(),
      )
      inner != null -> CharacterGeometry(
        caretX = if (forward == oneIn) inner.right else inner.left,
        lineBottom = inner.bottom,
        characterWidth = inner.width(),
      )
      seam != null -> seam
      SelectionObserver.boxIsOneLine(bounds, leaf.boxLength) -> {
        val average = bounds.width().toFloat() / leaf.boxLength
        CharacterGeometry(
          caretX = (if (forward) bounds.left else bounds.right) + (if (oneIn) average else 0f) * (if (forward) 1 else -1),
          lineBottom = bounds.bottom.toFloat(),
          characterWidth = average,
        )
      }
      else -> null
    }
    val how = when {
      rect != null -> ""
      inner != null -> ", read from its character $visible, past ${kotlin.math.abs(visible - index)} without a box (a wrap space or a line break)"
      seam != null -> ", at the seam: it wraps on from this node's row"
      else -> ", by its average"
    }
    Diag.log(
      "  adjacent: the ${if (forward) "next" else "previous"} node (${leaf.boxLength} chars at $bounds${partOf(leaf, length)}) " +
        (geometry?.let { "puts the caret at (${it.caretX}, ${it.lineBottom})$how" } ?: "is wrapped and will not measure")
    )
    val neighbour = geometry?.let {
      NeighbourCaret(
        it,
        leaf.boxLength,
        bounds,
        leaf = leaf,
        forward = forward,
        visible = visible.takeIf { inner != null },
        glyph = inner,
      )
    }
    // Nor a guess from the box, nor characters passed over before the node had time to be measured ([isSettled]).
    if (neighbour != null && (rect != null || (inner != null && isSettled(node)))) {
      adjacentMemoKey = key
      adjacentMemoValue = neighbour
    }
    return neighbour
  }

  private fun partOf(leaf: TextLeaf, length: Int): String =
    if (leaf.from == 0 && leaf.until == length) "" else ", ${leaf.from}..${leaf.until} of its parent's $length${if (leaf.measured) "" else ", by its box"}"

  /**
   * Whether [landed] was announced from [neighbour]'s text, next to where the walk started: the
   * neighbour's node itself ([NeighbourCaret.holds]), or, where that node hides its pieces
   * ([TextLeaf]), the piece at the near end of it. Any other piece is further on, whatever its shape.
   * Where the near end has no box, the piece is the one with the first character that has ([NearEnd]).
   *
   * Measured 2026-12-31 on the rig, Chrome 145: `→ char` from the `.` before a hidden `[4]` landed on
   * `0..1` of `[`, which is the step. It is 1 character and the neighbour is 3, so it read as another
   * node, and the correction, whose pointer had nowhere to go, ended the press `HandleLost`. The same
   * day, `← char` back into a `<pre>` of 23 that ends in a break landed on `0..2` of its `go`, 20..22,
   * which is right, and ended the same way because the piece did not reach 23.
   */
  fun holds(neighbour: NeighbourCaret, landed: SelectionObserver.Snapshot): Boolean {
    val leaf = neighbour.leaf
    val source = landed.source
    // A `<p>`'s own single text node is not listed either, and it is the whole of the neighbour.
    val onlyPiece = leaf != null && leaf.from == 0 && leaf.until == leaf.boxLength && landed.sourceLength == leaf.until
    if (leaf == null || source == null || onlyPiece || !hides(leaf.node, source)) return neighbour.holds(landed)
    return when (val at = pieceOffset(leaf.node, source)) {
      is PieceOffset.At -> when {
        neighbour.visible != null -> NearEnd.isIn(neighbour.visible, at.offset, landed.sourceLength)
        neighbour.forward -> at.offset == leaf.from
        else -> at.offset + landed.sourceLength == leaf.until
      }
      PieceOffset.NotThere -> false
      PieceOffset.Unmeasured -> {
        val box = landed.bounds ?: return false
        if (neighbour.glyph != null) return RectF(box).contains(neighbour.glyph.centerX(), neighbour.glyph.centerY())
        val slack = leaf.box.width().toFloat() / leaf.boxLength.coerceAtLeast(1) / 2
        val gap = if (neighbour.forward) box.left - leaf.box.left else box.right - leaf.box.right
        kotlin.math.abs(gap) <= slack && box.top < leaf.box.bottom && leaf.box.top < box.bottom
      }
    }
  }

  /**
   * Where a step into [neighbour] ends, in the frame of [landed], which [holds] accepted, or null where
   * the neighbour's outer character has a box and the two frames simply meet. See [NearEnd.target].
   */
  fun targetIn(neighbour: NeighbourCaret, landed: SelectionObserver.Snapshot, growing: Boolean): Int? {
    val visible = neighbour.visible ?: return null
    val node = neighbour.leaf?.node ?: return null
    val source = landed.source ?: return null
    val whole = runCatching { node.text?.length }.getOrNull() ?: return null
    val at = if (source == node || landed.sourceLength == whole) 0 else placeIn(node, source) ?: return null
    if (!NearEnd.isIn(visible, at, landed.sourceLength)) return null
    return NearEnd.target(visible, at, landed.sourceLength, neighbour.forward, growing)
  }

  /**
   * What to add to an offset of [b]'s to count it in [a]'s frame, where one of the two is a hidden piece
   * of the other ([TextLeaf]). Null for any other two nodes, and where the piece's place is not known.
   */
  fun shiftBetween(a: SelectionObserver.Snapshot, b: SelectionObserver.Snapshot): Int? {
    val first = a.source ?: return null
    val second = b.source ?: return null
    if (first == second) return null
    return placeIn(first, second) ?: placeIn(second, first)?.let { -it }
  }

  /** Where hidden [piece] starts in [node], or null where it is not one of its pieces or its place is not known. */
  fun placeIn(node: AccessibilityNodeInfo, piece: AccessibilityNodeInfo): Int? =
    if (hides(node, piece)) (pieceOffset(node, piece) as? PieceOffset.At)?.offset else null

  /** Whether [piece] is inside [node] without [node] listing it: see [TextLeaf]. */
  private fun hides(node: AccessibilityNodeInfo, piece: AccessibilityNodeInfo): Boolean {
    if (runCatching { node.childCount }.getOrDefault(0) > 0) return false
    var above = piece
    repeat(MAX_ADJACENT_LEVELS) {
      above = runCatching { above.parent }.getOrNull() ?: return false
      if (above == node) return true
    }
    return false
  }

  /**
   * The caret of a neighbour that WRAPS on from the source's row, or null where it does not: the
   * next node's first caret ([forward]) is where the source ends, and the previous node's last caret
   * is where it starts. Read from the source's one-line box, whose row is known, and sized by the
   * source's own average.
   *
   * The neighbour's box cannot say this itself. Measured 2026-10-13 on the rig, Chromium r1709360, a
   * served `…environment</span>.<sup>[4]</sup> More text after.`: ` More text after.` starts on
   * `[4]`'s row, after it, and wraps, so its box is `(32, 997 - 678, 1093)`, both lines across the
   * whole width. Its 17 characters average 38 px over a 96 px box, which passes the one-line shape
   * test, so its first caret was placed by that average at x 70 on its SECOND line. `→ char` from
   * `[4]`'s end took that for another row, grabbed into the next paragraph and grew to `0..27` of it.
   *
   * A neighbour wraps on from the row when its box is taller than the source's by half again, its
   * near line is on the source's row (tops forward, bottoms backward, within half the source's
   * height, as [SelectionDriver]'s row tests take it), and it reaches back past the seam, which no
   * node that stays on the row does.
   */
  private fun seamCaret(snapshot: SelectionObserver.Snapshot, neighbour: Rect, forward: Boolean, oneIn: Boolean): CharacterGeometry? {
    val box = snapshot.bounds?.takeIf { snapshot.sourceIsOneLine() } ?: return null
    if (!wrapsOnFrom(box, neighbour, forward)) return null
    val average = box.width().toFloat() / snapshot.sourceLength
    val seam = if (forward) box.right.toFloat() else box.left.toFloat()
    return CharacterGeometry(
      caretX = seam + (if (oneIn) average else 0f) * (if (forward) 1 else -1),
      lineBottom = box.bottom.toFloat(),
      characterWidth = average,
    )
  }

  /** Whether [neighbour], after the one-line [box] ([forward]) or before it, wraps on from its row: see [seamCaret]. */
  private fun wrapsOnFrom(box: Rect, neighbour: Rect, forward: Boolean): Boolean {
    if (neighbour.height() <= box.height() * 3 / 2) return false
    val half = box.height() / 2f
    return if (forward) {
      kotlin.math.abs(neighbour.top - box.top) < half && neighbour.left < box.right
    } else {
      kotlin.math.abs(neighbour.bottom - box.bottom) < half && neighbour.right > box.left
    }
  }

  /**
   * The one-line box of the text node before [snapshot]'s source when the source wraps on from its
   * row, or null. An unmeasured caret near the source's start is then on THAT row, after that box.
   *
   * The mirror of [seamCaret], for the edge already inside such a node. Measured 2026-10-13 on the
   * rig, Chromium r1709360 with the refusal marker: the END on `0..1` of ` More text after.`, whose
   * box `(32, 997 - 678, 1093)` passes the one-line test, was placed by its 38 px average at x 88 and
   * at the box's bottom, y 1121, on the second line. The handle was drawn on the first, just after
   * `<sup>[4]</sup>` at `(460, 989 - 500, 1029)`; the grab announced nothing and the press ended
   * `HandleLost`.
   */
  private fun rowContinuedFrom(snapshot: SelectionObserver.Snapshot): Pair<Rect, Int>? {
    if (!snapshot.isBlink) return null
    val bounds = snapshot.bounds ?: return null
    val before = snapshot.source?.let(::textLeafBefore) ?: return null
    val length = before.boxLength
    val box = before.box
    if (!SelectionObserver.boxIsOneLine(box, length) || !wrapsOnFrom(box, bounds, forward = true)) return null
    return box to length
  }

  /**
   * The average character of the row [snapshot]'s source wraps on from ([rowContinuedFrom]), or null.
   * The source's own average is not divided by its wrap and was 38 px against glyphs of about 12, so a
   * `char ←` from `0..1` of ` More text after.` sized by it reached past `[4]` onto the `.` before it.
   */
  fun seamAverage(snapshot: SelectionObserver.Snapshot): Float? =
    rowContinuedFrom(snapshot)?.let { (box, length) -> box.width().toFloat() / length }

  /** The first text leaf after [source] in tree order, as [adjacentNodeCaret] walks it. */
  fun textLeafAfter(source: AccessibilityNodeInfo): TextLeaf? = adjacentTextLeaf(source, forward = true)

  /** The last text leaf before [source] in tree order, as [adjacentNodeCaret] walks it. */
  fun textLeafBefore(source: AccessibilityNodeInfo): TextLeaf? = adjacentTextLeaf(source, forward = false)

  private var adjacentMemoKey: String? = null
  private var adjacentMemoValue: NeighbourCaret? = null

  /**
   * The first text leaf after [source] in tree order ([forward]), or the last one before it: the
   * next sibling's first leaf, else the parent's next sibling's, and so on up. Visible nodes with
   * text only, since a node off screen has no handle to drag onto it, and never an image or a control,
   * whatever text Chrome gives it ([NOT_PAGE_TEXT_CLASSES]), nor a node whose text the screen's
   * edge or its parent's box cuts off ([runsOffScreen], [clippedByParent]).
   *
   * From a hidden piece of a node it is the rest of that node first: see [TextLeaf].
   */
  private fun adjacentTextLeaf(source: AccessibilityNodeInfo, forward: Boolean): TextLeaf? {
    var node = source
    repeat(MAX_ADJACENT_LEVELS) {
      val parent = runCatching { node.parent }.getOrNull() ?: return null
      val count = runCatching { parent.childCount }.getOrDefault(0).coerceAtMost(MAX_ADJACENT_SIBLINGS)
      /*
       * Chrome's parent does not always list the node: a `<p>`'s inline text node reports the `<p>`
       * as its parent while the `<p>` reports no children at all (measured 2026-10-01, childCount 0).
       * The node then stands for the parent's own text, so the search goes on from the parent, once
       * the parent has no more text on that side ([restOf]).
       */
      if (count == 0) restOf(parent, node, forward)?.let { return it }
      val index = (0 until count).firstOrNull { runCatching { parent.getChild(it) }.getOrNull() == node }
      val siblings = when {
        index == null -> IntRange.EMPTY
        forward -> index + 1 until count
        else -> index - 1 downTo 0
      }
      for (i in siblings) {
        val sibling = runCatching { parent.getChild(i) }.getOrNull() ?: continue
        textLeaf(sibling, forward, MAX_ADJACENT_LEVELS)?.let { return wholeLeaf(it) }
      }
      node = parent
    }
    return null
  }

  private fun wholeLeaf(node: AccessibilityNodeInfo): TextLeaf {
    val length = runCatching { node.text?.length }.getOrNull() ?: 0
    return TextLeaf(node, 0, length, Rect().also { node.getBoundsInScreen(it) }, length)
  }

  /**
   * The text of [parent] after its hidden [piece] ([forward]) or before it, or null where there is none.
   * Where the platform measures neither, the range is worked out from the boxes, on one line only.
   */
  private fun restOf(parent: AccessibilityNodeInfo, piece: AccessibilityNodeInfo, forward: Boolean): TextLeaf? {
    val length = runCatching { piece.text?.length }.getOrNull() ?: return null
    val whole = runCatching { parent.text?.length }.getOrNull() ?: return null
    if (length !in 1 until whole) return null
    val parentBox = Rect().also { parent.getBoundsInScreen(it) }
    val box = Rect().also { piece.getBoundsInScreen(it) }
    val at = when (val found = pieceOffset(parent, piece)) {
      is PieceOffset.At -> found.offset
      PieceOffset.NotThere -> return null
      PieceOffset.Unmeasured -> null
    }
    val average = box.width().toFloat() / length
    val start = at ?: Glyph.estimatedStart(box.left - parentBox.left, average, length, whole)
    // An estimate cannot say that the piece is the last one. Measured 2026-12-31 on the rig: the long-press's own
    // read came while `text` was cold, put it at 6 of 10 where it is at 5, found no full stop after it, and the
    // press kept the next paragraph for its neighbour.
    var cold = at == null && !isSettled(parent)
    val from = if (!forward) 0 else if (cold) minOf(start + length, whole - 1) else start + length
    val until = if (forward) whole else start
    if (from >= until) return null
    if (at != null) {
      val rects = nearRects(parent, parentBox, from, until, whole, forward)
      // Measured, with nothing to see in it: a line break at the end of a `<pre>`, say. A piece that is still
      // cold answers the same way, so it is believed only from a node that has had time ([isSettled]).
      if (rects != null && rects.all { it == null } && rects.size == until - from) {
        if (isSettled(parent)) return null
        cold = true
      }
      rects?.let(::nearRow)?.let { (row, count) -> return TextLeaf(parent, from, until, row, count) }
    }
    // A piece that reaches its parent's edge has nothing beyond it, whatever the lengths say. A link with a
    // label is longer than its text: `<a aria-label="a label of its own">note</a>` is 18 characters in the
    // box of 4, and Chrome measures only those 4. Not asked of a cold rest, which can be a full stop narrower
    // than the slack.
    if (!cold && reachesEdge(box, parentBox, forward, average / 2)) return null
    if (!SelectionObserver.boxIsOneLine(box, length)) return TextLeaf(parent, from, until, parentBox, whole, measured = false)
    val width = kotlin.math.round(average * (until - from)).toInt()
    val beside = if (forward) Rect(box.right, box.top, box.right + width, box.bottom) else Rect(box.left - width, box.top, box.left, box.bottom)
    return TextLeaf(parent, from, until, beside, until - from, measured = false)
  }

  /** Whether nothing of [parentBox] is past [box] on its side ([forward]) by more than [slack], nor on a further line. */
  private fun reachesEdge(box: Rect, parentBox: Rect, forward: Boolean, slack: Float): Boolean =
    if (forward) {
      parentBox.right - box.right <= slack && parentBox.bottom - box.bottom < box.height() / 2
    } else {
      box.left - parentBox.left <= slack && box.top - parentBox.top < box.height() / 2
    }

  /** [node]'s characters [from] until [until], the near ones first and no more than a row can hold, or null where it is not measured. */
  private fun nearRects(node: AccessibilityNodeInfo, bounds: Rect, from: Int, until: Int, length: Int, forward: Boolean): List<RectF?>? {
    val low = if (forward) from else maxOf(from, until - MAX_ROW_CHARACTERS)
    val high = if (forward) minOf(until, from + MAX_ROW_CHARACTERS) else until
    return rowRects(node, bounds, low, high - 1, length)?.let { if (forward) it else it.asReversed() }
  }

  /** The box of the first row of [rects], and how many of them it holds. */
  private fun nearRow(rects: List<RectF?>): Pair<Rect, Int>? {
    val first = rects.firstNotNullOfOrNull { it } ?: return null
    val row = RectF(first)
    var count = 0
    for (rect in rects) {
      if (rect != null) {
        if (kotlin.math.abs(rect.bottom - first.bottom) > minOf(rect.height(), first.height()) / 2) break
        row.union(rect)
      }
      count++
    }
    return Rect().also { row.roundOut(it) } to count
  }

  /**
   * Where [piece]'s text starts in [parent]'s, which does not list it, by the places of their characters
   * on the screen: the platform answers for the parent's characters as it does for the piece's.
   */
  private fun pieceOffset(parent: AccessibilityNodeInfo, piece: AccessibilityNodeInfo): PieceOffset {
    val length = runCatching { piece.text?.length }.getOrNull() ?: return PieceOffset.Unmeasured
    val whole = runCatching { parent.text?.length }.getOrNull() ?: return PieceOffset.Unmeasured
    if (length !in 1..whole || whole > MAX_PIECED_TEXT) return PieceOffset.NotThere
    val key = "${piece.hashCode()}|${parent.hashCode()}|$length|$whole"
    pieceOffsets[key]?.let { return PieceOffset.At(it) }
    val box = Rect().also { piece.getBoundsInScreen(it) }
    val parentBox = Rect().also { parent.getBoundsInScreen(it) }
    val mine = rowRects(piece, box, 0, minOf(length, PIECE_SAMPLE) - 1, length)
    // A glyph and breaks fill one glyph's box, which reads as unmeasured: see [ofGlyphAndBreaks].
    if (mine == null && (!mayBeGlyphAndBreaks(box, length) || forceRefuseCharacterRects)) return PieceOffset.Unmeasured
    val theirs = ArrayList<Glyph?>(whole)
    for (low in 0 until whole step MAX_ROW_CHARACTERS) {
      val rects = rowRects(parent, parentBox, low, minOf(low + MAX_ROW_CHARACTERS, whole) - 1, whole) ?: return PieceOffset.Unmeasured
      rects.mapTo(theirs, ::glyph)
    }
    val tolerance = PAGE_PIXEL_DP * density() + LIE_TOLERANCE
    val start = if (mine == null) {
      Glyph.aloneIn(Glyph(box.left.toFloat(), box.right.toFloat(), box.bottom.toFloat()), theirs, length, tolerance) ?: return PieceOffset.Unmeasured
    } else {
      Glyph.startOf(mine.map(::glyph), theirs, tolerance)?.takeIf { it + length <= whole }
    }
    Diag.log("  piece: $length chars at $box are ${start?.let { "$it..${it + length}" } ?: "not"} in their parent's $whole")
    if (start == null) return PieceOffset.NotThere
    if (pieceOffsets.size >= MAX_PIECES_KEPT) pieceOffsets.clear()
    pieceOffsets[key] = start
    return PieceOffset.At(start)
  }

  private fun glyph(rect: RectF?): Glyph? = rect?.let { Glyph(it.left, it.right, it.bottom) }

  /** The offsets [pieceOffset] found, which a scroll does not change. Never a refusal. */
  private val pieceOffsets = HashMap<String, Int>()

  private fun textLeaf(node: AccessibilityNodeInfo, forward: Boolean, depth: Int): AccessibilityNodeInfo? {
    if (!runCatching { node.isVisibleToUser }.getOrDefault(false)) return null
    // Not its children either: a `<button>`'s label can be a text node of its own inside it.
    if (runCatching { node.className?.toString() }.getOrNull() in NOT_PAGE_TEXT_CLASSES) return null
    val count =runCatching { node.childCount }.getOrDefault(0).coerceAtMost(MAX_ADJACENT_SIBLINGS)
    if (count > 0 && depth > 0) {
      val order = if (forward) 0 until count else count - 1 downTo 0
      for (i in order) {
        val child = runCatching { node.getChild(i) }.getOrNull() ?: continue
        textLeaf(child, forward, depth - 1)?.let { return it }
      }
    }
    val length = runCatching { node.text?.length }.getOrNull() ?: 0
    val bounds = Rect().also { node.getBoundsInScreen(it) }
    if (length <= 0 || bounds.isEmpty) return null
    return node.takeUnless { runsOffScreen(node, bounds, length) }
  }

  /**
   * Whether the screen's edge cuts [node]'s text off: its first character is beyond the left edge or
   * its last beyond the right. Such text is not text a step can be going into, from either side, so
   * the walk passes over it.
   *
   * Measured 2026-10-14 on the handset, Wikipedia's `Text_editor`: `← char` from the hatnote's first
   * caret found a 12-character node at `Rect(1176, 445 - 1272, 515)`, the right end of the page-tools
   * icon row, most likely the download button's hidden label. It "will not measure", so no block step
   * was taken, and the press reached sideways into the left side zone and ended `Moved(0, 0)`. The rig
   * reproduces it with a served `<a style="width:40px; overflow:hidden; margin-right:-30px">Download
   * PDF</a>` past the right edge, whose box Chrome clips to `(642, 831 - 720, 877)`. Its rectangles
   * run `642..668`, `668..691`, `689..720`, `718..720`, then eight of zero width at x 720: the screen
   * edge, not the glyphs. Chrome's `unclipped*` extras do not say this, because they are not in the
   * box's coordinates (`unclippedLeft=847`, `unclippedWidth=27`). A cold node answers the first ask
   * with its whole box, which is not empty, so it is asked twice. A node the screen does not clip is
   * never asked.
   *
   * Both ends are checked whichever way the walk goes, because the step back is the mirror. With only
   * the near end checked, `→ char` from the heading's last caret, back toward the hatnote, found the
   * label's FIRST character on screen (`642..668`) and shrank into it, `Moved(10, 0)` in the label.
   */
  private fun runsOffScreen(node: AccessibilityNodeInfo, bounds: Rect, length: Int): Boolean {
    val width = screenWidthNow()
    val sides = listOfNotNull(true.takeIf { bounds.left <= 0 }, false.takeIf { bounds.right >= width })
    for (left in sides) {
      val index = if (left) 0 else length - 1
      repeat(2) {
        val rect = rawCharacterRect(node, index) ?: return@repeat
        if (rect.width() > LIE_TOLERANCE) return@repeat
        val atEdge = if (left) rect.right <= LIE_TOLERANCE else rect.left >= width - LIE_TOLERANCE
        if (atEdge) {
          Diag.log("  adjacent: passing over a node ($length chars at $bounds) whose ${if (left) "first" else "last"} character is beyond the screen's edge")
          return true
        }
      }
    }
    return clippedByParent(node, bounds, length)
  }

  /**
   * Whether [node]'s parent cuts its text off: the text's box runs past the parent's on a side, and the
   * character at that end lies wholly outside the parent's box. An `overflow: hidden` element clips
   * its text to its own box, and Chrome reports the text where it is laid out, not where it is drawn.
   *
   * Measured 2026-10-14 on the handset (Chrome 154), the served label of [runsOffScreen]. Before any
   * selection reaches it, the text's box is the link's, `(1135, 1314 - 1272, 1398)`, and the screen's
   * edge test passes over it. A selection that passes over the label makes Chrome scroll the link's
   * overflow to its end: the text's box is then `(822, 1314 - 1272, 1398)`, its rectangles run
   * `822..872` to `1233..1272`, all of real width, and the link's box is still `(1135, 1314 - 1272,
   * 1432)`. So the screen's edge cut nothing, the walk took the label, and `→ char` from the heading's
   * last caret slid onto the label's `0..12`; the screenshot showed the selection starting at `PDF`.
   * Every press after it ended `HandleLost`. A cold node answers the first ask with its whole box, so
   * it is asked twice. A node that sits inside its parent's box is never asked, which is every node
   * measured so far but this one.
   */
  private fun clippedByParent(node: AccessibilityNodeInfo, bounds: Rect, length: Int): Boolean {
    val parent = runCatching { node.parent }.getOrNull() ?: return false
    val box = Rect().also { parent.getBoundsInScreen(it) }
    if (box.isEmpty) return false
    val sides = listOfNotNull(
      true.takeIf { bounds.left < box.left - LIE_TOLERANCE },
      false.takeIf { bounds.right > box.right + LIE_TOLERANCE },
    )
    for (left in sides) {
      val index = if (left) 0 else length - 1
      repeat(2) {
        val rect = rawCharacterRect(node, index) ?: return@repeat
        val outside = if (left) rect.right <= box.left + LIE_TOLERANCE else rect.left >= box.right - LIE_TOLERANCE
        if (outside) {
          Diag.log("  adjacent: passing over a node ($length chars at $bounds) whose ${if (left) "first" else "last"} character is outside its parent's box $box")
          return true
        }
      }
    }
    return false
  }

  /**
   * The next visual row after the one whose bottom is [rowBottom] ([forward]), or the one before it,
   * looked for from [offset] in [snapshot]'s node and then through the text leaves in tree order.
   *
   * A row is found by its characters' rectangles, so it may be the next line of the same wrapped node,
   * or another block's first. A character counts as on another row when its bottom is more than half
   * its own height away, as the block step's row tests take it, because a superscript's box sits above
   * its line. A leaf the platform will not measure is taken by its box when that is one line.
   *
   * A found row that an unmeasured leaf may go on in is [RowSearch.Unmeasured] with the row so far, so
   * the caller waits for that leaf. Measured 2026-12-30 on the OnePlus 15, a cold Wikipedia page: a row
   * that starts with the link `systems` was taken to end there, at x 266, because the wrapped leaf after
   * the link had not been measured yet, and the step lost its column of 703.
   */
  fun nextRow(snapshot: SelectionObserver.Snapshot, offset: Int, rowBottom: Float, forward: Boolean): RowSearch {
    var node = snapshot.source ?: return RowSearch.None
    var bounds = snapshot.bounds ?: return RowSearch.None
    var length = snapshot.sourceLength
    var range = if (forward) offset until length else offset - 1 downTo 0
    var row: TextRow? = null
    repeat(MAX_ROW_LEAVES) { hop ->
      if (hop > 0) {
        // A TextView's selection cannot leave its view, so its rows are the view's own.
        if (!snapshot.isBlink) return row?.let(RowSearch::Found) ?: RowSearch.None
        val leaf = adjacentTextLeaf(node, forward) ?: return row?.let(RowSearch::Found) ?: RowSearch.None
        node = leaf.node
        length = runCatching { node.text?.length }.getOrNull() ?: 0
        bounds = Rect().also { node.getBoundsInScreen(it) }
        range = if (forward) leaf.from until leaf.until else leaf.until - 1 downTo leaf.from
      }
      if (range.isEmpty()) return@repeat
      val near = range.first
      val far = if (forward) minOf(range.last, near + MAX_ROW_CHARACTERS - 1) else maxOf(range.last, near - MAX_ROW_CHARACTERS + 1)
      val rects = rowRects(node, bounds, minOf(near, far), maxOf(near, far), length)
      val found = row
      if (rects == null) {
        val box = RectF(bounds)
        val oneLine = SelectionObserver.boxIsOneLine(bounds, length)
        if (found != null && found.mayGoOnIn(bounds) && !(oneLine && found.holds(box))) return RowSearch.Unmeasured(found)
        if (!oneLine) return if (found == null) RowSearch.Unmeasured() else RowSearch.Found(found)
        // Its outer characters by the average, which is what the row is clamped to.
        val average = box.width() / length
        val firstBox = RectF(box.left, box.top, box.left + average, box.bottom)
        val lastBox = RectF(box.right - average, box.top, box.right, box.bottom)
        when {
          found == null && onAnotherRow(box, rowBottom, forward) -> row = TextRow(box.bottom, node, firstBox, true, node, lastBox, true)
          found != null && !found.holds(box) -> return RowSearch.Found(found)
          found != null -> row = found.with(node, firstBox, true, false).with(node, lastBox, false, true)
        }
        return@repeat
      }
      for (index in if (forward) near..far else near downTo far) {
        val rect = rects[index - minOf(near, far)] ?: continue
        val so = row
        if (so == null) {
          if (onAnotherRow(rect, rowBottom, forward)) row = TextRow(rect.bottom, node, rect, index == 0, node, rect, index == length - 1)
        } else if (so.holds(rect)) {
          row = so.with(node, rect, index == 0, index == length - 1)
        } else {
          return RowSearch.Found(so)
        }
      }
    }
    return row?.let(RowSearch::Found) ?: RowSearch.None
  }

  private fun onAnotherRow(rect: RectF, rowBottom: Float, forward: Boolean): Boolean =
    (if (forward) rect.bottom - rowBottom else rowBottom - rect.bottom) > rect.height() / 2

  /**
   * [node]'s characters [from]..[to] as the platform measures them, null where it declines for one or
   * lies, or null altogether where it answers for none. Asked twice, because the first ask only makes
   * Chrome measure.
   *
   * One character more on each side is asked for, where the node's [length] has it, because a range can
   * be nothing but the space its line wraps at, which never has a box. Measured 2026-12-30 on the rig,
   * Chrome 145: `↓ line` from the last word before a link that starts the next row asked for the one
   * space left in the node and ended `NeighbourUnmeasured` on every press. A neighbour that answers says
   * the node is measured and the range holds nothing visible.
   */
  private fun rowRects(node: AccessibilityNodeInfo, bounds: Rect, from: Int, to: Int, length: Int): List<RectF?>? {
    if (forceRefuseCharacterRects) return null
    val low = maxOf(from - 1, 0)
    val high = minOf(to + 1, length - 1)
    val args = Bundle().apply {
      putInt(AccessibilityNodeInfo.EXTRA_DATA_TEXT_CHARACTER_LOCATION_ARG_START_INDEX, low)
      putInt(AccessibilityNodeInfo.EXTRA_DATA_TEXT_CHARACTER_LOCATION_ARG_LENGTH, high - low + 1)
    }
    firstAskedAt.getOrPut(node.hashCode()) { SystemClock.uptimeMillis() }
    repeat(2) {
      val refreshed = runCatching {
        node.refreshWithExtraData(AccessibilityNodeInfo.EXTRA_DATA_TEXT_CHARACTER_LOCATION_KEY, args)
      }.getOrDefault(false)
      val rects = if (refreshed) runCatching { characterRects(node.extras) }.getOrNull() else null
      val honest = rects?.takeIf { it.size == high - low + 1 }?.mapIndexed { i, rect ->
        rect?.takeUnless { it.isEmpty || isTheLie(it, bounds, low + i, length) }
      }
      if (honest != null && honest.any { it != null }) return honest.subList(from - low, to - low + 1)
    }
    return null
  }

  /** When each node was first asked for its characters' rectangles, which is what makes Chrome measure it. */
  private val firstAskedAt = object : LinkedHashMap<Int, Long>() {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, Long>): Boolean = size > MAX_ASKED_KEPT
  }

  /**
   * Whether [node] was first asked long enough ago that a character without a box has none, rather than
   * not having been measured yet. A node that hides its pieces ([TextLeaf]) measures them one by one, and
   * answers nothing for a cold one, exactly as for a line break. Measured 2026-12-31 on the rig, Chrome 145:
   * `← char` from the first word of a line of code found no text before it and ended `AtDocumentEdge`, and
   * `→ char` right after a long-press on `text` in `<p>Some <span>text</span>.</p>` skipped the `.`.
   */
  private fun isSettled(node: AccessibilityNodeInfo): Boolean =
    firstAskedAt[node.hashCode()]?.let { SystemClock.uptimeMillis() - it >= SETTLE_MS } == true

  /** One character's rectangle as the platform answers, unchecked: [characterRect] refuses an empty one. */
  private fun rawCharacterRect(source: AccessibilityNodeInfo, index: Int): RectF? {
    if (forceRefuseCharacterRects) return null
    val args = Bundle().apply {
      putInt(AccessibilityNodeInfo.EXTRA_DATA_TEXT_CHARACTER_LOCATION_ARG_START_INDEX, index)
      putInt(AccessibilityNodeInfo.EXTRA_DATA_TEXT_CHARACTER_LOCATION_ARG_LENGTH, 1)
    }
    firstAskedAt.getOrPut(source.hashCode()) { SystemClock.uptimeMillis() }
    val refreshed = runCatching {
      source.refreshWithExtraData(AccessibilityNodeInfo.EXTRA_DATA_TEXT_CHARACTER_LOCATION_KEY, args)
    }.getOrDefault(false)
    if (!refreshed) return null
    val rects = runCatching { characterRects(source.extras) }.getOrNull() ?: return null
    if (rects.size != 1) {
      Diag.log("  locate: asked for character $index alone and got ${rects.size} rects — an older answer, not used")
      return null
    }
    return rects[0]
  }

  /**
   * The per-character rectangles a `refreshWithExtraData` left in [extras]. The typed
   * `getParcelableArray` is API 33; below it the untyped one is read and each entry cast.
   */
  private fun characterRects(extras: Bundle?): Array<RectF?>? {
    extras ?: return null
    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
      return extras.getParcelableArray(AccessibilityNodeInfo.EXTRA_DATA_TEXT_CHARACTER_LOCATION_KEY, RectF::class.java)
    }
    @Suppress("DEPRECATION")
    val raw = extras.getParcelableArray(AccessibilityNodeInfo.EXTRA_DATA_TEXT_CHARACTER_LOCATION_KEY) ?: return null
    return Array(raw.size) { raw[it] as? RectF }
  }

  /** One character's rectangle as the platform measures it, or null where it declines or lies. */
  private fun characterRect(source: AccessibilityNodeInfo, bounds: Rect, index: Int, length: Int): RectF? {
    // Entries are null for characters the app has not laid out — off-screen, or scrolled away.
    val rect = rawCharacterRect(source, index)
    if (rect == null || rect.isEmpty) return null
    if (!isTheLie(rect, bounds, index, length)) return rect
    return ofGlyphAndBreaks(source, bounds, index, index, length)?.single()
  }

  /**
   * [source]'s characters [from]..[to] where it is one visible glyph and characters without a box, as the
   * parent that hides it ([TextLeaf]) measures them. Null for one without a box, and no list for any other node.
   *
   * The node cannot say so itself. Measured 2026-12-31 on the rig, Chrome 145: `;` and a line break, the
   * usual end of a code block, is `Rect(88, 957 - 114, 1005)`, and it answers with that box for both
   * characters on every ask. The box is wider than [SelectionObserver.isOneGlyph] takes for one glyph of
   * two, so it was refused as the lie for good, and a step back onto it ended `Moved(1, 1)` in 1.6 s or
   * `HandleLost`. The parent measures the same glyph there, and nothing for the break after it.
   *
   * The glyph can also be the second one: a line break and `}`. There Chrome repeats the box for the break
   * alone, and taking that for the break's own rectangle put the caret before `}` on its far side.
   *
   * And there can be more than one break: `;` before a blank line. That piece of 3 characters was
   * `Rect(304, 945 - 330, 993)` the same day, and an END in it left every press `RowUnknown`.
   */
  private fun ofGlyphAndBreaks(source: AccessibilityNodeInfo, bounds: Rect, from: Int, to: Int, length: Int): List<RectF?>? {
    if (!mayBeGlyphAndBreaks(bounds, length)) return null
    val parent = runCatching { source.parent }.getOrNull()?.takeIf { hides(it, source) } ?: return null
    val at = (pieceOffset(parent, source) as? PieceOffset.At)?.offset ?: return null
    val whole = runCatching { parent.text?.length }.getOrNull() ?: return null
    if (at + to >= whole) return null
    return rowRects(parent, Rect().also { parent.getBoundsInScreen(it) }, at + from, at + to, whole)
  }

  private fun mayBeGlyphAndBreaks(box: Rect, length: Int): Boolean =
    length in 2..MAX_BLANKS + 1 && !box.isEmpty && box.width() <= box.height()

  /**
   * Whether [rect], the answer for character [index] of a node of [length] characters, is only the node's
   * own [bounds] repeated. One character is never the width AND the height of the box that holds it: a
   * wrapped node's box is several lines tall and a one-line node's is many characters wide.
   *
   * Except where the box has room for one glyph only ([SelectionObserver.isOneGlyph]). There the box is
   * the first character's true rectangle, whether the platform measured it or repeated the box, and a
   * second character is the space the line wraps at. Measured 2026-12-30 on the rig, Chrome 145: `. `
   * between two links answered `(316, 909 - 328, 953)` for both characters on every ask. Refused as the
   * lie, it stopped `↓ line` for good, and an END moved into it by `⇥ word` left every press `RowUnknown`.
   */
  private fun isTheLie(rect: RectF, bounds: Rect, index: Int, length: Int): Boolean =
    rect.width() >= bounds.width() - LIE_TOLERANCE && rect.height() >= bounds.height() - LIE_TOLERANCE &&
      !(index == 0 && SelectionObserver.boxIsOneGlyph(bounds, length))

  /**
   * The source node's characters `[from, to)` as the platform measures them — or null where it will
   * not, or where the run is longer than [MAX_SPAN] or leaves one line.
   *
   * For a step of SEVERAL characters, which one glyph's width times a count cannot size. Measured
   * 2026-09-24 walking the END edge back from 19 to 13 across `harlie`: one width of 19 px times six
   * aimed at 107 px where the six real glyphs total much less, and the walk landed on 12 three
   * times running. The same rectangles [characterGeometry] asks for, just more of them, so the same
   * standing: indices in, rectangles out, no text read. Bounded because the answer is as long as the
   * request and some surfaces announce a node of thirteen thousand characters.
   */
  /**
   * The caret of the source node whose x is nearest [x], from the platform's per-character
   * rectangles, or null where the node will not measure, is longer than [MAX_SPAN] or wraps. Each
   * character's left edge is its caret, and the last one's right edge the caret after it. Indices
   * in, rectangles out, as for [characterRun]. A cold node is asked twice, as everywhere. Null too
   * where no caret is within [maxDistance] of [x].
   */
  fun caretNearest(snapshot: SelectionObserver.Snapshot, x: Float, maxDistance: Float): Int? {
    val source = snapshot.source ?: return null
    val bounds = snapshot.bounds ?: return null
    val length = snapshot.sourceLength
    if (length !in 1..MAX_SPAN) return null
    val args = Bundle().apply {
      putInt(AccessibilityNodeInfo.EXTRA_DATA_TEXT_CHARACTER_LOCATION_ARG_START_INDEX, 0)
      putInt(AccessibilityNodeInfo.EXTRA_DATA_TEXT_CHARACTER_LOCATION_ARG_LENGTH, length)
    }
    repeat(2) {
      val refreshed = runCatching {
        source.refreshWithExtraData(AccessibilityNodeInfo.EXTRA_DATA_TEXT_CHARACTER_LOCATION_KEY, args)
      }.getOrDefault(false)
      val rects = if (refreshed) runCatching { characterRects(source.extras) }.getOrNull() else null
      if (rects != null && rects.size == length && rects.all { it != null && it.width() > 0f }) {
        val first = rects[0]!!
        val honest = rects.none { it!!.width() >= bounds.width() - LIE_TOLERANCE && it.height() >= bounds.height() - LIE_TOLERANCE }
        val oneLine = rects.all { kotlin.math.abs(it!!.bottom - first.bottom) <= LIE_TOLERANCE }
        if (honest && oneLine) {
          val carets = FloatArray(length + 1) { i -> if (i < length) rects[i]!!.left else rects[length - 1]!!.right }
          val nearest = carets.indices.minBy { kotlin.math.abs(carets[it] - x) }
          return nearest.takeIf { kotlin.math.abs(carets[it] - x) <= maxDistance }
        }
      }
    }
    return null
  }

  fun characterRun(snapshot: SelectionObserver.Snapshot, from: Int, to: Int): CharacterRun? {
    val source = snapshot.source ?: return null
    val bounds = snapshot.bounds ?: return null
    if (from < 0 || to > snapshot.sourceLength || to - from !in 1..MAX_SPAN) return null

    val args = Bundle().apply {
      putInt(AccessibilityNodeInfo.EXTRA_DATA_TEXT_CHARACTER_LOCATION_ARG_START_INDEX, from)
      putInt(AccessibilityNodeInfo.EXTRA_DATA_TEXT_CHARACTER_LOCATION_ARG_LENGTH, to - from)
    }
    val refreshed = runCatching {
      source.refreshWithExtraData(AccessibilityNodeInfo.EXTRA_DATA_TEXT_CHARACTER_LOCATION_KEY, args)
    }.getOrDefault(false)
    if (!refreshed) return null
    val rects = runCatching { characterRects(source.extras) }.getOrNull() ?: return null
    if (rects.size != to - from) return null

    val lineBottom = rects.first()?.bottom ?: return null
    val widths = FloatArray(rects.size)
    var left = 0f
    var right = 0f
    for ((i, rect) in rects.withIndex()) {
      // A null entry is a character not laid out; a lie is the node's own box, as in
      // [characterGeometry]; a different bottom is a wrap, across which widths do not add up to a
      // horizontal distance.
      if (rect == null || rect.width() <= 0f) return null
      if (rect.width() >= bounds.width() - LIE_TOLERANCE && rect.height() >= bounds.height() - LIE_TOLERANCE) return null
      if (kotlin.math.abs(rect.bottom - lineBottom) > LIE_TOLERANCE) return null
      widths[i] = rect.width()
      if (i == 0) left = rect.left
      right = rect.right
    }
    return CharacterRun(widths, left, right)
  }

  /**
   * The moving edge's own line, taken from a **finer node in the tree** — or null where the tree has
   * none to give.
   *
   * **Why the tree is the place left to look.** [characterGeometry] is the direct question and
   * Chrome refuses it: asked for ONE character at a known index on page content it still answers
   * with the node's own box (measured 2026-09-23, recorded in `docs/agents/character-rects.md`). The tree is the only
   * other source of a ROW — and it has to be asked through the live node, not through a dump:
   * `uiautomator dump` showed the wrapped paragraphs of `chrome://version` as leaves on the same
   * guest where a selection inside one announced a source node of 7 characters that the dump never
   * listed. So "the dump says leaf" is not an answer to this question; only a walk is.
   *
   * **How a child is trusted.** Two conditions, both mechanical, both refusing rather than guessing:
   *
   * - the children's lengths must sum to the parent's. That is what makes a prefix sum a map from
   *   the parent's offsets onto theirs, and Chrome does expose children that are not a partition of
   *   the text — a copy button beside a value — over which a prefix sum lands the caret in the
   *   wrong node entirely;
   * - the chosen child's own box must hug ONE line, by [SelectionObserver.boxIsOneLine], the same
   *   ratio the source is tested with. A child that is itself wrapped carries its parent's defect
   *   and is no better to interpolate across.
   *
   * **Lengths and rectangles only.** `text?.length` is a count, never a look — the same standing the
   * parent's own length has. See [SelectionObserver].
   */
  fun lineNodeGeometry(snapshot: SelectionObserver.Snapshot, edge: Edge): CharacterGeometry? {
    val source = snapshot.source ?: return null
    val parentLength = snapshot.sourceLength
    if (parentLength <= 0) return null

    val offset = (if (edge == Edge.START) snapshot.low() else snapshot.high())
      .coerceIn(0, parentLength)
    val key = "${snapshot.atMs}|$edge|$offset"
    if (key == lineMemoKey) return lineMemoValue
    lineMemoKey = null
    lineMemoValue = null

    val count = runCatching { source.childCount }.getOrDefault(0)
    if (count <= 0) {
      Diag.log("  locate: the wrapped source is a leaf ($parentLength chars) — the tree has nothing finer")
      return null
    }

    val boxes = ArrayList<Rect>(count)
    val lengths = ArrayList<Int>(count)
    var covered = 0
    for (i in 0 until count) {
      val child = runCatching { source.getChild(i) }.getOrNull() ?: return null
      // A count of the glyphs, not a read of them.
      val length = child.text?.length ?: 0
      boxes += Rect().also { child.getBoundsInScreen(it) }
      lengths += length
      covered += length
    }
    if (covered != parentLength) {
      Diag.log(
        "  locate: the source's $count child(ren) hold $covered of its $parentLength characters — " +
          "not a partition, so a prefix sum would aim into the wrong node"
      )
      return null
    }

    /*
     * The caret at `offset` belongs to the child holding the character at that index. At
     * `offset == parentLength` there is no such character, so it belongs to the END of the last
     * non-empty child instead — the same right-edge case [characterGeometry] handles one level down,
     * and the same whole character of error at a node's end if it is got wrong.
     */
    var start = 0
    var chosen = -1
    var chosenStart = 0
    for (i in 0 until count) {
      val length = lengths[i]
      if (length <= 0) continue
      chosen = i
      chosenStart = start
      if (offset < start + length) break
      start += length
    }
    if (chosen == -1) return null

    val box = boxes[chosen]
    val length = lengths[chosen]
    if (!SelectionObserver.boxIsOneLine(box, length)) {
      Diag.log(
        "  locate: the child carrying offset $offset ($length chars, ${box.width()}x${box.height()}) " +
          "wraps too — the tree is finer than the paragraph but not finer than a line"
      )
      return null
    }

    val within = (offset - chosenStart).coerceIn(0, length)
    val geometry = CharacterGeometry(
      caretX = box.left + (within.toFloat() / length) * box.width(),
      lineBottom = box.bottom.toFloat(),
      characterWidth = box.width().toFloat() / length,
    )
    Diag.log(
      "  locate: child $chosen of $count carries offset $offset (its $within of $length) — " +
        "row=${geometry.lineBottom} caret=${geometry.caretX} charPx=${geometry.characterWidth}"
    )
    lineMemoKey = key
    lineMemoValue = geometry
    return geometry
  }

  /**
   * Ask for the moving character's rectangle and throw the answer away, because **the first ask is
   * what makes Chrome measure**.
   *
   * This is the whole of the wrapped-node fix, and it reverses a conclusion this project held from
   * the first spike onwards. `EXTRA_DATA_TEXT_CHARACTER_LOCATION_KEY` on Chrome page content is not
   * a query that lies — it is a *request to load*. The first call returns `true` with every
   * rectangle set to the node's own bounds and, as a side effect, makes Chrome compute that node's
   * inline text boxes; a later call returns real per-character rectangles, each carrying its own
   * line's bottom. Measured on the guest 2026-09-23 against a three-line, 81-character Chrome
   * paragraph: press one reported the node's box, press two — **80 ms later**, nothing else changed —
   * answered `caret=320.0 lineBottom=863.0 charPx=8.0`, the caret's own row on the third line.
   *
   * So the ask is moved off the press and onto the announcement that precedes it, which buys the
   * gap for free: a human takes hundreds of milliseconds to reach a button, and a repeat run's own
   * steps are ~400 ms apart. [characterGeometry] deliberately does not memoise a refusal, so the
   * press that follows re-asks rather than being handed this call's null.
   *
   * **Every non-empty selection, not only a wrapped one.** It was first gated on a box measured to
   * wrap, the case that fails outright without it. But a one-line node is refused on its first ask
   * too, and `SelectionDriver.pixelsPerCharacter` then sizes the step by the node's AVERAGE, which
   * this repo measured as the worse aim — so the first press on every newly selected one-line node
   * was the inexact one. Where a surface answers honestly on the first ask (a `TextView`) nothing is
   * wasted for a rightward press: [characterGeometry] memoises the success on this announcement,
   * so the press is served from it and the IPC has only moved earlier.
   *
   * **But never a caret.** An editable field announces a collapsed selection on every keystroke,
   * and the pad never steps a caret, so priming one would be an IPC per keystroke for nothing.
   */
  fun primeCharacterRects(snapshot: SelectionObserver.Snapshot, edge: Edge) {
    if (snapshot.isEmpty()) return
    characterGeometry(snapshot, edge)
    // An edge at its node's own end steps into the neighbouring node, so that one is asked too. Only on
    // Blink, the one surface whose selection crosses nodes at all.
    if (!snapshot.isBlink) return
    when {
      edge == Edge.END && snapshot.high() == snapshot.sourceLength -> adjacentNodeCaret(snapshot, forward = true)
      edge == Edge.START && snapshot.low() == 0 -> adjacentNodeCaret(snapshot, forward = false)
    }
  }

  /**
   * Whether a scan may probe along [SelectionObserver.Snapshot.bounds]`.bottom`.
   *
   * The scan hunts sideways from the toolbar's centre at that one row, so it is only ever as good as
   * the row — and on a box measured to span wrapped lines the row is the LAST line's, which the
   * moving edge is on only by luck. A miss there is not a wasted probe: it lands on the page,
   * collapses the selection, and on a link navigates.
   *
   * Narrow on purpose. This refuses only where the wrap is **measured**, so a surface that declines
   * to announce a length (Gecko) keeps exactly the behaviour it has today rather than losing a rung
   * to a shape nobody has established. See [SelectionObserver.Snapshot.isKnownMultiLine].
   */
  fun scanRowIsKnown(snapshot: SelectionObserver.Snapshot): Boolean = !snapshot.isKnownMultiLine()

  /**
   * Whether the one-line box's AVERAGE caret for the moving edge is somewhere the selection cannot
   * be, by the toolbar. Only asked once the platform has refused the character's own rectangle.
   *
   * A block-level node's box is the block's, not its text's, and the average across it puts the
   * caret far past the glyphs. Measured 2026-10-05 on the handset: `editor`, the last word of
   * Wikipedia's `Text editor` heading, was refused on both asks, and the END was aimed at x 2477
   * against glyphs ending near 680. The grab touched the page and the press ended `HandleLost`.
   * The rig's Chromium 157 gives the same heading a block-wide box (688 against text ending at 322),
   * though there the second ask answers.
   *
   * The toolbar's centre tracks the selection's centre (docs/agents/toolbar-and-overlap.md: within ~6 px), and the other edge
   * cannot be outside the box, so `END <= 2 * centre - box.left` and `START >= 2 * centre - box.right`.
   * On a selection spanning rows the toolbar centres on a wider span, which only loosens those two.
   *
   * **Where the other edge is in this node too, BOTH edges are tested, and either failing condemns
   * the box.** The box is one box: if the average cannot place one of its offsets it cannot place the
   * other. That is what catches a START after a swap, because a box wider than its text is wider to
   * the RIGHT and a START's own bound only looks left. Measured on the rig: `editor` (`5..11`),
   * `⇄ swap`, `char ←`. The START's average was 330 against glyphs starting near 161, and the grab
   * went to x 312, where the END handle is drawn. It grabbed the END and shrank the selection to
   * `5..9`. The END's average there is 688, which the toolbar rules out. Both edges are in the node
   * when the driver says so ([anchorInSource]: the node a fresh selection was made in), or when the
   * frame is not the `0..focus` / `focus..length` shape Chrome gives a node without the anchor: the
   * END's `low > 0`, the START's `high < length`.
   *
   * **Where the other edge is NOT in this node, nothing is asked.** `END <= 2 * centre - box.left`
   * holds only while the START is at or right of `box.left`, and with the anchor in an earlier node
   * the START is left of it, or on an earlier row. Measured 2026-10-12 on the handset: `environment.`
   * on Wikipedia, whose `.` is a 1-character node of its own at 675..703. The END was announced as
   * `0..1` there, its average 703 was the true caret, and the bound (toolbar centred at 585) refused
   * it, so every press ended `ColumnUnknown`. The START's bound is the mirror. (A 1-character node whose
   * box has a glyph's shape is measured since 2026-12-30, see [isTheLie], and no longer comes here.)
   *
   * "Each edge is on its own side of the centre" would be tighter, and is not used. A toolbar wider
   * than the selection gets pushed in from the screen's edge, which moves its centre a long way. On
   * that same `editor` the toolbar was held at the left margin, centred at 311 against the
   * selection's ~241, and on the handset a toolbar half 529 px wide can move it by hundreds. So a
   * short word near the margin would be refused where its average was fine. The two bounds above
   * have the same weakness on one side each: a toolbar pushed in from the left raises the START's
   * floor, and one pushed in from the right lowers the END's ceiling. So a toolbar within
   * [BOUND_SLACK_DP] of a screen edge drops the bound it tightens and keeps the one it loosens. On
   * `editor` the toolbar sat at x 32, so only the END's ceiling was asked, and it was enough. With
   * no toolbar there is no bound, and the average is used as it always was.
   */
  fun averageOutrunsToolbar(snapshot: SelectionObserver.Snapshot, edge: Edge, toolbarCentreX: Float?): Boolean {
    val centre = toolbarCentreX ?: return false
    val bounds = snapshot.bounds ?: return false
    val length = snapshot.sourceLength
    if (length <= 0) return false
    val average = { offset: Int -> bounds.left + (offset.toFloat() / length) * bounds.width() }
    val slack = BOUND_SLACK_DP * density()
    // A toolbar pushed in from one screen edge has its centre moved toward the other, which tightens
    // the bound that looks toward that other edge. That bound is not asked: see the note above.
    val toolbar = toolbarNow()
    val margin = BOUND_SLACK_DP * density()
    val pushedFromLeft = toolbar != null && toolbar.left <= margin
    val pushedFromRight = toolbar != null && toolbar.right >= screenWidthNow() - margin
    val endOutruns = { x: Float -> !pushedFromRight && x > 2 * centre - bounds.left + slack }
    val startOutruns = { x: Float -> !pushedFromLeft && x < 2 * centre - bounds.right - slack }
    val bothHere = anchorInSource(snapshot) ||
      (edge == Edge.END && snapshot.low() > 0) ||
      (edge == Edge.START && snapshot.high() < length)
    // Each bound leans on the OTHER edge being inside the box. Without the anchor here it can be
    // anywhere earlier (for the END) or later (for the START), so neither bound holds.
    if (!bothHere) return false
    val low = average(snapshot.low())
    val high = average(snapshot.high())
    val outruns = endOutruns(high) || startOutruns(low)
    if (outruns) {
      Diag.log(
        "  locate: the box's average puts the carets at $low..$high, which the toolbar centred at " +
          "$centre rules out — the box $bounds is wider than its text, and the platform will not measure it"
      )
    }
    return outruns
  }

  /**
   * The handle's row from a measured caret whose line is ABOVE the box's bottom, or null where the
   * box's bottom is the caret's line, as it is on one line.
   *
   * A short phrase that starts late on a line and wraps passes the one-line shape test: its box runs
   * the whole width on both lines, so its average character is not divided by the wrap. Measured
   * 2026-10-13 on the rig, Chromium r1709360: ` More text after.` after a `<sup>[4]</sup>` is
   * `(32, 997 - 678, 1093)`, 17 characters at 38 px over 96, while its first caret is on the upper
   * line. The END on `0..1` was grabbed at the box's bottom, y 1121, on the second line, with the
   * handle drawn near y 1073; the grab announced nothing and the press ended `HandleLost`. The
   * measured caret said x 508 there, which was right, and its row says the upper line.
   */
  private fun measuredRowAbove(geometry: CharacterGeometry?, bounds: Rect): Float? {
    val line = geometry?.lineBottom ?: return null
    if (bounds.bottom - line <= bounds.height() / 4f) return null
    Diag.log("  locate: the measured caret is on a line above the box's bottom (${line} against ${bounds.bottom}) — the box wraps")
    return line + handleDrop
  }

  /**
   * The moving handle's pixel, or null when nothing trustworthy is available and the caller should
   * acquire instead.
   *
   * Deliberately returns null rather than a guess. A guess costs the user their selection.
   */
  fun locate(snapshot: SelectionObserver.Snapshot, edge: Edge, toolbarCentreX: Float?): PointF? {
    val bounds = snapshot.bounds ?: return null

    if (snapshot.sourceIsOneLine() && snapshot.sourceLength > 0) {
      /*
       * The caret comes from the character's own rectangle wherever the platform gives one, and from
       * the node's AVERAGE character only where it will not. Interpolating by the average is off by
       * however far the prefix's real glyphs diverge from it, while the reach that follows is sized
       * by a measured glyph, so the two disagree. Measured 2026-09-24 on a served one-line
       * `Chrome is made by Google`: the grabs sat exactly 16 px apart per offset across glyphs of
       * 8 to 30 px, and a one-glyph reach from there landed two characters on, from 10 across the
       * `m` and from 6 across the space. The row stays `bounds.bottom`: on one line that is already
       * the caret's own, and it is the row every one-line grab has been measured at. Only a measured
       * caret a line above it overrides it, because then the box wraps ([measuredRowAbove]).
       *
       * The primer has usually asked already, so on Chrome this is the memo rather than an IPC.
       */
      val offset = if (edge == Edge.START) snapshot.low() else snapshot.high()
      val average = bounds.left + (offset.toFloat() / snapshot.sourceLength) * bounds.width()
      val geometry = characterGeometry(snapshot, edge)
      val measured = geometry?.caretX
      if (measured != null) Diag.log("  locate: one-line caret measured=$measured average=$average")
      // A box that wraps on from the node before it puts its first carets on that node's row.
      val continued = if (measured == null) rowContinuedFrom(snapshot) else null
      if (continued != null) {
        val (box, length) = continued
        val seamX = box.right + offset * box.width().toFloat() / length
        if (seamX > bounds.right) {
          Diag.log("  locate: the box wraps on from the row of the node before it, and offset $offset runs off that row — not guessing")
          return null
        }
        Diag.log("  locate: the box wraps on from the row of the node before it ($box) — offset $offset placed along that row")
        return PointF(if (edge == Edge.START) seamX - handleInset else seamX + handleInset, box.bottom + handleDrop)
      }
      if (measured == null && averageOutrunsToolbar(snapshot, edge, toolbarCentreX)) return null
      if (measured == null) aimedByAverage = true
      val anchorX = measured ?: average
      val x = if (edge == Edge.START) anchorX - handleInset else anchorX + handleInset
      return PointF(x, measuredRowAbove(geometry, bounds) ?: (bounds.bottom + handleDrop))
    }

    /*
     * Reached only once interpolation is out, so this is the case where every remaining rung is
     * guessing at a row, and an answer that carries one is worth more than the column above.
     */
    val character = characterGeometry(snapshot, edge)
      ?: lineNodeGeometry(snapshot, edge)
    if (character != null) {
      val x =
        if (edge == Edge.START) character.caretX - handleInset else character.caretX + handleInset
      Diag.log(
        "  locate: a measured rect gave the $edge handle its own row — " +
          "caret=${character.caretX} lineBottom=${character.lineBottom} charPx=${character.characterWidth}"
      )
      return PointF(x, character.lineBottom + handleDrop)
    }

    /*
     * The mirror answers with a column and takes its row from `bounds.bottom`, which is the scan's
     * row and wrong for the same reason: on a box measured to wrap it is the LAST line, and a
     * cold wrapped node reaches here with the moving edge on its first. Measured on the rig
     * 2026-09-24: an END edge at offset 1 of an 81-character three-line paragraph, whose first line
     * ends at 767, was grabbed at y 891 under the third, and the drag landed on the page. Refuse
     * exactly where the scan refuses, so the press ends with the selection intact.
     */
    val centre = toolbarCentreX
    val anchor = knownAnchorX
    if (centre != null && anchor != null && scanRowIsKnown(snapshot)) {
      return PointF(2 * centre - anchor, bounds.bottom + handleDrop)
    }

    return null
  }

  /**
   * The floating selection toolbar's horizontal centre — the one piece of selection geometry that
   * needs no node bounds at all. Identified as a window of the selection's own package that is not
   * the full-screen one.
   */
  fun toolbarCentreX(
    windows: List<AccessibilityWindowInfo>,
    packageName: String?,
    screenWidth: Int,
  ): Float? = toolbarBounds(windows, packageName, screenWidth)?.exactCenterX()

  /**
   * The floating toolbar's rectangle, for anything that needs more than its centre — masking it, in
   * particular. Same identification, so the two can never disagree about which window it is.
   *
   * **A window counts only when something in it can be pressed.** A `TextView` puts each selection
   * handle in a `PopupWindow` of its own, an 88x80 window centred on the handle on the rig, and that is
   * smaller than the toolbar. Picking the smallest non-full-screen window therefore took the handle
   * for the toolbar, and every step on a `TextView` ended `HandleCovered` with nothing touched. The
   * handle is a bare `View`, clickable nowhere; the toolbar is a row of buttons. Chrome draws its
   * handles inside the page, so there the toolbar was already the only candidate.
   *
   * **Nor does a window taller than [TOOLBAR_MAX_HEIGHT_DP].** An activity window that is opening is
   * scaled down by its animation, so for a few frames it is narrower than the full-width test. On the
   * OnePlus 15 (2026-10-17) the app's own launcher screen opened as `(15, -6 - 1260, 2671)`, 0.979 of
   * the screen's width, and it has buttons. It was taken for the toolbar, the mask covered the whole
   * screen, and OxygenOS's "Block suspicious app activities" switched the service off.
   */
  fun toolbarBounds(
    windows: List<AccessibilityWindowInfo>,
    packageName: String?,
    screenWidth: Int,
  ): Rect? = toolbar(windows, packageName, screenWidth)?.second

  /** The floating toolbar's window id: a new selection puts up a new window. See [ReselectAdvice]. */
  fun toolbarWindowId(
    windows: List<AccessibilityWindowInfo>,
    packageName: String?,
    screenWidth: Int,
  ): Int? = toolbar(windows, packageName, screenWidth)?.first

  /** The floating toolbar's window id and rectangle: see [toolbarBounds]. */
  private fun toolbar(
    windows: List<AccessibilityWindowInfo>,
    packageName: String?,
    screenWidth: Int,
  ): Pair<Int, Rect>? = toolbars(windows, packageName, screenWidth)
    .minByOrNull { (_, bounds) -> bounds.width().toLong() * bounds.height() }
    ?.let { (window, bounds) -> window.id to bounds }

  /** Every window of [packageName] with the shape of a floating toolbar, with its rectangle: two selections can each show one. */
  fun toolbars(
    windows: List<AccessibilityWindowInfo>,
    packageName: String?,
    screenWidth: Int,
  ): List<Pair<AccessibilityWindowInfo, Rect>> {
    if (packageName == null) return emptyList()
    return windows
      .mapNotNull { window ->
        val root = window.root ?: return@mapNotNull null
        if (root.packageName?.toString() != packageName) return@mapNotNull null
        val bounds = Rect().also { window.getBoundsInScreen(it) }
        if (bounds.width() <= 0 || bounds.width() >= FULL_SCREEN_FRACTION * screenWidth) return@mapNotNull null
        if (bounds.height() > TOOLBAR_MAX_HEIGHT_DP * density()) return@mapNotNull null
        if (!hasClickableNode(root)) return@mapNotNull null
        window to bounds
      }
  }

  /** Whether [root] or anything under it is clickable, looking at no more than [TOOLBAR_NODE_BUDGET] nodes. */
  private fun hasClickableNode(root: AccessibilityNodeInfo): Boolean {
    val pending = ArrayDeque<AccessibilityNodeInfo>().apply { add(root) }
    var visited = 0
    while (pending.isNotEmpty() && visited < TOOLBAR_NODE_BUDGET) {
      val node = pending.removeFirst()
      visited++
      if (node.isClickable) return true
      for (i in 0 until node.childCount) node.getChild(i)?.let(pending::add)
    }
    return false
  }

  /**
   * [aim], moved off the floating toolbar when the toolbar covers it, or null when no part of the
   * handle the toolbar leaves bare is within reach.
   *
   * Near the top of a page Chrome puts its toolbar BELOW the selection, over the handle, and a grab
   * there presses a toolbar button instead: measured on the rig as **Select all**, which the pad then
   * read as a successful move, and the overflow menu. The mask cannot stop that, because it must not
   * take touches. Touch goes to whichever window owns the pixel of the down, so the fix is to put
   * the down on a pixel the toolbar does not own.
   *
   * The toolbar does not always cover the whole handle. Measured 2026-09-24 after a long-press on the
   * first line of a served page: the line bottom was 415, the handle centre ~443 and the toolbar's
   * touchable top 431, so the handle's top 16 px were bare, and a drag started at y 425 grabbed the
   * end handle and pressed nothing. So the aim moves to just outside the toolbar's nearer horizontal
   * edge, when that is still within [HANDLE_REACH_DP] of the handle's centre and still below the
   * text line, where a down would be a touch on the text instead.
   */
  fun clearOfToolbar(aim: PointF, toolbar: Rect?): PointF? {
    if (toolbar == null || toolbar.isEmpty) return aim
    val margin = TOOLBAR_MARGIN_DP * density()
    val covered = aim.x >= toolbar.left - margin && aim.x <= toolbar.right + margin &&
      aim.y >= toolbar.top - margin && aim.y <= toolbar.bottom + margin
    if (!covered) return aim

    val reach = HANDLE_REACH_DP * density()
    val lineBottom = aim.y - handleDrop
    val above = toolbar.top - margin
    val below = toolbar.bottom + margin
    return when {
      aim.y - above <= reach && above >= lineBottom + TEXT_CLEARANCE_DP * density() -> PointF(aim.x, above)
      below - aim.y <= reach -> PointF(aim.x, below)
      else -> null
    }
  }

  /**
   * [aim], moved up out of the bottom system-gesture zone that starts at [zoneTop], or null when no
   * part of the handle above the zone is within reach.
   *
   * A touch-down in that zone belongs to the system, whichever window is drawn there. Moved up, it is
   * Home or Recents, and sideways it switches apps. Measured 2026-10-13 on the rig (gesture
   * navigation, the zone `[0,1456][720,1520]`): `⤒ start` from an END on a document's last row
   * grabbed at y 1465 and dragged up, and the launcher came to the front. The handle hangs below its
   * line, so its top half is usually above the zone. The aim moves just above the zone, as
   * [clearOfToolbar] moves it above the toolbar, within [HANDLE_REACH_DP] of the centre and below the
   * text line.
   */
  fun clearOfGestureBar(aim: PointF, zoneTop: Int): PointF? {
    val margin = TOOLBAR_MARGIN_DP * density()
    val above = zoneTop - margin
    if (aim.y < above) return aim
    val lineBottom = aim.y - handleDrop
    return if (aim.y - above <= HANDLE_REACH_DP * density() &&
      above >= lineBottom + TEXT_CLEARANCE_DP * density()
    ) PointF(aim.x, above) else null
  }

  /**
   * Did that drag move a handle, or wreck the selection?
   *
   * A grab keeps the anchor: one edge holds while the other moves, and the range stays non-empty. A
   * miss lands on the page and collapses the selection to a caret — which announces a change just as
   * loudly, so "an event arrived" is emphatically not the test.
   */
  fun grabbedAHandle(before: SelectionObserver.Snapshot?, after: SelectionObserver.Snapshot): Boolean {
    if (before == null) return false
    if (after.packageName != before.packageName) return false

    // What failure actually looks like: a drag that missed the handle lands on the page and
    // collapses the selection to a caret. Every measured miss looked like this — 22..22, 11..11,
    // 160..160 — so emptiness is the discriminator, not novelty.
    if (after.isEmpty()) return false

    /*
     * A DIFFERENT source node is success, not failure.
     *
     * The event's source follows the moving end: grow past a node's edge and the next announcement
     * describes the node now holding that end, with offsets local to it. Treating that as a lost
     * handle made the pad fail at every node boundary — which on a web page is every few words, and
     * is exactly the "loses the handle too easily" the owner reported. The one-edge-held test below
     * only means anything while the offsets share a frame of reference.
     */
    val sameNode = when {
      before.source != null && after.source != null -> before.source == after.source
      else -> after.sourceLength == before.sourceLength
    }
    if (!sameNode) return true

    return after.low() == before.low() || after.high() == before.high()
  }

  /**
   * Whether that drag left a selection in the same node with BOTH edges changed: not a miss, which
   * collapses it, and not a grab, which holds one edge, but the app re-anchoring it under the grab.
   */
  fun reanchored(before: SelectionObserver.Snapshot?, after: SelectionObserver.Snapshot): Boolean =
    before != null && after.packageName == before.packageName && !after.isEmpty() &&
      (if (before.source != null && after.source != null) before.source == after.source else after.sourceLength == before.sourceLength) &&
      after.low() != before.low() && after.high() != before.high()

  companion object {
    /**
     * The class Chrome reports for an image. Its text is no text to step through: Chrome names an
     * `<img>` that has no other name by its file name, `wordmark` for `/wordmark.svg` on the rig.
     */
    const val IMAGE_CLASS = "android.widget.Image"

    /**
     * The classes whose text is not page text a handle can be dragged into: an image's file name, and
     * the controls. Measured 2026-10-10 on the handset, Wikipedia's header: the walk off the wordmark
     * found the `Search` button, an `android.widget.Button` whose 6-character text is the search icon's
     * label and is never drawn. The pointer moved onto the icon and the pad went blind, or the walk
     * stopped there because the label "will not measure". On the rig a `<button>` holding an icon and a
     * clipped `<span>Search</span>` is reported the same way, and an `aria-label` alone is not text.
     */
    val NOT_PAGE_TEXT_CLASSES = setOf(
      IMAGE_CLASS,
      "android.widget.Button",
      "android.widget.ImageButton",
      "android.widget.ToggleButton",
      "android.widget.CheckBox",
      "android.widget.RadioButton",
      "android.widget.Switch",
      "android.widget.EditText",
      "android.widget.Spinner",
      "android.widget.SeekBar",
      "android.widget.ProgressBar",
    )

    /**
     * Where Chrome's moving handle sits relative to the caret, in dp — the one unit both measured
     * devices agree in.
     *
     * The gesture spike measured it on the handset (560 dpi, 3.5x): an end handle announced at
     * offset 15 of a 16-character node with bounds 378..721 x ..1341 was grabbed at (729, 1398) —
     * 29.4 px outside the interpolated anchor and 57 px below the text's bottom, with the centre
     * generally 50..57 px down: 8.4 dp and 14..16 dp. The rig (320 dpi, 2x) measured the centre
     * 27..29 px below and ~21 px outside: 14 dp and ~10 dp. These were once the handset's raw
     * pixels, 57 and 30, which put the rig's aim ~30 px below a ~25 px-radius handle, so every
     * press on page content landed on the page and collapsed the selection. A `TextView` hid it,
     * because the platform's own handle takes touches well past its drawn circle.
     *
     * These are **Chrome's** numbers. Keep draws circles at the selection's corners instead, so
     * treat them as a starting point to be corrected by the loop, never as a constant.
     */
    const val HANDLE_INSET_DP = 9f
    const val HANDLE_DROP_DP = 14f

    /** See [screenEdgeHandleMargin]. A caret at the screen's last pixel draws Chrome's END handle wholly off it. */
    const val SCREEN_EDGE_HANDLE_DP = 2f

    /**
     * How far from the handle's centre a down may land and still grab it: about the radius of
     * Chrome's ~25 px handle on the rig (2x). Used only to move an aim off the toolbar.
     */
    const val HANDLE_REACH_DP = 12f

    /** Clearance kept between a moved aim and the toolbar, and between it and the text line. */
    const val TOOLBAR_MARGIN_DP = 2f
    const val TEXT_CLEARANCE_DP = 2f

    /** How wide the highlight of a line break is, against the height of its line: see [endAboveBreak]. */
    const val BREAK_WIDTH = 0.25f

    /**
     * How near a character's rectangle may come to the whole node's box before it is read as the
     * platform repeating those bounds rather than measuring anything. A pixel of rounding either
     * way, no more: a rect that is genuinely a character is smaller than its node by whole
     * characters and whole lines, so there is nothing in between for a tolerance to arbitrate.
     */
    const val LIE_TOLERANCE = 1f

    /**
     * How far past the toolbar's bound [averageOutrunsToolbar] lets an average caret sit before it
     * refuses, in dp. The toolbar centre was measured within ~6 px (3 dp) of the selection's; the rest
     * is room for a toolbar nudged in from the screen's edge. A block box's error is hundreds of dp.
     */
    const val BOUND_SLACK_DP = 24f

    /** The longest run [characterRun] will ask for: a step's worth of characters, never a node's. */
    const val MAX_SPAN = 64

    /** The most characters of one node [nextRow] asks for, more than any visual row holds. */
    const val MAX_ROW_CHARACTERS = 400

    /** How far back [rowStartAfterBlank] looks for the start of a row: a long word, which is as far as one snap goes. */
    const val MAX_TO_ROW_START = 24

    /** The roles Chrome gives a text node, in the [SelectionObserver.CHROME_ROLE_KEY] extra. */
    val TEXT_ROLES = setOf("staticText", "inlineTextBox")

    /** The most text nodes [nextRow] walks before it gives up. */
    const val MAX_ROW_LEAVES = 60

    /** The longest text [pieceOffset] looks for a piece in, how much of the piece it matches, and how many answers it keeps. */
    const val MAX_PIECED_TEXT = 4000

    /** A piece's rectangles and its parent's are each rounded out to whole page pixels, which are dp. */
    const val PAGE_PIXEL_DP = 1f
    const val PIECE_SAMPLE = 4
    const val MAX_PIECES_KEPT = 64

    /** How long Chrome gets to measure a node before "no box" is believed. A cold one answered within 100 ms on the rig. */
    const val SETTLE_MS = 300L
    const val MAX_ASKED_KEPT = 256

    /** From how many character heights a box may hold two lines. Two tight ones are 1.7, one with a 1.6 line height 1.4. */
    const val MIN_TWO_LINES = 1.5f

    /** The most characters without a box that [onlyBlanksBeyond] takes for the end of a node's text, or a step goes over. */
    const val MAX_BLANKS = 16

    /** How far [adjacentNodeCaret] climbs and descends, and how many siblings it reads per level. */
    const val MAX_ADJACENT_LEVELS = 8
    const val MAX_ADJACENT_SIBLINGS = 256

    /** Scanning: the step is the handle's own touch radius; finer only buys duplicate hits. */
    const val SCAN_STEP = 48f
    const val SCAN_NUDGE = 8f
    const val SCAN_MAX_PROBES = 6

    private const val FULL_SCREEN_FRACTION = 0.98f

    /** Far above a toolbar's height (48 dp on the rig, 44 on the phone), far below any screen's. */
    private const val TOOLBAR_MAX_HEIGHT_DP = 320f

    /** A toolbar is a handful of buttons; a window with more nodes than this is not one worth walking. */
    private const val TOOLBAR_NODE_BUDGET = 64
  }
}
