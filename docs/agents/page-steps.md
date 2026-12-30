# Page steps: the swipe, the toolbar, and a scroll that falls short

## Page, start and end

**Chrome does not auto-scroll a held selection handle. Not the pad's, and not a finger's.** The
page buttons used to drag the handle to the screen's corner and hold it there, waiting for the
target app's edge auto-scroll. Measured 2026-09-28 on the rig, a served page of 400 one-line rows:
the pad's press reported `Moved` after 1560 ms and the page did not move by a pixel. The selection
simply stopped at the last visible row. The control was an injected finger (`input motionevent`)
dragged from the handle to y 1460 and held there five seconds, still and then jiggling by 20 px.
The selection followed the finger, and the page never scrolled. The spike's old `scrollY=3` was
the whole of the auto-scroll evidence, and it does not hold up.

**Above the web contents it does.** A held handle dragged to the screen's top corner, (24, 24), which
is in the status bar and above the omnibox, makes Chrome scroll the page under it to the top. On the
handset (2026-10-12, Wikipedia) a mistaken corner drag from mid-article carried the START to the
article's title. On the rig (2026-10-13, Chrome 143) one from row ~020 reached row 001's offset 0. So
a corner drag is only ever safe at the document's real edge, which is what the entries on a short scroll below and [document-ends.md](./document-ends.md) guard.

**So a page step scrolls with a swipe and then drags the handle across the visible band.**
Scrolling does not move a selection at all; only the drag does. A handle scrolled off screen
cannot be grabbed. So the swipe puts the moving handle at the near end of the band, and the drag
takes it to the far end (`SelectionDriver.pageStep`). The band is the page's outermost scrollable
node with the docked pad cut off: `[0,313][720,1152]` for Chrome on the rig. Measured the same day,
Chrome force-stopped first:

| press | result | time, gestures |
|---|---|---|
| `page ↓` from `bravo` on row 003 | row 014, same column, scroll 346 px | 1.25 s, 2 |
| `page ↓` × 3 more | 11 rows each (a 689 px band), the column kept | 1.22–1.28 s, 2 each |
| `end` from row 002 | the last character of row 400, 36 pages | 56.9 s, 72 |
| `page ↑` × 3, START edge | 11 rows each | ~1.3 s, 2 each |
| `start` from row 310, START edge | offset 0 of row 001, 30 pages | 50.4 s, 60 |
| `char →`, then `word →`, after 4 pages | 19 → 20 → 27, the anchor far off screen | 0.7 s, 1; 1.5 s, 4 |

The swipe stands still for 150 ms before it lifts, so it cannot fling. It scrolls 10–25 px less
than it travels, which is Chrome's touch slop, and the handle is re-located from the node's re-read
bounds after it, never predicted. The swipe starts at the band's far edge, beyond the moving handle,
in the half of the band the handle is not in, a quarter of the way in. It never starts within 42 dp
of the screen's top or bottom. Where nothing scrolls (the debug target's `TextView`), there is no
swipe: `page ↓` there went 11 → 30 in 1 gesture, and `page ↑` on the START edge 6 → 0.

**A planned scroll shorter than twice the touch slop is not swiped at all**
(`PAGE_SCROLL_SLOP_MULTIPLE`). A swipe that lifts inside the slop is a tap on the page, which
clears the selection. The drag then starts where the handle already is, a little short of the band's end.
Measured 2026-10-12 on the rig (Chrome 143, a served page of one-line rows, a hand scroll first so the
handle sat near the band's bottom), `⇞ page` then `→ char`:

| planned scroll | old build | new build |
|---|---|---|
| 13 px | `the selection changed during the scroll`, `HandleLost` in 783 ms; `→ char` `the pad cannot see a selection` | no swipe, 1 gesture, ~0.6 s; `→ char` `6 -> 7`, 2 runs of 2 |
| 23 px | swiped, `scrolled 4 of 23`, 2 gestures, 1.7 s | no swipe, 1 gesture, 0.58 s; `→ char` `6 -> 7` |
| 19, 23, 13 px on the START edge | not measured | no swipe; `→ char` / `← char` `0 -> 1 -> 0` |
| 33 px, and `page ↓` ×2 (348, 768 px) | swiped as before | swiped as before (`scrolled 16 of 33`), `← char` after it exact |

**The phone confirms it (2026-10-14, OnePlus 15, Chrome 154, `en.wikipedia.org/wiki/Text_editor`, the
page scrolled ~600 px by hand).** Chrome announced selections the old way, so the extended-selection
trial was not active. On the phone the slop is about 28 px, so the threshold logged as `56.0 px`. The
band was `Rect(0, 337 - 1272, 2180)`, and `⇞ page`'s near end was y 2033, so a word on the line whose
box ends at y 2013 (handle at 2062) plans a 29 px scroll. Every run below logged `a scroll of … is under
56.0 px, inside the touch slop — no swipe`, and the press then moved in 1 gesture:

| press | result |
|---|---|
| `⇞ page` on the START from `onto` (`1..5`), 2 runs | `scroll=29.0`, no swipe, the drag passed the image and was re-homed onto the hatnote, `Moved(1, 11)` in 0.57-0.63 s; `→ char` `11 -> 12`, 1 gesture |
| `⇄ swap`, `⇞ page` on the END from `onto` | `scroll=29.0`, no swipe, crossed the anchor, now the START, `Moved(5, 15)` in 0.62 s; `→ char` `15 -> 16` |
| `⇟ page` on the START from `use` on the hatnote's first line (handle at y 473 against a near end of 442) | `scroll=31.0`, no swipe, crossed the anchor, now the END, `Moved(8, 9)` in 0.62 s; `← char` `9 -> 8` |
| control: `⇞ page` from `onto` one line lower | `scroll=148.0`, swiped from (954, 361.5), `scrolled 119 of 148` |

**On the handset, the toolbar used to end a page run after one or two pages.** Measured 2026-10-05 on the
OnePlus 15 (portrait, Chrome 154 with the extended-selection flag Disabled) against
`en.m.wikipedia.org/wiki/Text_editor`. The band is `[0,337][1272,2180]`.

| press | result | time, gestures |
|---|---|---|
| `page ↓` ×2 from `interactive` | one band each (scrolls of 899 and 1771 px), the column kept | 1.6 s, 2 each |
| the third `page ↓` | `HandleCovered`: `nowhere to start a scroll clear of the toolbar` | 22 ms, 0 |
| `end` from `interactive` | one page, then the same refusal | 1.6 s, 2 |
| `⤓ end`, then a tap on `← char` 300 ms in | `stopped by a touch during the scroll`, selection intact | 0.75 s, 1 |
| `⇄ swap`, `⤒ start` from `software` | the page's first selectable text, the Wikipedia wordmark | 3.1 s, 4 |
| `⇄ swap` on a selection spanning paragraphs, then `← char` and `⇞ page` | both refused, "can't see the end — nudge its handle once", nothing touched | — |

The refusal had one cause. After the drag, the handle sits at y ≈ 2033..2055, just above the pad.
Chrome puts its toolbar below the selection, in that strip. On the phone the toolbar is wider than
half the screen, so it covers both swipe columns (25 % and 75 %), and `swipeStart` tried only one y.
The rig's toolbar never covered both. The `handset` profile reproduces it. On a served page of 400
one-line rows, Chrome's `Copy / Share / Select all / ⋮` toolbar measured `(121, 2058)-(971, 2226)`,
and the 75 % column is x 954.

**So when the toolbar covers both columns, the swipe starts beside it, on the band's side.** That
point is just inside the toolbar's nearer edge, in the column away from the handle only, because it
is on the handle's own row. It is used only when the swipe's end is still on the screen. Measured
2026-10-05 on the `handset` profile, Chrome force-stopped each run: `page ↓` ×4 from `bravo` moved
one band each, 1.8-1.9 s and 2 gestures. Presses 3 and 4 took the fallback (`scrolled 1655 of 1662`).
`end` went 22 pages to row 400 in 42.6 s and 44 gestures, the fallback included. Before, it stopped
on page 3.

**The swipe also waits for the toolbar, because a swipe placed while it is down lands on it.**
Chrome takes the toolbar down for the drag and puts it back after, below the handle, where the swipe
starts. Inside an `end` sweep the next page's swipe was placed in that gap. On the `handset` profile
it logged `toolbar=null` and `scrolled 0 of 1638`. That reads as the document's edge, so the corner
drag ended the sweep on page 3 with the selection at the screen's corner. Two `page ↓` runs in the
same sitting failed the same way. `pageStep` now places the swipe after
`awaitSelectionOnScreen`. Every measured wait was 25-225 ms.

**Even once it is back, the window list's toolbar can be the previous page's, so the swipe keeps
off the toolbar's whole ROW and away from the handle.** Measured 2026-10-14 on the rig (Chrome 143,
cold, a served page of six one-line rows and forty 340-character wrapped paragraphs, `⤓ end` from
`alpha` on row 002). The listed toolbar kept its width, but its left edge was anywhere from x 32 to 125
and its top anywhere from y 1085 to 1129 from one page to the next. Where the list put it over the
column away from the handle only, the swipe used to start in the handle's own column, at (540, 1138).
That was 41 px below the handle in one run, and 85 px in another. Both scrolled 0, and Chrome took its
toolbar down. In the second, the grab after it moved the END from 164 straight to 341, the document's
end, which is what `Select all` does. A first fix that kept the start just beside the listed toolbar
(14 px above its top) still scrolled 0 twice in 4 sweeps, and one of those ended the sweep 17 pages in.
So `swipeStart` now refuses any start on the toolbar's row, whatever its listed x, and any start
within the handle's reach (`PAGE_CLEARANCE_DROPS`, 42 dp). Then, when the toolbar is on the row, the
swipe starts in the away column, above both the listed toolbar and the handle by that reach
(`toolbar on the swipe's row; starting the scroll at (180.0, 1009.0)`). Chrome puts the toolbar just
beyond the moving handle, so that start is clear of it wherever it really is. After the change:

| run | result |
|---|---|
| `⤓ end`, cold, 5 runs | every sweep to the last paragraph's end (`17 -> 341`), 25-28 pages, 49-57 s; no `no toolbar after the scroll`, and the only short scrolls were the document's edge |
| `⇟ page` ×3, `← char`, `→ char`, `⇞ page` ×2, 2 runs | a page each; `268 -> 267 -> 268`, `226 -> 225 -> 226`, 1 gesture each |
| the debug target's `TextView` from `bravo` | `11 -> 12 -> 11`, `11 -> 19`, `⇟ page` `19 -> 30`, `30 -> 29 -> 30` |

A page step whose scroll falls short but does not reach the edge still advances less than a band
(`scrolled 370 of 738`). The old build did the same from the usual start (`496 of 814` from
(180, 1138)), so that shortfall is older than this change.

**The phone confirms it (2026-10-14, OnePlus 15, Chrome 154.0.8037.127).** Chrome announced selections
the old way (`seeded from a fresh selection`), so the extended-selection trial was not active. Chrome
was force-stopped and the service rebound before each run. Long-press `alpha` on row 002 of the rig's
page (served over `adb reverse`), or `that` in the lead of `en.wikipedia.org/wiki/Text_editor` at its
top, then `⤓ end`:

| page, 3 runs of 3 | result |
|---|---|
| the served page | `17 -> 341`, the last paragraph's end, in 20 pages, 34.1-34.4 s and 40 gestures. Pages 3 to 20 each logged `the toolbar Rect(56, 2115..2125 - 1114, 2269..2279) is on the swipe's row; starting the scroll at (954.0, 1887..1901)`, 147 px (42 dp) above the handle (y 2034-2045), and scrolled 1676-1687 of about 1750 px. The last page found the edge by `down=false` |
| Wikipedia | 4 pages to the footer's last node (`0..12`), 6.9-7.0 s and 8 gestures. Chrome put the toolbar above the selection there, so no page's toolbar was on the swipe's row, and every swipe started at y 2155.5 |

No page logged `no toolbar after the scroll` or `scrolled 0 of`. Control on the served page: `⇟ page` ×3
went one band each (`17 -> 56`, then the column kept), the third through the toolbar-row start, then
`← char` `56 -> 55` and `→ char` `55 -> 56`, 1 gesture each.

**A swipe that scrolls NOTHING mid-document is swiped again, once, from somewhere else.** On the rig
(2026-10-15, Chrome 143, a served page of 720 px margins and indented `<h2>`s ending in `Encoding 30`
over a 1500 px `<div>`), 1 `⤓ end` sweep of 4 stopped on `Encoding 30`'s 3. Its last swipe started at
(180, 1138), the start every other page used, logged `no toolbar after the scroll` and `scrolled 0 of
1009`, and the drag after it went nowhere. The selection was intact. What took the touch is not known:
12 more runs of the same sweep, with the toolbar now logged on every swipe line (`toolbar=...`), were
all clean. On those, the toolbar over a handle under the pad sat at `(205, 175)-(688, 271)`, nowhere
near the swipe. Now `judgeAndDrag` swipes once more when the scroll travelled less than the touch slop
and the scroller still lists the step's direction. The second start keeps a handle's reach from the
first (`swipeStart`'s `avoid`) and logs `the swipe scrolled 0 of … and the page can still scroll —
swiping again from (…)`. `adb shell run-as dev.mnaoumov.selectionpad touch files/force-dead-swipe`, then
`rig.ps1 rebind`, leaves every page step's first swipe undispatched on a debuggable build (it logs
`debug: not dispatching the swipe`). `rm` it and rebind to undo. Measured 2026-10-15 on the rig, Chrome
143 force-stopped before each run, long-press `charlie`, then `⤓ end`, `← char`, `→ char`:

| run | result |
|---|---|
| marker on, 2 runs | every swipe retried from (540, 1138) (9 and 8 retries), `Moved(35, 11)` in 10 page steps, 29-31 s and 40-42 gestures; then `11 -> 10 -> 11` |
| marker off, 2 runs | no retry, `Moved(35, 11)` in 22 s and 32 gestures; then `11 -> 10 -> 11` |
| control: one-line rows, `⇟ page` ×2, `← char`, `→ char` | one band each (`scrolled 586 of 600`, `692 of 718`), then `17 -> 16 -> 17` |

The undispatched swipe is not the rig's own failure, so the retry has not yet met a real zero scroll.

**So a page step forgives a shortfall that the band's own move explains, and settles the band as well
as the node.** `pageStep` re-reads the content band after the scroll, and the document's edge now needs
a shortfall of more than a line PLUS however far the band's top and bottom moved. For the collapsing top bar in [document-ends.md](./document-ends.md)
that is 155 px against 98 + 196, so not the edge. A real edge hidden behind a collapse shows up on the
next page, which then scrolls nothing. `awaitBoundsSettled` compares the band along with the node's
bounds, so a settle cannot end while the controls are still sliding. And the grab re-reads the bounds
after the toolbar and the handle fade; when they moved since the settle, it settles again before it
judges or grabs (`the page moved after the scroll settled`). The rig's Chrome never hides its top
controls on these swipes (the band's top stayed at 313 on every page), so what was measured there
(2026-10-05) is only that nothing else changed: `page ↓` ×4 from `bravo` moved one band each in
1.7 s and 2 gestures, and `end` ran 18 pages to row 400 and found the edge (`scrolled 344 of 710`).

**The phone no longer ends mid-article, but the collapse did not come back to test the fix**
(2026-10-10, OnePlus 15, Chrome 154.0.8037.127 with the extended-selection flag Disabled,
`en.wikipedia.org/wiki/Text_editor` on the mobile skin, four sections expanded). Long-press
`interactive`, then `page ↓`: one band each, `scrolled 899 / 1561-1564 / 1474 / 1414-1418 of` the
planned scroll, 1.56-1.61 s and 2 gestures, and the fifth page found the article's real end
(`scrolled 504-508 of 1585`, the footer on screen), in two runs. `end` from the same word went the same
four pages and the edge, `Moved(15, 12)` in 8.1 s and 10 gestures. The band's top stayed at 337 on
every page of all three runs, so Chrome never hid its omnibox under the pad's swipes in this sitting.
A hand `input swipe` did hide it. The `band moved` and `settling again` branches therefore never fired on
the phone, and they are still proven only by the reasoning above.

The system also rebound the service once in the sitting, with no crash (the pad window was destroyed
and re-added 1.3 s later), and that dropped the pad's view of the selection.

**A short scroll still read as the edge on the phone, with the omnibox already hidden, so a shortfall
now needs the page's agreement too.** On the handset (2026-10-12, Chrome 154, Wikipedia, the omnibox
hidden by a hand scroll, band `Rect(0, 141 - 1272, 2180)`), a START `⇞ page` mid-article swiped from
y 165.5 and logged `scrolled -56 of -230.0 — the document's edge`. The band's move was not forgiven,
and the corner drag took the START to the article's title (the auto-scroll above). Why the swipe fell
short is not known: the log did not show the band after the scroll. It does now
(`scrolled … of … (band <before> -> <after>)`). Whatever the cause, the scroller's scroll actions settle
it. Chrome stops listing `ACTION_SCROLL_UP` only at the page's top (the pull-to-refresh guard reads
the same list). So `judgeAndDrag` calls a short scroll the edge only when the scroller has also stopped
listing the step's direction. Where it lists no actions, the shortfall decides alone, as before. The
ordinary drag that follows is aimed at the band as re-read after the scroll. That way a returning omnibox
cannot put the held drag above the web contents.

**`adb shell run-as dev.mnaoumov.selectionpad touch files/force-short-scroll`, then `rig.ps1 rebind`, makes
every page scroll swipe a quarter of its planned distance** on a debuggable build (it logs
`debug: every page scroll swipes a quarter of its distance`). That is how the rig reproduces the
phone's short scroll, since the rig's Chrome never hides its controls. `rm` it and rebind to undo.
Measured 2026-10-13 on the rig (Chrome 143, a served page of 200 one-line rows, scrolled ~1400 px,
long-press `long` on row 025, Chrome force-stopped before each run):

| press | old verdict | new |
|---|---|---|
| `⇞ page` on the START, marker on | `scrolled -76 of -377.0 — the document's edge`, corner drag, `Moved(23, 0)` on row 001; `← char` then `InEdgeZone` | `short, but the page can still scroll up, so not the edge`, one band (row 025 → 020); `← char` / `→ char` `23 -> 22 -> 23`, 1 gesture each, 2 runs of 2 |
| `⇞ page` on the END, marker on | not measured | one band, crossed the anchor, now the START; `27 -> 26 -> 27`, 2 runs of 2 |
| `⤒ start`, marker on | not measured | 10 ordinary pages, each short, then `up=false` → `the document's edge`, corner drag to row 001's offset 0 |
| controls, no marker: `⇞ page` ×2, `⇟ page`, `⤓ end` | as before | one band each (`scrolled -676 of -687.0`); `end` 18 pages to row 200's offset 41 via `cannot scroll down`; `← char` / `→ char` after both exact |

**The phone ran it, and the scroll did not fall short (2026-10-14, OnePlus 15, Chrome 154.0.8037.127,
`en.wikipedia.org/wiki/Text_editor` with *Plain text and rich text* expanded).** Chrome announced
selections the old way (`seeded from a fresh selection`), so the extended-selection trial was not active.
The omnibox was hidden by a hand scroll, so the band was `Rect(0, 141 - 1272, 2180)`. Hand scrolls did not
hide it on a page that had been open a while, even with the pad's service off. After the page was reloaded,
the first hand scroll hid it. Long-press `a` in `Plain text exclusively …` (`94..95` of a 227-character node),
then `⇞ page`. Every swipe started at (954, 330), and in each run the omnibox came back during the scroll:

| press | result |
|---|---|
| `⇞ page` on the START, after `⇄ swap` | `scrolled -487 of -520.0 (band Rect(0, 141 - 1272, 2180) -> Rect(0, 337 - 1272, 2180))`, then the drag to y 484, `Moved(94, 0, crossedNode=true)` in 1.66 s and 2 gestures |
| `⇞ page` on the END, 2 runs | `scrolled -739 of -772.0` and `-441 of -471.0`, the same band change; `past the anchor`, now the START, `Moved(95, 0)` in 1.70-1.74 s |
| `→ char`, then `← char`, after the START run | `0..3` of `As ` to `1..11` of `source code`, then `1 -> 0`, 1 gesture each, one character each on screen |

So each step scrolled in full and moved the START about one band, onto the paragraph above, never to the
article's title. The band after the scroll read 337, not 141, and the `short, but the page can still scroll
up` branch did not fire. Neither did the old false edge. What made the 2026-10-12 scroll fall short is still
unknown. The START landed on `As |source code`, the last caret of the 3-character `As ` node, which Chrome
announced as `0..3`. The pad reads that as offset 0. The `→ char` was right on screen, but a `← char` from there
took the block step into the previous paragraph and ended `HandleLost` with the START after `cost.`. That is
tracked on its own.

**The anchor scrolling off screen costs nothing.** The announcing node follows the moving edge, so
the moving handle is always the one on screen. The pad never needs to locate the other one.

**Chrome hides its handles while the page scrolls, and a grab before they fade back finds
nothing.** The eighth page of a `start` sweep grabbed where the handle belonged, announced nothing,
and scrolled the page back. The grab now waits for the toolbar to return, which took 150–250 ms,
and 150 ms more. After that, 36 pages and 30 pages ran without a miss.

**Every page of a sweep lands on a node of its own, and a cold one is asked again before the sweep
gives up on it.** `perform`'s caret wait ([*On a cold Chromium 157 the second ask can be refused too*](./character-rects.md))
covers only a press's FIRST page. On the handset (2026-10-14, Chrome 154, Wikipedia) `⤓ end` from the
lead landed the END on 68 of a wrapped 88-character node that Chrome had not measured. The next page
logged `the moving handle cannot be located` and the sweep ended after one page. Where a page step's
locate fails on a Blink node, `warmThenRetry` now asks once more and locates again. When that ask is
refused too, it re-asks every 100 ms for up to 1 s first. It does this once per announcement and node
box, so the re-locate after a page's scroll gets its own try. Measured 2026-10-14 on the rig (Chrome 143
force-stopped before each run), a served page of six one-line rows and forty 340-character wrapped
paragraphs, long-press `alpha` on row 002, then `⤓ end`:

| run | before | after |
|---|---|---|
| `⤓ end`, cold | `Moved(17, 299)` after 2 pages (`the moving handle cannot be located`), 1 run on the old build and 3 on a first version that waited only when its own probe was refused | 24 and 28 pages to the last paragraph's end (`341`), 47-55 s; a third run stopped on page 25, on the swipe defect below |
| what answered | — | the second ask on 19 of 24, 20 of 28 and 14 of 25 pages; the wait on 0, 2 and 6, each answered after 100-200 ms |
| `⤓ end` with `force-refuse-character-rects` | not measured | `still refused after 1000ms`, then the old ending after 2 pages, the selection intact |
| a tap on `← char` mid-sweep, 2 runs | — | `stopped by a touch`, then `← char` `339 -> 338` in 1 gesture |
| controls: `⇟ page` ×3, `← char`, `→ char`, 2 runs; the debug target's `TextView` | as before | one band each, then one character each way; `19 -> 20 -> 19`, `19 -> 25`, `⇟ page` `25 -> 30` |

In two earlier runs, cut short by a tap, the re-locate after page 5's scroll was refused on a node
answered before it. That is why the key includes the box. That refusal did not come back after the
change, so the post-scroll wait has not fired on the rig. On page 25 of one run, the toolbar covered the
column away from the handle, and the swipe started in the handle's own column, 41 px below it. It
scrolled nothing and ended the sweep. That is fixed (*Even once it is back, the window list's toolbar
can be the previous page's*, above).

**The phone confirms it (2026-10-14, OnePlus 15, Chrome 154.0.8037.127, `en.wikipedia.org/wiki/Text_editor`).**
Chrome announced selections the old way (`seeded from a fresh selection`), so the extended-selection
trial was not active. Chrome was force-stopped before each run. Open the article at its top,
long-press `that` in the lead (`1..5` of a 15-character node), then `⤓ end`. In all 3 runs the first
page landed the END on 68 of the same wrapped node as the original report, and the sweep went on:

| run | page 1's cold node | result |
|---|---|---|
| 1 and 3 | `the END's caret was measured on the second ask — locating again` | 4 pages to the footer, `Moved(5, 12, crossedNode=true)` in 6.8-6.9 s and 8 gestures |
| 2 | `the platform will not measure the END's caret yet — asking again for up to 1000ms`, then `page warm: measured after 100ms` | the same 4 pages, 7.1 s |

No run logged `the moving handle cannot be located` or `still refused after 1000ms`. Pages 2 and 3
moved one band each (`scrolled 1701 of 1764`, `1792 of 1820`). The fourth fell short at the page's end
(`1463 of 1830 — the document's edge`), and the corner drag put the END on `0..12` of the footer's last
node. The screenshots showed the selection running through `Related articles` to the footer. The
post-scroll re-ask did not fire on the phone either.
