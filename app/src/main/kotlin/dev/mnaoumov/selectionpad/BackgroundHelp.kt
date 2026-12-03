package dev.mnaoumov.selectionpad

import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Build
import java.io.File

/**
 * Which maker's own background switches the launcher screen names, beside Android's battery exemption.
 *
 * **HyperOS kills the process and does not start the service again.** A closed tester's log (2026-11-19
 * to 2026-11-28) lists exits with `reason=13` described as `SwipeUpClean` (the app swiped away in
 * Recents) and `clean_up_mem` (the system freeing memory). Accessibility settings then say "This
 * service is malfunctioning". That is Android's own crashed state: `AccessibilityUserState` moves a
 * service whose process died to its crashed list and skips it when it binds services, until the
 * service connects again by itself or the user turns it off and on (read in AOSP on 2026-12-03).
 */
internal object BackgroundHelp {

  /** Redmi and POCO devices mostly report Xiaomi as the maker; the sub-brands are here for those that do not. */
  private val XIAOMI = setOf("xiaomi", "redmi", "poco")

  fun isXiaomi(manufacturer: String): Boolean = manufacturer.trim().lowercase() in XIAOMI

  /** The maker's page on dontkillmyapp.com, which has none for Redmi or POCO (404 on 2026-12-03). */
  fun helpUrl(manufacturer: String): String {
    val maker = if (isXiaomi(manufacturer)) "xiaomi" else manufacturer.lowercase().replace(Regex("[^a-z0-9]"), "")
    return "https://dontkillmyapp.com/$maker"
  }

  /**
   * Whether the Xiaomi steps show. No public API tells an app whether Autostart is on, so the user says
   * the steps are done; a service found not running brings them back whatever the user said.
   */
  fun showsXiaomiSteps(xiaomi: Boolean, done: Boolean, notRunning: Boolean): Boolean = xiaomi && (!done || notRunning)

  /**
   * The device's maker. A debuggable build reads it from the marker file `files/force-manufacturer`
   * instead, which is how the rig shows another maker's steps.
   */
  fun manufacturer(context: Context): String {
    if (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) {
      val marker = File(context.filesDir, "force-manufacturer")
      if (marker.exists()) runCatching { marker.readText().trim() }.getOrNull()?.let { return it }
    }
    return Build.MANUFACTURER
  }
}
