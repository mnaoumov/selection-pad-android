# Per-character rectangles, wrapped nodes, and a step that changes row

**`refreshWithExtraData(EXTRA_DATA_TEXT_CHARACTER_LOCATION_KEY)` on page content is a request to LOAD,
not a query that lies — and that is the single most expensive mistake recorded in this file.** From the
first spike onwards it was written down as "it lies": it returns `true` with a correctly-sized array in
which every `RectF` is just the whole node's bounds, against a control (Chrome's own editable omnibox)
that returns real per-character rects. Every word of that is true of the **first** call. What nobody had
done was ask twice. The first request is what makes Chrome compute the node's inline text boxes;
**a later request on the same node returns real per-character rectangles**, each carrying its own line's
bottom — which is the ROW that a wrapped node's bounds cannot supply and the whole of the wrapped-handle
defect.

Measured on the rig 2026-09-23, against the three-line 81-character paragraph of the `ERR_INVALID_URL`
page, Chrome force-stopped first so nothing was warm:

```
press 1  locate: per-character rects are the node's own bounds here — the platform is not answering
press 2  locate: a measured rect gave the END handle its own row — caret=320.0 lineBottom=863.0 charPx=8.0
```

**80 ms apart**, same selection, nothing else touched — and 863 is the third line's bottom, not the
node's. Dragging the handle at that x with the row it derived grew the selection `new` → `new web`,
on the third line of a wrapped paragraph, which is the thing this project had concluded was impossible.

So the rule is: **ask once to make it measure, ask again to be answered.** `HandleLocator.primeCharacterRects`
does the first ask on the selection ANNOUNCEMENT rather than on the press, which buys the gap for free —
a human takes hundreds of milliseconds to reach a button — and `characterGeometry` deliberately does not
memoise a refusal, so the press that follows re-asks instead of being handed the primer's null.

**The primer fires on every NON-EMPTY selection, not only a wrapped one.** It was first gated on a box
measured to wrap, and a one-line node paid for that on its first press, sized by the node's average
instead of the glyph it crosses. Measured 2026-09-24 on the rig, Chrome force-stopped both times, the
same long-press on `Google` on `chrome://version` and one `char →`:

| primer | the press's ask | reach | time |
|---|---|---|---|
| wrapped nodes only | refused (the node's own box) | 15.54 px, the average | 1100 ms |
| every non-empty selection | answered | 12.0 px, the space it crossed | 639 ms |

Both landed on 7 in one gesture, because a space is forgiving; the reach is the difference that matters
on a narrow glyph. A caret is excluded on purpose: an editable field announces one on every keystroke
and the pad never steps a caret. On a `TextView`, which answers on the first ask, the prime is not
wasted for a rightward press: the success is memoised on that announcement and the press reads it.

**It also fires when a press ENDS, because the announcements a press causes arrive while it is busy,
where nothing primes.** A grow that carries the edge into a new node therefore used to leave that node
unasked, and the next press was cold. Measured 2026-09-24 on `ERR_INVALID_URL`, Chrome force-stopped:
a `word →` from `terms` into the wrapped paragraph, then a `char ←` 3 s later. Before, that press was
refused and grabbed under the third line (y 891); after, it read `lineBottom=767` and grabbed at y 795
on the first.

**A second trap sits on top of it: do not cache the "no".** The rung memoises per announcement so a step
pays one IPC rather than two, and the first version cached the refusal too. That is invisible and total:
the second press on an unchanged selection returned the memo without asking, so the answer Chrome was by
then ready to give could never arrive, and the whole thing read as a permanent refusal. Only a successful
answer is cached now.

**On a cold Chromium 157 the second ask can be refused too, so a press whose caret is refused asks
again before it aims.** Measured 2026-10-13 on the rig, Chromium r1709360 force-stopped before each run,
a served page of one-line `<p>` rows (`padding-top: 300px`), long-press `delta` on row 003, then `→ char`
about 2 s later. In 3 runs of 6 the primer's ask and the press's ask were both refused. The END was then
placed by the `<p>`'s block-wide box, caret 688 against glyphs ending at 502, and grabbed at x 706,
inside the 60 px right edge zone. It missed and ended `HandleLost`. The toolbar was up, but it was
pushed in from the right edge (`130..688`), so the END's ceiling was dropped. Unpushed, that ceiling would have
been 786 anyway, above the average. Now `perform` checks the moving caret on a Blink node, and when the platform
refuses it, re-asks every 100 ms for up to 1 s (`awaitCaretMeasured`), once per announcement. After
the change, 6 cold runs of 6 went `33 -> 1 -> 33`, then `⇥ word` `33 -> 4`. 2 of the 6 needed the wait,
and both were answered on the first re-ask, 100 ms in. Chrome 143 needed it once in 2 runs, and the
debug target's `TextView` never asks (`11 -> 12 -> 11`, `11 -> 19`). With the refusal marker, the wait
runs its whole second and the average's miss remains. Nothing on that row can rule it out.

**A third trap: the whitespace a line WRAPS at has no box, and Chrome answers for it with the node's
own bounds however often it is asked.** Loaded or not, that one index never becomes honest, and a word
grow parks the end edge on exactly that index whenever the word ends a line. Measured 2026-09-24 on the
rig against one 259-character, seven-line paragraph (a plain `<p>` served over `adb reverse`), Chrome
force-stopped before each run, the primer's ask plus two presses 3 s apart:

| selection | the index asked | answered? |
|---|---|---|
| `reader`, line 1 | 12, a space inside the line | yes, on the second ask |
| `selecting`, line 2 | 53, a space inside the line | yes, on the second ask |
| `missing`, line 7 | 243, a space inside the line | yes, on the second ask |
| `phrase`, end of line 2 | 62, the space line 2 wraps at | **never** |

The same refusal came back for the paragraph cut to 80 and to 160 characters, as a bare `<div>`, as
bare body text, and as a text run beside an `<em>`, so length and structure are ruled out. The
`ERR_INVALID_URL` control answered on the second ask in the same sitting. The caret has a character on
each side, so `characterGeometry` now asks the other one when the first is refused. For offset 62 that
is index 61, read from its right edge. The press then logs
`index 62 has no box of its own — the caret was read from 61` and aims at the handle Chrome actually
draws: (602, 1075) against a handle drawn at about (605, 1075).

**A step whose next character is on another row has to change row, not reach sideways.** A rightward
reach from the end of a line has nothing to enter, and `word →` from `small` at the end of line 1 ended
`HandleLost` three presses in three. `SelectionDriver.crossRowDelta` reads the carets of the current and
the destination offset from the same rectangles; when their bottoms differ, the handle travels to the
other row's caret. That applies to every step: the grow, the held first travel, and the walk-back and
held corrections, which is the mirror case of a shrink from a line's first word. Measured 2026-09-24 on
the rig, the same paragraph served lower down (`padding-top: 300px`) so the toolbar stays above:

| press | before | after |
|---|---|---|
| `word →` from `23..28` (`small`, end of line 1) | `HandleLost` | `28 -> 40`, the end of `frustration` on line 2 |
| `char →` from 28 | not measured | `28 -> 29`, 1 gesture |
| `char ←` from 29 | not measured | `29 -> 28`, 1 gesture, back up to line 1 |
| `word ←` from 29 | not measured | `29 -> 28`, 1 gesture |

**Since 2026-12-31 `⇥ word` with the END on Chrome does this in one touch**, straight into the next row's word, unless the handle is in a side gesture
zone: `jumpOntoRowThenGrow`, in [word-steps.md](./word-steps.md). What follows holds for every other row change, and for the START.

**Chrome's grow is CHARACTER-granular across a row change.** One drag aimed 18 px into line 2 landed on
32, inside `frustration` (29..40), and even a drag aimed at line 2's own caret landed on 31. So a word
grow across a wrap is two stages (`changeRowThenGrow`): change row, walk a same-row shrink back onto the
row's first character, which is exact, then grow along the row from there as from any boundary. That
first character is recorded as a boundary only when the character between the rows has no box of its
own (`HandleLocator.hasOwnBox`), i.e. the line wraps at a space. No grow that changed row goes through
`recordBoundary`: the first version did, and 32, 34 and 35 went into the set.

**On Chrome the row change is two moves, never one diagonal line.** A grow goes straight down (or up)
onto the other row at the handle's column, then along that row onto the caret. A shrink goes along its
own row first, then onto the other row. A straight line from a line's last caret to the next line's
first sweeps back along the first line before it leaves it. Once it passes the anchor's column, Chrome
stops following the drag. Measured 2026-10-13 on the rig, Chrome 143, a served `As source code is text,
editors have features for it.` that wraps after `features`. Long-press `features` (`37..45`), then
`→ char`. The grab from (678, 887) to (50, 925) landed on `37..40`, and six held pushes along line 2
announced nothing: `Moved(45, 40)` in 8 gestures, 2 runs of 2. A hand drag on the same line
(`input motionevent`) also left `37..40`. A hand drag straight down and then left landed on `37..46`.
Going down first grows the edge to the other row's end, `37..53`. The slide back along that row is a
shrink, which is character-granular. `heldCharacterStep` holds the pointer between the two moves on
Blink, and so does `changeRowThenGrow` (`overTheWrapThenLift`), which then lifts. A `TextView` keeps the
one line. After the change, Chrome force-stopped before each run:

| presses | result |
|---|---|
| `→ char`, `← char`, `→ char`, `← char` from `features`, 2 runs | `45 -> 46 -> 45`, 2 gestures each, 0.85-1.09 s |
| `⇄ swap` on `for` (`46..49`), then `← char`, `→ char`, `← char`, 2 runs | `46 -> 45 -> 46 -> 45` on the START, 2 gestures each |
| `⇥ word` from `features` | the row change landed on 46 (before: `40..40`, `HandleLost`); the grow on from there is the margin defect in [screen-edge-zones.md](./screen-edge-zones.md) |
| `→ char`, `← char`, `→ char` from the caption's `are` (`14..17`), line 2 at x 110 | `17 -> 18 -> 17 -> 18`, 2-3 gestures |
| `⇥ word` ×2, `← char`, `⇤ word` from `are`, 2 runs | `17 -> 23` (`often`), `23 -> 32` (`included`), `32 -> 31`, `31 -> 24` |
| controls: one-line rows, `→ char`, `← char`, `⇥ word`; the debug target's `TextView` from `bravo` | `20 -> 1 -> 20`, `20 -> 4`; `11 -> 12 -> 11`, `11 -> 19` |

The grow from line 2's first caret of the `features` paragraph now works too. The END handle there
is at x 50, inside the rig's 60 px left gesture zone, and Chrome holds an edge on a word's start, so the
grab is silent. That silence used to be read as a swallowed touch-down. The press now checks the
toolbar instead ([*A silent zone touch-down is answered when the toolbar went down*](./screen-edge-zones.md)): `→ char` from 46 goes `46 -> 47`, and `⇥ word` from `features` goes `45 -> 49`.

**The phone confirms the two-move row change (2026-10-14, OnePlus 15, Chrome 154.0.8037.127).** Chrome
announced selections the old way (`seeded from a fresh selection`), so the extended-selection trial was
not active. The page was served with `body{margin:0 40px; padding-top:300px; font:20px sans-serif}`, so
every line starts at x 140, outside OxygenOS's 84 px strip. `As source code is text, editors have
features for it.` wraps after `editors`, and the next paragraph wraps after `shown`. Chrome was
force-stopped before each run. Long-press the line's last word, then:

| press | result |
|---|---|
| `→ char` from `editors` (`24..31`), 3 runs of 3 | `wrap: first move to (1098.5, 1600.0) -> 24..53` (straight down, the other row's end), then along it to `24..32`, `Moved(31, 32)` in 2 gestures and 0.96-1.12 s |
| `← char` back | first move along line 2's row (`24..53`), then up onto line 1, `Moved(32, 31)` in 2 gestures and 0.82-0.86 s |
| `⇥ word` from 31 | row change to 32, grow try 1 silent, try 2 onto 36 (the end of `have`), 4 gestures, 1.57-1.60 s |
| the same from `shown` (`23..28`), 1 run | `28 -> 29 -> 28`, 2 gestures each; `⇥ word` `28 -> 33` (the end of `here`) |

The screenshot after `⇥ word` showed `editors have` selected.

**The grow escalation stops at the screen's edge.** Each reach is clamped to the screen, and the press
ends once the previous reach was already off it. Measured `word →` from the end of a paragraph's last
line: six tries, the last clamped to x 719, instead of the escalation running on to a 360 px reach.

**So does the walk-back's, and every dispatched point is clamped under both.** `StrokeDescription`
THROWS on a path with negative bounds (`Path bounds must not be negative`), and the throw kills the
process: the pad vanishes mid-press and the system restarts the service a second later. Measured
2026-09-24 on the rig: a walk back from 64 to 63 at the start of a line escalated leftward from a handle
at x 84, and its seventh try aimed below 0. `walkBackTo` now stops once its previous reach was already
off the screen, and `AscAccessibilityService.onScreen` clamps every point a stroke visits, the slop
detours and `HeldPointer`'s links included, so no caller's arithmetic can take the service down again.

**The lie is DETECTABLE, and that is what makes the priming safe.** A rectangle that is both as wide and
as tall as the node it came from is the node's bounds repeated, and a rectangle that is genuinely one
character is smaller than its node by whole characters *and* whole lines — nothing real sits in between.
So the rung *asks*, *checks*, and falls through when the answer is the box; the worst case is one wasted
round trip, and the primer throws its answer away by design.

**Descending the node tree for something finer than the paragraph does NOT work on Chrome — measured,
and it is the rung that stays unproven.** A wrapped Chrome text node is a **leaf**: `childCount` is 0 on
an 81-character three-line paragraph and on a 55-character one on `chrome://version`, so there is no
per-line or per-word child to interpolate across. `HandleLocator.lineNodeGeometry` is that rung and it
reports the negative itself (`the wrapped source is a leaf (81 chars) — the tree has nothing finer`); it
is kept for the surfaces whose trees are not Chrome's, with the caveat that **its success path has never
once fired on a measured surface**, so it is a guarded fallback rather than something proven.

**And `uiautomator dump` is NOT how to answer that question.** The dump shows Chrome's paragraphs as
leaves — and it also never listed the 7-character node that a selection inside one of them announced as
its source, so the two disagree in the direction that matters. Only a walk of the live
`AccessibilityNodeInfo` says what the service can see.

**Asking it for rectangles is not reading text.** It is asked with indices and answers with `RectF`s, so
it has the same standing as `text?.length` — a measurement of the glyphs, never a look at them. Worth
saying out loud, because the name sits close enough to the trust property to read as a breach.

**Interpolation needs a box that hugs its text, and a `TextView` does not give you one.** The debug
target's blocks were `MATCH_PARENT` at first, so a 30-character node reported itself 1208 px wide;
every derived handle landed hundreds of pixels right of the real one and every press failed. It read
exactly like a gesture problem and was a fixture problem — the blocks are `WRAP_CONTENT` now. Worth
remembering before blaming the loop for a target whose node bounds are wider than its text.

**A node's bounds are the UNION of its line boxes when its phrase wraps.** Chrome's nodes do hug their
text, but a phrase running across three lines reports one box covering all three (`196 2314 1060
2507` for 63 characters), and interpolating an offset across that is meaningless. This is a *different*
failure from Obsidian's, where a 4-character node reports the full content width — two causes, one
symptom, and a fix for one need not fix the other.

**What a wrapped node actually denies you is the ROW, not the column.** Every rung takes `y` from
`bounds.bottom`, which on a union of line boxes is the **last** line — right only when the moving edge
happens to be sitting there. An x can be estimated and corrected by the loop; a row cannot, because a
handle one line out is not a near miss but a touch on the page. That is why `SelectionDriver`'s scan now
*refuses* on a box measured to wrap (`HandleLocator.scanRowIsKnown`) instead of hunting sideways along a
row it has no reason to believe: a sideways search is only ever as good as the row it searches, and a
miss there costs the user their selection. **The toolbar-mirror rung is gated the same way**: it answers
with a column and borrows the same `bounds.bottom` row, and on a cold wrapped node it once aimed a drag
under the third line while the edge sat on the first.

That refusal is deliberately narrow — it fires only where the wrap is **measured**
(`sourceLength > 0 && !sourceIsOneLine`). A surface that announces no length at all (Gecko sends
`srcLen = -1`) cannot be classified either way, and keeps the behaviour it had, so nothing that might be
working is taken away to fix something that is not.
