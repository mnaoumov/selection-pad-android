# The emulators: how each AVD is made, booted, locked and taken down

## The AVD

`asc_test`, console port **5570**, **720x1520 at 320 dpi with 2560 MB**, x86_64 on a Play-Store
system image. `.\scripts\rig.ps1 avd` says whether this machine has it and whether its shape still
matches; the image is ~8.7 GB and so lives outside the repo, but the recipe and the check do not.

Both numbers were paid for:

- **The size.** At the phone's own 1344x2992, with Chrome under a software renderer, the guest
 wedged three times in an hour and once took the whole VM down with it. 720x1520 is stable.
- **The port.** Nothing technical forces 5570. It is simply far enough from the 5554 that the first
 emulator on a machine takes that a serial typed from memory cannot reach another project's
 emulator.

**An AVD is two text files, and `rig.ps1 avd` prints both when the AVD is missing**, for the profile it is
given: `<name>.ini` and `<name>.avd\config.ini`. The emulator makes the user data itself, from the system
image, at the first boot, so nothing is copied from another AVD and no `avdmanager` is needed. This file used
to say that a `config.ini` written by hand boots to a hang. That was wrong. Measured 2026-12-30: an `asc_test`
made from the printed text alone, in an empty folder, was up in 92 s at its first boot, with the right screen,
16 KB pages and a 16 GB `/data`. The printed text matches the `config.ini` of all seven profiles, except
`emulator.dev.xr.glasses_display` on the Android 37 ones, which the boot does not need.

**The AVD folder is `ANDROID_AVD_HOME` when that is set, else `~\.android\avd`.** The emulator reads the same
variable. After you move the folder, correct `path` in each `<name>.ini`.

**`up` passes the PC's own IPv4 DNS servers with `-dns-server`**, those of the connected interfaces, the preferred
one first and at most four. On a network that blocks public DNS the guest can otherwise end up with a server it
cannot reach. With no server found, the flag is left out. Checked 2026-12-30 on the emulator's command line only:
a lookup in the guest is not measured, because the guest hung once its network was on (the network hang below).

Cold boot is ~30 s headless on an unloaded machine (75 s was measured windowed, before the rig
stopped booting that way — below). **On a loaded one it is much worse, and adb goes with
it**: with several other projects' emulators and builds running, `adb devices` itself has been
measured taking over a minute, and an `adb install` that normally takes seconds does not return.
That is contention, not a broken rig — check what else is running before believing a hang.

**But a hang on an IDLE machine is the windowed GPU path, and `-no-window` is the way round it.**
Measured 2026-09-23 with nothing else running and 19 GB free: booted windowed, the guest answered
`getprop` and took a keyevent, then stopped dead during the first `adb install` — `adb devices` still
listed it while every `adb shell` timed out and the qemu process took **0 s of CPU over 12 s**. Taken
down and rebooted, it died again a minute later, this time with the process gone outright. The
emulator's own log names the cause both times:

```
Critical: Failed to load opengl32sw (The specified module could not be found.)
Warning: Software OpenGL failed. Falling back to system OpenGL.
detected a hanging thread 'QEMU2 main loop'. No response for 15024 ms
Showing crashdialog to get consent.
```

`-gpu swiftshader_indirect` alone does NOT help — it is the Qt UI window that needs `opengl32sw`, and
without a window nothing does. Launched as

```
emulator -avd asc_test -port 5570 -no-snapshot-save -no-boot-anim -no-window -gpu swiftshader_indirect -no-metrics
```

it booted in 30 s and then survived an install, four rebinds, six activity launches and about sixty
injected presses without a wobble. `screencap` works headless, so nothing the rig does is lost. The
crash dialog is the reason a wedge looks like a hang rather than a crash: the emulator is waiting for
consent nobody can give, on a window that is minimised. **`scripts\rig.ps1 up` boots with
those flags and `-dns-server`**, so the rig is headless by default; boot by hand only to look at the guest, and
expect the wedge above if you do.

**A guest that hangs or vanishes 45-120 s after boot can be stuck in a network send, and airplane mode avoids it (2026-12-30).**
Since 2026-12-28 every emulator on this PC (37.3.10) hung that way: a host-side UDP send never returns (the PC's network filter is
the suspect), the emulator's main loop stops, and its own watchdog may then end the process. It shows as `adb shell` with no
answer, then `device offline` or no device. Of five boots here, one `handset` and four `rig`, all died or hung. One of those had
the emulator's Wi-Fi emulation off (`-feature -VirtioWifi,-WiFiPacketStream`), which did not help. With the guest in airplane mode from about 35 s
after the boot, the next one lived through the whole sitting. The rig needs no guest network, and `adb reverse` works in airplane mode:

```
adb -s emulator-5570 shell "cmd connectivity airplane-mode enable && svc wifi disable && svc data disable"
```

Repeat it from the moment adb answers until it succeeds: the first tries fail with `Can't find service` and `Cannot broadcast before
boot completed`. The setting survives a reboot, so `asc_test` has it now and a plain `rig.ps1 up` stays up. So do `handset`,
`tablet7` and `tablet10` since later that day: each took it on its first boot and stayed up. The `api26`, `api30` and `api35` profiles do
not have it yet, and a newly made AVD never does. A measurement that needs a live site has to turn it off again.

**A `netsimd` that spins starves the guest, and airplane mode set after the boot does not stop it (2026-12-30).** `asc_test` came
up with airplane mode off again, whatever turned it off, and it was enabled 13 minutes into the boot. Fifty minutes later `netsimd` was
using a whole core, and an emulator a bulk session boots has two (it inherits the session's affinity, `3072`). Lowering `netsimd`'s
priority from the session did not stick. Presses took 5 to 60 s, Chrome stopped responding, and a `TextView`'s `→ char` ended `HandleLost` on a build whose
code path had not changed. The `handset` guest, in airplane mode from its boot, had `netsimd` at 0 % (the host's own load still slowed it).
So read `settings get global airplane_mode_on` right after `up`. If it is 0, enable it and restart the emulator. And before a
failed press counts as a defect, run the other build on the same guest.

**An idle emulator filled F: with one log line. `rig.ps1` now boots it with `RUST_LOG=error` and takes
it down when nobody uses it.** The emulator starts `netsimd`, and netsimd has a loop that, once its
hostapd socket closes, logs `wifi\stats.rs:121 - Frame error: ... needed length of 1 but got 0` with
no rate limit to `%TEMP%\netsimd\netsim_stderr.log`. On 2026-09-24 an emulator `up` had started at
06:01 had written **254 GB** of it by 11:34, and F: was at 0 bytes free. Nothing had used the guest
for hours. netsimd has no flag to quiet it. Its level is `RUST_LOG`, inherited from the emulator's
environment, which is how the Obsidian integration harness capped the same flood. Three parts:

- **The cap.** `Start-Rig` launches the emulator with `RUST_LOG=error`. Measured 2026-09-24: 10
  minutes of a rig session with a press a minute left the log at 585 B, with 0 Rust info/warn lines.
  The control, the same AVD booted by hand without it, wrote 33 in its first minute. netsimd is shared
  and reads its environment once, so an emulator that joins a netsimd another project started gets
  that one's level. `up` warns when it finds a netsimd already running.
- **The idle watchdog.** Every rig command stamps `build\rig\last-used`. `up` and `go` start one
  hidden `rig.ps1 watchdog` process (pid in `build\rig\watchdog.pid`). It runs `down` once the stamp is
  older than 60 minutes, and exits by itself when the emulator goes. `-IdleMinutes <n>` changes the limit,
  and `-IdleMinutes 0` switches the idle shutdown off (the watchdog still runs, to hold the emulator lock below). Adb run by hand does not stamp, so a long hand-driven sitting should
  touch the rig now and then (`rig.ps1 status`). Measured with `-IdleMinutes 2`: down after 2.1 min,
  netsimd gone, pid file removed.
- **An unattended session's emulator goes down when that session ends, not 60 minutes later.** On
  2026-10-23 a bulk item booted `asc_test` at 11:57 and ended at 12:04. The bulk runner then gave
  away the run slots the emulator was priced for, and the emulator plus two Gradle/Kotlin
  daemons held 5.5 GB until the watchdog's hour ran out at 13:03, on a machine at 99 % CPU. Now a
  heartbeat from a session with `CLAUDE_CODE_SESSION_ATTENDED=0` also records its `CLAUDE_JOB_DIR`.
  The watchdog takes the emulator down at its next minute once that job's `state.json` reads `done`,
  `failed` or `stopped`, or the job directory is gone, so every way a session ends is covered. For a
  session that dies before its state turns terminal, the idle limit after an unattended heartbeat is
  15 min. The watchdog runs hidden, so it writes what it did to `build\rig\watchdog.log`. Measured
  2026-10-23 with a fake job directory: down 46 s after its state turned `done`, and 62 s after the
  directory was deleted, while `working` kept it up. An attended heartbeat records no job, and the
  emulator stayed up. The 15 min cap was met on 2026-12-30: an
  unattended session that pressed the pad with plain `adb` for 15 min lost `asc_test` in the middle of a sitting. Only
  `rig.ps1` commands count, so a script of your own has to write the heartbeat file (`build\rig\last-used`,
  `last-used-handset`) as `rig.ps1` does.
- **`rig.ps1 up` with its output piped (`| tail`) never returns**, because the watchdog it starts holds the pipe.
  Send the output to a file instead.
- **The build daemons idle out after 15 min too.** `gradle.properties` sets
  `org.gradle.daemon.idletimeout=900000` (Gradle's default is 3 h), and the daemon logs
  `idleTimeout=900000`. `kotlin.compiler.execution.strategy=in-process` compiles Kotlin inside the
  Gradle daemon, so there is no Kotlin daemon beside it: after a `compileDebugKotlin --rerun` the
  only JVM was the Gradle daemon. `down` does not run `gradlew --stop`, because that stops every
  daemon of this Gradle version on the machine, other projects' builds included.
- **`down` stops netsimd too**, but only when no emulator running an AVD is left on the machine,
  because the Obsidian suites' emulators share it. netsimd can outlive its emulator: in the incident,
  qemu restarted it at 11:37 after it was killed, with no `RUST_LOG`. Killing a guest leaves a short-lived
  `emulator -kill <pid> -sleep 20` helper behind, so the helper is not counted as an emulator.

**The rig takes the machine-wide emulator lock before it boots, and refuses to boot while anyone else
holds it.** Two emulators at once is what wedges a guest, and on 2026-11-09 `asc_test` ran for 22 min
beside another project's emulator. The lock is the named mutex `Local\mn-task-bulk-android-emulator-in-use`,
which the bulk task runner gives an item that boots an emulator, and its note
`F:\tmp\claude\mn-task-bulk\android-emulator-in-use.json` names the holder. A mutex belongs to the
thread that took it, and `up` exits once the guest is up, so the watchdog takes and holds it, because
the watchdog lives exactly as long as the emulator. `-IdleMinutes 0` now starts a watchdog that only
holds the lock. `up` waits for the watchdog's answer in `build\rig\emulator-lock.json` before the boot.
When another holder has the lock, `up` throws with that holder's item, project, pid and start time, and
nothing boots. When the note names the item in `MN_TASK_ITEM`, the runner already holds the lock for
this very session, and the boot goes ahead under it. `down` stops the watchdog, which hands the mutex
on as abandoned, and clears the note. `status` shows the lock. Measured 2026-11-11 while the runner held
it for another project's release item: `up` refused in about 1 s, booted nothing, and the watchdog
exited by itself. A watchdog started with `MN_TASK_ITEM` set to that holder's item logged `already held
for this item` and stayed to watch.

**`up` waits up to 120 s for the watchdog's answer, a retry waits on a live watchdog, and a watchdog
`up` gives up on is stopped (2026-12-06).** With the bulk runner at 12 slots, the watchdog's hidden
pwsh took about 25 s to start, and `up` gave up after 20 s ("gave no answer about the emulator lock").
The watchdog then took the lock a moment later and held it with nothing booted. A retry that same
second found it alive with no answer written yet and read that as a foreign holder "that left no note",
and the lock was free again only when the watchdog noticed, a minute later, that no emulator ran. Now
`$LockWaitSeconds` is 120. An `up` that finds this AVD's watchdog alive with no answer waits for its
answer, as a fresh one does. An `up` that still gets no answer stops that watchdog (`Stop-Watchdog`,
which `down` uses too), so it cannot take the lock afterwards, and the next `up` starts a fresh one.
Measured 2026-12-06 with fake watchdogs (a hidden pwsh that writes the answer after a delay): an answer
after a 4 s delay was accepted, and so was one an earlier `up`'s live watchdog gave while a retry waited. A
held answer was taken at once, a refusal threw, and a 3 s limit stopped the watchdog and removed its pid
file. Each fake pwsh took 8-45 s to start on that loaded machine. A live `up` the same day had its watchdog
take the lock about 20 s in. The guest then did not finish booting within 240 s, and the watchdog took it
down and let go of the lock.

**`rig.ps1 install-apk <file>` installs another app's package, a split bundle included.** APKMirror's
`.apkm` (and SAI's `.apks`, `.xapk`) is a zip of APKs, which `adb install` refuses with
`INSTALL_PARSE_FAILED`, even saved under a `.apk` name (2026-12-06, the free Moon+ Reader). The command
looks inside the file. A zip with `AndroidManifest.xml` at its root is a plain APK. A zip of APKs is
extracted to `build\rig\apk-<name>\`, and its splits go in with `adb install-multiple -r`, leaving out
the `split_config.<abi>.apk` files for an ABI the guest's `ro.product.cpu.abilist` does not list. An
encrypted `.apkm`, APKMirror's older format, holds neither and is refused. It needs the APKMirror Installer app instead.
The choice of splits was checked with `adb` mocked, against the real 34-split Moon+ Reader `.apkm`. It
kept 32 and dropped `armeabi_v7a` and `x86`. A live install has not run yet. The hub's hand install of the
same bundle with `install-multiple` succeeded.

## The handset profile

**`-RigProfile handset` is a second AVD with the OnePlus 15's density**, for the one thing the rig
cannot show: every dp the app aims by is 3.5 px there against 2 px on the rig. It is `asc_handset`
on `emulator-5572`, **1272x2772 at 560 dpi with 4096 MB**. That is the phone's own screen, so Chrome's
and the pad's dp layouts have the phone's shape too, not only its density. Every action takes the
flag (`rig.ps1 go -RigProfile handset`, `press '→/char' -RigProfile handset`), and its watchdog and
heartbeat files are its own, so the two emulators can run side by side. `rig.ps1 avd -RigProfile
handset` prints its two files, which are the rig's with the shape above. A new AVD's userdata starts
fresh, so Chrome's first run has to be clicked through once, with the service off, as on the rig.

The rig's note that the phone's full size wedged the guest predates headless boots. Headless, this
profile booted in ~40 s and ran three measurement sittings. Two things were different from the rig:

- **Right after the first boot the guest is busy**, dexopting GMS for about a minute. The first press
  sitting ran into it: Chrome's task was closed under the press and the target activity came to the
  front. Wait a minute after the first `go` before measuring.
- **4 GB is tight.** `top` showed 0.4 GB free and swap in use while idle. Nothing was killed after the
  first minute, but a Chrome that vanishes mid-press on this profile is the memory before it is the app.
- **Check `wm size` before measuring.** On 2026-12-30 the profile still had an override of 1272x2544, the listing
  size `play/screenshots/capture.ps1` sets. `wm size reset` gives the phone's 1272x2772 back.

## The tablet profiles

**`-RigProfile tablet7` and `-RigProfile tablet10` exist only for the Play listing's tablet
screenshots**: `asc_tablet7` on `emulator-5574` (1080x1920 at 280 dpi, sw617 dp) and `asc_tablet10`
on `emulator-5576` (1440x2560 at 320 dpi, sw720 dp), both 9:16 because Play takes no other tablet
ratio. They run 2 vCPUs. `play/README.md` has
the shapes, the capture script and the steps. **Their first boot needs an idle machine.** Under a
bulk session's budget (2 host cores at Idle priority) a 4-vCPU `tablet7` stayed `offline` for 15
minutes. With 2 vCPUs it reached `sys.boot_completed` after 19 minutes, and then `system_server`
stayed in "isn't responding" for 40 more at a guest load average of 25 (2026-11-16).

## Old platforms (API 26, API 30 and API 35)

**`-RigProfile api26` and `-RigProfile api30` exist to check the `minSdk` 26 build on old Android**:
`asc_api26` on `emulator-5578` and `asc_api30` on `emulator-5580`, both in the rig's shape (720x1520
at 320 dpi, 2560 MB). They run the `google_apis` x86_64 images, because API 26 has no x86_64 Play
Store image. With no `sdkmanager` here, each image was fetched by hand: the archive URLs are in
`https://dl.google.com/android/repository/sys-img/google_apis/sys-img2-3.xml`
(`x86_64-26_r16.zip`, `x86_64-30_r16.zip`), and each zip unpacks to `x86_64\` under
`%LOCALAPPDATA%\Android\Sdk\system-images\android-<n>\google_apis\`. `rig.ps1 avd -RigProfile api26`
prints the two files of the AVD. Both booted headless in
under a minute on a busy machine (2026-11-27, every host core at 100 %).

**`-RigProfile api35` (`asc_api35` on `emulator-5582`) is the newest platform below 36.1**, made the same way from
`x86_64-35_r09.zip` (2026-12-06). It is where a Chromium 158 page selection is hidden from the service with no debug
marker ([*A real platform below 36.1 confirms the probe*](./hidden-selection.md)). Its WebView is set to the Chromium snapshot's
`SystemWebView.apk` (`com.android.webview`, a valid provider slot on that image) with
`adb shell cmd webviewupdate set-webview-implementation com.android.webview`, and the snapshot's
`SystemWebViewShell.apk` opens served pages. Chromium skips its first run with
`adb shell "echo 'chrome --disable-fre --no-first-run' > /data/local/tmp/chrome-command-line"` and
`am set-debug-app --persistent org.chromium.chrome`. Two things cost a sitting there. `am start -S` on the debug pages
kills the app process, and the service with it, so open them with `--activity-clear-task` after `rig.ps1 pad`. And a
"Selection Pad isn't responding" dialog for an earlier ANR came back over the page after "Wait", taking the
long-press, until `adb shell settings put global hide_error_dialogs 1`.

Measured 2026-11-27, the debug build of this branch, with the `rig` profile run alongside as the
control (it behaved exactly as before on both targets):

| check | API 26 (8.0) | API 30 (11) |
|---|---|---|
| the debug target's `TextView`, from `bravo`: `→ char` ×2, `← char` ×2, `⇥ word`, `⇤ word`, `⇄ swap`, `← char`, `→ char`, `⇟ page`, `← char` | `11 -> 12 -> 13 -> 12 -> 11`, `11 -> 19 -> 11`, the START `6 -> 5 -> 6`, `⇟ page` `11 -> 30`, `30 -> 29`; every press exact | the same, every press exact |
| Chrome's address bar (an `EditText`), `alpha bravo charlie delta`: `→ char`, `← char`, `⇥ word`, `⇤ word`, `⇄ swap`, `← char`, `→ char` | `19 -> 20 -> 19`, `19 -> 25 -> 19`, the START `6 -> 5 -> 6` | the same |
| Chrome page text, the served one-line rows | **blind**: Chrome 69 announces a long-press on `bravo` as `0..0` from the `<p>`'s `View` (`srcLen=28`), so every press says the pad cannot see a selection | Chrome 83: `23 -> 24 -> 23 -> 22`, `⇥ word` `22 -> 23 -> 28`, the START `18 -> 17 -> 18`, `⇟ page` one band, then one character each way |
| a WebView app | **blind**, the same as Chrome: the image's WebView shell is engine 69 | not run: the image has no WebView shell |
| the docked pad's frame, against the bars | after the fix below: bottom `[0,1104][720,1424]` against a navigation bar from y 1424; top `[0,48][720,368]` under a 48 px status bar | bottom ends at 1424 against a bar from 1424; top at y 48 |
| the notification switch | posted with no permission prompt; its button closed and showed the pad | the same |
| the tile | added by hand (`settings put secure sysui_qs_tiles 'custom(dev.mnaoumov.selectionpad/.PadTileService),...'`); `tile: added to the panel`, and a tap showed and closed the pad | the same; the switch logged `no add request below API 33` and showed the add-it-by-hand toast |

Three defects showed up there, and all three are fixed:

- **Below API 30 the bottom-docked pad sat one navigation bar too high.** An overlay window is laid
  out in a frame that already ends at the bar's top, whatever its flags, so the explicit offset was
  paid twice: `[0,1008][720,1328]` against a bar from 1424. `FLAG_LAYOUT_NO_LIMITS` did not move it.
  `Pad.navigationBarHeight` is now 0 below API 30. The top is not like that: y 48 was right there.
- **A connect on an already-dead connection crashed the process.** The rig's rebind takes the
  service off and puts it back within a second, and API 26 connected the old instance first:
  `addView` threw `BadTokenException` and took the process, and with it the live connection.
  API 26 then did not bind the service again until a reboot. `Pad.show` now catches it and logs
  `pad: could not add the window`.
- **The notification switch's hint promised a permission prompt** that no Android below 13 shows.
  It now reads the shorter `notification_hint_off_no_prompt` there.

`rig.ps1`'s rebind also could not see the service bind or unbind below API 30, because
`dumpsys accessibility` has no `Bound services:` line there. It reads the user state's own
`services:{...}` instead.

**An old image's Chrome is the browser, not the app, so the API 26 page-text result above is not the
pad's: page text works on Android 8 with the last Chromium that runs there.** Chrome 69 (2018) is what
the API 26 image ships, and Play cannot update it without a signed-in account. Chromium 138 is the last
with `default_min_sdk_version = 26` (139 has 29, read in `build/config/android/config.gni` at each release
tag). Its branch point is position 1465706: `AndroidDesktop_x64/1465706/chrome-android-desktop.zip` in the
`chromium-browser-snapshots` bucket. That zip's `ChromePublic.apk` (`org.chromium.chrome`, minSdk 26,
x86_64) installs on both old profiles, and its `SystemWebViewShell.apk` installs on `api30`
(the `api26` image has its own shell with another signature). Both stay installed on those AVDs.

Measured 2026-12-03, the served one-line rows, the pad docked at the bottom, three-button navigation
(Chromium on API 26 force-stopped before each run):

| check | API 26, Chromium 138 | API 30, WebView 83 (the debug `WebViewTargetActivity` and the shell) | API 30, Chromium 138 |
|---|---|---|---|
| END `→ char`, `← char`, `⇥ word` from `bravo` | `23 -> 24 -> 23 -> 28` | the same, in both apps | the same |
| START after `⇄ swap`, `← char`, `→ char` | `18 -> 17 -> 18` | the same (debug page) | the same |
| `⇟ page`, then `← char` | one band each, 2 pages, then `23 -> 22 -> 23` | one band each in the shell, then `28 -> 27 -> 28`; the debug page cannot scroll and went to its end | one band, then `28 -> 27` |
| `↓ line`, `↑ line` | column 23 kept, 3 steps | column 23 kept (debug page) | not run |
| a row change and a word grow in a wrapped paragraph, and a step into the next block | `22 -> 23 -> 22 -> 31`; `17 -> 1 -> 2 -> 3` | not run | not run |
| `⤓ end`, then `← char`, `→ char` | `28 -> 27 -> 28` after the fix below | `28 -> 27 -> 28` (shell) | not run |
| `⤒ start` on the START | row 001's `0`, then `0 -> 1 -> 0` | not run | not run |

Two defects showed up, and both are fixed:

- **The bottom gesture zone started one navigation bar too high on API 26** (y 1328 against a bar from
  1424), so after `⤓ end` a `← char` ended `InGestureBar` with the handle plainly reachable.
  `screenHeight()` read `resources.displayMetrics`, which leaves the bar out there (1424 of 1520), and
  `systemBottomInset` then took it off again. Both sizes now come from `Compat.screenBounds`.
- **API 26's window list can leave the pad out between presses.** After `⤓ end`, presses on a handle under
  the pad and an `AtDocumentEdge` one, `⇞ page` read its band as `160..1424`, not cut at the pad, on every
  such press (4). `padBounds` now falls back to the pad's own view (`Pad.screenBounds`), and the band read
  `160..1104`, 2 runs of 2.

The control on API 37 (Chrome 145 and the debug target) did not change: `23 -> 24 -> 23 -> 28`, `⇟ page`,
`⤓ end`, and `19 -> 20 -> 19 -> 25`. One defect seen there is not about old Android: a START page drag that
crosses the anchor onto a row's first caret ends `HandleLost`, on API 26 and 37 alike. It is tracked on its own.
