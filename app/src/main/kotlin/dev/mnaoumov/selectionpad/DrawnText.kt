package dev.mnaoumov.selectionpad

/**
 * Apps that draw their text themselves and tell Android nothing about what is selected in it, so a new
 * selection is never announced either and asking for one cannot help (compare [ReselectAdvice]).
 *
 * Telegram, read in its own source at 13.4.3 (2026-12-03): `TextSelectionHelper` draws the highlight and
 * the handles and puts up its own toolbar, and the file sends no accessibility event and names no node.
 * The message's node carries text and no selection range. Its message field is an ordinary `EditText`
 * and works, and a page in its in-app browser is a WebView: [cannotHelp] is asked only where neither a
 * range nor a hidden page selection was found.
 *
 * Moon+ Reader was here until 2026-12-07: it announces nothing either, but its handles are views of their own,
 * which [DrawnHandles] drags.
 *
 * Only apps whose source was read, or that were run. A fork has its own package, and gets [ReselectAdvice]'s
 * one request.
 */
internal object DrawnText {

  private val APPS = mapOf(
    "org.telegram.messenger" to "Telegram",
    // The build from telegram.org, and the beta.
    "org.telegram.messenger.web" to "Telegram",
    "org.telegram.messenger.beta" to "Telegram",
  )

  /** Whether a new selection in [packageName] cannot help. [pageInFront]: a web page is on screen, which can announce one. */
  fun cannotHelp(packageName: String?, pageInFront: () -> Boolean): Boolean =
    packageName in APPS && !pageInFront()

  /** The app's name, which the package manager does not give for an app this one cannot see. */
  fun appName(packageName: String?): String? = APPS[packageName]
}
