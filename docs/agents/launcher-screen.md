# The launcher screen, the disclosure, and every status line

**The full disclosure is the consent step only, not every visit (owner, 2026-11-11).** Play asks for it
before the access is granted, so the launcher opens on it until the user agrees, which records
`PadSettings.consentGiven`, or the service is already on (`Disclosure.screen`). After that it opens on
its normal screen (title **Selection Pad**), whose **Accessibility disclosure** button shows the same
text in a dialog. With consent and the service off, a row says so and opens Accessibility settings
(the switched-off row takes its place once the service has run). The text was cut to fit one screen,
and with no pad on screen the launcher keeps no clearance for it, so the consent step does not
scroll. The fit line says so: `disclosure fit (consent step): ... content 1245 px in a 1361 px
viewport (scrolls=false)` on the rig on 2026-11-12, after `pm clear` with the service off. `I
understand` then logged `launcher: consent recorded`, and Back from Settings logged `showing the normal
screen` with the off row. With the service enabled, the normal screen showed again, with the link above
**Privacy policy**. The dialog itself was not opened on the rig: the guest's system server restarted
under the machine's load before the tap, and the emulator then died. To see the consent step again,
clear the app's storage with the service off.

**The phone confirms all three (2026-11-15, OnePlus 15, a debug build carrying `5bc4e99`, so the consent
step and the dialog's step-aside).** With the service off and `pm clear`, the launcher logged `showing the consent step` and
`disclosure fit (consent step): ... content 1862 px in a 2575 px viewport (scrolls=false)`, and the
screenshot showed the whole text and its three buttons on one screen. That is in portrait. In landscape the
same step logged `content 1614 px in a 1075 px viewport (scrolls=true)`: no text of that length fits a
1272 px tall window, so the one-screen fit is a portrait property. `I understand` logged `launcher: consent
recorded` and opened `AccessibilitySettingsActivity`. Back logged `showing the normal screen`, titled
**Selection Pad**, with the "Selection Pad is off" row and its `Open Accessibility settings` button. With
the service on, **Accessibility disclosure** logged `launcher: showing the disclosure on request` and
`aside: hiding the pad for the disclosure dialog`, and the dialog showed the full text with OK clear. OK
logged `aside: done with the disclosure dialog` and `lock: showing the pad`. One defect showed on the way: when
the service connects while the normal screen is in front, the screen does not add the docked pad's clearance
until it resumes again, so its last buttons stay under the pad and cannot be scrolled out.

**The screen now follows the pad while it is in front (2026-11-16).** The clearance was applied only in
`onResume`, so **Show the pad**, the tile, the notification, a service connect, `⇅` and `–` all left the
screen padded for the pad as it was before (on the phone, `content 2602 px in a 2575 px viewport` with the pad
docked). `MainActivity.applyContentEdges` now re-pads from the live `onToggled` hook too, and `Pad`'s relayout
(edge flip, minimise) calls that hook. It logs `launcher: content padded <top> px at the top, <bottom> px at the
bottom` when the padding changes. Measured on the OnePlus 15 with the debug build of `82a13d8`, the launcher
in front throughout and no resume between steps: **Show the pad** from a hidden pad, then two swipes, left all
five last buttons clear above the docked pad. `⇅` moved the clearance to the top, and the title sat below the
pad. `pad.ps1 off` then `on`, which is the service-connect trigger, kept the buttons clear. `–` left them clear
beside the `▲ pad` handle. The rig could not run it: under a guest load average of 20-47, SystemUI never
dropped its keyguard, so the pad stayed hidden as locked. The phone's logcat had been flow-controlled
([*The test rig*](./test-rig.md)), so the evidence here is the screenshots, not the log line.

**The pad steps aside while the disclosure dialog is up (2026-11-15).** On the OnePlus 15 the docked
pad drew over the dialog's last line and its OK button, so the dialog could be closed only with Back.
`MainActivity.showDisclosure` now calls `stepAside("the disclosure dialog")` before showing it and
`comeBack()` from its dismiss listener, so OK, Back, a tap outside and the screen ending all bring the
pad back (`onDestroy` dismisses a dialog still up). Like the add-tile and share-sheet step-asides, it
never writes `padVisible`. Measured 2026-11-15 on the rig, the pad docked at the bottom, consent given:
a tap on **Accessibility disclosure** logged `aside: hiding the pad for the disclosure dialog`, and the
screenshot showed the whole text and OK clear, with no pad. OK, Back and a tap outside each logged
`aside: done with the disclosure dialog`, then `lock: showing the pad`, and the pad was docked again.
The share sheet's step-aside was unchanged.

**The phone confirms it (2026-11-15, OnePlus 15, the debug build of `5bc4e99`).** With the pad docked at
the bottom and consent given, the normal screen was scrolled so **Accessibility disclosure** sat above the
pad, and a tap on it logged `aside: hiding the pad for the disclosure dialog`. The screenshot showed the
whole text down to "...stops it completely." with OK clear, and no pad on screen. OK, Back and a tap below
the dialog each logged `aside: done with the disclosure dialog`, then `lock: showing the pad`, and the pad
was docked again.

**The normal screen opens with a how-to above the switches (2026-12-02), because two of three closed testers
could not tell what the buttons did.** It says to long-press a word in another app, what each button group
does, and that the pad's top-left corner says what to do next. It stays open until **Got it**
(`PadSettings.guideDismissed`), and then **How to use the pad** opens it again. Below Android 36.1 it also
warns, before the first failure, that a Chromium browser can hide the selection, with a button to
`FlagHelpActivity`. That button names the default browser when its flags page is in `BrowserFlags`, else
the first installed one that is (`BrowserFlags.forLauncher`), so it never names Firefox, which has no such
flag. The launcher logs `how-to fit: ...`, whose "clear of the pad" figure uses the 240 dp clearance, not the
pad's real 160 dp. Measured 2026-12-02 at 360 dp: on the rig (API 37, so no browser hint) the how-to and its
**Got it** ended at y 1060, above the pad at 1152, with no scrolling. On `api30` the text and **Steps for
Chrome** ended just above the pad, and **Got it** came clear with a short scroll. A tap on **Steps for
Chrome** opened the steps with the pad aside. **Got it** logged `the how-to is put away`, and **How to
use the pad** logged `the how-to is open`.

**The phone confirms the how-to and the status lines (2026-12-29, OnePlus 15, Android 37, Chrome 159, a debug build of
`ff9a9c4`).** The how-to and **Got it** end at about y 1712, clear of the docked pad (y 2180) with no scrolling. **Got it** put it away, it
stayed away after `run-as ... kill -9`, and **How to use the pad** opened it again. The browser hint did not show, as it must not
from Android 36.1. In Chrome every status line fitted whole beside the header's buttons: `moved 5 characters forward`,
`moving the start`, `moved into the next piece of text`, `moved one character — this word's edge isn't known yet` and, with
`force-no-announcements`, `Chrome keeps its selection to itself — drag its own handles by hand`, each in 1 to 3 lines.

**Every status line is in `PadStatus`, and each one says what happened or what to do next, never only that
something is wrong (2026-12-02).** A tester read every line as an error. `PadStatusTest` fails a line
that says `lost`, `can't see`, `won't`, `couldn't` or `block`. A fresh pad reads `long-press text, then use the
buttons` instead of `Selection Pad`, and a move reads `moved 7 characters forward` instead of
`moved 12 → 19`. The offsets are still in the log. Status texts quoted in measurements before that date are
the old wording.
**A `Privacy policy` button sits under those two (2026-11-09)**, because Play's privacy-policy form says the policy must be linked "on your store listing and within your app". It opens `play/privacy-policy.md` on GitHub with a VIEW intent, so the app still asks for no INTERNET permission (`aapt2 dump permissions` on the debug build listed only `POST_NOTIFICATIONS`). Where no app can open links, a toast shows the URL. Measured on the rig on 2026-11-10: on the launcher screen, scrolled so the button sat at y 168..264, a tap logged `START u0 {act=android.intent.action.VIEW dat=https://github.com/...} ... from uid 10232 (dev.mnaoumov.selectionpad)`. Chrome's `IntentDispatcher` handed it to `ChromeTabbedActivity`, which became the top resumed activity with `capturedLink=https://github.com/mnaoumov/selection-pad-android/blob/main/play/privacy-policy.md`, and the omnibox read `github.com/mnao…`. **The phone confirms it (2026-11-11, OnePlus 15, the Play internal-test build, `versionCode` 1).** With the launcher screen scrolled so the button sat at about y 1241, clear of the docked pad, a tap logged `START u0 {act=android.intent.action.VIEW dat=https://github.com/... cmp=com.android.chrome/com.google.android.apps.chrome.IntentDispatcher} ... from uid 10585 (dev.mnaoumov.selectionpad)` with `capturedLink=https://github.com/mnaoumov/selection-pad-android/blob/main/play/privacy-policy.md`. `ChromeTabbedActivity` took the focus, and the screenshot showed the file loaded in GitHub's Preview tab, under the heading `Selection Pad — Privacy Policy`. Back returned the focus to `MainActivity`.

**Every screen is edge to edge, because the app targets API 36, so each one pads itself clear of the
bars (`SystemBars`).** On the OnePlus 15 (2026-10-30) the disclosure opened with its title and first
lines behind the framework action bar. That bar no longer pushes content down, and nothing scrolled the
lines back out. On the `handset` profile the bar was at y 135..228 and the title at 96..199. Both
activities now drop the action bar, because the disclosure has its own title. Each one pads its
`ScrollView` by `systemBars | displayCutout`, and a `ScrollView` clips to its padding, so no line is
drawn under a bar mid-scroll either. The launcher logs the check on every resume, as
`disclosure fit: first line at y 180 against a top bar of 84 (clear=true), last view at y 1848
scrolled to the end, in a 2772 px window with a bottom bar of 84 (clear=true)` on the `handset`
profile. Read that line rather than a screenshot. The status-bar icons follow the theme's day or night
mode, because the bar now sits on the window's own background.

**The phone confirms it (2026-11-09, OnePlus 15, the debug build of `3ab6340`).** The launcher logged
`disclosure fit: first line at y 237 against a top bar of 141 (clear=true), last view at y 1876
scrolled to the end, in a 2772 px window with a bottom bar of 56 (clear=true)`. The screenshot at the
top showed "Before you turn this on" as the first thing below the status bar, with no app bar. Mid-scroll,
the text was cut off at the status bar's bottom edge, and none of it was drawn under the bar. At the end,
the last button (`How to do this on my phone`) ended at about y 1860. The 240 dp kept clear for the docked
pad left about 860 px of empty background between it and the gesture bar. The app logged nothing until a
fresh process was started (`pad.ps1 off`, `am force-stop`, `pad.ps1 on`). That is the OxygenOS logd
flow-control gotcha under [*The test rig*](./test-rig.md).

**The header's `⚙ app` opens the launcher screen, where the settings are (owner, 2026-10-31).** Until then
that screen was reachable only from the launcher icon. The service starts `MainActivity` with
`FLAG_ACTIVITY_NEW_TASK or FLAG_ACTIVITY_CLEAR_TASK`, because a bound accessibility service is exempt from the
background-activity-launch limits. The pad stays as it is, because that screen keeps 240 dp clear at the
docked pad's edge. `CLEAR_TASK` is needed because `NEW_TASK` alone brought the app's existing task forward and
pushed the screen on top of it. Measured on the rig on 2026-11-01, `⚙ app` pressed over Chrome opened the
screen on top of the debug target left in the app's task, and Back then went to that target, not to Chrome.
With `CLEAR_TASK`, 3 runs of 3 opened a fresh `MainActivity` in its own task, and Back returned to Chrome with
the pad still docked. The flag also destroys the debug target, because it lives in the app's own task, so a
selection there does not survive the trip. **Chrome clears its own selection when it goes to the background**,
so after Back the pad says `select some text first`. A fresh long-press then stepped `22 -> 23 -> 22`, 1
gesture each. The header still fits on the rig's 720 px: `⚙ app` is a 96 px button at x 320, and the status
line keeps x 16..210. The floating pad's header carries it too.

**The phone confirms it (2026-11-11, OnePlus 15, the Play internal-test build, `versionCode` 1, Chrome on
`en.wikipedia.org/wiki/Text_editor`, the old announcement in effect).** The docked header showed `▤ menu on`,
`⚙ app`, `⇅ to top`, `– min` and `✕` on one row, with `Selection Pad` readable beside them. In 3 runs of 3,
`⚙ app` pressed over Chrome logged `pad: opening the app`, and `MainActivity` took the focus with no toast,
so OxygenOS lets the accessibility service start it. Back returned the focus to Chrome, with the pad still
docked. A fresh long-press on `interactive` then seeded `4..15`, and `→ char` and `← char` went `15 -> 16 -> 15`,
1 gesture each, 0.56-0.72 s.
