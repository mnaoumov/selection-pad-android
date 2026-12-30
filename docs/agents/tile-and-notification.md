# The Quick Settings tile, the notification, and when the pad steps aside

**A Quick Settings tile toggles the pad from the notification panel (`PadTileService`).** It is
active while the pad shows and inactive while it is closed. A tap with the service off opens the
launcher screen, so the tile is never `STATE_UNAVAILABLE`, because SystemUI delivers no tap on an
unavailable tile. The tile reads `AscAccessibilityService.padShowing()` when the panel opens, and the
service calls `TileService.requestListeningState` on connect, unbind, `✕`, **Show the pad** and the
notification, so a closed panel never shows a stale state. The manifest's
`BIND_QUICK_SETTINGS_TILE` guards the bind and is not requested, so `aapt2 dump permissions` does not
list it. Only the user can put a tile in the panel. So the launcher screen asks
SystemUI to offer it (`StatusBarManager.requestAddTileService`) by itself once, the first time it
opens after the service has connected (`PadSettings.tileOffered`).

**After that, the launcher has ONE switch for the tile, and it is checked only while the tile is in
the panel (owner, 2026-10-31).** On the phone it used to be an on/off button that only enabled or
disabled the component, next to a separate Add button. Turning it back on never put the tile back, so
it looked as if Add had stopped working. A new tile also lands at the END of the panel, on its last page.
Whether the tile is in the panel is known only to the tile. So `PadTileService` records it in
`PadSettings.tileInPanel`: true from `onTileAdded` and from `onStartListening` (SystemUI binds only a
tile that is in the panel, which also covers one added before this tracking), and false from
`onTileRemoved`. The switch shows `PadTileService.inPanel`, which is that flag with the component
enabled. Off disables the component and leaves it disabled. On enables it again, then asks SystemUI to
add the tile, and the switch turns on only when the answer is added (2) or already added (1). On an
added answer the toast says the tile is on the last page and how to drag it. Both toggles on that
screen are platform `Switch` rows. Each one is driven by its click and then set to the real state. (A third,
the accessibility button's switch, is gone: see [accessibility-button.md](./accessibility-button.md).) Measured 2026-11-01 on the rig: `remove-tile` logged `tile: removed from the panel`,
the switch read off, a tap showed SystemUI's dialog, `Add tile` answered 2 with `tile: added to the
panel`, and the switch read on. Off put `PadTileService` under `disabledComponents`. On again showed the
dialog. `Don't add tile` answered 0 and left the switch off, and the next try answered 1. **Stock SystemUI
keeps a disabled tile's spec in `sysui_qs_tiles`**, so on the rig the re-enabled tile was back in its old
place before the dialog. On the phone OxygenOS removes it (`OplusTileControllerImpl removeTile`). So the
rig cannot show the phone's off-then-on, which then has to answer 2. **Disabling or enabling
that component rebinds the accessibility service** (the package-changed broadcast), so the switch
costs a reconnect, and the pad's stored state carries over. Measured 2026-10-30 on the rig: the tile
closed and showed the pad (`tile: closed the pad`, `tile: showed the pad`), read inactive after `✕`
and active after **Show the pad**. With the service off, a tap opened `MainActivity`. The add request
answered 1 (already added), then 2 (added) through SystemUI's dialog after `cmd statusbar remove-tile`.
The switch put `PadTileService` under `disabledComponents` and the tile left the panel. Drive it with
`adb shell cmd statusbar add-tile|click-tile|remove-tile dev.mnaoumov.selectionpad/.PadTileService`.

**To put the tile back after an uninstall, run `.\scripts\pad.ps1 tile`, not `add-tile`.** An uninstall
drops the tile from the panel, and `install -r` (the phone loop) keeps it. On OxygenOS `add-tile` puts it
at position 7 of 26, straight after the fixed `wifi`, `cell`, `innerFake_*` and `ringermode` slots, so it
shows FIRST among the owner's tiles. The owner keeps it last. OxygenOS keeps the panel order in
`settings secure oplus_sysui_qs_tiles`. AOSP's `sysui_qs_tiles` is stale there, and it did not list the
tile while the panel showed it. A `settings put` of `oplus_sysui_qs_tiles` does not reach a running
SystemUI: on 2026-11-11 the key read last while the owner still saw the tile first, until SystemUI next
started. `cmd statusbar set-tiles <list>` does reach it. SystemUI applies the whole list live and saves
it to the key itself. `pad.ps1 tile` reads the list (`oplus_sysui_qs_tiles`, else `sysui_qs_tiles`),
takes the tile out, appends it, `set-tiles` the result and reads it back. Measured 2026-11-12 on the
OnePlus 15. The in-memory order is the `tileConfigs` of `UserQSTileAndConfig(userId=0` in `dumpsys
activity service com.android.systemui/.SystemUIService`. A `set-tiles` that moved the tile one slot
earlier showed there at once. Then:

| state before | `pad.ps1 tile` |
|---|---|
| already last | `already last of 26`, nothing written |
| `remove-tile` (an uninstall's state) | `now last of 26 (was not in the panel)` |
| `add-tile` | `now last of 26 (was 7 of 26)`; the in-memory order ends `screenrecord`, then the tile |

The owner's list afterwards was byte for byte the one before. The rig's stock path (`sysui_qs_tiles`) was
not run in this sitting. The app's own `requestAddTileService` dialog appends on the phone (the
2026-11-09 pass). **OxygenOS's Quick Settings has no edit (pencil) icon (owner, 2026-11-11):** a tile is
moved by pressing and holding it, then dragging it. The app's tile toasts say both.

**The phone confirms it (2026-11-09, OnePlus 15, the debug build of `c58d36f`).** The tile was in the
panel from an earlier pass, in the last slot of the second page. OxygenOS does not list it in
`sysui_qs_tiles`, so look at the panel, not at that setting. The app logged nothing until a fresh process
was started (the logd flow-control gotcha under [*The test rig*](./test-rig.md)):

| step | result |
|---|---|
| a tap on the tile, pad hidden, then again | `tile: showed the pad`, the tile drawn active; then `tile: closed the pad`, the tile inactive |
| the tile shows the pad, the pad's `✕` closes it, the panel reopened | the tile inactive (`padVisible=false`) |
| **Show the pad** on the launcher screen, the panel reopened | the tile active |
| `pad.ps1 off`, then a tap on the tile | `tile: the service is off — opening the launcher screen`, and `MainActivity` came to the front; `pad.ps1 on` bound it again |
| the **Quick Settings tile** switch off | `tile: component disabled`, `PadTileService` under `disabledComponents`, the tile gone from the panel; the rebind it causes left the service bound |
| the switch on again | `tile: component enabled`, then SystemUI's "Selection Pad wants to add the following tile" dialog; `Add tile` answered `tile: add request answered 2`, the switch read on and the tile was back in the panel's last slot, drawn active |

**The pad steps aside while that dialog is up, because it covered the dialog's buttons.** The
accessibility overlay draws above SystemUI's dialogs. In that phone pass, `Don't add tile` and `Add tile`
sat under the docked pad, so neither could be tapped until the pad's `–` minimised it. Now `offerTile`
calls `AscAccessibilityService.stepAside` before `requestAddTileService` and `comeBack` in its result
callback. `stepAside` hides the window through `LockGate` (`aside`), the same way a lock does. It never
writes `padVisible`, so a pad the user closed stays closed, and the tile and the notification still show
the user's wish. SystemUI answers whenever its dialog goes away, whether by either button, Back or a tap
outside. So the 10 min net (`ASIDE_TIMEOUT_MS`) is only for a SystemUI that never answers. A 2 min net
fired on the rig with the dialog still up, and that would have put the pad back over it. **Show the pad**
and the tile end a step-aside at once. Measured 2026-11-10 on the rig, the pad docked at the bottom and
the tile removed (`cmd statusbar remove-tile`), with the dialog brought up by the launcher's first-open
offer (`tileOffered` false). The log read `aside: hiding the pad for the add-tile dialog`. 30 s later the
window list had `ComponentSystemUIDialog` and no pad window, and the screenshot showed both buttons
clear. `Don't add tile` answered 0, and `Add tile` answered 2 in another run. Each time the log read
`aside: done with the add-tile dialog`, then `lock: showing the pad`, and the pad was back.

**The phone confirms it (2026-11-11, OnePlus 15, the Play internal-test build, `versionCode` 1).** The pad
was docked at the bottom and showing, the tile was taken out with `cmd statusbar remove-tile`, and the
launcher's **Quick Settings tile** switch was turned on:

| answer | result |
|---|---|
| `Don't add tile` | `aside: hiding the pad for the add-tile dialog`. The screenshot showed SystemUI's dialog over the bottom of the screen, with both buttons clear and no pad. Then `aside: done with the add-tile dialog`, `lock: showing the pad`, `tile: add request answered 0`, and the pad was docked again |
| `Add tile` | the same hide, then `done`, `showing the pad`, `answered 2`, `tile: added to the panel` |
| `✕` first, the tile removed, then `Add tile` | no `hiding` line, because there was nothing on screen to hide. Then `done`, `answered 2`, `added to the panel`, with no `showing the pad`. The pad stayed closed |

That pass also showed that after `remove-tile` the switch kept reading on until the launcher screen
resumed again, because it was refreshed on resume and nothing else. A tap on it then would have
disabled the component instead of offering the tile. Now `PadTileService` calls the screen's live hook
(`AscAccessibilityService.onToggled`) whenever `onTileAdded`, `onTileRemoved` or `onStartListening`
changes `tileInPanel`. It calls only the hook, not `refreshToggles`, because the tile refresh in that
would ask SystemUI to bind the tile again. Measured 2026-11-11 on the rig, with the launcher screen in
front the whole time: `remove-tile` logged `tile: removed from the panel`, then the screen's refresh
26-176 ms later, and the switch read off. `add-tile` then turned it back on the same way. **The phone
confirms it (2026-11-11, OnePlus 15, the debug build of `b92fa96`, installed after the Play build was
uninstalled).** `MainActivity` stayed the top resumed activity throughout. `add-tile` showed no dialog,
and the switch read on. `remove-tile` turned the switch off at once, with nobody touching the phone, and a
second `add-tile` turned it on again. That re-add put the tile FIRST among the panel's tiles, not last. The
`tile:` log lines could not be read there, because OxygenOS's logd dropped the app's logcat ([*The test
rig*](./test-rig.md)) and the ring file does not keep them, so the evidence is the switch as seen on screen. **A guest that has just cold-booted on a loaded machine can ignore `cmd statusbar`
entirely:** with a load average of 30-70 and SystemUI restarting, `remove-tile` and `set-tiles` left
`sysui_qs_tiles` unchanged for 10 minutes, and worked on a later boot.

**The pad also steps aside while Settings is the foreground app (2026-11-11).** On the OnePlus 15, with the
Play build, switching the service off in Settings → Accessibility → Selection Pad brings up OxygenOS's
"Turn off Selection Pad?" sheet, with `Keep on` and `Turn off` at about y 2450-2610. That was inside the
docked pad (y 2186-2716), so neither button could be tapped until the pad was minimised. The dialog
belongs to Settings itself. Settings is the user's own app, not a page to select text in, so the pad
leaves the whole package alone rather than guessing which of its windows is a dialog
(`LockGate.settingsAside`, `SETTINGS_PACKAGES` = `com.android.settings`). On every `TYPE_WINDOWS_CHANGED`
and `TYPE_WINDOW_STATE_CHANGED`, `updateSettingsInFront` reads the package of the topmost
`TYPE_APPLICATION` window. That window can have no tree while it animates in, and skipping it would read the
window under it, so the check then looks again every 300 ms, up to 10 times. Right after a connect the
window list can be empty, and then `rootInActiveWindow` answers, so a connect inside Settings does not flash
the pad. Like the lock and the add-tile step-aside, it never writes `padVisible`. **The tile and the
notification still win:** a toggle while the pad is stepped aside SHOWS it over Settings (`shownOverSettings`),
and it stays until Settings leaves the front. Measured 2026-11-11 on the rig:

| step | result |
|---|---|
| Accessibility settings opened, then Home | `aside: Settings came to the front`, `aside: hiding the pad while Settings is in front`; `aside: Settings left the front`, `lock: showing the pad` |
| the service's page, `Use Selection Pad` switched off | stock Android's "Turn off Selection Pad?" dialog with `Keep on` and `Turn off` clear (the rig centres it, at y 685..945); `Keep on` left the service enabled |
| the tile tapped inside Settings, 2 runs | `tile: showed the pad`, and the pad stayed through 6 s of window events in Settings; Home, then Settings again, hid it again |
| a rebind with Settings in front | `service connected`, then `aside: Settings came to the front`, with no `showing the pad` before it |
| control: Home, the debug target, `→ char` from `bravo` | the pad back, `11 -> 12` |

**The phone confirms it (2026-11-11, OnePlus 15, a debug build at `versionCode` 2, in a secondary
Android user made for the review video).** With the pad docked and showing, the launcher's **I understand**
opened Accessibility settings, and the log read `aside: Settings came to the front` and `aside: hiding
the pad while Settings is in front`. The switch was turned off there, and OxygenOS's "Turn off Selection
Pad?" sheet came up with `Keep on` and `Turn off` clear, with no pad over them. `Turn off` switched the
service off. Earlier in the same take, turning the service on in Settings logged `Settings came to the
front`, and Home logged `Settings left the front`, with the pad shown on the home screen.

**An ongoing notification shows or closes the pad from the notification list, and it is OFF by
default (owner, 2026-10-30), because it is the app's only permission (`PadNotification`).** The
manifest declares `POST_NOTIFICATIONS`, so Play lists it, but nothing asks for it until the user
turns on the launcher's `Notification` switch. With the permission held, the tap turns it on. Without it,
the tap asks, and a refusal leaves the switch off with a hint (`PadSettings.notificationDenied`).
After a second refusal Android refuses without a dialog, so from then on the tap opens the app's
notification settings (`shouldShowRequestPermissionRationale` false with the flag set). The
notification is low importance, silent, ongoing and `VISIBILITY_SECRET`, because the pad never shows
on the lock screen. It reads `Pad shown|hidden`. A tap on its body, and its first action,
`Close the pad|Show the pad`, both go through an unexported `PadNotificationReceiver` that calls
`togglePad()`. Its second action, `Settings`, opens the app. The body used to open the app, and the owner's
phone test (2026-11-04) found that wrong: a tap should only show or close the pad. The wiring is
`PadNotification.wiring`, unit-tested. Measured 2026-11-04 on the rig: a tap on the body text logged
`notification: closed the pad`, then `showed the pad`. The app did not come to the front, and the text
turned `Pad hidden`, then `Pad shown`. `Settings` brought `MainActivity` to the front. While the service is not
running (`uiautomator events`), the body and `What to do` were both `startActivity` intents.
It shows the same wish as the tile (`padShowing()`), and every place that refreshes the tile now
calls `refreshToggles`, which refreshes both. It is posted only while the service runs and the
switch is on and notifications are allowed (`PadNotification.content`), so an unbind cancels it.
Since Android 14 the user can swipe an ongoing notification away; the next change of the pad posts
it again. Measured 2026-10-30 on the rig: two refusals, then the third tap opened
`AppNotificationSettingsActivity`; allowed there, the tap turned it on and it posted `Pad shown`,
importance LOW, `vis=SECRET`, one action. In the shade its `Close the pad` closed the pad and turned
into `Show the pad`, which showed it. The pad's `✕`, **Show the pad** and the tile each moved it in
step. A lock kept `Pad shown` while the pad hid, the switch off and the service off each cancelled it,
and a rebind posted it again. `pm revoke` cancelled it, and the launcher then said the switch is on
but notifications are blocked. The accessibility overlay draws above the expanded shade on the rig,
so the docked pad covers the bottom of the notification list while it is open.

**The phone confirms it (2026-11-11, OnePlus 15, the Play internal-test build, `versionCode` 1).** The
measurements were taken on the Play build, because a debug install cannot replace it. `POST_NOTIFICATIONS`
had never been asked for:

| check | result |
|---|---|
| opening the app | no permission dialog |
| `Notification` off, tap; `Don't allow` twice; third tap | the system dialog each of the first two times, the switch left off with the hint; the third tap opened `com.oplus.notificationmanager/.AppNotificationSettingsActivity` |
| allowed there, then the switch | `notification: switch on`, a record with `importance=2` (Silent), `ONGOING_EVENT`, `vis=SECRET`, channel `pad`, and actions `Show the pad` / `Close the pad` and `Settings` |
| its toggle button, a tap on the body, `Settings` | toggled the pad both ways and the text followed. The body tap left the launcher in front, and `Settings` opened `MainActivity` |
| **Show the pad**, the pad's `✕`, `cmd statusbar click-tile` | `Pad shown` / `Pad hidden` in step each time |
| lock with the pad shown, then the owner's unlock | `SCREEN_ON -> locked=true`: no pad and no Selection Pad notification on the lock screen, and the record still read `Pad shown`. At the unlock the log read `USER_PRESENT -> locked=false` and `showing the pad`, and the pad window was back |
| the service taken out of the enabled list, then put back | the record cancelled, then `Pad shown` posted again |
| the switch off | `notification: switch off`, and the record was gone at once |

**A `uiautomator dump` moves the launcher screen's layout under the next tap.** The dump unbinds the
service, so the not-running row appears (659 px on the phone), and the dump's bounds include it. When the
service binds again, about 1 s later, the row goes and every view below it moves up. On the phone a tap
aimed at the `Notification` switch from those bounds landed on **Open battery optimization settings**.
Take a screenshot after the rebind and aim from that.
