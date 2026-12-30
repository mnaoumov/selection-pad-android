package dev.mnaoumov.selectionpad

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.accessibility.AccessibilityEvent
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.PopupWindow

/**
 * A **debug-only** page whose text is drawn on a canvas, the shape of an e-book reader that keeps its
 * selection to itself: a long-press highlights a word and puts up a menu, and no accessibility event
 * or node says anything about either.
 *
 * Lives in `src/debug`, so it cannot reach a release build.
 */
class DrawnTargetActivity : Activity() {

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    // `--ez announce true`: a selection event with offsets, from a view that takes up no room.
    val announcer = if (intent.getBooleanExtra("announce", false)) View(this) else null
    setContentView(FrameLayout(this).apply {
      addView(DrawnPage(this@DrawnTargetActivity, announcer))
      announcer?.let { addView(it, FrameLayout.LayoutParams(0, 0)) }
      if (intent.getBooleanExtra("field", false)) addView(messageField(), fieldPlace())
    })
  }

  /** `--ez field true`: an ordinary text field over the drawn text, as a messenger has beside its messages. */
  private fun messageField() = EditText(this).apply {
    setText("alpha bravo charlie delta")
    setBackgroundColor(Color.YELLOW)
  }

  private fun fieldPlace() =
    FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP).apply {
      topMargin = (160 * resources.displayMetrics.density).toInt()
    }

  private class DrawnPage(context: Context, private val announcer: View?) : View(context) {
    private val density = resources.displayMetrics.density
    private val text = Paint().apply { color = Color.BLACK; textSize = 20 * density; isAntiAlias = true }
    private val highlight = Paint().apply { color = Color.CYAN }
    private var touchX = 0f
    private var touchY = 0f
    private var selected = false
    private var menu: PopupWindow? = null

    init {
      setBackgroundColor(Color.WHITE)
      setOnLongClickListener {
        selected = true
        showMenu()
        announcer?.sendAccessibilityEventUnchecked(
          AccessibilityEvent.obtain(AccessibilityEvent.TYPE_VIEW_TEXT_SELECTION_CHANGED).apply {
            fromIndex = 6
            toIndex = 11
          },
        )
        invalidate()
        true
      }
      setOnClickListener {
        selected = false
        menu?.dismiss()
        invalidate()
      }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
      if (event.actionMasked == MotionEvent.ACTION_DOWN) {
        touchX = event.x
        touchY = event.y
      }
      return super.onTouchEvent(event)
    }

    override fun onDraw(canvas: Canvas) {
      super.onDraw(canvas)
      if (selected) canvas.drawRect(touchX - 40 * density, touchY - 12 * density, touchX + 40 * density, touchY + 12 * density, highlight)
      for (row in 1..20) canvas.drawText("Row $row has alpha bravo here", 16 * density, (60 + 32 * row) * density, text)
    }

    private fun showMenu() {
      menu?.dismiss()
      val row = LinearLayout(context).apply {
        setBackgroundColor(Color.LTGRAY)
        for (label in listOf("Copy", "Notes", "More")) addView(Button(context).apply { this.text = label })
      }
      menu = PopupWindow(row, LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
        showAtLocation(this@DrawnPage, Gravity.TOP or Gravity.CENTER_HORIZONTAL, 0, (touchY - 90 * density).toInt())
      }
    }

    override fun onDetachedFromWindow() {
      menu?.dismiss()
      super.onDetachedFromWindow()
    }
  }
}
