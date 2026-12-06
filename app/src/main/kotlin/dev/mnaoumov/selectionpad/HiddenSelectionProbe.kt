package dev.mnaoumov.selectionpad

import android.graphics.PointF
import android.graphics.Rect
import android.os.Bundle
import android.os.Handler
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Reads a page selection that Chromium hides, by asking where a character traversal would start.
 *
 * Below Android 36.1 a Chromium of 156 or newer announces a page selection from the frame root with
 * no range (`SelectionObserver.chromeHidesSelection`), and from 158 no flag brings the old
 * announcement back. But Chromium seeds a traversal from the selection: `WebContentsAccessibilityImpl.
 * updateMovementAtGranularityFromSelection` (158) asks `GetSelectionAsTextOffsetsForNode` for the
 * accessibility-focused node, and when the selection's FOCUS endpoint resolves into that node, a
 * CHARACTER move starts there. The move's `TYPE_VIEW_TEXT_TRAVERSED_AT_MOVEMENT_GRANULARITY` event
 * carries the character it crossed, so its `fromIndex` (forward) or `toIndex` (backward) is the focus
 * offset. A node that does not hold the focus starts at 0 going forward and at its length going back.
 *
 * What it cannot read: the ANCHOR. `GetSelectionAsTextOffsetsForNode` returns it too, but only into
 * `mSelectionStartIndex`, and no event carries that. A node holding only the anchor is seeded with
 * nothing, so it looks like any other node. So the reader gets `0..focus`, the shape the old event had
 * for a focus whose anchor is in another node. Chrome's handle drag makes the dragged handle the focus
 * (`SelectBetweenCoordinates(base = the fixed handle, extent = the dragged one)`), so after a press the
 * focus is the edge the pad moved.
 *
 * Nothing about the text is read: the event's indices and the node's length, never its characters.
 * The event's content description holds the traversed character, and it is not looked at.
 *
 * The move changes no selection: Chromium's `setSelection` acts only on a focused EDITABLE node.
 * Accessibility focus is cleared again once the probe is done, so no focus box stays on the page.
 */
class HiddenSelectionProbe(private val handler: Handler) {

  /** A focus endpoint found: [node] holds it at [offset]. */
  class Found(val node: AccessibilityNodeInfo, val offset: Int)

  private class Wait(val startedAt: Long, val onEvent: (AccessibilityEvent?) -> Unit)

  private var waiting: Wait? = null

  /** The node this probe last gave accessibility focus, to make sure the next focus resets the traversal. */
  private var lastFocused: AccessibilityNodeInfo? = null

  /** Whether a probe is in flight. */
  var running = false
    private set

  /** Feeds the traversal events. True when the event was the one a probe waits for. */
  fun onEvent(event: AccessibilityEvent): Boolean {
    if (event.eventType != AccessibilityEvent.TYPE_VIEW_TEXT_TRAVERSED_AT_MOVEMENT_GRANULARITY) return false
    val wait = waiting ?: return false
    waiting = null
    wait.onEvent(event)
    return true
  }

  /**
   * Probes [candidates] in order, and answers with the first that holds the focus endpoint, or null.
   * At most [MAX_CANDIDATES] are tried.
   */
  fun probe(candidates: List<AccessibilityNodeInfo>, done: (Found?) -> Unit) {
    if (running) {
      done(null)
      return
    }
    running = true
    val startedAt = SystemClock.uptimeMillis()
    val list = candidates.take(MAX_CANDIDATES)
    fun finish(found: Found?, tried: Int) {
      clearFocus()
      running = false
      Diag.log(
        "hidden: probed $tried of ${list.size} node(s) in ${SystemClock.uptimeMillis() - startedAt}ms -> " +
          (found?.let { "the focus is at ${it.offset} of ${it.node.text?.length ?: -1} in ${describe(it.node)}" } ?: "no node holds it"),
      )
      done(found)
    }
    fun next(index: Int) {
      if (index >= list.size) {
        finish(null, index)
        return
      }
      probeOne(list[index]) { found -> if (found != null) finish(found, index + 1) else next(index + 1) }
    }
    next(0)
  }

  /**
   * One node: focus it, move forward a character, and read where the move started. A start past 0
   * can only be a seed. A start at 0 is a seed only for a focus at 0, which a backward move from a
   * fresh focus tells apart: it has nothing to cross there, while any other node starts at its end.
   */
  private fun probeOne(node: AccessibilityNodeInfo, done: (Found?) -> Unit) {
    val length = node.text?.length ?: 0
    if (length <= 0) {
      done(null)
      return
    }
    move(node, forward = true) { forward ->
      if (forward == null) {
        done(null)
        return@move
      }
      val first = ProbeVerdict.afterForward(forward.from.takeUnless { forward.timedOut })
      if (first is ProbeVerdict.First.Holds) {
        done(Found(node, first.offset))
        return@move
      }
      move(node, forward = false) { back ->
        val offset = back?.let { ProbeVerdict.afterBackward(length, forward.timedOut, it.to.takeUnless { _ -> it.timedOut }) }
        done(offset?.let { Found(node, it) })
      }
    }
  }

  /**
   * The start of the word that ends at [focus] in [node], or null: the anchor a long-press leaves, read
   * without the toolbar. A fresh focus on the node seeds a traversal from the selection's focus (as for
   * [probe]), and a backward WORD move from there crosses the word before it. When that word ends exactly
   * at the focus, the focus is on a word's end, and its start is where a long-press on that word put the
   * anchor. A focus inside a word or after a space crosses a word that ends elsewhere, so nothing is read.
   * [SelectionDriver.noteHiddenSelection] says when the answer is used.
   */
  fun wordStartBefore(node: AccessibilityNodeInfo, focus: Int, done: (Int?) -> Unit) {
    if (running || focus <= 0) {
      done(null)
      return
    }
    running = true
    val startedAt = SystemClock.uptimeMillis()
    move(node, forward = false, granularity = AccessibilityNodeInfo.MOVEMENT_GRANULARITY_WORD) { back ->
      clearFocus()
      running = false
      val crossed = back?.takeUnless { it.timedOut }
      val start = crossed?.let { WordVerdict.startEndingAt(focus, it.from, it.to) }
      Diag.log(
        "hidden: word move back from $focus in ${SystemClock.uptimeMillis() - startedAt}ms -> " +
          (crossed?.let { "crossed ${it.from}..${it.to}" } ?: "nothing") +
          (start?.let { ", a word ending at the focus: its start is $it" } ?: ", no word ends at the focus"),
      )
      done(start)
    }
  }

  private class Traversed(val from: Int, val to: Int, val timedOut: Boolean)

  /**
   * Focuses [node] afresh and moves one character. Null when the node would not take focus.
   *
   * Re-focusing the node that already has it is a no-op, and focusing back the node that last had it
   * "restores" the old traversal instead of seeding a new one (`moveAccessibilityFocusToId`). So a
   * node focused last time is first passed over by focusing its parent.
   */
  private fun move(
    node: AccessibilityNodeInfo,
    forward: Boolean,
    granularity: Int = AccessibilityNodeInfo.MOVEMENT_GRANULARITY_CHARACTER,
    done: (Traversed?) -> Unit,
  ) {
    if (lastFocused == node) {
      val decoy = node.parent
      if (decoy == null || !perform(decoy, AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS)) {
        done(null)
        return
      }
      lastFocused = decoy
    }
    if (!perform(node, AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS)) {
      done(null)
      return
    }
    lastFocused = node
    val args = Bundle().apply {
      putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_MOVEMENT_GRANULARITY_INT, granularity)
      putBoolean(AccessibilityNodeInfo.ACTION_ARGUMENT_EXTEND_SELECTION_BOOLEAN, true)
    }
    val action =
      if (forward) AccessibilityNodeInfo.ACTION_NEXT_AT_MOVEMENT_GRANULARITY else AccessibilityNodeInfo.ACTION_PREVIOUS_AT_MOVEMENT_GRANULARITY
    val wait = Wait(SystemClock.uptimeMillis()) { event ->
      done(event?.let { Traversed(it.fromIndex, it.toIndex, false) } ?: Traversed(-1, -1, true))
    }
    waiting = wait
    // A refused move sends nothing, so it reads as the time-out, which is what a move with nothing to cross does too.
    runCatching { node.performAction(action, args) }
    handler.postDelayed({
      if (waiting === wait) {
        waiting = null
        wait.onEvent(null)
      }
    }, EVENT_WAIT_MS)
  }

  private fun clearFocus() {
    lastFocused?.let { perform(it, AccessibilityNodeInfo.ACTION_CLEAR_ACCESSIBILITY_FOCUS) }
  }

  private fun perform(node: AccessibilityNodeInfo, action: Int): Boolean =
    runCatching { node.performAction(action) }.getOrDefault(false)

  companion object {
    /** How long a move's event is waited for. The rig's WebView answered within a frame or two. */
    const val EVENT_WAIT_MS = 250L

    /** How many nodes one probe tries. */
    const val MAX_CANDIDATES = 12

    /** How many text leaves a candidate walk looks at, so a long page cannot stall a press. */
    private const val MAX_LEAVES = 400

    private const val MAX_DEPTH = 60

    private fun describe(node: AccessibilityNodeInfo): String =
      "${node.className?.toString()?.substringAfterLast('.')} at ${Rect().also { node.getBoundsInScreen(it) }}"

    /**
     * Page text leaves under [root] that are on screen, nearest [near] first, with [first] (the node
     * the focus was last found in) ahead of them all. Lengths and boxes only.
     */
    fun candidates(
      root: AccessibilityNodeInfo,
      near: PointF?,
      first: AccessibilityNodeInfo?,
      screen: Rect,
    ): List<AccessibilityNodeInfo> {
      val leaves = ArrayList<Pair<AccessibilityNodeInfo, Rect>>()
      fun walk(node: AccessibilityNodeInfo, depth: Int) {
        if (depth > MAX_DEPTH || leaves.size >= MAX_LEAVES) return
        val count = node.childCount
        if (count == 0) {
          if ((node.text?.length ?: 0) > 0 && !node.isEditable && SelectionObserver.isBlink(node)) {
            val box = Rect().also { node.getBoundsInScreen(it) }
            if (!box.isEmpty && Rect.intersects(box, screen)) leaves.add(node to box)
          }
          return
        }
        for (i in 0 until count) node.getChild(i)?.let { walk(it, depth + 1) }
      }
      walk(root, 0)
      val sorted = if (near == null) leaves.map { it.first } else leaves.sortedBy { (_, box) -> distance(box, near) }.map { it.first }
      val head = first?.takeIf { f -> (f.text?.length ?: 0) > 0 && runCatching { f.refresh() }.getOrDefault(false) }
      return if (head == null) sorted else listOf(head) + sorted.filter { it != head }
    }

    /** The distance from [point] to [box], 0 inside it; vertical distance counts double, rows matter more. */
    fun distance(box: Rect, point: PointF): Float {
      val dx = maxOf(box.left - point.x, 0f, point.x - box.right)
      val dy = maxOf(box.top - point.y, 0f, point.y - box.bottom)
      return dx + 2 * dy
    }
  }
}

/**
 * What a node's traversal answers say about the hidden focus, kept free of Android types so it can be
 * tested. See [HiddenSelectionProbe]: a node holding the focus at `f` moves forward from `f` and back
 * to `f`; any other node moves forward from 0 and back to its length.
 */
internal object ProbeVerdict {

  sealed interface First {
    /** The node holds the focus here. */
    data class Holds(val offset: Int) : First

    /** The forward move cannot tell: ask backward. */
    data object AskBackward : First
  }

  /** After the forward move, which started at [from], or sent nothing (null). */
  fun afterForward(from: Int?): First =
    if (from != null && from > 0) First.Holds(from) else First.AskBackward

  /**
   * After the backward move from a fresh focus, which ended at [to], or sent nothing (null). The
   * forward move [forwardSilent] sent nothing, or started at 0. Returns the focus offset, or null when
   * the node does not hold it.
   *
   * - Forward started at 0 and backward had nothing to cross: the focus is at 0.
   * - Forward had nothing to cross and backward ended at the node's end: the focus is at its end.
   * - Anything else is a node without the focus: forward from 0 and back to its end.
   */
  fun afterBackward(length: Int, forwardSilent: Boolean, to: Int?): Int? = when {
    !forwardSilent && to == null -> 0
    forwardSilent && to == length -> length
    else -> null
  }
}

/** What a backward WORD move from a hidden focus says about a long-press's anchor: see [HiddenSelectionProbe.wordStartBefore]. */
internal object WordVerdict {
  /** The crossed word's start when it ends at [focus] and has a length, else null. */
  fun startEndingAt(focus: Int, from: Int, to: Int): Int? = from.takeIf { to == focus && from in 0 until focus }
}

/**
 * Whether a selection from [anchorX] to [focusX] (an END focus) could have put the selection toolbar
 * at [toolbarLeft]..[toolbarRight], held in from a screen side. A toolbar centres on its selection
 * unless that would cross a side, where it is held in; so held from the right, it sits left of where
 * it would have been, and the selection's centre is at or right of the toolbar's. From the left, the
 * mirror image. [slack] absorbs the toolbar's few pixels of offset from the selection's true centre.
 */
internal object PushedToolbarFit {
  fun fits(anchorX: Float, focusX: Float, toolbarLeft: Float, toolbarRight: Float, slack: Float, pushedFromLeft: Boolean): Boolean {
    if (anchorX >= focusX) return false
    val centre = (anchorX + focusX) / 2
    val toolbarCentre = (toolbarLeft + toolbarRight) / 2
    return if (pushedFromLeft) centre <= toolbarCentre + slack else centre >= toolbarCentre - slack
  }
}
