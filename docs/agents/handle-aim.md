# Where the handle is: block-wide boxes, the toolbar bound, and the aim in dp

**A block-level node's `getBoundsInScreen` is the block box, not the text box.** Long-pressing the centre
of an `h1` whose bounds run 56..1218 but whose glyphs end at 547 hits empty space and selects nothing.
Inline nodes hug their text; block nodes do not.

**A selection inside such a node can be announced from the block, and its average then aims nowhere
near the handle.** On the handset (Chrome 154, the extended-selection flag Disabled), `editor` in
Wikipedia's `Text editor` heading was announced from an 11-character node with the heading's
block-wide box. Both per-character asks were refused, and the END was aimed at x 2477 against glyphs
ending near 680. The rig shows the box but not the refusal. On a served
`<h1><span>Text editor</span></h1>` (`28px serif`, `padding-top: 300px`), Chrome 143's node hugs its
text (`average=322.0`), and Chromium 157's has the block's box (`Rect(32, 913 - 688, 979)`, against
glyphs ending at 322). Both answer the second ask, so the box is never used there.

**So where the platform refuses, the toolbar decides whether the average may be used**
(`HandleLocator.averageOutrunsToolbar`). The toolbar's centre tracks the selection's, and the other
edge is inside the box, so `END <= 2·centre − box.left` and `START >= 2·centre − box.right`. Where the
fresh selection was made in this node, both edges are tested, because a box that misplaces one
misplaces both. An average outside those bounds, beyond 24 dp of slack, refuses with nothing touched.
The press ends `ColumnUnknown` ("this block won't say where its text ends"), because the acquire scan
would probe along the row from the toolbar, and a missed probe is a touch on the page. A toolbar
within 24 dp of a screen edge has been pushed in and its centre moved, so the bound it tightens is
dropped. On `editor` it sat at x 32, centred at 311 against the selection's ~241. The tighter rule,
that each edge is on its own side of the centre, is not used for the same reason. Measured
2026-10-05 on the rig with Chromium 157 and the marker file below, Chromium force-stopped before
each run:

| press | before | after |
|---|---|---|
| `char →` from `editor` (`5..11`) | grab at x 706 against a handle drawn at ~344; `HandleLost` in 505 ms, 1 gesture | `ColumnUnknown` in 28-45 ms, 0 gestures, 3 runs of 3 |
| `word →`, `⤓ end` | not measured | `ColumnUnknown`, 0 gestures |
| `⇄ swap`, `char ←` (the START) | grab at x 312, which is the END handle: shrank to `5..9`, then `HandleLost` | `ColumnUnknown` in 28 ms, 0 gestures |

The controls are unchanged. Chrome 143 with the marker, whose box hugs: `char ←`, `char →`, and
after a swap `char ←`, each one character in 1 gesture. `Text` at the left margin, `char →` exact.
Chromium 157 without the marker: `char ←`, `char →`, `⇄ swap`, `char ←`, `char →`, each exact in 1
gesture. The debug target's `TextView` with the marker: `char →`, `char ←`, `word →` (19 -> 25), each
exact. With no toolbar on screen there is no bound and the average is used as before.

**The phone confirms the refusal, and shows that the double refusal happens only on a cold Chrome**
(2026-10-10, OnePlus 15, landscape, Chrome 154 with the extended-selection flag Disabled,
`en.wikipedia.org/wiki/Text_editor`). Chrome was force-stopped before each cold run. In each one,
long-pressing `editor` seeded `5..11` from an 11-character node with the heading's block-wide box
`Rect(326, 596 - 2587, 732)`. The first `→ char` logged `the box's average puts the carets at
1353.7273..2587.0, which the toolbar centred at 1058.0 rules out` and ended `ColumnUnknown` in 22-25 ms
with 0 gestures. The status line read `this block won't say where its text ends`, the selection was
intact and the pad stayed. That happened in 3 cold runs of 3. The next `→ char` on the same selection,
and every first press against a warm Chrome (3 of 3), was answered (`one-line caret measured=823.0
average=2587.0`). That press took the block step onto `0..1` of the `Article` tab in 2 gestures and
1.06-1.08 s. On the way, the move onto the row landed in `Talk` and slid to the neighbour's caret. So
the refusal is the cold first press's, and the press after it works.

**`adb shell run-as dev.mnaoumov.selectionpad touch files/force-refuse-character-rects`, then `rig.ps1 rebind`,
makes every per-character ask refuse** on a debuggable build (it logs `debug: refusing every
per-character ask`), which is how the rig reproduces that phone case. `rm` it and rebind to undo.

**The toolbar bound needs the OTHER edge inside the box, so it is asked only where the anchor is
in the announcing node.** `END <= 2·centre − box.left` holds only while the START is at or right
of `box.left`. An END grown into a later inline node is announced `0..focus` there, with the anchor,
and so the START, in an earlier node to the left. On the handset (2026-10-12, Wikipedia) the END sat
in `environment.`'s 1-character `.` node, `Rect(675, 1810 - 703, 1863)`. Its average, 703, was the
true caret, and a toolbar centred at 585 refused it on every press (`ColumnUnknown`). A 1-character
node's honest rectangle is its whole box, so the per-character ask could not vouch for it either.
`averageOutrunsToolbar` now returns false when the other edge is not known to be in the node, for
the START as well (its bound needs the END at or left of `box.right`). Measured 2026-10-12 on the rig
with the refusal marker, Chrome 143, Chrome force-stopped before each run, a served
`<p>… a <span>debugging environment</span>.<sup>[4]</sup> …</p>` (long-press `environment`, then
`→ char` lands `0..1` of the 3-character `[4]` node, `Rect(460, 1093 - 500, 1133)`, toolbar centred
at 349.5):

| press, END in `[4]` | old build | new build |
|---|---|---|
| `→ char`, `← char`, `⇞ page` | `ColumnUnknown` each, 0 gestures (`carets at 460.0..473.3, which the toolbar centred at 349.5 rules out`) | `1 -> 2 -> 1`, 1 gesture each, 3 runs of 3 |
| `⇞ page` (page at its top) | not measured | no swipe, crossed the anchor onto the heading's offset 0, then `0 -> 1 -> 0` as the START, 2 runs of 2 |
| control: `editor` in `<h1><span>Text editor</span></h1>` on Chromium 157 (box `32..688`) | `ColumnUnknown` | `ColumnUnknown` on the END and, after `⇄ swap`, on the START, 3 runs of 3 |

**The phone confirms it (2026-10-14, OnePlus 15, Chrome 154.0.8037.127, `en.wikipedia.org/wiki/Text_editor`).**
Chrome announced selections the old way (`seeded from a fresh selection`), so the extended-selection
trial was not active. Scroll the page until `debugging environment.[4]` is above the pad, then long-press
`environment`. That seeded `1..12`, and Chrome then announced `0..1` of the 1-character `.` node,
`Rect(675, 1887 - 703, 1940)`. The `[4]` beside it is three 1-character nodes. Every per-character ask
was refused, and `awaitCaretMeasured` waited its whole second each time. No press logged `the box's average
puts the carets at` or ended `ColumnUnknown`:

| press, END in the `.` node | result |
|---|---|
| `⇞ page` | no swipe (`a scroll of -44.0 is under 56.0 px`), the held drag crossed the anchor onto the caption above, now the START, `Moved(1, 0)` in 1.7 s and 1 gesture; `→ char` `0 -> 1`, `← char` `1 -> 0`, 1 gesture each |
| `→ char`, `← char`, `→ char`, `← char` from a fresh selection | `inline: leaving the node for the next one on its row`, onto `0..1` of `[4]`'s `[` (`Rect(700, 1565 - 721, 1618)`), then back onto the `.`, 2 runs of 2, 1 gesture each, 1.6-1.8 s with the 1 s wait; the screenshot showed `environment.` selected |

**On a cold Chrome the heading's first press no longer reaches the refusal, because the caret wait answers it
first.** Chrome was force-stopped before each of 3 runs. Long-press `editor` in the `Text editor` heading
seeded `5..11` from the heading's block-wide box (`average=1218.0`). Each first `→ char` logged `the platform
will not measure the END's caret yet`, then `warm: measured after 100ms` and `one-line caret measured=549.0`.
It then took the block step onto `0..1` of the `Article` tab, `Moved(11, 1)` in 1.1 s and 2 gestures, and the
screenshot showed `editor` and `A` selected. That held in 3 runs of 3. The 2026-10-10 refusal predates the
wait ([*On a cold Chromium 157 the second ask can be refused too*](./character-rects.md)), so on the phone the toolbar bound is now
only reached where the wait's second runs out. That did not happen here.

A second sitting the same day (Chrome 154.0.8037.127, the extended-selection trial not active) repeated it
exactly: 3 cold runs of 3, `measured after 100ms`, then `Moved(11, 1)` in 1.09-1.11 s and 2 gestures. With the
refusal marker (`force-refuse-character-rects`), 2 cold runs of 2 logged `warm: still refused after 1000ms`, and
the toolbar bound then ended the press `ColumnUnknown` in 1.06 s with 0 gestures and the selection intact. After
an answered cold press, a margin grab is still made: `⇄ swap` on `allows` (`6..12`), then `→ char`, grabbed at
x 24.5 in the side zone, was swallowed by OxygenOS, and only then refused (`InEdgeZone` in 495 ms, 1 gesture).
Neither press logged `not learning from this press`, because neither aim was an average.

**Handle geometry is per-app.** Chrome draws teardrops below the baseline; Google Keep draws circles at
the selection's top-left and bottom-right. Do not hardcode one offset pair.

**The handle aim is in dp: `HANDLE_DROP_DP` = 14 and `HANDLE_INSET_DP` = 9. It was once raw pixels
taken off the handset, and on any other density that missed Chrome's handle entirely.**
`HandleLocator` aims at the source node's `bounds.bottom + handleDrop`, and `caret ± handleInset`,
both scaled by the live display density. They used to be the literals 57 and 30 — the gesture spike's
measurement on the handset, which is 560 dpi (3.5x). On the rig (320 dpi, 2x) that put the aim ~30 px
below the handle. Measured 2026-09-23 by scanning a live selection's own handle colour out of a
screenshot — a diagnosis, never something to aim at:

| target | node bottom | end handle | centre | real drop | old aim | outcome |
|---|---|---|---|---|---|---|
| `TextView` (debug target), 320 dpi | 545 | y 545..588 | 566 | 21 px | 602 | grabbed, every step exact |
| Chrome page content, 320 dpi | 767 | y 774..817, x 218..261 | 794 | 27 px | 824 | `HandleLost`, selection destroyed |
| Chrome page content, `wm density 480` | 1151 | y ~1155..1205 | ~1180 | 29 px | 1208 | `HandleLost` |

**Both real devices agree once the pixels are divided by the density.** The handset put the handle
centre 50..57 px below the text, which is 14..16 dp; the rig puts it 27..29 px below, which is 14 dp.
The inset is 30 px there and ~21 px here, 8.5 and ~10 dp. The one outlier is the `wm density 480`
override of a running guest, where the drop stayed at 29 px while the handle grew. That was once read
as "density does not explain it". It is one override of a guest nobody restarted, against two real
devices that agree, so it does not decide the question. At 14 dp the override case is aimed 13 px off
centre, still inside the handle.

**Why a `TextView` never showed it.** Its handle was 35 px from the old aim and every press worked,
because the platform's own `HandleView` takes touches well past its drawn circle. Chrome's composited
handle does not: a ~25 px-radius circle, and a touch outside it lands on the page and collapses the
selection. So **a debug-target pass says nothing about the aim on page content** — measure on Chrome.

**Measured after the change, 2026-09-24, on the rig:** every grab on `chrome://terms/` aimed at
y 795 against the 794 centre. `word →` from `9..14` grabbed and grew across the node's edge into the
wrapped paragraph; `char ←`, `char →` and `word →` after it each moved. Before, every one of those
presses was `HandleLost`. The debug target still steps exactly at y 573 (545 + 28).

**At the handset's density it grabs: measured 2026-09-28 on the `handset` emulator profile** (the
phone's 1272x2772 at 560 dpi, [*The handset profile*](./emulator-profiles.md)), Chrome force-stopped before each run, against a
served page of one-line nodes. There the aim is 49 px below the node and 31.5 px outside the caret.
Chrome drew the END handle's circle about 37 px below the node's bottom and 39 px right of the caret,
with a radius of about 39 px, so the aim sat 12-15 px from its centre. Three long-pressed words
(`bravo`, `charlie`, `made`), each followed by `char →`, `char ←` and `word →`: nine presses of nine
grabbed, none `HandleLost`. Every char press moved exactly one character in one gesture (0.58-0.75 s),
and the word presses went `19 -> 25` (to the end of `delta`) and `14 -> 17` (to the end of `by`).
**The real phone confirms it (2026-10-05, OnePlus 15, Chrome 154 with the extended-selection flag
Disabled, `en.m.wikipedia.org/wiki/Text_editor`).** Every `char` and `word` grab was accepted: from
`interactive`, `char →` went `15 -> 16` in 1 gesture and 0.71 s, aimed 49 px below a node bottom of
1341. From `cost`, `char →` went `142 -> 143` (0.72 s) and `char ←` went `143 -> 142` (0.57 s). Across
the paragraph seam, `char ←` and `word →` each moved in 1 gesture. None of these ended `HandleLost`.
