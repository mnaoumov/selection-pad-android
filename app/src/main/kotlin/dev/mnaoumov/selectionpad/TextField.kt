package dev.mnaoumov.selectionpad

import android.os.Bundle
import android.os.Handler
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo

/**
 * The selection in a text field of a web page (Chrome's, or an app's WebView), moved by asking the
 * field for it (`ACTION_SET_SELECTION`) rather than by dragging a handle.
 *
 * A tester met `lost the handle` in Obsidian's editor (2026-11-21). Its CodeMirror editor is one
 * editable node holding the whole note, the platform will not measure its characters, and the handles
 * go as soon as anything but a drag moves the selection, so no handle can be aimed at. But an editable
 * Blink node obeys the selection action, which page text never does, and it needs no handle.
 *
 * Only offsets go through here, never the text, so only a character step works: a word, a line or a
 * page needs the text or its layout. The field's end does not work either. Obsidian accepted the ask
 * for it and did not move, and nothing here can see that (see [range]).
 *
 * On Android 13 and newer [FieldKeys] takes a field first wherever its input session is open to the
 * service, and moves it by keys at every step size. This is what is left below Android 13, and where a
 * field has no input session.
 */
class TextField(private val handler: Handler) {

  data class Range(val low: Int, val high: Int) {
    fun isEmpty(): Boolean = low == high
  }

  /** What the field was last asked for, and the stale range it went on reporting. */
  private class Asked(val node: AccessibilityNodeInfo, val range: Range, val reported: Range, val atMs: Long)

  private var asked: Asked? = null

  /**
   * The range in [node], or null when it has none.
   *
   * Chrome keeps answering `refresh()` with the range from before our action, for as long as nothing
   * but the action has touched the field (measured 2026-12-03, Obsidian 1.15.1 on WebView 158: 4
   * asks, all obeyed on screen, none ever reported). A touch makes it report the truth again, and a
   * touch on the selection or a new one also brings the toolbar back ([toolbarUp]).
   */
  fun range(node: AccessibilityNodeInfo, toolbarUp: Boolean): Range? {
    if (!runCatching { node.refresh() }.getOrDefault(false)) return null
    val from = node.textSelectionStart
    val to = node.textSelectionEnd
    if (from < 0 || to < 0) return null
    val reported = Range(minOf(from, to), maxOf(from, to))
    val last = asked?.takeIf { it.node == node } ?: return reported
    val sinceMs = SystemClock.uptimeMillis() - last.atMs
    Diag.log("  field: reports $reported, asked for ${last.range} when it reported ${last.reported}, ${sinceMs}ms ago")
    return believe(reported, last.reported, last.range, toolbarUp, sinceMs)
  }

  /** One step of [edge] in [node], from [before], the range [range] gave. */
  fun step(node: AccessibilityNodeInfo, before: Range, command: PadCommand, edge: Edge, onDone: (Outcome) -> Unit) {
    val moving = if (edge == Edge.END) before.high else before.low
    val to = when (val target = target(before, node.text?.length ?: 0, command, edge)) {
      is Target.Refused -> {
        onDone(target.outcome)
        return
      }
      is Target.At -> target.offset
    }
    val anchor = if (edge == Edge.END) before.low else before.high
    val reported = Range(
      minOf(node.textSelectionStart, node.textSelectionEnd),
      maxOf(node.textSelectionStart, node.textSelectionEnd),
    )
    val arguments = Bundle().apply {
      // The moving edge goes last, so the page follows it as it would the focus of a real selection.
      putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, anchor)
      putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, to)
    }
    val accepted = node.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, arguments)
    Diag.log("  field: asked for $anchor..$to -> accepted=$accepted")
    if (!accepted) {
      onDone(Outcome.TextField)
      return
    }
    asked = Asked(node, Range(minOf(anchor, to), maxOf(anchor, to)), reported, SystemClock.uptimeMillis())
    handler.postDelayed({ onDone(Outcome.Moved(moving, to)) }, STEP_MS)
  }

  sealed interface Target {
    data class At(val offset: Int) : Target
    data class Refused(val outcome: Outcome) : Target
  }

  companion object {
    /** Lets the page draw the step, and paces a repeating run. */
    private const val STEP_MS = 120L

    /** How long the toolbar can stay in the window list after our action took it down. */
    private const val TOOLBAR_LINGER_MS = 600L

    /** Whether the field can be asked for [command]'s step. */
    fun handles(command: PadCommand): Boolean = command.unit == PadCommand.Unit.CHARACTER

    /** Whether the range is the [reported] one, or still the [asked] one the field has not reported: see [range]. */
    fun believe(reported: Range, reportedWhenAsked: Range, asked: Range, toolbarUp: Boolean, sinceMs: Long): Range =
      if (reported != reportedWhenAsked || (toolbarUp && sinceMs > TOOLBAR_LINGER_MS)) reported else asked

    /**
     * Where [edge] goes for a character step. It never reaches the other edge, because an empty selection is one the pad
     * can no longer step.
     */
    fun target(range: Range, length: Int, command: PadCommand, edge: Edge): Target {
      val moving = if (edge == Edge.END) range.high else range.low
      val growing = command.toRight == (edge == Edge.END)
      val limit = when {
        growing -> if (edge == Edge.END) length else 0
        edge == Edge.END -> range.low + 1
        else -> range.high - 1
      }
      if (moving == limit) return Target.Refused(if (growing) Outcome.AtDocumentEdge else Outcome.AtFloor)
      return Target.At(if (command.toRight) moving + 1 else moving - 1)
    }
  }
}