# The accessibility shortcut, and turning the service on or off

**The system's accessibility button does NOT toggle the pad, and the service must never request it.** With
`flagRequestAccessibilityButton` in `accessibility_service_config.xml` (2026-10-30 to 2026-11-07), the owner
found on the OnePlus 15 (2026-11-04) that the floating button was forced on, and that closing it left the pad
unusable: neither the tile nor the notification brought it back. The framework source on this machine says
why (`%LOCALAPPDATA%\Android\Sdk\sources\android-36.1\com\android\internal\accessibility\util\`).
`AccessibilityUtils.getAccessibilityServiceFragmentType` gives a service that targets API 30+ and requests the
button the `INVISIBLE_TOGGLE` type, which `ShortcutUtils.updateInvisibleToggleAccessibilityServiceEnableState`
calls an "Always-On" service: it is turned on when any shortcut names it and OFF when none does. So removing
the floating button (or the Settings shortcut) switched the whole service off, and Settings had no switch to
turn it back on. The same type is why Settings showed only Shortcut and App info for it, which was read as
ECM until 2026-11-11 ([*Run the app*](./phone-install.md)). A
`settings put` of the targets bypasses that path, which is why the 2026-11-02 phone pass, which restored the
targets that way, saw both services stay enabled. The flag cannot be set at runtime either: for API 30+
`setServiceInfo` keeps its static value (`REQUEST_ACCESSIBILITY_BUTTON_CHANGE`; a runtime switch logged
`requested=true` on the rig while `dumpsys accessibility` read `requestA11yBtn=false`). So the button cannot
toggle the pad without that coupling, and the flag is gone. `ServiceConfigTest` fails if it comes back. The
tile and the notification are the ways to show or hide the pad from outside the app.

Without the flag, a shortcut the user assigns still turns the whole service off and on, and a service turned off
that way has to be turned back on in Settings. So the launcher's `Accessibility button` switch is gone. In its place, a warning shows only while
`ButtonShortcut.assigned` finds the service in one of the three target keys, with a button that opens
Accessibility settings with this service's row highlighted (`:settings:fragment_args_key` set to the flattened
component; the direct `ACCESSIBILITY_DETAILS_SETTINGS` threw `SecurityException` on the rig). The launcher
logs `button: launcher reads the shortcut as assigned — warning shown|not assigned`.

**The phone confirms it (2026-11-09, OnePlus 15, the debug build of `af8735e`).** `.\gradlew phone` installed
it and rebound the service, and `dumpsys accessibility` read `requestA11yBtn=false`. The 2026-11-04 shortcut
had already been removed by then (`accessibility_button_targets` was empty), so it was put back with
`settings put secure accessibility_button_targets dev.mnaoumov.selectionpad/dev.mnaoumov.selectionpad.AscAccessibilityService`
to stand in for a phone that kept it across the update:

| state | result |
|---|---|
| no shortcut, after the install | the launcher logged `not assigned` and showed no warning, no floating button on screen, the service enabled and bound |
| the tile and the notification, no shortcut | the tile went `showed the pad`, then `closed the pad`; a tap on the notification body went `showed the pad` (`Pad shown`), then `closed the pad` (`Pad hidden`), with the app not brought forward |
| the shortcut put back | the floating button showed at the screen's left edge, and the launcher logged `assigned — warning shown` with the warning and its button above the battery row |
| a click on that floating button | the service unbound and was destroyed, and OxygenOS took it out of `enabled_accessibility_services` (`removeEnableService`). Only Bitwarden was left, and the notification was cancelled. That is the `INVISIBLE_TOGGLE` coupling above, so a shortcut left in place is a trap |
| the shortcut removed, then `pad.ps1 on` | the service bound again, no floating button, the launcher logged `not assigned` and hid the warning, and the tile showed and closed the pad |
| a second `.\gradlew phone` with no shortcut | `requestA11yBtn=false`, no floating button on the home screen, the service still enabled |

The warning's own button, which opens Settings → Accessibility → Selection Pad, was not driven on the phone,
because the shortcut was removed through `settings` instead.

**A closed tester met the trap first, so the app now explains it in a dialog and says why the pad went
(2026-11-27).** The report (2026-11-19, build `3 (0.3)`, which does not request the button) read "only the side
button appears and stays; the panel appears for a while, then disappears and does not open any more". That is
a shortcut the tester gave the service, and a tap on it. The rig reproduces it on stock Android: with
`accessibility_button_targets` set to the service, one tap on the floating button left
`enabled_accessibility_services` at `null`, the pad gone and the button on screen. The warning line sat in the
middle of the launcher screen, below the toggles, so three things changed:

1. **A dialog on every resume while a shortcut is assigned** (`showShortcutDialog`), with numbered steps:
   open Accessibility settings, tap Selection Pad, turn off "Selection Pad shortcut" with the service's own
   switch on, and drag a leftover floating button to the bottom to remove it. `Open Accessibility settings`
   opens the list with the row highlighted. The pad steps aside while it is up (`aside: ... the shortcut
   dialog`). The warning row moved to the top of the screen, under the title.
2. **The unbind records whether a shortcut was assigned** (`PadSettings.shortcutAtUnbind`, and the lifecycle
   line reads `service: unbound (the connected instance, shortcut assigned)`). While the service is off, the
   switched-off row, now also at the top, names the shortcut as the likely cause, with the steps to get the pad
   back (`ButtonShortcut.blamedForOff`). The warning row hides then, because the row says it.
3. **The next connect says what happened**, once (`ButtonShortcut.reconnect`): `The accessibility shortcut
   turned this off — tap here to remove it` while the shortcut is still there, and `Back on. Show or hide the
   pad with the tile or the notification` once it is gone. A tap on the first opens the launcher screen.

The consent step's toast now also says to leave the shortcut off. Measured 2026-11-27 on the rig (the debug
target's launcher, Chrome not involved):

| step | result |
|---|---|
| shortcut set, the launcher opened | `button: showing the remove-the-shortcut dialog`, `aside: hiding the pad for the shortcut dialog`; the dialog's text and both buttons clear; `Later` logged `aside: done with the shortcut dialog` |
| a tap on the floating button | `service: unbound (the connected instance, shortcut assigned)`, the enabled list `null` |
| the launcher opened again | the dialog again; behind it the switched-off row with the shortcut text at the top, and no warning row |
| the service put back, shortcut still set | `telling the user (STILL_ASSIGNED)`, the status line showing it; a tap on it logged `pad: opening the app` and `MainActivity` came to the front |
| another tap on the button, the shortcut cleared, the service put back | `telling the user (REMOVED)` |
| control: an install and a rebind with no shortcut | no notice |

**The phone confirms it (2026-12-12, OnePlus 15, the Play build 0.4, `versionCode` 4).** With
`accessibility_button_targets` set to the service and the pad docked and showing, the launcher showed the dialog with
the pad stepped aside, its text and both buttons clear; the floating button sat at the right edge beside it.
"Open Accessibility settings" opened OxygenOS's Accessibility page on its General tab, and **no row was highlighted**:
Selection Pad is one level down, under "Downloaded apps", and its page reads `Selection Pad` (the service switch),
then `Shortcut` with the subtitle `Accessibility button`, then `App info`. OxygenOS calls the row just "Shortcut", so
the dialog's step 3 and the switched-off row's step 2 now say `“Selection Pad shortcut” (on some phones just
“Shortcut”)`. Then, from the home screen:

| step | result |
|---|---|
| a tap on the floating button | `service: unbound (the connected instance, shortcut assigned)`, the service out of the enabled list; the launcher showed the dialog again, and behind it the switched-off row naming the shortcut at the top |
| another tap on it (the service back on, the shortcut still set) | `telling the user (STILL_ASSIGNED)`; the pad came up with `The accessibility shortcut turned this off — tap here to remove it` |
| a third tap, the shortcut deleted, the service put back in the list | `telling the user (REMOVED)`; the floating button gone, and the pad read `Back on. Show or hide the pad with the tile or the notification` |

Each notice was logged once. The phone's logcat was flow-controlled, so the evidence is `lifecycle.log` (read with
`dumpsys activity service`) and the screenshots.

**Turning the service on shows the pad, even one closed with `✕` (2026-12-03).** A closed tester's recording (HyperOS
tablet, build 0.3, 2026-11-28) shows the floating accessibility button used as the launcher: a tap turned the service on
and the pad came up, with the button still on screen. After a `✕` (`padVisible=false`) that stops working: the next
tap turns the service off, the one after it turns it on with a hidden pad, and nothing is seen either way. So an
unbind that finds the service out of the enabled list, or a launcher resume that does, sets
`PadSettings.offSinceConnect`, and the next connect then shows the pad (`ServiceStatus.showOnConnect`). A restart by the
system leaves the list alone, so there a closed pad stays closed. **`rig.ps1 rebind` and `pad.ps1 off`/`on` edit the list,
so they bring a closed pad back too.** The older notes that a rebind kept it hidden are from before this. `✕` also shows a
note with the way back (the launcher's **Show the pad**) when neither the tile nor the notification is on, or a shortcut is
assigned. A selection made before the service connects is not known to it, so the first press then asks to select again, as
in that recording.

**That note is an overlay of the service's own (`OverlayNote`), not a `Toast`, because the system drops the service's
toasts.** On Android 13+ the app holds `POST_NOTIFICATIONS` only once the user turns its notification switch on, and
`NotificationManagerService` drops a toast from an app whose notifications are off unless that app is in front. It logs
`Suppressing toast from package dev.mnaoumov.selectionpad by user request`, and the service is never in front. So the toast
was never shown to exactly the users it was for (rig, 2026-12-06: `POST_NOTIFICATIONS: granted=false`, three `✕` presses,
three suppressions, nothing on screen). The note is a rounded box in the pad's blue just above the navigation bar, untouchable
and gone after 5 s, and it logs `note: showing "..."`. The launcher's own toasts are shown, because it is in front.

Measured 2026-12-06 on the rig (the debug target, pad settings reset first):

| step | result |
|---|---|
| shortcut set, `✕` | the old build: no toast, `Suppressing toast`; the new build: the note `Pad closed. To show it again, open the Selection Pad app and tap “Show the pad”.` above the dock, gone 6 s later |
| a tap on the floating button, then another | `enabled_accessibility_services` read `null`, then the service; `service connected (pad was hidden, showing it because the service was turned on, ...)`, the pad on screen with `The accessibility shortcut turned this off — tap here to remove it` |
| `✕`, then `run-as ... kill -9` | `service connected (pad was hidden, DOCKED, ...)`, no pad window |
| shortcut removed, the tile in the panel, `✕` | no note |
| the how-to with the pad docked, 360 dp | its text, the last sentence included, ends at y 1080 against the pad's top at 1152; **Got it** is 1096..1168, so its bottom 16 px sit under the pad, and a tap on its visible part put the how-to away |

One thing the rig showed on the way: `am force-stop dev.mnaoumov.selectionpad` takes the service out of
`enabled_accessibility_services` on stock Android, so the next run needs `rig.ps1 rebind`.
