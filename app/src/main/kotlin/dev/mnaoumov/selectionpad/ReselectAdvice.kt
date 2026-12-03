package dev.mnaoumov.selectionpad

/**
 * Decides what to say when a selection is on screen and nothing has announced it: ask for a new
 * selection once, and never again once a new one came and was not announced either.
 *
 * A tester in Obsidian's reading mode (2026-11-21) read "tap elsewhere, then long-press" on every press,
 * did exactly that each time, and nothing changed. Asking is right the first time, because a selection
 * made before the pad connected is announced only when it changes. After that it is an act that cannot help.
 *
 * A new selection is told by its floating toolbar: tapping elsewhere takes that window down, and the next
 * selection puts up a window with another id.
 */
internal class ReselectAdvice {

  private var askedPackage: String? = null
  private var askedWindow: Int? = null
  private var unreported = false

  /** Whether the user has already been asked about this very selection, so nothing new can be expected of it. */
  fun askedAbout(packageName: String?, toolbarWindow: Int?): Boolean =
    packageName == askedPackage && (unreported || (toolbarWindow != null && toolbarWindow == askedWindow))

  /** True to ask for a new selection, false when one was already made in this app and not announced. */
  fun shouldAsk(packageName: String?, toolbarWindow: Int?): Boolean {
    if (packageName != askedPackage) {
      askedPackage = packageName
      askedWindow = toolbarWindow
      unreported = false
    } else if (!unreported && toolbarWindow != null && toolbarWindow != askedWindow) {
      unreported = true
    }
    return !unreported
  }

  /** A readable announcement arrived, so asking again makes sense from here on. */
  fun reset() {
    askedPackage = null
    askedWindow = null
    unreported = false
  }
}
