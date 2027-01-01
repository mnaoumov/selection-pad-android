# Selection Pad

**Selection Pad** (repo `selection-pad-android`, application id `dev.mnaoumov.selectionpad`) is an Android app giving **cursor and selection control where no keyboard can reach** — text that is
selectable by touch but *not* editable: a web page in a browser, a read-only view.

**The application id was `dev.mnaoumov.asc` until 2026-10-30**, so older log lines carry that id. Internal names (`AscAccessibilityService`, the `ASC` log tag, the `asc_test` AVD, the `ascUpload*` properties) keep their `asc`.

**The repo holds two separate Gradle projects.** The root is the product (`app/`). `spike/` is a throwaway diagnostic with its own wrapper and settings, kept because it is how the mechanisms were measured, and nothing in it is app code.

## Topic files: read one before the work it names

This file holds only what every change here needs. The measured behaviour, with the dead ends, is in `docs/agents/`. When a line below matches your work, read its file before you start.

**The selection loop** (`SelectionDriver`, `HandleLocator`, `SelectionObserver`, `HeldPointer`):

1. **Reading per-character rectangles, a handle in wrapped text, or a step that changes row:** [character-rects.md](./docs/agents/character-rects.md)
2. **Reading a selection event, its offsets or its node, telling a fresh selection from a drag, or `⇄ swap`:** [selection-events.md](./docs/agents/selection-events.md)
3. **"The pad cannot see a selection" in a Chromium browser or a WebView, Chrome's extended-selection flag, its help screen, or `HiddenSelectionProbe`:** [hidden-selection.md](./docs/agents/hidden-selection.md)
4. **An app that announces nothing or draws its own text (Telegram, Moon+ Reader), or the "select again" advice:** [unannounced-selections.md](./docs/agents/unannounced-selections.md)
5. **A character step, a held or continued stroke, a drag that lands off by one, or anything about the lift:** [held-pointer.md](./docs/agents/held-pointer.md)
6. **A touch that must stop a run or a press:** [stopping-a-press.md](./docs/agents/stopping-a-press.md)
7. **The target app's floating toolbar, a handle under the toolbar or under the pad, or the pad letting touches through:** [toolbar-and-overlap.md](./docs/agents/toolbar-and-overlap.md)
8. **A step out of one paragraph, heading or block into the next:** [block-steps.md](./docs/agents/block-steps.md)
9. **A step between inline nodes on one row (a link, a superscript, a citation, a `<span>`), or a paragraph that lists no children:** [inline-seams.md](./docs/agents/inline-seams.md)
10. **A step over a line break, a code block or a `<pre>`, or an answer of "no box" for a character:** [line-breaks.md](./docs/agents/line-breaks.md)
11. **Where the pad aims at a handle, a node whose box is wider than its text, or `ColumnUnknown`:** [handle-aim.md](./docs/agents/handle-aim.md)
12. **`⇥ word`, `⇤ word`, or what counts as a known word boundary:** [word-steps.md](./docs/agents/word-steps.md)
13. **`⇟ page`, `⇞ page`, a page swipe, or a scroll that falls short:** [page-steps.md](./docs/agents/page-steps.md)
14. **`⤒ start`, `⤓ end`, a drag that lands on an image, or an edge that crosses the anchor:** [document-ends.md](./docs/agents/document-ends.md)
15. **A page step that lands in a margin, on a heading, below the last text or under the screen, or `AnchorMoved`:** [page-into-blocks.md](./docs/agents/page-into-blocks.md)
16. **A handle at the left or right screen edge, or `InEdgeZone`:** [screen-edge-zones.md](./docs/agents/screen-edge-zones.md)
17. **`AtDocumentEdge`, `BeyondOffScreen`, `NeighbourUnmeasured`, `OffScreen`, text cut off by the screen, or a node that `refresh()` refuses:** [text-out-of-reach.md](./docs/agents/text-out-of-reach.md)
18. **A notification over the target, `Obstructed`, the bottom gesture bar, or `InGestureBar`:** [foreign-windows.md](./docs/agents/foreign-windows.md)
19. **`↑ line`, `↓ line`:** [line-steps.md](./docs/agents/line-steps.md)
20. **The START on the first caret of a row, a selection left with one handle, or an edge that goes back by one after the lift:** [row-starts.md](./docs/agents/row-starts.md)
21. **A text field (`TextField`, `FieldKeys`):** [text-fields.md](./docs/agents/text-fields.md)
22. **An END on a block's first caret (`0..0`) or a START on its last one (`0..length`), a handle dragged there by hand, or `offTheOuterCaret`:** [outer-carets.md](./docs/agents/outer-carets.md)

**The app around it:**

1. **The launcher screen, the disclosure, the how-to, a status line, or system-bar padding:** [launcher-screen.md](./docs/agents/launcher-screen.md)
2. **The pad's window, its buttons, docking, minimising, floating, or the toolbar mask:** [pad-window.md](./docs/agents/pad-window.md)
3. **The Quick Settings tile, the notification, or the pad stepping aside for a dialog or Settings:** [tile-and-notification.md](./docs/agents/tile-and-notification.md)
4. **The accessibility shortcut or its floating button, the service being turned on or off, or a note shown over other apps:** [accessibility-button.md](./docs/agents/accessibility-button.md)
5. **The lock screen, stored settings, a ROM that kills or revokes the service, "not running", or `lifecycle.log`:** [service-lifecycle.md](./docs/agents/service-lifecycle.md)

**Measuring:**

1. **Running or changing `scripts\rig.ps1`, reading the app's log, sending a real touch, or choosing a test page:** [test-rig.md](./docs/agents/test-rig.md)
2. **Creating, booting or repairing an emulator, its lock or its watchdog, the handset, tablet and old-Android profiles, or a newer Chromium on them:** [emulator-profiles.md](./docs/agents/emulator-profiles.md)
3. **Anything on the phone: `.\gradlew phone`, `scripts\pad.ps1`, the Play build beside a debug one, or the service switch in Settings:** [phone-install.md](./docs/agents/phone-install.md)
4. **Running the spike or adding a probe to it:** [spike.md](./docs/agents/spike.md)
5. **What was tried and decided, and which cases are fixed only on the rig:** [project-history.md](./docs/agents/project-history.md)

**New text goes into a topic file, never here.** A new topic gets its line above in the same commit. Every session loads this whole file, so it stays under 40000 characters. A debug marker file (`files/force-...`) is described where it is used: `git grep -n "force-" docs/agents`.

## Filing an issue (for AI agents and humans)

Open issues through the [issue forms](https://github.com/mnaoumov/selection-pad-android/issues/new/choose), not as blank issues.

Filing from the CLI or the API (`gh issue create --body`, or an AI agent filing for you) skips the form, and `gh issue create --template` cannot load an issue form. In that case, open the matching form in [`.github/ISSUE_TEMPLATE/`](https://github.com/mnaoumov/selection-pad-android/tree/HEAD/.github/ISSUE_TEMPLATE), copy every field as a `### <label>` heading in the form's order, and fill in each one. Always state the version you used and your operating system.

## The intended product (decided 2026-08-30)

An **always-on selection pad** — cursor buttons that extend the selection the way a desktop keyboard does
(`Shift+Right`, `Ctrl+Shift+Right`, `Ctrl+Shift+PageDown`, `Ctrl+Shift+End`, and the Left / PageUp / Home
mirrors). It is a **closed loop**: each press reads the current selection, moves it one step, reads again.

**The pad is an accessibility overlay, NOT an `InputMethodService`** — an IME only appears when an editable
field has focus, so it could never show over a browser page. The overlay is a `TYPE_ACCESSIBILITY_OVERLAY`
window added with `WindowManager.addView`, which needs no `SYSTEM_ALERT_WINDOW`, so the pad itself
needs no permission. (the gesture spike named `attachAccessibilityOverlayToDisplay` for this; that API does not work from
an ordinary app — see [spike.md](./docs/agents/spike.md).) **Measured 2026-09-02: a finger press reaches its buttons,
and its presence does not perturb the selection loop at all.**

**The granularity risk is answered (2026-09-02) — see `the pad build's notes` for the measurement.** Chrome hands
over both granularities for free, split by direction of travel: **growing** the selection moves it a whole
word at a time, **shrinking** it moves one character at a time. Neither needs a character of text read. The
open part is now handle *location* outside Chrome: Obsidian's block-width node bounds put the derived
handle nowhere near the real one, and the loop cannot close there.

## Why an AccessibilityService and not a keyboard

An `InputMethodService` reaches its target through `InputConnection`, which exists **only** where an
editable field has focus. A browser page has none, so no IME is ever invoked there — which is why every
existing solution (Gboard's editing pad, SwiftKey, CleverKeys, Hacker's Keyboard) stops at the same
boundary.

The first spike showed `AccessibilityService`'s *selection actions* stop at that **same** boundary. The gesture spike showed
`dispatchGesture` does not: it drives the target app's own selection UI, so the reach becomes "anywhere
the user can already select by touch" rather than "anywhere there is an editable buffer".

## Gotchas that will mislead you if you do not know them

These hold for every change to the app. The measurements behind them are in the topic files.

1. **No return value proves that anything happened.** An advertised action, a `true` from `performAction`, and a gesture's `onCompleted` have all been measured with nothing changed on screen. Check the selection event and a screenshot.
2. **A drag that misses the handle is a touch on the page.** It can collapse the selection or follow a link. When the handle's place is not known, refuse and touch nothing, and say so on the status line.
3. **The app never reads page text.** It asks for lengths, offsets and rectangles only. Keep it so.
4. **Every distance is in dp, scaled by the live density.** A raw pixel measured on one device misses the handle on another.
5. **Offsets are local to the node that announced them, and `from`/`to` are anchor and focus**, not low and high. Offsets from two nodes say nothing next to each other.
6. **Chrome's first answer for a character's rectangle is the node's own box.** Ask again before you believe it or give up, and never cache the refusal.
7. **A pass on the debug target's `TextView` says nothing about page text, and the other way round.** Measure a change on Chrome, with Chrome force-stopped before each run, and run the `TextView` as the control.
8. **Never run `uiautomator dump` with a selection up.** It unbinds the service for about a second, and the pad then cannot see the selection.
9. **The service must never request the accessibility button** (`flagRequestAccessibilityButton`). It turns the whole service off with the button. `ServiceConfigTest` guards it.
10. **Every status line is in `PadStatus`** and says what happened or what to do next.

**The working order is emulator first, handset last.** A change is developed and proven on the rig, and the phone only confirms the finished behaviour. `.\scripts\rig.ps1 go` builds, installs, rebinds the service, opens the debug target and takes a screenshot. `rig.ps1 install` does not build, so run `build` first after an edit. Record what you measured in the topic file, with the date, the device and the browser version.

**Long-pressing a link opens Chrome's link context menu**, not a selection.

**`screencap` returns pure black on `FLAG_SECURE` apps** — Tor Browser is one. The "only a screenshot is
evidence" rule cannot be honoured there, so corroborate with the selection event plus the floating
action-mode window and say which evidence you actually have.

## The no-INTERNET property

`spike/app/src/main/AndroidManifest.xml` declares **no permissions at all**, deliberately, from the
first build. Verify it on any built APK rather than trusting the manifest:

```powershell
& "$env:LOCALAPPDATA\Android\Sdk\build-tools\36.1.0\aapt2.exe" dump permissions <path-to.apk>
```

A package line with nothing under it is the pass condition for the spike. **The app's pass condition is the
package line and `uses-permission: name='android.permission.POST_NOTIFICATIONS'`, and nothing else**
(since 2026-10-30, for the optional notification; see [*Run the app*](./docs/agents/phone-install.md)). INTERNET above all must never appear.
That is the locally built APK. Play's copies of 0.1 to 0.4 also list `com.android.vending.CHECK_LICENSE`, with Play's
automatic protection on (2026-12-03, `play/README.md`), so read the App bundle explorer's list too. The
installer check is off since 2026-12-04, so the next bundle should list `POST_NOTIFICATIONS` alone; that is
not read yet.

## Toolchain

Nothing is installed system-wide; the Gradle wrapper supplies Gradle (pinned by SHA-256 in
`spike/gradle/wrapper/gradle-wrapper.properties`).

| | |
|---|---|
| JDK | Android Studio's JBR — `C:\Program Files\Android\Android Studio\jbr` (21.0.10). **Must be set as `JAVA_HOME`**; there is no JDK on `PATH`. |
| Android SDK | `%LOCALAPPDATA%\Android\Sdk` (already in `ANDROID_HOME`). Platform android-36.1, build-tools 36.1.0 / 37.0.0. |
| Gradle | 9.7.1 via the wrapper |
| AGP | 9.3.2 — **has built-in Kotlin support**, so `org.jetbrains.kotlin.android` must NOT be applied; adding it fails the build with an explicit error. |
| minSdk | **26** (Android 8.0), set by `continueStroke` and `refreshWithExtraData`. Everything newer is gated on `SDK_INT`: screen size and bar insets go through `Compat.kt`, which reads `WindowMetrics` from API 30 and the display and the framework's `status_bar_height` below it; the tile offer and the `POST_NOTIFICATIONS` request are API 33 only. The below-30 paths have run on the `api26` and `api30` rig profiles ([*Old platforms*](./docs/agents/emulator-profiles.md), under [*The test rig*](./docs/agents/test-rig.md)). |

`cmdline-tools` is **not** installed, so there is no `sdkmanager` / `avdmanager`. An AVD is two text
files, which `rig.ps1 avd` prints when it is missing.

## Build

**The app** (repo root):

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat:app:assembleDebug
# -> app\build\outputs\apk\debug\app-debug.apk
```

**The spike** (its own build):

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
Push-Location spike
.\gradlew.bat:app:assembleDebug
Pop-Location
# -> spike\app\build\outputs\apk\debug\app-debug.apk
```

Both produce `app-debug.apk` from a `:app` module, so **check which directory you are in** before
installing — the two APKs have different application ids (`dev.mnaoumov.selectionpad` and
`dev.mnaoumov.asc.spike`) and can be installed side by side.

**The release bundle** is `:app:bundleRelease`, signed with the Play upload key when four
`ascUpload*` Gradle properties (or `ASC_UPLOAD_*` environment variables) name it, and unsigned when
none do. The key and its passwords never enter the repo, which is public; `play/README.md` has the
names, the `keytool` line and the upload order. A partial configuration fails the build by design,
because a bundle signed with nothing is refused by Play loudly while one half-configured is a
mistake that should not reach the Console.

Measured 2026-09-23 with a throwaway key: `apksigner verify` reads the release APK as signed by it,
`jarsigner -verify` accepts the `.aab`, and `aapt2 dump permissions` on the release APK prints the
package line and nothing else — the zero-permission property held for the build that ships, not
only the debug one. (Since 2026-10-30 it lists `POST_NOTIFICATIONS` as well.)

**Nothing in `play/` is generated except the two PNGs**, which `play/graphics/render.ps1` renders
from their SVGs with a headless Chrome and `.gitignore` keeps out. The launcher icon's vector and
`play/graphics/icon.svg` share one geometry and have to be changed together.

## Never touch

`emulator-5554` / the `obsidian_test` and `obsidian_screenshots` AVDs belong to the Obsidian projects'
integration suites, which are worked in other sessions. They are started and stopped by those
suites while this project is working, so their presence in `adb devices` comes and goes — do not
read that churn as anything to do with this project, and never reach for one because it happens to
be the only device attached.

**This project's own emulator is `asc_test` on `emulator-5570`, and `scripts\rig.ps1` talks to that
serial alone.** Everything else needs a serial passed by hand. A physical device is still the right
target for anything about a real ROM's Enhanced Confirmation Mode, real handle geometry, or a real
browser — the rig is for everything else.

**The emulator does not survive a busy machine, and the failure does not look like one.** Measured
2026-09-20 with seven other jobs pinning every core: the guest boots fine, answers `adb shell` three
times, and then stops answering it at all — while its process stays alive and `adb devices` still
reports it. The control is what makes this worth writing down: **the probe was run on a guest with
nothing installed and no accessibility service enabled**, so it is neither this app nor the rebind,
both of which the earlier runs looked like they had caught. `.\scripts\rig.ps1 down` gets out of
that state (it kills by AVD command line and clears the locks a dead emulator leaves); nothing
short of a quieter machine prevents it.
