# Installing on the phone, and the service switch in Settings

## Run the app

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat phone # builds, installs on the phone, turns the pad on
.\scripts\pad.ps1 off # on | status
```

**`.\gradlew phone` is the whole phone loop.** It builds the debug APK, installs it with
`adb -s <serial> install -r`, and writes the pad's service into the enabled list, taking it off and
putting it back when it is already there, so a reinstall rebinds. It does NOT use `installDebug`,
which installs on every attached device, emulators included. The serial is `-Pserial=` or
`ANDROID_SERIAL` when given, and otherwise the one attached device that is not an emulator. It calls
the adb on `PATH` before the SDK's: on 2026-10-30 the SDK's 37.0.0 restarted the server that the
PATH's 37.0.1 had started, and the phone was gone from `adb devices` for minutes after it. Measured
on the rig the same day with `-Pserial=emulator-5570`: the install and the enable, a second run that
rebound the service, and the refusal with only an emulator attached. On the OnePlus 15 on 2026-11-02, the debug build of `3ff57a4` installed and the service rebound with Bitwarden preserved. Its saved hidden state was respected; the floating accessibility button then showed the pad. On 2026-11-07 (the debug build of `ca3989c`) two consecutive runs were measured. The first took 12.7 s and kept the pad hidden, as saved. The second, run with the pad showing, took 3.6 s: the new process logged `service connected (pad was visible, DOCKED, locked=false)` and `lock: showing the pad`, so the pad came back after the rebind. Bitwarden stayed in `enabled_accessibility_services` after both.

`scripts\pad.ps1` is the by-hand switch. It **edits the enabled-services list in place** rather than
saving and restoring it, so anything else you rely on (a password manager's autofill service) is
preserved and a second run is a no-op. It also picks the **physical device** and ignores emulators,
per [*Never touch*](../../AGENTS.md).

**An `adb install` of the current build gets the service switch in Settings, so ECM does not block
it.** Measured 2026-11-11 on the OnePlus 15 in the owner's own user (user 0), with a debug build
(`versionCode` 2) installed by `adb install`: `installerPackageName=null`,
`initiatingPackageName=com.android.shell`. With the service taken out of
`enabled_accessibility_services`, Settings > Accessibility > Downloaded apps listed `Selection Pad — Off ›`.
Its page showed a **Selection Pad** switch above **Shortcut** and **App info**. A tap on it brought up
Android's own "Allow "Selection Pad" to have full control of your device?" sheet, with **Deny** and
**Allow**, and no "Restricted setting" dialog. **Allow** turned the switch on, put the service back in
the enabled list after Bitwarden, and the service connected (`lifecycle.log`: `service: created`,
`service connected`). A secondary user made for the review video showed the same earlier that day.
`appops get dev.mnaoumov.selectionpad ACCESS_RESTRICTED_SETTINGS` read `default` before and after, and
its `rejectTime` was stamped at the tap, so the platform consulted the op and let the switch through
anyway. In the same list `RustDesk Input` was drawn greyed out, which is what a restricted entry looks
like, so the guard exists on this ROM and simply does not apply to this install.

**The switch was missing until 2026-11-07, and the cause was `flagRequestAccessibilityButton`, not ECM.**
From 2026-09-03 the row's page offered only **Shortcut** and **App info**: `uiautomator dump` found one
`Switch` (`com.android.settings:id/switch_layout`), and it belonged to the Shortcut row. That was read
as ECM keying on install provenance. But a service that targets API 30+ and requests the accessibility
button gets the `INVISIBLE_TOGGLE` fragment type, whose page has no switch ([*The system's accessibility
button does NOT toggle the pad*](./accessibility-button.md)), and since the flag was removed the switch is there. So Play is no
longer forced on this app by Settings. It is still the distribution route and what a reviewer runs.
How a user's own sideload, an APK opened from a file manager, is treated was not measured: that install
has a package-installer session as its source, not the shell.

A further wrinkle worth knowing: a service enabled with `settings put` **runs**, but that Settings
row still reads `Off`. So the list is not a reliable indicator of what is actually running — check
`settings get secure enabled_accessibility_services`, or just look for the pad.

The launcher entry (**Selection Pad**) shows the Play-required disclosure, which ends in a real choice:
agree, which opens Accessibility settings, or **No thanks**, which closes the screen and leaves the
service off (both checked on the rig 2026-09-23). On the phone the settings link leads to the service's switch (2026-11-11, above).

**The Play build cannot be overwritten by a debug install.** Once the phone has the Play internal-test
build, `.\gradlew phone` fails with `INSTALL_FAILED_UPDATE_INCOMPATIBLE`, because the signatures differ.
Measure against the Play build. It is not debuggable, so `run-as` and the debug marker files do not work
there, but the `ASC` log does. Uninstalling it to get a debug build onto the phone would throw away the
owner's Play install (`installerPackageName=com.android.vending`), which is the install a reviewer runs,
so leave that call to the owner.

**So a phone check installs the debug build BESIDE the Play one: `.\gradlew :app:assembleDebug -PidSuffix=.dev`** (or
`.\gradlew phone -PidSuffix=.dev`), which builds it as `dev.mnaoumov.selectionpad.dev`. It is debuggable, so `run-as` and the
marker files work. Three things to do with it (measured 2026-12-29, OnePlus 15):

- Class names keep the plain package, so the components are `dev.mnaoumov.selectionpad.dev/dev.mnaoumov.selectionpad.AscAccessibilityService`
  and `.../dev.mnaoumov.selectionpad.MainActivity`. `pad.ps1` and `rig.ps1` know only the plain id.
- Take the Play service out of `enabled_accessibility_services` for the sitting, so two pads never run at once. Its first launcher
  open shows the add-tile dialog: answer **Don't add tile**.
- At the end uninstall it, then put the Play service back in the list. The Play pad came back hidden, as it was saved.

Check `mCurrentFocus` before every injected tap, because it is the owner's phone and another app can come to the front.

Four traps in such a sitting (2026-12-30), each of which looks like a pad that sees nothing:

- **A notification that pops up can take a long-press meant for the page.** It covers the top of the screen (y 169 to 618),
  and a reminder can stay there for minutes. Before a touch above y 700, check that `dumpsys input` lists no
  `NotificationHeadsUp` window: SystemUI's own `headsUpPinned` fields read false with one showing. The docked pad is clear of it.
- **A service written into the list straight after `adb install` can be dropped.** The list read back without it. Read it
  back every time, and write it again.
- **Obsidian takes over a minute to load the owner's vault**, and the note is readable and scrolls long before a long-press
  selects. The presses queue up and land later, on whatever is there then. Wait until its WebView renderer
  (`sandboxed_process` in `top`) is idle.
- **Gmail ignored a long-press in a mail just opened, with the pad's service off too.** After a tap on blank space in the
  mail, a long-press selected. Open a mail that is already read, so that nothing changes in the mailbox.

In PowerShell quote the option, `"-PidSuffix=.dev"`: without the quotes Gradle gets `.dev` as a task name.
