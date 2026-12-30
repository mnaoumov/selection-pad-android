# What a selection announcement says, and whose frame its offsets are in

**`getActionList` lies, and so does a `true` return.** Native read-only `TextView`s in
`com.android.settings` advertise `ACTION_SET_SELECTION`, and `performAction` on them **returns `true`** —
while producing no selection at all (`textSelectionStart/End` stays `-1..-1`, nothing on screen). Never
treat an advertised action, or a `true` return, as evidence that anything happened.

**A selection event is a change notification, not a state query.** `TYPE_VIEW_TEXT_SELECTION_CHANGED` only
fires when the range CHANGES — re-selecting the same word is silent — and nothing lets you *ask* what is
currently selected, because `textSelectionStart/End` stays `-1` on page nodes. Track it from the stream.

**`from`/`to` are ANCHOR and FOCUS, not min and max.** Drag the *start* handle below the anchor and they
arrive reversed — `from=27 to=19`. Taking `from` as the left edge therefore derives the RIGHT handle's
pixel, so each step grabs the wrong handle and the selection flips end over end; measured 2026-09-02 as six
straight oscillating steps before the cause was visible. Normalise with `min`/`max` everywhere.

**Long-pressing inside an existing selection does not re-select.** The range never changes, so no event
fires, and anything waiting on the announcement is left with nothing to work from. Clear the selection with
a tap somewhere neutral before a long-press that is meant to start over.

**The event's source node follows the MOVING end of the selection.** Grow a selection past its node
and the next event describes the node containing the new end, with that node's own bounds — usually
single-line and tight — so interpolation starts working again by itself. Measured: a three-line
selection drove four clean `servo` steps because its source had become the single-line node holding
the end. The genuinely hard case is therefore narrow: **a line wrap INSIDE one node**, the only place
where the source stays coarse while the end moves.

**Only the MOVING edge is derivable; the other one is not.** `low`/`high` are offsets into the
SOURCE node, not into the selection, so on a multi-line selection the non-moving edge computes to
nonsense — a start handle at x=26 whose real position was ~556, a line higher. Derive the edge being
moved and never the other.

**Do not read node identity off bounds alone.** Neighbouring nodes on the same line have plausible
bounds and entirely different text: a probe's caret landed on the node holding `" for editing text
files."` and was briefly taken for a finer view of the node holding `", shown here, are often
included…"`. Check the text (or the length) before concluding two nodes describe the same run.

**The announced offsets are LOCAL to the event's source node.** When a selection grows past a node's edge
the source switches to the newly-covered node and the offsets restart from it — the run below stepped
`…46, 47, 48` on a 48-character node and then reported `0..4` on the next one. There is no document-wide
offset anywhere in this mechanism.

**The caret between two adjacent nodes can be announced in EITHER node's frame.** Measured 2026-09-24 on
`ERR_INVALID_URL`, Chrome force-stopped: `char ←` from `0..1` of the paragraph landed on `9..15` of
`"chrome://terms/"`. That is the paragraph's offset 0 in the previous node's frame, as its length, and it
is exactly one character. A target of `sourceLength - 1` read it as an overshoot and took one more character
off. So a step that crosses a node is reckoned across the seam as if the nodes were adjacent
(`SelectionDriver.crossedTarget`): leftward `length + start - 1`, rightward `start + 1 - previous length`.
Where that falls outside the landing node, the held path takes its landing as the step. After the fix, cold:
`char ←` 1 → 15 in 1 gesture, `char →` 15 → 1, and `char ←` from 15 → 14 inside the node.

**The correction that follows a crossing can land on the seam in the OTHER frame too.** Measured 2026-09-24,
Chrome force-stopped: long-press `terms` (`9..14`), `char →`. The grab crossed to `0..2` of the paragraph, the
target was 0 (the seam), and the released walk-back reached it, but Chrome announced it as `9..15`, in the
previous node's frame. `walkBackTo` then read 15 as fifteen characters short of 0 and dragged the handle across
the whole node, which destroyed the selection. A held correction did the same once (`1 -> 9..15`, read as 15
back). So `heldCorrect` and `walkBackTo` now carry the snapshot whose node the target is counted in, and a
landing in another node is judged by `SelectionDriver.isSeamOf`. If that landing is the seam, it is the target.
Anywhere else the walk stops where it is, because correcting it would need a grow reckoned in a frame it does not
share. After the fix, four cold runs of `char →`, `char →`, `char ←`, `char ←` went 14 → 15 → 1 → 15 → 14.
That is 16 presses of 16 exact, with the seam walk-back taking 2 gestures and about 1 s. The held-correction
branch is built but has not fired again on the rig.

**A selection can be announced from a node with no text of its own, in that node's frame, and it is
re-homed onto the text leaf that holds the focus.** On the phone (2026-10-14, Chrome 154.0.8037.127, the
old announcement in effect), a served `<p>Editors run code and provide a <span>debugging
environment</span>.<sup>[4]</sup> More text after it, which wraps.</p>` was announced from the `<p>`:
an `android.view.View` with `srcLen=0` and the paragraph's box. Its offsets count the `<p>`'s text
leaves end to end: `Editors run code and provide a ` (31), `debugging environment` (21), `.` (1),
`[4]` (3), ` More text after it, which wraps.` (33). So a long-press on `environment` came as `41..55`,
which is `environment.[4`. The highlight covered `[4` above the line. A `→ char` from `.` landed on
`31..54`, one character into `[4]`, where it was aimed. The pad has no node to aim by there, so every
press after it ended `HandleLost` in about 410 ms with 1 gesture. With Wikipedia's citation markup
(`[`, `4`, `]` as nodes of their own) the same steps were announced from the leaves.

`SelectionObserver.inTextLeaf` now walks such a node's text leaves in tree order, sums their lengths,
and rewrites the range into the leaf holding the focus, in the shape the old event had: `anchor..focus`
when the anchor is in that leaf too, `0..focus` when it is not. A focus on a seam is in both leaves.
An END (the focus after the anchor) goes in the leaf before it, because a `0..0` in the leaf after reads
as no selection, and a START goes in the leaf after it, at its offset 0. A walk that meets an image or a
control leaves the announcement as it arrived. Chrome's image link, a `View` with no text over an `Image`
with a file name, is announced as `0..0` and has its own rule in the driver. An extended selection
whose focus is a text offset in such a node is read the same way. That shape has not been seen.

**The rig's browsers do not announce this way, so a debug marker makes them.** Chrome 143 and Chromium
r1709360 announced every step on the same served page from the leaves. `adb shell run-as dev.mnaoumov.selectionpad
touch files/force-container-frame`, then `rig.ps1 rebind`, rewrites a Blink leaf's announcement into the
frame of its nearest ancestor with no text, on a debuggable build. It logs `debug: announcing <a>..<f> in
its parent's frame as ...`, and that rewrite is then fed through the re-homing. `[4]`'s own parent
is the `<sup>`, which carries `[4]` too, so the marker climbs past it. `[4]` is announced from a `TextView`
that the `<p>` does not list, where the `<p>` lists a `View` with the same box and length, so that is
how it is matched. A leaf's `0..focus` does not say where an anchor in another leaf is, so the anchor last
simulated in the same container stands in for it. `rm` the file and rebind to undo. Measured 2026-10-14
on the rig, the browser force-stopped before each run:

| run | marker on, re-homing off | marker on, re-homing on |
|---|---|---|
| Chrome 143, long-press `environment`, `→ char` ×4, `← char` ×4, 2 runs | announced from the `<p>` as `41..52`, `srcLen=0`; every press `HandleLost` in 430-510 ms, 1 gesture (1 run of 3 presses) | `21 -> 1` (`.`) `-> 1` (`[4]`) `-> 2 -> 3 -> 2 -> 1 -> 1` (`.`) `-> 21`, 1 gesture each, every landing re-homed |
| Chrome 143, long-press `debugging`, `⇥ word`, `→ char` ×3, `← char` | not run | `9 -> 21` in 7 gestures, then `21 -> 1` (`.`) `-> 1` (`[4]`) `-> 2 -> 1`, 1 gesture each |
| Chrome 143, long-press `More`, `⇄ swap`, `← char` ×3, `→ char` ×3 | not run | the START `1 -> 0` (re-homed as `5..0` of ` More…`, the leaf after the seam) `-> 2` of `[4]` `-> 1 -> 2 -> 0 -> 1`, 1 gesture each |
| Chromium 157 (through the extended rung), long-press `environment`, `→ char` ×3, `← char` ×3, 2 runs | not run | `21 -> 1 -> 3 -> 1`, then `1 -> 3 -> 1 -> 21`, the same as without the marker (Chromium keeps no caret inside `[4]`) |

The controls, without the marker, are unchanged and log no re-homing. The same page on Chrome 143 went
`21 -> 1 -> 1 -> 2 -> 1 -> 1 -> 21`, and on Chromium 157 `21 -> 1 -> 3 -> 1 -> 3 -> 1 -> 21`, the last
press in 4 gestures with or without the marker. `⤒ start` on a page that opens with `<a><img></a>`
moved off the image's `0..0` onto the heading, and `0 -> 1 -> 0` followed. The one-line rows went
`28 -> 1 -> 28` and `⇥ word` `28 -> 4`. The debug target's `TextView` went `11 -> 12 -> 11` and `11 -> 19`.

**The phone confirms it (2026-10-14, OnePlus 15, Chrome 154).** Chrome announced selections the old way
(`seeded from a fresh selection`), so the extended-selection trial was not active. The page was the
served `<p>` above (20px sans-serif, `padding-top: 300px`, `margin: 16px`), there was no marker, and Chrome
was force-stopped before each run. The phone announces only some landings from the `<p>`. A selection
whose focus is inside `[4]`, or on one of `[4]`'s seams, comes from the `<p>` (`srcLen=0`, 5 text leaves).
Every other landing comes from its own leaf, as before:

| sequence, 3 runs of 3 | result |
|---|---|
| long-press `environment`, then `→ char` ×2, `← char` ×2 | `41..55` re-homed onto leaf 4 (`[4]`, a `View` of 3) as `0..2`, i.e. `environment.[4`; then `2 -> 3`, `3 -> 1` of ` More …` (`inline:`), `1 -> 3`, `3 -> 2`, 1 gesture each, 0.56-1.08 s |
| long-press `debugging`, `⇥ word` ×2, `→ char` ×3, `← char` ×3 | `9 -> 10 -> 21`, then `21 -> 1` of the 1-character `.` leaf, `1 -> 1` of `[4]` (`31..54` re-homed as `0..1`), `1 -> 2`, then back `2 -> 1 -> 1` (`.`) `-> 21`, 1 gesture each |
| a rebind, long-press `More` (`1..5`), `⇄ swap`, `← char` ×5 | the START `1 -> 0` (the seam), `0 -> 2` of `[4]`, `2 -> 1 -> 0`, then onto `0..1` of `.`, 1 gesture each, 0.70-0.87 s; the last screenshot showed `.[4] More` selected |

No press ended `HandleLost` or said `cannot see a selection`. Three announcements fell on a seam, and each was
re-homed by the edge's rule. `41..56`, the END after `]`, went into the leaf before it, as `0..3` of `[4]`.
`61..56`, the START on that same caret, went into the leaf after it, as `5..0` of ` More …`. `61..53`, the START
between `.` and `[`, went into `[4]` as `0..0`. The next step left, onto the seam between `environment` and `.`,
was announced from `debugging environment` itself on its last caret, so it was `startAfterSeam` that read it
as the `.`'s first caret.

The task's single `⇥ word` from `debugging` did not reach 21. On the phone that long-press was announced from
its own leaf as `0..9`. That reads as a drag into a node not seen before (`not a fresh selection`), so nothing
was seeded, and the word walk stopped on 10, the next word's start, as it does wherever no end is known. A
second `⇥ word` went on to 21. The active edge also outlived a fresh selection then: a run that did not rebind
first had its `⇄ swap` move the END instead. A fresh selection resets it to the END since 2026-10-30.

**Rows of a scrolled page land in identical rectangles, so a node is known by its identity, not by
its bounds.** Rows 047 and 058, both 27 characters long, were both at `(32, 1007 - 424, 1045)`
either side of one page step. The bounds-and-length key read that as "did not move" and stopped
`end` after one page. `nodeKey` now uses `AccessibilityNodeInfo.hashCode`, which is the node's
own id and window, and falls back to the bounds only where an event carries no node. For the same
reason, `Moved` carries `crossedNode`. Offsets from two different nodes compare as nothing: a
page step went `19 → 19` four times running, one row-shape apart.

**Chrome announces a node that does not hold the anchor as `0..focus`.** Grow the END into later
nodes and that reads correctly as `0..19`. Carry the START into an earlier node and Chrome still
says `0..14` for a START on column 14, where the covered range would be `14..27`. `low()` read the
START at column 0, where there is no handle, and the next grab scrolled the page instead.
`SelectionDriver.inMovingFrame` rewrites such an announcement to `focus..length` for the START edge.

**A START on an inline node's LAST caret is announced `0..length`, and the rewrite above would make
that empty, so it is read in the node after it.** That caret is the seam: `As |source code` is the
end of the 3-character `As ` node and the start of the link. On the handset (2026-10-14, Wikipedia's
`Text_editor`) a `⇞ page` put the START there, Chrome announced it from `As ` as `0..3`, and the pad
left it as it arrived, so `low()` read it as offset 0, before the `A`. `← char` then took the block
step into the previous paragraph and ended `HandleLost`, and `→ char` read a one-character step as
four. `SelectionDriver.startAfterSeam` is the mirror of `endBeforeSeam`: when the next text leaf in
tree order starts on the same row, the caret is read as that leaf's offset 0 (`0..length`, or
`0..anchor` when it holds the anchor). A block's last caret is left alone, because the next block's
first caret is on another row. Measured 2026-10-14 on the rig, Chrome 143 force-stopped before each
run, a served `<p>As <a>source code</a> is text, …</p>` above two one-line rows: long-press `alpha`
on the last row, `⇄ swap`, `← char`, then the START handle dragged by hand (`input motionevent`) onto
the seam after `As `:

| press | old build | new build, 3 runs of 3 |
|---|---|---|
| `← char` from the seam | `edge=START at 0..3 moving=0`, the block step grabbed at x 14 inside the left side zone, `HandleLost` in 563 ms; the status line blamed the edge zone | `0..11` of `source code` (`a START announced on its node's last caret — reading it as the first caret of the text after it`), onto `2..3` of `As `, 1 gesture, ~0.74 s; the screenshot showed the selection starting at the space |
| then `→ char`, `→ char`, `← char`, `← char` | not reached | `2 -> 0` (the seam, re-homed) `-> 1 -> 0 -> 2`, 1 gesture each, 0.57-0.76 s |
| control: START on the last row's first caret, `← char`, `→ char`, `← char` | as before | `0 -> 41 -> 0 -> 41`, the block step, 2 gestures each |
| control: the debug target's `TextView` from `bravo` | as before | `11 -> 12 -> 11`, `11 -> 19`; after `⇄ swap`, `6 -> 5 -> 6` |

**The phone confirms it (2026-10-14, OnePlus 15, Chrome 154.0.8037.127, `en.wikipedia.org/wiki/Text_editor`
with *Plain text and rich text* expanded).** Chrome announced selections the old way (`seeded from a fresh
selection`), so the extended-selection trial was not active. Chrome was force-stopped and the service rebound
before each run. Scroll the omnibox away by hand, so the band is `Rect(0, 141 - 1272, 2180)`. A long-press on
`a` in `… is represented by a fixed-length …` selected nothing, so long-press `fixed-length` (`96..108`), then
`⇄ swap` and `← char` ×2 onto `a` (94). Then `⇞ page`: `scrolled -595..-606 of -625..-639` and a drag to
(97.5, 484), which landed the START on `As |source code`. The press logged `a START announced on its node's
last caret (in TextView srcLen=3 …) — reading it as the first caret of the text after it (11 chars …)` and
ended `Moved(94, 0, crossedNode=true)` in 1.6-1.7 s and 2 gestures. Then:

| press, 3 runs of 3 | result |
|---|---|
| `← char` | `edge=START at 0..11 srcLen=11`, `inline: leaving the node for the next one on its row (3 chars)`, onto `2..3` of `As `, 1 gesture, 0.74 s; the screenshot showed the selection starting at the space |
| `→ char`, `→ char`, `← char`, `← char` | `2 -> 0` (the seam, re-homed again) `-> 1 -> 0 -> 2`, 1 gesture each, 0.58-0.75 s; one character on screen each |

No press took the block step, ended `HandleLost` or said `cannot see a selection`. In one extra run the swap
from the run before carried over, so the END moved. `⇞ page` then crossed the anchor and put the START on the
other seam, `source code| is text`. That START was announced from `source code` (`srcLen=11`) and re-homed onto
the 58-character ` is text, …`. From there `← char` went `0 -> 10` of `source code` in 3 gestures, through the
inline push. Then `→ char`, `→ char`, `← char`, `← char` went `10 -> 0 -> 1 -> 0 -> 10`, one character each.

**The same misreading made a `⤒ start` sweep stop on a caption link below an image.** On a served
page with a lead row, then `<figure><a><img></a><figcaption>Editors like <a>Mousepad</a>, …`, then 40
rows, a page step put the START on the seam `Editors like |Mousepad`. Chrome announced it `0..13` from
`Editors like `, which the pad read as that node's offset 0, so the corner drag grabbed at (92, 707),
142 px left of the handle drawn at `Mousepad`. The grab missed the handle and scrolled the page
instead. The press reported `Moved(0, 0, crossedNode=false)`, the selection still started on
`Mousepad`, and the next presses said the node was scrolled out of view. Measured 2026-10-14 on the
rig, Chrome 143 force-stopped before each run, long-press `row` on row 002, then `⤓ end`, `← char`,
`⤒ start`: the build before `startAfterSeam` did exactly that, and with it the corner grab is at
(234, 707), on the handle. The START reaches the lead row's caret 0, 3 runs of 3, and `→ char`,
`← char` then go `0 -> 1 -> 0`. During that corner drag, the last announcement can be the image
link's `0..0`, which is re-homed onto the caption, so the press's own report names the caption. The
announcement from the lead row arrives after the press, and the next press reads `0..22` there.

**After a swap on a selection spanning nodes, the edge to move is in no announced node, so the pad
reads it where the anchor was last placed.** The announcement describes the edge that last moved. A
`page ↑` after `end` + `⇄ swap` once located the START at the END row's offset 0, `(14, 1469)`, under
the pad, and dragged across the page from there. So the press used to refuse (`EdgeUnknown`, "nudge
its handle once"), and that refusal is what the owner met on the phone (2026-10-30) as "after swap,
the pad loses the selection handle": on a Wikipedia line a link or a citation is a node of its own,
so one step carries the END out of the long-pressed word's node. The anchor does not move while the
other edge does, so `SelectionDriver.anchorAt` keeps the snapshot that placed it and its offset there.
`⇄ swap` then stands that node in for the announcement (`SelectionObserver.standIn`), in Chrome's
frame for a node without the anchor (`EdgeSwap.plan`: `offset..length` for a START, `0..offset` for
an END), until the next announcement replaces it. The refusal stays where the anchor is not known: a
handle dragged by hand into another node, which a long-press on a node's first word also looks like,
clears the record. Measured 2026-10-30 on the `handset` profile, Chrome 143, a served page of
one-line rows over `As <a>source code</a> is text, …`, long-press `here` (`24..28`) on row 002:

| presses | before | after |
|---|---|---|
| `→ char`, `⇄ swap`, `← char`, `→ char`, `⇄ swap`, `← char`, 3 runs | `28 -> 1` into `As `, then `the START edge is not in the announcing node` on every press | `28 -> 1`, `swap: the START edge is the old anchor at 24`, `24 -> 23 -> 24`, then `swap: the END edge is the old anchor at 1`, `1 -> 28` back out of `As `, 1-2 gestures each |
| `⇥ word`, `⇄ swap`, `← char`, `⇤ word` | not measured | `28 -> 3` (`As `), then the START `24 -> 23`, `23 -> 18` (the start of `bravo`) |
| control: `⇄ swap` inside one node (`alpha` on row 002), `← char`, `→ char`, `⇄ swap`, `→ char` | `12 -> 11 -> 12`, `17 -> 18` | the same |
| control: the debug target's `TextView`, `bravo`, `⇄ swap`, `← char`, `⇄ swap`, `→ char` | as before | `6 -> 5`, `11 -> 12` |

**A new selection moves its END again, and a caret before it makes it a new selection.** The swap
used to outlive the selection it was made on, so after `⇄ swap` on one word and a long-press on the
next, `⇄ swap` went back to the END: on the rig, `← char` in a `<textarea>` long-pressed after a swap
on a page row moved the end, and the swap after it the start. Now a fresh selection puts the pad
back on the END, and the status line says `new selection — moving the end`. A long-press on a node's
first word used to read as a handle dragged into that node and seed nothing. Chrome announces the
caret a clearing tap leaves (`13..13` in the tapped row), and a caret has no handles to drag, so a
range after a caret is now a fresh selection: `Row` on row 004 seeded `0..3`, and `⇄ swap`, `→ char`,
`← char` went `0 -> 1 -> 0`.
