package dev.mnaoumov.selectionpad

import android.app.Activity
import android.app.AlertDialog
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

/**
 * The launcher entry, and the **prominent disclosure** Play requires of an accessibility app that is
 * not an `isAccessibilityTool`.
 *
 * The requirement is specific and it is why this is a screen rather than a line in a settings menu:
 * the disclosure must appear during normal use, must ask for affirmative consent, and is not
 * satisfied by the privacy policy. It also has to be demonstrable in the review video, so the flow
 * is deliberately linear — read, agree, then and only then the settings link.
 *
 * That consent step is all the screen shows until the user agrees or the service is on
 * ([Disclosure]). After that it opens on the pad's controls, with the disclosure behind a button.
 */
class MainActivity : Activity() {

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    SystemBars.beforeContent(this)

    consentColumn = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

    consentColumn.addView(
      TextView(this).apply {
        text = getString(R.string.disclosure_title)
        textSize = 22f
      }
    )

    consentColumn.addView(
      TextView(this).apply {
        text = getString(R.string.disclosure_body)
        textSize = 15f
        setPadding(0, PADDING, 0, PADDING)
      }
    )

    consentColumn.addView(
      Button(this).apply {
        text = getString(R.string.disclosure_agree)
        setOnClickListener {
          settings.consentGiven = true
          Diag.log("launcher: consent recorded")
          Toast.makeText(this@MainActivity, R.string.consent_recorded, Toast.LENGTH_LONG).show()
          startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
      }
    )

    /*
     * Declining has to be as available as agreeing, or the "consent" is only a speed bump: Play's
     * prominent-disclosure requirement is an affirmative choice, and a choice needs a second
     * option. Declining changes nothing — the service stays off because nothing turned it on.
     */
    consentColumn.addView(
      Button(this).apply {
        text = getString(R.string.disclosure_decline)
        setOnClickListener {
          Toast.makeText(this@MainActivity, R.string.disclosure_declined, Toast.LENGTH_LONG).show()
          finish()
        }
      }
    )

    /*
     * Play requires the privacy policy to be linked "on your store listing and within your app"
     * (Console, App content → Privacy policy). It sits with the disclosure because that is the screen
     * a reviewer reads, and on the normal screen too.
     */
    consentColumn.addView(privacyPolicyButton())

    column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

    column.addView(
      TextView(this).apply {
        text = getString(R.string.app_name)
        textSize = 22f
      }
    )

    // First thing under the title: a shortcut is the trap a new user meets before anything else.
    column.addView(buttonWarning)
    column.addView(switchedOffRow)
    column.addView(offRow)

    /*
     * The way back from the pad's own close button.
     *
     * Closing the pad hides the overlay and leaves the service connected, so putting it back is a
     * method call rather than a trip through Accessibility settings and its confirmation dialog.
     */
    column.addView(
      Button(this).apply {
        text = getString(R.string.show_pad)
        setOnClickListener {
          val message = when {
            AscAccessibilityService.showPad() -> R.string.pad_shown
            ServiceStatus.state(this@MainActivity) == ServiceStatus.State.NOT_RUNNING -> R.string.pad_enabled_not_running
            else -> R.string.pad_not_running
          }
          Toast.makeText(this@MainActivity, message, Toast.LENGTH_LONG).show()
          showNotRunningRow()
        }
      }
    )

    column.addView(notRunningRow)
    column.addView(xiaomiRow)
    column.addView(guideRow)
    column.addView(togglesRow)
    column.addView(batteryRow)

    /*
     * The disclosure on request, once consent is recorded or the service is on (owner, 2026-11-11).
     * Play asks for it before the grant, which the consent step does, not on every visit.
     */
    column.addView(
      Button(this).apply {
        text = getString(R.string.disclosure_link)
        setOnClickListener { showDisclosure() }
      }
    )
    column.addView(privacyPolicyButton())

    /*
     * The lifecycle ring (`Diag.record`) is what says why the service stopped running, and on the Play
     * build `run-as` cannot read it. This hands it to the share sheet as text, so it can be sent from
     * the phone whether or not the service is bound. The ring holds no page text, and sharing needs no
     * permission.
     */
    column.addView(
      Button(this).apply {
        text = getString(R.string.share_diagnostic_log)
        setOnClickListener {
          val lines = Diag.lifecycleLines(this@MainActivity)
          val version = runCatching { packageManager.getPackageInfo(packageName, 0).versionName }.getOrNull()
          val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, getString(R.string.share_diagnostic_log_subject))
            putExtra(Intent.EXTRA_TEXT, Diag.shareText(version, Build.VERSION.SDK_INT, "${Build.MANUFACTURER} ${Build.MODEL}", lines))
          }
          Diag.log("diag: sharing ${lines.size} lifecycle line(s)")
          // The docked pad draws over the share sheet's targets (the rig, 2026-11-11), so it steps
          // aside until this screen is back in front.
          AscAccessibilityService.stepAside("the share sheet")
          sharing = true
          runCatching { startActivity(Intent.createChooser(send, getString(R.string.share_diagnostic_log))) }
            .onFailure {
              sharing = false
              AscAccessibilityService.comeBack()
              Toast.makeText(this@MainActivity, R.string.share_diagnostic_log_none, Toast.LENGTH_LONG).show()
            }
        }
      }
    )

    root = LinearLayout(this).apply {
      orientation = LinearLayout.VERTICAL
      addView(consentColumn)
      addView(column)
    }
    scroll = ScrollView(this).apply { addView(root) }
    SystemBars.fit(this, scroll, root, contentEdges())
    setContentView(scroll)
  }

  private lateinit var scroll: ScrollView
  private lateinit var root: LinearLayout

  /** The consent step: the full disclosure, "I understand", "No thanks" and the privacy policy. */
  private lateinit var consentColumn: LinearLayout

  /** The normal screen, shown once consent is recorded or the service is on ([Disclosure]). */
  private lateinit var column: LinearLayout

  private var screen: Disclosure.Screen? = null

  /** Shows the consent step or the normal screen, whichever [Disclosure] picks for the state now. */
  private fun showScreen() {
    val next = Disclosure.screen(settings.consentGiven, serviceEnabled())
    consentColumn.visibility = if (next == Disclosure.Screen.CONSENT) View.VISIBLE else View.GONE
    column.visibility = if (next == Disclosure.Screen.MAIN) View.VISIBLE else View.GONE
    if (next != screen) {
      screen = next
      Diag.log("launcher: showing the ${if (next == Disclosure.Screen.CONSENT) "consent step" else "normal screen"}")
    }
  }

  /**
   * What the pad is for and how to use it, open until the user taps "Got it" ([PadSettings.guideDismissed]).
   *
   * Two of three closed testers (2026-11-21) could not tell what the buttons did, because nothing said
   * that the text is long-pressed in another app first, or that a press moves an end of the selection.
   */
  private val guideRow: LinearLayout by lazy {
    LinearLayout(this).apply {
      orientation = LinearLayout.VERTICAL
      setPadding(0, PADDING / 2, 0, 0)
      addView(guideBody)
      addView(guideButton)
    }
  }

  private val guideBody: LinearLayout by lazy {
    LinearLayout(this).apply {
      orientation = LinearLayout.VERTICAL
      addView(
        TextView(this@MainActivity).apply {
          text = getString(R.string.guide_body)
          textSize = 14f
        }
      )
      val browser = if (Compat.hasExtendedSelection()) null else hiddenSelectionBrowser()
      /*
       * From Chromium 158 there is no setting to turn off, and none is needed: the pad reads the hidden
       * selection with [HiddenSelectionProbe]. So no warning is given ahead of time; the status line
       * still explains a selection the probe cannot find.
       */
      val noFix = browser != null &&
        BrowserFlags.fix(BrowserFlags.installedMajor(this@MainActivity, browser)) == WebViewHelp.Fix.NONE
      if (browser != null && !noFix) {
        addView(
          TextView(this@MainActivity).apply {
            text = getString(R.string.guide_browser)
            textSize = 14f
            setPadding(0, PADDING / 4, 0, 0)
          }
        )
        addView(
          Button(this@MainActivity).apply {
            text = getString(R.string.guide_browser_steps, BrowserFlags.browserName(FlagHelpActivity.labelOf(this@MainActivity, browser)))
            setOnClickListener {
              startActivity(Intent(this@MainActivity, FlagHelpActivity::class.java).putExtra(FlagHelpActivity.EXTRA_PACKAGE, browser))
            }
          }
        )
      }
    }
  }

  private val guideButton: Button by lazy {
    Button(this).apply {
      setOnClickListener {
        settings.guideDismissed = !settings.guideDismissed
        Diag.log("launcher: the how-to is ${if (settings.guideDismissed) "put away" else "open"}")
        showGuide()
        column.post { logFit() }
      }
    }
  }

  private fun showGuide() {
    guideBody.visibility = if (settings.guideDismissed) View.GONE else View.VISIBLE
    guideButton.text = getString(if (settings.guideDismissed) R.string.guide_open else R.string.guide_close)
  }

  /** The Chromium browser whose steps the how-to offers, or null when there is none ([BrowserFlags.forLauncher]). */
  private fun hiddenSelectionBrowser(): String? {
    val view = Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")).addCategory(Intent.CATEGORY_BROWSABLE)
    val default = packageManager.resolveActivity(view, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
    return BrowserFlags.forLauncher(default) { packageManager.getLaunchIntentForPackage(it) != null }
  }

  /** The disclosure on request, from the normal screen. Reading it records nothing and changes nothing. */
  private fun showDisclosure() {
    Diag.log("launcher: showing the disclosure on request")
    // The docked pad draws over the dialog's last lines and its OK button (the phone, 2026-11-15),
    // so it steps aside while the dialog is up, as it does for the add-tile dialog and the share
    // sheet. Every way the dialog goes (OK, Back, a tap outside, this screen ending) dismisses it.
    AscAccessibilityService.stepAside("the disclosure dialog")
    disclosureDialog = AlertDialog.Builder(this)
      .setTitle(R.string.disclosure_link)
      .setMessage(R.string.disclosure_body)
      .setPositiveButton(android.R.string.ok, null)
      .setOnDismissListener {
        disclosureDialog = null
        AscAccessibilityService.comeBack()
      }
      .show()
  }

  /** The disclosure dialog while it is up, so this screen ending can dismiss it and bring the pad back. */
  private var disclosureDialog: AlertDialog? = null

  override fun onDestroy() {
    disclosureDialog?.dismiss()
    shortcutDialog?.dismiss()
    super.onDestroy()
  }

  /**
   * The privacy policy link. A VIEW intent hands the URL to a browser, so the app itself still needs
   * no INTERNET permission.
   */
  private fun privacyPolicyButton() = Button(this).apply {
    text = getString(R.string.privacy_policy)
    setOnClickListener {
      val page = Uri.parse(PRIVACY_POLICY_URL)
      runCatching { startActivity(Intent(Intent.ACTION_VIEW, page)) }
        .onFailure {
          Toast.makeText(
            this@MainActivity,
            getString(R.string.privacy_policy_no_browser, PRIVACY_POLICY_URL),
            Toast.LENGTH_LONG,
          ).show()
        }
    }
  }

  /**
   * Logs whether the first line starts below the status bar, whether the last view ends above the
   * gesture bar once scrolled to the end, and whether the screen fits without scrolling (the consent
   * step should), so the rig can check it without reading a screenshot. Rectangles and verdicts
   * only, never the text.
   */
  private fun logFit() {
    val bars = SystemBars.barsOf(scroll)
    val shown = if (consentColumn.visibility == View.VISIBLE) consentColumn else column
    val last = (shown.childCount - 1 downTo 0).map { shown.getChildAt(it) }
      .first { it.visibility == View.VISIBLE }
    // The scroll view fills the window, so its padding is where the viewport sits in the window.
    val top = scroll.paddingTop + shown.top + shown.getChildAt(0).top - scroll.scrollY
    val viewport = scroll.height - scroll.paddingTop - scroll.paddingBottom
    val bottom = SystemBars.bottomAtEnd(shown.top + last.bottom, root.height, scroll.paddingTop, viewport)
    val starts = SystemBars.startsClear(top, bars.top)
    val ends = SystemBars.endsClear(bottom, scroll.height, bars.bottom)
    val scrolls = root.height > viewport
    if (shown == column && guideRow.visibility == View.VISIBLE) {
      Diag.log(
        "how-to fit: ${guideRow.height} px from content y ${shown.top + guideRow.top} to ${shown.top + guideRow.bottom}, " +
          "with ${viewport - root.paddingBottom} px of the screen clear of the pad (open=${!settings.guideDismissed})"
      )
    }
    Diag.log(
      "disclosure fit (${if (shown == consentColumn) "consent step" else "normal screen"}): first line at " +
        "y $top against a top bar of ${bars.top} (clear=$starts), last view at y $bottom scrolled to " +
        "the end, in a ${scroll.height} px window with a bottom bar of ${bars.bottom} (clear=$ends), " +
        "content ${root.height} px in a ${viewport} px viewport (scrolls=$scrolls)"
    )
  }

  /**
   * Says that the service is off and where to turn it on, on the normal screen after consent is
   * recorded. [switchedOffRow] covers a service that has run before and was switched off.
   */
  private val offRow: LinearLayout by lazy {
    LinearLayout(this).apply {
      orientation = LinearLayout.VERTICAL
      setPadding(0, PADDING, 0, 0)
      visibility = View.GONE
      addView(
        TextView(this@MainActivity).apply {
          text = getString(R.string.service_off_body)
          textSize = 15f
        }
      )
      addView(
        Button(this@MainActivity).apply {
          text = getString(R.string.switched_off_settings)
          setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        }
      )
    }
  }

  /**
   * Asks for the battery-optimization exemption, shown only while the app does not have it.
   *
   * **An optimized app's service is killed and restarted by the ROM, again and again.** Measured on a
   * OnePlus 15 (OxygenOS 16) on 2026-10-16: six kills in 21 minutes, each logged by its battery
   * manager as `o-kill(72) ... with powersavemode`, each followed by the accessibility manager
   * restarting the service. Every kill drops the selection state and any run in progress.
   *
   * **The settings list, not the direct prompt.** `ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`
   * would be one tap, but it needs the `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` permission, which ends
   * a permission the app otherwise does without, and Play allows that permission only for apps whose core
   * function cannot work otherwise. The settings list needs no permission at all. The OEM link is
   * there because OnePlus and others add a second switch of their own ("Allow background activity")
   * that the platform exemption does not cover.
   */
  private val batteryRow by lazy {
    LinearLayout(this).apply {
      orientation = LinearLayout.VERTICAL
      setPadding(0, PADDING, 0, 0)
      addView(
        TextView(this@MainActivity).apply {
          text = getString(R.string.battery_body)
          textSize = 15f
        }
      )
      addView(
        Button(this@MainActivity).apply {
          text = getString(R.string.battery_settings)
          setOnClickListener {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
          }
        }
      )
      addView(
        Button(this@MainActivity).apply {
          text = getString(R.string.battery_oem_help)
          setOnClickListener { openMakerHelp() }
        }
      )
    }
  }

  private fun openMakerHelp() {
    val page = Uri.parse(BackgroundHelp.helpUrl(BackgroundHelp.manufacturer(this)))
    runCatching { startActivity(Intent(Intent.ACTION_VIEW, page)) }
      .onFailure { Toast.makeText(this, page.toString(), Toast.LENGTH_LONG).show() }
  }

  /**
   * Xiaomi's own background switches, which Android's battery exemption does not cover
   * ([BackgroundHelp]). It sits under [notRunningRow], whose state HyperOS is the likely cause of.
   */
  private val xiaomiRow: LinearLayout by lazy {
    LinearLayout(this).apply {
      orientation = LinearLayout.VERTICAL
      setPadding(0, PADDING, 0, 0)
      visibility = View.GONE
      addView(
        TextView(this@MainActivity).apply {
          text = getString(R.string.xiaomi_body)
          textSize = 15f
        }
      )
      addView(
        Button(this@MainActivity).apply {
          text = getString(R.string.xiaomi_app_info)
          setOnClickListener {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
          }
        }
      )
      addView(
        Button(this@MainActivity).apply {
          text = getString(R.string.battery_oem_help)
          setOnClickListener { openMakerHelp() }
        }
      )
      addView(xiaomiDone)
    }
  }

  private val xiaomiDone: Button by lazy {
    Button(this).apply {
      text = getString(R.string.xiaomi_done)
      setOnClickListener {
        settings.backgroundStepsDone = true
        showXiaomiRow()
      }
    }
  }

  private fun showXiaomiRow() {
    // The not-running row waits for its grace period, and this follows the row rather than the state.
    val notRunning = notRunningRow.visibility == View.VISIBLE
    val xiaomi = BackgroundHelp.isXiaomi(BackgroundHelp.manufacturer(this))
    val shows = BackgroundHelp.showsXiaomiSteps(xiaomi, settings.backgroundStepsDone, notRunning)
    // While the service is down, "I have done this" would not put the row away, so it is not offered.
    xiaomiDone.visibility = if (notRunning) View.GONE else View.VISIBLE
    if (xiaomiRow.visibility == (if (shows) View.VISIBLE else View.GONE)) return
    xiaomiRow.visibility = if (shows) View.VISIBLE else View.GONE
    Diag.log("launcher: ${if (shows) "showing" else "hiding"} the Xiaomi row")
  }

  /**
   * The other ways to show or hide the pad, each a real switch whose checked state is the real state
   * (owner, 2026-10-31): the Quick Settings tile and the notification.
   *
   * **Only the user can put a tile in the panel**, so the tile's switch is ONE control over two
   * mechanisms: on asks SystemUI to add the tile ([offerTile]), off disables the tile's component,
   * which is the only way an app can take it out. It used to be an on/off button that only enabled
   * or disabled the component, beside a separate Add button, and turning it back on never put the
   * tile back (phone, 2026-10-31), which read as "Add stopped working".
   */
  private val togglesRow: LinearLayout by lazy {
    LinearLayout(this).apply {
      orientation = LinearLayout.VERTICAL
      setPadding(0, PADDING, 0, 0)
      addView(
        TextView(this@MainActivity).apply {
          text = getString(R.string.toggles_body)
          textSize = 15f
        }
      )
      addView(tileSwitch)
      addView(notificationSwitch)
      addView(notificationHint)
    }
  }

  /**
   * Shown only while the user has given the service an accessibility shortcut ([ButtonShortcut]).
   * The service does not request the accessibility button (see accessibility_service_config.xml),
   * so such a shortcut turns the whole service off and on rather than the pad, and the user then
   * has to turn it back on in Settings. The row says so and opens the page to remove it.
   */
  private val buttonWarning: LinearLayout by lazy {
    LinearLayout(this).apply {
      orientation = LinearLayout.VERTICAL
      setPadding(0, PADDING, 0, 0)
      addView(
        TextView(this@MainActivity).apply {
          text = getString(R.string.button_warning)
          textSize = 15f
        }
      )
      addView(
        Button(this@MainActivity).apply {
          text = getString(R.string.button_warning_open)
          setOnClickListener {
            Toast.makeText(this@MainActivity, R.string.button_remove_shortcut, Toast.LENGTH_LONG).show()
            openShortcutSettings()
          }
        }
      )
    }
  }

  private fun buttonAssigned(): Boolean = ButtonShortcut.assignedHere(this)

  /**
   * The blocking explanation, shown on every resume while a shortcut is assigned. A warning line in
   * the middle of the screen did not reach a closed tester (2026-11-19), who met the trap as the first
   * thing: the pad came up, a tap on the side button turned the service off, and the pad never came
   * back. The dialog names the exact steps and opens the page that has the shortcut.
   */
  private fun showShortcutDialog() {
    if (shortcutDialog != null) return
    Diag.log("button: showing the remove-the-shortcut dialog")
    // The docked pad would cover the dialog's buttons, as with the disclosure dialog.
    AscAccessibilityService.stepAside("the shortcut dialog")
    shortcutDialog = AlertDialog.Builder(this)
      .setTitle(R.string.button_dialog_title)
      .setMessage(R.string.button_dialog_steps)
      .setPositiveButton(R.string.button_dialog_open) { _, _ ->
        Diag.log("button: the user opens Accessibility settings to remove the shortcut")
        Toast.makeText(this, R.string.button_remove_shortcut, Toast.LENGTH_LONG).show()
        openShortcutSettings()
      }
      .setNegativeButton(R.string.button_dialog_later, null)
      .setOnDismissListener {
        shortcutDialog = null
        AscAccessibilityService.comeBack()
      }
      .show()
  }

  private var shortcutDialog: AlertDialog? = null

  /**
   * Opens Accessibility settings with Selection Pad's row picked out, so the user can tap it and
   * set or remove its shortcut. The direct route, `ACCESSIBILITY_DETAILS_SETTINGS`, is guarded by a
   * permission only the system and the installer hold: on the rig it threw `SecurityException`. The
   * list keys each service's row by its flattened component, which is what the Settings app's
   * `:settings:fragment_args_key` extra highlights.
   */
  private fun openShortcutSettings() {
    val ours = ComponentName(this, AscAccessibilityService::class.java).flattenToString()
    startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).putExtra(FRAGMENT_ARG_KEY, ours))
  }

  /**
   * A platform switch row, label on the left. Each is driven by its click, never by its checked
   * state: the tap only asks, and [showToggles] then sets the switch to what is really so.
   */
  private fun toggle(label: Int) = Switch(this).apply {
    text = getString(label)
    textSize = 17f
    setPadding(0, PADDING / 2, 0, PADDING / 2)
  }

  private val tileSwitch by lazy {
    toggle(R.string.tile_switch).apply {
      setOnClickListener {
        if (PadTileService.inPanel(this@MainActivity, settings)) {
          // Disabling the component is the only way an app can take its tile out of the panel.
          settings.tileInPanel = false
          PadTileService.setEnabled(this@MainActivity, false)
          Toast.makeText(this@MainActivity, R.string.tile_removed, Toast.LENGTH_LONG).show()
          showToggles()
        } else {
          if (!PadTileService.isEnabled(this@MainActivity)) PadTileService.setEnabled(this@MainActivity, true)
          // Off until SystemUI answers that the tile is in.
          showToggles()
          offerTile()
        }
      }
    }
  }

  /**
   * The ongoing notification's switch ([PadNotification]), off by default (owner, 2026-10-30).
   *
   * **Turning it on is the only thing that asks for a permission.** Off to on asks for
   * `POST_NOTIFICATIONS` when the app does not hold it, and turns on only when it is granted. After
   * a second refusal Android stops showing the prompt and refuses at once, so from then on the
   * switch opens the app's notification settings instead of asking into silence.
   */
  private val notificationSwitch by lazy {
    toggle(R.string.notification_switch).apply {
      setOnClickListener {
        // The tap has flipped the switch already; it shows what is really so until the flow below settles it.
        showToggles()
        when {
          settings.notificationOn -> setNotification(false)
          notificationsAllowed() -> setNotification(true)
          // Below 13 there is nothing to ask: the user unblocks the app's notifications in Settings.
          !notificationPermissionAsked() -> {
            Diag.log("notification: blocked in Settings — opening the app's notification settings")
            openNotificationSettings()
          }
          settings.notificationDenied && !shouldShowRequestPermissionRationale(NOTIFICATIONS) -> {
            Diag.log("notification: the system no longer asks — opening the app's notification settings")
            openNotificationSettings()
          }
          else -> {
            Diag.log("notification: asking for the permission")
            requestPermissions(arrayOf(NOTIFICATIONS), REQUEST_NOTIFICATIONS)
          }
        }
      }
    }
  }

  private val notificationHint by lazy {
    TextView(this).apply {
      textSize = 15f
      setPadding(0, PADDING / 2, 0, 0)
    }
  }

  /**
   * The permission held and the app's notifications not blocked; on 13+ blocking them revokes it.
   * Below 13 there is no runtime permission, so only the block counts.
   */
  private fun notificationsAllowed(): Boolean =
    (!notificationPermissionAsked() || checkSelfPermission(NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED) &&
      getSystemService(android.app.NotificationManager::class.java).areNotificationsEnabled()

  /** Whether notifications need a runtime permission here, which they do from API 33. */
  private fun notificationPermissionAsked(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

  private fun setNotification(on: Boolean) {
    settings.notificationOn = on
    if (on) settings.notificationDenied = false
    Diag.log("notification: switch ${if (on) "on" else "off"}")
    PadNotification.refresh(this)
    showToggles()
  }

  private fun openNotificationSettings() {
    startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName))
  }

  override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
    super.onRequestPermissionsResult(requestCode, permissions, grantResults)
    if (requestCode != REQUEST_NOTIFICATIONS) return
    val granted = grantResults.firstOrNull() == android.content.pm.PackageManager.PERMISSION_GRANTED
    Diag.log("notification: permission ${if (granted) "granted" else "refused"}")
    if (granted) {
      setNotification(true)
    } else {
      settings.notificationDenied = true
      showToggles()
    }
  }

  private fun showNotificationSwitch() {
    val on = settings.notificationOn
    val allowed = notificationsAllowed()
    notificationSwitch.isChecked = on
    val hint = when {
      on && allowed -> null
      on -> R.string.notification_hint_blocked
      settings.notificationDenied && !allowed -> R.string.notification_hint_denied
      // Below API 33 there is no permission to ask for, so the hint must not promise a prompt.
      notificationPermissionAsked() -> R.string.notification_hint_off
      else -> R.string.notification_hint_off_no_prompt
    }
    notificationHint.visibility = if (hint == null) View.GONE else View.VISIBLE
    if (hint != null) notificationHint.text = getString(hint)
  }

  private fun showToggles() {
    showNotificationSwitch()
    tileSwitch.isChecked = PadTileService.inPanel(this, settings)
    val assigned = buttonAssigned()
    // While the service is off the switched-off row names the shortcut and says how to get back, so
    // the warning would only repeat it.
    val offRowSaysIt = switchedOffRow.visibility == View.VISIBLE
    buttonWarning.visibility = if (assigned && !offRowSaysIt) View.VISIBLE else View.GONE
    Diag.log("button: launcher reads the shortcut as ${if (assigned) "assigned — warning shown" else "not assigned"}")
  }

  /**
   * Asks SystemUI to offer the tile (`StatusBarManager.requestAddTileService`, API 33). SystemUI shows its own dialog; an already-added tile answers at once with no
   * dialog. The result is logged and, when the tile could not be offered, the toast says where to
   * add it by hand. SystemUI puts a new tile at the END of the panel, on its last page (phone,
   * 2026-10-31), where it is easy to miss, so that toast says so.
   */
  private fun offerTile() {
    // Below API 33 an app cannot ask SystemUI to add its tile, so the toast says how to add it by
    // hand. The tile itself records when it lands in the panel (PadTileService.onTileAdded).
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
      Diag.log("tile: no add request below API 33 — asking the user to add it by hand")
      Toast.makeText(this, R.string.tile_add_failed, Toast.LENGTH_LONG).show()
      return
    }
    val statusBar = getSystemService(android.app.StatusBarManager::class.java)
    // The pad's overlay draws above SystemUI's dialog and hid its buttons on the phone, so it steps
    // aside until the dialog is answered. An already-added tile answers at once and it comes back.
    AscAccessibilityService.stepAside("the add-tile dialog")
    statusBar.requestAddTileService(
      PadTileService.component(this),
      getString(R.string.app_name),
      android.graphics.drawable.Icon.createWithResource(this, R.drawable.ic_tile),
      mainExecutor,
    ) { result ->
      AscAccessibilityService.comeBack()
      Diag.log("tile: add request answered $result")
      val message = when (result) {
        android.app.StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> R.string.tile_added_at_end
        android.app.StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> R.string.tile_added
        android.app.StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED -> null
        else -> R.string.tile_add_failed
      }
      if (result == android.app.StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED ||
        result == android.app.StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED
      ) {
        settings.tileInPanel = true
      }
      if (message != null) Toast.makeText(this, message, Toast.LENGTH_LONG).show()
      showToggles()
    }
  }

  private val settings by lazy { PadSettings(getSharedPreferences(PadSettings.FILE, MODE_PRIVATE)) }

  /**
   * Says that the service was switched off, shown only when it has run before and is off now.
   *
   * **A ROM can turn the service off without telling the user.** Measured on a OnePlus 15
   * (OxygenOS 16) on 2026-10-17: the pad's menu mask covered the whole screen for two seconds, and
   * the ROM's "Block suspicious app activities" removed the service from the enabled list
   * (`AccessibilityManagerServiceExtImpl: removeEnableService`). The pad simply vanished. The mask can
   * no longer do that, but a protection that judges "abnormal device control" may judge something
   * else next, so the screen says what happened and where the allowlist is. It cannot tell that ROM
   * from the user turning the service off, hence the second button.
   */
  private val switchedOffRow: LinearLayout by lazy {
    LinearLayout(this).apply {
      orientation = LinearLayout.VERTICAL
      setPadding(0, PADDING, 0, 0)
      addView(switchedOffText)
      addView(
        Button(this@MainActivity).apply {
          text = getString(R.string.switched_off_settings)
          setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        }
      )
      addView(
        Button(this@MainActivity).apply {
          text = getString(R.string.switched_off_by_me)
          setOnClickListener {
            settings.serviceConnectedOnce = false
            showOffRows()
          }
        }
      )
    }
  }

  /**
   * Says that the service is switched on but Android is not running it, and what gets it running
   * again ([ServiceStatus]). Shown only in that state.
   *
   * **Measured on the OnePlus 15 on 2026-10-31**: enabled in Accessibility settings, alive as a
   * process, and not bound, so nothing in the app worked and the tile opened this screen. A just-enabled
   * service also has no instance for a moment, so the row waits [NOT_RUNNING_GRACE_MS] before it believes
   * the state.
   */
  private val notRunningRow: LinearLayout by lazy {
    LinearLayout(this).apply {
      orientation = LinearLayout.VERTICAL
      setPadding(0, PADDING, 0, 0)
      visibility = View.GONE
      addView(
        TextView(this@MainActivity).apply {
          text = getString(R.string.not_running_body)
          textSize = 15f
        }
      )
      addView(
        Button(this@MainActivity).apply {
          text = getString(R.string.switched_off_settings)
          setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        }
      )
    }
  }

  /**
   * The switched-off row when the service ran before and is off now, and the plain off row when it
   * never ran: one or the other, never both.
   */
  private fun showOffRows() {
    val off = !serviceEnabled()
    // A process killed before the switch went off records no unbind, so the launcher notes it as well.
    if (off) settings.offSinceConnect = true
    val switchedOff = off && settings.serviceConnectedOnce
    switchedOffRow.visibility = if (switchedOff) View.VISIBLE else View.GONE
    offRow.visibility = if (off && !switchedOff) View.VISIBLE else View.GONE
    if (switchedOff) {
      val shortcut = ButtonShortcut.blamedForOff(settings.shortcutAtUnbind, buttonAssigned())
      switchedOffText.text = if (shortcut) {
        getString(R.string.switched_off_shortcut_body)
      } else {
        getString(R.string.switched_off_body) + if (isOplus()) "\n\n" + getString(R.string.switched_off_oplus) else ""
      }
    }
  }

  /** The switched-off row's text, which names the shortcut when it is the likely cause. */
  private val switchedOffText by lazy { TextView(this).apply { textSize = 15f } }

  private fun showNotRunningRow() {
    val notRunning = ServiceStatus.state(this) == ServiceStatus.State.NOT_RUNNING
    if (notRunningRow.visibility != (if (notRunning) View.VISIBLE else View.GONE)) {
      notRunningRow.visibility = if (notRunning) View.VISIBLE else View.GONE
      val line = "launcher: ${if (notRunning) "showing" else "hiding"} the not-running row"
      if (notRunning) Diag.record(this, line) else Diag.log(line)
    }
    showXiaomiRow()
  }

  /** OnePlus, OPPO and realme share ColorOS's security centre, which is where the allowlist lives. */
  private fun isOplus(): Boolean =
    Build.MANUFACTURER.lowercase() in setOf("oneplus", "oppo", "realme")

  /** Whether the service is in the system's enabled list, which is what a ROM edits when it revokes it. */
  private fun serviceEnabled(): Boolean = ServiceStatus.enabled(this)

  /**
   * The docked pad covers an edge of every screen, this one included, so the first or last lines
   * need room to scroll past it, on top of the bar the pad itself sits beside. Which edge follows
   * the pad ([PadPlacement.clearanceDp]).
   */
  private fun contentEdges(): Edges {
    // With no pad on screen (the consent step, as a rule) there is nothing to clear, so the
    // disclosure can fit without scrolling.
    val (top, bottom) = if (AscAccessibilityService.padShowing() == true) {
      PadPlacement.clearanceDp(settings.mode, settings.dockEdge, settings.minimised, PAD_CLEARANCE_DP)
    } else {
      0 to 0
    }
    val density = resources.displayMetrics.density
    return Edges(PADDING, PADDING * 2 + (top * density).toInt(), PADDING, (bottom * density).toInt())
  }

  /** Pads the screen clear of the pad as it is now. True when the padding changed. */
  private fun applyContentEdges(): Boolean {
    val edges = contentEdges()
    if (root.paddingLeft == edges.left && root.paddingTop == edges.top &&
      root.paddingRight == edges.right && root.paddingBottom == edges.bottom
    ) {
      return false
    }
    root.setPadding(edges.left, edges.top, edges.right, edges.bottom)
    Diag.log("launcher: content padded ${edges.top} px at the top, ${edges.bottom} px at the bottom")
    return true
  }

  /** The share sheet took the pad aside; this screen coming back is the sheet going away. */
  private var sharing = false

  override fun onResume() {
    super.onResume()
    ExitLog.record(this)
    if (sharing) {
      sharing = false
      AscAccessibilityService.comeBack()
    }
    // The pad may have moved edge since this screen was built.
    applyContentEdges()
    // Re-read on every return, so the row goes away once the user has granted the exemption.
    val exempt = getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)
    batteryRow.visibility = if (exempt) View.GONE else View.VISIBLE
    showScreen()
    showOffRows()
    showGuide()
    if (ServiceStatus.state(this) == ServiceStatus.State.NOT_RUNNING) {
      showXiaomiRow()
      column.postDelayed({ showNotRunningRow() }, NOT_RUNNING_GRACE_MS)
    } else {
      showNotRunningRow()
    }
    showToggles()
    // Every resume, not once: the user may have come back from Settings with the shortcut still on.
    if (screen == Disclosure.Screen.MAIN && buttonAssigned()) showShortcutDialog()
    // Notifications may have been allowed or blocked in Settings since the screen was last shown.
    PadNotification.refresh(this)
    /*
     * The tile is offered by itself once, and only after the service has run: a tile for a service
     * that is still off would only open this screen again, and the dialog would cover the
     * disclosure, which has to be read first.
     */
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
      settings.serviceConnectedOnce && !settings.tileOffered && PadTileService.isEnabled(this) && !settings.tileInPanel
    ) {
      settings.tileOffered = true
      offerTile()
    }
    column.post { logFit() }
    AscAccessibilityService.onToggled = {
      /*
       * The pad can come, go, change edge or shrink while this screen is in front (Show the pad,
       * the tile, the notification, the pad's own buttons), and the clearance follows it. Without
       * this the last buttons stayed under a pad shown from here until the next resume.
       */
      if (applyContentEdges()) column.post { logFit() }
      showScreen()
      showOffRows()
      showNotRunningRow()
      showToggles()
    }
  }

  override fun onPause() {
    AscAccessibilityService.onToggled = null
    super.onPause()
  }

  private companion object {
    const val PADDING = 48

    /** The policy's page in the public repository, the same URL the Play Console form holds. */
    const val PRIVACY_POLICY_URL =
      "https://github.com/mnaoumov/selection-pad-android/blob/main/play/privacy-policy.md"

    /** More than the docked pad's height: 152 dp on the rig, three rows of buttons and the padding. */
    const val PAD_CLEARANCE_DP = 240

    /** How long a service found enabled with no instance is given to connect before the row says so. */
    const val NOT_RUNNING_GRACE_MS = 1500L

    /** The Settings app's extra naming the preference to highlight; not in the public SDK. */
    const val FRAGMENT_ARG_KEY = ":settings:fragment_args_key"

    // The string, not android.Manifest's constant (API 33): it is only checked or asked from 33.
    const val NOTIFICATIONS = "android.permission.POST_NOTIFICATIONS"
    const val REQUEST_NOTIFICATIONS = 1
  }
}
