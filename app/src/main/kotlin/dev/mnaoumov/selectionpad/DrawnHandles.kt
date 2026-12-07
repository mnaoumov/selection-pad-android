package dev.mnaoumov.selectionpad

import android.graphics.PointF
import android.graphics.Rect
import android.os.Handler
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Selection handles that an app draws as views of its own, in an app that says nothing else about its
 * selection: no selection event, no text in the tree, no toolbar window. The handle views' boxes are the
 * only thing the pad can see, so a step drags a handle and reads its box, and reads no text at all.
 *
 * Moon+ Reader, measured on the rig at 10.8 (2026-12-06 and 2026-12-07): the page is one custom `View`,
 * and the handles are `ImageView`s `dot1` and `dot2`, 96 x 116 px, in the reader's own window. A handle's
 * box hangs below its line, with the caret at the box's horizontal centre. While the finger is down the
 * box follows it pixel for pixel, so it says nothing about where a character ends; at the lift the
 * selection, and the box with it, snaps to the caret nearest the finger. So a step is a short released
 * drag, longer each time, until a lift leaves the box somewhere new: the first such lift is one
 * character on, or one line for a line step.
 *
 * Only character and line steps: a word, a page or the document's end would need the text, which the
 * pad does not read, or the reader's own page turn.
 */
internal class DrawnHandles(
  private val handler: Handler,
  private val held: HeldPointer,
  /** Runs the touch-down once the pad lets it through: `AscAccessibilityService.clearThePadFor`. */
  private val touchDown: (PointF, () -> Unit) -> Unit,
  private val stopRequested: () -> Boolean,
  private val screenWidth: () -> Int,
  /** Pixels for one density-independent pixel. */
  private val dp: () -> Float,
) {

  /** The two handles, already put in reading order: [start] is the selection's start. */
  class Found(val start: AccessibilityNodeInfo, val end: AccessibilityNodeInfo, val startBox: Rect, val endBox: Rect)

  /** The handle boxes after the last step, to tell a new selection from the one the pad left. */
  private var lastBoxes: Pair<Rect, Rect>? = null

  /** The column a run of line steps began on, which each of them aims at, or null outside such a run. */
  private var lineColumn: Float? = null

  /** The handle views of the app in [root]'s window, or null where it has none on screen. */
  fun find(root: AccessibilityNodeInfo?): Found? {
    root ?: return null
    val ids = HANDLE_IDS[root.packageName?.toString()] ?: return null
    val one = byId(root, ids.first) ?: return null
    val two = byId(root, ids.second) ?: return null
    val boxOne = boundsOf(one) ?: return null
    val boxTwo = boundsOf(two) ?: return null
    return if (startsFirst(boxOne, boxTwo)) Found(one, two, boxOne, boxTwo) else Found(two, one, boxTwo, boxOne)
  }

  /**
   * Notes the handles as they are now, and calls [onNewSelection] when both have moved since the pad last
   * noted them: only a new selection does that, because a step moves one. A swap notes them too, or a swap
   * pressed straight after a long-press would be undone by the step after it.
   */
  fun note(found: Found, onNewSelection: () -> Unit) {
    val last = lastBoxes
    lastBoxes = found.startBox to found.endBox
    if (last != null && last.first != found.startBox && last.second != found.endBox) {
      Diag.log("drawn: both handles moved since the pad last saw them — a new selection")
      lineColumn = null
      onNewSelection()
    }
  }

  /**
   * One step of the edge [edgeNow] gives for [command], when [found] is on screen. [onEdge] is told when the step carried the
   * edge past the other one, so the other edge moves from then on; [onNewSelection] when both boxes moved
   * since the pad's last step, which only a new selection does.
   */
  fun step(found: Found, command: PadCommand, edgeNow: () -> Edge, onNewSelection: () -> Unit, onEdge: (Edge) -> Unit, onDone: (Outcome) -> Unit) {
    note(found, onNewSelection)
    // Read after the new-selection check, which puts the pad back on the END.
    val edge = edgeNow()
    if (!handles(command)) {
      Diag.log("$command: the app draws its own handles, and only char and line steps can drag them")
      onDone(Outcome.DrawnStepUnsupported)
      return
    }
    val node = if (edge == Edge.END) found.end else found.start
    val other = if (edge == Edge.END) found.start else found.end
    val box = if (edge == Edge.END) found.endBox else found.startBox
    Diag.log(
      "$command edge=$edge drawn handle ${node.viewIdResourceName?.substringAfter('/')} at $box, " +
        "the other at ${if (edge == Edge.END) found.startBox else found.endBox}"
    )
    // A run of line steps keeps the column it began on; any other step ends the run.
    lineColumn = if (command.unit == PadCommand.Unit.LINE) lineColumn ?: grabPoint(box).x else null
    attempt(node, box, command, 1, lineColumn) { after ->
      finish(node, other, box, after, edge, onEdge, onDone)
    }
  }

  /**
   * Drags the handle at [box] by attempt [n]'s reach and lifts, then reads where the box settled. Another
   * attempt follows, from the same box with a longer reach, while the box is back where it was.
   *
   * A character step that gets nowhere along its row is at the row's end (or start), where the reader keeps
   * the caret however far the finger goes: measured 2026-12-07, from `lazy` at the end of a line, reaches
   * up to 32 px right all left the box where it was. So it wraps ([wrap]).
   */
  private fun attempt(node: AccessibilityNodeInfo, box: Rect, command: PadCommand, n: Int, column: Float? = null, onSettled: (Rect?) -> Unit) {
    val from = grabPoint(box)
    val direction = direction(command)
    val reach = reach(command, n, dp())
    // A line step aims at the column the run of line steps began on, as a desktop keeps its goal column.
    val x = column?.takeIf { command.unit == PadCommand.Unit.LINE } ?: from.x
    val to = PointF(x + direction.x * reach, from.y + direction.y * reach)
    drag(node, from, to) { now ->
      Diag.log("drawn: try $n, to (${to.x}, ${to.y}) -> the box at $now")
      when {
        now == null -> onSettled(null)
        moved(box, now, command) -> onSettled(now)
        stopRequested() -> {
          Diag.log("drawn: a touch asked the press to stop")
          onSettled(now)
        }
        reach(command, n + 1, dp()) <= maxReach(command, box, dp()) -> attempt(node, box, command, n + 1, column, onSettled)
        command.unit == PadCommand.Unit.CHARACTER -> {
          Diag.log("drawn: the box did not move along its row — at the row's ${if (command.toRight) "end" else "start"}, going onto the next row")
          wrap(node, box, command, onSettled)
        }
        else -> {
          Diag.log("drawn: the box did not move")
          onSettled(now)
        }
      }
    }
  }

  /**
   * A character step past its row's end: a line step down, then drags along the new row from the side the
   * text starts on, inward, until a lift leaves the box somewhere other than where the step began. Leftward,
   * a line up and the far side.
   *
   * Done in lifts, because the box follows a held finger pixel for pixel and so cannot say which row the
   * finger is on until it lifts; a drag toward the margin on the old row would carry the edge to that row's
   * start instead. And the sweep, not one drag to the margin, because the caret after a row's trailing space
   * is the next row's first caret, and the reader draws it at the end of the row above. Measured 2026-12-07:
   * from `lazy|` at a row's end, a drag to the next row's margin moved the box 8 px right along the same
   * row, onto that caret; from there the same drag left the box where it was, so the step needs the first
   * caret the next row draws as its own.
   */
  private fun wrap(node: AccessibilityNodeInfo, box: Rect, command: PadCommand, onSettled: (Rect?) -> Unit) {
    val line = if (command.toRight) PadCommand.LINE_DOWN else PadCommand.LINE_UP
    attempt(node, box, line, 1) { onRow ->
      if (onRow == null || !moved(box, onRow, line) || stopRequested()) {
        onSettled(onRow)
        return@attempt
      }
      sweep(node, box, onRow, grabPoint(onRow).y, command, 0, onSettled)
    }
  }

  /** Sweep [k] of [wrap]: from the box as it is now, a drag to the [k]th point in from the margin on [rowY]. */
  private fun sweep(node: AccessibilityNodeInfo, origin: Rect, now: Rect, rowY: Float, command: PadCommand, k: Int, onSettled: (Rect?) -> Unit) {
    val inward = k * SWEEP_DP * dp()
    val x = if (command.toRight) 1f + inward else screenWidth() - 1f - inward
    drag(node, grabPoint(now), PointF(x, rowY)) { after ->
      Diag.log("drawn: along the new row to x $x -> the box at $after")
      when {
        after == null -> onSettled(null)
        after != origin -> onSettled(after)
        stopRequested() || inward > screenWidth() / 2 -> {
          Diag.log("drawn: the sweep found no caret off the one the step began on")
          onSettled(after)
        }
        else -> sweep(node, origin, after, rowY, command, k + 1, onSettled)
      }
    }
  }

  /** One released drag of [node] from [from] to [to], then its box once the lift has settled. */
  private fun drag(node: AccessibilityNodeInfo, from: PointF, to: PointF, onSettled: (Rect?) -> Unit) {
    touchDown(from) {
      // The grab travels straight to its destination: the box follows the finger from the first pixel, so
      // the usual slop detour would move the edge on its own.
      held.grab(from, to, detourBack = false, shortDetourPx = 1f) { grabbed ->
        if (!grabbed) {
          Diag.log("drawn: the grab was not played")
          onSettled(null)
          return@grab
        }
        held.release { handler.postDelayed({ onSettled(boundsOf(node)) }, SETTLE_MS) }
      }
    }
  }

  private fun finish(node: AccessibilityNodeInfo, other: AccessibilityNodeInfo, before: Rect, after: Rect?, edge: Edge, onEdge: (Edge) -> Unit, onDone: (Outcome) -> Unit) {
    if (after == null) {
      Diag.log("drawn: the handle is gone")
      lastBoxes = null
      onDone(Outcome.HandleLost)
      return
    }
    val otherBox = boundsOf(other)
    if (otherBox != null) {
      val movingFirst = startsFirst(after, otherBox)
      lastBoxes = if (movingFirst) after to otherBox else otherBox to after
      // The END is now before the START (or the START after the END): the dragged edge went past the other.
      if (after != before && movingFirst == (edge == Edge.END)) {
        val now = if (edge == Edge.END) Edge.START else Edge.END
        Diag.log("drawn: the edge crossed the other handle — now moving the $now")
        onEdge(now)
      }
    }
    Diag.log("drawn: the box went from $before to $after")
    onDone(if (after != before) Outcome.HandleMoved else Outcome.Moved(0, 0))
  }

  private fun byId(root: AccessibilityNodeInfo, id: String): AccessibilityNodeInfo? =
    runCatching { root.findAccessibilityNodeInfosByViewId(id) }.getOrNull()?.firstOrNull { it.isVisibleToUser }

  private fun boundsOf(node: AccessibilityNodeInfo): Rect? {
    if (!runCatching { node.refresh() }.getOrDefault(false)) return null
    if (!node.isVisibleToUser) return null
    return Rect().also { node.getBoundsInScreen(it) }.takeUnless { it.isEmpty }
  }

  companion object {
    /** The handle views' resource ids, per app: the first and the second handle. */
    private val HANDLE_IDS = mapOf(
      "com.flyersoft.moonreader" to ("com.flyersoft.moonreader:id/dot1" to "com.flyersoft.moonreader:id/dot2"),
      "com.flyersoft.moonreaderp" to ("com.flyersoft.moonreaderp:id/dot1" to "com.flyersoft.moonreaderp:id/dot2"),
    )

    /** How long a lift takes to snap the box onto its caret. */
    private const val SETTLE_MS = 180L

    /** A character step's first reach and its growth per attempt, in dp. */
    private const val CHAR_REACH_DP = 2f

    /** A line step's first reach and its growth per attempt, in dp. */
    private const val LINE_REACH_DP = 6f

    // A snap needs the finger past half a glyph, and the widest there (`w`, 26 px at 320 dpi) needed 16 px, so a step that gets nowhere within this is at the row's end.
    private const val MAX_CHAR_REACH_DP = 12f

    /** How far each drag of a wrap's sweep goes in from the margin, in dp: under half a narrow glyph. */
    private const val SWEEP_DP = 2f

    /** Whether [packageName] draws handles this class can drag. */
    fun knows(packageName: String?): Boolean = packageName in HANDLE_IDS

    /** Whether [command] can be made by dragging a handle until its box moves. */
    fun handles(command: PadCommand): Boolean =
      command.unit == PadCommand.Unit.CHARACTER || command.unit == PadCommand.Unit.LINE

    /** Where to press: the box's centre, which is on the handle's drawing whatever its shape. */
    fun grabPoint(box: Rect): PointF = PointF(box.exactCenterX(), box.exactCenterY())

    fun direction(command: PadCommand): PointF = when (command.unit) {
      PadCommand.Unit.LINE -> PointF(0f, if (command.toRight) 1f else -1f)
      else -> PointF(if (command.toRight) 1f else -1f, 0f)
    }

    /** Attempt [n]'s reach, in px: a little longer each time, so the first lift that moves the box moves it by one. */
    fun reach(command: PadCommand, n: Int, density: Float): Float =
      n * density * if (command.unit == PadCommand.Unit.LINE) LINE_REACH_DP else CHAR_REACH_DP

    /** How far a step may reach before it gives up: several characters, or two lines by the box's height. */
    fun maxReach(command: PadCommand, box: Rect, density: Float): Float =
      if (command.unit == PadCommand.Unit.LINE) box.height() * 1.5f else MAX_CHAR_REACH_DP * density

    /**
     * Whether the handle at [a] comes before the one at [b] in reading order. Boxes on one row are
     * compared by their centres. Lines are much closer than a box is tall (45 px against 116 in Moon+ Reader), so
     * one row is tops within an eighth of a box.
     */
    fun startsFirst(a: Rect, b: Rect): Boolean = startsFirst(Box.of(a), Box.of(b))

    fun startsFirst(a: Box, b: Box): Boolean =
      if (kotlin.math.abs(a.top - b.top) * 8 < minOf(a.height, b.height)) a.centerX <= b.centerX else a.top < b.top

    /** Whether the box has moved, from [before] to [after], the way [command] goes. */
    fun moved(before: Rect, after: Rect, command: PadCommand): Boolean = moved(Box.of(before), Box.of(after), command)

    fun moved(before: Box, after: Box, command: PadCommand): Boolean = when (command.unit) {
      PadCommand.Unit.LINE ->
        if (command.toRight) after.top - before.top >= before.height / 8 else before.top - after.top >= before.height / 8
      // A character step at a row's end goes onto the next row (or the previous one), whatever its column.
      else -> {
        val rows = after.top - before.top
        when {
          kotlin.math.abs(rows) * 8 >= before.height -> (rows > 0) == command.toRight
          command.toRight -> after.centerX > before.centerX
          else -> after.centerX < before.centerX
        }
      }
    }
  }
}

/** A handle's box as plain numbers, so the reasoning about it runs without Android. */
internal data class Box(val left: Int, val top: Int, val right: Int, val bottom: Int) {
  val height: Int get() = bottom - top
  val centerX: Int get() = (left + right) / 2

  companion object {
    fun of(rect: Rect): Box = Box(rect.left, rect.top, rect.right, rect.bottom)
  }
}
