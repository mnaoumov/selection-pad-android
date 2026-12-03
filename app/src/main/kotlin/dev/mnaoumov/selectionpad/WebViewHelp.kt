package dev.mnaoumov.selectionpad

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.webkit.WebView
import java.io.File

/**
 * What the pad tells the user when an app that is NOT a browser hides its selection
 * (`SelectionObserver.chromeHidesSelection`): the page is drawn by Android System WebView.
 *
 * A browser's flags page does nothing there. A tester read `disable flag "extended selection"` in
 * Outlook, whose mail is a WebView, and there was nothing to disable. WebView keeps its own flags, in
 * the WebView DevTools screen inside the WebView package. Read in Chromium's source on 2026-12-02
 * (`ProductionSupportedFlagList.java` and `content_features.cc` at each release tag): the flag is in
 * DevTools from 146 to 157, it is on by default from 156, and from 158 the flag is gone and every page
 * selection is announced the new way. On the rig, WebView 158's DevTools list no such flag.
 */
object WebViewHelp {

  /** The flag's name in WebView DevTools, which lists feature names and not the titles `chrome://flags` has. */
  const val FLAG_NAME = "AccessibilityExtendedSelection"

  /** The WebView versions whose DevTools list the flag. */
  private val VERSIONS_WITH_FLAG = 146..157

  /** Whether the hint in an app that is not a browser can offer a fix, and not only a reason. */
  enum class Fix { FLAG, NONE, UNKNOWN }

  /** The major version in [versionName], e.g. 158 from `158.0.8127.46`, or null where it is not one. */
  fun major(versionName: String?): Int? = versionName?.substringBefore('.')?.trim()?.toIntOrNull()

  /** Whether WebView [major] (null: not known) has the flag in its DevTools. */
  fun fix(major: Int?): Fix = when (major) {
    null -> Fix.UNKNOWN
    in VERSIONS_WITH_FLAG -> Fix.FLAG
    else -> Fix.NONE
  }

  /** The app's name: [label] from the package manager when it has one, else "This app". */
  fun appName(label: CharSequence?): String =
    label?.toString()?.trim()?.takeIf { it.isNotEmpty() } ?: "This app"

  /** The docked status line. It promises a fix only where there may be one. */
  fun status(app: String, fix: Fix): String =
    "$app hides the selected text from Selection Pad — tap here to " + if (fix == Fix.NONE) "see why" else "fix it"

  /** Why, in plain words, for the help screen. */
  fun why(app: String, major: Int?): String =
    "$app shows this text with Android System WebView, the part of Android that draws web pages inside other apps. " +
      "${if (major == null) "Your version of WebView" else "WebView $major"}, on this phone's version of Android, " +
      "does not tell other apps where the selected text is. Selection Pad then cannot see the selection, so its " +
      "buttons cannot move it. A browser's settings do not change this."

  /** The steps in order: empty where WebView has no such setting. */
  fun steps(app: String, fix: Fix): List<String> = if (fix == Fix.NONE) emptyList() else listOf(
    "Tap the button at the end of this page to open WebView DevTools, a screen of Android's own. It opens on its Flags page.",
    "If it asks to show notifications, allow it. It does not let you change a setting otherwise.",
    "In its search box, type: ${BrowserFlags.SEARCH}",
    "Set \"$FLAG_NAME\" to Disabled. If the pad covers it, tap \"${BrowserFlags.MOVE_PAD_CAPTION}\" on the pad first.",
    "Close $app fully: swipe it away in the list of recent apps. Then open it and select the text again.",
  )

  /** What to say after the steps, or in place of them. */
  fun missing(fix: Fix): String = when (fix) {
    Fix.FLAG ->
      "WebView keeps a notification up while a setting is changed. A later version of WebView (158 or newer) has " +
        "no such setting, so an update can bring the problem back."
    Fix.UNKNOWN ->
      "If WebView DevTools does not open, or the setting is not in it, your version of WebView does not let you " +
        "turn it off. $ANDROID_FIX"
    Fix.NONE ->
      "This version of WebView has no setting that changes this, so nothing on this phone can be switched to fix " +
        "it. $ANDROID_FIX Until then, drag the selection's own handles in this app."
  }

  private const val ANDROID_FIX =
    "Selections work again once this phone is updated to Android 17 (Android 16 QPR2 should also do)."

  /**
   * Whether [packageName] is a browser: one this app knows, or one that opens ANY web address. An
   * app that only opens its own site's links (Outlook, Gmail) does not match an address with no host,
   * which is how Android itself tells a browser.
   */
  fun isBrowser(context: Context, packageName: String?): Boolean {
    packageName ?: return false
    if (BrowserFlags.flagsAddress(packageName) != null) return true
    val anyPage = Intent(Intent.ACTION_VIEW, Uri.fromParts("https", "", null))
      .addCategory(Intent.CATEGORY_BROWSABLE)
      .setPackage(packageName)
    @Suppress("DEPRECATION")
    return runCatching {
      context.packageManager.queryIntentActivities(anyPage, PackageManager.MATCH_ALL).isNotEmpty()
    }.getOrDefault(false)
  }

  /** The package that draws WebViews on this phone, with its version, or null where it cannot be read. */
  private fun provider() = runCatching { WebView.getCurrentWebViewPackage() }.getOrNull()

  /**
   * The major version of WebView on this phone, or null. A debuggable build reads it from the marker file
   * `files/force-webview-version` instead, which is how the rig shows an older WebView's steps.
   */
  fun installedMajor(context: Context): Int? {
    if (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) {
      val marker = File(context.filesDir, "force-webview-version")
      if (marker.exists()) return major(runCatching { marker.readText() }.getOrNull())
    }
    return major(provider()?.versionName)
  }

  /** Opens WebView DevTools on its Flags page: the WebView package's own exported screen. */
  fun devTools(): Intent = Intent("com.android.webview.SHOW_DEV_UI")
    .setPackage(provider()?.packageName)
    .putExtra("fragment-id", FLAGS_FRAGMENT)
    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

  /** `FRAGMENT_ID_FLAGS` in WebView DevTools' `MainActivity`. */
  private const val FLAGS_FRAGMENT = 2
}