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

  /** A copy menu on screen: its top and bottom, and when it came up, or null where Android does not say (below 14). */
  class Menu(val top: Int, val bottom: Int, val shownAtMs: Long?)

  /**
   * Whether the user's last selection is in the drawn text and not in the app's text field, which can hold
   * one of its own behind it: the field goes on reporting that, and nothing reports the drawn text's.
   *
   * The drawn text's selection shows by its menu. A field's own menu sits beside the field, within [reach] of
   * it, so a menu further off is the drawn text's, and it counts where it came up after the field last
   * reported a selection. A message right beside the field cannot be told apart so, and then the field is stepped.
   */
  fun selectedAfterField(menus: List<Menu>, fieldTop: Int, fieldBottom: Int, fieldAtMs: Long, reach: Int): Boolean =
    menus.any { menu ->
      val gap = maxOf(fieldTop - menu.bottom, menu.top - fieldBottom)
      gap > reach && (menu.shownAtMs == null || menu.shownAtMs > fieldAtMs)
    }

  /** The app's name, which the package manager does not give for an app this one cannot see. */
  fun appName(packageName: String?): String? = APPS[packageName]
}
