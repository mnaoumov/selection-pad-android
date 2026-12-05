package dev.mnaoumov.selectionpad

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/**
 * The steps to turn off the browser flag that hides a selection from this app ([BrowserFlags]), or what
 * there is to do in an app that shows its page in a WebView ([WebViewHelp]),
 * opened by a tap on the pad's status line while it says so.
 *
 * A `chrome://` address cannot be opened from another app, so the screen copies it instead, and
 * opens the browser for the user to paste it. The pad steps aside while this screen is in front,
 * because its docked strip would cover the last steps and the buttons.
 */
class FlagHelpActivity : Activity() {

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    SystemBars.beforeContent(this)

    val browserPackage = intent.getStringExtra(EXTRA_PACKAGE)
    val column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    if (browserPackage == null || WebViewHelp.isBrowser(this, browserPackage)) {
      addBrowserHelp(column, browserPackage)
    } else {
      addWebViewHelp(column, browserPackage)
    }
    column.addView(
      Button(this).apply {
        text = getString(R.string.flag_help_done)
        setOnClickListener { finish() }
      }
    )

    val scroll = ScrollView(this).apply { addView(column) }
    SystemBars.fit(this, scroll, column, Edges(PADDING, PADDING * 2, PADDING, PADDING))
    setContentView(scroll)
  }

  private fun addBrowserHelp(column: LinearLayout, browserPackage: String?) {
    val browser = BrowserFlags.browserName(labelOf(this, browserPackage))
    val address = BrowserFlags.flagsAddress(browserPackage)
    val major = BrowserFlags.installedMajor(this, browserPackage)
    if (major != null && BrowserFlags.fix(major) == WebViewHelp.Fix.NONE) {
      // Chromium 158 removed the flag, so there are no steps to give, only the reason.
      Diag.log("flag help: $browserPackage is at Chromium $major, which has no such setting")
      column.addView(title(getString(R.string.flag_help_title_webview, browser)))
      column.addView(paragraph(BrowserFlags.whyNoFix(browser, major)))
      column.addView(paragraph(BrowserFlags.noFix()))
      return
    }
    Diag.log("flag help: showing the steps for ${browserPackage ?: "an unknown browser"} (flags page ${address ?: "not known"})")

    column.addView(title(getString(R.string.flag_help_title, browser)))
    column.addView(paragraph(BrowserFlags.why(browser)))
    BrowserFlags.steps(browser, address).forEachIndexed { index, step ->
      column.addView(paragraph("${index + 1}. $step"))
    }
    column.addView(paragraph(BrowserFlags.missing(browser)))

    if (address != null) {
      column.addView(
        Button(this).apply {
          text = getString(R.string.flag_help_copy, address)
          setOnClickListener {
            getSystemService(ClipboardManager::class.java)
              .setPrimaryClip(ClipData.newPlainText(address, address))
            Diag.log("flag help: copied the flags address")
            Toast.makeText(this@FlagHelpActivity, getString(R.string.flag_help_copied, address), Toast.LENGTH_LONG).show()
          }
        }
      )
    }
    val launch = browserPackage?.let { runCatching { packageManager.getLaunchIntentForPackage(it) }.getOrNull() }
    if (launch != null) {
      column.addView(
        Button(this).apply {
          text = getString(R.string.flag_help_open, browser)
          setOnClickListener {
            runCatching { startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
              .onSuccess { Diag.log("flag help: opening the browser") }
              .onFailure { Diag.log("flag help: opening the browser failed: $it") }
          }
        }
      )
    }
  }

  /** An app that is not a browser: its page is drawn by Android System WebView ([WebViewHelp]). */
  private fun addWebViewHelp(column: LinearLayout, appPackage: String) {
    val app = WebViewHelp.appName(labelOf(this, appPackage))
    val major = WebViewHelp.installedMajor(this)
    val fix = WebViewHelp.fix(major)
    Diag.log("flag help: $appPackage shows a WebView (version ${major ?: "not known"}), fix=$fix")

    column.addView(title(getString(R.string.flag_help_title_webview, app)))
    column.addView(paragraph(WebViewHelp.why(app, major)))
    WebViewHelp.steps(app, fix).forEachIndexed { index, step -> column.addView(paragraph("${index + 1}. $step")) }
    column.addView(paragraph(WebViewHelp.missing(fix)))
    if (fix == WebViewHelp.Fix.NONE) return
    column.addView(
      Button(this).apply {
        text = getString(R.string.flag_help_devtools)
        setOnClickListener {
          runCatching { startActivity(WebViewHelp.devTools()) }
            .onSuccess { Diag.log("flag help: opening WebView DevTools") }
            .onFailure {
              Diag.log("flag help: opening WebView DevTools failed: $it")
              Toast.makeText(this@FlagHelpActivity, R.string.flag_help_devtools_failed, Toast.LENGTH_LONG).show()
            }
        }
      }
    )
  }

  private fun title(text: String) = TextView(this).apply {
    this.text = text
    textSize = 22f
  }

  private fun paragraph(text: String) = TextView(this).apply {
    this.text = text
    textSize = 16f
    setPadding(0, PADDING / 2, 0, 0)
  }

  override fun onResume() {
    super.onResume()
    AscAccessibilityService.stepAside("the flag help screen")
  }

  override fun onPause() {
    AscAccessibilityService.comeBack()
    super.onPause()
  }

  companion object {
    /** The package of the browser whose selection is hidden. */
    const val EXTRA_PACKAGE = "dev.mnaoumov.selectionpad.extra.BROWSER_PACKAGE"

    private const val PADDING = 48

    /**
     * The app's own name for [packageName], or null when it cannot be read. The manifest's `<queries>`
     * for web links is what makes a browser's package visible here from API 30.
     */
    fun labelOf(context: Context, packageName: String?): CharSequence? {
      packageName ?: return null
      val pm = context.packageManager
      return runCatching { pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)) }.getOrNull()
    }
  }
}
