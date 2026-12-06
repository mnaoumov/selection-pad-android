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
 * Moon+ Reader, measured on the rig at 10.8 (2026-12-06, the free build; Pro is the same reader): the page is
 * one custom `View` (`txtTextView01`) with no text in the tree, the selection is never announced, and its menu (`HighlightBar`)
 * is drawn inside the reader's own window, so no toolbar window shows either. Its two handles are views of
 * their own (`dot1`, `dot2`), which nothing here drives yet.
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
    "com.flyersoft.moonreader" to "Moon+ Reader",
    // Pro.
    "com.flyersoft.moonreaderp" to "Moon+ Reader",
  )

  /** Whether a new selection in [packageName] cannot help. [pageInFront]: a web page is on screen, which can announce one. */
  fun cannotHelp(packageName: String?, pageInFront: () -> Boolean): Boolean =
    packageName in APPS && !pageInFront()

  /** Apps whose selection menu is drawn inside their own window, so no toolbar window says a selection is up. */
  private val MENU_IN_PAGE = setOf("com.flyersoft.moonreader", "com.flyersoft.moonreaderp")

  /**
   * Whether [packageName] puts up no toolbar window for its selection. There "long-press a word first" would
   * be wrong whether or not a word is selected, because no selection in it is ever seen.
   */
  fun menuInPage(packageName: String?): Boolean = packageName in MENU_IN_PAGE

  /** The app's name, which the package manager does not give for an app this one cannot see. */
  fun appName(packageName: String?): String? = APPS[packageName]
}
