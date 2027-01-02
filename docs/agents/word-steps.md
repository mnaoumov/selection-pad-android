# Word steps and word boundaries

**Nothing can tell you whether an offset is a word boundary. Only a SNAP can, and a snap reports a
destination rather than classifying an origin.** This is the reasoning behind
`SelectionDriver.knownBoundaries`, and it is worth having in full, because every route out of it was
considered and each one is closed:

- *Ask the app.* Growing snaps to a boundary — but growing from a boundary and growing from mid-word
 both land on one, so the landing says nothing about where it started. The probe also moves the
 selection, so answering "is the edge on a boundary?" requires performing the step being asked
 about.
- *Ask the geometry.* Per-character rects on page content DO exist, once the node has been asked
 twice ([character-rects.md](./character-rects.md)), so this reason has changed — but the conclusion has not. A space is not
 distinguishable from a narrow glyph by width, so a rectangle cannot say whether the edge sits on a
 word boundary, and trying to make it would be reading the text by another route.
- *Ask the granularity actions.* `ACTION_NEXT_AT_MOVEMENT_GRANULARITY` with the WORD mask returns
 `true` and moves nothing on page content — one of the earliest NO-GO measurements here.
- *Ask the toolbar.* Its centre tracks the selection's centre, which gives a width in pixels and no
 word structure at all.
- *Ask a screenshot.* Ruled out by the project's premise, and `screencap` is black on `FLAG_SECURE`
 apps anyway.

So there are exactly **two** sources of boundary knowledge, both of them landings rather than
classifications: an offset a **grow** snapped to, and both edges of a selection the user has just
**long-pressed**. A shrink reveals nothing whatsoever — it is character-granular, so where it stops
says only where the finger was. Recording a shrink's landing as a boundary is therefore not an
approximation but a falsehood, and it was one: every character step wrote its landing into the set,
and `word ←` then jumped to a mid-word offset and the pad announced it as a word.

**A fresh selection is distinguishable from a moved handle with no text and no timer** — a long-press
replaces BOTH edges, while a handle drag moves one and leaves the anchor. That is what lets the two
free boundaries be harvested, and it fails safe: an unrecognised long-press seeds nothing, which is
the old behaviour.

**Across a node change, "both edges changed" says nothing, because the offsets restart in the new
node's frame.** A hand drag of the END handle from row 003 into row 015 of a served page logged
`seeded from a fresh selection at 0..27`, with 27 simply where the finger stopped. So a crossing is
judged against what the selection last announced in the node it lands in (`isFreshSelection`). A node it
has not been in announces a drag as `0..focus`, so an announcement there starting at 0 is a drag.
Measured 2026-09-28 on the rig, Chrome, a served page of one-line rows:

| announcement | before the fix | now |
|---|---|---|
| END dragged from `bravo` (row 004) to `bra\|vo` in row 005 | would seed `[0, 17]`, mid-word | `0..19` then `0..17`, nothing seeded; `⇤ word` then says "no known word boundary yet" |
| the same END dragged back into row 004, inside `charlie` | would seed `[14, 21]` | `14..21`, not fresh; the set keeps `[14, 19]` |
| long-press `alpha` in row 005, while row 002's `charlie` is selected | seeded | `[8, 13]`, seeded |
| long-press `row`, the FIRST word of row 006 | seeded | `0..3`, nothing seeded |

The last row is the price. A long-press on a node's first word looks exactly like a drag into it,
so it seeds nothing, which is the fail-safe direction.

**The "starts at 0" test reads the announcement as it ARRIVED, not as the moving edge's frame
rewrote it.** With the START moving, `inMovingFrame` turns `0..focus` into `focus..length`, so a
START dragged into an unseen node read as a long-press there. Measured 2026-10-14 on the rig, Chrome
143, a served page of `Row 001 …`, `Earlier text ends with cost.`, `As <a>source code</a> is text, …`,
`Plain text exclusively alpha bravo charlie` and `Row 005 has alpha bravo here`. Long-press `alpha` on
row 005, `⇄ swap`, `← char`, then the START dragged by hand up onto the seam after `As `. Partway the
service logged `seeded from a fresh selection at 31..32` in the `Plain text …` paragraph, every run, so
the anchor's node and the boundary set moved onto a node that held neither edge's anchor.
`isFreshSelection` now takes `observer.announced` for that test. After the change, Chrome
force-stopped before each run:

| sequence | result |
|---|---|
| the START drag above, 3 runs of 3 | `a handle dragged into another node at 31..32: not a fresh selection`, and at `0..42` and `0..11`; nothing seeded |
| then `← char`, `→ char` ×2, `← char` ×2, 2 runs of 2 | `0 -> 2` (of `As `) `-> 0 -> 1 -> 0 -> 2`, 1 gesture each, `boundaries=[]` |
| control: long-press `alpha` on row 001, `→ char`, END dragged by hand down to row 005 | `0..22`, `0..4`, `0..42`, `0..8`, each `not a fresh selection` |
| control: a tap, then long-press `alpha` on row 005 | `seeded from a fresh selection at 12..17` |

**The phone confirms it (2026-10-14, OnePlus 15, Chrome 154.0.8037.127).** Chrome announced selections
the old way (`seeded from a fresh selection`), so the extended-selection trial was not active. The same
served page, over `adb reverse`. The service was rebound and Chrome force-stopped before each run.
Long-press `alpha` on row 005 (`12..17`), `⇄ swap`, `← char` (`12 -> 11`, 1 gesture), then the START
dragged by hand (`input motionevent`) from its handle at (431, 1450) up through the `Plain text …`
paragraph onto the seam after `As `:

| sequence, 3 runs of 3 | result |
|---|---|
| the START drag | `a handle dragged into another node at 10..42: not a fresh selection` (the `Plain text …` paragraph), then at `0..11` (re-homed off `As `'s last caret by `startAfterSeam`); nothing seeded |
| then `← char`, `→ char` ×2, `← char` ×2 | `0 -> 2` (of `As `) `-> 0 -> 1 -> 0 -> 2`, 1 gesture each, 0.58-0.75 s, `boundaries=[]`; the screenshot showed the selection starting at the space after `As` |
| control: a tap, then long-press `alpha` on row 005 | `seeded from a fresh selection at 12..17` |

**All three of those claims are now measured, not reasoned** (2026-09-23, the rig, against the debug
target's `alpha bravo charlie delta echo` whose boundaries are 5, 11, 19 and 25, so every expected
number was known before the press):

- **The seed.** A long-press on "charlie" logged `seeded from a fresh selection at 12..19:
 boundaries=[12, 19]` — its two boundaries exactly, once, and never again across the thirteen pad
 presses that followed. The fail-safe half showed itself by accident: long-pressing the *same* word a
 second time seeded nothing, because reproducing both edges is indistinguishable from a no-op.
- **The retrace.** Three `char →` (19 → 20 → 21 → 22, one gesture each), then one `⇤ word`:
 `shrink 1: 22 -> target 19, lose 3` and `Moved(fromOffset=22, toOffset=19) in 399ms, 1 gesture(s)`.
 One gesture, straight to the boundary. `no known word boundary yet` appeared nowhere in the sitting.
- **No poisoning, in both directions.** `boundaries=[12, 19]` on every press line of the run and
 nothing else, ever. Four `char ←` landed on 18, 17, 16, 15 and added none of them; a `⇤ word` from
 15 then targeted **12**, not one of those four landings, which is the whole point. The two
 directions are caught by different halves of `recordBoundary` — `char →` by the "moved more than one
 character" test, `char ←` on the END edge by `growsSelection` — and both were exercised.

**A boundary learned by a grow that crossed into the next node survives the next press.** This is
the fourth claim, and it needed a node crossing, so it was measured on Chrome's `ERR_INVALID_URL`
page on 2026-09-24. A long-press on `terms` seeded `[9, 14]` in the 15-character `"chrome://terms/"`
node. One `word →` then grew across into the 81-character wrapped paragraph and landed on `0..1`.
The press after it read:

```
WORD_RIGHT edge=END at 9..14 moving=14 srcLen=15 oneLine=true boundaries=[9, 14]
  grow try 1: handle=(470.0, 795.0) reach=21.0 -> 0..1 bounds=Rect(48, 731 - 584, 863)
WORD_RIGHT edge=END at 0..1 moving=1 srcLen=81 oneLine=false boundaries=[1]
```

So `[9, 14]`, the offsets of the node that was left, are gone, and `1`, the crossing's landing, is
kept. That is the ordering `recordBoundary` exists for: it re-keys before it adds. The controls:

- **A grow inside one node does not re-key.** Three `word →` presses from `4..11` in the first node
 gave `[4, 11]`, then `[4, 11, 13]`, then `[4, 11, 13, 15]`.
- **A node change with no grow clears.** A long-press in the second node seeded `[9, 14]`, and one
 in the first node then seeded `[4, 11]` and not the union. Both nodes are 15 characters long, so
 the bounds in the key are what told them apart. (The key is the node's own identity since
 2026-09-28, which tells them apart too; see [*Page, start and end*](./selection-events.md) for why bounds stopped being enough.)
- **A scroll does NOT clear, and that is correct.** `Google` seeded `[0, 6]` on `chrome://version/`.
 After the page scrolled ~90 px, the next press still read `[0, 6]`, and its grab was aimed at the
 new row (y 375). The key is taken from the last *announcement*, and a scroll announces nothing. The
 node and its offsets are unchanged, so keeping the set is the right answer. The earlier plan
 expected a clear here, and that expectation was wrong.

**A crossing is held to the same tests as a grow inside one node, and a CHARACTER step's crossing is
never recorded.** `recordBoundary` used to believe any landing across a node outright, on the theory
that a grow only crosses by snapping. A held `char →` crosses where the finger is. Measured 2026-09-24,
Chrome force-stopped: from `9..15` of `"chrome://terms/"` the grab landed on `0..2`, inside `might`,
and the next press read `boundaries=[2]`. From `9..14`, with 14 seeded by the long-press, it landed on
`0..2` too, three characters on, so no distance test separates it from a snap. After the change,
three presses of three left the set empty. The other crossings now need a known origin and a grow of
more than one character, counted across the seam (`grownAcrossSeam`). The `word →` from `terms`
above still records 1.

**A held character step records NO boundary at all, inside a node as well as across one.** It used to
record its first landing from a known boundary, on the theory that a `TextView` snaps there to the
next word's end. On Chrome that landing is where the grab's 60 px outward detour left the handle.
Measured 2026-09-24 on the error page, Chrome force-stopped: `char →` from 21, the end of
`temporarily` (seeded `[10, 21]`), landed on 23 or 24, inside `down` (22..26), and that offset went
into the set. The next `word →` then started from a "known boundary" mid-word, and a released
walk-back from it recorded 24 as the next word's start. After the change, three presses of three still
ended on 22 in 2 gestures, the set stayed `[10, 21]`, and the `word →` after each landed on 26 twice.
The third run landed on 27. That was a separate defect, a late walk announcement, and it is fixed
(see *From the next word's START* below).

The alternative was to keep the recording and detour the grab toward the anchor, as the word walk
does. It was measured and refused. Chrome then landed on 22 exactly, 4 presses of 4. But on the
`TextView`, the grab from `bravo`'s end announced nothing 2 times of 3 and fell back to the released
path, at 4-7 gestures and 2-9 s a press.

Dropping the recording has cost the `TextView` nothing that was measured. With the outward detour the
grab does not snap there: 6 presses of 6 went 11 -> 12 in one gesture at about 1 s, before and after
the change. The snaps that do happen are recorded by the held snap-through and the released grow.

**A grow snaps only when it STARTS on a word boundary, so a landing counts as a boundary only when
the grow started on one the set already knows.** `SelectionHandleView.updatePosition` snaps only
while `mInWord` is false, and `mInWord` is recomputed from the handle's own offset. From inside a word
the handle follows the finger one character at a time. Measured 2026-09-24 on `alpha bravo charlie
delta echo`: two `char →` took the end to 21, inside `delta`, and a `word →` with a 1.5-character
reach landed on 23. The pad announced that as a word and put 23 into the set. `recordBoundary` now
refuses a grow whose origin is not a known boundary, and logs `not recording <n>`.

**`word →` from such an edge walks the HELD pointer one character at a time until the handle holds
still** (`growToWordEnd`). Once it reaches the word's end, `mInWord` turns false and the handle waits
for the finger to pass the middle of the next word. So a silent push means the edge is on a word's
end, and that is recorded. It takes ONE silent push when the push was sized by a glyph the platform
measured, which cannot stay inside its own cell, and two when it was sized by an average. Same
fixture, same sitting: 21 walked 22, 23, 24, 25, then two silent pushes, so the step ends on 25 in
2.0 s and 6 gestures; with the one-push rule (2026-09-24) the same walk ends on 25 in 2.1 s and 5.
`⇤ word` from there then retraced to 19 in one gesture. From 13 inside `charlie` the walk ended on 19.

**Chrome does not hold at the word's end: it steps on through the space and holds at the next
word's START.** Measured 2026-09-24 on the error page, from 19 inside `temporarily` (10..21): the walk
went 20, 21, 22 one character a push, was silent once at 22, and then jumped to 26, the end of
`down`. So on Chrome the walk stops on a boundary the set already KNOWS, which after a long-press is
the word's own end: three presses of three landed on 21 in 2 gestures. A jump of more than one is
still taken as the step and recorded nowhere.

**From the next word's START, Chrome's walk reads silent and the push lands late.** Measured 2026-09-24
on the error page, Chrome force-stopped: long-press `temporarily` (10..21), `char →` to 22, the start of
`down`, then `word →`. The grab and the second push both read `10..22`. Then the walk let go and handed
the press to the plain grow. By then the second push's announcement of 26, the end of `down`, had
arrived. So the grow started from 26 and went one more, into `or`, and the press reported `26 -> 27`
in 1 run of 3. `releaseThenGrow` now lifts, waits for the announcements to stop, and grows only if the
edge is still where the press began. After the change, 6 runs of 6 reported `22 -> 26` in 2 gestures and
0.8-2.0 s, every one through the late-push branch. The debug target's walk still went `21 -> 25` in 1.

**Where the set knows no end, Chrome's walk stops on the next word's START**, at the first silent
push, which is the one-push rule above. Measured 2026-09-24 on a served copy of the error page's
sentence, Chrome force-stopped each run: long-press `temporarily` (21..32), three `char ←` to 29, then
`word →` with the known-boundary stop switched off for the measurement, which was then the only way to
get a mid-word Chrome edge with no known end (see below; a `char →` from a word's start now gets one). Before: 30, 31, 32, 33, silent once, then a jump
to 37, the end of `down`. After: stopped on 33 in 5 gestures and 1.8 s, three runs of three, recording
33. The next `word →` then grew from 33 to 37 in 2. The stop is a word's start, so the step includes the
space. Shrinking one more to the word's end would assume one space between words, and nothing measures
that.

**A walk back over several characters is sized by the run's outer EDGES, not by its widths added up,
because Chrome's per-character rectangles overlap.** A `char` step from a word boundary, in the
direction of travel, snaps a whole word and walks back. Measured 2026-09-24 on the served sentence,
Chrome force-stopped: `char →` from 21 (the start of `temporarily`) snapped to 32, and the shrink back
aimed at 22 landed on 21, three rounds of three, `Moved(21, 21)` in 12.7 s and 22 gestures. `char ←`
from 32 on the START edge did the mirror. The ten widths of `emporarily` came back as 18, 30, 20, 20,
12, 18, 12, 8, 8, 16, 162 px in all, between carets 150 px apart. Every width is even, i.e. whole page
pixels at 2x, so each rectangle looks rounded out. The finger stopped 12 px short, inside the `t`, and
Chrome rounded the edge back onto the origin. `HandleLocator.characterRun` now returns the run's left
and right edges, and `measuredReach` uses their difference. After the change, three presses of three
each way: `21 -> 22` in 8 gestures and 5-6 s, and `32 -> 31` in 6 gestures and 3.7 s. Most of that time
is the grow's escalation up to the snap. The walk back itself landed in one drag. The debug target's
`TextView` walk-backs (19 -> 12, 14 -> 11, 25 -> 19) still land in one drag.

**Two things made that walk look like a granularity problem when it was not.** It used to land on 22
in one push from 20, which read as Chrome jumping the end. It was the `STEP_PX` = 12 floor on the
walk's reaches, the same floor the held char step had already dropped. The 12 px grab over an 8 px
`l` left the pointer 4 px into the `y`, so the next push, one `y` wide, ended 4 px into the space.
With the floor gone, the grab's usual 60 px slop detour went past the destination first and carried
the handle into `down`: four grabs of four landed on 23, and Chrome kept it there when the pointer
came back. The walk's grab now detours toward the anchor (`grabAndHold(detourBack = true)`). The
debug target's walk is unchanged by both: 21 -> 25 through `delta`, on the hold.

**Each push goes to the next MEASURED caret, not one glyph's width on from the pointer, because the
widths overlap and the pointer drifts ahead.** Measured 2026-10-14 on the rig, Chrome 143, a served
`<p><a>Simple text editors</a>, such as …</p>` under one-line rows: `⇥ word` from `here` (`24..28`)
took the block step onto `0..1` of the link, and the walk went `0..2`, `0..3`, then `0..5`, reported
as a word. The link's carets for offsets 1 to 5 are 56, 64, 100, 122 and 132, and the `i`, `m` and `p`
it crossed are 10, 38 and 24 px wide, about 2 px more than the gaps between carets. The grab put the
pointer 18 px right of the caret, and the pushes took it to 84, 122 and 146, which is 2, 4 and then
6 px further ahead. At 146 it was nearer the caret of 5 than of 4, so the push moved two characters,
and the walk took that as a snap. Chrome keeps the finger's offset from its handle from the touch-down,
so `SelectionDriver.caretAim` puts the pointer at the next caret plus the grab's offset. It falls back
to a width where a caret is unmeasured or on another row. After the change, Chrome force-stopped
before each run:

| presses | before | after |
|---|---|---|
| `⇥ word`, `⇥ word`, `← char` from `here`, 4 runs | `28 -> 5`, inside `Simple`, 5 gestures | `28 -> 7` (`Simple `, the next word's start) in 9 gestures and ~3.5 s, then `7 -> 11` (`text `), `11 -> 10` |
| control: `→ char` ×2 from `alpha` on row 004, `⇥ word` ×2, `← char`, 2 runs | `19 -> 23 -> 28`, `28 -> 27` | the same |
| control: the debug target's `TextView`, `→ char` ×2 from `charlie`, `⇥ word` | `21 -> 25` | `21 -> 25` |

A `TextView`'s rectangles do not overlap, so there the aim is the old one to the pixel. Its walk from
21 landed on 25 at the grab in some sittings and walked 22, 23, 24, 25 in others. The old build did
both, and the grab's coordinates were identical, so that is the grab's sampling (the word-snap entry
in [held-pointer.md](./held-pointer.md)), not this change.

**The phone confirms it (2026-10-14, OnePlus 15, Chrome 154.0.8037.127).** Chrome announced selections
the old way (`seeded from a fresh selection`), so the extended-selection trial was not active. The page
was the rig's, served over `adb reverse`, and Chrome was force-stopped and the service rebound before
each run. On the phone the link is `Rect(56, 1313 - 626, 1401)` and the grab's offset is 31.5 px. The
measured carets for offsets 2 to 8 are 108, 168, 210, 224, 262, 276 and 301. Long-press `here` on row
002 (`24..28`), then:

| press, 3 runs of 3 | result |
|---|---|
| `⇥ word` | the move onto the row landed in `, such as ` and slid onto `0..1` of the link. Each of the seven pushes logged `word walk: aiming at the measured caret of <n>` first, and the first six went `0..2` through `0..7`, one character each. The seventh was silent (`held at 7 after a measured push — a word boundary`), and the press ended `Moved(28, 7, crossedNode=true)` in 3.1-3.3 s and 9 gestures; the screenshot showed `here` and `Simple ` selected |
| `⇥ word` | `7 -> 11` (`text `), grow try 2, 2 gestures, 0.76 s |
| `← char` | `11 -> 10`, 1 gesture, 0.57-0.62 s; the screenshot showed `Simple tex` selected |

No grab logged a side gesture zone. The block step's slide ended at x 117.5 (run 1) or 129.5, and the
walk's grab started at x 125.5, all right of OxygenOS's 84 px strip.

**A caret at the screen's side has no handle, so a step stops on the last caret whose handle stays on
screen.** Chrome draws the END handle right of its caret and the START handle left of it. Measured
2026-10-14 on the rig, Chrome 145, a served `<h2>Encoding 1</h2>` indented so that `Encoding` ends at
x 720, the screen's right edge. `⇥ word` into it walked `0..2` … `0..7`. The push for caret 8 was aimed
at 720 plus the grab's 18 px and clamped to 719, which Chrome reads as caret 7. The walk then took the
silence as a hold and recorded 7 as a word boundary. A hand drag that grabbed the handle 4 px from its
caret did reach 8, and Chrome then drew no END handle at all. The next `← char` grabbed at 719 into
nothing, ended `InEdgeZone`, and taught the side-zone verdict that the ROM swallows touch-downs. So
`SelectionDriver.caretPastScreen` asks whether the next caret on the same row is within 2 dp of the
screen's side (`SCREEN_EDGE_HANDLE_DP`). A grow there ends `PastScreenEdge` with nothing touched ("the
next character is at the screen's edge"). The word walk stops on the caret before it, records no
boundary, and reports `Moved` with `stoppedAtScreenEdge` ("stopped at the screen's edge"). Chrome
force-stopped before each run:

| presses | before | after |
|---|---|---|
| long-press `charlie`, `⇥ word` ×2, 6 runs | `36 -> 7` in 11 gestures, `boundaries=[7]` | `36 -> 7` in 10 gestures, `stoppedAtScreenEdge`, `boundaries=[]`, 4 runs; the other 2 are the cold-`<h2>` block step below |
| then `→ char`, `⇥ word` | `7 -> 7` in 2 gestures, "didn't move" | `PastScreenEdge` in 6-12 ms, 0 gestures |
| then `← char`, `→ char` | not measured | `7 -> 6 -> 7`, 1 gesture each |
| control: one-line rows, `here` on row 002: `→ char`, `← char`, `⇥ word` ×2 | `28 -> 1 -> 28`, `28 -> 4 -> 7` | the same |
| control: the debug target's `TextView` from `bravo` | `11 -> 12 -> 11`, `⇥ word` to 19, 25, 30, then `AtDocumentEdge` | the same |

In 2 of the 6 cold runs the block step into the heading read its caret from the `<h2>`'s padding box
on the second line (`growing into the next one at (94.5, 1019.0)`), landed on `0..9`, and never
reached the walk. That is older than this change and tracked on its own.

**The phone confirms it (2026-10-14, OnePlus 15, Chrome 154.0.8037.127).** Chrome announced selections
the old way (`seeded from a fresh selection`), so the extended-selection trial was not active. The rig's
indented `<h2>` does not keep its shape on the phone, so the page was `<p>Para N has charlie.</p>`, each
followed by `<h2>Encoding<br>N</h2>` with `text-align: right` and `margin: 100px -16px 0 0` (26 px bold).
`Encoding` then ends at x 1272, the screen's right edge. Chrome was force-stopped and the service rebound
before each run. Long-press `charlie` (`11..18`), then:

| press, 3 runs of 3 | result |
|---|---|
| `⇥ word` ×2 | `18 -> 19`, then the block step onto `0..2` and the walk `0..3` … `0..7`; `the next caret is at x 1272.0, where its handle would be drawn off the screen — stopping on 7`, `Moved(19, 7, crossedNode=true, stoppedAtScreenEdge=true)` in 3.3-3.4 s and 10 gestures; the status line read `stopped at the screen's edge`, and the screenshot showed `Encodin` selected |
| then `→ char`, `⇥ word` | `PastScreenEdge` in 4-14 ms, 0 gestures; the next press read `boundaries=[]` |
| then `← char`, `→ char` | `7 -> 6 -> 7`, 1 gesture each, 0.57-0.74 s. Both grabs (x 1245.5 and 1193.5) were in OxygenOS's right strip, rose 42 px first, and were answered |

A first try of the page kept `Encoding 1` on one line (`white-space: nowrap`, `html{overflow-x:hidden}`),
so the `g` ran past the screen's edge. There Chrome scrolled the page sideways under the walk: the heading's
box went from x 56 to 7. The walk went on to `0..8`, then jumped to `0..10`, the heading's end
(`Moved(19, 10)`), and `stoppedAtScreenEdge` never fired. Where the content can scroll sideways, the word
is not at the screen's edge.

**The same hold catches a released `word →` from a word's end: one character on is the next word's
START, not a step.** Measured 2026-09-24 on the served seven-line paragraph, Chrome force-stopped:
from 43, the end of `of`, a 1.5-glyph reach landed on 44, the start of `selecting`, and the pad used to
report that as the word. A `TextView` never lands there from a boundary; it announces nothing until the
middle is passed. So `growOneUnit` now takes a one-character landing from a known boundary as Chrome's
hold (`landedOnNextWordStart`). It records the hold as a boundary and escalates from the ORIGIN's
handle, so the reaches follow the schedule a silent try would have had. It also records wherever the
resumed try lands, because from the hold Chrome snaps by word. Three presses of three: 43 -> 53
(`selecting`) in 5 gestures and 2.2-2.6 s, and 53 -> 55 over the one-letter ` a` in 2 gestures. The
next press then starts on a known boundary instead of falling into the walk. The one case it gets
wrong is a one-letter word grown from its own START, where +1 really is the word; the press then ends
a space too far.

**A word grow's drag goes straight at its reach: the slop detour must not travel PAST it.** Every
released drag used to detour 32 px (twice the touch slop) beyond the handle before coming back, so a
miss reads as a scroll rather than a tap. Chrome sees that visit. From 40, the end of `frustration`, the
detour passed the middle of `of` (41..43) and snapped to its end, and the return shrank one character at
a time to the finger: `word →` landed on 42, mid-word, three cold runs of three, and 42 went into the
set as a snap. `growOneUnit` now drags word grows with `pastTarget = false`, which keeps the detour at
the reach, or at one pixel past the touch slop when the reach is shorter. Measured 2026-09-24 on the rig,
Chrome force-stopped before each run, three `word →` from `frustration`, three runs of three: 40 -> 41,
escalated to 43 (`of`) in 2 gestures and 0.7 s; 43 -> 53 (`selecting`) in 5; 53 -> 55 (` a`) in 2. The
set held `[29, 40, 41, 43, 44, 53]` and nothing mid-word. The debug target's `TextView` went 11 -> 19 ->
25 -> 30 from `bravo`, every press exact. Two variants were measured and refused. A detour toward the
anchor was exact on Chrome, but on the `TextView` it put the handle back inside `bravo`, and from mid-word
the grow is character-granular (11 -> 12 -> 14, recorded). A 1 px pull-back before the lift changed
nothing on Chrome, so it is not there.

**`word ←` onto the anchor does NOT collapse the selection — a dragged handle has a one-character
floor.** This paragraph used to claim the opposite, reasoned from the desktop's `Ctrl+Shift+Left` and
never measured. Measured 2026-09-23 on the rig, three times from two different starting selections,
identical every time: the retrace picks the anchor correctly, the first drag gets to within one
character of it, and every gesture after that accomplishes nothing while the reach escalates.

```
WORD_LEFT edge=END at 12..19 moving=19 srcLen=30 oneLine=true boundaries=[12, 19]
 shrink 1: 19 -> target 12, lose 7 x 19.0px, reach=-126.35 -> 12..13
 shrink 2: 13 -> target 12, lose 1 x 19.0px, reach=-22.8 -> nothing
 shrink 3..8: identical, reach escalating -33.25 -> -85.5 -> nothing
WORD_LEFT -> Moved(fromOffset=19, toOffset=13) in 3648ms, 8 gesture(s)
```

**The control is what makes it the platform's floor rather than the retrace's arithmetic**: a plain
`char ←` from that same one-character selection also moves nothing and reports `HandleLost` in 627 ms.
So the other half of the old claim — "a char step from a one-character selection has always done the
same" — is false in the same direction. The target app keeps the last character selected and its
handles up; nothing goes blind, and the pad says `moved 19 → 13`, which is honest.

**On Chrome the floor is not a floor: the correction onto the anchor CROSSES it.** Measured
2026-09-24 on the served seven-line paragraph: `word ←` from `23..28` (`small`) reached `23..24` on
the first drag, and the correction onto 23 carried the handle over the anchor to `22..23`, the space
before the word, reported as `HandleLost`. The selection was no longer the one the user made.

**So `word ←` now targets the floor, never the anchor** (`shrinkByWord`): a retrace whose nearest
boundary IS the anchor aims one character short of it, and a press that starts one character from
the anchor touches nothing and ends `AtFloor` ("one character left — the app keeps it"). Measured
after the change, Chrome force-stopped each time, three runs of three: `28 -> 24` in 1 gesture and
0.4-0.9 s, then `AtFloor` in 0 ms and 0 gestures. The `TextView` START edge does the same from
`12..19` after a swap: `12 -> 18` in 1 gesture, then `AtFloor`. A boundary short of the anchor is
still the target: from `23..40`, `word ←` went to 29 and then 28, as before.

The floor applies only while the anchor is known to be in the announcing node. That is the node
of the last fresh selection (`anchorNodeKey`). After a grow into the next node, Chrome announces
`0..1` in THAT node's frame, and the `0` is where the node starts, not the anchor. A shrink from there
legitimately crosses the seam, so it is left alone: from `terms` grown into the paragraph, `word ←`
from `0..1` still crossed back to `9..14`.

The `TextView` END edge does the same, measured 2026-09-24 once the toolbar lookup stopped taking
the handle's own window for the toolbar: from `6..11` (`bravo`), `word ←` went `11 -> 7` in 1 gesture,
and the next one ended `AtFloor` with 0 gestures.

**`← char` and `→ char` stop on the same floor since 2026-12-31** (`oneCharacterLeft`, `ShrinkFloor`), before anything is
touched. Measured on the rig, Chrome 145, 320 dpi, Chrome force-stopped and the service rebound before each run:

| one character selected | before | after |
|---|---|---|
| in one node, END, `← char` | crossed the anchor: `4..5` became `3..4`, `HandleLost` in 1.2 s | `AtFloor`, 0 gestures, 2 runs of 2 |
| in one node, START, `→ char` | crossed: `5..6` became `6..7`, `HandleLost` in 1.3 s | `AtFloor`, 2 of 2 |
| the `.` of `<p>Some <span>text</span>.</p>`, START | 13 gestures, `HandleLost` in 6.7-7.2 s, the selection intact | `AtFloor`, 3 of 3, and 3 of 3 for the END after `⇄ swap` |
| the first letter of a link, START, then the END after `⇄ swap` | START: crossed, `HandleLost`; END: crossed into the text before the link and said it moved | `AtFloor` both |
| the `4` of a `[4]` citation, both edges | not run | `AtFloor` both, 1 run |
| the debug target's `TextView`, START | not run | `AtFloor`, 1 run |

The presses that must still move did: `1 -> 33` back into the block before, `1 -> 4` back out of the `.` into the
`<span>`, `[4]` both ways, and a grow away from the floor. The press takes 1-12 ms.

**The anchor's offset comes from `anchorOffsetIn`, and `⇤ word` uses it too.** The announcement says it where the anchor's node
announced it. A re-homed START is read in the paragraph's frame while its anchor was announced from a hidden piece, or the
other way round after a swap, and there it is counted from `anchorAt` with `HandleLocator.shiftBetween`. Do not use
`lastSeenInNode` for it: only announcements between presses reach it, so it lacks a node the pad moved an edge into, and
is out of date for an edge the pad moved within one. Where the anchor is not known the press goes ahead as before. A hidden
selection (`HiddenSelectionProbe`) is not checked by the character step, because its anchor can be an estimate one character
out, and a refusal there would be wrong with two characters selected.

**Chrome does not select a one-letter word on a long-press** (`a`, `W`; 145, rig), so a test starts from a two-letter one.

**A walk-back correction that Chrome answers with the SAME offset is a silent one, and has to lengthen.**
Chrome re-announces the selection during a drag and settles back, so `awaitChange` returns a snapshot
rather than nothing. `walkBackTo` used to lengthen its reach only when nothing was announced, so it reset
its silent count and repeated the identical drag. Measured 2026-09-28 on the rig, a served page of
one-line rows: long-press `bravo` (`14..19`), END dragged by hand to 22 inside `charlie`, `⇤ word`. The
first drag landed on 20, one short of the 8 px space, and seven more went to x 340.8 and announced
`14..20` each time (`Moved(22, 20)` in 2.9 s and 8 gestures). An unchanged offset in the same node now
counts as a silent probe. After the change, Chrome force-stopped before each run, three runs of three:
`22 -> 20 -> 20 -> 19`, the third drag 4.4 px longer, in 3 gestures and 1.06-1.11 s. The debug target's
`TextView` retrace (`charlie`, three `char →`, `⇤ word`) still went `22 -> 19` in 1 gesture.

**A word step with no known boundary is one character step, and it leaves a block as `← char` does.** A block's outer caret has
no usable range: an END on the first caret is announced `0..0`, which reads as no selection, and a START on the last one
`0..length`, which reads as the first caret. `shrinkByWord` used a released drag of a character and a half
(`growOneUnit`), which ended on both. It now uses `heldCharacterStep`, whose block step goes to the outer caret of the
text next to the block. That caret is a word's edge, so the pad reports a word step there, and "this word's edge isn't known yet"
elsewhere. Measured 2026-12-31 on the rig (320 dpi, Chrome 145), Chrome force-stopped before each run:

| page, long-press `words`, presses | before | after |
|---|---|---|
| `<p>Some words</p><p>Go</p>`, `⇥ word`, `⇤ word` ×2, `→ char`, `← char` | `10>2`, `2>1`, `HandleLost`, then no selection, twice | `10>2 2>1 1>10 10>1 1>10`, 1-2 gestures a press after the first, 5 runs |
| `<p>Go</p><p>Some words</p>`, `⇄ swap`, `⇤ word` ×2, `⇥ word` ×2, `← char`, `→ char` | `5>0 0>0`, `HandleLost` in 12 gestures and 8.1 s, `InEdgeZone`, `HandleLost` | `5>0 0>0 0>1 1>0 0>1 1>0`, the same, 5 runs |
| `Go` in an indented `<h2>`, in a list, after a `<br>`, after two | `HandleLost` in each | as the first row, 1 run each |

"Before" is 1 run each. The handset profile (560 dpi, Chrome 155) gives the same offsets on the first two pages, 1 run each. Its page with one
`<br>` ended `InEdgeZone`, the END after a break of [line-breaks.md](./line-breaks.md), and now goes `10>13 13>11 11>10`. Nine controls on the rig gave the offsets of the build
before: citations, wrapped rows, a wrap space, code blocks and the debug target's `TextView`. `⇤ word` ×2 back into a code block, which had ended `HandleLost`,
now goes `2>1 1>11`. `⇟ page` over indented headings was run on the new build only, and moved.

**`⇥ word` from the end of a row takes the next row's first word in one touch** (`jumpOntoRowThenGrow`, the END on Blink). It used to lift on
the word's first caret and grab again, and after a line break the handle is not always drawn there. Chrome decides between words and characters by where
each touch event finds the edge. Measured 2026-12-31 on the handset profile, Chrome 155, by hand from the end of `one` above `function`: ONE
event from the handle to 2, 3 and 4 characters into the next row gave the word's start, silence and silence, and to 5 characters `20`, the word's end. Any event
in between, on the way down or along the first row, and the same drag grew by characters. So the stroke lasts 1 ms
(`HeldPointer.JUMP_MS`), which leaves the touch-down and one move, and the pushes after it go along the new row. `11>20` took
3 gestures and 1.2 s. The START and apps that are not Blink still lift in between.

From a side gesture zone the stroke has to rise first ([screen-edge-zones.md](./screen-edge-zones.md)). Since 2027-01-01 the rise is a stroke of its own (`HeldPointer.grab`, `jump`), and the jump is the
next link. The rise stays on the first row and leaves the END where it is, so Chrome still grows by words from there. **That link has to last 1 ms too**: with the usual 60 ms
the framework seems to put points between, and the grow went by characters and ended inside the word, `15>20` and `15>21` where the word ends at 22 and 23 ([line-breaks.md](./line-breaks.md) has the runs).

**One announcement, two handle places.** For the same `0..0` Chrome draws the END at the end of `words` or under `Go` itself. So `endBeforeSeam`
cannot read a `0..0` as the end of the text above when that is on another row. It was tried, and the next press dragged the
bare page. A step has to keep off that caret instead. An END the user drags there by hand is looked for: [outer-carets.md](./outer-carets.md).

Not measured on the phone.
