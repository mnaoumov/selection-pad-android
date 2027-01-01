# The floating toolbar, handle windows, and our own overlay over the handle

**A grab under the floating toolbar presses a toolbar BUTTON, which is worse than a miss: it acts.**
Near the top of the viewport Chrome puts the toolbar below the selection, over the handle. The mask
cannot help, because it must not take touches. Measured on the rig against a served paragraph on the
first lines of the page: a `word →` grab landed on **Select all**, and the pad read the whole-page
selection as `Moved(12 -> 24)`; another opened the overflow menu. A touch goes to the window that owns
the pixel of the down, and the toolbar does not always cover the whole handle. After a long-press on
line 1 the toolbar's touchable region was `(32,431)-(515,527)`, the line bottom 409..415 and the aim
437, so the handle's top band was bare. `HandleLocator.clearOfToolbar` moves the aim to just outside
the toolbar's nearer edge (2 dp), when that stays within 12 dp of the handle's centre and below the
text line. Otherwise it returns null, and the press ends `HandleCovered` with nothing touched.
Measured 2026-09-24, Chrome force-stopped each time, all three of the original repros:

| selection | toolbar top | aim | outcome |
|---|---|---|---|
| `reader`, line 1 | 431 | 437 -> 427 | `12..13`, 1 gesture, no button pressed |
| `selecting`, line 2 | 491 | 495 -> 487 | `53..54`, 1 gesture, no button pressed |
| `phrase`, end of line 2 | 491 | 495 -> 487 | nothing pressed; ends `HandleLost` at the line end, selection intact |

The third one's `HandleLost` is the end-of-line step failure, not the toolbar. The window list's
bounds for the toolbar are its touchable region. `dumpsys window` shows the PopupWindow's frame as the
much larger `(0,415)-(547,831)`, so do not read the toolbar's extent off the frame. The toolbar also
moves after the first drag, lower or sideways, so every grab re-checks it. The refusal path first fired
on the rig on 2026-10-05: a START at y 299, just under the band's top, under a toolbar at
`(32,261)-(515,357)`, ended `HandleCovered` in 19 ms with 0 gestures ([*Page, start and end*](./document-ends.md)).

**A `TextView`'s selection handles are windows too, and they are smaller than the toolbar.** Each
handle is a `PopupWindow` of its own in the target's package, 88x80 on the rig and centred on the
handle, so a lookup that took the smallest non-full-screen window found the handle and refused every
`TextView` step as `HandleCovered` in ~10 ms, with 0 gestures. `HandleLocator.toolbarBounds` now keeps
only a window whose node tree holds a clickable node. The toolbar's buttons are clickable, and the
handle's bare `View` is not. Measured 2026-09-24 on the rig: the two handle windows read
`clickable=false` and the toolbar `(80,384)-(482,480)` read `clickable=true`. `char →` and `char ←`
from `charlie` and from `bravo` all moved again. On Chrome's served page the toolbar below `reader`
was still found and the aim still moved off it (y 419 -> 403), `10 -> 11` in 1 gesture. Chrome draws
its handles inside the page, so there the toolbar was always the only candidate.

**An overlay's `LayoutParams` x/y are inset by the status bar; `dispatchGesture` coordinates are raw
screen pixels.** Ask for (60, 1040) and the window lands at y=1181 — 141 px lower, the status bar's
height. Mixing the two coordinate spaces silently misplaces everything, and it cost one wrong
conclusion here: a tap computed against the REQUESTED footprint missed the overlay by 11 px, landed
on the page, and read as "gestures pass through the overlay" when the opposite is true. **Read the
real bounds back from the `windows` command**, which reports the accessibility window list in screen
pixels, rather than trusting what was asked for.

**The accessibility window list lags a window move.** Query it in the same breath as
`updateViewLayout` and it still reports the OLD bounds; a second later it is right. Anything that
places a window and then reasons about where it landed has to re-read, not read once.

**"No toolbar" straight after a drag is not "no selection".** The target app takes its toolbar down
for the whole of a handle drag and puts it back after, so the safety check that a silent drag has
not destroyed the selection (`selectionStillOnScreen`, the toolbar's presence) reads "gone" every
time it is asked in that gap. It was asked 6 ms after the settle, and every silent grow on Chrome
ended `HandleLost` with the selection intact, so the escalation that would have passed the next
word's middle never ran. `awaitSelectionOnScreen` now re-reads it for up to 900 ms before believing
it. Measured 2026-09-24 on the rig, a served one-line `alpha extraordinarily wonderful`: three silent
grow tries in a row each found the toolbar gone and back **25 ms** later, and the fourth crossed the
word. On a `TextView` the toolbar is already back when asked, so the wait costs nothing there.

**The floating toolbar's horizontal centre tracks the selection's centre** to within ~6 px (measured:
toolbar 615.5, highlight 621.5, handle midpoint 616.5), and it keeps tracking as the selection
changes (720.5 after widening, matching the wider highlight). Since the handles are symmetric about
it and the anchor handle does not move while one edge is dragged, the moving handle is
`2 × centre − anchor` — **selection geometry with no node bounds and no text**, which is what `track`
uses where interpolation cannot work.

**The floating toolbar pins the selection's START, not its end.** Its vertical position moved ten
pixels across a deliberate three-line selection — it cannot be used to find the moving handle's row.

**The mirror identity holds only while BOTH handles are on the same row.** `moving = 2·centre −
anchor` tracked a handle from 663.5 to 873.5 across four steps on a node where interpolation is
useless — and then broke the moment the selection's end crossed to another line, because the start
handle stays on the first line while the end handle moves to the last, so the toolbar centre is no
longer their midpoint and the handle row being assumed is the wrong one. The drag then lands on the
page and destroys the selection. Track the handle's ROW as well as its column, or stop at the wrap.

**Our own overlay eats our own dispatched gestures.** A gesture aimed inside the overlay's real
footprint hits the overlay — it will even fire the overlay's own button — and a selection handle
sitting under it cannot be driven at all, at any reach. Removing the overlay unblocks the identical
drag at the identical pixel immediately. So anything that dispatches must first ensure it is not
covering the point it is about to touch.

**A press can carry the handle UNDER the pad, so the check is made at every touch-down, not once
per press.** Measured 2026-09-24 on the rig, the served seven-line paragraph: `word →` from `phrase`,
at the end of line 2, changed row onto line 3 at y 1193, inside the docked pad (y 1152–1472). Every drag
after that landed on the pad. The walk back onto the row's first character announced nothing at any
reach, and the next press's fourteen grows did the same. The per-press check had missed it twice:
it ran before the row change, and it placed the handle at the wrapped node's `bounds.bottom`, which
is the last line (y 1487), below the pad. `clearThePadFor` now makes the pad transparent the moment a
drag, a hold or a grab is about to touch down inside it, and the press's end makes it solid again.
(Since 2027-01-01 only a small square opens, below.)
After that, three cold runs of three went `62 -> 65` (the end of `on`) in 4 gestures and 1.5 s, and
the walk back reached 63 on its second try.

**Making the pad transparent is asynchronous, and a touch-down dispatched in the same breath lands on
the pad.** `updateViewLayout` takes effect on the pad's next traversal, and the input system picks the
flag up after that. On the handset (2026-10-05) a grab aimed inside the `✕` reached it, and the lift
clicked it and closed the pad. On the rig a served word was placed so that its END handle sat inside the `✕`
(aim (610, 1189), `✕` at 528..704 x 1168..1264). There the grab's touch-down reached the pad 2 ms after
dispatch. The held grab and all six snap-through pushes announced nothing, and a released drag from the
same pixel afterwards moved the edge: `Moved(19, 20)` in 2.2 s and 8 gestures. Two fixes, and both are needed:

- **The pad's root (`Pad.TouchGate`) swallows a touch-down at the spot the pad was opened for**, so a grab
  that still beats the flag presses nothing and closes nothing. It logs `pad: a touch-down ... swallowed`.
  A touch anywhere else on the pad is the user's, and stops the run.
- **`clearThePadFor` runs the touch-down only once the flag can be relied on**: after two frames, and
  no sooner than `PASS_THROUGH_SETTLE_MS` = 100 ms. With two frames alone (7-18 ms on the rig), three
  grabs of four were still swallowed. The one 56 ms wait was clean. With the 100 ms floor, 6 runs of 6
  went `19 -> 20` in 1 gesture and about 0.8 s, nothing was swallowed, and the pad stayed. Only a press
  whose touch-down falls inside the pad pays the wait.

**The phone confirms it (2026-10-10, OnePlus 15, portrait, Chrome 154.0.8037.127 with the
extended-selection flag Disabled).** A served one-line `alpha bravo xy` at 20 px, placed so that
`bravo`'s END handle sat inside the `✕` (aim (1077.5, 2220), `✕` at 948..1256 x 2196..2364). Long-press
`bravo` (`6..11`), then `→ char`. Every run logged `the pad lets touches through after 100 ms` (101 once),
and none logged `swallowed`. The grab was accepted and the press went `11 -> 12` in 1 gesture and 0.80-0.83 s.
The pad stayed, and its status line read `moved 11 → 12`. That held in 3 runs of 3, so 100 ms is long enough
on the phone too.

**A fixed wait is not proof, so the touch-down now waits until the pad has left the accessibility window list
(2026-12-31).** On the rig two grabs just under the pad's top edge were swallowed 101 and 124 ms after the
call, and both presses ended `HandleLost`. The flag goes from the app to the window manager and then to the
input system, and no callback reports the last step. But the system leaves a window that takes no touches out
of `AccessibilityService.windows`, so the pad's absence there is the proof. `awaitPadUntouchable` looks for it
every 15 ms after the 100 ms floor, and gives up after 600 ms and touches down anyway.

**Only from API 35.** The `api26` and `api30` profiles keep the pad in the list, and 10 presses of 16 there waited the
whole 600 ms for nothing, so they have the 100 ms floor alone, as before. `api35` drops it: 8 presses waited 100-103 ms.
API 31 to 34 are not measured and count as old. Chrome there is the image's own (`com.android.chrome`).

Measured on the rig (API 37, Chrome 145, `alpha bravo charlie delta` with the handle 7-31 px under the pad's top,
six presses a run), with a throwaway build that had no 100 ms floor:

| build | guest | touch-downs the pad took |
|---|---|---|
| no floor, no list | quiet | 5 of 6 |
| no floor, no list | 16 busy loops | 1 of 6 |
| no floor, list | quiet | 0 of 6 |
| no floor, list | 16 busy loops | 0 of 12 |

The list dropped the pad after 67-119 ms on the quiet guest and after 91-195 ms on the loaded one where the
press waited for it, so 100 ms is marginal. **Load alone did not reproduce the swallowed grab** (0 of 18 with the
floor), because it slows the app as much as the system. Take the floor out to test this.

With the fix, Chrome force-stopped before each run: 30 runs of 30 (START in the left gesture zone and END out of it,
7, 17 and 31 px under the edge), two presses each, one gesture a press, nothing swallowed. The START out of the zone, a
handle inside the `✕`, a code block whose handle is under the pad, and a held run to the end of the text moved as they should.

**Only the handle's spot opens, so a tap elsewhere on the pad still stops a run (2027-01-01).** Until then the whole pad
let touches through from just before the grab until the step ended, which is most of each step. A tap to stop a run went
to the page, dropped the selection, and the run went on or ended `HandleLost`. Now there are two ways, by platform:

1. **From API 35, a hole.** `Pad.letThrough` gives the window a touchable region that is the whole pad less a 16 dp
   square around the touch-down (`AttachedSurfaceControl.setTouchableRegion`, public since API 33). The wait for proof reads
   the same region back from the window list (`AccessibilityWindowInfo.getRegionInScreen`). Setting the region to null
   afterwards really gives the whole window back: `dumpsys input` showed the region equal to the frame after a press
   and after a rotation both ways. API 33 and 34 have the call too, but there is no profile to measure them on.
2. **Below API 35, the whole pad opens and closes early.** `Pad.touchedDown` makes it solid again once the held grab has
   played. A gesture stays with the window it went down on, so the drag goes on under a pad that takes touches again. Each
   step is still open for about 0.3 s of 0.9 s (the wait and the grab), so a tap can still go through there.

Measured with a real touch ([*A real touch on the emulator*](./test-rig.md#a-real-touch-on-the-emulator)), a held `→ char`, the handle about 15 px under the pad's edge,
one tap 2.5 to 3.7 s after the hold. Counted: the runs the tap stopped.

| profile | target | before | now |
|---|---|---|---|
| API 37 | Chrome 145 | 0 of 6, the page got every tap | 10 of 10 |
| API 37 | debug `TextView`, pad docked at the top | | 5 of 5 |
| API 35 | the image's Chrome | | 5 of 5 |
| API 30 | Chromium | 0 of 3 | 6 of 7 |
| API 30 | debug `TextView`, pad docked at the top | | 2 of 4 |
| API 26 | Chromium | 0 of 3 | 4 of 5 |

With no tap the run steps as before, one character at a time. A press that touches down at a second place, such as the walk back after
a word was overshot, waits again for the new spot: about 1.65 s instead of 1.5 s. A handle inside the `✕` still steps, and the pad stays.
