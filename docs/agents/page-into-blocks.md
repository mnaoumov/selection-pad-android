# A page step that ends in a margin, on a heading, or below the last text

**A page drag that ends in the margin above a block can leave the END on that block's first caret,
and Chrome announces it `0..0`, so it moves back onto the end of the text before it.** Measured on the
phone (2026-10-14, Wikipedia's `Plain_text`): the third `⇟ page` put the END on a collapsed section
heading's first caret, logged `an END announced 0..0 … the text before it is not on its row`, ended
`HandleLost`, and every press after it said "the pad cannot see a selection". `endBeforeSeam` leaves
such a `0..0` alone on purpose, because the handle is drawn on the block's own row. The rig reproduces
it with a served page whose drag lands in the margin left of an indented `<h2>` (`padding-left: 420px`,
`margin-top: 80px`): Chrome puts the END on the heading's caret 0. Now `holdOntoText` sees such a
landing with the pointer still down (`endOnBlocksFirstCaret`) and moves it onto the previous text
leaf's last caret (`backOntoPreviousText`, `adjacentNodeCaret(forward = false, oneIn = false)`). That
move is a shrink, so it lands on the caret, and the page gives up that one character. Measured
2026-10-14 on the rig, Chrome 143 force-stopped before each run:

| page, press | old build | new build |
|---|---|---|
| a 720 px margin above `Encoding 1`, `⇟ page` from `charlie`, then `← char`, `→ char`, 3 runs | `HandleLost` in 1.7 s, then `the pad cannot see a selection` | `27 -> 36` (the paragraph's end) in 2.0 s and 3 gestures; `36 -> 35 -> 36`, 1 gesture each |
| an 80 px margin above `Encoding 8` after 21 rows, `⇟ page` ×2, `← char`, 2 runs | not measured | the second page moved back onto `Body row 7`'s end, `26 -> 31` (a whole band), then `31 -> 30` |
| controls: one-line rows `⇟ page` ×2 and `⤓ end`; the debug target's `TextView` `⇟ page`, `← char`, `→ char` | as before | as before (`11 -> 30 -> 29 -> 30`); the `end` stop on a cold wrapped node is the defect under *Every page of a sweep lands on a node of its own* in [page-steps.md](./page-steps.md) |

**The phone confirms it (2026-10-14, OnePlus 15, Chrome 154).** Chrome announced selections the old way
(`seeded from a fresh selection`), so the extended-selection trial was not active. On the same served
80 px page, long-press `alpha` in `Paragraph 1`, then `⇟ page` ×3. Pages 2 and 3 each logged `the drag
left the END on a block's first caret` and moved back onto `Body row 15`'s and `Body row 31`'s end
(`Moved(25, 32, crossedNode=true)` in 2.0 s and 3 gestures). The screenshot showed the selection up to
`Body row 31 alpha bravo charlie.` with its handle drawn there, and `← char`, `→ char` went
`32 -> 31 -> 32`, 1 gesture each.

**A margin taller than a page used to stall, so a step that started on the caret it would move back to
goes INTO the block instead.** Where nothing but margin lies between the previous block and the heading,
every page lands in the same margin, and moving back put the END on the same caret: on the rig's 720 px
page the second `⇟ page` went `36 -> 36`, "didn't move", and `⤓ end` stopped there. Now, when the text
before the block is the step's own node and the step started on its last caret, `intoTheBlock` moves the
held pointer along the block's row to its end (a grow, `0..8` of `Encoding 1`), then slides back toward
caret 1 (a shrink), and lets go. A slide that reaches `0..0` goes back to the row end. The slide lands on
3, not 1, because the grow snapped to the word's end and Chrome's shrink keeps that lead. A page does
not count characters, so that is left alone. The block's caret is read from the landing's own text
node, not from the tree walk. The walk finds the `<h2>`, whose box was `(21, 1269 - 576, 1351)` against
its text's `(576, 1269 - 720, 1351)`. A cold node is re-asked every 100 ms for up to 1 s, with the
pointer held. The same move is taken where the text before the block refuses to measure, which used to
end the press `HandleLost`. Measured 2026-10-14 on the rig, Chrome 143 force-stopped before each run, a
served page of thirty one-line `<p>`s, each followed by an `<h2>` 720 px below it and indented 420 px.
Long-press `charlie` in `Paragraph 1`, then:

| press | before | after |
|---|---|---|
| `⇟ page` ×4, then `← char`, `→ char`, 4 runs | `35 -> 36`, then `36 -> 36` on every page | `35 -> 36` (`Paragraph 1`'s end), `36 -> 3` (into `Encoding 1`, 3 gestures, ~1.2-2.3 s), `3 -> 36` (`Paragraph 2`'s end), `36 -> 3` (`Encoding 2`); then `3 -> 2 -> 3`, 1 gesture each |
| `⤓ end` | stopped on page 2 | 56 pages to `Encoding 29` in 134 s (the caret wait answered after 100 ms 8 times); an earlier build without the wait or the cold fallback ran 47 and 32 pages and ended on a cold node |
| controls: the 80 px page above, `⇟ page` ×2, `← char`, `→ char`, 2 runs; the debug target's `TextView` from `bravo` | as before | `35 -> 26 -> 23 -> 22 -> 23`; `11 -> 12 -> 11`, `11 -> 19`, `⇟ page` `19 -> 30`, `30 -> 29 -> 30` |

The `⤓ end` run stopped at `Encoding 29` on a page whose swipe from (180, 1138) scrolled 0 of 1011 px
mid-document (`short, but the page can still scroll down, so not the edge`). That did not come back
once the swipe kept off the toolbar's row ([page-steps.md](./page-steps.md)): three later sweeps of the same page ran
about 60 pages each with no short scroll (2026-10-14, Chrome 143). But each one stopped on `Encoding 30`'s
offset 3, and that was a defect of its own: the next entry.

**The phone confirms it (2026-10-14, OnePlus 15, Chrome 154.0.8037.127), on a page reshaped to the
phone.** Chrome announced selections the old way (`seeded from a fresh selection`), so the
extended-selection trial was not active. The rig's page does not keep its shape on the phone. With
`padding-left: 420px` wider than the 363 CSS px viewport, Chrome zooms the page out to about 2.3 px per
CSS px, and each heading's text starts at its box's right edge and runs past the screen's right edge. So
the move along the heading's row stays inside `Encoding` and never passes the word's middle, and Chrome
holds `0..0`. At 340px the page still zooms and the heading wraps. At 720px of margin and no zoom, the
heading lands at y 2668..2772, under the gesture bar, and every press after the step is refused
(`InGestureBar`). The page that keeps the rig's shape has `Para N has charlie.` paragraphs, `<h2>`s with
`padding-left: 190px` (text at x ~723..1180, right of the END's column, x 641) and `margin-top: 530px`,
so the heading lands just under the pad's top. Chrome was force-stopped before each run. Long-press
`charlie` (`11..18`), then:

| press, 3 runs of 3 | result |
|---|---|
| `⇟ page` | `moving back onto the last caret of the text before it`, `18 -> 19`, 3 gestures, 1.9 s |
| `⇟ page` | `the text before it is where this step started — into the block instead`, `along the row -> 0..10, then onto caret 1 -> 0..1`, `Moved(19, 1, crossedNode=true)`, 4 gestures, 2.1-2.3 s |
| `⇟ page` ×2 | `1 -> 19` (`Para 2`'s end), then `19 -> 1` into `Encoding 2` the same way |
| `← char`, `→ char` | `1 -> 19` (the step out of a block's first character), 2 gestures; `19 -> 1` (`next block: along the row -> 0..10, then back … -> 0..1`), 3 gestures |
| `⤓ end` | 62 page steps, 30 of them into a heading, to `Encoding 30` in 130 s and 215 gestures |

The heading's row is under the pad, and the held pointer's moves along it still reach Chrome. The sweep
ended on 9 of `Encoding 30`, not on its end. On the phone that heading wraps (`Encoding` / `30`), and
the closing move onto its last caret aimed at (871.5, 2026), the pointer's row, not the caret's.
The phone also showed a page step leaving the END on a row below the screen, which no later press can
reach, and on the zoomed page, a margin step whose settle never went quiet (1 run of 3), and a node that
could not be re-read after page 1 (1 run of 3). Both are tracked on their own.

**A heading's text box can end LEFT of its own first glyph, so the move into it goes to the screen's
side.** On the phone (2026-10-14, Chrome 154, `padding-left: 420px` `<h2>`s) the heading's box was
`Rect(36, 1892 - 1009, 2033)` while `Encoding` was drawn from about x 1010 past the screen's right edge.
The row end was taken from the box (1040.5), which is not past caret 1 (1075.5), so every page step
moved back and a `⤓ end` sweep ended `Moved(35, 36)` at page 2, reported as a move. The `handset`
profile reproduces it with a 44 px `<h2>` indented 420 px. Chrome then zooms the page out, and the
heading's box read `Rect(32, 1834 - 897, 2048)`, with caret 1 measured at 946 and the glyphs running
from ~903 past 1272. Now `intoTheBlockAt` moves along the row to the screen's side (`screenWidth -
EDGE_INSET`) when the box's end is short of caret 1 (`the block's box ends at 897, short of its caret 1
(975.5) — growing along its row to the screen's edge instead`). A first word wider than the space left
on screen is passed at its middle that way. Where even the screen's side is not past caret 1, or the
move along it does not enter the block, the step goes back and reports `stopped at the screen's edge`
(`blockBeyondScreenEdge`), and so does a sweep that ends on it. Measured 2026-10-14 on the `handset`
profile, Chrome 143 force-stopped before each run, long-press `charlie` in `Paragraph 1`:

| page, presses | before | after |
|---|---|---|
| the zoomed page, `⇟ page` ×3, `← char`, `→ char`, 3 runs | `35 -> 36`, then `36 -> 36` on every page (`not past its caret 1`) | `35 -> 36`, `36 -> 2` (into `Encoding 1`, 3 gestures, 1.2-1.4 s), `2 -> 36` (`Paragraph 2`'s end); `36 -> 35 -> 36` |
| the zoomed page, `⤓ end` | not measured | 62 page steps to `Encoding 30`'s end (`35 -> 11`) in 160 s; then `11 -> 10 -> 11` |
| control: the same page with a 26 px `<h2>`, not zoomed, `⇟ page` ×4, `← char`, `→ char` | `35 -> 36 -> 3 -> 36 -> 3` | the same; the box ended at 1021 short of caret 1 (1082.5), so the move went to the screen's side there too |
| control: the debug target's `TextView` from `bravo` | as before | `11 -> 12 -> 11`, `11 -> 19`, `⇟ page` `19 -> 30`, `30 -> 29` |

The `stopped at the screen's edge` report has not fired: on these pages the screen's side was always
past caret 1.

**A settle that never goes quiet on that seam is read for the block's caret it passed over.** On the
phone (1 run of 3) page 2's drag logged `an END announced 0..0` in `Encoding 1` nine times in 600 ms and
`settle: never went quiet`. The block's-first-caret move never ran, the lift took the `0..0`, the press
ended `HandleLost`, and the pad was blind. The paragraph's end and the heading's `0..0` are one caret in
two frames, so the settle most likely ended on the paragraph's frame. `SelectionObserver` now keeps its
last 32 announcements (`announcedSince`), and where a page drag's settle ends on the step's own node at
its last caret, a block's-first-caret announcement since the scroll is taken as the landing
(`flappedOntoBlocksFirstCaret`). The rig's settles went quiet in every run above, so that branch has not
fired.

**The phone confirms the move to the screen's side (2026-10-14, OnePlus 15, Chrome 154.0.8037.127).**
Chrome announced selections the old way (`seeded from a fresh selection`), so the extended-selection
trial was not active. The pages were the ones that failed before, `padding-left: 420px` `<h2>`s 720 CSS px
below one-line `<p>`s: a four-paragraph cut ending in a 1500 px `<div>`, and the thirty-paragraph page.
In this sitting Chrome did not zoom either page out. Each heading's box read `Rect(36, … - 1009, …)`,
with `Encoding` drawn from about x 1010 past the screen's right edge and the number wrapping onto a
second line. Chrome was force-stopped and the service rebound before each run. Long-press `charlie` in
`Paragraph 1` (`28..35`), then:

| page, presses, 3 runs of 3 each | result |
|---|---|
| the four-paragraph cut, `⤓ end`, `← char`, `→ char` | page 1 moved back onto the paragraph's end (`35 -> 36`). Every later step into a heading logged `the block's box ends at 1009, short of its caret 1 (1072.5) — growing along its row to the screen's edge instead`, then `along the row -> 0..8, then onto caret 1 -> 0..2`. The sweep ran 10 page steps to `Encoding 30`'s end, `Moved(35, 11, crossedNode=true)` in 21.9-22.0 s and 33 gestures, and the screenshot showed all of `Encoding 30` selected. Then `11 -> 10 -> 11`, 1-2 gestures each |
| the thirty-paragraph page, `⇟ page` ×4, `← char`, `→ char` | `35 -> 36 -> 2 -> 36 -> 2`, each step into a heading through the same screen's-side move, 4 gestures and 2.2 s; then `2 -> 1 -> 2`, 1 gesture each; the screenshot showed `En` of `Encoding 2` selected |

Before the fix, the four-paragraph sweep ended `Moved(35, 36)` at page 2, 3 runs of 3. No press ended
`HandleLost` or said `cannot see a selection`. No settle logged `never went quiet`, so
`flappedOntoBlocksFirstCaret` still has not fired anywhere, and `stopped at the screen's edge` did not
fire either.

**The flap is between the heading's `0..0` and its own line break, so a settle that never goes quiet
takes the block's first caret wherever it ended.** On the phone (2026-10-14, Chrome 154, the 720 px page
with `padding-left: 420px` headings) a `⤓ end` sweep ended `HandleLost` on page 24 in 1 run of 2. The
settle logged `never went quiet`, but neither the block's-first-caret move nor the paragraph-frame test
fired, and the log did not say what the settle ended on. Now the `never went quiet` line names it, and a
flapping page drag logs every distinct shape it passed over. The next handset run showed the shape: 18
announcements alternating `0..0` and `0..9` of `Encoding NN` (11 characters, wrapped after `Encoding `),
ending on `0..9`. So `flappedOntoBlocksFirstCaret` now takes the last block's-first-caret announcement
since the scroll whenever the settle never went quiet, not only when it ended on the step's own node.
Measured 2026-10-14 on the phone (OnePlus 15, Chrome 154.0.8037.127, the old announcement in effect),
Chrome force-stopped and the service rebound before each run, long-press `charlie` in `Paragraph 1`,
then `⤓ end`, `← char`, `→ char`:

| runs | result |
|---|---|
| 7 sweeps | every one 62 page steps to `Encoding 30`'s end, `Moved(35, 11, crossedNode=true)` in 131-134 s and 215 gestures; then `11 -> 10 -> 11` |
| the flap to `0..9` | in 2 of 7 (one page each): `the settle never went quiet and ended elsewhere … — taking that`, then `into the block instead`, `along the row -> 0..6, then onto caret 1 -> 0..1`, the step `Moved(37, 1)` |
| a flap that ended on `0..0` itself | 5 settles in 4 of 7, taken by the existing block's-first-caret move |

The rig still never flaps: on the 720 px page `⇟ page` ×4, `← char`, `→ char` logged no `never went
quiet`.

**Below the document's last text a page drag moves the END, but Chrome announces nothing, so the
pointer is moved back onto the last caret before it lets go.** The gap page ends with a 1500 px empty
`<div>`. The last page's drag from `Encoding 30`'s offset 3 down into it logged no selection event at
all (a temporary log of every event showed none) and reported `Moved(3, 3)`, which ended the sweep. The
screenshot showed all of `Encoding 30` selected, wrapped onto two lines, with the handle under `30`. The
`← char` after it grabbed on the first line, where the pad thought the handle was, and ended
`HandleLost` in 13 gestures. A hand drag that started on the drawn handle was announced `0..11` at its
first move. So when a held page drag goes down past the END's node and announces nothing,
`ontoTheNodesEnd` moves the pointer onto that node's last caret (`characterGeometry` at its length,
re-asked for up to 1 s), and Chrome announces the move. Measured 2026-10-14 on the rig, Chrome 143
force-stopped before each run:

| page, presses | before | after |
|---|---|---|
| the gap page, `⤓ end`, `← char`, `→ char` | `Moved(35, 3)` on `Encoding 30`, 60 pages, then `HandleLost`, 2 runs | 62 pages to `0..11` (`moving onto its last caret at (634.0, 402.0)`), then `11 -> 10 -> 11`, 1 gesture each |
| the same page cut to four paragraphs, `⤓ end`, `← char`, `→ char`, `⇤ word`, 3 runs | not measured | `35 -> 11` in 21-24 s, then `11 -> 10 -> 11`; `⇤ word` "no known word boundary yet" |
| control: 120 one-line rows, `⇟ page` ×2, `← char`, `→ char`, `⤓ end` | as before | one band each, `23 -> 22 -> 23`, `end` to row 120's end with no move onto a caret |
| control: the debug target's `TextView` from `bravo` | as before | `11 -> 12 -> 11`, `11 -> 19`, `⇟ page` `19 -> 30`, `30 -> 29` |

The START's mirror, a drag up into empty space above the document's first text, was not measured.

**The phone confirms it where the last heading is one line (2026-10-14, OnePlus 15, Chrome 154.0.8037.127).**
Chrome announced selections the old way (`seeded from a fresh selection`), so the extended-selection
trial was not active. The rig's own page does not get there on the phone. With `padding-left: 420px`,
`Encoding 1` starts at x ~1010 and runs past the screen's right edge, and the page is not zoomed out. So
page 2's step into it logged `the block's row end (1040.5) is not past its caret 1 (1075.5) — moving back`,
landed back on `Paragraph 1`'s end, and the sweep ended `Moved(35, 36)` after 2 pages, 3 runs of 3. That
is the row-off-the-screen shape tracked with the zoomed-out page steps. So the page was reshaped: four
`<p>Para N has charlie.</p>`, each followed by an `<h2>` 530 CSS px below it with `padding-left: 150px`,
and the 1500 px `<div>`. There `Encoding 30` fits on one line (`Rect(56, 169 - 1218, 277)`). Chrome was
force-stopped and the service rebound before each run. Long-press `charlie` (`11..18`), then:

| press, 3 runs of 3 | result |
|---|---|
| `⤓ end` | 10 page steps, four of them into a heading (`along the row -> 0..10, then onto caret 1 -> 0..1`). The ninth logged `the drag announced nothing past the END's node (in TextView srcLen=11 …) — moving onto its last caret at (1151.5, 326.0)` and landed on `0..11`. The tenth found the edge, and the sweep ended `Moved(18, 11, crossedNode=true)` in 20-21 s and 32 gestures; the screenshot showed all of `Encoding 30` selected |
| `← char`, `→ char` | `11 -> 10 -> 11`, 1 gesture each, 0.56-0.73 s |

No press ended `HandleLost`.

**Where the last heading wraps, the phone's move onto its last caret is not announced, so the pointer
moves onto the caret before it and back.** On the phone (2026-10-14, Chrome 154, the 530 px page with
`padding-left: 190px`) `Encoding 30` wraps after `Encoding`, and `⤓ end` ended `Moved(18, 9)` in 3 runs
of 3. The last page's drag announced nothing, and the move went to `(871.5, 2026.0)`, while the node's
box read `Rect(56, 172 - 1218, 389)`. The aim was right, though. The box was the snapshot's from before
the drag, and the per-character rectangle is live. In the screenshot after the press, the heading had
moved down to about y 1750..1970, with `30` selected and the END handle drawn under it at about y 1995.
So during the drag Chrome scrolled the page and put the END on 11, and it announced neither the drag nor
the move onto the caret. The pad kept 9, the line break. The rig's Chrome 143 and Chromium 157 do not
scroll there, and on a wrapping copy of the page (`padding-left: 190px` at 30 px) the move was announced
`8 -> 11`. Now, when the move is not announced as the node's last caret, `ontoTheNodesEnd` moves the held
pointer onto caret `length - 1` and then back onto `length`. Each move changes the offset, so Chrome
announces both, whatever it had before. `adb shell run-as dev.mnaoumov.selectionpad touch files/force-silent-node-end`,
then `rig.ps1 rebind`, keeps the first move inside the empty space on a debuggable build, so it is not
announced, as on the phone. It logs `debug: moving within the empty space`. `rm` it and rebind to undo.
Measured 2026-10-14 on the rig, Chrome 143 force-stopped before each run, a served page of three
paragraphs and headings ending in a wrapping `Encoding 30` over a 1500 px `<div>`, long-press `charlie`,
then `⤓ end`, `← char`, `→ char`:

| run | result |
|---|---|
| marker on, 9 runs | the last page's drag announced nothing in 4 (in the other 5 it was announced `11` itself). In each of the 4: `the move onto the last caret announced nothing — moving onto caret 10 … then back onto 11`, `onto caret 10 -> 0..10`, then `Moved(35, 11)` in 16 gestures and 15.5-15.9 s; `11 -> 10 -> 11`, 1 gesture each |
| marker off, 2 runs | `Moved(35, 11)` in 13 gestures; `11 -> 10 -> 11` |
| control: the debug target's `TextView` from `bravo` | `11 -> 12 -> 11`, `⇟ page` `12 -> 30` |

In one marker run whose drag was announced, the `← char` after the sweep ended `HandleLost`, with the
heading's first line under the omnibox (`9..10`). That is not this path. It is Chrome re-anchoring the
selection (the next entry).

**On the phone the fallback fires, and the move onto caret 10 is not announced either, so the sweep
still ends on 9 (2026-10-14, OnePlus 15, Chrome 154.0.8037.127).** Chrome announced selections the old
way (`seeded from a fresh selection`), so the extended-selection trial was not active. The page was the
original failure's, the 530 px page with `padding-left: 190px` headings, and Chrome was force-stopped and
the service rebound before each run. Long-press `charlie` in `Para 1` (`11..18`), then:

| press, 3 runs of 3 | result |
|---|---|
| `⤓ end` | 62 page steps, 30 of them into a heading. The last page's grab at (752.5, 438) announced nothing, then `moving onto its last caret at (871.5, 2020..2030)`, then `the move onto the last caret announced nothing — moving onto caret 10 at (804.5, 1994..2010), then back onto 11`, and `onto caret 10 -> nothing`. The sweep ended `Moved(18, 9)` in 130-132 s and 217 gestures. The screenshot showed all of `Encoding 30` selected, with the END handle under `30` at about (875, 1975) |
| `← char` | `edge=END at 0..9`, grabbed at (752.5, 1982), where caret 9 would be, 120 px left of the drawn handle; `HandleLost` in 5.9 s and 10 gestures, the selection intact |
| `→ char` | `Moved(9, 9)` in 2.0 s and 7 gestures |

So after that drag Chrome follows none of the held pointer's moves, not only the move onto the node's
end. The pad keeps 9, and every press after the sweep misses. Where the last heading fits on one line,
the move onto its last caret is announced (the entry before this one).

**That reading was one page late. The page BEFORE the last one had already put the END on 11, but
was announced on 9, so the moves onto the node's end now follow that drag too.** The pad itself caused
the scroll in the run above. The last page grabbed at caret 9's spot, 120 px left of the drawn handle,
and missed it. Its drag down then scrolled the page, which moved the heading from y 172 to about 1730.
With nothing held, none of the moves after it could be announced. The phone shows the earlier miss on a
cut of the page: `Para 1`, `Encoding 1`, `Para 2`, `Encoding 30` and the 1500 px `<div>`. The page step
into `Encoding 30` reported `moved 1 → 9`, and the screenshot taken straight after it showed all 11
characters selected, with the handle under `30`. On the way down Chrome announced the line break, and
once the pointer was below the text it announced nothing. Now `holdOntoText` also hands a drag to
`ontoTheNodesEnd` when its last announcement is short of that node's end and the drag ended more than
two handle drops below the node's box. The move onto the last caret is then silent, because Chrome
already has the END there, so the move onto caret 10 and back gets it announced. Measured 2026-10-14 on
the phone (OnePlus 15, Chrome 154.0.8037.127, the old announcement in effect), Chrome force-stopped and
the service rebound before each run. Long-press `charlie` in `Para 1` (`11..18`), then:

| page, presses | before | after |
|---|---|---|
| the cut page, `⤓ end`, `← char`, `→ char` | `Moved(18, 9)` in 13 s, 1 run | `the drag was last announced on 9 of 11, and it ended below that node`, then the move onto 11 and back, `Moved(18, 11)` in 12.6-12.8 s and 19 gestures; `11 -> 10 -> 11`, 1 gesture each, 4 runs of 4. In a 5th run Chrome announced 11 during the drag itself |
| the 530 px page, the same presses, 3 runs | `Moved(18, 9)` (above) | the same branch on the last heading, `Moved(18, 11)` in 130.6-131.3 s and 215 gestures; `11 -> 10 -> 11`, 1 gesture each; the screenshot showed `Encoding 30` selected and `moved 10 → 11` |
| rig (Chrome 143): the 720 px page cut to four headings, the same presses, 4 runs | `Moved(35, 11)` | unchanged in 3, through the silent-drag branch. The 4th stopped on `Encoding 30`'s 3, because its swipe from (180, 1138) found no toolbar and scrolled 0 px. That is the swipe, not this change |
| rig: one-line rows, `⇟ page` ×2, `← char`, `→ char` | one band each | the same, `17 -> 16 -> 17` |

**Chrome can re-anchor a selection when a handle drag starts, so a grab that changes both edges in one
node is reported as `AnchorMoved`, not read as a step.** On the page above, after `⤓ end`, the anchor is
two blocks up and the END is on `Encoding 30`'s 11. `← char`'s held grab from (500, 373) to (464, 373)
was announced `9..10` in the heading's frame, where an anchor outside the node gives `0..10`. That was not
a misreading. The screenshot showed only `3` selected, with the START handle drawn under it, and the
`→ char` after it went `9..11`. Chromium's `TouchSelectionController::OnDragBegin` calls
`SelectBetweenCoordinates(base, extent)`, with the FIXED handle's last reported point as the base. It
checks neither that the point is current nor that the handle is visible. So an anchor far off screen can
be re-selected wherever that point lands, and here it landed on `30`'s line. The pad cannot see that point
and cannot undo the move. So reading `9..10` as the END on 10 would report a step on a selection the user
no longer has. `SelectionDriver.lostOrReanchored` tells a re-anchor from a miss. A miss collapses the
selection. A re-anchor leaves it non-empty in the same node with both edges changed
(`HandleLocator.reanchored`). The press ends `AnchorMoved` ("the app moved the other end too — check the
selection"), and the pad takes the anchor as it now stands, in this node. It covers the held char grab, the
wrap's row change and the walk-back, which used to end `HandleLost` there.

`adb shell run-as dev.mnaoumov.selectionpad touch files/force-reanchor`, then `rig.ps1 rebind`, makes a held char
grab's landing read as re-anchored one character behind the moving edge, on a debuggable build (it logs
`debug: announcing <a>..<b> as re-anchored on <n>`). `rm` it and rebind to undo. Measured 2026-10-14 on the
rig, Chrome 143 force-stopped before each run, long-press `charlie` in paragraph 1, then `⤓ end` and
`← char`:

| run | result |
|---|---|
| the build before the change, 21 runs over two sittings | `11 -> 10` in 20, `9..10` and `HandleLost` in 1 (the screenshot as above) |
| the new build, marker on, 3 runs | in the first, Chrome re-anchored by itself: `9..10`, `the app moved the anchor too: 0..11 -> 9..10`, `AnchorMoved` in 417 ms; the screenshot showed `3` selected and that status line. In the other two the marker made it, `AnchorMoved` in 374-453 ms |
| the new build, no marker, 3 runs, then `→ char` | `11 -> 10 -> 11`, 1 gesture each |
| control: the debug target's `TextView` from `bravo` | `11 -> 12 -> 11`, `11 -> 19` |

Both re-anchoring runs ended the sweep with a last page that scrolled 0-2 px. So did runs that did not
re-anchor, so that shape does not decide it. What does is not known.

**The phone runs the `AnchorMoved` path with the marker (2026-10-14, OnePlus 15, Chrome 154.0.8037.127).**
Chrome announced selections the old way (`seeded from a fresh selection`), so the extended-selection
trial was not active. The page was a served page of one-line `<p>Row 0NN has alpha bravo here</p>` rows
(20 px, `margin: 0 40px`, `padding-top: 300px`). Long-press `here` on row 002 (`24..28`), then a hand
drag (`input swipe`) of the END into row 003, which announced `0..13` there, a node away from the
anchor. Then `← char`:

| run | result |
|---|---|
| marker on, 3 runs of 3 | `debug: announcing 0..12 as re-anchored on 11`, `the app moved the anchor too: 0..13 -> 11..12 in the same node`, `AnchorMoved` in 323-331 ms and 1 gesture; the status line read `the app moved the other end too — check the selection`, and the pad stayed up |
| control, marker removed and the service rebound, `← char` then `→ char` | `13 -> 12` in 1 gesture and 0.58 s; `12 -> 13` in 3 gestures and 1.16 s, because 12 is the start of `alpha` and Chrome holds a grow there (the held snap-through, then a walk back) |

Chrome itself did not re-anchor in any of these runs, so the phone has shown the path only through the marker.

**A page step can leave the END on a block at the screen's bottom, below the gesture-bar floor, so
the step scrolls the page until the handle is back in reach.** A drag that ends in the margin above a
block puts the END on that block's first caret, wherever the block is. On the handset (2026-10-14,
Chrome 154, one-line `<p>`s, each followed by an indented `<h2>` 720 px below it) the second `⇟ page`
went into `Encoding 1` exactly as designed, `Moved(19, 1)`. But the heading's row was
`Rect(56, 2668 - 1218, 2772)`, so its handle was at y 2821, below the 2772 px screen, and every press
after it ended `InGestureBar`. With the heading indented 150 px instead, the first page landed straight
on `0..10` of the heading, with its handle off the screen in the same way. The rig reproduces it with a
served page of one-line `<p>`s, each followed by an `<h2>` with `margin-top: 570px` and
`padding-left: 200px`. Long-press `charlie` at (300, 595), then `⇟ page` ×2. In 2 runs of 3 the old
build left the END on the heading's row at `1421..1472` with the handle at y 1500. Every press after
that ended `InGestureBar`, and `⤓ end` stopped after 3 pages.

So `bringIntoReach` runs after every page step that moved and is not at the document's edge. It
re-locates the moving handle. Where the handle is at or past the screen's bottom, too deep in the
bottom gesture zone for `clearOfGestureBar`, or above the band's top, it swipes the page by the
distance back to the band's travel end, starting at `swipeStart`. The scroll does not move the
selection, so the step's outcome stands. It repeats at most 3 times (`REACH_SCROLLS`), because a box
that runs off the screen is reported clipped to it.

Three more defects had to be fixed before that held:

- **A `← char` from caret 1 of a block whose previous text has scrolled off the top landed on the
  block's `0..0`.** The press ended `HandleLost`, and the pad was blind after it. `blockStep` declines
  there, because no neighbour is on screen. `nothingToShrinkInto` now refuses the press with
  `BeyondOffScreen` when the page can scroll that way. The status line follows the press's direction now
  ("the text before it is above — scroll up a little"), where it used to follow the active edge.
- **A move back onto a row that the band's top has cut off lands nowhere.** `Para 2`'s box was
  `Rect(32, 271 - 688, 281)`. A move aimed at its handle ended `HandleLost`, and so did one aimed half a
  line higher. `cutOffAtTheTop` is true when a box starts at the band's top and is under half as tall as
  the taller of the step's node and the landing. In that case the step goes into the block instead.
  Where the block cannot be entered either, `backToGrab` moves the pointer back to where it grabbed.
- **The landing's box can read empty as the drag lands**, as `Rect(432, 1472 - 652, 1472)`, while the
  screenshot shows the heading drawn under the pad. `intoTheBlock` re-reads an empty box every 100 ms
  for up to 1 s. In both sweeps where it came up, the first re-read was answered (`Rect(432, 1421 - 678, 1472) after 0ms`).

`intoTheBlockAt` also refuses a row end that is not past caret 1, and a row that is clamped by more
than its own line. That covers the handset's zoomed-out page, where `growing along the block's row to
(1040.5, 2822.0), then back onto its caret 1 at 1072.5` moved LEFT, landed `0..0` and left the pad blind.
The rig cannot zoom a page that way, so that guard is unmeasured.

Measured 2026-10-14 on the rig, Chrome 143 force-stopped before each run:

| page, presses | old build | new build |
|---|---|---|
| the 570 px page, `⇟ page` ×2, `← char`, `→ char`, `⇟ page`, `← char`, `→ char`, 8 runs over the last two builds | the handle at y 1500, then `InGestureBar` (2 runs of 3) | in 4 runs the step went into the heading and `reach: ... scrolling 432.0`, then `BeyondOffScreen` in 10-31 ms with 0 gestures, `1 -> 2`, and the next page went into the next heading. In 4 runs it landed reachable: `19 -> 1 -> 19 -> 1 -> 19 -> 18 -> 19` |
| the same page, `⤓ end` | stopped after 3 pages, on `InGestureBar` | 32 pages to `Encoding 30`'s end (11) in 139 s. A second run stopped on page 24, because a full-screen window from another app (`Rect(0, 0 - 720, 1520)`) left nowhere to start the reach scroll, and the press then refused with `InGestureBar`, the selection intact |
| control: the 720 px page with headings indented 420 px, `⇟ page` ×3, `← char`, `→ char`, 3 runs | `35 -> 36 -> 3 -> 36` | the same, then `36 -> 35 -> 36` |
| control: one-line rows, `⇟ page` ×2, `← char`, `→ char` | one band each | the same, `17 -> 16 -> 17` |
| control: the debug target's `TextView` from `bravo` | as before | `⇥ word` `12 -> 19`, `⇟ page` `19 -> 30`, then `30 -> 29 -> 30` |

`backToGrab` fired twice in the sweeps of a build without the box re-read, and both times Chrome
announced nothing, so the pad was blind. With the re-read it did not fire again, so it is unproven.

**The phone confirms the reach scroll (2026-10-14, OnePlus 15, Chrome 154.0.8037.127).** Chrome announced
selections the old way (`seeded from a fresh selection`), so the extended-selection trial was not active.
The pages were one-line `<p>`s, each followed by an `<h2>` 720 CSS px below it, indented 190 px
(`gap190`), 150 px (`gap150`) or 420 px with a 1440 px margin (`gap`, the case where the heading's box
ends short of its text). Chrome was force-stopped and the service rebound before each run. On the phone
the first page's scroll hides the omnibox, and every step into a heading left its handle at y 2821 or
2822, below the 2772 px screen:

| page, presses | result |
|---|---|
| `gap190`, long-press `charlie`, `⇟ page` ×2, `← char`, `→ char`, `⇟ page`, 3 runs of 3 | each page went into the next heading (`along the row -> 0..10, then onto caret 1 -> 0..1`), then `reach: the step left the handle at (804.5, 2821.0), out of reach (below y 2660) — scrolling 788.0`, the node now at `Rect(56, 1912 - 1218, 2020)`, 3.3-3.4 s and 5 gestures; `← char` `BeyondOffScreen` in 13-17 ms, 0 gestures; `→ char` `1 -> 2`, 1 gesture |
| `gap150`, long-press `has`, `⇟ page`, `← char`, `→ char`, 3 runs of 3 | the same: into `Encoding 1`, scrolled 788 px back into reach; `BeyondOffScreen`, then `1 -> 2` |
| `gap`, long-press `charlie`, `⇟ page`, 3 runs, one with `← char`, `→ char` after it | `the block's box ends at 1009, short of its caret 1 (1072.5) — growing along its row to the screen's edge instead`, onto `0..2` or `0..3`, then the reach scroll (789 px); `3 -> 2 -> 3`, 1 gesture each |
| `gap190`, `⤓ end` from `charlie`, then `← char`, `→ char`, 2 runs of 2 | 32 page steps in 105 s, 30 of them scrolled back into reach, to `Encoding 30`; no `InGestureBar` |
| control: Wikipedia's `Text_editor`, `interactive`, `⇟ page` ×2, `← char`, `→ char`, 2 runs of 2 | one band each (`scrolled 899-903 of 934`, `1760-1764 of 1792`), no reach scroll; `16 -> 15 -> 16`, 1 gesture each |

No press ended `InGestureBar`, `HandleLost` before the sweep's end, or said `cannot see a selection`. On
`gap` the screen's-edge move enters the heading, so the `not past its caret 1 — moving back` guard
was not reached on the phone and remains unmeasured. The `⤓ end` sweep ended `Moved(18, 9)` on
`Encoding 30`, which wraps there. Chrome selected all 11 characters, but the move onto the last caret and
the one onto caret 10 were both unannounced, so the pad kept 9. The `← char` after it ended `HandleLost`
and `→ char` "didn't move", 2 runs of 2. That is the wrapped-last-heading defect, tracked on its own.
