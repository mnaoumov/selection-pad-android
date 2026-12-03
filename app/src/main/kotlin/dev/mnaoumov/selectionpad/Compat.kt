package dev.mnaoumov.selectionpad

import android.content.Context
import android.graphics.Point
import android.graphics.Rect
import android.os.Build
import android.view.WindowInsets
import android.view.WindowManager

/**
 * The screen's size and its bars' insets, on every API level the app installs on (26 and up).
 *
 * `WindowMetrics` and `WindowInsets.Type` are API 30, and an accessibility service has no view of
 * its own to read insets from below that. So below 30 the answers come from the display and the
 * framework's own dimensions:
 *
 * - **the screen** is `Display.getRealSize`;
 * - **the status bar** is the framework's `status_bar_height`;
 * - **the navigation bar** is the difference between the real size and the size apps are given,
 *   which is the bar when it sits at the bottom (portrait). On a side bar (landscape) it is 0 here,
 *   because nothing in this app aims at a side bar;
 * - **the side gesture zones** exist only with gesture navigation, which starts at API 29; there it
 *   is the framework's `config_backGestureInset` when the device names one, else nothing;
 * - **the bottom gesture zone** is the navigation bar.
 *
 * The below-30 half has not been measured on a device yet; only API 37 has.
 */
object Compat {
  private fun windowManager(context: Context): WindowManager = context.getSystemService(WindowManager::class.java)

  /**
   * Whether this Android can hand over a selection Chromium announces the new way
   * (`AccessibilityNodeInfo.getSelection`, API 36.1). Below it a Chromium browser with that flag on
   * hides its selection from the pad.
   */
  fun hasExtendedSelection(): Boolean =
    Build.VERSION.SDK_INT >= 36 && Build.VERSION.SDK_INT_FULL >= Build.VERSION_CODES_FULL.BAKLAVA_1

  /** The whole screen in screen pixels. */
  fun screenBounds(context: Context): Rect {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) return windowManager(context).currentWindowMetrics.bounds
    val real = Point()
    @Suppress("DEPRECATION")
    windowManager(context).defaultDisplay.getRealSize(real)
    return Rect(0, 0, real.x, real.y)
  }

  /** The status bar's height, shown or not. */
  fun statusBarTop(context: Context): Int {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      return windowManager(context).currentWindowMetrics.windowInsets
        .getInsetsIgnoringVisibility(WindowInsets.Type.statusBars()).top
    }
    return frameworkDimen(context, "status_bar_height")
  }

  /** The status bar and the display cutout at the top, as the bars are now. */
  fun statusAndCutoutTop(context: Context): Int {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      return windowManager(context).currentWindowMetrics.windowInsets
        .getInsets(WindowInsets.Type.statusBars() or WindowInsets.Type.displayCutout()).top
    }
    return frameworkDimen(context, "status_bar_height")
  }

  /** The navigation bar's height at the bottom, as the bars are now. */
  fun navigationBarBottom(context: Context): Int {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      return windowManager(context).currentWindowMetrics.windowInsets
        .getInsets(WindowInsets.Type.navigationBars()).bottom
    }
    val real = Point()
    val usable = Point()
    @Suppress("DEPRECATION")
    windowManager(context).defaultDisplay.run {
      getRealSize(real)
      getSize(usable)
    }
    return if (real.x == usable.x) (real.y - usable.y).coerceAtLeast(0) else 0
  }

  /** The status and navigation bars together. */
  fun systemBars(context: Context): Edges {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      val bars = windowManager(context).currentWindowMetrics.windowInsets.getInsets(WindowInsets.Type.systemBars())
      return Edges(bars.left, bars.top, bars.right, bars.bottom)
    }
    return Edges(0, statusBarTop(context), 0, navigationBarBottom(context))
  }

  /** The system-gesture zones, the deeper of `systemGestures` and `mandatorySystemGestures` on each edge. */
  fun gestureZones(context: Context): Edges {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      val insets = windowManager(context).currentWindowMetrics.windowInsets
      val all = insets.getInsets(WindowInsets.Type.systemGestures())
      val mandatory = insets.getInsets(WindowInsets.Type.mandatorySystemGestures())
      return Edges(
        maxOf(all.left, mandatory.left),
        maxOf(all.top, mandatory.top),
        maxOf(all.right, mandatory.right),
        maxOf(all.bottom, mandatory.bottom),
      )
    }
    val side = if (gestureNavigation(context)) frameworkDimen(context, "config_backGestureInset") else 0
    return Edges(side, 0, side, navigationBarBottom(context))
  }

  /** The side system-gesture zones only (`systemGestures`, as the side-zone checks have always read it). */
  fun sideGestureZones(context: Context): Edges {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      val all = windowManager(context).currentWindowMetrics.windowInsets.getInsets(WindowInsets.Type.systemGestures())
      return Edges(all.left, 0, all.right, 0)
    }
    val zones = gestureZones(context)
    return Edges(zones.left, 0, zones.right, 0)
  }

  /** Whether the user has gesture navigation on (API 29's `navigation_mode` 2); false below 29. */
  private fun gestureNavigation(context: Context): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
      runCatching { android.provider.Settings.Secure.getInt(context.contentResolver, "navigation_mode", 0) == 2 }
        .getOrDefault(false)

  @android.annotation.SuppressLint("DiscouragedApi", "InternalInsetResource")
  private fun frameworkDimen(context: Context, name: String): Int {
    val id = context.resources.getIdentifier(name, "dimen", "android")
    return if (id == 0) 0 else context.resources.getDimensionPixelSize(id)
  }
}
