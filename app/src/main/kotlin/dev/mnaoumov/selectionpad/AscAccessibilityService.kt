package dev.mnaoumov.selectionpad

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.PointF
import android.os.Handler
import android.os.Looper
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent

/**
 * Cursor and selection control where no keyboard can reach: text that is selectable by touch but not
 * editable — a web page in a browser, a read-only view.
 *
 * The mechanism, established by two spikes before a line of this was written: the accessibility
 * *selection actions* stop at the same editable-buffer boundary `InputConnection` does, but
 * `dispatchGesture` does not, because it drives the target app's **own** selection UI. So the pad
 * moves the handles the app already draws, and its reach is "anywhere the user could already select
 * by touch".
 *
 * **It never reads the text.** Offsets, lengths and rectangles are the entire signal; see
 * [SelectionObserver].
 */
class AscAccessibilityService : AccessibilityService(), GestureDispatcher {

  private val handler = Handler(Looper.getMainLooper())
  private val observer = SelectionObserver()
  private val locator = HandleLocator { resources.displayMetrics.density }
  private val hiddenProbe = HiddenSelectionProbe(handler)

  /** The last point a dispatched stroke visited, and when: where a moved hidden selection is looked for first. */
  private var lastStrokePoint: PointF? = null
  private var lastStrokeAtMs = 0L

  /** A hidden announcement came while a probe was running, so the probe runs again when it ends. */
  private var hiddenAgain = false

  /** Whether a hidden announcement that came during a probe was the user's, between presses. */
  private var hiddenUserMade = false

  /** The last hidden selection the probe read: what a new one is judged fresh against. */
  private var lastHiddenRead: SelectionObserver.Snapshot? = null

  private lateinit var driver: SelectionDriver
  private var pad: Pad? = null
  private var mask: ToolbarMask? = null
  private var note: OverlayNote? = null
  private var settings: PadSettings? = null

  /** Last rectangle the mask was told to cover, so the log records changes rather than every event. */
  private var maskedBounds: android.graphics.Rect? = null

  /** The pad's rectangle where it cut into that one, for the same log. */
  private var maskCutBy: android.graphics.Rect? = null

  /** When the target app last had a toolbar on screen, for the linger above. */
  private var toolbarLastSeenAtMs = 0L

  /** One press at a time: the loop reads the result of each gesture before deciding the next. */
  private var busy = false

  /**
   * The synthetic finger that does not lift between corrections (the held-pointer fix).
   *
   * Built on the raw `dispatchGesture` rather than on [dispatch], because a chain needs the
   * gesture-level `Boolean` — "accepted for dispatch" — to tell a refusal apart from a cancellation,
   * and [dispatch] folds both into its callback.
   */
  private val heldPointer = HeldPointer(
    onScreen = ::onScreen,
    dispatch = { gesture, onFinished ->
      val callback = object : GestureResultCallback() {
        override fun onCompleted(gestureDescription: GestureDescription?) = finish(true)
        override fun onCancelled(gestureDescription: GestureDescription?) = finish(false)
        private fun finish(completed: Boolean) {
          runCatching { onFinished(completed) }
            .onFailure { Diag.log("held: a link's follow-up threw ${it::class.java.simpleName}: ${it.message}") }
        }
      }
      dispatchGesture(gesture, callback, null)
    },
    edgeLeadPx = ::edgeLead,
  )

  /**
   * The command a run is repeating, or null when nothing is running.
   *
   * A run continues with **no finger on the glass** (see [Pad.holdable]): the fast path holds a
   * synthetic pointer down for the whole step, and any real touch ends the target app's tracking of
   * it. So this is set when a long press is RELEASED and cleared by the next touch, rather than
   * tracking a finger that is still down.
   */
  private var repeating: PadCommand? = null

  override fun onCreate() {
    super.onCreate()
    Diag.record(this, "service: created")
  }

  override fun onDestroy() {
    Diag.record(this, "service: destroyed")
    super.onDestroy()
  }

  /**
   * `adb shell dumpsys activity service dev.mnaoumov.selectionpad/.AscAccessibilityService` prints the
   * lifecycle ring. That is how a release build's ring is read over adb, where `run-as` is refused.
   * The system lets only a caller holding `DUMP` reach this, which the shell does and no ordinary app
   * can, and the ring holds no page text (`Diag`).
   */
  override fun dump(fd: java.io.FileDescriptor?, writer: java.io.PrintWriter, args: Array<out String>?) {
    val lines = Diag.lifecycleLines(this)
    writer.println("${Diag.LIFECYCLE_FILE}: ${lines.size} line(s)")
    lines.forEach(writer::println)
  }

  override fun onServiceConnected() {
    super.onServiceConnected()

    // The rig is API 37, so only this reproduces a 36.0 device's blind Chrome there. A debuggable
    // build alone can be given the file: `adb shell run-as dev.mnaoumov.selectionpad touch files/<name>`.
    val debuggable = applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0
    // And for the handset's service that stayed enabled with no instance running: this connect is
    // left inert, so the tile, the notification and the launcher see the service not running.
    val markerUnbound = java.io.File(filesDir, FORCE_NOT_RUNNING)
    if (debuggable && markerUnbound.exists()) {
      markerUnbound.delete()
      Diag.record(this, "debug: leaving this connection inert, as if the service were not running")
      return
    }
    ExitLog.record(this)
    observer.forceNoExtendedSelection = debuggable && java.io.File(filesDir, FORCE_NO_EXTENDED_SELECTION).exists()
    if (observer.forceNoExtendedSelection) Diag.log("debug: treating the platform as below 36.1")
    // A reader that would wait for Chromium's late root announcement asks the probe straight away.
    observer.probeNow = { resolveHidden(userMade = false, then = null) }
    // Mid-press a hidden selection is resolved by the probe; between presses, at the next press.
    observer.hiddenResolver = {
      if (busy) {
        resolveHidden(userMade = awaitingAnnouncement, then = null)
        true
      } else {
        false
      }
    }
    observer.userMadeNow = { !busy || awaitingAnnouncement }
    observer.forceNoAnnouncements = debuggable && java.io.File(filesDir, FORCE_NO_ANNOUNCEMENTS).exists()
    if (observer.forceNoAnnouncements) Diag.log("debug: dropping every selection announcement")
    // And for the handset's Chrome 154, which announced a seam beside a bare `<sup>` from the `<p>`.
    observer.forceContainerFrame = debuggable && java.io.File(filesDir, FORCE_CONTAINER_FRAME).exists()
    if (observer.forceContainerFrame) Diag.log("debug: announcing every leaf's selection in its container's frame")
    // Likewise for a node that never answers a per-character ask, which the rig's Chromium answers.
    locator.forceRefuseCharacterRects = debuggable && java.io.File(filesDir, FORCE_REFUSE_CHARACTER_RECTS).exists()
    if (locator.forceRefuseCharacterRects) Diag.log("debug: refusing every per-character ask")
    // And for a ROM whose own edge gesture takes a touch the target app excluded, which AOSP does not.
    forceSwallowEdgeZone = debuggable && java.io.File(filesDir, FORCE_SWALLOW_EDGE_ZONE).exists()
    if (forceSwallowEdgeZone) Diag.log("debug: swallowing every handle touch-down in a side gesture zone")
    Diag.log("side gesture zones: ${sideGestureZones()}")

    driver = SelectionDriver(
      gestures = this,
      observer = observer,
      locator = locator,
      handler = handler,
      toolbarBounds = {
        locator.toolbarBounds(
          windows = windows.orEmpty(),
          packageName = observer.latest?.packageName,
          screenWidth = screenWidth(),
        )
      },
      contentBand = ::contentBand,
      foreignWindowAt = ::foreignWindowAt,
      windowRoots = { packageName ->
        windows.orEmpty().mapNotNull { window -> window.root?.takeIf { it.packageName?.toString() == packageName } }
      },
    )
    driver.onActiveEdgeReset = { pad?.showStatus(PadStatus.NEW_SELECTION) }
    // And for a page scroll that falls short mid-document, which the rig's Chrome never does by itself.
    driver.forceShortScroll = debuggable && java.io.File(filesDir, FORCE_SHORT_SCROLL).exists()
    if (driver.forceShortScroll) Diag.log("debug: every page scroll swipes a quarter of its distance")
    // And for a page swipe that scrolls nothing mid-document, which the rig's Chrome does only now and then.
    driver.forceDeadSwipe = debuggable && java.io.File(filesDir, FORCE_DEAD_SWIPE).exists()
    if (driver.forceDeadSwipe) Diag.log("debug: a page step's first scroll swipe is not dispatched")
    // And for the handset's silent move onto a node's last caret below the document's last text.
    driver.forceSilentNodeEnd = debuggable && java.io.File(filesDir, FORCE_SILENT_NODE_END).exists()
    if (driver.forceSilentNodeEnd) Diag.log("debug: the move onto a node's last caret after a page drag stays in the empty space")
    // And for the handset's moving node that stops answering refresh() while still drawn.
    driver.forceStaleSource = debuggable && java.io.File(filesDir, FORCE_STALE_SOURCE).exists()
    if (driver.forceStaleSource) Diag.log("debug: the moving edge's node refuses refresh() once per announcement")
    // And for Chrome re-anchoring a selection at the start of a handle drag.
    driver.forceReanchor = debuggable && java.io.File(filesDir, FORCE_REANCHOR).exists()
    if (driver.forceReanchor) Diag.log("debug: a held char grab's landing reads as re-anchored")
    // And for a stop touch that lands while a held char grab is down.
    driver.forceStopAfterGrab = debuggable && java.io.File(filesDir, FORCE_STOP_AFTER_GRAB).exists()
    if (driver.forceStopAfterGrab) Diag.log("debug: a stop is requested as each held char grab is judged")

    val settings = PadSettings(getSharedPreferences(PadSettings.FILE, MODE_PRIVATE))
    this.settings = settings
    settings.serviceConnectedOnce = true

    note = OverlayNote(this, getSystemService(WindowManager::class.java))
    mask = ToolbarMask(this, getSystemService(WindowManager::class.java)).also {
      if (settings.menuMasked) it.toggle()
    }

    pad = Pad(
      context = this,
      windowManager = getSystemService(WindowManager::class.java),
      onTap = ::onTap,
      onRepeat = ::onRepeat,
      onStopRepeat = ::onStopRepeat,
      onSwapEdge = ::onSwapEdge,
      onToggleMenu = ::onToggleMenu,
      onClose = ::closeByUser,
      onOpenApp = ::openApp,
      settings = settings,
    ).also { it.setMenuMasked(settings.menuMasked) }

    /*
     * A connect is not always the user turning the service on. A ROM's battery manager can kill the
     * process, and the accessibility manager then restarts the service (measured in [PadSettings]),
     * so a pad the user closed has to stay closed here.
     */
    val turnedOn = settings.offSinceConnect
    settings.offSinceConnect = false
    val wasVisible = settings.padVisible
    val visible = ServiceStatus.showOnConnect(wasVisible, turnedOn)
    if (visible != wasVisible) settings.padVisible = visible
    // A restart can come while the phone is locked, and the pad must not appear on the lock screen.
    locked = deviceLocked()
    Diag.record(this, "service connected (pad was ${if (wasVisible) "visible" else "hidden"}${if (visible != wasVisible) ", showing it because the service was turned on" else ""}, ${settings.mode}, locked=$locked)")
    /*
     * EXPORTED, because SystemUI sends USER_PRESENT under its own uid, not the system's, and a
     * NOT_EXPORTED receiver hears only its own app and the system: measured on the rig, the unlock
     * never arrived. All three actions are protected broadcasts, so no other app can send them.
     */
    registerReceiver(lockReceiver, android.content.IntentFilter().apply {
      addAction(android.content.Intent.ACTION_SCREEN_OFF)
      addAction(android.content.Intent.ACTION_SCREEN_ON)
      addAction(android.content.Intent.ACTION_USER_PRESENT)
    }, if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) RECEIVER_EXPORTED else 0)
    // Published first, so the toggles the lock gate refreshes see the service running.
    connected = this
    // A connect can come with Settings already in front (the user just turned the service on there),
    // so that is read first and the pad does not flash up over it.
    updateSettingsInFront()
    applyLockGate()
    tellWhyItWasOff(settings)

    /*
     * No accessibility-button callback: the static config must not request the button (see the
     * comment in accessibility_service_config.xml), and without that request a click never reaches
     * the service. A shortcut the user assigns would turn the whole service on and off instead,
     * which the launcher warns about ([ButtonShortcut]).
     */
    refreshToggles(this)
  }

  /**
   * After an unbind that came with a shortcut assigned, the pad's status line says what turned the
   * service off, once ([ButtonShortcut.reconnect]). A tester saw the pad vanish with no reason given.
   */
  private fun tellWhyItWasOff(settings: PadSettings) {
    val notice = ButtonShortcut.reconnect(settings.shortcutAtUnbind, ButtonShortcut.assignedHere(this))
    settings.shortcutAtUnbind = false
    val text = when (notice) {
      ButtonShortcut.Reconnect.NOTHING -> return
      ButtonShortcut.Reconnect.STILL_ASSIGNED -> getString(R.string.reconnect_shortcut_still_there)
      ButtonShortcut.Reconnect.REMOVED -> getString(R.string.reconnect_shortcut_removed)
    }
    Diag.record(this, "button: the last unbind came with a shortcut — telling the user (${notice.name})")
    // A tap opens the launcher screen, which carries the steps to remove the shortcut.
    pad?.showStatus(text) { openApp() }
  }

  /**
   * What the pad's own `✕` does. Where nothing on screen brings the pad back, or a shortcut that would
   * turn the whole service off is there to be tapped instead, it also says what does.
   */
  private fun closeByUser() {
    closePad()
    val settings = settings ?: return
    if (ButtonShortcut.needsWayBack(settings.tileInPanel, settings.notificationOn, ButtonShortcut.assignedHere(this))) {
      // Not a Toast: the system drops a toast from the service while the app may not post notifications (OverlayNote).
      note?.show(getString(R.string.pad_closed_way_back))
    }
  }

  /** Closes the pad: the service stays connected, the overlay goes. */
  private fun closePad() {
    repeating = null
    settings?.padVisible = false
    mask?.hide()
    pad?.hide()
    refreshToggles(this)
  }

  /**
   * Whether the device is locked right now ([LockGate.locked]). Tracked from the screen broadcasts
   * below, and read once at connect, because nothing announces the state a service is born into.
   */
  private var locked = false

  private fun deviceLocked(): Boolean = LockGate.locked(
    interactive = getSystemService(android.os.PowerManager::class.java).isInteractive,
    keyguardLocked = getSystemService(android.app.KeyguardManager::class.java).isKeyguardLocked,
  )

  /**
   * Hides the pad at screen-off and puts it back at unlock, when the user had it showing.
   *
   * Screen-off rather than the keyguard appearing, because it is the one moment that always comes
   * first: the keyguard is drawn while the screen is still off, so a pad hidden then is never seen on
   * it. A screen that comes back on with no keyguard (no lock set) sends no `USER_PRESENT` on every
   * ROM, so `SCREEN_ON` asks the keyguard itself.
   */
  private val lockReceiver = object : android.content.BroadcastReceiver() {
    override fun onReceive(context: android.content.Context?, intent: android.content.Intent?) {
      locked = when (intent?.action) {
        android.content.Intent.ACTION_SCREEN_OFF -> true
        android.content.Intent.ACTION_USER_PRESENT -> false
        android.content.Intent.ACTION_SCREEN_ON -> deviceLocked()
        else -> return
      }
      Diag.log("lock: ${intent.action?.substringAfterLast('.')} -> locked=$locked")
      applyLockGate()
    }
  }

  /** Shows or hides the pad so it shows exactly when the user wants it and the device is unlocked. */
  private fun applyLockGate() {
    val pad = pad ?: return
    val settings = settings ?: return
    when (LockGate.action(settings.padVisible, locked, pad.isShowing, asideFor != null || asideForSettings())) {
      LockGate.Action.SHOW -> {
        Diag.log("lock: showing the pad")
        pad.show()
        refreshMask()
      }
      LockGate.Action.HIDE -> {
        Diag.log(
          when {
            locked -> "lock: hiding the pad while the device is locked"
            asideFor != null -> "aside: hiding the pad for $asideFor"
            else -> "aside: hiding the pad while Settings is in front"
          },
        )
        repeating = null
        mask?.hide()
        maskedBounds = null
        pad.hide()
      }
      LockGate.Action.NONE -> return
    }
    refreshToggles(this)
  }

  /**
   * Whether the user wants the pad on screen, which is what the tile and the accessibility button
   * show and toggle. It differs from [Pad.isShowing] only while the device is locked.
   */
  private fun padWanted(): Boolean? {
    val pad = pad ?: return null
    return if (locked || asideFor != null || asideForSettings()) settings?.padVisible ?: pad.isShowing else pad.isShowing
  }

  /** Whether the topmost application window belongs to Settings ([LockGate.settingsAside]). */
  private var settingsInFront = false

  /** Whether the user asked for the pad while Settings was in front, which keeps it there until Settings goes. */
  private var shownOverSettings = false

  private val recheckSettingsInFront = Runnable { updateSettingsInFront() }

  /** How many rechecks in a row found the top window with no tree, so a rootless one cannot poll for ever. */
  private var settingsRechecks = 0

  private fun asideForSettings(): Boolean = LockGate.settingsAside(settingsInFront, shownOverSettings)

  /**
   * Re-reads which app owns the topmost application window, and steps the pad aside or brings it
   * back when Settings comes or goes. The window list is ordered top first. A Settings dialog is an
   * application window of Settings itself, so it counts the same as the page under it.
   */
  private fun updateSettingsInFront() {
    handler.removeCallbacks(recheckSettingsInFront)
    val listed = windows.orEmpty()
    val window = listed.firstOrNull { it.type == android.view.accessibility.AccessibilityWindowInfo.TYPE_APPLICATION }
    // Straight after a connect the window list can still be empty; the active window answers then.
    val top = if (listed.isEmpty()) {
      rootInActiveWindow?.packageName?.toString() ?: return
    } else {
      (window ?: return).root?.packageName?.toString()
    }
    if (top == null) {
      // A window still animating in can have no tree yet, and skipping it would read the one under it.
      if (settingsRechecks++ < SETTINGS_RECHECKS) handler.postDelayed(recheckSettingsInFront, SETTINGS_RECHECK_MS)
      return
    }
    settingsRechecks = 0
    val now = top in LockGate.SETTINGS_PACKAGES
    if (now == settingsInFront) return
    settingsInFront = now
    if (!now) shownOverSettings = false
    Diag.log("aside: Settings ${if (now) "came to the front" else "left the front"}")
    applyLockGate()
  }

  /**
   * What the pad is stepping aside for right now, or null. Set while a system dialog the app asked
   * for is up ([stepAside]), so the overlay, which draws above SystemUI's dialogs, does not cover its
   * buttons. It never writes [PadSettings.padVisible], so a pad the user closed stays closed after.
   */
  private var asideFor: String? = null

  /** The safety net under [stepAside], in case the dialog's answer never arrives. */
  private val comeBackAnyway = Runnable {
    Diag.log("aside: no answer after ${ASIDE_TIMEOUT_MS}ms — bringing the pad back")
    comeBackNow()
  }

  private fun comeBackNow() {
    handler.removeCallbacks(comeBackAnyway)
    if (asideFor == null) return
    Diag.log("aside: done with $asideFor")
    asideFor = null
    applyLockGate()
  }

  override fun onUnbind(intent: android.content.Intent?): Boolean {
    // A tap on the floating accessibility button turns the whole service off and unbinds it, so the
    // shortcut's presence here is the best evidence of what made the pad vanish.
    val shortcut = runCatching { ButtonShortcut.assignedHere(this) }.getOrDefault(false)
    Diag.record(
      this,
      "service: unbound (${if (connected === this) "the connected instance" else "an instance that was not connected"}, " +
        "shortcut ${if (shortcut) "assigned" else "not assigned"})",
    )
    if (connected === this) settings?.shortcutAtUnbind = shortcut
    // The enabled list is what triggers the unbind, so it already says whether somebody turned the service off.
    if (connected === this && !runCatching { ServiceStatus.enabled(this) }.getOrDefault(true)) settings?.offSinceConnect = true
    if (connected === this) connected = null
    runCatching { unregisterReceiver(lockReceiver) }
    handler.removeCallbacks(comeBackAnyway)
    handler.removeCallbacks(recheckSettingsInFront)
    asideFor = null
    // An overlay that outlives its service cannot be told to go away.
    mask?.hide()
    mask = null
    note?.hide()
    note = null
    pad?.hide()
    pad = null
    refreshToggles(this)
    return super.onUnbind(intent)
  }

  override fun onAccessibilityEvent(event: AccessibilityEvent?) {
    if (event == null) return
    if (hiddenProbe.onEvent(event)) return
    if (event.eventType == AccessibilityEvent.TYPE_WINDOWS_CHANGED ||
      event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
    ) {
      updateSettingsInFront()
      // The navigation bar appearing (a boot-time connect before SystemUI is ready) is a window change.
      if (event.eventType == AccessibilityEvent.TYPE_WINDOWS_CHANGED) pad?.refitDock("windows changed")
    }
    /*
     * The previous snapshot has to be taken BEFORE the observer overwrites it, because what the
     * driver needs from an event is not its contents but how it differs from what came before: a
     * selection whose BOTH edges changed is a new one, and a long-press snaps a whole word, so both
     * of its edges are word boundaries the pad can have for nothing.
     *
     * Offered only between presses. Mid-press every announcement is ours, and our own steps are
     * already accounted for where they are made.
     */
    val previous = observer.latest
    val announcedBefore = observer.announced
    val changed = observer.onEvent(event)
    // During a press too: the repeat this looks for comes while the pad holds the handle.
    if (changed && ::driver.isInitialized) observer.announced?.let { driver.noteEnd(announcedBefore, it) }
    if (changed && observer.latest?.isEmpty() == false) reselectAdvice.reset()
    // A press still waiting for its selection to be announced has not moved anything yet.
    if (changed && (!busy || awaitingAnnouncement) && ::driver.isInitialized) {
      driver.noteSelectionEvent(previous)
      /*
       * Ask Chrome to measure the new selection's characters NOW, so that the press which follows
       * can be answered at all. On page content the first such request only starts the work — see
       * [HandleLocator.primeCharacterRects], which is the whole of the wrapped-node fix and what
       * makes a one-line node's first press measured rather than averaged — and this
       * announcement is the one moment reliably hundreds of milliseconds ahead of a press.
       */
      observer.latest?.let { locator.primeCharacterRects(it, driver.activeEdge) }
    }
    // The toolbar comes back on every selection change, so the mask has to follow it there rather
    // than only after a press of our own.
    refreshMask()
  }

  /**
   * Repaints the mask over wherever the target app's selection toolbar is now.
   *
   * Cheap enough to run per event only because it short-circuits when masking is off or the pad is
   * closed; the window list is not free to walk.
   */
  private fun refreshMask() {
    val mask = mask ?: return
    val padShowing = pad?.isShowing == true
    if (!mask.enabled || !padShowing) {
      if (maskedBounds != null) {
        Diag.log("mask -> null (${if (mask.enabled) "the pad is closed" else "masking is off"})")
        maskedBounds = null
      }
      mask.update(null)
      return
    }

    /*
     * Never mid-press.
     *
     * The target app takes its toolbar down while a handle is being dragged and puts it back
     * afterwards, so following it during a press meant adding and removing an overlay window six
     * times inside one step — and that press took 3.6 s, spent ten gestures and moved nothing. The
     * mask only has to be right when the user is looking at it, which is between presses.
     */
    if (busy) return

    val foreground = observer.latest?.packageName?.takeUnless { selectionLeftBehind() } ?: foregroundPackage()
    val bounds = locator.toolbarBounds(windows.orEmpty(), foreground, screenWidth())

    /*
     * A missing toolbar is usually a blink, not a dismissal — it goes away for the duration of any
     * drag, including the user's own. Hiding on the first null made the mask strobe. So keep the
     * cover in place briefly, and take it down only once the toolbar has stayed away.
     */
    val now = android.os.SystemClock.uptimeMillis()
    if (bounds != null) toolbarLastSeenAtMs = now
    when (ToolbarMask.action(mask.enabled, padShowing, bounds != null, now - toolbarLastSeenAtMs)) {
      MaskAction.COVER -> {
        val padAt = pad?.screenBounds()?.takeIf { bounds != null && android.graphics.Rect.intersects(bounds, it) }
        if (bounds != maskedBounds || padAt != maskCutBy) {
          Diag.log("mask -> $bounds${if (padAt == null) "" else ", less the pad's $padAt"}")
        }
        maskedBounds = bounds
        maskCutBy = padAt
        mask.update(bounds, padAt)
      }
      MaskAction.REMOVE -> {
        if (maskedBounds != null) Diag.log("mask -> null")
        maskedBounds = null
        mask.update(null)
      }
      // Leave the cover where it is until the toolbar has been away long enough to believe.
      MaskAction.KEEP -> Unit
    }
  }

  /**
   * The pad's `⚙` button: the launcher screen, where the settings are. A bound accessibility service
   * is exempt from the background-activity-launch limits, so it can start an activity directly. The
   * pad stays as it is, because that screen keeps clear of the edge the docked pad is on.
   *
   * CLEAR_TASK as well, because NEW_TASK alone brings the app's existing task forward and pushes the
   * screen on top of whatever it held: measured on the rig, Back then went to the debug target left
   * in that task, not to Chrome, where the button was pressed.
   */
  /**
   * Set by [describe] when the status is the hidden-selection hint: the browser's package, or "" when
   * it is not known. Read once, as the status is shown, so a tap on that status opens the steps.
   */
  private var hiddenSelectionPackage: String? = null

  private val reselectAdvice = ReselectAdvice()

  /** A press is waiting for its selection to be announced: see [awaitAnnouncement]. */
  private var awaitingAnnouncement = false
  private var stoppedWhileWaiting = false

  private var lastUnreported: String? = null

  /** The steps to turn the hiding flag off in [browserPackage] ("" when not known): [FlagHelpActivity]. */
  private fun openFlagHelp(browserPackage: String) {
    repeating = null
    val intent = android.content.Intent(this, FlagHelpActivity::class.java)
      .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK)
      .putExtra(FlagHelpActivity.EXTRA_PACKAGE, browserPackage.ifEmpty { null })
    runCatching { startActivity(intent) }
      .onSuccess { Diag.log("pad: opening the flag help for ${browserPackage.ifEmpty { "an unknown browser" }}") }
      .onFailure {
        Diag.log("pad: opening the flag help failed: $it")
        pad?.showStatus(PadStatus.OPEN_APP)
      }
  }

  private fun openApp() {
    repeating = null
    val intent = android.content.Intent(this, MainActivity::class.java)
      .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK)
    runCatching { startActivity(intent) }
      .onSuccess { Diag.log("pad: opening the app") }
      .onFailure {
        Diag.log("pad: opening the app failed: $it")
        pad?.showStatus(PadStatus.OPEN_APP)
      }
  }

  private fun onToggleMenu() {
    val masked = mask?.toggle() ?: return
    settings?.menuMasked = masked
    pad?.setMenuMasked(masked)
    refreshMask()
    pad?.showStatus(PadStatus.menu(masked))
  }

  override fun onInterrupt() = Unit

  // ------------------------------------------------------------------ the pad

  /** A tap: exactly one step, started once the finger is off the glass. */
  private fun onTap(command: PadCommand) {
    repeating = null
    startStep(command)
  }

  /**
   * Begin a step from a fresh loop turn, never from inside the touch handler that asked for it.
   *
   * Calling straight through would dispatch the grab while the button's own `ACTION_UP` is still
   * being delivered, and a real touch is exactly what ends the target app's tracking of a held
   * pointer. Posting costs one loop turn and lets the touch finish first.
   *
   * A delay of 250 ms was tried here and removed: the chain was still being cancelled one link after
   * the grab, and a repeat run — whose second and later steps happen with no finger on the screen at
   * all — was cancelled identically. That ruled the touch out as the cause, so the delay was buying
   * nothing but latency.
   */
  private fun startStep(command: PadCommand) {
    if (busy) return
    handler.post { step(command) }
  }

  /**
   * A long press, released: step until something stops it.
   *
   * The run is chained off completion rather than driven by a timer — see [Pad.holdable] — so this
   * only has to record what is running and start the first step.
   */
  private fun onRepeat(command: PadCommand) {
    repeating = command
    pad?.showStatus(PadStatus.REPEATING)
    startStep(command)
  }

  /**
   * Any touch on the pad window stops a run, or the press in flight. True when there was one to stop,
   * so the pad consumes that touch instead of letting it step.
   */
  private fun onStopRepeat(): Boolean {
    val wasRunning = repeating != null
    repeating = null
    // A document sweep is one press of many pages, so it is stopped the same way a run is.
    val wasBusy = busy
    if (awaitingAnnouncement) stoppedWhileWaiting = true
    if (wasBusy && ::driver.isInitialized) driver.requestStop()
    return wasRunning || wasBusy
  }

  private fun step(command: PadCommand) {
    if (busy) return
    busy = true
    // A selection Chromium hides is looked for first, with the traversal probe.
    if (observer.chromeHidesSelection && observer.hiddenRoot != null) {
      resolveHidden(userMade = true) { stepResolved(command) }
      return
    }
    stepResolved(command)
  }

  /**
   * Looks for the hidden selection's focus with [HiddenSelectionProbe], and records what it finds: a
   * node and an offset, or the root's empty announcement when no node holds it. A hidden announcement
   * that arrives while a probe runs makes it run again once it ends, so the last answer is for the last
   * announcement. [then] runs once the probing is over.
   */
  private fun resolveHidden(userMade: Boolean, then: (() -> Unit)?) {
    if (hiddenProbe.running) {
      hiddenAgain = true
      hiddenUserMade = hiddenUserMade || userMade
      return
    }
    val root = observer.hiddenRoot ?: run {
      then?.invoke()
      return
    }
    val packageName = observer.hiddenPackage
    observer.resolving = true
    val now = android.os.SystemClock.uptimeMillis()
    val near = lastStrokePoint?.takeIf { now - lastStrokeAtMs < STROKE_POINT_FRESH_MS }
      ?: locator.toolbarBounds(windows.orEmpty(), packageName, screenWidth())?.let { PointF(it.exactCenterX(), it.exactCenterY()) }
    val first = observer.latest?.source?.takeIf { observer.latest?.isBlink == true }
    val screen = android.graphics.Rect(0, 0, screenWidth(), screenHeight())
    runCatching { root.refresh() }
    val candidates = HiddenSelectionProbe.candidates(root, near, first, screen)
    hiddenProbe.probe(candidates) { found ->
      if (hiddenAgain) {
        hiddenAgain = false
        observer.resolving = false
        val again = userMade || hiddenUserMade
        hiddenUserMade = false
        resolveHidden(again, then)
        return@probe
      }
      val previous = lastHiddenRead
      // The probe cannot tell a caret from a range. A range the user made has its toolbar up; a tapped caret has none.
      val caret = userMade && found != null && locator.toolbarBounds(windows.orEmpty(), packageName, screenWidth()) == null
      if (caret) Diag.log("hidden: no selection toolbar is up, so the focus at ${found?.offset} is a caret")
      if (found != null) observer.noteResolved(found.node, found.offset, packageName, caret) else if (!observer.hiddenMode) observer.noteUnresolved()
      fun finish(wordStart: Int?) {
        observer.resolving = false
        if (found != null && !caret && ::driver.isInitialized) {
          if (userMade) {
            driver.noteHiddenSelection(locator.toolbarBounds(windows.orEmpty(), packageName, screenWidth()), screenWidth(), previous, wordStart)
          }
          observer.latest?.let { locator.primeCharacterRects(it, driver.activeEdge) }
        }
        if (found != null) lastHiddenRead = observer.latest
        then?.invoke()
      }
      // The anchor estimate needs the focus caret measured, which a cold node gives only after a wait,
      // and the start of the word ending at the focus, which a long-press's anchor is.
      val arrived = observer.announced
      if (userMade && found != null && !caret && arrived != null) {
        awaitHiddenCaret(arrived, 0L) {
          hiddenProbe.wordStartBefore(found.node, found.offset) { wordStart ->
            // An announcement during the word move makes the whole reading run again, as during the probe.
            if (hiddenAgain) {
              hiddenAgain = false
              observer.resolving = false
              hiddenUserMade = false
              resolveHidden(true, then)
            } else {
              finish(wordStart)
            }
          }
        }
      } else {
        finish(null)
      }
    }
  }

  /** Asks for [snapshot]'s focus caret every 100 ms, for up to 1 s, then runs [then] either way. */
  private fun awaitHiddenCaret(snapshot: SelectionObserver.Snapshot, waited: Long, then: () -> Unit) {
    val measured = locator.characterGeometry(snapshot, Edge.END, at = snapshot.to, quiet = true) != null
    if (measured || waited >= HIDDEN_CARET_WAIT_MS) {
      if (waited > 0) Diag.log("hidden: the focus caret ${if (measured) "measured after ${waited}ms" else "still refused after ${waited}ms"}")
      then()
      return
    }
    handler.postDelayed({ awaitHiddenCaret(snapshot, waited + ANNOUNCEMENT_POLL_MS, then) }, ANNOUNCEMENT_POLL_MS)
  }

  private fun stepResolved(command: PadCommand) {
    // The node rung, for the surfaces that announce nothing at all — Google Docs reports a range on
    // its node while firing no selection event whatsoever.
    // Also where Chrome hides its range below 36.1: the tree is the one place left that could hold it.
    if (observer.isStale(STALE_MS) || observer.chromeHidesSelection) {
      observer.refreshFromNodes(rootInActiveWindow, rootInActiveWindow?.packageName?.toString())
      if (observer.chromeHidesSelection) Diag.log("node rung: no page node reports a range either")
    }

    stoppedWhileWaiting = false
    awaitAnnouncement(android.os.SystemClock.uptimeMillis()) { performStep(command) }
  }

  /**
   * Waits for a selection that is on screen to be announced, where nothing readable has been yet.
   *
   * The announcement can be late: 1.4 s after the press on a page in a WebView that had just opened
   * (the rig, 2026-12-02), and that press told the user to select again. It waits only once for each
   * selection: one that has already been asked about will not be announced by waiting longer.
   */
  private fun awaitAnnouncement(startedAt: Long, then: () -> Unit) {
    val unseen = selectionLeftBehind() || (observer.latest.let { it == null || it.isEmpty() } && !driver.onOuterCaret())
    val waited = android.os.SystemClock.uptimeMillis() - startedAt
    // A hidden selection the probe is looking for is an announcement on its way.
    val probing = observer.resolving && waited < ANNOUNCEMENT_WAIT_MS + PROBE_WAIT_MS && !stoppedWhileWaiting
    val worthIt = unseen && !hiddenHere() && waited < ANNOUNCEMENT_WAIT_MS &&
      !stoppedWhileWaiting && aSelectionSeemsToExist() && !drawnTextInFront() &&
      !reselectAdvice.askedAbout(foregroundPackage(), toolbarWindow()) || probing
    if (!worthIt) {
      if (awaitingAnnouncement) Diag.log("announcement: waited ${waited}ms -> ${if (unseen) "still nothing readable" else "announced"}")
      awaitingAnnouncement = false
      if (stoppedWhileWaiting) {
        busy = false
        repeating = null
        pad?.showStatus(PadStatus.STOPPED_SHORT)
      } else {
        then()
      }
      return
    }
    awaitingAnnouncement = true
    handler.postDelayed({ awaitAnnouncement(startedAt, then) }, ANNOUNCEMENT_POLL_MS)
  }

  private fun performStep(command: PadCommand) {
    /*
     * Open the pad ONLY when it is actually in the way, and only where it is ([clearThePadFor]).
     *
     * A non-touchable pad lets our own gestures through to the app, which is necessary when a handle
     * sits underneath it — but it also lets the USER's next tap through, onto the page. Doing that
     * for the whole of every press meant a second press during the first landed on whatever was
     * beneath the button: measured, it opened an image viewer and spare browser tabs. Most of the
     * time the handle is nowhere near the pad, and then the pad should keep absorbing taps.
     */
    touchedEdgeZone = false
    heldDownInEdgeZone = false
    touchedForeignWindow = false
    locator.aimedByAverage = false
    val edgeBefore = driver.activeEdge
    perform(command) { outcome ->
      pad?.takeTouches()
      /*
       * A press a touch stopped keeps saying so after it reports: the step in flight finishes, and
       * its own result used to replace `stopped` on the status line, so the line read as an ordinary
       * step (`moved 1 → 2`), or as a failed one when the stop cut it short.
       */
      val stopped = if (driver.stopWasRequested) " — stopped" else ""
      hiddenSelectionPackage = null
      val text =
        if (driver.activeEdge != edgeBefore) {
          // `start` on the END edge (or `end` on the START) carried it past the anchor.
          "${describe(outcome, command.toRight)}; now ${PadStatus.moving(driver.activeEdge)}"
        } else if (touchedForeignWindow && isStuck(outcome)) {
          PadStatus.NOTIFICATION
        } else if (touchedEdgeZone && isStuck(outcome)) {
          Diag.log("  the press touched down in a side gesture zone and went nowhere")
          PadStatus.EDGE_ZONE
        } else {
          describe(outcome, command.toRight)
        }.let { if (driver.stopWasRequested && it == PadStatus.NO_MOVE) PadStatus.STOPPED_SHORT else it } + stopped
      // Only the hidden-selection hint has somewhere to go: a tap on it opens the steps.
      val helpFor = hiddenSelectionPackage
      pad?.showStatus(text, onTap = helpFor?.let { browser -> { openFlagHelp(browser) } })
      // A stop touch ends the app's drag, so the silence after it says nothing about the edge zone.
      if (!driver.stopWasRequested) logEdgeZoneVerdict(outcome)
      busy = false
      // The press just moved the selection, so the toolbar has just moved too. After `busy` clears,
      // or the guard in refreshMask would skip it.
      refreshMask()
      /*
       * Prime whatever the press left selected. Every announcement it caused arrived while `busy`,
       * where onAccessibilityEvent does not prime, so a grow that carried the edge into a new node
       * left that node unasked. Measured 2026-09-24: a `word →` into an 81-character wrapped
       * paragraph, then a `char ←` 3 s later, and the node was still cold on that press's first ask.
       */
      observer.latest?.let { locator.primeCharacterRects(it, driver.activeEdge) }

      /*
       * Keep the run going only while it is still this command's run AND the last step actually got
       * somewhere.
       *
       * Stopping on no progress is a safety property, not tidiness. A step that failed did so by
       * dragging somewhere that was not a handle, and a drag that misses lands on the page — on a
       * link, that navigates. Hammering that at a few presses a second is the worst thing this app
       * could do, and a run that nobody is touching has no finger to lift as a brake, so the brake
       * has to be this: a run ends the moment a step stops moving the selection, leaving the reason
       * on the status line.
       *
       * Posted rather than called, so each step starts from a fresh loop turn and the status line
       * gets drawn between them.
       */
      if (repeating == command && madeProgress(outcome)) {
        handler.post { if (repeating == command) step(command) }
      } else {
        repeating = null
      }
    }
  }

  private val textField = TextField(handler)

  /**
   * Hands the step to the driver, or to [TextField] where the selection is in a web page's text field
   * and no handle can be aimed at: the toolbar is down, so there are none, or the platform will not
   * measure the moving edge's character. A plain `<textarea>` is measured, so it keeps its drags.
   */
  private fun perform(command: PadCommand, onDone: (Outcome) -> Unit) {
    if (byDrawnHandles(command, onDone)) return
    if (selectionLeftBehind()) {
      Diag.log("$command: the last selection announced was in ${observer.announced?.packageName}, on a screen no longer in front")
      onDone(Outcome.NoSelection)
      return
    }
    if (drawnTextSelectedAfterField()) {
      Diag.log("$command: a menu away from the text field came up after the field's selection — that one is in text ${foregroundPackage()} draws itself")
      onDone(Outcome.NoSelection)
      return
    }
    if (android.os.Build.VERSION.SDK_INT >= 33 && byKeys(command, onDone)) return
    val field = focusedWebField()
    val handlesUp = field != null && toolbarShown(field.packageName?.toString())
    val range = field?.let { textField.range(it, handlesUp) }
    if (field == null || range == null || range.isEmpty()) {
      if (field != null) Diag.log("$command: the focused text field reports ${range ?: "no range"}")
      /*
       * A caret in a focused field is where the page's one selection is, so a range remembered from
       * another node is gone. Measured 2026-12-03 on Chrome 145: the press dragged where a
       * `<textarea>`'s handle had been, and it landed in the `<input>` that had the focus.
       */
      if (range?.isEmpty() == true && observer.announced?.source != field) {
        onDone(Outcome.NoSelection)
        return
      }
      driver.perform(command, onDone = onDone)
      return
    }
    observer.noteField(field, range.low, range.high)
    driver.clearStop()
    val edge = driver.activeEdge
    Diag.log("$command edge=$edge in a text field at $range of ${field.text?.length ?: -1}, toolbar=$handlesUp")
    awaitAim(handlesUp, edge) { aimable ->
      when {
        aimable -> driver.perform(command, onDone = onDone)
        TextField.handles(command) -> textField.step(field, range, command, edge) { outcome ->
          Diag.log("$command -> $outcome")
          textField.range(field, toolbarUp = false)?.let { observer.noteField(field, it.low, it.high) }
          onDone(outcome)
        }
        else -> {
          Diag.log("$command: no handle to aim at and no offset for this step — not touching")
          onDone(Outcome.TextField)
        }
      }
    }
  }

  private val drawnHandles = DrawnHandles(
    handler = handler,
    held = heldPointer,
    touchDown = ::clearThePadFor,
    stopRequested = { driver.stopWasRequested },
    screenWidth = ::screenWidth,
    dp = { resources.displayMetrics.density },
  )

  /**
   * Steps the selection by dragging handles the app in front draws as views of its own ([DrawnHandles]),
   * and says whether it took the press. Such an app announces nothing about its selection, so the handle
   * views are the only thing to go by, and where they are not on screen nothing is selected there.
   */
  private fun byDrawnHandles(command: PadCommand, onDone: (Outcome) -> Unit): Boolean {
    val root = rootInActiveWindow ?: return false
    if (!DrawnHandles.knows(root.packageName?.toString())) return false
    val found = drawnHandles.find(root) ?: run {
      Diag.log("$command: ${root.packageName} draws its own handles, and none is on screen — nothing is selected")
      onDone(Outcome.NoSelection)
      return true
    }
    driver.clearStop()
    drawnHandles.step(
      found, command, { driver.activeEdge },
      onNewSelection = ::newDrawnSelection,
      onEdge = { driver.moveInField(it) },
    ) { outcome ->
      Diag.log("$command -> $outcome")
      onDone(outcome)
    }
    return true
  }

  /** A new selection where an app draws its own handles: the pad moves its END again, as after a long-press elsewhere. */
  private fun newDrawnSelection() {
    if (driver.activeEdge == Edge.END) return
    driver.moveInField(Edge.END)
    driver.onActiveEdgeReset?.invoke()
  }

  /** Lets [DrawnHandles] see a new selection before a swap, so the step after the swap does not undo it. */
  private fun noteDrawnHandles() {
    val root = rootInActiveWindow ?: return
    if (!DrawnHandles.knows(root.packageName?.toString())) return
    drawnHandles.find(root)?.let { drawnHandles.note(it, ::newDrawnSelection) }
  }

  private val fieldKeys = FieldKeys(handler)

  /** The accessibility input method, through which [FieldKeys] sends keys into the focused field (Android 13+). */
  @android.annotation.TargetApi(33)
  override fun onCreateInputMethod(): android.accessibilityservice.InputMethod =
    FieldKeys.Input(this).also {
      fieldKeys.input = it
      fieldKeys.onNewSelection = { if (::driver.isInitialized) driver.newSelectionInField() }
    }

  /**
   * Moves the selection in the focused text field by keys, as a desktop keyboard does, and says
   * whether it took the press. It takes every press where the field has the input focus, holds a
   * selection and its input session is open to this service: the field's own Shift+arrow is exact by
   * construction, where a drag is aimed and corrected.
   */
  @android.annotation.TargetApi(33)
  private fun byKeys(command: PadCommand, onDone: (Outcome) -> Unit): Boolean {
    /*
     * The field's node is not always findable: in a `contenteditable` block on Chrome 145 the input-focus
     * lookup came back empty while the field had an input session, so the session's own package, against
     * the app in front, decides. The selection then has to be the field's: it is not empty, and Blink keeps
     * one selection per page, so a selection made in the page's text takes it out of the field.
     */
    val field = focusedEditableField()
    val inFront = field?.packageName?.toString() ?: runCatching { rootInActiveWindow?.packageName?.toString() }.getOrNull()
    if (!fieldKeys.available(inFront)) {
      if (field != null) Diag.log("$command: the focused field (${field.className}) has no input session open to the pad")
      return false
    }
    val range = fieldKeys.range()
    if (range == null || range.isEmpty()) {
      Diag.log("$command: the field with the input session reports ${range ?: "no range"} — no selection to move by keys")
      return false
    }
    /*
     * A native app can hold a selection in a field and another in its text beside it. The one announced
     * last, from text that is no field's, is the one the user made last, so that one is stepped.
     */
    val announced = observer.announced
    val source = announced?.source
    if (source != null && !source.isEditable && editableAbove(source) == null && announced.atMs > (fieldKeys.reportedAtMs() ?: 0L)) {
      Diag.log("$command: a selection in text outside the field was announced after the field's — stepping that one")
      return false
    }
    field?.let { observer.noteField(it, range.low, range.high) }
    driver.clearStop()
    val edge = driver.activeEdge
    Diag.log("$command edge=$edge by keys in a text field in $inFront at $range${field?.let { " (${it.className})" } ?: ", its node not found"}")
    fieldKeys.step(field ?: focusedEditableField(), range, command, edge) { outcome, after, next ->
      Diag.log("$command -> $outcome, the field now at $after")
      if (after != null && !after.isEmpty()) {
        field?.let { observer.noteField(it, after.low, after.high) }
        // The edge went past the anchor, as a desktop selection does: the other edge is the moving one now.
        if (next != edge) {
          Diag.log("$command: the edge crossed the anchor — now moving the $next")
          driver.moveInField(next)
        }
      }
      onDone(outcome)
    }
    return true
  }

  /**
   * The focused editable field, in a web page or a native app. In a `contenteditable` block Chrome 145
   * gave the input focus to its `FrameLayout` until the pad had moved the selection once, and announced
   * the selection from a paragraph inside the block, so the block is also looked for above that paragraph.
   */
  private fun focusedEditableField(): android.view.accessibility.AccessibilityNodeInfo? =
    runCatching { findFocus(android.view.accessibility.AccessibilityNodeInfo.FOCUS_INPUT) }.getOrNull()?.takeIf { it.isEditable }
      ?: focusedWebField()
      ?: editableAbove(observer.announced?.source)

  private fun editableAbove(node: android.view.accessibility.AccessibilityNodeInfo?): android.view.accessibility.AccessibilityNodeInfo? {
    var current = node
    repeat(EDITABLE_ANCESTOR_DEPTH) {
      current = runCatching { current?.parent }.getOrNull() ?: return null
      if (current?.isEditable == true) return current
    }
    return null
  }

  /** Whether a handle in the text field can be aimed at, asking again for a moment where the node is still cold. */
  private fun awaitAim(handlesUp: Boolean, edge: Edge, startedAt: Long = android.os.SystemClock.uptimeMillis(), then: (Boolean) -> Unit) {
    val snapshot = observer.latest
    if (!handlesUp || snapshot == null) {
      then(false)
      return
    }
    if (!locator.caretRefused(snapshot, edge)) {
      then(true)
      return
    }
    if (android.os.SystemClock.uptimeMillis() - startedAt >= FIELD_AIM_MS) {
      then(false)
      return
    }
    handler.postDelayed({ awaitAim(handlesUp, edge, startedAt, then) }, FIELD_AIM_POLL_MS)
  }
  /**
   * The web page's text field that has the input focus, where any selection then is. The lookup came
   * back empty on presses in Chrome whose field still had the focus, so the last announced node is
   * asked too.
   */
  private fun focusedWebField(): android.view.accessibility.AccessibilityNodeInfo? =
    runCatching { findFocus(android.view.accessibility.AccessibilityNodeInfo.FOCUS_INPUT) }.getOrNull()
      ?.takeIf { it.isEditable && SelectionObserver.isBlink(it) }
      ?: observer.announced?.source?.takeIf {
        it.isEditable && SelectionObserver.isBlink(it) && runCatching { it.refresh() }.getOrDefault(false) && it.isFocused
      }

  /**
   * Whether that step moved the selection. [Outcome.Degraded] counts: it means a word step fell back
   * to a single character, which is less than asked for but is still progress.
   */
  private fun madeProgress(outcome: Outcome): Boolean = when (outcome) {
    is Outcome.Moved -> outcome.madeProgress()
    is Outcome.Degraded -> true
    Outcome.HandleMoved -> true
    Outcome.DrawnStepUnsupported -> false
    Outcome.NoSelection, Outcome.HandleLost, Outcome.TextField, Outcome.AnchorMoved, Outcome.RowUnknown, Outcome.ColumnUnknown, Outcome.HandleCovered,
    Outcome.AtFloor, Outcome.AtDocumentEdge, Outcome.EdgeUnknown, Outcome.Obstructed, Outcome.InEdgeZone, Outcome.InGestureBar,
    Outcome.OffScreen, Outcome.Unplaced, Outcome.BeyondOffScreen, Outcome.NeighbourUnmeasured, Outcome.PastScreenEdge -> false
  }

  /**
   * A press that touched the selection, and so was not refused, but got nowhere. Only these can be
   * the edge zone's doing: a refusal touched nothing.
   */
  private fun isStuck(outcome: Outcome): Boolean =
    outcome == Outcome.HandleLost || (outcome is Outcome.Moved && !outcome.madeProgress())

  /** Whether a handle touch-down of this press fell inside a side system-gesture zone. */
  private var touchedEdgeZone = false

  /** Debug only: [noteEdgeZone] drops such a touch-down, as a ROM's own edge gesture does. */
  private var forceSwallowEdgeZone = false

  /**
   * The left and right system-gesture zones' widths in screen pixels. Zero on three-button
   * navigation, where nothing claims the edges.
   */
  private fun sideGestureZones(): Edges = Compat.sideGestureZones(this)

  /**
   * Whether the caller must drop the touch-down at [down], having logged it when it is inside a side
   * system-gesture zone.
   *
   * A START handle on a line's first character sits at the page's margin, and Chrome draws it beyond
   * the caret, so at a 16 dp margin the whole handle is within 16 dp of the screen's edge. Stock
   * Android lets the touch through, because Chrome excludes its handles from the back gesture: on
   * the `handset` profile (gesture navigation, a 105 px zone each side) a grab at x 24.5 moved the
   * START, with `mSystemGestureExclusion` covering the handle. On the OnePlus 15 the same grab
   * announced nothing (2026-10-05). OxygenOS runs an edge gesture of its own, an `edge-swipe` spy
   * monitor over `[0,141]-[84,2772]` on the left, and no aim inside a handle drawn at x 0..56 can
   * leave that strip. So the grab is still made, and a press that went nowhere after one says why
   * instead of "didn't move".
   *
   * **Only one unanswered touch-down per press.** A swallowed grab announces nothing, so the press
   * escalates, and every retry starts from the same pixel with a longer reach inward: measured
   * under the debug marker, twelve drags from x 24.5 reaching up to 630 px. From the left edge that
   * is the back gesture's own shape. So once a touch-down in a zone has gone unanswered, every later
   * one in the press is dropped. A zone grab that worked announced something, and is not held to it.
   */
  private fun noteEdgeZone(down: PointF): EdgeZoneDown {
    if (!inSideZone(down)) return EdgeZoneDown.CLEAR
    if (edgeZoneUnanswered()) {
      Diag.log("  the last touch-down in a side gesture zone went unanswered — not touching (${down.x}, ${down.y})")
      return EdgeZoneDown.UNANSWERED
    }
    touchedEdgeZone = true
    announcedAtEdgeDown = observer.announced
    toolbarAtEdgeDown = toolbarShown()
    edgeDownFollowed = false
    val zones = sideGestureZones()
    Diag.log(
      "  the touch-down at (${down.x}, ${down.y}) is in a side gesture zone " +
        "(left ${zones.left} px, right ${zones.right} px), toolbar ${if (toolbarAtEdgeDown) "up" else "down"}"
    )
    if (!forceSwallowEdgeZone) return EdgeZoneDown.MADE
    Diag.log("  debug: swallowed it")
    return EdgeZoneDown.SWALLOWED
  }

  /** What [noteEdgeZone] made of a touch-down. */
  private enum class EdgeZoneDown {
    /** Not in a zone. */
    CLEAR,

    /** In a zone, and made. */
    MADE,

    /** In a zone, and dropped by the debug marker as the ROM's own edge gesture would take it. */
    SWALLOWED,

    /** In a zone after one that went unanswered this press, so dropped. */
    UNANSWERED,
  }

  private fun inSideZone(point: PointF): Boolean {
    val zones = sideGestureZones()
    return point.x < zones.left || point.x >= screenWidth() - zones.right
  }

  /**
   * How far a stroke that touches down at [down] and heads for [next] first rises straight up: past
   * the touch slop when [down] is in a side gesture zone, and 0 otherwise or when the first move is
   * already mostly vertical and past it. Negative, because it is up.
   *
   * OxygenOS's edge strip judges a stroke by its first move. Measured 2026-10-14 on the OnePlus 15
   * (Chrome 154, a served page of one-line rows, the strip `[1188,548]-[1272,2772]` on the right and
   * `[0,141]-[84,2772]` on the left, a touch slop of 28 px) with hand drags (`input motionevent`),
   * judged by screenshot. From an END handle at (1249, 1879), a drag 44 px inward along the row was
   * swallowed 2 times of 2: the selection stayed and the toolbar stayed up. The same drag after a
   * straight rise of 30, 40 or 95 px moved the END exactly one character each time. After a rise of
   * 20 px, inside the slop, it was swallowed. A START at the left margin did the same: inward
   * swallowed 2 of 2, a 40 px rise first moved it one character, and a 20 px rise was swallowed.
   *
   * It rises rather than drops because the handle hangs below its line. A 40 px drop carried the
   * END onto the next row, while a rise stays on the handle's own line. Stock Android lets the touch
   * through either way, so there the rise costs only its own few milliseconds.
   */
  private fun edgeLead(down: PointF, next: PointF): Float {
    if (!inSideZone(down)) return 0f
    val lead = ViewConfiguration.get(this).scaledTouchSlop + EDGE_LEAD_PAST_SLOP_DP * resources.displayMetrics.density
    val dx = kotlin.math.abs(next.x - down.x)
    val dy = kotlin.math.abs(next.y - down.y)
    return if (dy >= lead && dy >= dx) 0f else -lead
  }

  /**
   * Whether this press made a touch-down in a side zone and nothing has answered it since: no
   * announcement, and the target app has not been seen taking its toolbar down.
   */
  private fun edgeZoneUnanswered(): Boolean =
    touchedEdgeZone && observer.announced === announcedAtEdgeDown && !edgeDownFollowed

  /** What had been announced at this press's last touch-down in a side gesture zone. */
  private var announcedAtEdgeDown: SelectionObserver.Snapshot? = null

  /** Whether the target app's selection toolbar was up at this press's last zone touch-down. */
  private var toolbarAtEdgeDown = false

  /** Whether the target app took its toolbar down after this press's last zone touch-down. */
  private var edgeDownFollowed = false

  /**
   * Runs [then] once the target app's toolbar is back, or after [EDGE_DOWN_TOOLBAR_WAIT_MS], when
   * [down] is in a side zone; at once otherwise.
   *
   * [noteToolbarAfterEdgeDown] needs the toolbar up at the touch-down, and a touch-down straight after
   * another drag finds it still down for that one. Measured 2026-10-14 on the rig: `⇥ word`'s row
   * change lifted at the left margin, and the grow touched down in the zone with the toolbar down.
   */
  private fun awaitToolbarBeforeEdgeDown(down: PointF, waited: Long = 0, then: () -> Unit) {
    if (!inSideZone(down) || toolbarShown() || waited >= EDGE_DOWN_TOOLBAR_WAIT_MS) {
      if (waited > 0) Diag.log("  side gesture zone: waited ${waited}ms for the toolbar before touching down")
      then()
      return
    }
    handler.postDelayed({ awaitToolbarBeforeEdgeDown(down, waited + EDGE_DOWN_TOOLBAR_POLL_MS, then) }, EDGE_DOWN_TOOLBAR_POLL_MS)
  }

  private fun toolbarShown(packageName: String? = observer.latest?.packageName): Boolean = locator.toolbarBounds(
    windows = windows.orEmpty(),
    packageName = packageName,
    screenWidth = screenWidth(),
  ) != null

  /**
   * Looks for the one sign a SILENT zone touch-down reached the target app: its toolbar going down.
   *
   * Silence alone does not say the ROM took the touch. Chrome holds an edge on a word's START until
   * the finger passes the word's middle, so a grab or a short grow from there announces nothing on
   * stock Android too. Measured 2026-10-13 on the rig: the END on line 2's first caret, aimed at x 50
   * inside the 60 px left zone, and `→ char` was read as swallowed, which refused every margin press
   * of the connection after it. But the target app takes its toolbar down for the whole of a handle
   * drag (and puts it back a little after the lift), while a touch-down the ROM swallowed never
   * reaches it and leaves the toolbar up. So a toolbar that was up at the touch-down and is gone now
   * means the app is following the pointer, and the silence is its own hold.
   */
  private fun noteToolbarAfterEdgeDown(at: String) {
    if (!touchedEdgeZone || edgeDownFollowed || !toolbarAtEdgeDown) return
    if (observer.announced !== announcedAtEdgeDown) return
    if (toolbarShown()) {
      Diag.log("  $at: the toolbar is still up after the zone touch-down")
      return
    }
    Diag.log("  $at: the app took its toolbar down after the zone touch-down, so it is following the pointer — the silence is its own")
    edgeDownFollowed = true
  }

  /** Whether the held pointer was put down in a side gesture zone this press. */
  private var heldDownInEdgeZone = false

  /**
   * Whether a stroke from [point] must not be made: it is in a side gesture zone, and this press's
   * touch-down there already went unanswered.
   *
   * **Only this press counts. Nothing is remembered across presses** (2026-11-12). Until then a press
   * whose zone touch-down went unanswered taught the connection that "this ROM swallows", and every
   * margin press after it was refused with nothing touched, until a rebind. That verdict was written
   * before every zone stroke rose past the slop first ([edgeLead]), and since then no phone case is
   * known in which OxygenOS takes such a stroke. So a learned `true` could only be a silent grab that
   * simply missed, and it cost the user every margin handle for the rest of the connection: on the
   * OnePlus 15 (2026-11-10, Chrome, exler.es) the START at the left margin could not be moved at all,
   * and the status line blamed the edge zone. On a ROM that really does swallow, each margin press
   * now pays its one touch-down, about half a second, before it stops.
   */
  override fun edgeZoneSwallows(point: PointF): Boolean {
    val p = onScreen(point)
    if (!inSideZone(p) || !edgeZoneUnanswered()) return false
    Diag.log("  (${p.x}, ${p.y}) is in a side gesture zone, and this press's touch-down there went unanswered")
    return true
  }

  override fun inEdgeZone(point: PointF): Boolean = inSideZone(onScreen(point))

  override fun forgetEdgeZoneSilence() {
    if (edgeZoneUnanswered()) touchedEdgeZone = false
  }

  /** Logs what a press that made a touch-down in a side zone found there. Diagnostic only. */
  private fun logEdgeZoneVerdict(outcome: Outcome) {
    if (!touchedEdgeZone) return
    when {
      !edgeZoneUnanswered() -> Diag.log("  side gesture zones: a touch-down there was answered")
      outcome == Outcome.InEdgeZone || isStuck(outcome) -> Diag.log(
        "  side gesture zones: a touch-down there went unanswered" +
          if (locator.aimedByAverage) " (its aim was a box's average, which can simply miss)" else ""
      )
    }
  }

  /** Whether this press dropped a touch-down because another app's window owned its pixel. */
  private var touchedForeignWindow = false

  /**
   * The window of another app that would take a touch-down at [point], or null when the target, the
   * pad, or nothing listed owns it.
   *
   * A touch goes to the topmost window whose touchable region holds it, so the list is walked from
   * the top (it is ordered that way) and the first window holding the point decides. A heads-up
   * notification is SystemUI's, above the target: on the rig a Messages heads-up is a `TYPE_SYSTEM`
   * window with the region `(32,0)-(688,399)` (2026-10-05). The target's own windows, its toolbar
   * included, are not foreign, and neither is the pad, which [clearThePadFor] lets touches through.
   */
  /** A window's touchable region in screen pixels: its region from API 30, its bounds below it. */
  private fun regionOf(window: android.view.accessibility.AccessibilityWindowInfo): android.graphics.Region {
    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
      return android.graphics.Region().also(window::getRegionInScreen)
    }
    val bounds = android.graphics.Rect().also(window::getBoundsInScreen)
    return android.graphics.Region(bounds)
  }

  private fun foreignWindowAt(point: PointF): android.graphics.Rect? {
    val target = observer.latest?.packageName ?: rootInActiveWindow?.packageName?.toString() ?: return null
    val x = point.x.toInt()
    val y = point.y.toInt()
    for (window in windows.orEmpty()) {
      val region = regionOf(window)
      if (!region.contains(x, y)) continue
      val owner = window.root?.packageName?.toString()
      if (owner == target) return null
      if (window.type == android.view.accessibility.AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY &&
        (owner == null || owner == packageName)
      ) continue
      return region.bounds
    }
    return null
  }

  /**
   * Whether the caller must drop the touch-down at [down] because another app's window owns it: the
   * floor under every dispatched touch, as [onScreen] is for the coordinates. The driver already
   * avoids such a window where it can, so reaching this means a heads-up arrived mid-press.
   */
  private fun noteForeignWindow(down: PointF): Boolean {
    // The bottom gesture zone is the system's whatever is drawn there: see [HandleLocator.clearOfGestureBar].
    if (down.y >= screenHeight() - systemBottomInset()) {
      Diag.log("  the touch-down at (${down.x}, ${down.y}) is in the bottom system-gesture zone — not touching")
      return true
    }
    val foreign = foreignWindowAt(down) ?: return false
    touchedForeignWindow = true
    Diag.log("  the touch-down at (${down.x}, ${down.y}) is inside another app's window $foreign — not touching")
    return true
  }

  /**
   * Opens the pad to a gesture that is about to touch down inside it ([Pad.letThrough]). The press's end
   * closes it again.
   *
   * Asked of every touch-down point rather than once per press, because the press itself can carry
   * the handle under the pad. Measured 2026-09-24 on the rig: a `word →` from the end of a wrapped
   * line changed row onto a line at y 1193, inside the pad's footprint (y 1152-1470), and the seven
   * drags of the walk back and the fourteen of the next press all landed on the pad, announcing
   * nothing. The once-per-press check also missed that second press, because it placed the handle
   * at the wrapped node's `bounds.bottom`, the LAST line, 1487 and below the pad.
   *
   * The pad's bounds come from the accessibility window list rather than from its `LayoutParams`,
   * because those are inset by the status bar while gesture coordinates are raw screen pixels —
   * comparing the two directly is off by the status bar's height.
   *
   * [then] is the touch-down itself, and it runs only once the pad really lets touches through.
   * Dispatched in the same breath, a grab inside the `✕` reached the pad before its relayout and
   * closed it (measured 2026-10-05 on the handset; see [Pad.setTransparentToTouch]). The fixed wait
   * there is not proof either, so [awaitPadUntouchable] follows it.
   */
  private fun clearThePadFor(down: PointF, then: () -> Unit) {
    val pad = pad
    val x = down.x.toInt()
    val y = down.y.toInt()
    val padBounds = if (pad == null || pad.letsThrough(x, y)) null else padBounds()
    if (padBounds == null || pad == null || !padBounds.contains(x, y)) {
      then()
      return
    }
    Diag.log("  the pad at $padBounds covers the touch-down at (${down.x}, ${down.y}) — letting it through")
    val askedAt = android.os.SystemClock.uptimeMillis()
    // Older platforms keep an untouchable window in the list, so there is nothing to wait for.
    val windowId = if (android.os.Build.VERSION.SDK_INT >= PAD_UNLISTED_SDK) padWindow()?.id else null
    pad.letThrough(x, y) { awaitPadUntouchable(windowId, x, y, askedAt, then) }
  }

  /**
   * Runs [then] once the accessibility window list says the pad's window, [windowId], takes no touch at
   * ([x], [y]), or [PAD_UNLISTED_WAIT_MS] after [askedAt]. At once when [windowId] is null.
   *
   * That list carries each window's touchable region, and leaves out a window with none, so it is the one
   * sign an app can read that the system, and not only this process, has applied the flag. Measured
   * 2026-12-31 on the rig, with no fixed wait: five touch-downs of six reached the pad when they were
   * dispatched at once, and none of 18 when they waited for the list. The list dropped the pad 67-119 ms
   * after the call, and up to 195 ms on a loaded guest, so the fixed 100 ms alone was sometimes short.
   */
  private fun awaitPadUntouchable(windowId: Int?, x: Int, y: Int, askedAt: Long, then: () -> Unit) {
    val waited = android.os.SystemClock.uptimeMillis() - askedAt
    val listed = windowId != null && windows.orEmpty().any { it.id == windowId && takesTouchAt(it, x, y) }
    if (listed && waited < PAD_UNLISTED_WAIT_MS) {
      handler.postDelayed({ awaitPadUntouchable(windowId, x, y, askedAt, then) }, PAD_UNLISTED_POLL_MS)
      return
    }
    Diag.log("  the pad lets touches through after $waited ms" + if (listed) " — the window list still has it in the way, touching down anyway" else "")
    then()
  }

  /** Whether [window] still takes a touch at ([x], [y]): the hole in the pad is a gap in its region. */
  @android.annotation.TargetApi(33)
  private fun takesTouchAt(window: android.view.accessibility.AccessibilityWindowInfo, x: Int, y: Int): Boolean =
    android.graphics.Region().also(window::getRegionInScreen).contains(x, y)

  /** The pad's window in the accessibility window list, or null while the list does not hold it. */
  private fun padWindow(): android.view.accessibility.AccessibilityWindowInfo? = windows.orEmpty()
    .firstOrNull {
      it.type == android.view.accessibility.AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY &&
        it.root?.packageName?.toString() == packageName
    }

  /**
   * The pad's real screen rectangle, from the accessibility window list, else from the pad's own view.
   *
   * On API 26 the list can leave the pad out between presses, so a page step's band was not cut at
   * the pad (measured 2026-12-03, after a press on a handle under the pad).
   */
  private fun padBounds(): android.graphics.Rect? = padWindow()
    ?.let { window -> android.graphics.Rect().also { window.getBoundsInScreen(it) } }
    ?: pad?.screenBounds()

  /**
   * The part of the screen where the selection's text can be seen and a handle reached: the
   * OUTERMOST scrollable ancestor of the source node, which on Chrome is the page's viewport
   * (`android.webkit.WebView`, `[0,313][720,1472]` on the rig), or the source's window where nothing
   * scrolls. The docked pad is cut off it, because a handle dragged under the pad cannot be seen.
   *
   * Outermost, not nearest: a page's inner scrollers, a wide table or a code block, are scrollable
   * too, and paging by one of those would page by a few lines.
   */
  private fun contentBand(snapshot: SelectionObserver.Snapshot): ContentBand? {
    val source = snapshot.source ?: return null
    var scroller: android.view.accessibility.AccessibilityNodeInfo? = null
    var node: android.view.accessibility.AccessibilityNodeInfo? = source
    var depth = 0
    while (node != null && depth < MAX_ANCESTORS) {
      if (node.isScrollable) scroller = node
      node = node.parent
      depth++
    }
    val band = scroller?.let { android.graphics.Rect().also(it::getBoundsInScreen) }
      ?: source.window?.let { window -> android.graphics.Rect().also(window::getBoundsInScreen) }
      ?: return null
    val drawn = android.graphics.Rect(band)
    val pad = padBounds()
    if (pad != null && android.graphics.Rect.intersects(pad, band) && pad.width() * 2 > band.width()) {
      if (pad.exactCenterY() > band.exactCenterY()) {
        band.bottom = minOf(band.bottom, pad.top)
      } else {
        band.top = maxOf(band.top, pad.bottom)
      }
    }
    return ContentBand(band, scrolls = scroller != null, drawn = drawn) {
      scroller?.let(::verticalScrollability) ?: (null to null)
    }
  }

  /**
   * Which ways [scroller] says it can scroll, from the scroll actions it lists right now: the
   * directional `ACTION_SCROLL_UP` / `DOWN` where it lists any, otherwise `ACTION_SCROLL_BACKWARD` /
   * `FORWARD`. Null for both when it lists none of them, because then nothing is known.
   */
  private fun verticalScrollability(
    scroller: android.view.accessibility.AccessibilityNodeInfo,
  ): Pair<Boolean?, Boolean?> {
    runCatching { scroller.refresh() }
    val ids = scroller.actionList.orEmpty().map { it.id }.toSet()
    val directional = setOf(android.R.id.accessibilityActionScrollUp, android.R.id.accessibilityActionScrollDown)
    val backward = android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
    val forward = android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
    return when {
      ids.any { it in directional } ->
        (android.R.id.accessibilityActionScrollUp in ids) to (android.R.id.accessibilityActionScrollDown in ids)
      backward in ids || forward in ids -> (backward in ids) to (forward in ids)
      else -> null to null
    }.also { Diag.log("  band: the scroller lists scroll actions ${ids.filter { it in directional || it == backward || it == forward }} -> up=${it.first} down=${it.second}") }
  }

  private fun onSwapEdge() {
    repeating = null
    noteDrawnHandles()
    /*
     * A hidden selection is read on the first press after it is made, and that reading sets the edge from
     * its focus: a long-press's is the END. So a swap pressed before any step was undone by the step after
     * it, which moved the END. Measured 2026-12-06 on API 35 with WebView 158: long-press `has`, `⇄ swap`,
     * `← char` moved the END from 11 to 10. A swap on a selection not read yet reads it first, and like a
     * step it first waits for a selection on screen that nothing has announced yet: on a page just opened
     * the long-press was announced only after the swap, which the reading then undid again.
     */
    if (busy) {
      swapNow()
      return
    }
    busy = true
    stoppedWhileWaiting = false
    awaitAnnouncement(android.os.SystemClock.uptimeMillis()) {
      if (observer.chromeHidesSelection && observer.hiddenRoot != null) {
        resolveHidden(userMade = true) {
          busy = false
          swapNow()
        }
      } else {
        busy = false
        swapNow()
      }
    }
  }

  private fun swapNow() {
    driver.activeEdge = if (driver.activeEdge == Edge.END) Edge.START else Edge.END
    locator.forgetAnchor()
    pad?.showStatus(PadStatus.moving(driver.activeEdge))
  }

  private fun describe(outcome: Outcome, toRight: Boolean): String {
    if (outcome != Outcome.NoSelection) return PadStatus.describe(outcome, driver.activeEdge, toRight)
    // Distinguish "there is no selection" from "there is one but I cannot see it", because they need
    // opposite things from the user and the second is common: a selection event fires only on a
    // CHANGE, so one made before the service connected — or a long-press INSIDE an existing
    // selection, which re-selects nothing — leaves the pad blind while text is visibly highlighted.
    // Re-selecting cannot help where Chrome hides the range from this Android (SelectionObserver
    // .chromeHidesSelection): only its flag does, so the status line names it.
    return when {
      // An app whose handles are views of their own has no selection while none of them is on screen.
      DrawnHandles.knows(foregroundPackage()) -> PadStatus.SELECT_FIRST
      !aSelectionSeemsToExist() -> PadStatus.SELECT_FIRST
      hiddenHere() -> {
        // Any Chromium browser can hide it, not only Chrome, so the line names the one in front. The
        // docked status has two lines at 360 dp, so the steps go on the screen a tap on it opens.
        val browser = observer.announced?.packageName ?: rootInActiveWindow?.packageName?.toString()
        hiddenSelectionPackage = browser ?: ""
        val label = FlagHelpActivity.labelOf(this, browser)
        if (browser == null || WebViewHelp.isBrowser(this, browser)) {
          val major = BrowserFlags.installedMajor(this, browser)
          Diag.log("$browser is a browser at Chromium ${major ?: "version not known"}")
          BrowserFlags.status(BrowserFlags.browserName(label), BrowserFlags.fix(major))
        } else {
          // A page in an app's WebView: a browser's flags page would change nothing there.
          val major = WebViewHelp.installedMajor(this)
          Diag.log("$browser is not a browser, so its page is a WebView's (WebView ${major ?: "version not known"})")
          WebViewHelp.status(WebViewHelp.appName(label), WebViewHelp.fix(major))
        }
      }
      drawnTextInFront() -> {
        Diag.log("${foregroundPackage()} draws its own text and announces no selection in it")
        PadStatus.unreported(DrawnText.appName(foregroundPackage()) ?: WebViewHelp.appName(null))
      }
      reselectAdvice.shouldAsk(foregroundPackage(), toolbarWindow()) -> PadStatus.RESELECT
      else -> {
        // Once for each app: the ring keeps 300 lines, and a press repeats this.
        val line = "${foregroundPackage()} announced neither this selection nor the one before it"
        if (line != lastUnreported) Diag.record(this, line)
        lastUnreported = line
        PadStatus.unreported(WebViewHelp.appName(FlagHelpActivity.labelOf(this, foregroundPackage())))
      }
    }
  }

  /** Whether a browser in front hides its selection. One the user has left hides nothing here. */
  private fun hiddenHere(): Boolean = observer.chromeHidesSelection && !selectionLeftBehind()

  /**
   * Whether the remembered selection belongs to a screen the user has left: [RememberedSelection]. It
   * is kept, not forgotten, because it counts again once that screen is back.
   */
  private fun selectionLeftBehind(): Boolean {
    val announced = observer.announced ?: return false
    // Only an app's window can be the one still animating in. A system window that never shows its
    // tree would otherwise keep a left-behind selection for good.
    val onScreen = windows.orEmpty().map { it to it.root?.packageName?.toString() }
      .filter { (window, owner) -> owner != null || window.type == android.view.accessibility.AccessibilityWindowInfo.TYPE_APPLICATION }
      .map { (window, owner) -> window.id to owner }
    return RememberedSelection.gone(announced.packageName, announced.source?.windowId, onScreen) {
      runCatching { announced.source?.refresh() }.getOrNull() == true
    }
  }

  /** Whether the app in front never announces a selection in what it shows: [DrawnText]. */
  private fun drawnTextInFront(): Boolean =
    DrawnText.cannotHelp(foregroundPackage()) { rootInActiveWindow?.let(::showsWebPage) == true }

  /** Whether the user's last selection is in text the app draws, with the text field's own left behind it: [DrawnText.selectedAfterField]. */
  private fun drawnTextSelectedAfterField(): Boolean {
    if (DrawnText.appName(foregroundPackage()) == null || !drawnTextInFront()) return false
    val field = focusedEditableField() ?: observer.announced?.source?.takeIf { it.isEditable } ?: return false
    val box = android.graphics.Rect().also { field.getBoundsInScreen(it) }
    val menus = locator.toolbars(windows.orEmpty(), foregroundPackage(), screenWidth()).map { (window, bounds) ->
      DrawnText.Menu(bounds.top, bounds.bottom, if (android.os.Build.VERSION.SDK_INT >= 34) window.transitionTimeMillis else null)
    }
    // The remembered announcement is read again at each press, which stamps it anew, so the field's own report comes first.
    val fieldAtMs = fieldKeys.reportedAtMs() ?: observer.announced?.atMs ?: 0L
    return DrawnText.selectedAfterField(menus, box.top, box.bottom, fieldAtMs, (FIELD_MENU_REACH_DP * resources.displayMetrics.density).toInt())
  }

  /** Whether [root] or anything under it is a web page, looking at no more than [PAGE_NODE_BUDGET] nodes. */
  private fun showsWebPage(root: android.view.accessibility.AccessibilityNodeInfo): Boolean {
    val pending = ArrayDeque<android.view.accessibility.AccessibilityNodeInfo>().apply { add(root) }
    var visited = 0
    while (pending.isNotEmpty() && visited < PAGE_NODE_BUDGET) {
      val node = pending.removeFirst()
      visited++
      if (node.className?.toString() == "android.webkit.WebView") return true
      for (i in 0 until node.childCount) node.getChild(i)?.let(pending::add)
    }
    return false
  }

  private fun foregroundPackage(): String? = rootInActiveWindow?.packageName?.toString()

  private fun toolbarWindow(): Int? =
    locator.toolbarWindowId(windows.orEmpty(), foregroundPackage(), screenWidth())

  /**
   * Whether *something* on screen looks like a live selection, even though nothing has been
   * announced. The floating toolbar is a real window, so its presence is the signal.
   */
  private fun aSelectionSeemsToExist(): Boolean {
    val foreground = rootInActiveWindow?.packageName?.toString() ?: return false
    return locator.toolbarCentreX(windows.orEmpty(), foreground, screenWidth()) != null
  }

  // --------------------------------------------------------- GestureDispatcher

  /**
   * A drag of the selection handle — with a deliberate detour, for safety rather than for effect.
   *
   * The steps this loop makes are small: a few pixels to creep one character, a few tens to cross a
   * word. A touch that moves less than the system's touch slop and lifts inside the tap timeout **is
   * a tap**, so a drag that misses its handle does not fail quietly — the page receives a click, and
   * on a link that NAVIGATES. Measured the hard way: during testing the article changed underneath
   * twice and three stray tabs were opened.
   *
   * So every drag first travels past the slop and only then comes back to where it was actually
   * meant to end. A miss now reads as a scroll — recoverable, and it does not take the page with it
   * — while a hit still finishes at the intended pixel, because the selection follows the finger and
   * the loop reads the state only once the announcements go quiet.
   *
   * "Comes back" is not free, though: the target app sees the visit. With [pastTarget] false the
   * detour goes no further than [to], and only as far as one pixel past the touch slop, so a reach
   * longer than the slop is a straight drag. The miss still reads as a scroll. See
   * `SelectionDriver.growOneUnit` for what the visit cost a word grow on Chrome.
   */
  override fun drag(
    from: PointF,
    to: PointF,
    durationMs: Long,
    pastTarget: Boolean,
    onFinished: (Boolean) -> Unit,
  ) {
    val touchSlop = ViewConfiguration.get(this).scaledTouchSlop
    val forward = to.x >= from.x
    // Not past [to]: only as far as the slop needs, which a reach longer than the slop already is.
    val distance = if (pastTarget) {
      (touchSlop * SLOP_MULTIPLE).toFloat()
    } else {
      maxOf(kotlin.math.abs(to.x - from.x), touchSlop + 1f)
    }
    val away = if (forward) distance else -distance
    val start = onScreen(from)
    val lead = edgeLead(start, PointF(from.x + away, from.y))
    val detour = onScreen(PointF(from.x + away, from.y + lead))
    val end = onScreen(to)
    val path = Path().apply {
      moveTo(start.x, start.y)
      if (lead != 0f) {
        val raised = onScreen(PointF(start.x, start.y + lead))
        lineTo(raised.x, raised.y)
        Diag.log("  drag: rising ${-lead} px before it leaves the side gesture zone")
      }
      lineTo(detour.x, detour.y)
      if (end.x != detour.x || end.y != detour.y) lineTo(end.x, end.y)
    }
    awaitToolbarBeforeEdgeDownUnlessRefused(start) { dragNow(start, path, durationMs, onFinished) }
  }

  /** [awaitToolbarBeforeEdgeDown], skipped when [noteEdgeZone] is about to drop the touch-down anyway. */
  private fun awaitToolbarBeforeEdgeDownUnlessRefused(down: PointF, then: () -> Unit) {
    if (edgeZoneUnanswered() || forceSwallowEdgeZone) then() else awaitToolbarBeforeEdgeDown(down, then = then)
  }

  private fun dragNow(start: PointF, path: Path, durationMs: Long, onFinished: (Boolean) -> Unit) {
    // Not dispatched, and said so: a press that goes on escalating into a heads-up gets nowhere.
    if (noteForeignWindow(start)) {
      Diag.log("  the drag was not dispatched")
      onFinished(false)
      return
    }
    when (noteEdgeZone(start)) {
      EdgeZoneDown.CLEAR, EdgeZoneDown.MADE -> Unit
      // Played as far as the press can tell, as on a ROM whose edge gesture took it.
      EdgeZoneDown.SWALLOWED -> {
        Diag.log("  the drag was not dispatched")
        onFinished(true)
        return
      }
      // Not dispatched, and said so, so the escalation ends here rather than waiting out every try.
      EdgeZoneDown.UNANSWERED -> {
        Diag.log("  the drag was not dispatched")
        onFinished(false)
        return
      }
    }
    clearThePadFor(start) {
      dispatch(GestureDescription.StrokeDescription(path, 0, durationMs)) { played ->
        // Straight after the lift, while the app still has its toolbar down for the drag.
        noteToolbarAfterEdgeDown("drag")
        onFinished(played)
      }
    }
  }

  /**
   * Drag, then hold at the destination without lifting — two chained strokes, because
   * `continueStroke` produces a stroke for the *next* gesture and keeps the pointer down between
   * them. The page steps scroll with it: a swipe that stands still before it lifts has no velocity
   * left to fling with, so the page travels the distance asked.
   *
   * The hold is a zero-length `moveTo` continuation that does not itself continue, and that shape
   * plays: measured 2026-09-28, a 1200 ms hold reported completed and the press took 1560 ms. It is
   * a zero-length continuation that is itself CONTINUED which is refused (see [HeldPointer]).
   */
  override fun dragAndHold(
    from: PointF,
    to: PointF,
    dragMs: Long,
    holdMs: Long,
    onFinished: (Boolean) -> Unit,
  ) {
    val start = onScreen(from)
    val end = onScreen(to)
    val move = GestureDescription.StrokeDescription(
      Path().apply {
        moveTo(start.x, start.y)
        lineTo(end.x, end.y)
      },
      0,
      dragMs,
      true,
    )
    if (noteForeignWindow(start)) {
      Diag.log("  the swipe was not dispatched")
      onFinished(false)
      return
    }
    clearThePadFor(start) {
      dispatch(move) { moved ->
        if (!moved) {
          onFinished(false)
          return@dispatch
        }
        val hold = move.continueStroke(Path().apply { moveTo(end.x, end.y) }, 0, holdMs, false)
        dispatch(hold, onFinished)
      }
    }
  }

  /**
   * The held route (the held-pointer fix). The grab travels past the touch slop for the same reason [drag] does — a
   * miss that reads as a tap navigates — and [HeldPointer] adds the detour itself.
   */
  override fun grabAndHold(
    from: PointF,
    to: PointF,
    detourBack: Boolean,
    pastTarget: Boolean,
    jump: Boolean,
    onGrabbed: (Boolean) -> Unit,
  ) {
    // A chain from a previous press cannot be reused: the press itself is a real touch, and a real
    // touch ends the target app's tracking of the handle even though the chain survives it
    // (measured, the held-pointer fix). So start clean rather than inheriting a pointer the app has stopped
    // following.
    if (heldPointer.isHeld) heldPointer.releaseNow()
    // Not past [to]: the same bound [drag] uses, as far as [to] or one pixel past the slop.
    val shortDetour = if (pastTarget) null else ViewConfiguration.get(this).scaledTouchSlop + 1f
    awaitToolbarBeforeEdgeDownUnlessRefused(onScreen(from)) { grabNow(from, to, detourBack, shortDetour, jump, onGrabbed) }
  }

  private fun grabNow(
    from: PointF,
    to: PointF,
    detourBack: Boolean,
    shortDetour: Float?,
    jump: Boolean,
    onGrabbed: (Boolean) -> Unit,
  ) {
    if (noteForeignWindow(onScreen(from))) {
      Diag.log("  the grab was not dispatched")
      onGrabbed(false)
      return
    }
    when (noteEdgeZone(onScreen(from))) {
      EdgeZoneDown.CLEAR -> Unit
      EdgeZoneDown.MADE -> heldDownInEdgeZone = true
      EdgeZoneDown.SWALLOWED, EdgeZoneDown.UNANSWERED -> {
        Diag.log("  the grab was not dispatched")
        onGrabbed(false)
        return
      }
    }
    clearThePadFor(onScreen(from)) {
      heldPointer.grab(from, to, detourBack, shortDetour, jump) { grabbed ->
        pad?.touchedDown()
        noteToolbarAfterEdgeDown("grab")
        onGrabbed(grabbed)
      }
    }
  }

  /**
   * Refused, and the pointer lifted, when it went down in a side gesture zone and nothing has been
   * announced since: the edge gesture took the down, so the target app is not following this
   * pointer, and every push of it is time spent on nothing. Measured 2026-10-10 on the handset, a
   * right-margin grab went on into six snap-through pushes, about 1.6 s of a 2.0 s press.
   */
  override fun moveHeld(to: PointF): Boolean {
    if (heldDownInEdgeZone && heldPointer.isHeld) noteToolbarAfterEdgeDown("held")
    if (heldDownInEdgeZone && heldPointer.isHeld && edgeZoneUnanswered()) {
      Diag.log("  held: the grab in a side gesture zone went unanswered — lifting rather than pushing on")
      heldPointer.releaseNow()
      return false
    }
    return heldPointer.moveTo(to)
  }

  override fun releaseHeld(slowly: Boolean, onLifted: () -> Unit) = heldPointer.release(slowly, onLifted)

  override fun heldAt(): PointF? = heldPointer.position

  // Not `resources.displayMetrics`: on older Android that already excludes the navigation bar, and
  // `systemBottomInset` is measured from the true bottom of the screen, so the bar was paid twice.
  override fun screenWidth(): Int = Compat.screenBounds(this).width()

  override fun screenHeight(): Int = Compat.screenBounds(this).height()

  // The rig reports a 159 px status bar and a 183 px mandatory gesture zone below it.
  override fun systemTopInset(): Int = maxOf(Compat.statusBarTop(this), Compat.gestureZones(this).top)

  // The rig reports a 48 px navigation bar and a 64 px mandatory gesture zone above the screen's bottom.
  override fun systemBottomInset(): Int = Compat.gestureZones(this).bottom

  override fun touchSlop(): Int =ViewConfiguration.get(this).scaledTouchSlop

  /**
   * [point], moved onto the screen if it lies off it.
   *
   * Every point a stroke visits goes through here, because `StrokeDescription` THROWS on a path
   * whose bounds are negative, and the throw kills the process: the pad vanishes mid-press and the
   * system restarts the service a second later. Measured 2026-09-24 on the rig, a walk-back whose
   * reach escalated leftward from a handle at x 84 aimed its seventh try below 0. A slop detour
   * near the left edge goes negative on its own. The callers stop escalating at the edge; this is
   * the floor under all of them, so no caller's arithmetic can take the service down.
   */
  private fun onScreen(point: PointF) = PointF(
    point.x.coerceIn(0f, (screenWidth() - 1).toFloat()),
    point.y.coerceIn(0f, (screenHeight() - 1).toFloat()),
  ).also {
    lastStrokePoint = it
    lastStrokeAtMs = android.os.SystemClock.uptimeMillis()
  }

  /**
   * `onCompleted` means the strokes were played, NOT that the target app did anything with them, and
   * `dispatchGesture` returning true means only "accepted for dispatch". Everything downstream
   * therefore verifies by reading the selection back, never by trusting either of these.
   */
  private fun dispatch(stroke: GestureDescription.StrokeDescription, onFinished: (Boolean) -> Unit) {
    val gesture = GestureDescription.Builder().addStroke(stroke).build()
    val callback = object : GestureResultCallback() {
      override fun onCompleted(gestureDescription: GestureDescription?) = finish(true)
      override fun onCancelled(gestureDescription: GestureDescription?) = finish(false)
      private fun finish(completed: Boolean) {
        runCatching { onFinished(completed) }
      }
    }
    if (!dispatchGesture(gesture, callback, null)) onFinished(false)
  }

  companion object {
    /**
     * The connected service, so the launcher screen can put a closed pad back.
     *
     * A plain reference rather than a bound service or a broadcast: the activity and the service
     * share one process (no `android:process` in the manifest), and anything more elaborate would
     * be ceremony around a field. Cleared in [onUnbind], so a stale instance cannot be poked.
     */
    private var connected: AscAccessibilityService? = null

    /**
     * Tells the other two toggles, the Quick Settings tile and the ongoing notification, that the
     * pad's state changed. Called wherever the pad opens, closes, connects or goes.
     */
    fun refreshToggles(context: android.content.Context) {
      PadTileService.refresh(context)
      PadNotification.refresh(context)
      onToggled?.invoke()
    }

    /**
     * Called on the main thread wherever [refreshToggles] is, connects and unbinds included, so the
     * launcher screen, while it is in front, follows the service as it comes and goes.
     */
    var onToggled: (() -> Unit)? = null

    /** Puts the pad back after the user closed it. False when the service is not running. */
    fun showPad(): Boolean {
      val service = connected ?: return false
      if (service.pad == null) return false
      service.settings?.padVisible = true
      // The user asking for the pad outranks a dialog it stepped aside for.
      service.handler.removeCallbacks(service.comeBackAnyway)
      service.asideFor = null
      if (service.settingsInFront) service.shownOverSettings = true
      // While the device is locked this only records the wish; the unlock shows it ([LockGate]).
      // The mask is off while the pad is closed, so a selection already up gets its cover back there.
      service.applyLockGate()
      refreshToggles(service)
      return true
    }

    /**
     * Whether the user wants the pad on screen, or null when the service is not running. Read by the
     * tile, which shows the wish rather than the window, so a lock does not flip it off.
     */
    fun padShowing(): Boolean? = connected?.padWanted()

    /**
     * Takes the pad off screen while a system dialog the app asked for is up, without changing
     * whether the user wants it, and brings it back at [comeBack] or after [ASIDE_TIMEOUT_MS].
     *
     * The accessibility overlay draws above SystemUI's dialogs: on the OnePlus 15 (2026-11-09) the
     * docked pad covered the "Add tile" dialog's `Don't add tile` and `Add tile`, so the request
     * could not be answered. Does nothing when the service is not running.
     */
    fun stepAside(reason: String) {
      val service = connected ?: return
      service.asideFor = reason
      service.handler.removeCallbacks(service.comeBackAnyway)
      service.handler.postDelayed(service.comeBackAnyway, ASIDE_TIMEOUT_MS)
      service.applyLockGate()
    }

    /** Ends [stepAside]: the pad returns if the user still wants it and the device is unlocked. */
    fun comeBack() {
      connected?.comeBackNow()
    }

    /**
     * How long [stepAside] waits for its dialog's answer before bringing the pad back regardless.
     * SystemUI answers whenever its dialog goes, by either button, Back or a tap outside, so this is
     * only a net under a SystemUI that never answers. It is long because coming back early puts the
     * pad over a dialog still waiting: on the rig (2026-11-10) a 2 min net fired with it still up.
     */
    const val ASIDE_TIMEOUT_MS = 600_000L

    /** How soon the Settings check looks again at a top window that has no tree yet. */
    const val SETTINGS_RECHECK_MS = 300L

    /** How many times in a row it looks again before waiting for the next window event. */
    const val SETTINGS_RECHECKS = 10

    /** Whether a connected instance exists in this process ([ServiceStatus]). */
    fun running(): Boolean = connected != null

    /**
     * Shows a closed pad or closes an open one, as the tile and the accessibility button do.
     * Returns whether the pad is now wanted, or null when the service is not running.
     */
    fun togglePad(): Boolean? {
      val service = connected ?: return null
      val wanted = service.padWanted() ?: return null
      // Stepped aside for Settings, the pad is wanted but not on screen, and a toggle that closed it
      // would make the user's first tap there do nothing they can see. Show it over Settings instead.
      if (wanted && service.asideForSettings()) return showPad()
      return if (wanted) {
        service.closePad()
        false
      } else {
        showPad()
      }
    }

    /** How far past the touch slop a drag detours, so a miss cannot read as a tap. */
    const val SLOP_MULTIPLE = 2

    /** A lift still needs a stroke, and the shortest legal one will do. */
    const val LIFT_MS = 1L

    /** How long a press waits for a selection on screen to be announced, and how often it looks. */
    const val ANNOUNCEMENT_WAIT_MS = 1500L
    const val ANNOUNCEMENT_POLL_MS = 100L

    /** How recent a stroke must be for its last point to say where a hidden selection moved to. */
    const val STROKE_POINT_FRESH_MS = 3000L

    /** How much longer a press waits for its selection while the hidden-selection probe runs. */
    const val PROBE_WAIT_MS = 2500L

    /** How long a new hidden selection waits for its focus caret to be measured: see [awaitHiddenCaret]. */
    const val HIDDEN_CARET_WAIT_MS = 1000L

    /** How long an announcement stays trustworthy before the node rung is worth a walk. */
    const val STALE_MS = 4000L

    /** How long a text field's cold node is asked again before it is moved without its handles: see [awaitAim]. */
    private const val FIELD_AIM_MS = 300L
    private const val FIELD_AIM_POLL_MS = 100L

    /** The debug marker file that leaves the next connection inert, as if not running: see [onServiceConnected]. */
    const val FORCE_NOT_RUNNING = "force-not-running"

    /** The debug marker file under `filesDir` that forces the 36.1 gate off: see [onServiceConnected]. */
    const val FORCE_NO_EXTENDED_SELECTION = "force-no-extended-selection"

    /** How many nodes [showsWebPage] looks at: a web view sits high in its screen's tree. */
    const val PAGE_NODE_BUDGET = 400

    /** How far a text field's own copy menu can be from the field: it goes past the handles where there is no room above. */
    private const val FIELD_MENU_REACH_DP = 56

    /** How far above an announced paragraph an editable block is looked for. */
    const val EDITABLE_ANCESTOR_DEPTH = 8

    /** The debug marker file that drops every announcement: see [ReselectAdvice]. */
    const val FORCE_NO_ANNOUNCEMENTS = "force-no-announcements"

    /** The debug marker file that makes every per-character ask refuse: see [onServiceConnected]. */
    const val FORCE_REFUSE_CHARACTER_RECTS = "force-refuse-character-rects"

    /** The debug marker file that drops a handle touch-down in a side gesture zone: see [noteEdgeZone]. */
    const val FORCE_SWALLOW_EDGE_ZONE = "force-swallow-edge-zone"

    /** The debug marker file that cuts every page scroll short: see `SelectionDriver.forceShortScroll`. */
    const val FORCE_SHORT_SCROLL = "force-short-scroll"

    /** The debug marker file that drops a page step's first scroll swipe: see `SelectionDriver.forceDeadSwipe`. */
    const val FORCE_DEAD_SWIPE = "force-dead-swipe"

    /** The debug marker file that keeps the move onto a node's last caret silent: see `SelectionDriver.forceSilentNodeEnd`. */
    const val FORCE_SILENT_NODE_END = "force-silent-node-end"

    /** The debug marker file that announces a leaf's selection in its container's frame: see `SelectionObserver.forceContainerFrame`. */
    const val FORCE_CONTAINER_FRAME = "force-container-frame"

    /** The debug marker file that makes the moving edge's node refuse `refresh()`: see `SelectionDriver.forceStaleSource`. */
    const val FORCE_STALE_SOURCE = "force-stale-source"

    /** The debug marker file that reads a held char grab's landing as re-anchored: see `SelectionDriver.forceReanchor`. */
    const val FORCE_REANCHOR = "force-reanchor"

    /** The debug marker file that requests a stop as each held char grab is judged: see `SelectionDriver.forceStopAfterGrab`. */
    const val FORCE_STOP_AFTER_GRAB = "force-stop-after-grab"

    /** How far [contentBand] walks up from a source node looking for the page's scroller. */
    const val MAX_ANCESTORS = 64

    /**
     * How long after the last press the held pointer is lifted.
     *
     * Long enough that a run of presses shares one grab, short enough that the app is not left
     * mid-drag when the user has moved on.
     */
    const val RELEASE_IDLE_MS = 1500L

    /**
     * How long a touch-down in a side gesture zone waits for the target app's toolbar to come back
     * first: see [awaitToolbarBeforeEdgeDown]. The driver's own wait for it is 900 ms too.
     */
    const val EDGE_DOWN_TOOLBAR_WAIT_MS = 900L

    const val EDGE_DOWN_TOOLBAR_POLL_MS = 25L

    /**
     * How long [awaitPadUntouchable] waits for the pad to leave the window list, and how often it looks.
     * The longest measured was 473 ms, on a guest with four cores and sixteen busy loops.
     */
    private const val PAD_UNLISTED_WAIT_MS = 600L
    private const val PAD_UNLISTED_POLL_MS = 15L

    /**
     * The oldest platform measured to take the pad out of the window list once it lets touches through.
     * API 26 and 30 keep it there, so a press would wait [PAD_UNLISTED_WAIT_MS] for nothing. API 31 to 34
     * are not measured, and keep the fixed wait alone.
     */
    private const val PAD_UNLISTED_SDK = 35

    /** How far past the touch slop [edgeLead]'s rise goes, so the strip has seen a vertical move. */
    const val EDGE_LEAD_PAST_SLOP_DP = 4f
  }
}
