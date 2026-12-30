package dev.mnaoumov.selectionpad

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.InputMethod
import android.os.Bundle
import android.os.Handler
import android.os.SystemClock
import android.view.KeyEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.inputmethod.EditorInfo

/**
 * The selection in a focused text field, moved by sending the field the keys a desktop keyboard would:
 * Shift with an arrow for a character or a line, Ctrl+Shift with an arrow for a word, Shift+Page Up or
 * Down for a page, Ctrl+Shift+Home or End for the field's start or end (Android 13 and newer).
 *
 * Android 13 lets an accessibility service act as an input method beside the keyboard
 * (`flagInputMethodEditor`, [AccessibilityService.getInputMethod]): it gets the focused field's input
 * connection, and through it can send keys. The field then moves its own selection by its own rules, so a
 * word, a line and a page are the field's, exactly as a hardware keyboard gets them, with no handle to aim
 * at and no text read. The field reports each new selection back ([Input.onUpdateSelection]), and that is
 * the range the pad goes by, where an accessibility node can go on reporting the range from before.
 *
 * Only keys and the selection's offsets pass through here. The connection could also read the field's text
 * ([android.view.inputmethod.InputConnection.getSurroundingText]) or type into it, and nothing here does
 * either: [Input.send] sends only the keys [keyFor] names, and none of them changes the text.
 *
 * Measured on the rig (docs/agents/text-fields.md, *Text fields by keys*).
 */
class FieldKeys(private val handler: Handler) {

  /** The input method the service creates, or null below Android 13 or before the system has created it. */
  var input: Input? = null
    set(value) {
      field = value
      value?.onChanged = ::onFieldChanged
    }

  /**
   * Called when the field holds a selection this class did not make: a new input session, or a report
   * whose two ends both moved while no step was running. That is a new selection, made by touch or by the
   * app, and like one in page text it moves its END first (`SelectionDriver`).
   */
  var onNewSelection: (() -> Unit)? = null

  /** Whether a step is running, so the reports it causes are not taken for a new selection. */
  private var stepping = false

  private fun onFieldChanged(old: Reported?, new: Reported?, newSession: Boolean) {
    if (stepping || new == null || new.low == new.high) return
    if (newSession || old == null || (old.low != new.low && old.high != new.high)) {
      focusAt = null
      onNewSelection?.invoke()
    }
  }

  /** A step's keys, for the field's own selection to move by. */
  data class Keys(val code: Int, val meta: Int)

  /**
   * The field's selection as it last reported it. Chrome reports it low end first whichever way it runs
   * (measured 2026-12-04, Chrome 145: a selection whose focus was its start still came as `6..63`), so this
   * says nothing about which end the focus is: [focusAt] keeps that.
   */
  data class Reported(val low: Int, val high: Int, val atMs: Long)

  /** The accessibility input method. The system calls it when input starts in a field, when its selection changes, and when input ends. */
  @android.annotation.TargetApi(33)
  class Input(service: AccessibilityService) : InputMethod(service) {

    /** The field's selection as it last reported it, or null while no input session is open. */
    @Volatile
    var reported: Reported? = null
      private set

    /** The package of the field input started in. */
    @Volatile
    var packageName: String? = null
      private set

    /** Counts input sessions, so a focus this class set in one field is not taken for another's. */
    @Volatile
    var session = 0
      private set

    /** Told every change of [reported], and whether it opened a new input session. */
    var onChanged: ((old: Reported?, new: Reported?, newSession: Boolean) -> Unit)? = null

    override fun onStartInput(attribute: EditorInfo, restarting: Boolean) {
      if (!restarting) session++
      packageName = attribute.packageName
      val old = reported
      reported = report(attribute.initialSelStart, attribute.initialSelEnd)
      onChanged?.invoke(old, reported, !restarting)
      Diag.log("keys: input started in ${attribute.packageName} at ${attribute.initialSelStart}..${attribute.initialSelEnd}, restarting=$restarting")
    }

    override fun onFinishInput() {
      Diag.log("keys: input finished in $packageName")
      reported = null
      packageName = null
    }

    override fun onUpdateSelection(
      oldSelStart: Int, oldSelEnd: Int, newSelStart: Int, newSelEnd: Int, candidatesStart: Int, candidatesEnd: Int,
    ) {
      val old = reported
      reported = report(newSelStart, newSelEnd)
      onChanged?.invoke(old, reported, false)
    }

    private fun report(start: Int, end: Int): Reported? =
      if (start < 0 || end < 0) null else Reported(minOf(start, end), maxOf(start, end), SystemClock.uptimeMillis())

    /** Whether keys can be sent into a field of [fieldPackage] now. */
    fun connectedTo(fieldPackage: String?): Boolean =
      currentInputStarted && currentInputConnection != null && fieldPackage != null && fieldPackage == packageName

    /** Asks the field for the selection [anchor]..[focus], in the offsets it reports ([Reported]), with the focus last. */
    fun select(anchor: Int, focus: Int): Boolean {
      val connection = currentInputConnection ?: return false
      connection.setSelection(anchor, focus)
      return true
    }

    /**
     * Sends [keys] into the field as a keyboard does: each modifier down, the key down and up, each
     * modifier up. The modifiers' own keys are needed, not only their bits in the key's meta state: an
     * Android `TextView` extends its selection only while Shift is held in its text's meta state
     * (`ArrowKeyMovementMethod.isSelecting`), which a Shift key sets, and Chrome's address bar moved a caret
     * on a bare Shift+arrow (measured 2026-12-04).
     */
    fun send(keys: Keys): Boolean {
      val connection = currentInputConnection ?: return false
      val downTime = SystemClock.uptimeMillis()
      val modifiers = modifierKeys(keys.meta)
      var meta = 0
      fun key(action: Int, code: Int) =
        connection.sendKeyEvent(KeyEvent(downTime, SystemClock.uptimeMillis(), action, code, 0, meta))
      for ((code, bits) in modifiers) {
        meta = meta or bits
        key(KeyEvent.ACTION_DOWN, code)
      }
      key(KeyEvent.ACTION_DOWN, keys.code)
      key(KeyEvent.ACTION_UP, keys.code)
      for ((code, bits) in modifiers.reversed()) {
        meta = meta and bits.inv()
        key(KeyEvent.ACTION_UP, code)
      }
      return true
    }
  }

  /** Where this class last left the field's focus, in which input session, so the next step need not set it again. */
  private data class FocusAt(val session: Int, val range: TextField.Range, val focus: Int)

  private var focusAt: FocusAt? = null

  /** Whether a field of [packageName] can be moved by keys now: Android 13+, and an input session open in that package. */
  fun available(packageName: String?): Boolean =
    android.os.Build.VERSION.SDK_INT >= 33 && input?.connectedTo(packageName) == true

  /** When the field last reported its selection, in [SystemClock.uptimeMillis], or null. */
  fun reportedAtMs(): Long? = if (android.os.Build.VERSION.SDK_INT < 33) null else input?.reported?.atMs

  /** The field's selection as it last reported it through the input connection, or null. */
  fun range(): TextField.Range? {
    if (android.os.Build.VERSION.SDK_INT < 33) return null
    val reported = input?.reported ?: return null
    return TextField.Range(reported.low, reported.high)
  }

  /**
   * One step of [edge] by [command]'s keys, from [before]. [done] gets the outcome, the field's new range,
   * or null where nothing was sent, and the edge that moves next: the other one once a step went past the anchor.
   *
   * A key moves the selection's FOCUS, the end last moved, and nothing the field reports says which end
   * that is. A long-press leaves it at the end, but a handle dragged by hand can leave it at the start. So
   * unless this class put the focus on [edge] itself, by the step before, the field is first asked for the
   * same range with [edge] last ([orient]), and the keys follow.
   */
  @android.annotation.TargetApi(33)
  fun step(field: AccessibilityNodeInfo?, before: TextField.Range, command: PadCommand, edge: Edge, done: (Outcome, TextField.Range?, Edge) -> Unit) {
    stepping = true
    stepped = Stepped(field, lengthOf(field))
    var next = edge
    val onDone = { outcome: Outcome, after: TextField.Range? ->
      // A report can trail the step, so it is still the step's for a moment.
      handler.postDelayed({ stepping = false }, SETTLE_MS * 2)
      done(outcome, after, next)
    }
    val onEdge = { edgeNow: Edge -> next = edgeNow }
    val input = input ?: return onDone(Outcome.TextField, null)
    if (command.unit == PadCommand.Unit.CHARACTER && TextField.target(before, Int.MAX_VALUE, command, edge) == TextField.Target.Refused(Outcome.AtFloor)) {
      return onDone(Outcome.AtFloor, null)
    }
    if (field != null && mayCollapse(field, command, edge)) {
      atFieldEdge(input, field, before, command, edge) { atEdge, range ->
        when {
          range == null -> onDone(Outcome.TextField, null)
          atEdge -> onDone(Outcome.AtDocumentEdge, range)
          else -> move(input, field, range, command, edge, onEdge, onDone)
        }
      }
      return
    }
    move(input, field, before, command, edge, onEdge, onDone)
  }

  /** Puts the focus on [edge] where it may not be, and sends [command]'s keys. */
  @android.annotation.TargetApi(33)
  private fun move(
    input: Input, field: AccessibilityNodeInfo?, before: TextField.Range, command: PadCommand, edge: Edge,
    onEdge: (Edge) -> Unit, onDone: (Outcome, TextField.Range?) -> Unit,
  ) {
    val moving = if (edge == Edge.END) before.high else before.low
    val anchor = if (edge == Edge.END) before.low else before.high
    val known = focusAt
    if (known != null && known.session == input.session && known.range == before && known.focus == moving) {
      send(input, command, edge, before, moving, anchor, repeat = 0, onEdge, onDone)
      return
    }
    if (!orient(input, field, edge, anchor, moving)) return onDone(Outcome.TextField, null)
    val session = input.session
    // The action and the keys reach the page by different routes, so the keys wait for the action to land.
    handler.postDelayed({
      if (input.session != session || !input.currentInputStarted) {
        Diag.log("  keys: the field ended its input session when asked to turn the selection round")
        onDone(Outcome.TextField, null)
        return@postDelayed
      }
      send(input, command, edge, before, moving, anchor, repeat = 0, onEdge, onDone)
    }, ORIENT_MS)
  }

  /**
   * Whether [command] sends [edge] to the field's far end while the anchor is at the end of the text the
   * node holds, so the step may leave a caret with nothing past it. The node cannot say more: an editor that
   * keeps only the text near the screen in the page ends its text at the anchor's line too ([edgeAfter]), and
   * counts a last empty line as text past the last caret (Obsidian 1.16.2: the END at 627 of 629). So a few
   * characters left still ask: asking costs two keys, and not asking could cost the selection.
   */
  private fun mayCollapse(field: AccessibilityNodeInfo, command: PadCommand, edge: Edge): Boolean {
    if (command.unit != PadCommand.Unit.DOCUMENT || command.toRight == (edge == Edge.END)) return false
    val length = lengthOf(field) ?: return false
    return if (command.toRight) maxOf(field.textSelectionStart, field.textSelectionEnd) >= length - EDGE_SLACK
    else minOf(field.textSelectionStart, field.textSelectionEnd) in 0..EDGE_SLACK
  }

  /**
   * Asks whether the anchor is already at the field's end in [command]'s direction, by stepping the anchor one
   * character that way: where it moves it is put back. Sending [edge] there first would leave a caret, and the
   * old range could then not be asked for again in an editor that counts from another place after the scroll
   * (measured 2026-12-30, Obsidian 1.16.2: the END came back ten lines above the note's end).
   */
  @android.annotation.TargetApi(33)
  private fun atFieldEdge(
    input: Input, field: AccessibilityNodeInfo, before: TextField.Range, command: PadCommand, edge: Edge,
    then: (atEdge: Boolean, range: TextField.Range?) -> Unit,
  ) {
    val other = if (edge == Edge.END) Edge.START else Edge.END
    val anchor = if (edge == Edge.END) before.low else before.high
    val moving = if (edge == Edge.END) before.high else before.low
    focusAt = null
    if (!orient(input, field, other, moving, anchor)) return then(false, null)
    fun press(step: PadCommand, landed: (Reported?) -> Unit) {
      val previous = input.reported
      if (input.send(keyFor(step))) awaitMove(input, previous, SystemClock.uptimeMillis(), landed) else then(false, null)
    }
    handler.postDelayed({
      press(if (command.toRight) PadCommand.CHAR_RIGHT else PadCommand.CHAR_LEFT) { out ->
        if (out == null) {
          Diag.log("  keys: the anchor is at the field's own edge already — nothing to select past it")
          then(true, input.reported?.let { TextField.Range(it.low, it.high) } ?: before)
          return@press
        }
        press(if (command.toRight) PadCommand.CHAR_LEFT else PadCommand.CHAR_RIGHT) { back ->
          then(false, back?.let { TextField.Range(it.low, it.high) })
        }
      }
    }, ORIENT_MS)
  }

  /** The field the running step moves, and the length of its text before the step: no text is kept. */
  private class Stepped(val node: AccessibilityNodeInfo?, val length: Int?)

  private var stepped = Stepped(null, null)

  private fun lengthOf(node: AccessibilityNodeInfo?): Int? =
    node?.takeIf { runCatching { it.refresh() }.getOrDefault(false) }?.text?.length

  /**
   * Asks the field for its selection with the [edge] end last, so that is the focus the keys move.
   *
   * By the field's accessibility node where one is found, in the node's own offsets: those follow every key
   * step, and Chrome counts a paragraph break in a `contenteditable` block once there where the input
   * connection counts it twice (measured 2026-12-04, Chrome 145: the node said `8..52` where the
   * connection said `8..54`), so the connection's offsets cannot go to the node. Through the input
   * connection only where no node is found, because a backward `setSelection` across two paragraphs of such
   * a block ended Chrome's input session, 2 runs of 2, where within one paragraph it worked.
   */
  @android.annotation.TargetApi(33)
  private fun orient(input: Input, field: AccessibilityNodeInfo?, edge: Edge, anchor: Int, moving: Int): Boolean {
    val node = field?.takeIf { runCatching { it.refresh() }.getOrDefault(false) }
    val nodeLow = node?.let { minOf(it.textSelectionStart, it.textSelectionEnd) } ?: -1
    val nodeHigh = node?.let { maxOf(it.textSelectionStart, it.textSelectionEnd) } ?: -1
    if (node != null && nodeLow >= 0 && nodeLow < nodeHigh) {
      val arguments = Bundle().apply {
        putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, if (edge == Edge.END) nodeLow else nodeHigh)
        putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, if (edge == Edge.END) nodeHigh else nodeLow)
      }
      val accepted = node.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, arguments)
      Diag.log("  keys: the focus may not be the $edge — asked the field's node for its $nodeLow..$nodeHigh with the $edge last -> accepted=$accepted")
      // Chrome's address bar refuses the action (measured 2026-12-04, Chrome 145), and takes the connection's.
      if (accepted) return true
    }
    val accepted = input.select(anchor, moving)
    Diag.log("  keys: the focus may not be the $edge — asked the input connection for $anchor..$moving -> accepted=$accepted")
    return accepted
  }

  @android.annotation.TargetApi(33)
  private fun send(
    input: Input, command: PadCommand, edge: Edge, before: TextField.Range, moving: Int, anchor: Int,
    repeat: Int, onEdge: (Edge) -> Unit, onDone: (Outcome, TextField.Range?) -> Unit,
  ) {
    val keys = keyFor(command)
    val previous = input.reported
    val sent = input.send(keys)
    Diag.log("  keys: sent ${KeyEvent.keyCodeToString(keys.code)} meta=0x${keys.meta.toString(16)} -> $sent")
    if (!sent) return onDone(Outcome.TextField, null)
    awaitMove(input, previous, SystemClock.uptimeMillis()) { after ->
      if (repeat > 0 && (after == null || after.low == after.high)) {
        // The first press left a caret on the anchor and nothing lies past it, so the selection is put back.
        restore(input, before)
        onDone(Outcome.AtDocumentEdge, before)
        return@awaitMove
      }
      if (after == null) {
        Diag.log("  keys: the field reported no new selection")
        focusAt = FocusAt(input.session, before, moving)
        val growing = command.toRight == (edge == Edge.END)
        onDone(if (growing) Outcome.AtDocumentEdge else Outcome.Moved(moving, moving), before)
        return@awaitMove
      }
      val range = TextField.Range(after.low, after.high)
      /*
       * A step that lands exactly on the anchor leaves a caret, which the pad cannot step from: a desktop
       * keyboard's next press would carry on past it, so this press does that itself, once.
       */
      if (range.isEmpty() && repeat == 0) {
        Diag.log("  keys: the step stopped on the anchor at ${range.low} — pressing once more, past it")
        send(input, command, edge, before, moving, anchor, repeat = 1, onEdge, onDone)
        return@awaitMove
      }

      val length = lengthOf(stepped.node)
      val order = stepped.node?.let { TextField.Range(it.textSelectionStart, it.textSelectionEnd) }
      val edgeNow = edgeAfter(range, anchor, edge, command, order)
      val focus = if (edgeNow == Edge.END) range.high else range.low
      focusAt = FocusAt(input.session, range, focus)
      onEdge(edgeNow)
      val counted = countable(range, anchor, stepped.length, length)
      if (!counted) Diag.log("  keys: the field counts from another place now (anchor $anchor, text ${stepped.length} -> $length, node $order) — moving the $edgeNow, with no count")
      onDone(if (counted) Outcome.Moved(moving, focus) else Outcome.HandleMoved, range)
    }
  }

  /**
   * Asks the field for [before] again, low end first: a backward `setSelection` can end Chrome's input
   * session (see [orient]), so the focus is left at the end and the next step turns it round if it must.
   */
  @android.annotation.TargetApi(33)
  private fun restore(input: Input, before: TextField.Range) {
    val restored = input.select(before.low, before.high)
    Diag.log("  keys: nothing past the anchor — asked for ${before.low}..${before.high} back -> $restored")
    focusAt = null
  }

  @android.annotation.TargetApi(33)
  private fun awaitMove(input: Input, previous: Reported?, startedAt: Long, then: (Reported?) -> Unit) {
    val now = input.reported
    if (now != null && (previous == null || now.low != previous.low || now.high != previous.high)) {
      // A step can be reported in parts: wait until the reports stop.
      handler.postDelayed({
        val settled = input.reported
        if (settled == now) then(now) else awaitMove(input, now, SystemClock.uptimeMillis(), then)
      }, SETTLE_MS)
      return
    }
    if (SystemClock.uptimeMillis() - startedAt >= MOVE_MS) {
      then(null)
      return
    }
    handler.postDelayed({ awaitMove(input, previous, startedAt, then) }, POLL_MS)
  }

  companion object {
    private const val POLL_MS = 20L
    private const val ORIENT_MS = 150L
    private const val MOVE_MS = 600L
    private const val SETTLE_MS = 60L

    /** How many characters may lie past an anchor that could still be at the field's own edge. */
    private const val EDGE_SLACK = 8

    private const val SHIFT = KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_LEFT_ON
    private const val CTRL = KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON

    /** The desktop keys for [command]: a word and the field's ends hold Ctrl, and every step holds Shift. */
    fun keyFor(command: PadCommand): Keys = when (command) {
      PadCommand.CHAR_LEFT -> Keys(KeyEvent.KEYCODE_DPAD_LEFT, SHIFT)
      PadCommand.CHAR_RIGHT -> Keys(KeyEvent.KEYCODE_DPAD_RIGHT, SHIFT)
      PadCommand.WORD_LEFT -> Keys(KeyEvent.KEYCODE_DPAD_LEFT, SHIFT or CTRL)
      PadCommand.WORD_RIGHT -> Keys(KeyEvent.KEYCODE_DPAD_RIGHT, SHIFT or CTRL)
      PadCommand.LINE_UP -> Keys(KeyEvent.KEYCODE_DPAD_UP, SHIFT)
      PadCommand.LINE_DOWN -> Keys(KeyEvent.KEYCODE_DPAD_DOWN, SHIFT)
      PadCommand.PAGE_UP -> Keys(KeyEvent.KEYCODE_PAGE_UP, SHIFT)
      PadCommand.PAGE_DOWN -> Keys(KeyEvent.KEYCODE_PAGE_DOWN, SHIFT)
      PadCommand.DOC_START -> Keys(KeyEvent.KEYCODE_MOVE_HOME, SHIFT or CTRL)
      PadCommand.DOC_END -> Keys(KeyEvent.KEYCODE_MOVE_END, SHIFT or CTRL)
    }

    /** The modifier keys [meta] holds, Shift first, each with the meta bits it sets. */
    fun modifierKeys(meta: Int): List<Pair<Int, Int>> = buildList {
      if (meta and KeyEvent.META_SHIFT_ON != 0) add(KeyEvent.KEYCODE_SHIFT_LEFT to SHIFT)
      if (meta and KeyEvent.META_CTRL_ON != 0) add(KeyEvent.KEYCODE_CTRL_LEFT to CTRL)
    }

    /**
     * Which edge of [range] a step of [edge] left as the focus: the one that is not the [anchor], which a key never moves.
     *
     * An editor that keeps only the text near the screen in the page (CodeMirror, so Obsidian) counts its
     * offsets from another place once a step scrolls it, and then neither end is where the anchor was. The
     * field's node still says it by its [order]: it gives its range anchor first, focus last, where the input
     * connection gives it low end first (measured 2026-12-30, Obsidian 1.16.2 on WebView 158: `58..0` against
     * `0..59`). With no node, a step to the field's start or end says it by itself, and any other keeps [edge].
     */
    fun edgeAfter(range: TextField.Range, anchor: Int, edge: Edge, command: PadCommand, order: TextField.Range?): Edge = when {
      range.low == anchor -> Edge.END
      range.high == anchor -> Edge.START
      order != null && order.low >= 0 && order.high >= 0 && order.low != order.high -> if (order.low < order.high) Edge.END else Edge.START
      command == PadCommand.DOC_END -> Edge.END
      command == PadCommand.DOC_START -> Edge.START
      else -> edge
    }

    /**
     * Whether the offsets before and after a step can be subtracted: the [anchor] is where it was, and the
     * field's text is as long as it was ([edgeAfter] says why it might not be). A character step counts from
     * another place too, where the edge it moves was off screen and the step scrolled to it.
     */
    fun countable(range: TextField.Range, anchor: Int, lengthBefore: Int?, lengthAfter: Int?): Boolean =
      (range.low == anchor || range.high == anchor) && lengthBefore == lengthAfter
  }
}
