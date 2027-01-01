# Any touch on the pad stops a run or a press

**The pad steps on RELEASE, never while a finger is on the glass**, and that is forced by the
mechanism rather than chosen: see *Continued strokes DO stay down* in [held-pointer.md](./held-pointer.md). A tap is one step, a press held past the platform
long-press timeout arms a run that starts when the finger lifts, and any touch stops a run — which
costs nothing, because that touch would end the run's tracking anyway.

**"Any touch" means anywhere on the pad window, not only a direction button.** Until 2026-11-11
only the direction buttons asked to stop. On the OnePlus 15 a tap on the status line, which reads
`repeating — tap to stop`, did nothing, and a held `→ char` ran on for about 25 s, across a line
wrap and into the next node. Now the pad's root (`Pad.TouchGate`) stops a run, or a press in flight
such as a document sweep, on every touch-down that reaches the window: the status line, the header,
the gaps between buttons and every button. The touch that stops is consumed whole, so it does not
also step, close the pad, open the app or swap the edge. It logs `pad: a touch-down at (x, y)
stopped the run — consumed`, and the status line reads `stopped`. A second touch then works as
usual. So a `✕` pressed during an `⤓ end` sweep stops the sweep first, and a second `✕` closes the
pad. The stop takes effect between steps: a char step already in flight finishes, and no step
follows it. Measured 2026-11-11 on the rig, the debug target's wrapped block, a held `→ char`:

| touch during the run | result |
|---|---|
| a tap on the status line, (113, 1217) | `stop requested`, `touch-down at (113.0, 1217.0) stopped the run — consumed`; the step in flight ended `36 -> 37` and nothing followed |
| a tap on `→ char` | `stopped the run — consumed`; the step in flight ended, no step after, 2 runs of 2 |
| a tap on `✕`, (680, 1290) | the same, and the pad stayed up |
| control: a tap on `← char` with no run | `44 -> 43`, 1 gesture |

**The phone confirms it (2026-11-11, OnePlus 15, the debug build of `a82e71e`, Chrome on
`en.wikipedia.org/wiki/Text_editor`, the old announcement in effect).** Chrome was force-stopped
and reloaded before each sweep run. Long-press `interactive` (`4..15`), then:

| touch | result |
|---|---|
| `→ char` held 0.9 s, then a tap on the status line at (216, 2290) 2.5 s later, 3 runs of 3 | the run stepped `15 -> 16`, then into the link `software` (`16 -> 1`); the tap logged `stop requested` and `touch-down at (216.0, 2290.0) stopped the run — consumed`; the step in flight ended (`1 -> 2` twice, `Moved(2, 2)` once, below) and no step followed |
| `⤓ end`, then a tap on the header above the status line at (216, 2196) 2.5 s later, 3 runs of 3 | `stopped the run — consumed`, then the sweep ended after 2 page steps, `Moved(15, 17)` in 3.5 s and 4 gestures (once `Moved(15, 13)` in 4.8 s, its second page left on a silent move onto a caret); the pad stayed up |
| `⤓ end`, then a tap on `✕` at (1172, 2280) 2.5 s later, 3 runs of 3 | the same: the sweep stopped after 2 page steps and the pad window stayed; a second `✕` 5 s later closed it |
| control: `⤓ end` with no touch | 4 page steps to the footer, `Moved(15, 12)` in 7.1 s and 8 gestures |

All 15 shell taps reached the pad, so the rig's lost-tap problem below did not show on the phone.
Two things differ from the rig's account. **The status line does not keep `stopped`**: the step in
flight reports when it ends, and its result replaced it, so after the char runs it read `moved 1 → 2`
(it now adds `— stopped`, below).
**A stop touch that lands while the held grab is down ends Chrome's drag** (a real touch ends the
target app's tracking, *Continued strokes DO stay down* in [held-pointer.md](./held-pointer.md)). In 1 run of 3 the grab from `0..2` of
`software` then announced nothing, and the press went on with six snap-through pushes on a drag
Chrome had dropped, `Moved(2, 2)` in 2.0 s and 7 gestures. The selection was intact and nothing
followed.

**So a stopped press lifts at its next escalation, and the status line adds `— stopped`
(2026-11-11).** `SelectionDriver.liftedOnStop` runs before every push that escalates a press: a held
correction, a snap-through push, a word walk's next push, an inline push, a released walk-back drag
and a released grow's retry. Once a stop is requested it logs `stop: a touch asked the press to stop
— lifting at <n> rather than pushing on`, lifts, and reports the offset that survived the lift. A
correction that is already on its target finishes as before, because it costs nothing more. Page
steps keep their own checks between pages. The status line reads the step's own result plus
` — stopped`, e.g. `didn't move — stopped`. A stopped press teaches no side-zone verdict, because the
silence after a stop touch is the dropped drag's. The rig loses shell taps made while the held
pointer is down (next entry), and two stop taps of two were lost in this sitting, so
`adb shell run-as dev.mnaoumov.selectionpad touch files/force-stop-after-grab`, then `rig.ps1 rebind`,
requests a stop as each held char grab is judged, on a debuggable build (it logs `debug: requesting a
stop as the held grab is judged`). `rm` it and rebind to undo. Measured 2026-11-11 on the rig, Chrome
143, a served `Chrome is made by Google` at 32 px, long-press `Chrome` (`0..6`), then `→ char`:

| press | result |
|---|---|
| no stop, `→ char` from 7 (a word's start), the build with the fix, 2 runs | the grab silent, then 6 snap-through pushes, `Moved(7, 7)` in 5.1 s and 7 gestures; and once the push snapped to 9 and walked back, `Moved(7, 8)` in 3 gestures, as before |
| marker on, `→ char` from 6 | the grab landed on 7, its target, so no lift: `Moved(6, 7)` in 1 gesture; status `moved 6 → 7 — stopped` |
| marker on, `→ char` from 7, 3 runs of 3 | the grab silent, then `stop: ... lifting at 7`, `Moved(7, 7)` in 1.6-2.8 s and 1 gesture; the screenshot showed `Chrome ` still selected and `didn't move — stopped` |

The guest was at a load average of 15-60 through the sitting, so the times are long.

**The phone confirms it with a real stop touch (2026-11-11, OnePlus 15, the debug build of `41c2494`,
Chrome on `en.wikipedia.org/wiki/Text_editor`, the old announcement in effect).** Long-press
`interactive` (`4..15`), then `→ char` (`15 -> 16`, 1 gesture). The next `→ char` leaves the node for
the link `software`, and its held grab is silent there. Without a stop, that press pushes on with three
`inline: push` moves and a pull back, and ends `Moved(16, 1, crossedNode=true)` in 1.7 s and 5 gestures.
With a tap on the status line at (216, 2290) 0.35 s after the press (`adb shell "input tap 636 2448;
sleep 0.35; input tap 216 2290"`), Chrome was force-stopped and reloaded before runs 2 and 3:

| press | result |
|---|---|
| that `→ char`, 3 runs of 3 | `stop requested`, `touch-down at (216.0, 2290.0) stopped the run — consumed`, the grab `-> nothing`, then `stop: a touch asked the press to stop — lifting at 16 rather than pushing on`, `Moved(16, 16)` in 640-645 ms and 1 gesture; the screenshot showed `interactive ` still selected and the status line `didn't move — stopped` |
| a held `→ char` run, the status line tapped 2.5 s in | the stop landed while the step into `software` (`1 -> 2`) was in flight, and that grab landed on its target, so there was no lift: `Moved(1, 2)` in 1 gesture, status `moved 1 → 2 — stopped` |

Unlike the rig, the phone's shell taps made while the held pointer is down reached the pad every time.

**On the rig an `adb shell input tap` made while the held pointer is down can be lost.** Shell
taps and `dispatchGesture` are both injected input (`deviceId=-1`), and `InputDispatcher` logged
`Inconsistent event` while they overlapped. 3 taps of 7 in that sitting (two on the status line, one
on `→ char`) never reached the pad at all, with no line in the app's log, on a guest at a load
average of 15-26. A real finger is another device, so the phone should not see this. On the rig, send a
real touch instead ([*A real touch on the emulator*](./test-rig.md#a-real-touch-on-the-emulator)): none was lost in about 50 (2027-01-01).

**While the handle is under the pad, the pad is open at the handle's spot only**, so a tap anywhere else
still stops the run. Below API 35 the whole pad is open for part of each step, and a tap can miss. See
the end of [toolbar-and-overlap.md](./toolbar-and-overlap.md).

**A stop touch also cuts the swipe short, which reads like the document's edge.** A tap on
`← char` 8 s into `end` left one scroll 140 px short, and the corner drag took the selection to
the bottom of the screen. Every press now clears a stop flag at its start. A touch on any direction
button sets it, and a page step checks it after its scroll, before it drags. After the change, a
tap 6 s into `start` ended with `stopped by a touch during the scroll` and the selection where the
last page had left it.
