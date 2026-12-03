package dev.mnaoumov.selectionpad

import android.content.Context
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.TextView

/**
 * Covers the target app's floating selection toolbar, on request.
 *
 * The toolbar — Chrome's Copy / Share / Search bar — reappears on **every** selection change, so
 * driving a selection one character at a time makes it flash back into place beside the text on each
 * press. There is no way to stop that: it is the other app's own window, put up by its `ActionMode`,
 * and an accessibility service has no API to suppress another app's UI. What it can do is paint over
 * it, which is what this is.
 *
 * Three deliberate properties:
 *
 * 1. **It never takes touches** (`FLAG_NOT_TOUCHABLE`). The toolbar sits right beside the selection,
 *    which is exactly where the handles are, and this overlay would otherwise eat the service's own
 *    dispatched gestures — the one constraint the pad has had since the first spike. The cost is
 *    that the hidden toolbar's buttons are still there to be pressed blind, so masking hides the
 *    toolbar without disabling it.
 * 2. **It is driven by the window list, not by pixels.** The bounds come from the accessibility
 *    window list, the same source the handle locator uses; nothing reads the screen.
 * 3. **It says whose it is.** Two closed testers (2026-11-21) took a blank box in the theme's
 *    background colour for a rendering bug, so it wears the pad's colour and a label ([LABEL]) that
 *    says how to undo it. It is opaque, because the toolbar under it is too: a translucent box shows
 *    the toolbar's own buttons behind the label, never the page.
 */
/** What [ToolbarMask.action] tells the service to do with the mask. */
enum class MaskAction { COVER, REMOVE, KEEP }

class ToolbarMask(
  private val context: Context,
  private val windowManager: WindowManager,
) {

  private var view: View? = null
  private var params: WindowManager.LayoutParams? = null

  /** Whether the user has asked for the toolbar to be hidden. */
  var enabled = false
    private set

  fun toggle(): Boolean {
    enabled = !enabled
    if (!enabled) hide()
    return enabled
  }

  /**
   * Puts the mask over [bounds], or takes it away when there is nothing to cover.
   *
   * Called after anything that could move the toolbar. The window list lags a move by a frame or
   * two, so a mask that is briefly a few pixels out is expected and corrects itself on the next
   * event rather than being worth chasing.
   */
  fun update(bounds: Rect?) {
    if (!enabled || bounds == null || bounds.isEmpty) {
      hide()
      return
    }
    /*
     * A floor under every caller: never cover more than a toolbar could be. On the OnePlus 15
     * (2026-10-17) a window taken for the toolbar was the whole screen, and OxygenOS's "Block
     * suspicious app activities" read a full-screen accessibility overlay as abnormal device control
     * and switched the service off. A mask that big is a misidentified window, never a toolbar.
     */
    val screen = Compat.screenBounds(context)
    if (bounds.width().toLong() * bounds.height() > MAX_SCREEN_SHARE * screen.width().toLong() * screen.height()) {
      Diag.log("mask: refusing to cover $bounds, more than a toolbar could be on a ${screen.width()}x${screen.height()} screen")
      hide()
      return
    }
    val layoutParams = params ?: newLayoutParams().also { params = it }
    layoutParams.x = bounds.left
    layoutParams.y = bounds.top
    layoutParams.width = bounds.width()
    layoutParams.height = bounds.height()

    val existing = view
    if (existing == null) {
      val fresh = buildCover()
      runCatching { windowManager.addView(fresh, layoutParams) }
      view = fresh
    } else {
      runCatching { windowManager.updateViewLayout(existing, layoutParams) }
    }
  }

  fun hide() {
    val existing = view ?: return
    runCatching { windowManager.removeView(existing) }
    view = null
  }

  private fun newLayoutParams() = WindowManager.LayoutParams().apply {
    type = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
    // Not OPAQUE: the corners outside the rounded box have to show what is under them.
    format = PixelFormat.TRANSLUCENT
    gravity = Gravity.TOP or Gravity.START
    /*
     * FLAG_LAYOUT_IN_SCREEN is what makes `x`/`y` mean what the bounds say.
     *
     * Without it a window's position is measured inside the content area, while the bounds from the
     * accessibility window list are raw screen pixels — so the mask landed exactly one status bar
     * (141 px on this phone) below the toolbar, blanking the line of body text underneath it while
     * leaving the toolbar itself in plain view. It looked for all the world like a z-order problem,
     * and the z-order was never wrong: the toolbar is a Chrome `PopupWindow` at layer 21000 against
     * this overlay's 631000.
     */
    flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
      WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
      WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
      WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
      WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
  }

  private fun buildCover(): View {
    val density = context.resources.displayMetrics.density
    val padding = (PADDING_DP * density).toInt()
    return TextView(context).apply {
      text = LABEL
      setTextColor(Pad.FOREGROUND)
      gravity = Gravity.CENTER
      maxLines = 2
      setPadding(padding, 0, padding, 0)
      // A two-button toolbar is narrow, so the label shrinks rather than losing its last words.
      setAutoSizeTextTypeUniformWithConfiguration(LABEL_MIN_SP, LABEL_MAX_SP, 1, TypedValue.COMPLEX_UNIT_SP)
      background = GradientDrawable().apply {
        setColor(Pad.BACKGROUND or OPAQUE_ALPHA)
        cornerRadius = CORNER_DP * density
      }
    }
  }

  companion object {
    /**
     * What the mask should do after an event, given what the window list says.
     *
     * The pad has to be SHOWING for anything to be covered. Closing it with `✕` hid the mask once,
     * but every later selection change put it back, so on the OnePlus 15 (2026-10-22) a closed pad
     * left a blank block over Chrome's toolbar with nothing on screen to explain it or to turn it off.
     */
    fun action(enabled: Boolean, padShowing: Boolean, toolbarFound: Boolean, msSinceToolbarSeen: Long): MaskAction =
      when {
        !enabled || !padShowing -> MaskAction.REMOVE
        toolbarFound -> MaskAction.COVER
        // A missing toolbar is usually a blink, so the cover stays until it has been away long enough to believe.
        msSinceToolbarSeen > LINGER_MS -> MaskAction.REMOVE
        else -> MaskAction.KEEP
      }

    /**
     * How long the toolbar must stay gone before the mask comes down. Longer than the blink a drag
     * causes, short enough that a dismissed selection does not leave a patch on screen.
     */
    const val LINGER_MS = 700L

    /** What the box says: what is hidden, by whom, and the button that brings it back. */
    const val LABEL = "copy menu hidden by Selection Pad\n▤ shows it"

    private const val LABEL_MIN_SP = 7
    private const val LABEL_MAX_SP = 12
    private const val PADDING_DP = 8

    /** Less than a toolbar's own corners, so none of the toolbar shows past the box's. */
    private const val CORNER_DP = 8
    private const val OPAQUE_ALPHA = 0xFF000000.toInt()

    /** The most of the screen's area a mask may cover. A toolbar is a few percent of it. */
    const val MAX_SCREEN_SHARE = 0.25
  }
}
