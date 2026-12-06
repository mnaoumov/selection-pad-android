package dev.mnaoumov.selectionpad

import android.content.Context
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.TextView

/**
 * A short message from the service, drawn as its own accessibility overlay, in place of a `Toast`.
 *
 * **A toast from the service is not shown while the app may not post notifications.** Since Android 13
 * the app holds `POST_NOTIFICATIONS` only when the user turns on its notification switch, and
 * `NotificationManagerService` drops a toast from an app whose notifications are off unless the app is in
 * front, logging `Suppressing toast from package dev.mnaoumov.selectionpad by user request`. The service
 * is never in front, so the `✕` toast that says how to bring the pad back never showed (rig, 2026-12-06),
 * and it is meant for exactly the users who have the notification off.
 *
 * The note never takes touches and never covers more than a line or three at the bottom of the screen,
 * because OxygenOS switches the service off for an overlay that covers the whole screen (see [ToolbarMask]).
 */
class OverlayNote(
  private val context: Context,
  private val windowManager: WindowManager,
) {

  private val handler = Handler(Looper.getMainLooper())
  private var view: View? = null
  private val removeIt = Runnable { hide() }

  fun show(text: CharSequence) {
    hide()
    val density = context.resources.displayMetrics.density
    val padding = (PADDING_DP * density).toInt()
    val note = TextView(context).apply {
      this.text = text
      setTextColor(Pad.FOREGROUND)
      textSize = TEXT_SP
      setPadding(padding, padding, padding, padding)
      maxWidth = Compat.screenBounds(context).width() - (2 * SIDE_MARGIN_DP * density).toInt()
      background = GradientDrawable().apply {
        setColor(Pad.BACKGROUND or OPAQUE_ALPHA)
        cornerRadius = CORNER_DP * density
      }
    }
    val params = WindowManager.LayoutParams().apply {
      type = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
      format = PixelFormat.TRANSLUCENT
      // The default insets keep the window clear of the navigation bar, which is all the placement it needs.
      gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
      y = (BOTTOM_MARGIN_DP * density).toInt()
      width = WindowManager.LayoutParams.WRAP_CONTENT
      height = WindowManager.LayoutParams.WRAP_CONTENT
      flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
    }
    if (runCatching { windowManager.addView(note, params) }.isFailure) return
    view = note
    Diag.log("note: showing \"$text\"")
    handler.postDelayed(removeIt, SHOW_MS)
  }

  fun hide() {
    handler.removeCallbacks(removeIt)
    val existing = view ?: return
    runCatching { windowManager.removeView(existing) }
    view = null
  }

  private companion object {
    /** As long as a long toast, and a little more: the note carries a sentence of steps. */
    const val SHOW_MS = 5_000L
    const val TEXT_SP = 14f
    const val PADDING_DP = 12
    const val SIDE_MARGIN_DP = 24
    const val BOTTOM_MARGIN_DP = 64
    const val CORNER_DP = 12
    const val OPAQUE_ALPHA = 0xFF000000.toInt()
  }
}
