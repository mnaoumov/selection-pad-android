package dev.mnaoumov.selectionpad

import android.content.ComponentName
import android.content.Context
import android.provider.Settings

/**
 * Whether the user has given this service an accessibility shortcut (the floating button, the
 * gesture or the volume keys).
 *
 * The service does not request the accessibility button: with `FLAG_REQUEST_ACCESSIBILITY_BUTTON`
 * in its static config, Android ties the service's enabled state to its shortcut, so the floating
 * button was forced on and removing it switched the service off (see
 * `accessibility_service_config.xml`). Without the flag a shortcut turns the whole service off and
 * on, and a service turned off that way has to be turned back on in Settings. So the launcher reads the assignment back
 * and, when there is one, warns and offers the page to remove it. No app can write that setting.
 */
object ButtonShortcut {
  /**
   * The `Settings.Secure` keys whose value lists the shortcut targets, as colon-separated flattened
   * component names. The constants are `@hide`, so they are spelled out. The gesture key is the
   * two-finger swipe on gesture navigation, absent on older platforms, which reads as empty. The
   * last is the volume-keys shortcut, which delivers the same click to a service that requests the
   * button.
   */
  val TARGET_KEYS = listOf(
    "accessibility_button_targets",
    "accessibility_gesture_targets",
    "accessibility_shortcut_target_service",
  )

  /**
   * Whether any of [targetLists] names the service [packageName]/[className], in the short
   * (`pkg/.Cls`) or the full form. Parsed by hand rather than by `ComponentName`, so a JVM test can
   * run it.
   */
  fun assigned(packageName: String, className: String, targetLists: List<String?>): Boolean =
    targetLists.filterNotNull().flatMap { it.split(':') }.any { entry ->
      val parts = entry.trim().split('/', limit = 2)
      if (parts.size != 2 || parts[0] != packageName) return@any false
      val cls = if (parts[1].startsWith('.')) packageName + parts[1] else parts[1]
      cls == className
    }

  fun assigned(service: ComponentName, targetLists: List<String?>): Boolean =
    assigned(service.packageName, service.className, targetLists)

  /** Whether this app's service has a shortcut on this device right now. */
  fun assignedHere(context: Context): Boolean {
    val lists = TARGET_KEYS.map { Settings.Secure.getString(context.contentResolver, it) }
    return assigned(ComponentName(context, AscAccessibilityService::class.java), lists)
  }

  /**
   * What the pad says when the service connects again after an unbind.
   *
   * **A closed tester met the trap as the first thing (2026-11-19):** "only the side button stays;
   * the panel appears for a while, then disappears and does not open any more". A tap on the floating
   * button turns the whole service off, so the pad vanishes and the button stays. When the service
   * comes back, it says why it went, because the user saw no reason.
   */
  enum class Reconnect {
    /** The last unbind came with no shortcut assigned: nothing to say. */
    NOTHING,

    /** It came with a shortcut, and the shortcut is still there, so the next tap will do it again. */
    STILL_ASSIGNED,

    /** It came with a shortcut, and the user has removed it since. */
    REMOVED,
  }

  fun reconnect(shortcutAtUnbind: Boolean, assignedNow: Boolean): Reconnect = when {
    !shortcutAtUnbind -> Reconnect.NOTHING
    assignedNow -> Reconnect.STILL_ASSIGNED
    else -> Reconnect.REMOVED
  }

  /**
   * Whether closing the pad has to say how to show it again: no toggle of the app's own is in reach, or
   * a shortcut is, and that one looks like the way back and turns the service off.
   */
  fun needsWayBack(tileInPanel: Boolean, notificationOn: Boolean, assignedNow: Boolean): Boolean =
    assignedNow || (!tileInPanel && !notificationOn)

  /**
   * Whether the launcher's switched-off row blames the shortcut: it was assigned when the service
   * last unbound, or it is assigned now. Android does not say what turned a service off, but with a
   * shortcut in place the shortcut is the likeliest cause, and removing it is right whatever the
   * cause was.
   */
  fun blamedForOff(shortcutAtUnbind: Boolean, assignedNow: Boolean): Boolean = shortcutAtUnbind || assignedNow
}
