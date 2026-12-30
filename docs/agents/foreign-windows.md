# Heads-up notifications and the bottom gesture bar

**A heads-up notification is another app's window above the target, and a touch-down on it goes to the
notification.** An upward page swipe starts a quarter of a drop below the band's top: y 361 on the phone,
327 on the rig. That is where heads-ups appear. On the rig an SMS (`adb emu sms send 5551234 <text>`)
puts up a Messages heads-up that the window list reports as `(32,0)-(688,399)`. Measured 2026-10-05 on
the rig with the old build, Chrome, `⇞ page` with a heads-up up: the swipe from (180, 327) pulled the
heads-up open over the page. It scrolled 0, which read as the document's edge, and the corner drag then
selected everything up to row 001. So `foreignWindowAt` walks the window list from the top and returns
the first window under a point whose package is not the target's. The pad and the mask are skipped.
Three things use it:

- **The swipe starts beside it**, just beyond its band-side edge, the same way it starts beside a
  toolbar that covers both columns (`swipeStart`). The swipe's end must still be on the screen.
- **A grab under it refuses with nothing touched** (`uncovered`). The press ends `Obstructed`, and the
  status line says `a notification is in the way`.
- **Every dispatched touch-down checks it again** (`noteForeignWindow`), because a heads-up can arrive
  mid-press. That touch-down is dropped.

Measured with the fix, Chrome force-stopped before each run, an SMS sent 1.5 s before the press:

| press | result |
|---|---|
| `⇞ page` from `charlie` on row ~050, 3 runs | `another app's window Rect(32, 0 - 688, 399) covers (180.0, 329.0); starting the scroll at (180.0, 413.0)`, scrolled 226-250 px, Chrome still in front |
| `→ char` with the END handle at y 379-383, under the heads-up, 2 runs | `Obstructed` in 21-31 ms, 0 gestures |
| the same `→ char` and `← char` once the heads-up had gone | `19 -> 20 -> 19`, 1 gesture each |
| no heads-up: `⇞ page` ×2, `→ char` near the top, the debug target's `char →`, `char ←`, `word →` | unchanged: the swipe from y 327, every step exact |

**The phone confirms both halves (2026-10-11, OnePlus 15, Chrome 154 with the extended-selection flag
Disabled, `en.wikipedia.org/wiki/Text_editor`, four sections expanded and the page scrolled).** The heads-up
was a Clock timer expiring (`am start -a android.intent.action.SET_TIMER --ei
android.intent.extra.alarm.LENGTH <s> --ez android.intent.extra.alarm.SKIP_UI true`). Its `Time's up`
banner stays up while it rings. The window list reported it as `Rect(56, 141 - 1215, 476)`; the item had
guessed y 140-520.

| press | result |
|---|---|
| `⇞ page` from `represented` (`79..90`), banner up | `another app's window Rect(56, 141 - 1215, 476) covers (318.0, 361.5); starting the scroll at (318.0, 500.5)`, scrolled -122 of -153, Chrome still in front, banner not opened; `Moved(90, 0)` in 1.6 s and 2 gestures |
| `→ char` from `software` (`1..9`, the START), handle aimed at (857.5, 456), banner up | `grab: another app's window ... covers (857.5, 456.0) — refusing to touch`, `Obstructed` in 10 ms, 0 gestures, status `a notification is in the way`, selection intact |
| the same `→ char` once the banner had gone | `1 -> 2` in 1 gesture and 0.58 s |

Three things about driving it. `cmd notification post` does not give a heads-up, because the shell's channel has
importance 3 and no banner option. The `SET_TIMER` intent starts an activity, which takes Chrome's focus
and clears the selection, so start the timer first, bring Chrome back, and select after that. The banner also
hides itself after about a minute, so check that it is on screen before a press that is meant to meet it.

**A touch-down in the bottom system-gesture zone is the system's, whatever is drawn there, so no grab
starts in it.** On gesture navigation the zone runs above the navigation bar. The rig's
`mandatorySystemGestures` is `[0,1456][720,1520]`, against a navigation bar of `[0,1472][720,1520]`
(`dumpsys window`). An END on a document's last row hangs its handle at y 1465, under the docked pad and
9 px inside the zone. Measured 2026-10-13 on the rig, Chrome 143, a served page of 40 rows:
`⤓ end`, `← char`, then `⤒ start`. The page could not scroll down, so its scroll did nothing. The held
drag from (308, 1465) straight up then opened Recents, and the launcher came to the front. So
`uncovered` now passes every grab through `HandleLocator.clearOfGestureBar`, which works like
`clearOfToolbar`. The aim moves to 2 dp above the zone when that is within 12 dp of the handle's centre
and below the text line. Otherwise the press ends `InGestureBar` with nothing touched, and the status
line reads "the handle is on the gesture bar — scroll the text higher". As a floor under every caller,
the service drops any touch-down in the zone (`noteForeignWindow`). The zone is
`GestureDispatcher.systemBottomInset`, the deeper of the bottom `systemGestures` and
`mandatorySystemGestures` insets. A held pointer may still MOVE into the zone, as the `⤓ end` corner
drag to y 1496 does, because only the touch-down decides who owns a gesture. Measured 2026-10-14 on the
rig, Chrome 143 force-stopped before each run:

| press | result |
|---|---|
| the repro: `⤓ end`, `← char`, `⤒ start`, 3 runs | `aiming at y 1452.0 instead` each time; `← char` went `20 -> 19` in 1 gesture, and `⤒ start` paged up to the caption, with Chrome still in front |
| `← char` with a hand scroll that put the END's handle at y 1489 | `InGestureBar` in 17 ms, 0 gestures, the selection intact |
| control: the same row at y 1443, just above the zone, `← char`, `→ char` | `9 -> 8 -> 9`, 1 gesture each, the aim unchanged |
| control: the debug target's `TextView` from `bravo`: `→ char`, `← char`, `⇥ word`, `⇟ page`, `← char` | `11 -> 12 -> 11`, `11 -> 19`, `19 -> 30`, `30 -> 29` |

**The phone confirms both halves (2026-10-14, OnePlus 15, Chrome 154).** Chrome announced selections
the old way (`seeded from a fresh selection`), so the extended-selection trial was not active. On
gesture navigation the bottom `mandatorySystemGestures` zone is `[0,2660][1272,2772]`, against a
navigation bar of `[0,2716][1272,2772]`. So the aim is y 2653 (2 dp above), and a handle centre more
than 42 px (12 dp) into the zone refuses. The page was a served page of one-line `<p>Row 0NN has alpha
bravo here</p>` rows (20 px, `margin: 0 40px`, `padding-top: 300px`). Long-press `bravo` (`18..23`),
then a hand drag (`input motionevent`) that parks the row's box at the depth shown. A finger move of
522 px scrolled 483. Do not run `uiautomator dump` with a selection up: after one, the next press said
"the pad cannot see a selection" while Chrome still showed it. Read the bounds before long-pressing.
A dump with NO selection up can break the long-press too. On 2026-10-14, after two dumps of Wikipedia's
`Text_editor`, five long-presses in a row selected nothing and announced nothing, while taps still
reached the page. A Chrome force-stop and reload ended it.

| press | result |
|---|---|
| `← char`, row at `2549..2636` (handle at y 2685), 2 runs | `grab: (944.5, 2685.0) is in the bottom gesture zone (from y 2660) — aiming at y 2653.0 instead`, `23 -> 22` in 1 gesture and 0.67 s |
| `→ char` back | the same aim, `22 -> 23` in 1 gesture |
| `⇞ page` | the same aim, then the swipe from (318, 361.5) and the held drag, crossed the anchor, now the START |
| `⤒ start`, row at `2549..2633` (handle at y 2682) | the same aim, 2 pages to the document's start, `Moved(22, 0)` in 3.5 s and 4 gestures |
| `← char`, `⇞ page`, `⤒ start`, row at `..2671` (handle at y 2720) | `the handle at (941.5, 2720.0) is too deep in the bottom gesture zone (from y 2660) — refusing to touch`, `InGestureBar` in 12-18 ms, 0 gestures; the status line read `the handle is on the gesture bar — scroll the text higher` |

After every press Chrome was still the focused window. Recents and Home never opened.
