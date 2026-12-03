package dev.mnaoumov.selectionpad

import android.graphics.Rect

/**
 * Whether the remembered announcement still describes something on screen.
 *
 * The last announcement is the only selection state there is, and leaving its app announces nothing.
 * A closed tester (2026-11-21) selected a word in Moon+ Reader with the pad saying "the selection is
 * scrolled out of view". The rig reproduces that line with a selection left behind in another screen
 * and a page that announces nothing in front.
 */
internal object RememberedSelection {

  /**
   * Whether the announcement was made in a window that is no longer on screen. A window whose package
   * cannot be read (null: one still animating in) may be the one, so it is not gone.
   *
   * The package alone decides where it is absent. Where it is present, the app may have moved on to
   * another screen of its own, so the node's window and the node itself both have to be gone: the
   * window's id alone is not trusted, because an embedded view's may not be listed.
   */
  fun gone(
    announcedPackage: String?,
    announcedWindow: Int?,
    windows: List<Pair<Int, String?>>,
    readable: () -> Boolean,
  ): Boolean {
    if (announcedPackage == null || windows.isEmpty()) return false
    if (windows.any { (_, owner) -> owner == null }) return false
    if (windows.none { (_, owner) -> owner == announcedPackage }) return true
    return announcedWindow != null && windows.none { (id, _) -> id == announcedWindow } && !readable()
  }

  /** Whether a box never was anywhere a handle could be: it was announced empty, or outside the page. */
  fun unusable(announced: Rect?, drawn: Rect?): Boolean =
    announced == null || announced.isEmpty || (drawn != null && !Rect.intersects(announced, drawn))
}
