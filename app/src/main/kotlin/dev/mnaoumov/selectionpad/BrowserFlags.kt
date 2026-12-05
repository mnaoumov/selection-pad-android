package dev.mnaoumov.selectionpad

import android.content.Context
import android.content.pm.ApplicationInfo
import java.io.File

/**
 * What the pad tells the user when a Chromium browser hides its selection from this Android
 * (`SelectionObserver.chromeHidesSelection`), worded for the browser the selection is in.
 *
 * The check is about the Chromium ENGINE, so it fires in every Chromium browser, not only Chrome.
 * Until 2026-11-27 the status line always said "Chrome hides it: disable flag "extended selection"",
 * and a tester in Brave read it as wrong browser detection, and as jargon with no steps.
 *
 * Each browser keeps its flags page at its own address. Only Chrome's, `chrome://flags`, has been
 * opened on a device with this flag on it (the OnePlus 15, 2026-10-05). An app that shows pages in a
 * WebView is not a browser and has no flags page: [WebViewHelp]. The others are the
 * addresses those browsers document for their flags page. Whether each one lists the flag is not
 * measured, so the help screen says what to do when it is not there. A browser not listed here gets
 * "its flags page", never a guessed address.
 *
 * From Chromium 158 the flag is gone, read in Chromium's source at each release tag on 2026-12-02:
 * no `chrome://flags` entry, and every page selection is announced from the frame's root. On the
 * owner's phone (2026-12-04) Chrome 158.0.8127.107's flags page has no such entry. So a browser at 158
 * or newer gets the reason and no steps ([fix]), as WebView does ([WebViewHelp]).
 */
object BrowserFlags {

  /** The flag's title in the flags page, which a search there finds. */
  const val FLAG_TITLE = "Accessibility Extended Selection"

  /** The words to type in the flags page's search box. */
  const val SEARCH = "extended selection"

  /** The caption of the pad's button that moves it off the bottom of the screen (`Pad.edgeLabel`). */
  const val MOVE_PAD_CAPTION = "to top"

  /** A browser's flags page, by package. */
  private val FLAGS_ADDRESS = mapOf(
    "com.android.chrome" to "chrome://flags",
    "com.chrome.beta" to "chrome://flags",
    "com.chrome.dev" to "chrome://flags",
    "com.chrome.canary" to "chrome://flags",
    "org.chromium.chrome" to "chrome://flags",
    "com.brave.browser" to "brave://flags",
    "com.brave.browser_beta" to "brave://flags",
    "com.brave.browser_nightly" to "brave://flags",
    "com.microsoft.emmx" to "edge://flags",
    "com.vivaldi.browser" to "vivaldi://flags",
    "com.opera.browser" to "opera://flags",
    "com.kiwibrowser.browser" to "chrome://flags",
    "com.sec.android.app.sbrowser" to "internet://flags",
  )

  /**
   * The browsers whose `versionName` starts with the Chromium major they are built on. Brave, Vivaldi,
   * Opera and Samsung Internet number their own releases, so their Chromium version cannot be read and
   * they keep the steps, with the note that the setting may be missing.
   */
  private val CHROMIUM_NUMBERED = setOf(
    "com.android.chrome", "com.chrome.beta", "com.chrome.dev", "com.chrome.canary",
    "org.chromium.chrome", "com.microsoft.emmx", "com.kiwibrowser.browser",
  )

  /** The first Chromium major without the flag. */
  const val FIRST_WITHOUT_FLAG = 158

  /** The Chromium major of [packageName] at [versionName], or null where its version does not say. */
  fun chromiumMajor(packageName: String?, versionName: String?): Int? =
    if (packageName in CHROMIUM_NUMBERED) WebViewHelp.major(versionName) else null

  /** Whether the browser at Chromium [major] (null: not known) still has the flag. */
  fun fix(major: Int?): WebViewHelp.Fix = when {
    major == null -> WebViewHelp.Fix.UNKNOWN
    major >= FIRST_WITHOUT_FLAG -> WebViewHelp.Fix.NONE
    else -> WebViewHelp.Fix.FLAG
  }

  /**
   * The Chromium major of the installed [packageName], or null. A debuggable build reads the version
   * from the marker file `files/force-browser-version` instead, which is how the rig, whose Chrome is
   * 145, shows what a browser at 158 gets.
   */
  fun installedMajor(context: Context, packageName: String?): Int? {
    packageName ?: return null
    if (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) {
      val marker = File(context.filesDir, "force-browser-version")
      if (marker.exists()) return chromiumMajor(packageName, runCatching { marker.readText() }.getOrNull())
    }
    val version = runCatching { context.packageManager.getPackageInfo(packageName, 0).versionName }.getOrNull()
    return chromiumMajor(packageName, version)
  }

  /** The flags page of the browser [packageName], or null where it is not known. */
  fun flagsAddress(packageName: String?): String? = packageName?.let { FLAGS_ADDRESS[it] }

  /**
   * The browser the launcher's hint gives the steps for: the default browser where its flags page is
   * known, else the first one installed whose page is, else null. Never a browser outside the table,
   * because it may not be a Chromium one, and then it has no such flag.
   */
  fun forLauncher(defaultBrowser: String?, isInstalled: (String) -> Boolean): String? =
    defaultBrowser?.takeIf { it in FLAGS_ADDRESS } ?: FLAGS_ADDRESS.keys.firstOrNull(isInstalled)

  /**
   * The browser's name: [label] from the package manager when it has one, else "This browser".
   * Trimmed, because a label can carry stray spaces.
   */
  fun browserName(label: CharSequence?): String =
    label?.toString()?.trim()?.takeIf { it.isNotEmpty() } ?: "This browser"

  /**
   * The docked status line: who hides what, and that a tap says how to fix it. It has two lines at
   * 360 dp and shrinks its text to fit, so the steps themselves go on the screen the tap opens.
   */
  fun status(browser: String, fix: WebViewHelp.Fix = WebViewHelp.Fix.UNKNOWN): String =
    "$browser hides the selected text from Selection Pad — tap here to " +
      if (fix == WebViewHelp.Fix.NONE) "see why" else "fix it"

  /** Why, for a browser at Chromium [major], which has no setting left to turn off ([fix] is NONE). */
  fun whyNoFix(browser: String, major: Int): String =
    "$browser $major, on this phone's version of Android, does not tell other apps where the selected text is. " +
      "Selection Pad then cannot see the selection, so its buttons cannot move it. Older versions had a setting, " +
      "\"$FLAG_TITLE\", that changed this. From version $FIRST_WITHOUT_FLAG it is gone, so nothing in $browser " +
      "can be switched to fix it."

  /** What to say in place of the steps where there is no setting. */
  fun noFix(): String = "${WebViewHelp.ANDROID_FIX} Until then, drag the selection's own handles in the browser."

  /** Why, in plain words, for the help screen. */
  fun why(browser: String): String =
    "$browser has a setting, \"$FLAG_TITLE\", that stops it telling other apps where the selected " +
      "text is, on this phone's version of Android. Selection Pad then cannot see the selection, so its " +
      "buttons cannot move it. Turning that one setting off fixes it."

  /** The steps for the browser [browser] whose flags page is [address] (null: not known), in order. */
  fun steps(browser: String, address: String?): List<String> = listOf(
    if (address != null) {
      "Open $browser, type $address in the address bar and open it. The button below copies the address."
    } else {
      "Open $browser and go to its flags page. In most Chromium browsers that is chrome://flags, typed in the address bar."
    },
    "In the flags page's search box, type: $SEARCH",
    "Set \"$FLAG_TITLE\" to Disabled.",
    // The button is at the bottom of the page, under a bottom-docked pad and partly under its minimised handle.
    "Tap Relaunch at the bottom of the page, so $browser restarts with the change. " +
      "If the pad covers it, tap \"$MOVE_PAD_CAPTION\" on the pad first.",
    "Select the text again. The pad can see it now.",
  )

  /** What to say when the flag is not there, which this app has not been able to check for every browser. */
  fun missing(browser: String): String =
    "If the flags page does not open, or the setting is not in it, this version of $browser does not let you " +
      "turn it off, and Selection Pad cannot see its selections until Android on this phone is updated."
}
