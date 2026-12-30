# Handles in the side gesture zones

**A handle at the screen's side margin sits inside the system's edge-gesture zone, and only stock
Android lets the grab through.** A START on a line's first character is drawn beyond the caret: on
the phone, with Wikipedia's 16 dp margin, at x 0..56. Gesture navigation claims a 105 px (30 dp)
zone on each side, on the phone and on the `handset` profile alike (`dumpsys window`, `type=systemGestures`).
On stock Android that does not matter, because Chrome excludes its handles from the back gesture:
with the START at the margin, `mSystemGestureExclusion` read `(0,1788,94,1865)`, the handle itself.
Measured 2026-10-05 on the `handset` profile against a served page with a 16 px body margin: from `Source`
(`0..6`, after `⇄ swap`), every grab at x 24.5 or 55.5 landed. `char →` went `0 -> 1`, `char ←` `1 -> 0`,
1 gesture each, and `⤒ start` crossed into the paragraph above, 3 runs of 3. OxygenOS does not
honour the exclusion, it seems: the same grab on the phone announced nothing. It runs an edge gesture
of its own. `dumpsys input` lists an `edge-swipe` spy monitor and `gesture_displayid_0` regions
`[0,141]-[84,2772]` on the left, and `[1188,141]-[1272,278]` plus `[1188,548]-[1272,2772]` on the right.
`gesture_mistouch_prevention_side_enable=1` is set too. A handle drawn at x 0..56 has no pixel
outside 84, and Chrome's touch target ends at the drawn circle, so no aim inside the handle can avoid
the strip. No aim can, but the stroke's first move can: one that rises past the slop gets through
(*So every stroke that touches down in a side zone rises straight up first*, below). The pad also does
three things:

- **Every handle touch-down in a side zone is logged** (`the touch-down at (24.5, 2061.0) is in a
  side gesture zone (left 105 px, right 105 px)`). The zone is read from the service's
  `WindowMetrics` (`WindowInsets.Type.systemGestures()`), so it is empty on three-button navigation.
  The OxygenOS strip is narrower than the AOSP zone, so the check flags a little more than OxygenOS takes.
- **The grab is still made**, because stock Android takes it. Refusing every margin grab would break
  the case measured working above.
- **Only one unanswered touch-down per press.** A swallowed grab announces nothing, so the press used
  to escalate twelve drags from the same pixel, reaching inward up to 630 px. From the left edge that
  is the back gesture's own shape. Now, once a zone touch-down has been followed by no announcement,
  every later touch-down in a zone is dropped (`went unanswered — not touching`). The press then ends
  with the edge message (`the screen edge took the touch — drag this handle inward by hand once`) on the status line, instead of `lost the handle`
  or `didn't move`. A dropped drag now reports itself not completed, and every grab asks first (below),
  so the press stops at the first unanswered touch-down instead of waiting out its tries.

**`adb shell run-as dev.mnaoumov.selectionpad touch files/force-swallow-edge-zone`, then `rig.ps1 rebind`,
drops every handle touch-down in a side zone** on a debuggable build, which is how the rig reproduces
the phone. `rm` it and rebind to undo. With it, on the same page, `char →` from the margin logged
`debug: swallowed it`, then (before the stop-at-once change below) 13 dropped touch-downs, ended `HandleLost` in 3.1 s, and showed the
edge message with the selection intact. A mid-line START (`code`, `7..11`) logged no zone and stepped
`7 -> 8 -> 7`.

**The phone confirms it, at both margins (2026-10-10, OnePlus 15, Chrome 154 with the extended-selection
flag Disabled, `en.wikipedia.org/wiki/Text_editor`).** `mSystemGestureExclusion` read `SkRegion()` with the
START at the margin, so Chrome's exclusion is not there at all, or not where `dumpsys` shows it.

- **`→ char` on a START at the left margin** (`allows`, `6..12`, after `⇄ swap`). The press logged `the
  touch-down at (24.5, 1485.0) is in a side gesture zone`, the held grab announced nothing, and the next
  twelve tries logged `went unanswered — not touching`. It ended `HandleLost` in 3.5 s with the edge
  message, the selection intact and Chrome still in front, 3 runs of 3. The first grab never landed.
- **`⤒ start` on a START at the left margin** (`simple`, `25..31`, page scrolled). The scroll ran first
  (294 px), then the corner drag's one touch-down at (24.5, 1999.0) was flagged and announced nothing.
  The press ended `Moved(25, 25)` in 2.2 s with the edge message and the selection intact. The scroll
  still happens before the handle is found unreachable. From the page's top, `⤒ start` used to set off
  pull-to-refresh instead, which reloaded the page; it no longer swipes there ([*Page, start and end*](./document-ends.md)).
- **`→ char` on an END at the right margin** (`is`, `99..101`, its caret at x 1190). The handle is drawn
  at about x 1195..1268, all of it inside OxygenOS's right strip. The grab at (1221.5, 1810.0) was flagged
  and announced nothing, and the press ended with the edge message, selection intact, 3 runs of 3. It took
  2.0 s and 7 gestures. Those were one touch-down, then six held snap-through pushes on a pointer Chrome
  never saw. An END whose aim stayed just short of the zone (x 1161.5, `since`) stepped `80 -> 81` across
  the wrap in 1 gesture.

**So a press that a zone has swallowed stops at once, and once the ROM is known to swallow, a press
whose handle is in a zone touches nothing at all.** Every grab, and every page step's swipe, passes
through `SelectionDriver.uncovered` first, which asks `edgeZoneSwallows`. That is true for an aim in a
side zone when this press's zone touch-down went unanswered, or when the service has learned that this
ROM swallows them (`edgeZoneSwallowsHere`). The press then ends `InEdgeZone` with the edge message and
nothing touched. A held pointer whose zone grab went unanswered refuses `moveHeld` and lifts, so no
snap-through push follows. The verdict is learned from the first zone touch-down of a service
connection: `true` when it went unanswered and the press got nowhere, `false` when it was answered. It
is not kept across a rebind, because "unanswered" can also be a grab that simply missed, and a wrong
`true` would refuse every margin grab after it. For the same reason a press whose aim was a one-line box's
average (`HandleLocator.aimedByAverage`) never teaches `true`: on 2026-10-13 a cold Chromium `<p>`'s END
placed by its block box at x 706, 186 px right of the handle, went unanswered on stock Android, and every
margin grab after it was refused. Under the refusal marker that miss now logs `not learning from this
press`, and the next press grabs again. A miss whose aim was measured still teaches it, and the swallow
marker's left-margin `→ char` still ended `InEdgeZone` and then refused the next one with 0 gestures. So the first margin press of a connection on a
swallowing ROM still pays one touch, and a first page step still pays its scroll. Every later one pays
neither. Measured 2026-10-12 on the rig with the marker below (Chrome 143, a served page of one-line
rows with a 16 px body margin, 60 px zones), a rebind before each run, 3 runs of 3 each:

| press | before | after |
|---|---|---|
| `→ char`, START at the left margin (`code` → `⇄ swap` → `⇤ word` to `0..11`) | `HandleLost` in 3.1 s, 13 "gestures" | `InEdgeZone` in 23-39 ms (the one dropped grab); the next press 8-19 ms, 0 gestures |
| `← char` then `→ char`, END at the right margin (`is`, `24..26`) | not measured | `InEdgeZone` in 28-33 ms, then 10-13 ms with 0 gestures |
| `⇞ page` ×2 then `⤒ start`, START at the left margin, page scrolled | not measured | the first scrolled 346-358 px and ended `Moved(0, 0)` with the edge message in ~2.0 s; the second `⇞ page` and the `⤒ start` ended `InEdgeZone` in 11-17 ms, 0 gestures, no scroll |
| controls, no marker: the same presses | as before | `0 -> 1 -> 0 -> 1` at the left margin and `26 -> 25 -> 26` at the right, 1 gesture each; `⇞ page` crossed into the row above, then `0 -> 1 -> 0`; `a touch-down there was answered` |

The marker drops the grab without dispatching it, so the rig cannot show the phone's own shape: a grab
that IS dispatched and that Chrome never sees. There the held pointer's next push is refused
(`the grab in a side gesture zone went unanswered — lifting rather than pushing on`).

**The phone confirms the stop, the refusal and the controls (2026-10-14, OnePlus 15, Chrome 154,
`en.wikipedia.org/wiki/Text_editor`, the service re-enabled before each case so the verdict was fresh).**
Chrome announced selections the old way (`seeded from a fresh selection`), so the extended-selection trial
was not active.

| press | result |
|---|---|
| `→ char`, START at the left margin (`allows`, `6..12`, after `⇄ swap`) | grab at (24.5, 1485) flagged, announced nothing, then `refusing to touch`: `InEdgeZone` in 523 ms, 1 gesture (was 3.5 s and 13 "gestures"); the next `→ char` `InEdgeZone` in 17 ms, 0 gestures |
| the page scrolled 291 px by hand, then `⤒ start` and `⇞ page` on that START | `InEdgeZone` in 14 ms and 8 ms, 0 gestures, the page did not move, the selection intact |
| `← char`, END at the right margin (`for`, `49..52`, caret 1218) | grab at (1249.5, 2111), an inward horizontal move, announced nothing: `InEdgeZone` in 510 ms, 1 gesture; the next one 17 ms, 0 gestures |
| controls, after the ROM was learned to swallow: `features` (`18..26`) mid-line, END `→ char`, `← char`, then START `→ char`, `← char` | `26 -> 27 -> 26`, `18 -> 19 -> 18`, 1 gesture each, 0.56-0.74 s |

**OxygenOS's strip does not swallow every touch-down in it: one whose first move is vertical gets
through.** With a fresh verdict, `→ char` from the same `for` crosses the wrap, and its grab at the same
(1249.5, 2111) went straight down first. The press logged `a touch-down there was answered` and
`Moved(52, 53)` in 1.1 s and 2 gestures, and the service learned `false`. The `← char` above, from the
same pixel but moving inward along the row, was swallowed. So the strip judges the stroke, not only the
touch-down, and a verdict learned from a vertical grab says nothing about a horizontal one.

**So every stroke that touches down in a side zone rises straight up first, past the touch slop, and
OxygenOS then hands it to Chrome.** Measured 2026-10-14 on the phone with hand drags
(`input motionevent`) on a served page of one-line rows (`body{margin:0 16px; padding-top:300px;
font:20px sans-serif}`, odd rows `text-align:right`), judged by screenshot, from the same handle pixel
each time:

| first move, then 44-50 px inward | END at the right margin, (1249, 1879) | START at the left margin, (25, 1695) |
|---|---|---|
| none | swallowed, 2 of 2 | swallowed, 2 of 2 |
| up 20 px (inside the 28 px slop) | swallowed | swallowed |
| up 30, 40 or 95 px | one character, each | one character (40 px) |
| down 40 px | answered, but onto the next row | not tried |

`AscAccessibilityService.edgeLead` puts the rise into the held grab (`HeldPointer.grab`) and the
released drag: the touch slop plus 4 dp (42 px on the phone, 24 on the rig), up, because the handle
hangs below its line and a drop changes row. A first move that is already mostly vertical and past it,
a row change, gets none. The log says `rising 42.0 px first`. So every zone touch-down now has the
same first move, and the per-connection verdict is learned from the one stroke shape the pad makes.
Pad presses, same sitting, service rebound before each run:

| press | old build | new build |
|---|---|---|
| served page, END at the right margin (`here`, `23..27`): `← char` ×2 | `InEdgeZone` in 510 ms, then 12 ms with 0 gestures | `27 -> 26 -> 27 -> 26`, 1 gesture each, 0.58-0.74 s; `⇤ word` `27 -> 24` (the floor), `⇥ word` `24 -> 27`; 3 runs |
| served page, START at the left margin (`has`, `⇄ swap`, `⇤ word` ×2 to `0..10`): `→ char`, `← char`, `→ char`, `⇤ word` | `0 -> 1 -> 0 -> 1`, 3 runs of 3 | `0 -> 1 -> 0 -> 1`, then `1 -> 0`, 1 gesture each, 2 runs of 2 |
| Wikipedia `Text_editor`, START at the left margin (`allows`, `6..12`, `⇄ swap`): `→ char` ×2 | `InEdgeZone` in 500-528 ms, then 6-18 ms with 0 gestures, 2 runs of 2 | `6 -> 7 -> 6 -> 7`, 1 gesture each, 0.58-0.70 s, 2 runs of 2 |

So the left strip is not consistent. On the served page it let the old build's 45 px grab through (and
swallowed the faster hand drag), and on Wikipedia it swallowed the old 31 px grab. With the rise, both
pages answer. The rig's stock Android takes either shape, and nothing there changed: the same served
page at both margins (`27 -> 26 -> 27 -> 26`, `0 -> 1 -> 0 -> 1`, `rising 24.0 px first`), 2 runs of 2,
and the debug target's `TextView` (`11 -> 12 -> 11`, `11 -> 19`, a START swapped onto `alpha` at x 14
`0 -> 1 -> 0 -> 1`).

**The `lifting rather than pushing on` branch fired once on the phone, and on an ambiguous press.** After
that crossing the END sat on 53, the first caret of `editing` at the left margin, under the pad. The next
`→ char` grabbed at (87.5, 2206) after the 110 ms pass-through wait, announced nothing, and logged
`held: the grab in a side gesture zone went unanswered — lifting rather than pushing on`. It ended
`InEdgeZone` in 660 ms and 2 gestures instead of six pushes. But a grow from a word's start is silent on
Chrome anyway (the left-margin silent-grow defect), so whether OxygenOS swallowed that grab is not known.
The right-margin `→ char` that the branch was written for, a same-row step from an END in the strip, was
not found on this page.

**A silent zone touch-down is answered when the toolbar went down, because the target app takes it
down only for a drag it is following.** Silence alone does not say the ROM took the touch. Chrome holds
an edge on a word's START until the finger passes the word's middle, so a grab or a short grow from
there is silent on stock Android too. Measured 2026-10-13 on the rig (Chrome 143, the served
`As source code is text, editors have features for it.`, which wraps after `features`): with the END on
46, line 2's first caret, aimed at x 50 inside the 60 px left zone, `→ char` was refused as swallowed
(`InEdgeZone` in 785 ms, 2 gestures). The connection learned `true`, and every margin press after it was
refused in 17-19 ms. `⇥ word` from `features` did the same after its row change, 2 runs of 2. A
touch-down the ROM swallows never reaches the app, so its toolbar stays up. So the service records
whether the toolbar was up at a zone touch-down, and looks again when the grab completes, when a
released drag lifts, and before the held pointer is pushed (`noteToolbarAfterEdgeDown`). A toolbar that
was up and is gone means the app is following the pointer. The touch-down then counts as answered: the
pushes go on, later tries in the press are made, and the verdict learned is `false`. A touch-down
straight after another drag finds the toolbar still down from that one, which says nothing, so a zone
touch-down first waits up to 900 ms for the toolbar to come back (`awaitToolbarBeforeEdgeDown`). The
row change's lift needed 75 ms. Measured 2026-10-14 on the rig, Chrome force-stopped before each run:

| press | before | after |
|---|---|---|
| `→ char` ×2, `← char`, `→ char` from `features`, 3 runs | `45 -> 46`, then `InEdgeZone`, then refused | `45 -> 46 -> 47 -> 46 -> 47`; the grab at x 50 logged `the app took its toolbar down`, then one snap-through push, 3 gestures, ~1.07 s |
| `⇥ word`, `← char`, `→ char` from `features`, 2 runs | `InEdgeZone` in 1.33 s, then refused | `45 -> 49` (`for`) in 1.9 s and 4 gestures, grow try 1 silent and answered, try 2 landed; then `49 -> 48 -> 49` |
| the swallow marker, `→ char` ×2 from `features` | `InEdgeZone`, then refused with 0 gestures | the same: a grab that is not dispatched leaves the toolbar up |
| control: the debug target's `TextView`, `bravo` and a START swapped onto `alpha` at x 14 in the zone | `11 -> 12 -> 11`, `11 -> 19`; `0 -> 1 -> 0 -> 1` | the same |

The rig cannot show the phone's own shape: a grab that IS dispatched and that OxygenOS's strip takes.
Whether Chrome keeps its toolbar up then, which is what the check relies on, needs the phone.

**The phone confirms the fix, and it settles the ambiguous press above (2026-10-14, OnePlus 15,
Chrome 154.0.8037.127, `en.wikipedia.org/wiki/Text_editor`).** Chrome announced selections the old way
(`seeded from a fresh selection`), so the extended-selection trial was not active. Long-press `for`
(`49..52`) at the end of `… specifically intended for`, then `→ char` across the wrap onto 53, the
first caret of `editing` at the left margin, then `→ char` again. The service was rebound before each
run. A rebind drops the pad's view of the selection, so it cannot be done between the two presses, and
the crossing's own zone grab (`toolbar is still up`, then answered by the move) teaches the verdict
`false` first. That does not matter here: an unanswered zone touch-down in the press itself ends the
press whatever the verdict is.

| press, 3 runs of 3 | result |
|---|---|
| `→ char` from `for` | `52 -> 53` in 2 gestures, 1.10-1.14 s |
| `→ char` from 53 | grab at (87.5, 1534) `rising 42.0 px first`, then `the app took its toolbar down after the zone touch-down, so it is following the pointer — the silence is its own`; the grab and the first push were silent, the second push landed on 60, and the walk back reached 54: `Moved(53, 54)` in 4 gestures and 1.30-1.35 s; the screenshot showed `for e` selected |

Before the fix this press lifted after its silent grab and ended `InEdgeZone` (the `lifting rather than
pushing on` entry above). Its silence was Chrome's own hold on a word's start, not OxygenOS.

**No phone case is known in which the swallow guard fires.** With a fresh verdict before each run, the
item's two other cases were answered, 2 runs of 2 each. The END at the right margin (`for`), `← char` ×2
went `52 -> 51 -> 50`, 1 gesture each and 0.59 s. The START at the left margin (`allows` after `⇄ swap`)
went `→ char`, `← char` `6 -> 7 -> 6`, 1 gesture each and 0.57-0.73 s. Every one of those zone grabs
rose 42 px first (*every stroke that touches down in a side zone rises straight up first*), and none
logged `toolbar is still up` or ended `InEdgeZone`. So whether Chrome keeps its toolbar up for a touch
that OxygenOS takes is still unmeasured, and the guard is shown only by the rig's
`force-swallow-edge-zone` marker.

**So nothing about the edge zone is remembered across presses any more (2026-11-12).** The
per-connection verdict above (`edgeZoneSwallowsHere`) was written before the rise, and since the rise
no phone case is known in which OxygenOS takes a zone stroke. So a learned `true` could only be a grab
that missed, and it then refused every margin press until a rebind. On the OnePlus 15 (2026-11-10,
Chrome, `exler.es/blog`) a selection starting at the left text margin (`10.11.2026 17:00`) could not
have its START moved at all, and the status line blamed the edge zone. Now `edgeZoneSwallows` is true
only when THIS press's zone touch-down went unanswered: the press stops there, as before, and the next
press tries again. On a ROM that really swallows, each margin press pays its one touch-down (about
0.5 s) instead of 0 gestures. The connection's finding is still logged (`side gesture zones: a
touch-down there was answered|went unanswered`), and the 0-gesture rows in the tables above describe
the old build.

**The status line now fits the header and says what to do.** It was 12 sp with `WRAP_CONTENT` height,
and a three-line status was cut off: on the phone it read `the handle is in the screen edge's swipe`,
with `zone` gone. It now takes the header row's height (the buttons set it) and shrinks its text to
fit, from 12 down to 8 sp (`STATUS_MIN_SP`). The edge message is now `the screen edge took the touch —
drag this handle inward by hand once`, because a hand drag is what gets the pad going again.

Measured 2026-11-12 on the rig, the debug target's `alpha bravo charlie delta echo`, the START swapped
onto offset 0 (grabbed at x 14, inside the 60 px left zone):

| run | result |
|---|---|
| swallow marker on, `→ char` ×2 | each press: one dropped touch-down, then `InEdgeZone` in 67-106 ms with 1 gesture. The second press tried again rather than being refused with 0 gestures. The screenshot showed the whole edge message in 4 lines inside the header, beside `menu on` |
| no marker, `→ char`, `← char`, `→ char`, `← char` | `0 -> 1 -> 0 -> 1 -> 0`, 1 gesture each, 0.9-1.5 s, each zone grab `answered` |

**The phone confirms it (2026-11-15, OnePlus 15, the debug build of `af59684`, which carries the change,
Chrome on `exler.es/blog`, the old announcement in effect).** The date line of the original report had
scrolled off the blog, so the measurements used a body line that starts at the same 56 px text margin.
Long-press `купить` (`242..248`, the line's first word), then `⇄ swap`. The START is drawn at the left
margin and grabbed at x 38.5, inside the 105 px zone:

| run | result |
|---|---|
| no marker, `→ char` ×2 | `242 -> 243 -> 244`, 1 gesture each, 592 and 536 ms; each grab `rising 42.0 px first` and `answered` |
| swallow marker on, `→ char` ×2 | each press: `debug: swallowed it`, then `InEdgeZone` in 17 and 21 ms with 1 gesture. The second press tried again and was not refused with 0 gestures. The screenshot showed the whole edge message in 3 lines in the header, beside `menu on`, with nothing cut off |
