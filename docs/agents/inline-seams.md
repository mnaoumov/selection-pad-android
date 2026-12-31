# A step between inline nodes on one row: superscripts, links, seams

**A superscript's box sits above its line, so "another row" means more than half a line away.**
`blockStep` used to call any neighbour whose bottom differed by more than 1 px another row. A `<sup>`
node's box ends above the line's: on a served `…<span>debugging environment</span>.<sup>[4]</sup> More
text after.` at 20 px, `[4]` ended at y 1029 and the `.` before it at 1045. So `char ←` from `0..1` of
`[4]` was taken as a step into the previous block. The first move landed correctly on `0..1` of the `.`,
but the second move, down onto the `.`'s row, landed in ` More text after.`. The press ended
`Moved(1, 21)` in 4 gestures and 2.3 s. `onTheSameRow` now also calls a gap under half the shorter
one-line box's height the same row. Rows of 38 px sit 46 px apart, so it does not merge them. It falls
back to the 1 px test where either box wraps. Measured 2026-10-13 on the rig, Chrome 143 force-stopped
before each run:

| press | old build | new build |
|---|---|---|
| `char ←` from `0..1` of `[4]`, with the refusal marker | block step, landed in ` More text after.`, 4 gestures | `the same row`, onto `0..1` of `.` in 1 gesture, ~0.6 s, 3 runs of 3 |
| the `char ←` after it | not measured | back to 21 of `environment`, 1 gesture |
| the same presses with the platform answering | not measured | identical, 1 run |
| controls: `char →`, `char ←` across one-line rows 003/004, `word →` into row 004 | as before | `33 -> 1 -> 33`, 2 gestures each; `word →` `33 -> 4` |
| control: the debug target's `TextView` from `bravo` | as before | `11 -> 12 -> 11`, `word →` `11 -> 19` |

A move that ends in another node is now always reported as a crossing (`perform`'s report), because
two nodes' offsets say nothing next to each other. That `char ←` is `0..1` of `[4]` to `0..1` of `.`,
which read as `Moved(1, 1)`, "didn't move", and would have stopped a repeat run.

**The phone confirms it (2026-10-14, OnePlus 15, Chrome 154.0.8037.127, `en.wikipedia.org/wiki/Text_editor`).**
Chrome announced selections the old way (`seeded from a fresh selection`), so the extended-selection
trial was not active. On the phone the shapes differ from the rig's. ` environment.` is one 13-character
node with its `.`, `Rect(318, 1779 - 661, 1849)`, and `[4]` is three 1-character nodes whose boxes end
21 px above it (`[` is `Rect(658, 1775 - 679, 1828)`). A long-press on `environment` selected
`environment.[4`, and every per-character ask on the reference was refused, with the caret wait
running its whole second. Then `← char` three times:

| press | result, 3 runs of 3 |
|---|---|
| `← char` from `0..1` of `4` | onto `0..1` of `[`, `Moved(1, 1, crossedNode=true)` in 1 gesture, 1.6 s |
| `← char` from `0..1` of `[` | `next block: the neighbour's row is 21.0px off this one's, under half a line — the same row`, onto `1..13` (the seam, after the `.`), 1 gesture, 1.6-1.7 s; the status line read `moved into another block` |
| `← char` from 13 | `13 -> 12`, the end of `environment`, 1 gesture, 0.57 s |

No press logged `next block: the edge is on its block's first caret`, `HandleLost` or `cannot see a
selection`, and the screenshots showed one character fewer selected each time.

**Chrome draws a superscript caret's handle at its LINE's bottom, not the superscript box's, so a
row change out of one can land a line too far.** Chrome keeps the finger's offset from its own handle
and hit-tests at the handle's midline, so a row change has half a line of slack. The pad's delta comes
from the superscript's box, which ends above the line. On the handset (2026-10-14, Wikipedia's
`Text_editor`) `→ char` from `0..1` of `]` in `Notepad.[1][2][3]`, back down into the Mousepad caption
whose `Editors like ` holds the anchor, landed on the caption's second line, past the anchor:
`Moved(0, 18)` in 2 gestures, the selection on `Mousepad, shown here, are`, in 1 run of 2. The rig
reproduces it with `Lead text row is here.<sup><a><span>[</span>1<span>]</span></a></sup>` above the
served thumbnail page, the `<sup>` styled `vertical-align:12px; font-size:11px`. Its box ended at y 329
and its line at 355, and Chrome drew the START handle at about 355..395. Hand drags (`input motionevent`)
onto the caption's row changed line between 10 and 18 px past the aim, on a 33 px line. A plain
`<sup>` (14 px gap) stayed on line 1. So `intoTheNeighbour` now does two more things when a block step
lands in a node other than the neighbour:

- **It locates the landing with the pointer held** (`locateHeld`), re-asking every 100 ms for up to
  1 s. The caption's wrapped tail was cold, and the press used to let go there.
- **A SHRINK moves back a row as well** (`ontoTheNeighbour`), by the gap between the landed handle and
  the neighbour's, when that gap is half the neighbour's line or more in the direction of travel. A
  grow keeps its row, because its neighbour's row can come from a block's box.

Measured 2026-10-14 on the rig, Chrome 143 force-stopped before each run. Long-press `like`, `⇄ swap`,
`⇤ word` to `0..12`, then the presses below:

| press | old build | new build |
|---|---|---|
| `← char` from the caption's caret 0 | onto `]`, 2 gestures | the same, 3 runs of 3 |
| `→ char` back | `18..63` of `, shown here, …` on line 2, `letting go`, `Moved(0, 18)` in 2 gestures, `Mousepad, shown here, are` selected; 1 run of 1 | landed on line 2, `located after 100ms`, the pointer moved 34 px up, `0..12`, 3 gestures, 2.3 s; `Editors like` selected; 4 runs of 4 |
| then `→ char`, `← char` | not reached | `0 -> 1 -> 0`, 1 gesture each, 3 runs of 3 |
| control: the page without the `<sup>`, the same presses, 2 runs | `0 -> 21 -> 0`, `0 -> 1 -> 0` | the same |
| control: one-line rows, END `→ char`, `← char`, `⇥ word`; START `← char`, `→ char`, `← char`, 2 runs | `29 -> 1 -> 29`, `29 -> 4`; `0 -> 28 -> 0 -> 28` | the same |
| control: the debug target's `TextView` from `bravo` | `11 -> 12 -> 11`, `11 -> 19` | the same |

**The phone runs the fix with no regression, but its step back did not land on the second line, so the
correction did not fire there (2026-10-14, OnePlus 15, Chrome 154.0.8037.127,
`en.wikipedia.org/wiki/Text_editor`).** Chrome announced selections the old way (`seeded from a fresh
selection`), so the extended-selection trial was not active. Chrome was force-stopped and the service
rebound before each run. The page was scrolled about 700 px by hand, which hid the omnibox and put the
caption at y 1590..1646, above the pad. Long-press `like` seeded `8..12`, then `⇄ swap` and `⇤ word`
went `8 -> 0` in 4 gestures:

| press, 3 runs of 3 | result |
|---|---|
| `← char` from the caption's caret 0 | `first move -> 0..1`, which landed in `Notepad.`'s `.` node and slid on along the row, ending on the last `]` of `[3]`. That was `Moved(0, 0, crossedNode=true)` in 2 gestures and 1.06 s. The screenshot showed `]` and the image selected through `Editors like` |
| `→ char` back | `first move -> 0..1, then to (164.5, 1691.0) -> 0..12`, landing on the caption's first line, `Moved(0, 0, crossedNode=true)` in 2 gestures and 1.87-1.90 s. `Editors like` was selected and the image was not |
| then `→ char`, `← char` | `0 -> 1 -> 0`, 1 gesture each, 0.58-0.76 s |

None of the runs logged `in another node ... back onto the neighbour's row`, `located after` or `letting go`.
On the phone the move down lands on the caption's first row, unlike the rig's line 2, so
`ontoTheNeighbour` is still proven only on the rig.

**A char grow from a node's outer caret into the next node ON THE SAME ROW aims at that node's first
character, not by the node it leaves.** The `char →` from `environment`'s end used to reach 20 px,
`environment`'s average, past the 12 px `.` node, and the grab's slop detour (17 px here) went further
still. It landed on `0..1` of `[4]`, two characters on, and `crossedTarget`, which takes the two nodes
to be adjacent, took that as the step. `SelectionDriver.inlineNeighbour` now finds the next text leaf
where `blockStep` declines because it is on the same row, and the grab aims one character into it. A
landing in any other node is moved onto it by `intoTheNeighbour`, the block step's correction. Measured
2026-10-13 on the rig, Chrome force-stopped before each run, `→ char` ×2, `← char` ×2 from `environment`:

| run | before | after |
|---|---|---|
| Chrome 143, refusal marker on | `21 -> 1` of `[4]`, 4 runs of 4 | `21 -> 1` of `.` `-> 1` of `[4]` `-> 1` of `.` `-> 21`, 1 gesture each, 3 runs of 3 |
| Chrome 143, marker off | not measured | the same, 3 runs of 3 |
| Chromium 157, marker off | not measured | the first press onto `.`, 1 gesture; the next two are the Chromium 157 defects above, unchanged |
| control: `chrome://terms` seam, `→ char` ×2, `← char` ×2 from `terms` | `14 -> 15 -> 1 -> 15 -> 14` | the same, now through the new aim, 3 runs of 3 |
| control: one-line rows, `→ char`, `← char`, `⇥ word` from `delta` | `33 -> 1 -> 33`, `33 -> 4` | the same (the block step), 2 runs of 2 |
| control: the debug target's `TextView` | `11 -> 12 -> 11`, `11 -> 19`; `→ char` from `echo` `AtDocumentEdge` | the same |

The correction move did not fire in these runs: the aimed grab landed in the right node every time.

**The phone confirms it (2026-10-14, OnePlus 15, Chrome 154.0.8037.127, `en.wikipedia.org/wiki/Text_editor`).**
Chrome announced selections the old way, so the extended-selection trial was not active. There ` environment.`
keeps its `.`, but the lead's `Notepad.[1][2][3]` does not: `Notepad` (7 characters, a link, `Rect(56, 1457 -
273, 1527)`), then a 1-character `.` node, then `[`, `1`, `]` as 1-character nodes whose boxes end 21 px higher.
Long-pressing the link opens its context menu, so long-press `as` on the line above and drag the END by hand
(`input swipe 1028 1485 285 1580 1200`) onto `0..7` of `Notepad`. Then, 3 runs of 3, the last with Chrome
force-stopped first:

| press | result |
|---|---|
| `→ char` from `0..7` | `inline: leaving the node for the next one on its row (1 chars)`, onto `0..1` of the `.` (`srcLen=1`), `Moved(7, 1, crossedNode=true)` in 1 gesture, 0.71-0.76 s; the screenshot showed `Notepad.` selected and not `[` |
| `→ char` again | `the same row`, then `inline:` onto `0..1` of `[`, 1 gesture, 1.8 s with the caret wait; no `inline: push`, so the phone keeps a caret inside `[1]`, as Chrome 143 does |
| `← char`, `← char` | back onto the `.`, then onto `0..7` of `Notepad`, 1 gesture each |

The correction move (`moving the pointer`) did not fire, so it is still unproven against a real wrong node.

**Chromium 157 announces an END on an inline seam from the node AFTER it, as `0..0`.** The END's frame
in a node without the anchor is `0..focus`, so a focus on that node's first caret is an empty range,
and the pad read it as no selection. Measured 2026-10-13 on the rig, Chromium r1709360 with the refusal
marker, the same served page: long-press `environment` (`10..21`), `→ char`. The held grab moved the END
exactly one character, past the `.`, and Chromium announced it as `0..0` of `[4]` (`srcLen=3`). The press
ended `HandleLost`, and every press after it said "the pad cannot see a selection". So
`SelectionDriver.endBeforeSeam` reads such an END as the last caret of the text leaf before it in tree
order (`HandleLocator.textLeafBefore`): `0..length`, or `anchor..length` when that leaf holds the
anchor. It does so only when that leaf is on the same row, by bottoms or by tops within half the
shorter box, so a wrapped node's first line counts. A block's first caret is announced `0..0` too, and
its handle is on its own row, so that one is left alone. As with the START's `0..0`, `perform` believes
the reading only while the toolbar is up. Chromium force-stopped before each run:

| press | before | after |
|---|---|---|
| `→ char` from `environment`, marker on, 3 runs (one after `⇄ swap` ×2) | `0..0` of `[4]`, `HandleLost`, then blind | `0..0` of `[4]` read as `0..1` of `.`, `Moved(21, 1)`, 1 gesture, 0.73-0.89 s |
| `← char` back, then `→ char` again | not measured | `1 -> 21` in 2 gestures, then `21 -> 1` again |
| the same `→ char`, marker off | not measured | identical, 1 gesture |
| control: Chrome 143, marker off: `→`, `→`, `←`, `←` | not measured | `21 -> 1` (`.`) `-> 1` (`[4]`) `-> 1` (`.`) `-> 21`, 1 gesture each, with no re-homing |
| control: one-line rows on Chromium 157, `→ char` across rows 003/004 and back | as before | `33 -> 1 -> 33`, 2 gestures each, with no re-homing |

**The phone's Chrome does not announce that seam as `0..0`, and nothing there regressed (2026-10-14,
OnePlus 15, Chrome 154.0.8037.127, `en.wikipedia.org/wiki/Text_editor`).** Chrome announced selections
the old way, so the extended-selection trial was not active. On the phone the `.` is inside the
13-character ` environment.` node, so the seam before `[4]` is that node's last caret. A long-press on
`environment` sometimes selected `environment.[4` (`0..1` of the `4` node), so the END was walked back
with `← char` ×3: `4` → `[` → `1..13` → `1..12`. Then:

| press, 3 runs of 3 | result |
|---|---|
| `→ char` from `1..12` | `1..13` of ` environment.`, `Moved(12, 13)` in 1 gesture, 0.72-0.73 s; the screenshot showed `environment.` selected and the status line `moved 12 → 13` |
| the next `→ char` | `inline: leaving the node for the next one on its row`, onto `0..1` of `[`, 1 gesture, 0.71-0.74 s |
| `← char`, `← char` | `1 -> 13` (the seam, in ` environment.`'s frame), then `13 -> 12`, 1 gesture each |

No press logged `an END announced 0..0` or `the pad cannot see a selection`. So `endBeforeSeam` did not
fire on the phone, and the rig's Chromium 157 remains the only place it has.

**Chromium 157 keeps no handle position INSIDE `[4]`, so from the `.` the smallest step is to `[4]`'s
end.** The grab aimed one character into `[4]` was announced `0..0` of `[4]`, the same caret it started
on. The held correction then counted its target in the `.`'s 1-character frame, as 2, and the snap-through,
sized by the `.`'s 12 px, pushed on to `0..1` of ` More text after.`, past `[4]` and the space, 2 runs of 2.
Released drags by hand (`input swipe`, the END handle 18 px right of its caret, `[4]` at x 460..500)
show the shape. From the seam, drags to x 500 and 510 stayed on the seam, and one to 520 put the edge on
`[4]`'s end. From that end, drags back to 500, 494 and 488 all went back to the seam, and one to 506 stayed.
So `SelectionDriver.throughTheNeighbour` pushes the held pointer on by the NEIGHBOUR's average character,
never past its far caret, until the edge leaves the seam. `backFromTheSnap` then shrinks back toward the
neighbour's first character with the pointer still down. Where that lands back on the seam, it puts the
pointer back where the snap was and takes the neighbour's end as the step. Measured 2026-10-13 on the rig,
Chromium force-stopped before each run, long-press `environment`, then `→ char` ×2 and `← char` ×2:

| run | before | after |
|---|---|---|
| Chromium 157, marker off, 3 runs | `21 -> 1` (`.`) `-> 1` of ` More text after.`, 3-4 gestures | `21 -> 1` (`.`) `-> 3` (`[4]`'s end, 4-5 gestures, 1.4-1.6 s) `-> 1` (`.`, 1 gesture) `-> 21` |
| Chromium 157, refusal marker on, 2 runs | the same skip | the same as marker off |
| control: Chrome 143, 2 runs | `21 -> 1 -> 1 -> 1 -> 21`, 1 gesture each | unchanged, never enters the push |
| control: one-line rows on Chromium 157, `→ char`, `← char`, `⇥ word` from `delta` | `33 -> 1 -> 33`, `33 -> 4` | the same in the runs whose first press grabbed (see below) |
| control: the debug target's `TextView` from `bravo` | `11 -> 12 -> 11`, `11 -> 19` | the same |

A shrink from `[4]`'s end lands on the `.`'s end, which is the same seam, so the two presses mirror each
other.

**The GRAB can snap there too, and it goes through the same judgement.** After `→ char` ×3 to ` More`
and `← char` ×2 back to the `.`'s end, the `→ char` grab from x 480 to 490 landed straight on `[4]`'s end.
The held correction then lifted for a walk of two, and the released walk-back went back to the seam:
`Moved(1, 1)`, "didn't move". Now a grab that lands in the inline neighbour goes to `backFromTheSnap`.
Measured 2026-10-13 on the rig, Chromium r1709360, no marker, Chromium force-stopped before each run: that
press went `1 -> 3` in 3 gestures and 2.2 s, 3 runs of 3 (it logs `the app keeps no caret between the seam
and 3`). The whole sequence went `21 -> 1 -> 3 -> 1`, `1 -> 3 -> 1`, `1 -> 3 -> 1`. The controls are
unchanged: Chrome 143 went `21 -> 1 -> 1 -> 2 -> 1 -> 1`, and the debug target's `TextView` went
`11 -> 12 -> 11`, `11 -> 19`. Three of the five rows runs ended their first press before any of this code ran. On a cold
Chromium the `<p>`'s text node reported the block's box, so the END was aimed by its average at x 706,
inside the right edge zone. One run grabbed there and ended `HandleLost`, and two refused with `InEdgeZone`.

**A short phrase that starts late on a line and wraps passes the one-line test, and its box then puts
its first carets on its LAST line.** ` More text after.` after `[4]` is `(32, 997 - 678, 1093)`: two lines,
each across the whole width, so its 17 characters average 38 px over a 96 px box, a ratio of 0.4, which
the one-line test reads as one line. Wrapping did not divide the width, so nothing about the shape
says it wraps. Where Chromium had not measured it, its first caret was placed by that average at x 70
and at the box's bottom, on the second line. A `→ char` from `[4]`'s end then took it for another row,
took the block step, and grew into the next paragraph (`Moved(3, 27)`). A `← char` from its `0..1`
grabbed at y 1121, on the second line, with the handle drawn on the first, and ended `HandleLost`.
Three fixes, all in `HandleLocator`:

- **The neighbour's caret is read at the seam** (`seamCaret`) when the neighbour's box is half again
  taller than the source's one-line box, starts on its row (tops forward, bottoms backward, within half
  its height), and reaches back past the seam. A node that stays on the row never does that.
- **An unmeasured caret inside such a node is placed along the row it continues** (`rowContinuedFrom`):
  from the end of the node before it, by that node's average, and refused where that runs past the box.
  The step is sized by the same average (`seamAverage`).
- **A measured caret a line above a one-line box's bottom gives the row** (`measuredRowAbove`), where
  the row used to stay `bounds.bottom` regardless.

Measured 2026-10-13 on the rig, Chromium r1709360 force-stopped before each run, long-press
`environment`, then the presses below:

| run | before | after |
|---|---|---|
| `→ char` ×3, marker on or off | `21 -> 1 -> 3`, then `3 -> 0` of the next paragraph, via `0..27` (marker off) | `21 -> 1 -> 3 -> 1` of ` More`, the last in 1 gesture, 8 runs of 8 |
| then `← char`, `→ char`, `← char`, `← char`, marker on | `← char` `HandleLost`, then blind | `1 -> 3` (`[4]`'s end) `-> 1 -> 3 -> 1` (`.`), 1 gesture each, 2 runs of 2 |
| `→ char` ×4, `← char` ×2, `→ char`, `← char`, marker off | `← char` from `0..1` grabbed at y 1121, `HandleLost` | `21 -> 1 -> 3 -> 1 -> 2`, `2 -> 1 -> 3`, `3 -> 1`, `1 -> 3`, 2 runs of 2 |
| control: Chrome 143, `→ char` ×3, `← char` ×2 | `21 -> 1 -> 1 -> 2 -> 1 -> 1` | the same |
| control: one-line rows, `→ char`, `← char`, `⇥ word` from `delta`, Chrome 143 | `33 -> 1 -> 33`, `33 -> 4` | the same |
| control: the debug target's `TextView` from `bravo` | `11 -> 12 -> 11`, `11 -> 19` | the same |

On Chromium the rows control's first `→ char` ended `HandleLost` at x 706, the cold `<p>` box defect
above; its `← char` and `⇥ word` were exact.

**The phone confirms the step into the wrapped phrase and back (2026-10-14, OnePlus 15, Chrome 154.0.8037.127).**
Chrome announced selections the old way (`seeded from a fresh selection`), so the extended-selection
trial was not active. The page was a served copy with Wikipedia's citation markup:
`<p>Editors run code and provide a <span>debugging environment</span>.<sup><a><span>[</span>4<span>]</span></a></sup>
More text after it, which wraps.</p>`, 20px, `padding-top: 300px`. On the phone `[`, `4` and `]` are 1-character
nodes, and ` More text after it, which wraps.` is 33 characters at `Rect(56, 1607 - 1207, 1775)`. It starts on
`]`'s row and wraps onto a second line. Chrome was force-stopped before each run. Long-press `debugging`, then `⇥ word`
to 21, then the presses below:

| press, 3 runs of 3 | result |
|---|---|
| `→ char` ×4 | `21 -> 1` (`.`) `-> 1` (`[`) `-> 1` (`4`) `-> 1` (`]`), 1 gesture each |
| `→ char` from `]`'s end | the held grab at y 1712 on the first line, onto `0..1` of the 33-character phrase (the space after `[4]`), 1 gesture, 1.77 s with the caret wait; the caret came from `at the seam: it wraps on from this node's row` in 2 runs and was measured in 1 |
| `← char`, `→ char`, `← char`, `← char` | `0..1` of `]`, then the phrase, then `]`, then `4`, 1 gesture each; each `← char` from the phrase logged `the measured caret is on a line above the box's bottom (1691.0 against 1775) — the box wraps` and took 0.58-0.59 s |

No press ended `HandleLost` or went into the next paragraph, and the screenshot after the step showed `[4]` and
the space selected. With a BARE `<sup>[4]</sup>` on the same page, the phone's Chrome announced every edge at
that seam from the `<p>` itself (`srcLen=0`), and the pad went blind. That is *A selection can be announced from a node with no text of its own* in [selection-events.md](./selection-events.md).

## Hidden pieces: an element that holds nothing but text lists no children

**Chrome 145 reports such an element as one leaf with all of its text, and announces a selection from the text
nodes inside it, which it does not list.** Those pieces name the element as their parent. The leaf walk could not
find the piece it started from, so it went on from the parent and stepped over everything left in it. Measured
2026-12-31 on the rig (Chrome 145, 320 dpi):

| markup | the leaf | announced from |
|---|---|---|
| `<sup><a><span>[</span>4<span>]</span></a></sup>` | `<a>`, 3 characters | `[`, `4`, `]` |
| the same with an `href` on the `<a>` | none: the three are listed | `[`, `4`, `]` |
| `<p>Plain words and <span>marked</span> ones here.</p>` | `<p>`, 33 characters | 16, 6 and 11 characters |

So it was never about citations: any paragraph with a plain `<span>` in it had the defect, and a paragraph with a real
link in it does not.

**Chrome 155 announces from the element itself**, in one frame of 33 (or 3) characters, and the old build steps
through both pages there exactly (`handset` profile, 560 dpi, 1 run each).

**The element answers for its characters' rectangles, and that is what places a piece.** `HandleLocator.pieceOffset`
looks for the piece's first few rectangles among the parent's, so no text is read. `adjacentTextLeaf` then answers with
a `TextLeaf`, a range of the parent: the rest of it on that side, and the next node only when there is none.
`HandleLocator.holds` accepts a landing when it is the piece at the near end of that range, and `shiftBetween` counts a
step between the parent's frame and a piece's, which a START read by `startAfterSeam` needs.

- **Not measured yet**: a press at a piece's end waits up to 1 s, as for a cold caret, then goes by the boxes.
- **A label**: `<a aria-label="a label of its own">note</a>` is 18 characters in the box of 4, and only 4 of them measure.
  A piece that reaches its parent's edge has nothing beyond it, whatever the lengths say.
- **Measured, with nothing to see in the rest** (the line break at the end of a `<pre>`): there is no rest. A cold piece
  answers the same way, so this is believed only 300 ms after the first ask ([line-breaks.md](./line-breaks.md)).
- **A `<p>`'s only text node** is not listed either. It is the whole neighbour, so a landing in it is judged by length and
  columns as before, whether or not anything measures.
- **A parent of more than 4000 characters** is not searched, and the walk goes on from it as before.
- The two sets of rectangles are matched within one page pixel, which is one dp, plus 1 px. Chrome 145 was measured at
  320 dpi only.

**A second defect, on both Chromes: a START on the first caret of a WRAPPED phrase after a superscript never moved.**
`onTheSameRow` took the line's height from the source's box only, and a wrapped box does not have one, so the `[4]` 16 px
higher was another row. The neighbour's one-line box now does as well. And boxes on one row must share a quarter of
the lower one's height, because half a line of a 60 px heading is more than the step to the next paragraph's first
row: `→ char` from the last character of such an `<h1>` with no margin ended `HandleLost`, and now goes into the
paragraph and back (`0 -> 4 -> 0` with the START, 2 runs of 2).

Chrome 145, Chrome force-stopped and the service rebound before each run:

| presses | old build | new build |
|---|---|---|
| citation, from `environment`: `→ char` ×5, `← char` ×5 | `HandleLost` or a skip at the second or third press | `.`, `[`, `4`, `]`, the space, and back to 21; 1 gesture each, 0.6-0.9 s; 5 runs of 5 |
| citation, from `More`: `⇄ swap`, `← char` ×5, `→ char` ×5 | stays on the phrase's caret 0, 1 run | the space, `]`, `4`, `[`, `.`, and back; 1 gesture each; 4 runs of 4 |
| `<span>` page, from `and`: `→ char` ×3, `← char` ×2 | into the next paragraph past 17 characters, and `HandleLost` on the way back, 1 run | `16 -> 1` of `marked` in 3 gestures, 1.4 s, and back in 1; 4 runs of 4 |
| last word of a paragraph with a `<span>`, into one that opens with a `<span>`, and back | `HandleLost`, 1 run | `22 -> 1` of `First` in 2-4 gestures, back in 2; 3 runs of 3 |
| `⇥ word` ×2, `⇤ word` ×2, `↓ line`, `↑ line` through a wrapped `<span>` | `HandleLost` on the second `⇥ word` | `15 -> 6 -> 9 -> 7 -> 6`, and the lines there and back; 3 runs of 3 |
| `<h2>Big <em>title</em> here</h2>`, `→ char` and `← char` across the first seam | not measured | exact, 1 run |
| rectangles refused by the marker | not measured | the pieces are crossed by their boxes, 1.6-2.6 s a press; the wrapped phrase after `[4]` is `RowUnknown`, as any wrapped node is there |
| controls: the `href` page, one-line rows, `⇟ page` ×2, `⤓ end`, the debug target's `TextView` | rows `⇟ page` and `⤓ end` the same | as documented, 1-2 runs each |

On the `handset` profile (Chrome 155) the new build walked the citation both ways on both edges, 1 gesture each, 1 run.
Not measured on the phone.

**Seen here, and fixed the same day** ([line-breaks.md](./line-breaks.md)): `← char` from the paragraph after a `<pre>`
that ends in a line break ended `HandleLost`. And after a cold long-press on `text` in `<p>Some <span>text</span>.</p>`,
`→ char` could skip the `.` into the next paragraph (2 runs of 7): the walk made right after the long-press got no
rectangles for the `.`, took the next paragraph, and `adjacentNodeCaret` kept that answer for the press. The press at the
anchor that reached 13 times is fixed: [word-steps.md](./word-steps.md).
