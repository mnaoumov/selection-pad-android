package dev.mnaoumov.selectionpad

import android.content.Context
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Region
import android.os.Build
import android.os.SystemClock
import android.text.Spannable
import android.text.SpannableString
import android.text.style.RelativeSizeSpan
import android.util.TypedValue
import android.view.Choreographer
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/** Where the pad lives. */
enum class PadMode {
  /** A block the user drags anywhere. Good for reaching around content. */
  FLOATING,

  /**
   * Pinned to the bottom edge, full width, in a compact two-row layout — where a keyboard would be.
   *
   * Note what this does NOT do: the app underneath is not reflowed, and cannot be. Only an
   * `InputMethodService` pushes another app's content aside, and an IME is exactly what this cannot
   * be, since it is only ever shown for an editable field and so could never appear over a browser
   * page. Docking therefore buys predictability — the pad sits out of the reading area instead of
   * over the middle of it — not extra room.
   */
  DOCKED,
}

/**
 * The floating pad.
 *
 * A `TYPE_ACCESSIBILITY_OVERLAY` window added through `WindowManager.addView` — the window type an
 * accessibility service is entitled to, which needs **no `SYSTEM_ALERT_WINDOW`**, so the app still
 * asks for no window permission. (`attachAccessibilityOverlayToDisplay` looks like the modern
 * answer and is not: it takes a `SurfaceControl`, and `SurfaceControlViewHost.setView` with a null
 * host token is refused outright.)
 */
class Pad(
  private val context: Context,
  private val windowManager: WindowManager,
  /** A short press, ended. One step. */
  private val onTap: (PadCommand) -> kotlin.Unit,
  /** A long press, ended. Step until something stops it. */
  private val onRepeat: (PadCommand) -> kotlin.Unit,
  /**
   * Stop a run, or a press in flight. True if there was one, in which case the touch that asked is
   * consumed whole so it steps nothing.
   */
  private val onStopRepeat: () -> Boolean,
  private val onSwapEdge: () -> kotlin.Unit,
  private val onToggleMenu: () -> kotlin.Unit,
  private val onClose: () -> kotlin.Unit,
  /** Brings the app's own screen to the front, where the settings are changed. */
  private val onOpenApp: () -> kotlin.Unit,
  /** Where the mode and a floating pad's position are kept across a restart of the service. */
  private val settings: PadSettings,
) {

  private var root: View? = null
  private var params: WindowManager.LayoutParams? = null
  private var statusView: TextView? = null

  /** When the finger went down, which is the only thing that separates a tap from a hold. */
  private var pressedAtMs = 0L

  private var menuButton: Button? = null
  private var menuMasked = false

  /**
   * Reflects whether the target app's selection toolbar is currently covered.
   *
   * The label states what is true, not what pressing it will do — "off, copy menu" means the menu is
   * off — because a button that describes its own action reads as a command and this is a state. It
   * names the copy menu, because a bare "menu" read as the pad's own (a closed tester, 2026-11-21).
   */
  fun setMenuMasked(masked: Boolean) {
    menuMasked = masked
    menuButton?.text = caption(menuLabel())
  }

  private fun menuLabel(): String = if (menuMasked) "▤ off\ncopy menu" else "▤ on\ncopy menu"

  private fun wrapContent() = LinearLayout.LayoutParams(
    LinearLayout.LayoutParams.WRAP_CONTENT,
    LinearLayout.LayoutParams.WRAP_CONTENT,
  )

  var mode: PadMode = settings.mode
    private set

  /** The edge a docked pad sits on ([DockEdge]). */
  private var dockEdge: DockEdge = settings.dockEdge

  /** Shrunk to a small handle, so everything but the handle is free to touch. */
  private var minimised: Boolean = settings.minimised

  val isShowing: Boolean get() = root != null

  fun show() {
    if (isShowing) return
    val layoutParams = layoutFor(mode)
    // A Service has no theme, and an unthemed Button inflates wrong.
    val themed = ContextThemeWrapper(context, android.R.style.Theme_DeviceDefault)
    passingThrough = false
    opened = null
    val view = TouchGate(themed).apply { addView(buildView(themed, layoutParams)) }
    try {
      windowManager.addView(view, layoutParams)
    } catch (e: WindowManager.BadTokenException) {
      // The connection this window belongs to was already gone. A service taken off and put back
      // within a second (the rig's rebind, 2026-11-27 on API 26) gets connected on the dead one
      // first, and the throw used to kill the process, taking the live connection with it.
      Diag.log("pad: could not add the window (${e.message}) — this connection is no longer valid")
      return
    }
    root = view
    params = layoutParams
    // Only a trigger: this window is dispatched no bar insets of its own (see layoutFor), so the
    // listener's values are ignored and the offset is read from WindowMetrics again.
    view.setOnApplyWindowInsetsListener { v, insets ->
      v.post { refitDock("insets applied") }
      insets
    }
    // SystemUI can publish its bars after a boot-time connect, and nothing tells this window when.
    for (delay in REFIT_DELAYS_MS) view.postDelayed({ if (root === view) refitDock("${delay}ms after show") }, delay)
    view.post {
      if (mode == PadMode.FLOATING && clampToScreen(layoutParams, view)) {
        runCatching { windowManager.updateViewLayout(view, layoutParams) }
        // The buttons move with the window, so their rectangles are logged once it has settled.
        view.post { logButtonBounds(view) }
      } else {
        logButtonBounds(view)
      }
    }
  }

  /**
   * Logs where each button actually ended up, in raw screen pixels.
   *
   * Testing the pad means pressing its buttons with `adb shell input tap`, and computing those
   * coordinates by hand from a screenshot is how a tap ends up 11 px outside the pad and gets
   * written down as "gestures pass through the overlay" — a wrong conclusion that cost a whole
   * round of measurement. Ask the layout instead. Labels are the pad's own glyphs, not user text.
   */
  private fun logButtonBounds(view: View) {
    val at = IntArray(2)
    fun walk(v: View) {
      if (v is Button) {
        v.getLocationOnScreen(at)
        // Flatten the caption's newline: a log line that wraps loses everything after it.
        val label = v.text.toString().replace("\n", "/")
        Diag.log("pad button '$label' at ${at[0]},${at[1]} ${v.width}x${v.height}")
      }
      if (v is ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
    }
    walk(view)
  }

  fun hide() {
    val view = root ?: return
    runCatching { windowManager.removeView(view) }
    root = null
    params = null
    statusView = null
    menuButton = null
  }

  /** Rebuilds in the other mode, because the layout differs as much as the position does. */
  fun toggleMode() = rebuild {
    mode = if (mode == PadMode.DOCKED) PadMode.FLOATING else PadMode.DOCKED
    settings.mode = mode
  }

  /** Moves a docked pad to the other edge of the screen, so what was under it can be reached. */
  private fun flipEdge() = rebuild {
    dockEdge = if (dockEdge == DockEdge.BOTTOM) DockEdge.TOP else DockEdge.BOTTOM
    settings.dockEdge = dockEdge
    Diag.log("pad: docked at the ${dockEdge.name.lowercase()}")
  }

  /** Shrinks the pad to its handle, or grows it back. */
  private fun setMinimised(value: Boolean) = rebuild {
    minimised = value
    settings.minimised = value
    Diag.log("pad: ${if (value) "minimised" else "expanded"}")
  }

  /** Applies [change] and builds the pad again, keeping the status line the user was reading. */
  private fun rebuild(change: () -> kotlin.Unit) {
    val previousStatus = statusView?.text?.toString() ?: lastStatus
    val previousTap = lastStatusTap
    change()
    val wasShowing = isShowing
    hide()
    if (wasShowing) show()
    previousStatus?.let { showStatus(it, previousTap) }
    // A launcher screen in front keeps its content clear of the pad's edge and size.
    AscAccessibilityService.onToggled?.invoke()
  }

  /** The last status shown, so a pad expanded from its handle says what happened meanwhile. */
  private var lastStatus: String? = null

  /** Whether the WHOLE pad has been asked to let touches through, as it is below [HOLE_SDK]. */
  private var passingThrough = false

  /**
   * The square around the touch-down the pad was last opened for, in raw screen pixels, or null while it
   * takes every touch. A touch that still reaches the pad in there is the service's own grab, and the
   * [TouchGate] swallows it. Any other is the user's, and stops the run.
   */
  private var opened: Rect? = null

  /** Whether the pad has already been asked to let a touch at ([x], [y]) through. */
  fun letsThrough(x: Int, y: Int): Boolean = passingThrough || opened?.contains(x, y) == true

  /**
   * Lets a touch at ([x], [y]), in raw screen pixels, through the pad, so a handle sitting under it can
   * still be driven, and calls [onApplied] once the change can be relied on. [takeTouches] undoes it.
   *
   * From [HOLE_SDK] only the small square around the point opens, so the user's tap anywhere else on
   * the pad still stops a run. Below it the whole pad opens, and [touchedDown] closes it early. Until
   * 2027-01-01 the whole pad stayed open for the rest of every step: on the rig, a real tap during a run
   * reached the page in 6 runs of 6, dropped the selection and stopped nothing.
   */
  fun letThrough(x: Int, y: Int, onApplied: () -> kotlin.Unit) {
    val view = root
    val bounds = screenBounds()
    if (view == null || bounds == null) {
      onApplied()
      return
    }
    val half = (HOLE_HALF_DP * view.resources.displayMetrics.density).toInt()
    val square = Rect(x - half, y - half, x + half + 1, y + half + 1)
    opened = square
    if (Build.VERSION.SDK_INT < HOLE_SDK || view.rootSurfaceControl == null) {
      setTransparentToTouch(true, onApplied)
      return
    }
    // The region is in the window's own pixels.
    val region = Region(0, 0, bounds.width(), bounds.height())
    region.op(Rect(square).apply { offset(-bounds.left, -bounds.top) }, Region.Op.DIFFERENCE)
    view.rootSurfaceControl?.setTouchableRegion(region)
    afterSettle(view, onApplied)
  }

  /**
   * The held grab has touched down, so a pad that was opened whole can take touches again. A gesture
   * stays with the window it went down on, so the drag goes on under it (API 30, 2027-01-01). The small
   * square stays open until the press ends, because closing it gains nothing.
   */
  fun touchedDown() {
    if (passingThrough) takeTouches()
  }

  /** Makes the whole pad take touches again. */
  fun takeTouches() {
    if (opened == null) return
    opened = null
    if (passingThrough) setTransparentToTouch(false) else closeHole()
  }

  /** Null is the whole window again, and it follows the window's size as it did before. */
  @android.annotation.TargetApi(33)
  private fun closeHole() {
    root?.rootSurfaceControl?.setTouchableRegion(null)
  }

  /**
   * Makes the whole pad ignore touches, and calls [onApplied] once the change can be relied on.
   *
   * Used sparingly and never for a whole press: a non-touchable pad also lets the USER's next tap
   * through onto the page, which is how stray taps reached the content underneath.
   *
   * **`updateViewLayout` is asynchronous, so a gesture dispatched straight after it lands on the
   * pad.** Measured 2026-10-05 on the handset: a grab aimed inside the `✕` was dispatched 4 ms after
   * the call, the window's relayout was logged 1 ms after that, and the grab's lift clicked the `✕`
   * and closed the pad. The relayout runs on the view's next traversal and the input system takes
   * the new flag after it, so [onApplied] waits two frames and at least [PASS_THROUGH_SETTLE_MS].
   * That is usually enough and proves nothing: `AscAccessibilityService.awaitPadUntouchable` looks for
   * the proof. The [TouchGate] closes the buttons at once, so a touch that still beats the flag
   * presses none of them.
   */
  private fun setTransparentToTouch(transparent: Boolean, onApplied: () -> kotlin.Unit = {}) {
    val view = root
    val layoutParams = params
    if (view == null || layoutParams == null) {
      onApplied()
      return
    }
    if (transparent) passingThrough = true
    val flag = WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
    layoutParams.flags = if (transparent) layoutParams.flags or flag else layoutParams.flags and flag.inv()
    runCatching { windowManager.updateViewLayout(view, layoutParams) }
    if (!transparent) passingThrough = false
    afterSettle(view, onApplied)
  }

  /** Runs [onApplied] two frames from now, and no sooner than [PASS_THROUGH_SETTLE_MS]. */
  private fun afterSettle(view: View, onApplied: () -> kotlin.Unit) {
    val askedAt = SystemClock.uptimeMillis()
    val choreographer = Choreographer.getInstance()
    choreographer.postFrameCallback {
      choreographer.postFrameCallback {
        val left = PASS_THROUGH_SETTLE_MS - (SystemClock.uptimeMillis() - askedAt)
        if (left <= 0) onApplied() else view.postDelayed({ onApplied() }, left)
      }
    }
  }

  /** Where the pad's window is, in raw screen pixels, or null while it is not on screen. */
  fun screenBounds(): Rect? {
    val view = root?.takeIf { it.isAttachedToWindow && it.width > 0 && it.height > 0 } ?: return null
    val at = IntArray(2)
    view.getLocationOnScreen(at)
    return Rect(at[0], at[1], at[0] + view.width, at[1] + view.height)
  }

  /**
   * The pad's root. It swallows the service's own grab where that still reaches the pad, so the grab
   * presses nothing and closes nothing, and it lets any other touch stop a run or a press.
   */
  private inner class TouchGate(context: Context) : FrameLayout(context) {
    /** The gesture in progress began by stopping a run, or is the service's own, so none of it may press anything. */
    private var swallowing = false

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
      /*
       * Any touch on the pad stops a run or a document sweep: the status line that reads "repeating —
       * tap to stop", the header and the gaps between buttons included. Measured on the handset
       * (2026-11-11): a tap on the status text did nothing, because only the direction buttons asked.
       * The touch that stops is consumed whole, so it does not also step, close or open anything.
       */
      if (event.actionMasked == MotionEvent.ACTION_DOWN) {
        swallowing = opened?.contains(event.rawX.toInt(), event.rawY.toInt()) == true
        if (swallowing) {
          Diag.log("pad: a touch-down at (${event.rawX}, ${event.rawY}) reached the pad while it lets touches through — swallowed")
          return true
        }
        val stopped = onStopRepeat()
        // No button may fire while the whole pad is open, whether or not there was a run to stop.
        swallowing = stopped || passingThrough
        if (stopped) {
          Diag.log("pad: a touch-down at (${event.rawX}, ${event.rawY}) stopped the run — consumed")
          showStatus("stopped")
        }
      }
      if (swallowing) {
        if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL) {
          swallowing = false
        }
        return true
      }
      return super.dispatchTouchEvent(event)
    }
  }

  /**
   * Shows [text] on the status line. [onTap], when given, is what a tap on that line does until the
   * next status replaces it: the hidden-selection hint opens its steps there.
   */
  fun showStatus(text: String, onTap: (() -> kotlin.Unit)? = null) {
    lastStatus = text
    lastStatusTap = onTap
    statusView?.let { bindStatus(it, text, onTap) }
  }

  /** What a tap on [lastStatus] does, kept with it across a rebuild. */
  private var lastStatusTap: (() -> kotlin.Unit)? = null

  private fun bindStatus(view: TextView, text: String, onTap: (() -> kotlin.Unit)?) {
    view.text = text
    if (onTap != null) {
      view.setOnClickListener { onTap() }
    } else {
      view.setOnClickListener(null)
      view.isClickable = false
    }
  }

  private fun layoutFor(mode: PadMode) = WindowManager.LayoutParams().apply {
    val placement = PadPlacement.of(mode, dockEdge, minimised)
    when (mode) {
      PadMode.DOCKED -> {
        width = if (placement.fullWidth) WindowManager.LayoutParams.MATCH_PARENT else WindowManager.LayoutParams.WRAP_CONTENT
        height = WindowManager.LayoutParams.WRAP_CONTENT
        val horizontal = if (placement.alignEnd) Gravity.END else Gravity.START
        gravity = horizontal or if (placement.anchor == PadPlacement.Anchor.TOP) Gravity.TOP else Gravity.BOTTOM
        /*
         * Sit ABOVE the navigation bar, not under it.
         *
         * This window explicitly uses raw screen coordinates (see below), so a window docked to
         * `Gravity.BOTTOM` reaches the physical bottom edge and the system draws the navigation bar
         * on top of it. Measured on the rig at 720x1520: the gesture pill lay across the second row
         * of buttons. The offset is read from `WindowMetrics` rather than from an
         * `OnApplyWindowInsetsListener`, because this window is never dispatched navigation-bar
         * insets at all — the listener fires with `bottom = 0` and the row stays covered.
         */
        // At the top it is the status bar and any cutout that have to be cleared, for the same
        // reason: measured on the handset profile, y 0 put the header at y 16, under the 84 px bar.
        y = if (placement.anchor == PadPlacement.Anchor.TOP) statusBarHeight() else navigationBarHeight()
      }
      PadMode.FLOATING -> {
        width = WindowManager.LayoutParams.WRAP_CONTENT
        height = WindowManager.LayoutParams.WRAP_CONTENT
        gravity = Gravity.TOP or Gravity.START
        // Where the user last dragged it; clampToScreen pulls it back if the screen has changed since.
        val (savedX, savedY) = settings.floatingPosition ?: (FLOATING_X to FLOATING_Y)
        x = savedX
        y = savedY
      }
    }
    type = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
    format = PixelFormat.TRANSLUCENT
    // NOT_FOCUSABLE so the pad never takes key focus from the app being driven; NOT_TOUCH_MODAL so
    // touches outside it still reach that app.
    flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
      WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
    // Floating coordinates are clamped against the screen; docked offsets are measured from its
    // edges. Both therefore need screen coordinates rather than a content-area origin.
    flags = flags or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
    if (!placement.atFloatingPosition) {
      // WindowManager otherwise adds the status-bar inset on the OnePlus 15, while the rig
      // starts at the screen edge. With our explicit y offset that made the phone pay twice:
      // 141 px of system fitting + 141 px here. Own the fit, including the cutout, so both the
      // full pad and its minimised handle clear each bar exactly once on either device.
      // Below API 30 there is no inset fitting to turn off: FLAG_LAYOUT_IN_SCREEN starts the window at
      // the screen's top edge, and the bottom is handled in [navigationBarHeight]. The closest cutout
      // mode is SHORT_EDGES, from API 28.
      if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
        setFitInsetsTypes(0)
        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
      } else if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
      }
    }
  }

  /**
   * Keeps a floating pad's requested position somewhere the window can actually be, between the
   * status bar and the navigation bar. True when it changed anything.
   *
   * **The window manager clamps the window, not the request.** `FLOATING_Y` is 1900, which fits the
   * handset's 2772 px and not the rig's 1520: the window was drawn bottom-clamped at y 809 while
   * `LayoutParams.y` still said 1900. The drag strip moves the window by adding the finger's travel
   * to that request, so a drag of several hundred px upward still asked for a y past the clamp, and
   * the pad moved sideways but never up. Clamping the request makes it the window's real position.
   */
  private fun clampToScreen(layoutParams: WindowManager.LayoutParams, view: View): Boolean {
    val bars = Compat.systemBars(context)
    val screen = Compat.screenBounds(context)
    val maxX = (screen.width() - view.width).coerceAtLeast(0)
    val maxY = (screen.height() - bars.bottom - view.height).coerceAtLeast(bars.top)
    val x = layoutParams.x.coerceIn(0, maxX)
    val y = layoutParams.y.coerceIn(bars.top, maxY)
    if (x == layoutParams.x && y == layoutParams.y) return false
    layoutParams.x = x
    layoutParams.y = y
    return true
  }

  /**
   * Moves a docked pad to clear the bars as they are NOW, when they differ from what its offset was
   * built from. True when it moved.
   *
   * The offset is read once, when the window is laid out. A pad shown before SystemUI has published
   * its bars, as at a boot-time connect, read 0 and stayed under the navigation bar until its next
   * relayout: on the `handset` profile, `[0,2236][1272,2772]` against a bar from y 2688 (2026-11-11).
   * The service calls this on every window change, and [show] calls it a few times after showing.
   */
  fun refitDock(why: String): Boolean {
    val view = root ?: return false
    val layoutParams = params ?: return false
    if (mode != PadMode.DOCKED) return false
    val placement = PadPlacement.of(mode, dockEdge, minimised)
    val wanted = if (placement.anchor == PadPlacement.Anchor.TOP) statusBarHeight() else navigationBarHeight()
    if (wanted == layoutParams.y) return false
    Diag.log("pad: docked offset ${layoutParams.y} -> $wanted ($why) — the bars changed since it was laid out")
    layoutParams.y = wanted
    runCatching { windowManager.updateViewLayout(view, layoutParams) }
    view.post { logButtonBounds(view) }
    return true
  }

  private fun statusBarHeight(): Int = Compat.statusAndCutoutTop(context)

  /**
   * The bottom offset that clears the navigation bar, which is 0 below API 30.
   *
   * There the system lays an overlay window out in a frame that already ends at the navigation bar's
   * top, whatever its flags. On API 26 (2026-11-27) the bar's 96 px put the bottom-docked pad at
   * `[0,1008][720,1328]` against a bar from y 1424, one bar too high, and FLAG_LAYOUT_NO_LIMITS did
   * not move it. The top is not like that: y 48 put the top-docked pad at `[0,48]`, under the bar.
   */
  private fun navigationBarHeight(): Int =
    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) Compat.navigationBarBottom(context) else 0

  private fun buildView(themed: Context, layoutParams: WindowManager.LayoutParams): View {
    if (minimised) return buildHandle(themed)
    val column = LinearLayout(themed).apply {
      orientation = LinearLayout.VERTICAL
      setBackgroundColor(BACKGROUND)
      setPadding(PADDING, PADDING, PADDING, PADDING)

    }

    // Only the floating pad needs a grip: a docked one has nowhere to go.
    if (mode == PadMode.FLOATING) {
      column.addView(buildDragStrip(themed, layoutParams) { root ?: column })
    }

    statusView = TextView(themed).apply {
      text = PadStatus.START
      setTextColor(FOREGROUND)
      textSize = 12f
      gravity = Gravity.CENTER
      /*
       * The line takes the header's height, which the buttons set, and shrinks its text to fit.
       * Left to grow, a three-line status was cut off: on the OnePlus 15 (2026-11-10) the edge-zone
       * message read "the handle is in the screen edge's swipe", its last word gone.
       */
      setAutoSizeTextTypeUniformWithConfiguration(STATUS_MIN_SP, 12, 1, TypedValue.COMPLEX_UNIT_SP)
    }

    /*
     * Status line and the way out, on one row.
     *
     * The pad has to be dismissible from the pad itself: it is an always-on overlay sitting over
     * whatever the user is reading, and until this existed the only ways to get rid of it were the
     * Accessibility switch, which was missing while the service requested the accessibility button,
     * or the by-hand script. Closing HIDES the overlay and leaves the service connected, deliberately:
     * the service is what can put the pad back with one tap (see MainActivity), whereas
     * `disableSelf` would send the user through Settings and its confirmation dialog.
     */
    val header = LinearLayout(themed).apply { orientation = LinearLayout.HORIZONTAL }
    header.addView(
      statusView,
      LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f),
    )
    // The mask toggle lives beside the close button rather than in the direction grid: it is a
    // setting about the view, not a movement, and the grid is already six buttons wide.
    menuButton = button(themed, menuLabel()).apply { setOnClickListener { onToggleMenu() } }
    header.addView(compact(menuButton!!), wrapContent())
    // The settings live in the app's own screen, which until this was reachable only from the launcher.
    header.addView(compact(action(themed, "⚙\napp") { onOpenApp() }), wrapContent())
    // Beside the close button, because both answer "this pad is in my way", and the grid is full.
    if (mode == PadMode.DOCKED) header.addView(compact(action(themed, edgeLabel()) { flipEdge() }), wrapContent())
    header.addView(compact(action(themed, "–\nmin") { setMinimised(true) }), wrapContent())
    header.addView(compact(action(themed, "✕") { onClose() }), wrapContent())
    column.addView(header)

    if (mode == PadMode.DOCKED) {
      // Two compact rows across the width, so the pad occupies a keyboard-sized strip rather than a
      // block over the middle of the text.
      column.addView(
        rowOf(
          themed,
          commandButtons(
            themed,
            PadCommand.WORD_LEFT to "⇤\nword",
            PadCommand.CHAR_LEFT to "←\nchar",
            PadCommand.LINE_UP to "↑\nline",
            PadCommand.LINE_DOWN to "↓\nline",
            PadCommand.CHAR_RIGHT to "→\nchar",
            PadCommand.WORD_RIGHT to "⇥\nword",
          )
        )
      )
      column.addView(
        rowOf(
          themed,
          commandButtons(
            themed,
            PadCommand.PAGE_UP to "⇞\npage",
            PadCommand.DOC_START to "⤒\nstart",
            PadCommand.DOC_END to "⤓\nend",
            PadCommand.PAGE_DOWN to "⇟\npage",
          ) + action(themed, "⇄\nswap") { onSwapEdge() } + action(themed, "▣\nfloat") { toggleMode() }
        )
      )
    } else {
      column.addView(row(themed, PadCommand.WORD_LEFT to "⇤ word", PadCommand.WORD_RIGHT to "word ⇥"))
      column.addView(row(themed, PadCommand.CHAR_LEFT to "← char", PadCommand.CHAR_RIGHT to "char →"))
      column.addView(row(themed, PadCommand.LINE_UP to "↑ line", PadCommand.LINE_DOWN to "line ↓"))
      column.addView(row(themed, PadCommand.PAGE_UP to "⇞ page", PadCommand.PAGE_DOWN to "page ⇟"))
      column.addView(row(themed, PadCommand.DOC_START to "⤒ start", PadCommand.DOC_END to "end ⤓"))
      column.addView(
        rowOf(
          themed,
          listOf(
            action(themed, "⇄ swap edge") { onSwapEdge() },
            action(themed, "▣ dock") { toggleMode() },
          )
        )
      )
    }
    return column
  }

  /**
   * A header button only as wide as its caption. A `Button`'s default minimum width is 88 dp, and
   * four of them filled the whole width of the handset profile (308 px each of 1272), leaving the
   * status line a 40 px column whose text wrapped a letter a line and made the pad half the screen.
   */
  private fun compact(view: View): View = view.apply {
    // 48 dp, the platform's least touch target, so the ✕ does not shrink to its glyph.
    val least = (TOUCH_TARGET_DP * resources.displayMetrics.density).toInt()
    minimumWidth = least
    if (this is Button) {
      minWidth = least
      setPadding(PADDING, paddingTop, PADDING, paddingBottom)
    }
  }

  /** Says where the pad will go, like [menuLabel] says what is true: up from the bottom, down from the top. */
  private fun edgeLabel(): String = if (dockEdge == DockEdge.BOTTOM) "⇅\n${BrowserFlags.MOVE_PAD_CAPTION}" else "⇅\nto bottom"

  /**
   * The minimised pad: one small button that grows the pad back. It is the whole window, so every
   * touch beside it reaches the app below.
   */
  private fun buildHandle(themed: Context): View {
    val label = when {
      mode == PadMode.FLOATING -> "▣ pad"
      dockEdge == DockEdge.TOP -> "▼ pad"
      else -> "▲ pad"
    }
    return button(themed, label).apply {
      setTextColor(FOREGROUND)
      setBackgroundColor(BACKGROUND)
      setPadding(PADDING * 2, PADDING, PADDING * 2, PADDING)
      setOnClickListener { setMinimised(false) }
    }
  }

  private fun commandButtons(themed: Context, vararg buttons: Pair<PadCommand, String>): List<View> =
    buttons.map { (command, label) -> holdable(themed, label, command) }

  /**
   * A direction button. A tap steps once; a hold arms a run that starts when the finger LIFTS.
   *
   * **Why the step waits for the release, which is not a preference.** The fast path holds a
   * synthetic finger down across the whole step, and a real touch anywhere on the screen ends the
   * target app's tracking of that held pointer — measured the held-pointer fix: matched runs moved the selection on
   * 9 of 10 links untouched and 2 of 10 after one brief tap, never recovering. Stepping on
   * `ACTION_DOWN` therefore started a chain that the button's own `ACTION_UP` killed about 100 ms
   * later, every single time: the log read `grab accepted=true`, then `LOST after 8 link(s) — link
   * cancelled`. The press was cancelling itself.
   *
   * So nothing is dispatched while a finger is on the glass. A tap is one chain after the lift; a
   * hold is one long chain after the lift, and **any touch stops it** — which costs nothing to
   * implement, because that touch would end the run's tracking regardless. The gesture and the
   * mechanism agree for once.
   *
   * The repeat is still **not** a fixed-interval timer: the service starts each step when the
   * previous one finishes, so it paces itself and cannot queue presses faster than they complete.
   *
   * Touch rather than click, because press and release are separate facts here, and `isPressed` is
   * set by hand since consuming the touch means the button no longer draws that state itself.
   */
  private fun holdable(themed: Context, label: String, command: PadCommand): View =
    button(themed, label).apply {
      // Says "keep holding and you will get a run" while the finger is still down. A perfectly still
      // finger produces no MOVE events, so this cannot be driven off them; the decision at ACTION_UP
      // is made on elapsed time, which is reliable either way.
      val arm = Runnable { showStatus("release to repeat $label") }
      setOnTouchListener { view, event ->
        when (event.actionMasked) {
          MotionEvent.ACTION_DOWN -> {
            view.isPressed = true
            pressedAtMs = SystemClock.uptimeMillis()
            // A run in progress was already stopped by the TouchGate, which consumed this gesture.
            view.postDelayed(arm, LONG_PRESS_MS)
            true
          }
          // Consumed so the framework keeps delivering this gesture to us; the position is not used.
          MotionEvent.ACTION_MOVE -> true
          MotionEvent.ACTION_UP -> {
            view.isPressed = false
            view.removeCallbacks(arm)
            if (SystemClock.uptimeMillis() - pressedAtMs >= LONG_PRESS_MS) onRepeat(command)
            else onTap(command)
            true
          }
          MotionEvent.ACTION_CANCEL -> {
            view.isPressed = false
            view.removeCallbacks(arm)
            true
          }
          else -> false
        }
      }
    }

  private fun row(themed: Context, vararg buttons: Pair<PadCommand, String>): View =
    rowOf(themed, commandButtons(themed, *buttons))

  /** Every child weighted equally, so a docked row spreads across the full width. */

  private fun rowOf(themed: Context, children: List<View>): View {
    val line = LinearLayout(themed).apply { orientation = LinearLayout.HORIZONTAL }
    for (child in children) {
      child.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
      line.addView(child)
    }
    return line
  }

  private fun action(themed: Context, label: String, onClick: () -> kotlin.Unit): View =
    button(themed, label).apply { setOnClickListener { onClick() } }

  /**
   * A pad button, captioned where there is no room to spell it out.
   *
   * The docked pad is six buttons across the screen — about 115 px each on the rig — so a wordy label
   * does not fit and a bare arrow does not say whether it moves a character or a word. Both lines
   * therefore go on the button, and the glyph is scaled back up so it stays the readable part.
   */
  private fun button(themed: Context, label: String): Button = Button(themed).apply {
    isAllCaps = false
    if (isCaptioned(label)) {
      textSize = CAPTION_TEXT_SIZE
      maxLines = 2
      setPadding(0, 0, 0, 0)
    }
    text = caption(label)
  }

  private fun isCaptioned(label: String): Boolean = mode == PadMode.DOCKED && label.indexOf('\n') > 0

  /** [label] with its glyph scaled up, for a button that is captioned; a relabelled button needs it again. */
  private fun caption(label: String): CharSequence =
    if (!isCaptioned(label)) {
      label
    } else {
      SpannableString(label).apply {
        // The glyph alone: a state word beside it ("▤ off") stays at the caption's size.
        setSpan(RelativeSizeSpan(GLYPH_SCALE), 0, label.indexOfFirst { it == ' ' || it == '\n' }, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
      }
    }

  /**
   * The strip consumes its touches (returns true), unlike a button's listener, because a drag must
   * not also read as a press.
   *
   * The floating pad's `LayoutParams.x/y` are raw screen pixels (`FLAG_LAYOUT_IN_SCREEN`) and kept
   * on screen by [clampToScreen]; anything else about where the pad is should still be read from the
   * accessibility window list, which lags a move.
   */
  private fun buildDragStrip(
    themed: Context,
    layoutParams: WindowManager.LayoutParams,
    viewProvider: () -> View,
  ): View {
    var fingerDownX = 0f
    var fingerDownY = 0f
    var originX = 0
    var originY = 0

    return TextView(themed).apply {
      text = "≡  drag to move"
      setTextColor(FOREGROUND)
      setBackgroundColor(STRIP_BACKGROUND)
      gravity = Gravity.CENTER
      setPadding(PADDING, PADDING, PADDING, PADDING)
      setOnTouchListener { _, event ->
        when (event.actionMasked) {
          MotionEvent.ACTION_DOWN -> {
            fingerDownX = event.rawX
            fingerDownY = event.rawY
            // Start from where the window IS, not from a request the window manager clamped.
            clampToScreen(layoutParams, viewProvider())
            originX = layoutParams.x
            originY = layoutParams.y
            true
          }
          MotionEvent.ACTION_MOVE -> {
            layoutParams.x = originX + (event.rawX - fingerDownX).toInt()
            layoutParams.y = originY + (event.rawY - fingerDownY).toInt()
            // Clamped as it goes, or a drag past an edge banks travel the way back has to undo first.
            clampToScreen(layoutParams, viewProvider())
            runCatching { windowManager.updateViewLayout(viewProvider(), layoutParams) }
            true
          }
          MotionEvent.ACTION_UP -> {
            settings.floatingPosition = layoutParams.x to layoutParams.y
            true
          }
          else -> false
        }
      }
    }
  }

  companion object {
    /**
     * The least time [setTransparentToTouch] waits before it reports the pad as letting touches
     * through. Two frames alone were 7-18 ms on the rig, and three grabs of four still reached the pad.
     */
    private const val PASS_THROUGH_SETTLE_MS = 100L

    /** The oldest platform on which only a spot of the pad opens ([letThrough]). */
    private const val HOLE_SDK = 35

    /** Half the side of that spot. A touch belongs to the window under its first pixel, so it can be small. */
    private const val HOLE_HALF_DP = 8

    /** When [show] re-reads the bars for a docked pad, after the window-change events ([refitDock]). */
    private val REFIT_DELAYS_MS = longArrayOf(500L, 2_000L, 10_000L)

    /** The least width of a header button ([compact]). */
    private const val TOUCH_TARGET_DP = 48

    /** The smallest size the status line shrinks to, in sp, so a long status still fits the header. */
    private const val STATUS_MIN_SP = 8
    private const val FLOATING_X = 240
    private const val FLOATING_Y = 1900
    private const val PADDING = 16
    const val BACKGROUND = 0xE01565C0.toInt()
    private const val STRIP_BACKGROUND = 0xFF0D47A1.toInt()
    const val FOREGROUND = 0xFFFFFFFF.toInt()

    /**
     * How recent the last touch event on a button must be for a hold to keep repeating.
     *
     * Generous, because a finger resting still produces MOVE events only now and then; short enough
     * that a swallowed UP cannot run away with the selection.
     */
    /**
     * How long a press has to last to mean "repeat" rather than "once".
     *
     * The platform's own long-press timeout, so it matches every other hold on the device rather
     * than inventing a duration the hand has to learn.
     */
    private val LONG_PRESS_MS = ViewConfiguration.getLongPressTimeout().toLong()

    /** Small enough that "start" fits a sixth of the screen width. */
    private const val CAPTION_TEXT_SIZE = 10f

    /** The glyph carries the direction, so it is scaled back up above its caption. */
    private const val GLYPH_SCALE = 1.8f
  }
}
