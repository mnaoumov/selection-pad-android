package dev.mnaoumov.selectionpad

import android.app.Activity
import android.os.Bundle
import android.webkit.WebView
import android.widget.FrameLayout

/**
 * A **debug-only** page in a WebView, the shape of an app that shows pages without being a browser.
 *
 * The page is a string, so it needs no network and no INTERNET permission. Rows of known text, well
 * below the top, so the selection's toolbar stays above the handle.
 *
 * Lives in `src/debug`, so it cannot reach a release build.
 */
class WebViewTargetActivity : Activity() {

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    val web = WebView(this)
    web.loadDataWithBaseURL(null, PAGE, "text/html", "utf-8", null)
    setContentView(FrameLayout(this).apply { addView(web) })
  }

  companion object {
    private val PAGE = buildString {
      append("<html lang=en><meta name=viewport content='width=device-width'>")
      append("<body style='margin:16px;padding-top:200px;font:20px sans-serif'>")
      for (row in 1..9) append("<p>Row 00$row has alpha bravo here</p>")
      append("</body></html>")
    }
  }
}
