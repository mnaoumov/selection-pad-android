# No text beyond the edge, text off screen, and a node that went stale

**A grow from the document's first or last caret has nowhere to go. Unless it touches nothing, its
silence teaches the verdict wrong.** Measured 2026-10-13 on the rig (Chrome 143, no marker, so the zone
takes the grab): with the START on `0..22` of a served page's first row, `← char` grabbed at x 14,
travelled to x -4 and announced nothing, because nothing comes before the document's start. The press
ended `InEdgeZone`, the service learned that this ROM swallows, and the next `→ char` from the same
caret was refused in 25 ms. So `SelectionDriver.nothingBeyond` now runs before any char or word grow.
It refuses when the moving edge is on its node's outer caret in the direction of travel and nothing lies
beyond it. On a `TextView` that is always the case, because the selection cannot leave the view. On Blink
it is the case when no text leaf is on screen that way (`textLeafBefore/After`) and the page cannot
scroll that way (the band does not scroll, or its scroller no longer lists that direction). The press
ends `AtDocumentEdge` ("already at the start of the text") with 0 gestures. Where the page could still
scroll, the text beyond is only off screen, and the press goes ahead. Measured after the change, Chrome
force-stopped before each run:

| press | result |
|---|---|
| the repro: scrolled 150 px, `⇞ page` onto row 001's `0`, then `← char`, `⇤ word`, `→ char`, `← char`, 3 runs | `AtDocumentEdge` in 9-23 ms, 0 gestures; then `0 -> 1 -> 0`, 1 gesture each, and the zone grab logged `answered` |
| `⤓ end` onto row 120's `20`, then `→ char`, `⇥ word`, `← char`, `→ char` | `AtDocumentEdge` twice (`down=false`), then `20 -> 19 -> 20` |
| the debug target's `TextView`: `echo` (`26..30`) `→ char`, `⇥ word`; `alpha` swapped, `← char`, `→ char`, `← char` | `AtDocumentEdge`, 0 gestures; then `0 -> 1 -> 0`, and `30 -> 29` from `echo` |
| control: the START on row 002's `0`, row 001 above it, `← char` | no refusal; the block step ran as before |

**The phone confirms it at both ends (2026-10-14, OnePlus 15, Chrome 154.0.8037.127,
`en.wikipedia.org/wiki/Text_editor`).** Chrome announced selections the old way (`seeded from a fresh
selection`), so the extended-selection trial was not active.

| press | result |
|---|---|
| page at its top: long-press `interactive`, `⇄ swap`, `⤒ start` | no swipe (`up=false`), off the wordmark onto the heading's `0..11`, 2 gestures |
| then `← char`, `⇤ word` | `the START edge is on the document's start: no text node beyond it on screen, and the page cannot scroll that way`, `AtDocumentEdge` in 14 and 17 ms, 0 gestures; the status line read `already at the start of the text` |
| then `→ char`, `← char` | `0 -> 1 -> 0`, 1 gesture each; the grab at x 24.5 was in the side zone and was answered |
| long-press `that`, `⤓ end` (twice, see below) | the last page logged `up=true down=false` and `the document's edge`, and the corner drag put the END on `0..12` of the footer's last node |
| then `→ char`, `⇥ word` | `the END edge is on the document's end`, `AtDocumentEdge` in 4 and 5 ms, 0 gestures |
| then `← char`, `→ char` | `12 -> 11 -> 12`, 1 gesture each |
| control: the page scrolled ~700 px, the START on the hatnote's `0` (`For`), the heading above it off screen, `← char` | `up=true`, no refusal; the grab was made (and then went nowhere, below) |

So no press said `already at the start` with the page still able to scroll. Two defects showed up on the way,
and each is tracked on its own. The first `⤓ end` stopped after one page: it landed in a wrapped 88-character
node that a cold Chrome had not measured, logged `the moving handle cannot be located`, and ended there. A
second `⤓ end` ran four more pages to the real end. The control's `← char` has no text before it on screen, so
there is no block step to take. Its grab at x 45.5 reached sideways to x 14.5 and then x 0, the held link was
cancelled, and the press ended `Moved(0, 0)`. Chrome's magnifier stayed on screen afterwards until a tap
cleared it, and the side-zone verdict was learned as answered.

**So where the page CAN still scroll that way, the same press refuses too, and asks for a scroll.** With
no text leaf beyond the edge on screen there is no block step, and a reach along the edge's own row has
nothing to enter. `nothingBeyond` now ends such a press `BeyondOffScreen` with nothing touched, and the
status line reads "the text before it is above — scroll up a little" (or "after it is below — scroll down").
Scrolling the neighbour into view by itself was considered and not done: it chains a swipe and a block
step, either one missing costs the selection, and the user's own scroll costs one gesture. Measured
2026-10-14 on the rig (Chrome 143 force-stopped before each run, a served page of 120 one-line rows,
scrolled so row 002 is the top line and row 001 is under the omnibox). Long-press `has` on row 002, then
`⇄ swap` and `⇤ word` ×2 to `0..11`:

| press | old build | new build, 3 runs of 3 |
|---|---|---|
| `← char` | grab at (14, 339) in the side zone, to x -6, `held: LOST after 8 link(s)`, snap-through to x 0, `Moved(0, 0)` in 1.7 s and 2 gestures; the verdict learned `answered` | `BeyondOffScreen` in 9-10 ms, 0 gestures |
| `⇤ word` after it | not measured | `BeyondOffScreen` in 4-5 ms, 0 gestures |
| a hand scroll that brings row 001 in, then `← char`, `→ char` | not measured | the block step, `0 -> 27` of row 001 and back `27 -> 0`, 2 gestures each |
| control: the page at its top, the START on row 001's `0`, `← char` | `AtDocumentEdge` | `AtDocumentEdge` in 16 ms |
| control: the debug target's `TextView` from `bravo` | `11 -> 12 -> 11`, `11 -> 19` | the same |

The END's mirror, a next row below the screen's bottom, was not measured: a handle there is inside the
bottom gesture zone, where `InGestureBar` refuses first.

**The phone confirms the refusal (2026-10-14, OnePlus 15, Chrome 154.0.8037.127).** Chrome announced
selections the old way (`seeded from a fresh selection`), so the extended-selection trial was not active.
The service was rebound and Chrome force-stopped before each run.

| case, 3 runs of 3 each | result |
|---|---|
| `en.wikipedia.org/wiki/Text_editor` scrolled by hand so the hatnote `For the use of …` is the top line (omnibox hidden). Long-press `For` (`0..3`), `⇄ swap`, `← char`, `⇤ word` | `the START edge is on its node's start and no text node beyond it is on screen, but the page can scroll up (true)`, `BeyondOffScreen` in 2-6 ms, 0 gestures, both presses; the status line read `the text before it is above — scroll up a little`, no magnifier, nothing learned about the side zones |
| the rig's served page of one-line rows (16 px margin), scrolled so row 002 is the top line under the status bar. Long-press `has`, `⇄ swap`, `⇤ word` to `0..11`, then `← char`, `⇤ word` | `BeyondOffScreen` in 2-17 ms, 0 gestures, both presses |
| then a hand scroll that brings row 001 in, `← char`, `→ char` | the block step, `0 -> 27` of row 001 in 2 gestures and 1.1 s, then back `27 -> 0`, 2 gestures, 0.8 s; the zone grab was answered |

On Wikipedia the scroll back does not give the block step. The previous text leaf the walk finds is a
clipped 12-character label at the right end of the page-tools row, which `will not measure`. The press then
reaches sideways into the left side zone and ends `Moved(0, 0)` with the edge-zone message, 2 presses of
2, and the first one left the magnifier on screen. That is fixed on the rig (the entry below).

**The walk passes over text the screen's edge cuts off, and an unmeasurable neighbour on another row
refuses instead of a reach along the row.** The rig reproduces the phone's label with a served
`<h1>Text editor</h1>`, then a right-aligned row of two empty icon links and `<a style="width:40px;
overflow:hidden; white-space:nowrap; margin-right:-30px">Download PDF</a>` (`html{overflow-x:hidden}`),
then the hatnote `<p><i>For the use of editors, see <a>Help</a>.</i></p>`. Chrome clips the label's box to
`(642, 831 - 720, 877)`. Its rectangles run `642..668`, `668..691`, `689..720`, `718..720`, and then eight
of zero width at x 720, the screen's edge. Chrome's `unclipped*` extras cannot say this, because they are
not in the box's coordinates (`unclippedLeft=847`, `unclippedWidth=27`). So `HandleLocator.runsOffScreen`
passes over a text leaf whose box touches the screen's left or right edge when its first or last character
there comes back zero-width at that edge. It asks twice, because a cold node answers the first ask with its
whole box. Both ends are checked whichever way the walk goes. With only the near end checked, the `→ char`
back down from the heading found the label's first character on screen and shrank into it. Where a text leaf
beyond the edge lies wholly on another row and `adjacentNodeCaret` still cannot place its caret,
`nothingBeyond` ends the press `NeighbourUnmeasured` ("the text before it won't say where it is — try
again") with nothing touched. Measured 2026-10-14 on the rig, Chrome 143 force-stopped before each run.
Long-press `use`, `⇄ swap`, `⇤ word` ×2 to `0..11`, then:

| presses | old build | new build |
|---|---|---|
| `← char` | `the previous node (12 chars …) is wrapped and will not measure`, grab at x 12, to x -9, then x 0, `Moved(0, 0)` in 1.8 s and 2 gestures | `passing over a node (12 chars …) whose last character is beyond the screen's edge`, the block step into the heading, `Moved(0, 10)` in 1.1 s and 2 gestures, 2 runs of 2 |
| then `→ char`, `← char`, `→ char`, `→ char` | not reached | `10 -> 0` (the hatnote), `0 -> 10`, `10 -> 0`, `0 -> 1`, 2 gestures each across the block, 1 within it |
| `← char` ×2, `→ char` with `force-refuse-character-rects` | not measured | `NeighbourUnmeasured` in ~1 s (the caret wait) and then 2 ms, 0 gestures; then `0 -> 1`, 2 runs of 2 |
| controls: one-line rows, the START `0 -> 27 -> 0` across rows 002/001, the END `28 -> 1 -> 28` across rows 004/005; the debug target's `TextView` from `bravo` | as before | the same; `11 -> 12 -> 11`, `11 -> 19`, and after `⇄ swap` `6 -> 5 -> 0`, then `AtDocumentEdge` |

**The phone confirms the step up on Wikipedia, but on the rig's page the step back DOWN lands in the
clipped label (2026-10-14, OnePlus 15, Chrome 154.0.8037.127).** Chrome announced selections the old way
(`seeded from a fresh selection`), so the extended-selection trial was not active. Chrome was
force-stopped and the service rebound before each run. On `en.wikipedia.org/wiki/Text_editor` at its
top, the page-tools label is clipped at the right edge (`12 chars at Rect(1176, 963 - 1272, 1033)`).
Long-press `For` in the hatnote (`0..3` of 48), `⇄ swap`, then:

| press, 3 runs of 3 | result |
|---|---|
| the first `← char` | on a cold Chrome (runs 1 and 2) `the previous node (12 chars …) is wrapped and will not measure`, `NeighbourUnmeasured` in 5-8 ms, 0 gestures, nothing on screen; the walk after the press then logged `passing over a node … beyond the screen's edge`. In run 3 the label was already measured, and this press stepped as below |
| `← char` again | `passing over a node … beyond the screen's edge`, the block step into the `Talk` tab: the move onto its row landed in `Article`, slid onto `Talk`, and walked back released to `0 -> 3` (`k` selected), 4 gestures, 1.6-1.8 s; the zone grab at x 45.5 was answered, and no magnifier was left |
| `→ char` back, `← char` | `3 -> 0` of the hatnote (2 gestures, 0.8 s), then `0 -> 3` again (4 gestures) |

The rig's page served over `adb reverse` shows the label cut off after `Dow`, and the long-press on `use`
selects `the` (`4..7` of a 28-character `For the use of editors, see `). `⇄ swap`, `⇤ word` to `0..7`,
then, 2 runs of 2:

| press | result |
|---|---|
| `← char` | `passing over a node (12 chars at Rect(1135, 1314 - 1272, 1398)) …`, `0 -> 10` of `Text editor`, 2 gestures, 1.0 s |
| `→ char` | `adjacent: the next node (12 chars at Rect(822, 1314 - 1272, 1398))`, the label, NOT passed over; the slide landed on the label's `0..12`, `Moved(10, 0)` in 0.8 s, and the screenshot showed the selection starting at `PDF` |
| `← char`, `→ char` after it | `HandleLost` (0.5 s, 1 gesture) and `HandleLost` (4.8 s, 8 gestures), the selection intact |

On the way down the label's box read `Rect(822, …)` with the selection over it, against `Rect(1135, …)`
before, and the off-screen test did not fire. A second `⇤ word` from the hatnote's 0 passed over the label
and went into the heading, `0 -> 4`, 9 gestures, 2 runs of 2.

**A selection that passes over the label makes the phone's Chrome scroll the link's overflow, so the
text's box moves and the screen's edge no longer cuts it. The walk now also passes over text that its
PARENT's box cuts off.** A temporary probe on the walk, on the phone (2026-10-14, Chrome 154.0.8037.127,
the old announcement in effect), read the label before and after the step up. Before, the text's box was
`(1135, 1314 - 1272, 1398)`, the link's own box. Its rectangles were `1135..1186`, `1182..1226`,
`1223..1272`, then nine of zero width at 1272. After, the text's box was `(822, 1314 - 1272, 1398)`, with
rectangles from `822..872` to `1233..1272`, all of real width. The parent link (`chromeRole=link`,
`cssDisplay=inline-block`) was still `(1135, 1314 - 1272, 1432)`. So the label's first nine characters are
laid out left of the link and hidden by its `overflow: hidden`, and Chrome reports them where they are laid
out. The screenshot showed `PDF`. `HandleLocator.clippedByParent` passes over a text leaf whose box runs past
its parent's on a side when the character at that end lies wholly outside the parent's box. It asks twice,
like the screen test, and asks nothing of a leaf inside its parent's box. Long-press `the`, `⇄ swap`,
`⇤ word` to `0..7`, then the presses below. Chrome was force-stopped before each run:

| press | before | after, phone, 3 runs of 3 |
|---|---|---|
| `← char` | `0 -> 10` of `Text editor`, 2 gestures | the same, ~1.0 s |
| `→ char` | onto the label's `0..12`, `Moved(10, 0)`, then `HandleLost` twice | `passing over a node (12 chars at Rect(822, …)) whose first character is outside its parent's box Rect(1135, 1314 - 1272, 1432)`, `10 -> 0` of the hatnote, 2 gestures, 0.82 s; the screenshot showed `For the` selected and `PDF` not |
| `← char`, `→ char`, `→ char` | not reached | `0 -> 10 -> 0 -> 1`; the step up passed over the scrolled label the same way |
| control: Wikipedia's hatnote `For`, `⇄ swap`, `← char`, `→ char`, `← char`, 1 run | `0 -> 3 -> 0 -> 3` through `Talk` | the same; the page-tools label stays inside its parent and goes by the screen test |
| control: one-line rows, `here` on row 001, `→ char` ×2, `← char` ×2, 1 run | as before | `28 -> 1 -> 2 -> 1 -> 28` |
| control: the rig (Chrome 143), the same page and presses, 2 runs | `0 -> 10 -> 0 -> 10 -> 0 -> 1` | the same. The rig's Chrome never scrolls the label (its box stayed `(642, 831 - 720, 877)`), so the new test does not fire there |

**A HAND scroll can take the moving edge off screen, and Chrome then answers `refresh()` with a box
squashed flat against the viewport's edge.** A scroll announces nothing, so the pad keeps the
announcement's bounds. `latestWithFreshBounds` re-reads them, and it used to hand the old bounds back
whenever the re-read was empty or failed. On the handset (2026-10-11), after a 1050 px hand scroll
carried the line under the omnibox, `→ char` grabbed at y 1404, the line's row from before the scroll.
It landed on page text and left the selection as a caret in another node. On the rig (2026-10-12, Chrome 143, a
served page of one-line rows) it reproduced on the first try. Long-press `alpha` at y 1000, then
`input swipe 600 1100 600 300 1200`, then `→ char`. The grab went in at y 1051, followed by six held pushes on the
page, 7 gestures. The re-read had succeeded: the node came back as `Rect(32, 271 - 502, 271)`, zero
height, at the web contents' top. Scrolled the other way, below the screen, it came back as
`Rect(32, 1472 - 502, 1472)`. So every press now starts with `SelectionDriver.movingNodeOffScreen`. It
refuses, with nothing touched, when the node cannot be re-read, when its box is empty, or when the box
misses the page's drawn area (`ContentBand.drawn`, the band before the pad is cut off, because a handle
under the pad is reachable). The press ends `OffScreen`, "the selection is scrolled out of view —
scroll it back". Measured after the change, Chrome force-stopped before each run:

| press | result |
|---|---|
| `→ char`, `⇥ word`, `⇟ page` after the 800 px scroll, 3 runs | each refused before its first gesture, 0 gestures, the status line as above |
| the page scrolled back 800 px, then `→ char` / `← char` | `13 -> 14`, `14 -> 13`, 1 gesture each, 3 of 3 |
| control: a 150 px scroll, the row still on screen | the grab aimed at the new row (y 917), `13 -> 14 -> 13` |
| control: the row scrolled down under the pad (handle at y 1243) | `13 -> 14 -> 13`, 1 gesture each; then scrolled below the screen, refused |
| controls: `⇟ page` ×2, `⤓ end` (12 pages to row 120), `← char` ×2 and `→ char` after it, `⤒ start` | as before |
| control: the debug target's `TextView`, `char →`, `char ←`, `word →` from `bravo` | `11 -> 12 -> 11`, then `11 -> 19` |

Both branches refuse: the squashed box and a failed `refresh()`, which [document-ends.md](./document-ends.md) records for
an off-screen anchor. The check runs once, when a press starts. Inside a press the pad's own drags
keep the moving handle on screen, so the re-reads there are unchanged.

**The phone confirms it, and takes the same branch as the rig (2026-10-14, OnePlus 15, Chrome 154,
`en.wikipedia.org/wiki/Text_editor`).** Chrome announced selections the old way (`seeded from a fresh
selection`), so the extended-selection trial was not active. Long-press `interactive` in the lead
(`4..15`, node `Rect(378, 1271 - 721, 1341)`), then `input swipe 900 1700 900 700 1200`, which carried
the line under the omnibox. The omnibox stayed shown. `refresh()` succeeded, as on the rig, and returned
the box squashed onto the web contents' top, `Rect(378, 337 - 721, 337)`:

| press | result |
|---|---|
| `→ char` after the scroll, 3 runs | `the moving edge's node has no box on screen (Rect(378, 337 - 721, 337)) — refusing to touch`, nothing dispatched, the toolbar still up; the status line read `the selection is scrolled out of view — scroll it back` |
| `⇥ word` and `⇟ page` after it, 2 runs | the same refusal |
| scrolled back (`input swipe 900 1100 900 2100 1200`), then `→ char`, `← char`, 3 runs | `15 -> 16 -> 15`, 1 gesture each, 0.58-0.74 s |
| control: a 300 px hand scroll that keeps the line on screen, then `→ char`, `← char` | grabbed at the new row (y 1114, the node now at `995..1065`), `15 -> 16 -> 15`, 1 gesture each |

The item's scroll-back swipe started at y 600, and that is where Chrome put the floating toolbar after the
scroll, so it scrolled nothing. Start such a swipe clear of the toolbar.

**A node still on screen can stop answering `refresh()` too, and a walk down the live tree cannot find
Chrome's page text again.** On the handset (2026-10-14, Chrome 154, a zoomed-out page of one-line `<p>`s
with indented `<h2>`s 720 px below), a page step moved the END back onto `Paragraph 1`'s end at
`Rect(36, 367 - 803, 422)`, on screen. Every press after it refused with `the moving edge's node cannot be
re-read`, and nothing was announced to replace the node. The omnibox hid during that page's scroll (band
337 -> 141), so Chrome may have rebuilt its tree. The `handset` profile did not reproduce it. Now, when
`refresh()` fails, `SelectionDriver.relocatedStaleSource` logs the stale node (`stale: refresh() refused on
…`) and its parent, then walks the target's windows from their roots. It logs the nodes at the announced
box and the same-length nodes holding it. Where exactly one node of the same class and text length sits
at the announced box, `SelectionObserver.substituteSource` reads it as the source until the next
announcement. Anything else refuses as before. **On Chrome page text the walk never reaches the
announced node**, because the `<p>` lists no children ([block-steps.md](./block-steps.md)). On the rig the walk
visited 80 nodes and found only the `<p>` holding the text (`1 of the same length holding it [Rect(21, 667 -
454, 699)]`), and the stale node's parent was that `<p>`. So for page text the re-homing is unproven, and
the next phone occurrence's log says which shape the phone has.

`adb shell run-as dev.mnaoumov.selectionpad touch files/force-stale-source`, then `rig.ps1 rebind`, makes the moving
edge's node refuse `refresh()` once per announcement, on a debuggable build (it logs `debug: treating the
moving edge's node as one refresh() refuses`). `rm` it and rebind to undo. Measured 2026-10-14 on the rig:

| target, presses | result |
|---|---|
| marker on, the debug target's `TextView`, `bravo`, then `→ char`, `← char`, `⇥ word` | `1 of the same class and length at Rect(32, 496 - 513, 545)`, `reading the live node`, then `11 -> 12 -> 11`, `11 -> 19` |
| marker on, Chrome 143, `charlie` on the served page above, `← char` | `0 of the same class and length`, refused as before (`OffScreen`, 0 gestures); the `→ char` after it, the marker already spent on that announcement, went `35 -> 36` |
| control, marker off, the same page: `→ char`, `← char`, `⇟ page` ×2 | `35 -> 36 -> 35`, `35 -> 36`, then into `Encoding 1` (`36 -> 3`); no `stale:` line |

**The phone did not reproduce it (2026-10-14, OnePlus 15, Chrome 154.0.8037.127).** Chrome announced
selections the old way (`seeded from a fresh selection`), so the extended-selection trial was not active.
The page and presses were the original failure's: the zoomed-out page of one-line `<p>`s with
`padding-left: 420px` `<h2>`s 720 px below. Chrome was force-stopped and the service rebound before each
run, then long-press `charlie` in `Paragraph 1` (`28..35`). On page 1 the omnibox hid every time (band
`337 -> 143`), which was the candidate cause, and the step moved back onto `Paragraph 1`'s end as before.
`refresh()` kept answering:

| presses | result |
|---|---|
| `⇟ page` ×3 (1 run) or ×4 (3 runs), `← char`, `→ char` | `35 -> 36 -> 2 -> 36`, and `-> 2` on the fourth, then one character each way |
| `⤓ end`, `← char`, `→ char`, 2 runs | one sweep of 62 page steps to `Encoding 30`'s end (`35 -> 11`) in 132 s, then `11 -> 10 -> 11`; the other ended `HandleLost` on page 24, on a seam flap that is tracked on its own |
| `⤓ end` cut short by a tap, 3 runs | 5 page steps each, then one character each way |

No run logged `stale:` or `cannot be re-read`. So the refusal is unreproduced, and the walk's logging stays
in place for the next time it occurs.
