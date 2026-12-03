package dev.mnaoumov.selectionpad

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** The app's process exits, as Android tells them, in the lifecycle file ([Diag.record]). */
internal object ExitLog {

  /** How many process exits one read asks the system for. */
  private const val EXITS_READ = 8

  /**
   * Writes the app's process exits since the last read to the lifecycle file: the system's own reason
   * for each, so a kill by the ROM, a crash and an update can be told apart afterwards.
   *
   * Called where the launcher, the tile or the notification is used, not only on a connect. On HyperOS
   * the service stayed down for days after a kill (2026-11-28), so nothing connected and the kill that
   * mattered was never written.
   */
  fun record(context: Context) {
    // The exit history is API 30; below it there is nothing to read.
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
    val settings = PadSettings(context.getSharedPreferences(PadSettings.FILE, Context.MODE_PRIVATE))
    val exits = runCatching {
      context.getSystemService(ActivityManager::class.java).getHistoricalProcessExitReasons(null, 0, EXITS_READ)
    }.getOrDefault(emptyList())
    val fresh = exits.filter { it.timestamp > settings.lastExitRecorded }.sortedBy { it.timestamp }
    for (exit in fresh) {
      val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(exit.timestamp))
      Diag.record(context, "exit: pid ${exit.pid} at $time, reason=${exit.reason} status=${exit.status} (${exit.description ?: "no description"})")
    }
    fresh.lastOrNull()?.let { settings.lastExitRecorded = it.timestamp }
  }
}
