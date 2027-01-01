# The test rig, its log, the debug target and the test pages

## The test rig

**Emulator first, handset last (owner, 2026-09-27).** A change is developed and proven on the rig
until it fully works there. The OnePlus 15 comes in only afterwards, as a confirmation pass on the
finished behaviour. So "needs the phone" is never a reason for an item to wait before the rig work
is done. Where the handset differs in a way that matters (560 dpi against the rig's 320), reproduce
that difference in an emulator profile first. The handset confirmation is its own short item,
waiting on the owner, minted when the rig work ends.

**`scripts\rig.ps1` is the whole loop in one command.** It boots this project's own emulator, builds,
installs, rebinds the accessibility service, launches the debug target, reports every rectangle the
app logged, and takes a screenshot:

```powershell
.\scripts\rig.ps1 go # the lot, cold; -NoBuild to skip Gradle
.\scripts\rig.ps1 press '→/char'
.\scripts\rig.ps1 log 40
```

`press` matches the label the pad logs (`⇥/word`, `→/char`, `⤓/end`), glyph first. A partial label
works only when it is unique, so `char` alone matches two buttons and `char/right` matches none.

**"No pad button matching '?/word'" beside a list that shows `⇥/word` was the console's code page.** Started
from Git Bash (2026-12-30), PowerShell decoded adb's UTF-8 as another code page, and printing it back
looked right. `rig.ps1` now sets `[Console]::OutputEncoding` to UTF-8 itself.

**The pad's rectangles are per foreground app, and only a relayout logs new ones.** Measured
2026-09-24: over the debug target the button row sat at y 1360, and over Chrome it sat at y 1312.
Switching app logged nothing, so `press` aimed at the old row 48 px low and hit `⇟ page` instead of
`⇥ word`. After changing the foreground app, run `rig.ps1 pad`. It rebinds the service, so the pad
logs where it really is (the process survives, and so does the boundary set). Until 2026-10-13 it
rebound only when the log held no pad rectangles at all, so after the first run of a sitting it
rebound nothing: the rectangles stayed the last app's, and the side-zone verdict, which a rebind is
meant to clear, carried over from run to run. It rebinds every time now. Never clear logcat
before a `press`, because that also discards the rectangles it reads.

Each step is also an action of its own — `up`, `down`, `build`, `install`, `rebind`, `target`, `pad`,
`buttons`, `blocks`, `press`, `tap`, `shot`, `log`, `status`, `avd`.

**`install` does not build.** It installs whatever APK is on disk, so after an edit run `build`
first, or `go`. Two measurements on 2026-09-28 ran against the previous APK because of it, and read
as a fix that had not worked.

**`rebind` waits for the system, not a clock.** It removes the service, waits until
`dumpsys accessibility` no longer lists it under `Bound services`, re-adds it, and waits until it is listed again.
Only then does it read the enabled list back. If the device dropped the add, it adds once more after
3 s, and if that is dropped too it throws and names `pad.ps1 on`. The old fixed 400 ms gap was enough on
the rig, but on the OnePlus 15 (2026-10-12) the re-add did not stick, and `pad.ps1 on` straight after
put it back. Measured 2026-10-13 on the rig: a plain rebind took 1.5 s, and a drop forced right after the
rebind was caught and re-added (15 s).

**The phone's "drop" was the script's own bug, not the device.** On the phone the new rebind threw after two
adds 6 runs of 6, while a hand-written remove and re-add, 0.5 s or 4 s apart and polled every 250 ms for 8-12 s,
stuck every time. The phone also has Bitwarden enabled, and the rig has nothing else. `Get-EnabledServices`
returns its list comma-wrapped, so piped straight into `Where-Object` the whole array arrived as one object.
`$array -ne $ours` was then truthy, the array passed as a single element, and the join wrote the literal
`System.String[]`. With one service in the list the filter returns nothing, which is why the rig passed.
`Restore-ServiceBinding` now assigns the list before filtering it, and `Set-EnabledServices` flattens its
input and refuses to write a stringified array. What the phone did with the bad write is not known. Each
time, the list read back afterwards held only Bitwarden. After the fix (2026-10-14, OnePlus 15), three
`rig.ps1 rebind -Serial 3C15BN001Y900000` runs of three printed `Service rebound`, with Bitwarden left
alone. `pad.ps1 status` read ON after each one, and the pad logged its 12 button rectangles again. One
`rig.ps1 pad` did the same. The retry never fired.

**It exists because a measurement should not wait on a phone being unlocked.** Almost everything
measured here before it was measured on the owner's handset, which meant every run waited on a
device being awake, unlocked and parked on the right page; twice a session stalled outright on a
locked screen, which still lists the overlay window and still swallows every injected tap, so the
run looked broken when it was only asleep. It also replaces the same six adb calls retyped a dozen
times a sitting, each one a transcription away from a wrong conclusion.

**The serial is pinned, and that is the safety property.** There is no device auto-discovery in the
script at all: it talks to `emulator-5570` and refuses everything else unless a serial is passed
deliberately. See [*Never touch*](../../AGENTS.md) — a bare adb with several devices attached picks one for you, and
"picks one for you" is how a run lands in another project's suite.

**Drive by the rectangles the app logs, never by numbers read off a screenshot.** The pad logs where
each button landed (`pad button '<label>' at x,y WxH`) and the debug target logs where each text
block landed (`target '<name>' at x,y WxH len=N`), both in raw screen pixels at layout time; `press`
and `blocks` read those lines back. Computing a coordinate from a picture instead is how a tap once
missed the pad by 11 px, landed on the page, and was written down as "gestures pass through the
overlay" — which is the opposite of the truth and cost a whole round of measurement.

**Never read the app's log with `logcat -t`.** `-t <n>` takes the last *n* lines of the WHOLE buffer
before the tag filter is applied — so on a chatty guest the app's own lines fall out of the window
and the answer is empty rather than stale. Measured 2026-09-23: the pad's twelve rectangles sat in
`logcat -d` at 17:30:31 while `-s ASC:I -d -t 80` returned nothing at 17:31:08, and `buttons` printed
"(none logged)". The rig's `Get-Log` now reads the whole tagged buffer (`-s ASC:I -d`) and takes any
tail after the filter; re-checked the same day by flooding the guest with 3000 foreign lines, after
which `-t 80` found 0 pad lines and `buttons` still listed all twelve. An ad-hoc adb read by hand
falls into the same hole, so drop the `-t` there too.

**On the OnePlus 15, Play Protect's check of adb installs is off (owner, 2026-10-15).** With
`verifier_verify_adb_installs` at `1`, every `adb install` of a debug build raised "Send app for a security
check?", and the install waited until someone answered it. A dialog left open stalled a run on
2026-10-14. If the dialog appears again, read `adb shell settings get global verifier_verify_adb_installs`
and set it back to `0`. To restore the default, run `adb shell settings put global verifier_verify_adb_installs 1`.

**On the OnePlus 15, OxygenOS's logd can stop passing a long-lived process's `ASC` lines.** It sets
`persist.logd.flowctrl.on=1`, with a quota of 300 rows and 12 KB. On 2026-10-14 a service process that
had run for about 12 minutes logged nothing for a long-press, a `⇄ swap` and a press, while `log -t ASC`
from the shell went through and the same process's other tags still showed. `pad.ps1 off`, then
`am force-stop dev.mnaoumov.selectionpad`, then `pad.ps1 on` gave a fresh process, and that one logged normally.
The ring buffer there is 256 KiB, and `logcat -G 16M` raises it.

### A real touch on the emulator

`adb shell input tap` is injected input, like the pad's own gestures, and it can be lost while a stroke of the pad is
down. The emulator's console drives the guest's touchscreen instead, which is another device, as a finger is:

```bash
adb -s emulator-5570 emu event mouse 302 1230 0 1   # down, in screen pixels
adb -s emulator-5570 emu event mouse 302 1230 0 0   # up
```

Use it for every tap that lands during a press or a run. To see whether a tap reached the page, let a served page report
each `touchstart` to its server with a `fetch`. A tap that finds no run presses the button under it, and `copy menu` keeps
that setting, so check the selection first. The viewport's top moves with Chrome's toolbar (55 px between two
pages on API 37), so read the word's place off a screenshot.

**Never pipe `rig.ps1 up` or `go`** (`... up | tail -3`). The emulator inherits the pipe, so the command never returns:
10 minutes lost on 2027-01-01. Send the output to a file.

### The debug target

`app/src/debug/.../TargetActivity.kt` — three selectable blocks with **known offsets**, so an
expected result is a number rather than a guess, and it cannot reach a release build. Its blocks
must stay `WRAP_CONTENT`: left at `MATCH_PARENT` a 30-character node reported itself 1208 px wide,
every derived handle landed hundreds of pixels right of the real one, and every press failed — which
read exactly like a gesture problem and was a fixture problem.

**It logs its block rectangles on every RESUME, not on creation.** `am start` on an activity already
in the task stack resumes it without running `onCreate`, and while the rectangles were logged there,
`rig.ps1 target` answered `(none logged)` for a target plainly on screen, after the app had merely
been sent behind Chrome — and blamed the APK. Measured 2026-09-24 both ways: resumed (the same
`ActivityRecord` before and after) and force-stopped first, three blocks each time. `Start-Target`
also polls for them for up to 15 s rather than sleeping 2 s, because on a guest booted seconds
earlier the launch splash alone outlasted the sleep. **So `(none logged)` has had three causes** —
`logcat -t` windowing (above), a resume on an APK older than this, and a fixed sleep on a cold guest
— and knowing one of them is exactly what hides the other two.

**A target that is still open keeps its selection.** A long-press on the same word then announces nothing, and `⇄ swap` turns the pad
back to the END (2026-12-31, twice read as a failed press). Start each run with `am start -n dev.mnaoumov.selectionpad/.TargetActivity
--activity-clear-task`.

**What it cannot express: a node crossing.** Each block is one `TextView`, so it is one accessibility
node, and a selection never leaves the view it started in. Anything about a grow carrying the moving
edge into the next node needs a target with an inline node tree.

### A newer Chrome on the guest

The image's Chrome is 143, and Play cannot update it without a signed-in account. A current Chromium
installs beside it as `org.chromium.chrome`. Get `AndroidDesktop_x64/<rev>/chrome-android-desktop.zip`
from the `chromium-browser-snapshots` bucket (`LAST_CHANGE` names the newest revision; ~500 MB), then
`adb install -r` its `apks/ChromePublic.apk`, which runs on the x86_64 guest. Click through its first run
with the service off, as for Chrome, and open pages with `-p org.chromium.chrome`.

### A multi-node target on the guest, with no network

This AVD has Chrome (`com.android.chrome`) and the guest has no usable network, which sounds like the
end of it. It is not: **`chrome://terms` is refused, and Chrome's own `ERR_INVALID_URL` page is three
adjacent inline nodes on one paragraph** — local, offline, identical every time, and reported
individually by `uiautomator dump` once the service is bound:

```
[48,731][258,767] "The webpage at " (15 chars)
[256,731][466,767] "chrome://terms/" (15 chars)
[48,731][584,863] " might be temporarily down or..." (wraps)
```

Two practical notes for driving it:

- **Chrome's first run cannot be clicked through while the pad is up.** The pad's window covers the
 bottom of the screen, which is exactly where the sign-in and notification prompts put their buttons,
 and it swallows every injected tap there. Empty
 `settings put secure enabled_accessibility_services '""'` first, finish the first run, then
 `rig.ps1 rebind`.
- **Aim by the node tree, not by the screenshot**, the same discipline the app's own logged rectangles
 buy elsewhere: `uiautomator dump` gives each inline node's bounds, and the character pitch across a
 node whose box hugs its text is `width / text.length`. `chrome://` URLs are rejected from an intent,
 so the address is typed — `input tap` the omnibox, `input text`, `keyevent 66`.

**The same page is also the WRAPPED target**, which matters because no `TextView` in the debug target
can be one: its third node, `" might be temporarily down or it may have moved permanently to a new web
address."`, is 81 characters over three lines at `[48,731][584,863]`. Long-press its third line at about
`(300, 845)` and the selection lands at offsets 65..68. `chrome://version` gives several more — the
`useragent` row is 110 characters over eight lines — and the two pages together are how the
character-rect priming in [character-rects.md](./character-rects.md) was measured.

**A page of your own is served from the host, not typed as a `data:` URL.** An `am start` of a
`data:` URI is refused ("unable to resolve Intent"), and one typed into the omnibox with `input text`
came back as a Google search twice (2026-09-24). What works: a PowerShell `HttpListener` on
`http://127.0.0.1:<port>/` on the host, `adb -s emulator-5570 reverse tcp:<port> tcp:<port>`, and an
`am start -a android.intent.action.VIEW -d http://127.0.0.1:<port>/page.html -p com.android.chrome`.
The guest has no network, but a reversed port is not network. **Keep the text away from the top of
the page** unless the toolbar is what you are measuring: a selection near the top gets its floating
toolbar BELOW it, on top of the handle, and the pad then aims at the handle's bare band.

**Force-stop Chrome between runs of that measurement.** Inline text boxes, once loaded for a node,
stay loaded, so a second run against a warm Chrome is answered honestly on the FIRST ask and proves
nothing: `adb shell am force-stop com.android.chrome` is what makes the measurement mean anything.
