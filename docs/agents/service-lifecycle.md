# Lock, kills, restarts, the lifecycle log, and phone makers

**The pad hides while the phone is locked, and comes back at unlock only if the user had it showing
(owner, 2026-10-30).** An accessibility overlay draws over the keyguard, and on the OnePlus 15 the pad
sat on the lock screen. That is the kind of thing Play review flags. The service registers for
`SCREEN_OFF`, `SCREEN_ON` and `USER_PRESENT` (`lockReceiver`), and `LockGate` decides. The device
counts as locked from screen-off, and while the screen is on with the keyguard up
(`KeyguardManager.isKeyguardLocked`). It stays locked until `USER_PRESENT`, the swipe that dismisses
the keyguard, so a keyguard that face unlock has already passed, with the padlock drawn open, still
hides the pad. A screen that comes on with no keyguard counts as unlocked at `SCREEN_ON`. A lock never
writes `padVisible`, so a pad the user closed stays closed. A show asked for while locked, from the
tile, records the wish and waits for the unlock. The tile and the notification show and toggle
that wish, not the window, so a lock does not flip the tile off. A connect while locked (a ROM restart)
reads the state once (`deviceLocked`) and shows nothing. **The receiver is `RECEIVER_EXPORTED`, because
SystemUI sends `USER_PRESENT` under its own uid.** A `RECEIVER_NOT_EXPORTED` receiver hears only its
own app and the system, and on the rig the unlock never arrived:
`dumpsys activity broadcasts history` showed the broadcast with `caller=com.android.systemui`. All
three actions are protected broadcasts, so no other app can send them, and the manifest still asks
for no permission. Measured 2026-10-30 on the rig with the swipe keyguard on
(`locksettings set-disabled false`, whose open padlock is the phone's face-unlocked shape; the rig is
kept at `true`, so set it back):

| case | result |
|---|---|
| pad shown: lock, wake, swipe | `hiding the pad while the device is locked` at `SCREEN_OFF`; on the keyguard 0 overlay windows (the screenshot shows the lock screen bare); `USER_PRESENT -> locked=false`, `showing the pad`, 1 overlay |
| `✕`, then lock, wake, swipe | 0 overlays throughout, no `showing the pad` |
| pad shown, the process killed while locked | `service connected (pad was visible, DOCKED, locked=true)`, 0 overlays on the keyguard; shown at `USER_PRESENT` |
| the tile tapped on the keyguard, either way | `tile: showed the pad` and `tile: closed the pad`, 0 overlays either way |
| keyguard disabled: lock, wake | `SCREEN_ON -> locked=false`, shown at once |

`cmd statusbar click-tile` reaches the tile only while the panel shows the tile's page, and the rig's
tile is on page 2. Otherwise the click is queued and lands at the next expand.

**The ROM restarts the service behind the user's back, so the pad's settings are stored, not held
in memory.** On the OnePlus 15 (2026-10-16) the pad kept reappearing with nobody asking for it.
Logcat showed six kill-and-restart cycles in 21 minutes. Each was `Athena: OplusClearSystemService: K
[...dev.mnaoumov.asc..., reason: 72 o-kill(72) ... with powersavemode]`, then `Process
dev.mnaoumov.asc has died`, then the accessibility manager restarting the service 1-80 s later. The
app was not on the deviceidle allowlist. `onServiceConnected` used to show the pad every time, so a
closed pad came back. `PadSettings` now keeps whether the pad is visible, docked or floating, a
floating pad's position and the menu mask, in the private preferences file `pad`. The connect logs
`service connected (pad was visible|hidden, DOCKED|FLOATING)`, so a restart shows in the log. A kill
still drops the selection state, the boundary set and any run in progress.

Measured 2026-10-16 on the rig, where `adb shell run-as dev.mnaoumov.selectionpad kill -9 <pid>` stands in for
the ROM's kill. The service was restarted within seconds each time:

| state before the kill | after the restart |
| --- | --- |
| `✕` pressed | `pad was hidden, DOCKED`, no pad window, no button rectangles logged |
| **Show the pad** pressed | `pad was visible, DOCKED`, the pad back |
| `▤ menu` and `▣ float` pressed, the strip dragged | `pad was visible, FLOATING`, the pad where it was dragged, `menu off` |

**So the rig's pad state now outlives `install` and `rebind`.** A measurement that expects the docked
pad has to start from it. To reset, delete the file AND kill the process, because a live process
keeps its preferences in memory: a `rebind` after a bare `rm` came back `FLOATING`.

```powershell
adb -s emulator-5570 shell run-as dev.mnaoumov.selectionpad rm shared_prefs/pad.xml
adb -s emulator-5570 shell run-as dev.mnaoumov.selectionpad kill -9 (adb -s emulator-5570 shell pidof dev.mnaoumov.selectionpad)
```

**The phone confirms all three rows (2026-10-17, OnePlus 15, the debug build of `d116b53`).** Each
kill was `run-as ... kill -9`, and the service came back about 1.2 s later in a new pid. `✕` wrote
`padVisible=false`, and the restart logged `pad was hidden, DOCKED` and no button rectangles. **Show
the pad** gave `pad was visible, DOCKED`. `▣ float`, a drag (`floatingX=240`, `floatingY=929`) and
`▤ menu` gave `pad was visible, FLOATING`, with the buttons at the dragged position and the toggle
reading `menu off`.

**`adb shell am kill dev.mnaoumov.selectionpad` does not kill it, so it cannot stand in for the ROM's kill.**
OplusAthena logs `kill background ... called by android.uid.shell` and the pid stays the same,
because a bound accessibility service is not a background process. Use `run-as ... kill -9`.

**The phone keeps the kill history across reboots, in `dumpsys activity exit-info dev.mnaoumov.selectionpad`.**
The ROM's kills are listed there as `reason=13 (OTHER KILLS BY SYSTEM)` with `description=o-kill(72)`
(the power-save kill) or `o-kill(322)`. A `run-as kill -9` is listed as `reason=2 (SIGNALED)`.
logcat's 256 KiB ring holds minutes, so read the exit history, not logcat, to see whether kills
happened while nobody was watching. Before the exemption it listed six `o-kill(72)` between
17:31 and 17:51 on 2026-10-16, and `o-kill(322)` at 23:30 on 2026-10-15 and at 00:21 on 2026-10-17.

**The service keeps its lifecycle in a ring file, `files/lifecycle.log`, which outlives logcat and the
process alike.** On a debug build, read it with `adb shell run-as dev.mnaoumov.selectionpad cat files/lifecycle.log`.
On any build, use one of the two readers under *`lifecycle.log` from a release build* below. Each line
has a time and the pid. `Diag.record` writes the service's create, connect, unbind and destroy, the
toggles finding the service not running, and, at each connect, every process exit since the last one,
with the system's own reason (`exit: pid 4429 at ..., reason=16 status=0 (stop dev.mnaoumov.selectionpad due
to installPackageLI)`). It keeps the last 300 lines, and it never holds page text.

**Enabled is not running, and the toggles now say so.** On the OnePlus 15 (2026-10-31) the service was in
`enabled_accessibility_services` and under `dumpsys accessibility`'s Enabled services, but not under Bound
services, with the process alive and nothing crashed. The tile, the notification and **Show the pad** all
found no service and silently opened the app. What unbound it there is not known, because logcat had
already rotated, and that is what the ring file is for. `ServiceStatus` tells three states apart: running,
enabled but not running, and off. Enabled but not running:

- the tile's subtitle reads `Not running — tap for help`, and a tap opens the launcher screen;
- the notification stays posted as `Not running — turn it off and on in Accessibility settings`, and its
  button, `What to do`, opens the launcher screen (a notification's broadcast cannot start an activity);
- the launcher screen shows a row that says what is wrong and what fixes it: turning the service off and on
  in Accessibility settings, or restarting the phone, which binds every enabled service. That row and the
  switches follow the service live while the screen is in front (`AscAccessibilityService.onToggled`).


**The app cannot get its service bound again by itself.** Measured on the rig on 2026-11-01:
`setComponentEnabledSetting` off and straight back on, on a no-op receiver and on the accessibility
service itself, left an unbound service unbound and an inert bound instance untouched, even 13 s later.
The shell cannot flip a component (`Shell cannot change component state`), so that was measured from the
app. Leaving the service's component disabled would make Android drop the service from the enabled list,
which the user would then have to turn back on in Settings, so nothing tries.

**A UiAutomation connection suspends every accessibility service while it lasts, and that is how the rig
reproduces the phone's state.** `uiautomator dump` connects and disconnects, so each dump unbinds the
service and binds a new instance about 1 s later (the ring file shows `unbound`, `destroyed`, `created`,
`connected`). That is one more reason a dump breaks a measurement. `adb shell uiautomator events` keeps the
connection open. While it runs, the service is enabled, not bound, and its process is alive, which is the
phone's shape exactly, and `pkill -f uiautomator` binds it again. Measured 2026-11-01 on the rig: with it
running, the launcher logged `showing the not-running row`, the tile tap logged `the service is enabled but not
running` and opened `MainActivity`, and the notification read the not-running text with its one action,
`What to do`, a `startActivity` PendingIntent. After the `pkill`, the row hid itself and the notification went
back to `Pad shown`. With `pad.ps1 off` the notification was cancelled, not posted as not running. Whether
something on the phone held a UiAutomation connection on 2026-10-31 is not known. Bitwarden was bound while
this service was not, which a suspension of every service does not explain on its own.

**`adb shell run-as dev.mnaoumov.selectionpad touch files/force-not-running`, then `rig.ps1 rebind`, leaves the
next connection inert** on a debuggable build: the instance is bound, but it publishes nothing, so the app
sees the service as not running (it records `debug: leaving this connection inert`). The marker is deleted on
use. The rig's `rebind` can connect twice, which uses the marker up on the first connect, so check the ring
file. Prefer `uiautomator events`, which is the real state.

**The phone confirms the suspension, the notification and the tile's tap (2026-11-11, OnePlus 15, the Play
internal-test build).** Before the run the service was bound. With `adb shell uiautomator events` running,
`dumpsys accessibility` read `Bound services:{}` with both services still enabled, so Bitwarden was suspended
too, and the process (pid 7090) stayed alive. That is not the 2026-10-31 shape, where Bitwarden stayed bound,
so a UiAutomation connection does not explain that day either. The notification turned to `Not running — turn
it off and on in Accessibility settings` with one action, `What to do`, a `startActivity` PendingIntent. A tap
on the tile logged `tile: the service is enabled but not running — opening the launcher screen`. OxygenOS's
round tiles draw a label and no subtitle, so `Not running — tap for help` is not shown on this phone. The tile
was drawn active, because it shows the pad wish. The phone was locked, so the launch waited behind the keyguard,
and the launcher row was not seen. After `pkill -f uiautomator` both services were bound again within 4 s, and
the notification read `Pad shown`.

**The launcher row shows on the phone too (2026-11-11, OnePlus 15, the debug build of `b92fa96`, unlocked).**
With the launcher screen in front, `uiautomator events` started at 16:39:41. The service logged `unbound` and
`launcher: showing the not-running row` (16:39:44.995). The screenshot showed the row between **Show the pad** and
the switches, `Selection Pad is switched on in Accessibility settings, but Android is not running it, …`, with its
`Open Accessibility settings` button. `pkill -f uiautomator` bound the service again, and the row hid itself live
(`hiding the not-running row`, 16:39:56). Start the `uiautomator events` from a process that outlives the command
(`Start-Process`): run from a PowerShell `Start-Job`, it ended about 10 s in, and the service bound again before
the screenshot.

**A switch to another Android user unbinds the service, and that explains every unbind on 2026-11-11.** The debug
build's `lifecycle.log` read on the phone the same day showed five unbinds of the connected instance, all in one
pid (10625, so the process was never killed). The `Review` user, made for the review video, was created at 14:04.
`dumpsys user` dates its start to 14:50:43, which is the second unbind's time to the second. It dates its last
entry to the foreground to 15:12:50, against an unbind at 15:12:51.365. The events buffer has `uc_switch_user: 0`
at 16:21:34.700, and the service was created and connected again at 16:21:37. So for 69 minutes the service was
enabled and unbound with its process alive, which is the 2026-10-31 shape. Here, though, user 0 was in the
background, so nothing of its UI was on screen to miss the pad. The 14:46:57 unbind fits an earlier switch to
`Review`, because `dumpsys user` keeps only the last one. The 16:38 and 16:39 unbinds are the `uiautomator events`
measurement above. The `Review` user did not exist on 2026-10-31, so it is not that day's cause. Those log lines
rotated out long ago, and that day's cause stays unknown. The ring file is in place, so the next time the tile
opens the app in the owner's own user, read `run-as dev.mnaoumov.selectionpad cat files/lifecycle.log` on a debug
build (or `dumpsys activity service`/**Share diagnostic log** on a release one), and compare the unbind's time
with `dumpsys user` and `logcat -b events | Select-String uc_switch_user`.

**`lifecycle.log` from a release build: `run-as` is refused there, so the app gives the ring out two other
ways (2026-11-11).** On the Play build `run-as` answers `package not debuggable`, and the phone cannot take a
debug build over the Play one ([*The Play build cannot be overwritten by a debug install*](./phone-install.md)). Neither way adds a
permission or an exported component, and the ring holds no page text.

- **Over adb, while the service is bound:** `adb shell dumpsys activity service
  dev.mnaoumov.selectionpad/.AscAccessibilityService` prints `lifecycle.log: <n> line(s)`, then the lines
  (`AscAccessibilityService.dump`). The system lets only a caller holding `DUMP` reach `dump()`, which the
  shell does and an ordinary app cannot. While the service is not bound, `dumpsys` finds no such service,
  so use the second way.
- **From the phone, bound or not:** **Share diagnostic log**, the last button on the launcher screen,
  opens the share sheet with the ring as plain text, headed by the version and SDK (`Diag.shareText`).
  The docked pad draws over the sheet's targets, so it steps aside for the sheet, the same way it does
  for the add-tile dialog, and comes back when the launcher screen is in front again. If a target app is
  picked, the pad comes back when the user returns to the launcher, or after the 10 min net.

Measured 2026-11-11 on the rig, with the debug build (the code path is the same in a release build). `dumpsys`
printed `lifecycle.log: 228 line(s)` and the ring through the latest `service connected`. A tap on the button
logged `diag: sharing 239 lifecycle line(s)` and `aside: hiding the pad for the share sheet`. The sheet showed
`Selection Pad 0.1, Android SDK 37`, then the lines, with Quick Share, Chrome and Drive targets clear of the pad.
Back logged `aside: done with the share sheet` and `lock: showing the pad`, and the pad was docked again. A tap
on the button while a `uiautomator dump` had the service unbound opened the sheet too. The phone has not run
it yet, and it needs a Play build that carries the change.

**The launcher screen asks for the battery-optimization exemption while the app lacks it.** The
row checks `PowerManager.isIgnoringBatteryOptimizations` on every resume. It opens
`ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS`, which needs no permission, and dontkillmyapp.com's
page for `Build.MANUFACTURER`, because OnePlus has its own "Allow background activity" switch that
the platform exemption does not cover. The direct `ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`
prompt was rejected. It needs the `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` permission, a second
permission the app otherwise does without, and Play allows that permission only for apps whose core function
fails without it. On the rig, both buttons opened their targets, and the row went away while
`dumpsys deviceidle whitelist +dev.mnaoumov.selectionpad` was in effect. The screen's bottom padding is 240 dp,
so the last buttons scroll up clear of the docked pad, which covered them before. With the pad docked at the top, the 240 dp go at the top instead.

The phone confirms it (2026-10-17, OnePlus 15). The row showed while the app was not exempt. **Open
battery optimization settings** opened `com.android.settings/.spa.SpaActivity`, which is "App battery
usage", the list of all apps. The dontkillmyapp.com button sent a `VIEW` of
`https://dontkillmyapp.com/...` to Chrome. After `cmd deviceidle whitelist +dev.mnaoumov.selectionpad` and
`appops set dev.mnaoumov.selectionpad RUN_ANY_IN_BACKGROUND allow`, the row was gone. The phone was left
exempt, so that it could show whether the ROM's kills stop.

**The exemption stops the ROM's kills, the nightly one included, at least for a day.** The exemption
was set at 16:18 on 2026-10-17, and the exit history was read 26 h later, at 18:37 on 2026-10-18. It
listed no `reason=13 (OTHER KILLS BY SYSTEM)` exit since the exemption, so no `o-kill(72)` and no
`o-kill(322)`. The only exits after it were two `reason=16 (PACKAGE UPDATED)`, at 19:16 and 19:18 on
2026-10-17, which were debug installs. The kills from before the exemption were still listed:
`o-kill(72)` at 17:31, 17:40, 17:42, 17:45, 17:48 and 17:51 on 2026-10-16, and `o-kill(322)` at 03:13
and 23:30 on 2026-10-15 and at 00:21 on 2026-10-17. `dumpsys deviceidle whitelist` still listed
`user,dev.mnaoumov.asc,10600`. So the battery row asks for what the service needs on OxygenOS.

**HyperOS (Xiaomi, Redmi, POCO) kills the process and does not start the service again (2026-12-03).** Closed testers'
Settings said "This service is malfunctioning" with the switch still on. That is Android's own crashed state, read in
AOSP: `AccessibilityUserState.serviceDisconnectedLocked` puts a service whose process died into `mCrashedServices`, and
binding skips it until the service connects by itself or the user turns it off and on (`removeDisabledServicesFromTemporaryStatesLocked`).
Stock Android restarts the process and the state clears. A tester's log has the kills as `reason=13`, described as
`SwipeUpClean` (swiped away in Recents) and `clean_up_mem`, and the service then stayed down for days. A tester's tablet
showed the launcher's not-running row in that state. So, on a Xiaomi maker, `BackgroundHelp` shows a row with the steps:
Autostart, Battery saver "No restrictions", the padlock in Recents, then off and on. It shows until "I have done this",
and again whenever the not-running row shows, because no public API reads Autostart. The wording is dontkillmyapp.com's
(MIUI 14 is the newest it covers; it has no Redmi or POCO page, so those go to Xiaomi's). `ExitLog` now reads the
process exits from the launcher, the tile's tap and the notification too, not only on a connect, and the shared log
names the device. `adb shell "run-as dev.mnaoumov.selectionpad sh -c 'echo Xiaomi > files/force-manufacturer'"` makes a
debuggable build take that maker. Measured 2026-12-06 on the rig, API 37:

| check | result |
|---|---|
| the marker, the launcher opened | `launcher: showing the Xiaomi row`; its text, **Open app info**, the dontkillmyapp button and **I have done this** all scroll clear of the docked pad |
| **Open app info** | Settings' `SpaActivity`, the app's page; Back returned to the launcher |
| **I have done this** | `hiding the Xiaomi row`; after a new process the row stayed hidden |
| `uiautomator events` running (enabled, not bound) | `showing the not-running row`, then `showing the Xiaomi row`, with no **I have done this**; `lifecycle.log` has the not-running line |
| `kill -9` while down, then the launcher | `exit: pid 4638 at ..., reason=2 status=9 ()` in `lifecycle.log` and no `service connected` after it; the not-running row again |
| `pkill -f uiautomator` | `service connected`, then `hiding the not-running row` and `hiding the Xiaomi row`, live |
| no marker, settings reset, not running | the not-running row and no Xiaomi row |
| the battery row, the share sheet | the new text whole; the shared text opens `Selection Pad 0.4, Android SDK 37, Google sdk_gphone16k_x86_64` |

**OxygenOS switches the service OFF when an accessibility overlay covers the whole screen, and the
menu mask once did.** On the OnePlus 15 (2026-10-17, 17:05) the owner opened the launcher screen with
`menuMasked=true`. The log read `mask -> Rect(15, -6 - 1260, 2671)`, then `mask -> null` 2.1 s later,
then `AccessibilityManagerServiceExtImpl: removeEnableService diffService=[dev.mnaoumov.asc/.AscAccessibilityService]`
and `StartupManagerMaliciousPrevent: updateGrayIndustryRecord ... dev.mnaoumov.asc`. Settings listed it
as "Abnormal device control - Blocked 1 time" under **Block suspicious app activities**. The process
stayed alive, but `enabled_accessibility_services` no longer held the service. The phone gives no
notice, and the pad simply vanishes.

The mask had taken the app's own launcher window for the selection toolbar. While an activity opens,
its animation scales the window down. `(15, -6 - 1260, 2671)` is 0.979 of the screen's width, just under
`toolbarBounds`' full-width cutoff of 0.98, and the screen has buttons. So that window passed both tests.
The rig reproduces the mask with the old build: 4 launcher opens of 4 logged a near full-screen mask
(`Rect(14, 66 - 706, 1526)` on 720x1520). Stock Android does not revoke the service for it. Three
changes:

- **`toolbarBounds` refuses a window taller than 320 dp** (`TOOLBAR_MAX_HEIGHT_DP`). A toolbar is 44-48 dp.
- **`ToolbarMask.update` refuses any rectangle over a quarter of the screen**, and logs `mask: refusing
  to cover ...`. That is the floor under every caller.
- **The launcher screen says when the service was switched off.** `PadSettings.serviceConnectedOnce`
  is set on every connect. On resume, a service that has connected before and is not in
  `enabled_accessibility_services` shows a row that says it was switched off. On OnePlus, OPPO and
  realme the row also names "Block suspicious app activities". It offers a button to Accessibility
  settings, and "I switched it off myself", which clears the flag.

Measured 2026-10-17 on the rig with the new build and `menuMasked=true`: 4 launcher opens of 4 logged no
`mask ->` line, and the debug target's toolbar was still masked (`mask -> Rect(80, 384 - 482, 480)`; the
screenshot showed it covered). With the service list emptied, the launcher showed the row. The dismiss
hid it, and the row stayed hidden once the service was back. The debug target is in this app's own
package, so an "own package is never masked" rule was tried and dropped: it took the rig's only
toolbar control with it. The owner has added Selection Pad to the phone's allowlist for that screen.
Whether the allowlist alone stops the revocation has not been measured.

**The phone confirms the fix and the notice (2026-10-17, OnePlus 15, the debug build of `17e2c02`,
`menuMasked=true`, the owner's allowlist entry in place).** The launcher screen was opened 4 times. None
of them logged a `mask -> Rect` line or `removeEnableService`, and `enabled_accessibility_services` still
listed the pad afterwards. Chrome's toolbar on `example.com` was still masked after a long-press on a word
(`mask -> Rect(56, 869 - 1114, 1023)`, 154 px, about 44 dp). After `pad.ps1 off` the launcher screen showed
the "switched off" row naming "Block suspicious app activities". "I switched it off myself" took it away.
The allowlist entry was in place, so this run checks the mask, not whether OxygenOS would still revoke a
full-screen overlay without it.

**A reinstall can leave the service listed in settings but with no accessibility connection** — it
answers commands while `windows` reports 0 and the tree comes back empty. Rewrite the
`enabled_accessibility_services` string (remove ours, put it back) to force a rebind.
