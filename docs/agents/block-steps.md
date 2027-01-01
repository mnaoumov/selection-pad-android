# A step from one block into the next

**From a block's last caret the next character is in another BLOCK, on another row, and a reach
along the row has nothing to enter.** Measured 2026-10-01 on the rig, a served page of one-line `<p>`
rows, `delta` (`28..33`, the END on the row's last caret): `word →` grew sideways eight times and
`char →` pushed six times, all silent, on Chrome 143 and on Chromium r1709360 alike. `crossRowDelta`
cannot help, because it only changes row inside one wrapped node. So `SelectionDriver.blockStep` finds
the neighbouring text node in the tree (`HandleLocator.adjacentNodeCaret`, geometry and length only)
and travels to its row. Three things about that had to be measured:

- **The neighbour's first caret is announced as an EMPTY range.** A hand drag of the END handle onto
 row 004's caret 0 was announced `0..0` in row 004's frame, which the pad reads as no selection, and
 every press after it said so. The same drag onto caret 1 was announced `0..1`, exactly. So a grow
 goes ONE character into the next block. A shrink back out (END at `0..1`, `char ←`) goes on to the
 previous block's END rather than stopping on that empty caret. The START edge mirrors both.
- **The order of the two moves is what makes it land.** A grab aimed straight at row 004's caret 1
 was announced `0..0`. Going straight down onto the row first (`0..33`), then sliding left onto the
 caret, was exact on `0..1`, because along the new row that slide is a shrink. A shrink back
 goes the other way round: along its own row first, then onto the other row.
- **A `<p>`'s inline text node reports the `<p>` as its parent, and the `<p>` reports NO children.**
 So the walk climbs past a parent that does not list the node. What it finds next is the next `<p>`,
 whose box is the block's (`32..688`, against the text's `32..502`). Its first per-character ask is
 refused, so the primer asks it on the announcement. Where the second ask is refused too, a one-line
 block is placed by its average, which is good for the row. The slide along the row is aimed again
 from the landing's own geometry.

Measured after the change, Chrome force-stopped before each run:

| presses | result |
|---|---|
| `char →`, `char ←` from `delta` on row 003, three cold runs | `33 -> 1` (row 004) then `1 -> 33`, 2 gestures, 0.85–1.0 s each |
| `char →` ×2, `char ←` ×3 after that | `1 -> 2 -> 1`, then `1 -> 33` back into row 003, all exact |
| `word →` ×2 from `delta` | `33 -> 4` (row 004's `row `, 1.9 s, 4 gestures), then `4 -> 7` |
| START edge from row 004's `0`: `char ←`, `char →`, `word ←` | `0 -> 32` (row 003), `32 -> 0`, `0 -> 28` (`delta`'s start) |
| `char →`, `char ←`, `word →` from row 006 into the wrapped paragraph | `33 -> 1` (`A`), `1 -> 33`, `33 -> 2` |
| the same END sequence on Chromium r1709360 | identical, press for press |

The word grow ends on the next word's START (`row ` with its space), because after the crossing the
edge is mid-word and Chrome's word walk steps on through the space (the word-walk entries in [word-steps.md](./word-steps.md)). Two
controls are unchanged. `chrome://terms`'s inline seam, which is on ONE row, went 14 → 15 → 1 → 15 → 14
in one gesture each, with no block step. And a `TextView` never takes one, because its selection
cannot leave its view (`blockStep` is Blink-only).

**A grab whose move is straight up or down takes no sideways detour.** The grab's slop detour is
horizontal, toward the destination's side. A block grow's first move has no horizontal travel, so the
detour went right. For a START at a row's first caret, that is a shrink. Measured 2026-10-13 on the rig,
Chrome 143, a served page of one-line `<p>` rows with a 16 px margin. Long-press `row` on row 002, `⇄ swap`,
`⇤ word` to `0..8`, then `← char`. The grab at x 14 detoured to x 31, and Chrome moved the START to 1 and
held it there through the move up. The press reported `Moved(0, 1)`, one character the wrong way. A
detour to the left is no better: it was clamped to x 0, and from there Chrome stopped following the drag.
Hand drags with `input motionevent` showed both, and a straight move up from the handle put the START on
row 001. So `HeldPointer.grab` skips the detour when it is short (Blink) and the move's own vertical travel
is past the slop. The page steps' held drags are vertical too, so they lost their detour as well. After
the change, Chrome force-stopped before each run:

| presses | result |
|---|---|
| `← char`, `→ char`, `← char`, `← char` from `0..8` of row 002, 3 runs | `0 -> 19` (row 001, 2 gestures, ~1.0 s), `19 -> 0`, `0 -> 19`, `19 -> 18` |
| control: END `→ char`, `← char`, `⇥ word` from `here` on row 002, 2 runs | `20 -> 1 -> 20`, then `20 -> 4`, as before |
| control: `⇟ page` ×2, `← char`, `→ char`, `⇞ page`, `⤓ end`, `← char`, 2 runs | one band each, `8 -> 7 -> 8`, `end` to row 040's 20, then `20 -> 19` |
| control: the debug target's `TextView` from `bravo` | `11 -> 12 -> 11`, `11 -> 19`, `⇟ page` `19 -> 30`, `30 -> 29 -> 30` |

**The phone confirms it (2026-10-14, OnePlus 15, Chrome 154).** Chrome announced selections the old way
(`seeded from a fresh selection`), so the extended-selection trial was not active. The page was a served
page of one-line `<p>Row 0NN has alpha bravo here</p>` rows, 20 px, `padding-top: 300px`, so each row's
text node has the `<p>`'s block-wide box (`56..1218`). Long-press `has` on row 003 (`8..11`), then `⇄ swap`
and `⇤ word` ×2 to `0..11`. A long-press on `Row` itself seeds nothing, because a first word looks like a
drag into the node, and the swap after it then refuses (`EdgeUnknown`); since 2026-10-30 a long-press after
a clearing tap seeds it ([*After a swap on a selection spanning nodes*](./selection-events.md)). Chrome was force-stopped before
runs 2 and 3:

| press, 3 runs of 3 | result |
|---|---|
| `← char` from row 003's first caret | grab at (24.5, 1866) `via 24.5 to 24.5`, no detour, inside the left side zone and answered; first move `-> 0..28` of row 002, then `27..28`, `Moved(0, 27, crossedNode=true)` in 2 gestures and 0.98-1.00 s; the screenshot showed the `e` of row 002's `here` and row 003's `Row 003 h` selected |
| `→ char` back | `27 -> 0` of row 003, 2 gestures, 0.81-0.84 s |
| `← char` again | `0 -> 27` of row 002, 2 gestures, 0.97-0.98 s |
| control: END on `here` (`24..28`) `→ char`, `← char`, then `⇟ page` ×2, `← char`, `→ char` | `28 -> 1` of row 004 in 2 gestures and 1.09 s, `1 -> 28`; each page one band (`scrolled 1362 of 1393`, `1799 of 1823`), its drag straight down (`via 1028.5 to 1028.5`), the column kept (`28 -> 28`); `28 -> 27 -> 28`, 1 gesture each |
| control: the same from the START on `here` (the swap carried over) | `24 -> 25 -> 24`; the first `⇟ page` crossed the anchor and moved the END from then on, and the second landed one column short (`24 -> 23`); `23 -> 22 -> 23` |

**On a real article the next block's first row is several nodes, and the step lands in the wrong one.**
Measured 2026-10-05 on the handset (Chrome 154, the extended-selection flag Disabled), on Wikipedia's
`Text_editor`. From `cost.`, the END on 143 of 143, `char →` was announced `Moved(143, 1, crossedNode=true)`
in 2 gestures and 0.96 s. But the next paragraph opens `As ` (3 characters), then the link
`source code` (11), then ` is text, …` (58). The straight-down move landed in the 58-character node,
under the handle's column, and the slide aimed at that node's offset 1. The selection grew by
`As source code ` rather than by `A`. `char ←` from there (`1 -> 11`, the end of `source code`) and
`word →` (`11 -> 3`, onto ` is`) were each exact in 1 gesture. The rig's rows were one node each, so
the rig could not show this.

**So the slide aims at the NEIGHBOUR's caret unless the move landed in the neighbour, and a landing in
any other node of the row is moved onto it.** The tree walk's answer carries the neighbour's length and
box (`NeighbourCaret`). A landing is that node when the length matches and the columns overlap. The row is
not compared, because the walk read row 002's `<p>` at y 479..517 and the announcement from inside it
gave y 525..563 for the same 33 characters. `crossedTarget` counts one character into whatever node the
edge is in, so a landing in the wrong node used to pass as the step. Now `intoTheNeighbour` moves the held
pointer by the distance between the landed handle and the neighbour's, up to twice, and lets go if the
edge is still elsewhere. Measured 2026-10-05 on the rig, Chrome force-stopped before each run, a served
page with `<p>As <a>source code</a> is text, …</p>` and `<p>Al <a>link</a> then more text after it.</p>`
under one-line rows:

| press | old build | new build |
|---|---|---|
| `char →` from `delta` into `As …`, 3 runs | slid to x 278 (` is text`'s offset 1) twice → `0..4` of ` is text`; once `0..3` of `As ` | `0..3` of `As `, walked back to `0..1`, 8 runs of 8, 3 gestures, ~1.05 s |
| `char →` from `delta` into `Al …`, 3 runs | slid to x 146 twice → `0..1` of ` then …`, i.e. grew by `Al link ` | `0..1` of `Al `, 6 runs of 6, 2 gestures, ~1.0 s |
| `char ←` back out of `As ` / `Al ` | not measured | `1 -> 33` of the row above, 9 of 9 |
| one-line rows, `char →`, `char ←` ×2, `word →` | as before | `33 -> 1 -> 33 -> 32 -> 33`, 3 runs of 3 |
| `word →` ×2 from `delta` into `As …` | not measured | `33 -> 3` (all of `As `), then `3 -> 6` |

The correction move itself fired only in one run of a build whose node test also compared rows and so
misread row 002 as another node: from `0..2` it moved the pointer 18 px and landed on `0..1`, the
target, in one move. No landing in a wrong node has occurred with the final test, so that branch is
unproven against a real wrong node.

**The phone confirms the slide (2026-10-05, OnePlus 15, Chrome 154.0.8037.92 with the extended-selection
flag Disabled, `en.m.wikipedia.org/wiki/Text_editor`).** This was the same case that failed on the phone before.
Long-press `cost` (`138..142`), then `char →` to 143 in 1 gesture and 0.73 s. Then `char →` again: the
straight-down move landed in the 58-character ` is text, …` node (`0..19`) and logged `landed in another
node ... sliding to the neighbour's caret`. The slide then landed on `0..1` of the 3-character `As `, and
the screenshot showed `A` highlighted and nothing else. That took 2 gestures and 0.95-0.97 s. `char ←` from
there logged `srcLen=3` and went `1 -> 143`, back onto `cost.`, in 2 gestures and 0.82-0.85 s. Each
direction worked 3 runs of 3. On the phone the slide alone was enough. The correction move (`moving the
pointer`) never fired, so it is still unproven against a real wrong node.

**When the next block's text starts RIGHT of the handle's column, the move down lands on its first
caret, and the slide onto caret 1 is a grow, so it goes on to the row's far end first and slides back.**
Measured 2026-10-14 on the rig, Chrome 143, a served page of one-line `<p>`s, each followed by an `<h2>`
indented with `padding-left` (`margin-top: 160px`, so both are on screen). The tree walk's neighbour is
the `<h2>`, whose box is its padding box (`21..576`), not its text (`576..720`). From a paragraph's last
caret, `→ char` went straight down at the handle's column, x 466, and landed on `0..0` of the heading's
text node. That is the heading's first caret, left of the text. The slide right to x 614 was a grow from
a word's start, which Chrome holds, so it stayed on `0..0`, and the lift collapsed the selection
(`HandleLost`, then "the pad cannot see a selection"). `intoTheNextBlock` now hands an empty landing
whose length is the neighbour's to `pastTheNearCaret`. That moves the held pointer to the landing's own
row end (a grow, `0..8`), then back onto caret 1 aimed by the landing's own geometry (a shrink), which is
what `intoTheBlock` does for a page drag. The neighbour is then rebuilt from the landing, so its padding
box is never used again. Chrome force-stopped before each run:

| press | old build | new build |
|---|---|---|
| `→ char` from `charlie.`'s end (36) into `Encoding 1`, 3 runs | `0..0`, then `HandleLost` in 868 ms, 2 gestures | `36 -> 1` in 1.34-1.41 s and 4 gestures (the slide lands on 3 and walks back released) |
| then `→ char`, `← char`, `← char` | blind | `1 -> 2 -> 1`, 1 gesture each, then `1 -> 36` back into the paragraph, 2 gestures |
| `⇥ word` from 36 | not measured | the same crossing, then the word walk to `0..7`; `Encoding` ends at the screen's edge, so its last caret cannot be aimed at |
| START mirror: `Go far now` indented above `Para 1 is short.`, START on its 0, `← char`, `→ char`, `← char` | not measured | `0 -> 15 -> 0 -> 15`, 2 gestures each. The move up lands on `0..16`, not empty, so the new path does not fire |
| controls: one-line rows `here` `→ char`, `← char`, `⇥ word`; the debug target's `TextView` from `bravo` | as before | `28 -> 1 -> 28`, `28 -> 4`; `11 -> 12 -> 11`, `11 -> 19` |

**The phone confirms it (2026-10-14, OnePlus 15, Chrome 154).** Chrome announced selections the old way
(`seeded from a fresh selection`), so the extended-selection trial was not active. The rig's page zooms
out on the phone, and there the heading's text starts left of the paragraph's end. So the page was
reshaped: `<p>Para N has charlie.</p>`, each followed by an `<h2>Encoding N</h2>` with
`padding-left: 210px` (26 px bold, `margin-top: 160px`). The paragraph ends at about x 607 and
`Encoding` starts at about x 795, and `1` wraps onto a second line. Chrome was force-stopped and the
service rebound before each run. Long-press `charlie` (`11..18`), then:

| press, 3 runs of 3 | result |
|---|---|
| `→ char` | `18 -> 19`, 1 gesture, 0.73-0.74 s |
| `→ char` | `the move onto its row left the edge on the neighbour's near caret — on along its row to (1248.0, 2186.0) first, then back`, then `along the row -> 0..8, then back to (874.5, 2186.0) -> 0..1`, `Moved(19, 1, crossedNode=true)` in 3 gestures and 1.21 s; the screenshot showed `charlie.` and the heading's `E` selected |
| `→ char`, `← char`, `← char` | `1 -> 2 -> 1`, 1 gesture each, then `1 -> 19` back into the paragraph, 2 gestures, 0.91-0.95 s |
| control: one-line rows, `here` on row 002, `→ char`, `← char`, `⇥ word`, 1 run | `28 -> 1 -> 28`, 2 gestures each; `28 -> 4` in 6 gestures, with no move along the row |

No press ended `HandleLost` or said `cannot see a selection`.

**On a cold Chrome the tree walk places that heading's first caret by its PADDING box, so the move
lands on its second line, and the landing is read as the heading's text by its length and rows.** The
`<h2>`'s first per-character asks can both be refused, and then `adjacentNodeCaret` falls back to the
box's average. The box is `Rect(21, 909 - 576, 991)`, the padding box, so the caret came out at its
LEFT edge and its bottom, `(76.5, 991)`, which is left of `1` on the heading's second line. The move
there landed on `0..9` of the heading's text node (`Rect(576, 909 - 720, 991)`). `NeighbourCaret.holds`
compares columns, which do not overlap, so the corrections were aimed by the padding box, off the
screen (x -405, then -904.5), and the press ended `Moved(36, 9)` with `Encoding ` selected. Now
`NeighbourCaret.isTextBesideBox` takes a landing with the neighbour's length and the same top and bottom
as the neighbour, in other columns, as the neighbour, and it goes through `pastTheNearCaret`. The slide
back onto caret 1 now takes the caret's own row when that differs from the pointer's (`caret 1 is -41.0px
off the row the pointer is on`). Measured 2026-10-14 on the rig, Chrome 145.0.7632.218 force-stopped
before each run, long-press `charlie` in `Paragraph 1`:

| presses | before | after |
|---|---|---|
| `⇥ word` ×2, 6 runs | padding-box placement in 2 of 6, `Moved(36, 9)`, `Encoding ` selected | padding-box placement in 4 of 6, each `0..9 -> 0..10 -> 0..1`, then the word walk to 7 (the screen's edge), 9 gestures; the other 2 measured, unchanged (10 gestures) |
| `→ char` ×2, `← char` ×2, 15 runs | not measured | `35 -> 36 -> 1 -> 36 -> 35` in all 15, the crossing in 3-4 gestures; the padding-box placement in 4 of them |
| controls: one-line rows, `bravo` `⇥ word`, `→ char`, `← char`, `⇥ word`, 2 runs; the debug target's `TextView` from `bravo` | as before | `23 -> 28 -> 1 -> 28 -> 4`; `11 -> 12 -> 11`, `11 -> 19` |

An earlier batch of 4 `→ char` runs, whose logs were not kept, ended two presses `HandleLost` (the
second `→ char` once, and a `← char` once). 15 logged runs after it did not repeat either.

**The phone has no regression, but the padding-box placement never happened there, so the fix's branch
did not fire (2026-10-14, OnePlus 15, Chrome 154.0.8037.127).** Chrome announced selections the old way
(`seeded from a fresh selection`), so the extended-selection trial was not active. The rig's page zooms
out on the phone, so it was reshaped: `<p>Para N has charlie.</p>` and `<h2>Encoding N</h2>` with
`padding-left: 210px` and `padding-top: 120px`. `Encoding` starts at about x 795, right of the END's
column (x 609), and `1` wraps. On the phone the heading's text node reports the `<h2>`'s block-wide box
(`Rect(56, 1397 - 1218, 1614)`), and the tree walk finds that same box. So the walk and the landing
cannot disagree about which box is the text's. Chrome was force-stopped and the service rebound before
each run. Long-press `charlie` (`11..18`), then:

| presses | result |
|---|---|
| `→ char` ×2, `← char` ×2, 4 runs of 4 | `18 -> 19 -> 1 -> 19 -> 18`; the crossing landed on `0..0` and went `along the row -> 0..8, then back … -> 0..1` in 3 gestures and 1.2 s; the step back out took 2 gestures |
| `⇥ word` ×2, 3 runs of 3 | `18 -> 19` (the block's last caret) in 1 gesture, then `19 -> 8` in 11 gestures and 3.6 s; the screenshot showed `charlie.` and `Encoding` selected |

In every run the walk read the heading's first caret as measured (`puts the caret at (847.0, 1506.0)`,
the first line's bottom), never by its average, so `isTextBesideBox` is still shown only on the rig.

**An END on the caret after a node-ending wrap space has no handle, so a step skips that caret.**
On the phone (2026-10-14, Wikipedia's `Text_editor`) the lead's `, such as ` (10 characters, one line)
ends in the space the line wraps at, and the link `Notepad` starts the next line. From `as` (`7..9`),
`→ char` found no rung: the node is one line, so `crossRowDelta` declines, and 9 is not its outer caret,
so `blockStep` and `inlineNeighbour` decline. Six pushes along the row announced nothing. The rig
reproduces it with a served `<p><a>Simple text editors</a>, such as <a>Notepad</a>, are common on
desktops.</p>` (20 px, 16 px margins), which wraps after `as `. Hand drags (`input motionevent`) show
the trap:

- Straight down from the END handle, then left onto `Notepad`'s first caret, landed on `7..10`. That
  is the caret after the space, and Chrome then drew no END handle. A drag from where it would be, at
  the line's end or at the next line's start, touched the page (the second collapsed the selection),
  and every press after it ended `ColumnUnknown`.
- From `0..1` of `Notepad`, a drag back onto its caret 0 was announced `7..10` again.
- A START there is drawn at the next line's start when it is announced in `Notepad`'s frame (`0..len`). Announced as the
  end of the text above, it has no handle either: [row-starts.md](./row-starts.md).

So for the END the caret is skipped. `blockStep` also leaves the node from one short of its end when
the last character has no box and the one before it has (`HandleLocator.onlyBlanksBeyond`, asked twice
so a cold node does not pass). It goes one character into the next node, past the space. The mirror is
`← char` from `0..1` of `Notepad`: `adjacentNodeCaret` reads the previous node's last caret from the
character inside the space and names it (`NeighbourCaret.visible`). The target is then counted from that
character (`blockTarget`), so the step lands on 9, not 10. The START keeps the plain block step. Line breaks
are the same case, on both edges: [line-breaks.md](./line-breaks.md). Measured
2026-10-14 on the rig, Chrome 143 force-stopped before each run:

| press | before | after |
|---|---|---|
| `→ char` ×2, `← char` ×2 from `as`, 6 runs | `Moved(9, 9)` in 2.5 s and 8 gestures | `9 -> 1` (`Notepad`'s `N`, 2 gestures, ~1.0 s) `-> 2 -> 1 -> 9` (2 gestures, ~0.9 s) |
| `← char` from a hand drag onto `0..1` of `Notepad` | `Moved(1, 9)` in 2.8 s and 9 gestures (it wanted 10) | `1 -> 9` in 2 gestures |
| `⇥ word` from `as`, 4 runs | `HandleLost` | `9 -> 2` of `, are …`, the next word's start, as the word walk ends on Chrome; 9 gestures, ~3.1 s |
| START: `⇄ swap`, then `→ char` from 9, `← char` ×2 | not measured | `9 -> 0` of `Notepad` (2 gestures), `0 -> 9`, `9 -> 8` |
| controls: `have` wrapping inside one node; row 002's `here` into the next block; the debug target's `TextView` | as before | `36 -> 37 -> 36`, `⇥ word` `36 -> 45`; `28 -> 1 -> 28`; `11 -> 12 -> 11`, `11 -> 19` |

The row 002 `⇥ word` went `28 -> 5`, inside `Simple`, on the old build too. That is a word walk defect
of its own and is tracked separately.

**The phone confirms it (2026-10-14, OnePlus 15, Chrome 154.0.8037.127, `en.wikipedia.org/wiki/Text_editor`
at its top).** Chrome announced selections the old way (`seeded from a fresh selection`), so the
extended-selection trial was not active. The lead wraps after `, such as ` (10 characters, `Rect(780, 1366 -
997, 1436)`), and `Notepad` (7, `Rect(56, 1457 - 273, 1527)`) starts the next line. Chrome was force-stopped
and the service rebound before each run:

| press, 3 runs of 3 | result |
|---|---|
| long-press `as` (`7..9`), `→ char` | `the edge is on its block's last caret but for the wrap space`; the move straight down landed in a 1-character citation node (`Rect(427, 1450 - 448, 1506)`), and the slide moved it onto `0..1` of `Notepad`, `Moved(9, 1, crossedNode=true)` in 2 gestures and 1.0 s; the screenshot showed `as N` selected with the END handle under the `N` |
| then `→ char`, `← char`, `← char` | `1 -> 2 -> 1`, 1 gesture each; then `adjacent: … one in: its last character is a wrap space`, `1 -> 9`, 2 gestures, 0.8 s |
| `⇥ word` from `as` | the same crossing, then the word walk `1 -> 7`, `Moved(9, 7, crossedNode=true)` in 7 gestures and 2.4 s; `as Notepad` selected. On the phone the `.` after `Notepad` is a node of its own, so the walk ends on the link's end |
| START: long-press `such`, `→ char` ×4 (`6 -> 9 -> 1`), `⇥ word`, `⇄ swap`, a hand nudge of the START to 3, `→ char` ×7, `← char` | `3 -> 4 -> … -> 9`, 1 gesture each; then the plain block step, `9 -> 0` of `Notepad` in 2 gestures and 0.8 s (`Notepad` alone selected); `← char` `adjacent: … read from the character inside its wrap space`, `0 -> 9`, 2 gestures, 1.0 s |

No press ended `HandleLost`, said `cannot see a selection` or took six silent pushes.

**`word →` from the word before a block's trailing `.` lands on the block's last caret, and that is
not Chrome's next-word-start hold.** Measured 2026-10-05 on the handset, Wikipedia's `Text_editor`: from
`cost` (`138..142`) the first grow landed on 143, past the period. `landedOnNextWordStart` read it as the
hold, and eleven more reaches along the row announced nothing: `Moved(142, 143)` in 4.8 s and 12 gestures.
Along that row there is no next word. So when a one-character landing from a known boundary is a caret
`blockStep` would leave from (`SelectionDriver.endsItsBlock`), the press ends there, and the next `word →`
takes the block step. An inline node's end is not caught, because its neighbour is on the same row and
`blockStep` declines. Measured on the rig, Chrome force-stopped before each run, a served page whose
row 003 ends `charlie cost.`:

| press | old build | new build |
|---|---|---|
| `word →` from `cost` (`28..32` of 33) | `32 -> 33` in 5.5 s, 12 gestures | `32 -> 33` in 0.35–0.41 s, 1 gesture, 3 runs of 3 |
| `word →` again | not measured | `33 -> 4` of row 004 (`row `), 1.9 s, 4 gestures, 3 of 3 |
| control: `word →` ×2 from `alpha` on the same row | not measured | `13 -> 19`, then `19 -> 20` read as the hold and escalated on to 27, as before |

**The phone confirms both presses (2026-10-05 and 2026-10-10, OnePlus 15, Chrome 154.0.8037.92 with the
extended-selection flag Disabled, `en.m.wikipedia.org/wiki/Text_editor`).** Long-press `cost` seeded
`138..142`, and `word →` logged `landed on 143, one past the boundary 142, and that is the block's outer
caret — taking it as the step`. That is `Moved(142, 143)` in 1 gesture and 353-357 ms, against 12 gestures and
4.8 s before the fix. The second `word →` took the block step. The move onto the next row landed in the
58-character ` is text, …` node (`0..19`), the slide moved it onto `0..1` of `As `, and the word walk held at 3:
`Moved(143, 3, crossedNode=true)` in 5 gestures and 2.1 s. The screenshot showed `cost.` and `As ` selected.
That is the same shape as the rig's `33 -> 4`. The first press has run twice, once per sitting, and the second once.
