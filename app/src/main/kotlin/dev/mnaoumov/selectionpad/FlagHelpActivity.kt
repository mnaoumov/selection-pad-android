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
 * The steps to turn off the browser flag that hides a selection from this app ([BrowserFlags]),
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
    val browser = BrowserFlags.browserName(labelOf(this, browserPackage))
    val address = BrowserFlags.flagsAddress(browserPackage)
    Diag.log("flag help: showing the steps for ${browserPackage ?: "an unknown browser"} (flags page ${address ?: "not known"})")

    val column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    column.addView(
      TextView(this).apply {
        text = getString(R.string.flag_help_title, browser)
        textSize = 22f
      }
    )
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
