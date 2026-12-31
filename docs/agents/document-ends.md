# `start` and `end`: the document's edges, images, and crossing the anchor

**`start`'s last drag lands on the first node's offset 0, and Chrome announces that as `0..0`.**
The node does not hold the anchor, so Chrome announces it as `0..focus`, and the focus is 0. The pad
read that as an empty selection. The step ended `HandleLost`, and every press after it said "the pad
cannot see a selection" while Chrome still showed one. That was the wordmark on the phone.
`inMovingFrame` now reads a START-edge `0..0` in a node without the anchor as `0..length`. A caret
that a tap leaves on a node's first character looks the same. So `perform` believes that reading
only while the toolbar is up. Measured 2026-10-05, both profiles: `start` from a fresh selection after
`⇄ swap` ended `Moved(…, 0)` on row 001, and `char →` then went `0 -> 1`, `1 -> 2` and back, 1
gesture each. A tap onto row 005's first character, then `char →`, logged `a caret on a node's first
character and no toolbar` and touched nothing. The rig's `page ↓` ×3 and `end` (26 pages to row 400)
were unchanged.

**A caret just after an image can be announced from the IMAGE's side, as a `0..0` in a node with no
text.** On the handset (2026-10-12, Wikipedia's `Text_editor`) a START `← char` from caret 1 of a figure
caption (`Editors like `) moved exactly one character, and Chrome drew the handle on the caption's
first caret. But the press logged `-> 0..0` and `HandleLost`, and every press after it said "the pad
cannot see a selection". That happened 2 times in 2. The rewrite above skips a snapshot whose node has
no text, so it never applied. The rig reproduces it with a served copy of the thumbnail markup
(`<figure>` as a table, `<a><img></a>`, then a `<figcaption>` opening `Editors like `). A START moved
onto the caption's first caret, whether by hand or by `→ char` back out of the block above, was
announced `0..0` from the image's link: an `android.view.View` with `srcLen=-1` and the image's box.
So for the START edge, `inMovingFrame` now re-homes such a `0..0` onto the first caret of the next
text leaf in tree order (`rehomedOntoText`, via `HandleLocator.textLeafAfter`), and then applies the
rewrite above to it. A page drag still sees the landing as it arrived (`Snapshot.rehomedFrom`), so
its move off a text-less node is unchanged. The held grab's log line now names the landing's node
(class, length and box, never its text). Measured 2026-10-13 on the rig, Chrome 143 force-stopped
before each run:

| press | result |
|---|---|
| START dragged by hand onto the caption's caret 0, then `→ char`, `← char` ×2, `→ char` | `0 -> 1 -> 0`, 1 gesture each, then `0 -> 21` into the lead row above and back `21 -> 0`, each re-homed, 2 gestures |
| START dragged onto caret 1, then `← char`, `→ char`, `← char`, `← char` | `1 -> 0 -> 1 -> 0`, then out into the row above, nothing blind |
| `⇞ page` on the START from the paragraph below (the drag passes the image) | the corner drag's text-less landing re-homed, `Moved(10, 0)` on the lead row; `→ char` / `← char` `0 -> 1 -> 0` |
| control: the debug target's `TextView`, `char →`, `char ←`, `word →` from `bravo` | `11 -> 12 -> 11`, then `11 -> 19` |

On the rig the `1 -> 0` press itself was announced from the caption, so only the hand drag and the
`→ char` from the row above produced the image-side `0..0` there. The re-homing is for the START only,
because the START is the only edge that has been seen announced this way.

**On the phone the re-homing fires, but there the `0..0` is the caret BEFORE the image** (2026-10-14,
OnePlus 15, Chrome 154, `en.wikipedia.org/wiki/Text_editor`). Chrome announced selections the old way,
so the extended-selection trial was not active. Long-press `features`, then `⇞ page`. The drag landed on
the image (`0..0, srcLen=-1`) and moved on to the caption's first caret, `Moved(…, 0, crossedNode=true)`
in 1.9 s and 3 gestures, with the image not selected. `→ char` then went `0 -> 1` in 1 gesture. `← char`
grabbed at x 192.5 and held the pointer at x 161.5, left of the caption's left edge (196). It logged `a caret
announced from a node with no text (in View srcLen=-1 Rect(196, 337 - 1074, 1030)) — reading it as the
first caret of the text after it` and `Moved(1, 0)` in 1 gesture and 0.7 s, and the pad stayed sighted.
But the screenshot showed the whole image selected, with the START handle at the image's bottom-left,
about (160, 1070). So every press after it grabbed at the caption's row (y 1163), where no handle was:

| press, after the re-homed `← char` | result, 2 runs of 2 |
|---|---|
| `→ char` | held grab and 12 grow tries silent, `HandleLost` in 6.3-7.3 s, the selection intact |
| `← char` | held grab and 6 snap-throughs to x 0 silent, `Moved(0, 0)`, "didn't move" |

No press said `the pad cannot see a selection`, so the blindness this entry fixes is gone on the phone.
What remains is that an image-side `0..0` can be either caret, and the pad cannot yet tell which. That
is tracked on its own.

**The `← char` went past the caption's box, and that is what selected the image.** The step is sized by
the character it crosses, and on the phone the `E`'s rectangle starts at x 193 while the caption's box
starts at 196. So the pointer stopped 3 px left of the caption, and Chrome hit-tested the figure beside it,
which put the START before the image. The rig's rectangles start at the box, so the pad's step stayed on
the caption there. A hand drag (`input motionevent`) 6 px further left selected the image on the rig too,
announced exactly as the caret after it: `0..0` from the image's link, `srcLen=-1`, the image's box. Two
changes:

- **A step onto a node's outer caret aims a quarter character inside the node's box** (`insideTheNode`),
  on Blink and for a one-line box. It logs `aim: … would put caret 0 on or past the edge of the node's box`.
  Inside the box the nearest caret is still the outer one.
- **The toolbar says which caret it is** (`startBeforeAnImage`). Chrome puts its toolbar above a
  selection's start when it fits. With the START on the caption, it sits over the image's lower part. With
  the image selected, the rig put it wholly above the image (`273..369` against an image top of 385). The
  phone put it below the caption (`1212..1366` against a caption top of 1030), because the image's own top
  left no room. So a re-homed START is the caret before the image when the toolbar is wholly above the
  image, or below the text's first row with room for it above. `→ char` then carries the START from the
  image's bottom-left onto the text's first caret (`offTheImage`). Every other press ends `EdgeUnknown`
  ("can't see the start — nudge its handle once") with nothing touched.

The phone also showed that a START re-homed into the node that holds the ANCHOR was handed back as the
image's `0..0`, so the pad went blind. `inMovingFrame` now reads it as `0..anchor`.

Measured 2026-10-14 on the rig (Chrome 143, the served thumbnail page) and on the phone (OnePlus 15,
Chrome 154, `en.wikipedia.org/wiki/Text_editor`, the old announcement in effect). Long-press `like` in the
caption, then `⇄ swap` and `⇤ word` to `0..12`. On the phone Chrome was force-stopped and the service
rebound before each run:

| press | rig | phone, 2 runs of 2 |
|---|---|---|
| `→ char`, `← char`, `→ char`, `← char` | `0 -> 1 -> 0 -> 1 -> 0`, aimed at 96 instead of 92, 1 gesture each | the same, aimed at 172.25 instead of 161.5, 1 gesture each, 0.56-0.74 s; the screenshots show `Editors like` selected and the image not |
| START dragged by hand onto the caret before the image, then `← char` | `the toolbar … is wholly above the image`, `EdgeUnknown` in 42 ms, 0 gestures | `the toolbar … is below the text's first row`, `EdgeUnknown` in 11-15 ms, 0 gestures |
| then `→ char` | `carrying the START from the image's corner (92.0, 653.0)`, onto `0..12`, 1 gesture | from `(164.5, 1051.0)`, onto `0..12`, 1 gesture, 0.57 s; the image no longer selected |
| then `→ char`, `← char` | `0 -> 1 -> 0`, 1 gesture each | not run; the `← char` from caret 0 took the block step into `Notepad.[1][2][3]` |

The controls are unchanged: `⇞ page` from the paragraph below through the image to the lead row, then
`0 -> 1 -> 0` and `AtDocumentEdge`, and the debug target's `TextView` (`11 -> 12 -> 11`, `11 -> 19`). In
one phone run the `→ char` back out of `]` into the caption, which holds the anchor, crossed the anchor
and left the selection on `Mousepad, shown here, are often in…`. That block step is older than this
change, and it is tracked on its own.

**The phone confirms the toolbar fallback, and finds four defects the rig did not show** (2026-10-05,
OnePlus 15, Chrome 154.0.8037.92 with the extended-selection flag Disabled,
`en.m.wikipedia.org/wiki/Text_editor`). The mobile skin collapses every section after the lead, so
expand a few before measuring. Otherwise the page ends after two bands and every later press is
the document's real edge.

| press | result |
|---|---|
| `page ↓` ×3 from `interactive` | one band each, 1.58–1.59 s and 2 gestures; presses 2 and 3 logged `the toolbar Rect(56, 2136 - 1114, 2290) covers both columns; starting the scroll at (318.0, 2111.5)` |
| the fourth `page ↓`, and `end`'s fourth page | `scrolled 1382 of 1537 — the document's edge` (1540 for `end`), mid-article, then the corner drag |
| `⇄ swap`, `⤒ start` from `interactive` | the wordmark, `Moved(4, 0)` in 1.58 s and 2 gestures |
| `→ char` after that | `nothing announced — the pad cannot see a selection` |
| `⤒ start` from `Rich`, the first word of its line | the grab at x 24.5 announced nothing, `Moved(0, 0)` |

- **A collapsing top bar reads as the document's edge.** The fourth swipe hid Chrome's omnibox (the
 band's top went from 337 to 141), and the scroll came up about 158 px short, against the usual
 31–35 px. The same collapse, landing after the bounds were re-read, made an earlier first press's
 grab miss by the omnibox's 196 px.
- **The wordmark is an `android.widget.Image` with no text**, so its `0..0` comes from a node of length 0, and
 `inMovingFrame`'s rewrite (above) skips any snapshot with `sourceLength <= 0`. Row 001 on the served
 page was text, which is why the profile passed. Fixed on the rig, below. On the phone the move off the image then landed on the header's hidden `Search` button, so the pad was still blind. The walk now skips controls, which is fixed on the rig and confirmed on the phone (after the crossing table below).
- **A START handle at the left margin is not grabbed.** The touch-down falls in OxygenOS's own edge-gesture
 strip, which stock Android's exclusion does not reach. Not fixable from the pad; it now says so ([screen-edge-zones.md](./screen-edge-zones.md)).
- **An upward page swipe starts at y 361**, where heads-up notifications appear. Straight after one
 `start` press, a WhatsApp chat was in the foreground, with no real finger on the screen.

**So `start` and `end` hold their last drag, and step off an image onto the text beyond it.**
`toDocumentEdge` grabs, holds at the screen's corner, and reads where the edge landed. Where that is a
node with no text (`srcLen <= 0`, or class `android.widget.Image`, whose text Chrome sets to the file
name when nothing else names it), the pointer moves on to the outer caret of the next text node in
tree order, without lifting: the first caret for `start`, the last for `end`. From the corner that move
is a shrink, so it lands on the caret. The tree walk under it (`adjacentTextLeaf`) also skips images
now. Before the change, on the rig against a served page opening with `<a><img alt=…></a>`, the corner
drag was announced `0..1` from the link's text-less `android.view.View` (`srcLen=-1`), and the next
`→ char` ended `HandleLost`. A bare `<img>` was announced `0..0` from the `Image`, with `srcLen=8`.
Measured 2026-10-05 after the change, on the rig, Chrome force-stopped before each run:

| page, press | result |
|---|---|
| `<a><img></a>` first, `⤒ start` on the START edge, then `→ char` ×2, `← char` | `0..0` of row 001, then `0 -> 1 -> 2 -> 1`, 1 gesture each, 3 runs of 3 |
| the same page and a bare `<img>` first, `⤒ start` on the END edge | the move off the image fired 4 of 4, onto row 001's caret 0 (the END edge then went blind; fixed, see the entry below) |
| a bare `<img>` last, `⤓ end` | the corner flapped between the image and row 120, the move landed on `0..38`, then `38 -> 37 -> 36 -> 37`, 2 runs of 2 |
| text only, `⤒ start` and `⤓ end` | unchanged: `0..0` of row 001 and `0..38` of row 120, the char presses after them exact |

The START edge on the bare-`<img>` page never reached the image in four runs: the corner stopped on
row 001's caret 0. The `Image` reading was therefore exercised only through the END-edge and `end` runs.
A `start` now costs 3 gestures and ~2.0 s where the image is met, against 2 and ~1.6 s.

**`start` on the END edge carries the END past the anchor, and from then on the pad moves the START.**
That is the desktop's `Ctrl+Shift+Home` with the focus at the end: the anchor stays, and the selection
becomes the document's start up to it. Chrome's handle drag does the same. Before the fix, Chrome
announced the landing as `0..0` in row 001's frame. Read as an END, that is an empty selection, so the
press ended `HandleLost` and every `→ char` / `← char` after it logged nothing (4 runs of 4). Now a
corner drag on the anchor's side checks whether it crossed (`SelectionDriver.crossedTheAnchor`): in the
anchor's own node by the anchor/focus order turning over, anywhere else by the landing being outside
the anchor's node. When it did, `crossTheAnchor` flips the active edge without `⇄ swap`'s side effects,
and the status line adds `now moving the start`. `end` on the START edge is the mirror. Measured
2026-10-05 on the rig, Chrome 143, a fresh service process before each run:

| page, press | result |
|---|---|
| text only, `⤒ start` on the END from `alpha` (`8..13` of row 004), then `→ char` ×2, `← char` | `Moved(13, 0)`, now the START: `0 -> 1 -> 2 -> 1`, 1 gesture each, 3 runs of 3; the screenshot showed row 001's `r` up to row 004's `alpha` |
| `<a><img></a>` first, the same presses | the move off the image, then the same, 2 runs of 2 |
| `⇄ swap`, `⤓ end` on the START, then `← char` ×2, `→ char` | `Moved(8, 38)` on row 120, now the END: `38 -> 37 -> 36 -> 37`, 2 runs of 2 |
| controls: `⤒ start` on the START, `⤓ end` on the END | unchanged, no flip |
| the debug target's `TextView`, `⤒ start` on the END from `bravo` | the handle stops on 7, one short of the anchor, so no flip; `7 -> 8 -> 9 -> 8` |

**The phone confirms the crossing, but the move off the image still leaves the pad blind there, and a
`start` from the page's top reloads the page** (2026-10-10, OnePlus 15, Chrome 154 with the
extended-selection flag Disabled, `en.wikipedia.org/wiki/Text_editor`). With the page scrolled about
440 px, long-press `interactive` (`4..15`), then `⤒ start` on the END. The scroll fell short (`scrolled -441
of -1084.0 — the document's edge`), and the press logged `the edge crossed the anchor — now moving the
START`. The status line read `moved into another block; now moving the start`, and the screenshot showed
the selection from the wordmark up to the start of `interactive`. But the wordmark is where it started:
the walk beyond it found the header's `Search` button (an `android.widget.Button` whose 6-character text is
the search icon's label, never drawn) and said it `is wrapped and will not measure`, so nothing moved it
on. With `⇄ swap` first, the same corner drag landed on the wordmark, announced as `0..0, srcLen=-1`, which
is how the phone's wordmark reads. The move off the image fired, and it aimed at that `Search` button.
The selection then started on the search icon. In both runs `→ char` and `← char` logged `nothing
announced — the pad cannot see a selection`. So the walk has to skip nodes that are not page text.

With the page already at its top, the same `⤒ start` swiped downward from (954, 361.5), and that is
Chrome's pull-to-refresh: the page reloaded and the selection was gone. The pad read the reload as a
1130 px scroll and reported `Moved(4, 15)`. A hand `input swipe` from the same point showed the refresh
spinner.

**So a page step first asks the page whether it can scroll that way, and where it cannot, it does not
swipe.** `contentBand`'s scroller lists its scroll actions, and Chrome keeps them current: at the page's
top it lists `ACTION_SCROLL_DOWN` and `ACTION_SCROLL_FORWARD` only, mid-page all four, at the bottom
`ACTION_SCROLL_UP` and `ACTION_SCROLL_BACKWARD` only. `pageStep` reads the directional pair where the
node lists one, else forward/backward, and when the step's way is missing it goes straight to the
document-edge corner drag (`the page cannot scroll up — already at the document's edge, no swipe`). A
scroller that lists none keeps the old swipe. Measured 2026-10-12 on the rig (Chrome 143, force-stopped
before each run, a served page of an `<h1>` and 120 one-line rows, `alpha` on row 005 long-pressed with
the page at its top):

| press | old build | new build |
|---|---|---|
| `⤒ start` on the END | swiped down from (540, 285), `scrolled 0 of -385`, `Moved(13, 13)`; the page came back scrolled to row 012 with no selection | no swipe, `now moving the START`, onto the heading's offset 0 (`0..11`), 1 gesture, ~0.6 s, 2 runs of 2 |
| `⤒ start` on the START, `⇞ page` on the START | not measured | no swipe, onto the heading's offset 0, 1 gesture, ~0.6 s, 3 runs of 3; `→ char` / `← char` after it `0 -> 1 -> 0` |
| `⇟ page` at the page's bottom, START on row 108 | not measured | no swipe, crossed the anchor onto row 120's end, then `← char` `33 -> 32` |
| controls: `⇞ page` scrolled 700 px; `⤓ end` from the top | as before | both swiped as before; `end` ran 7 pages and found the edge by the short scroll |

On the old build the first run's swipe landed on Chrome's "Translate page?" bar, which hid the defect.
Serve such a page with `<html lang=en>`.

**The phone confirms it (2026-10-13, OnePlus 15, Chrome 154.0.8037.127 with the extended-selection flag
Disabled, `en.wikipedia.org/wiki/Text_editor` at its very top with the wordmark on screen).** There the
scroller listed `[16908346, 4096]`, i.e. `up=false down=true`. Every press below logged `the page cannot
scroll up — already at the document's edge, no swipe`. No refresh spinner appeared, the page did not
reload, and the selection survived. Long-press `interactive` (`4..15`):

| press | result |
|---|---|
| `⇄ swap`, `⤒ start` | the corner drag landed on the wordmark (`0..0, srcLen=-1`) and moved on to the heading, `Moved(4, 0)` in 0.82 s and 2 gestures; `→ char` `0 -> 1`, 1 gesture |
| `⇄ swap`, `⇞ page` | the same, 0.85 s and 2 gestures; `→ char` `0 -> 1` |
| `⤒ start` on the END | `the edge crossed the anchor — now moving the START`, `Moved(15, 0)` in 0.87 s; `→ char` `0 -> 1`, `← char` `1 -> 0`, 1 gesture each |
| `⇞ page` on the END | the same crossing, `Moved(15, 0)` in 0.86 s |
| control: page scrolled ~550 px by hand, `⇞ page` from `simple` | `up=true down=true` (`[16908344, 16908346, 4096, 8192]`), swiped from (954, 361.5), `scrolled 32 of 61`, one band; `→ char` after it `10 -> 11` |

**So the walk skips controls: a button's text is its label, not page text.** `adjacentTextLeaf` now
passes over any node of a class in `HandleLocator.NOT_PAGE_TEXT_CLASSES`, along with its children: the
image, and Button, ImageButton, ToggleButton, CheckBox, RadioButton, Switch, EditText, Spinner, SeekBar and
ProgressBar. The landing test `holdsNoText` reads the same set, so a corner drag that lands on such a
control moves on too. The rig's served page reproduces the phone's header: `<a><img src=/wordmark.svg></a>`,
then `<button>` holding an icon `<svg>` and a clipped `<span>Search</span>`, then `<h1>Text editor</h1>`,
then 120 one-line rows. Chrome reports that button as `android.widget.Button` with the text `Search`, as on
the phone. An `aria-label` alone comes through as a content description, with no text, so it never
reproduced the defect. Measured 2026-10-12 on the rig (Chrome 143, force-stopped before each run, page
scrolled ~400 px, long-press `alpha` on row 005):

| press | old build | new build |
|---|---|---|
| `⇄ swap`, `⤒ start`, then `→ char`, `← char` | `adjacent: the next node (6 chars …) is wrapped and will not measure`, `HandleLost`; the next press `the pad cannot see a selection` | onto `0..11` of `Text editor`, 3 gestures, ~1.9 s; `0 -> 1 -> 0` (or `-> 2 -> 1`), 1 gesture each, 3 runs of 3 |
| `⤒ start` on the END (the anchor crossed), then `→ char`, `← char` | not measured | `now moving the START`, onto `0..11`; `0 -> 1 -> 0`, 1 gesture each, 2 runs of 2 |
| control: `→ char`, `← char` across rows 004/005 from `delta` | as before | `33 -> 1 -> 33`, the block step, 2 gestures each |

**The phone confirms it (2026-10-12, OnePlus 15, Chrome 154.0.8037.127, `en.wikipedia.org/wiki/Text_editor`,
the page scrolled about 300 px with the omnibox showing).** Long-press `interactive` (`4..15`), then `⤒ start`.
Every run logged `the drag left the edge in a node with no text (0..0, srcLen=-1)` and `adjacent: the next
node (11 chars at Rect(56, 596 - 1218, 732))`, i.e. the `Text editor` heading, not the `Search` button. The
press ended `Moved(…, 0, crossedNode=true)` in 1.9-2.0 s and 3 gestures, and the screenshot showed the
selection starting on the heading's `T`. `→ char` then went `0 -> 1` in 1 gesture and 0.57 s, and `← char`
`1 -> 0` in 1 gesture and 0.70 s, with no `cannot see a selection`.

| press | runs | result |
|---|---|---|
| `⇄ swap`, `⤒ start` on the START, `→ char`, `← char` | 3 of 3 | onto `0..11` of the heading; `0 -> 1 -> 0` |
| `⤒ start` on the END (the anchor crossed), `→ char`, `← char` | 3 of 3 | `now moving the START`, `Moved(15, 0)`; `0 -> 1 -> 0` |

The START handle on the heading's first caret is drawn at the left margin, and every grab there (x 24.5 and
76.5, y 781) logged `is in a side gesture zone` and was answered. So at that height OxygenOS's edge strip
did not swallow the grab, unlike the margin grabs lower down recorded under [*A handle at the screen's side
margin*](./screen-edge-zones.md). Chrome's extended-selection flag was at Default for this whole pass: the change to Disabled was lost
to a force-stop straight after it. With the flag at Default this Chrome announced the selection the old way
(`seeded from a fresh selection`), so the server trial that blinded the pad ([*The handset IS that 36.0
device*](./hidden-selection.md)) was not active on the phone that day.

**With the omnibox hidden, the same `⤒ start` opened the Quick Settings shade.** The band's top was the
status bar's bottom (141), and the downward swipe started at y 165.5. OxygenOS pulled its shade down over
the screen, the page scrolled 0, and the grab then refused (`another app's window Rect(0, 0 - 1272, 2772)`),
`Obstructed` with the selection intact.

**So the top guard on a swipe's start is now measured from the status bar, not from the screen's top.**
Before this, an upward page's swipe started no higher than 42 dp from the screen's top: 147 px on the phone,
which is 6 px below a 141 px status bar. Now it starts no higher than 42 dp below the deepest of the status bar
(`statusBars`, visible or not), the top `systemGestures` zone and the `mandatorySystemGestures` zone
(`GestureDispatcher.systemTopInset`). The rig cannot show the shade itself. On stock Android only a swipe that
starts INSIDE the status bar opened it: probes from y 60 and 140 did, and ones from 170, 178 and 190 did not.
The rig's Chrome also never hides its omnibox. So the rig reproduces the band's shape with a served page that
calls `requestFullscreen()` on a tap. That hides the status bar, the band's top reads 159, and the
mandatory gesture zone is `[0,0][720,183]`. Click the `Viewing full screen` hint's `Got it` once, or it is
the foreign window the swipe moves around. Measured 2026-10-13 on the rig, Chrome 143 force-stopped before
each run, 200 one-line rows, three hand scrolls, long-press `alpha`, `⇞ page`, `← char`, `→ char`:

| build | swipe from | result |
|---|---|---|
| old | (540, 173), inside the 183 px gesture zone | scrolled -314 of -331; stock let it through |
| new, 3 runs | (540, 267), 183 + 84 | scrolled about -356 of -377, then `← char` and `→ char` one character each |
| new, omnibox shown (band top 271), 2 runs, then `⇟ page` ×2 | (540, 285), unchanged | as before; `⤓ end` ran to row 200's end |

**The phone confirms it (2026-10-14, OnePlus 15, Chrome 154, `en.wikipedia.org/wiki/Text_editor`).** Chrome
announced selections the old way (`seeded from a fresh selection`), so the extended-selection trial was not
active. The phone's top `mandatorySystemGestures` zone is `[0,0][1272,183]`, deeper than its 141 px status bar,
so the guard is 183 + 42 dp (147) = 330. Hand scrolls did not hide the omnibox on a tab that had been open a
while, even after a pull-to-refresh. After `am force-stop com.android.chrome` and reopening the page, the
first hand scroll (`input swipe 600 1500 600 1060 600`) hid it, and the band's top read 141. Then long-press
`interactive` (`4..15`), `⇄ swap`, and the press. The service was rebound before each run, because the active
edge outlived a fresh selection then (no longer, since 2026-10-30), so a `⇄ swap` straight after the previous
run's swap moved the END instead.

| press | result |
|---|---|
| `⤒ start` on the START, 3 runs | `scroll swipe from (954.0, 330.0)`, the shade stayed up and Chrome kept the focus, `scrolled -451..-455 of -1094..-1098` with the band going `141 -> 337` and `up=false`, so the document's edge; the corner drag moved off the wordmark onto the heading, `Moved(4, 0)` in 1.9 s and 3 gestures |
| `⤒ start` on the END (the previous run's swap carried over), 1 run | the same swipe from (318.0, 330.0), `scrolled -448 of -1091`, crossed the anchor, now the START, `Moved(15, 0)` |
| `⇞ page` on the START, 3 runs | `scroll swipe from (954.0, 330.0)`, the shade stayed up, `scrolled -448..-455`, the edge by `up=false`, `Moved(4, 0)` in 1.9 s and 3 gestures |

No press ended `Obstructed`. Every scroll fell about 640 px short because the page reached its top, and the
omnibox came back during it. The scroller had stopped listing `up`, so these were real edges, not the
2026-10-12 short scroll from y 165.5.

**An ordinary page step can land on the image too, so every page drag is held, not only the corner's.**
When the page reaches its top inside a step whose scroll is not short, there is no corner drag, and the
step's released drag to the band's top landed on the wordmark. It ended `HandleLost`, and the pad could
not see the selection after it: a released drag cannot be taken back off an image, because nothing
locates a handle there. `holdOntoText` now does every page step's drag, to the band's far end or to the
corner, and moves off a text-less landing the same way. Measured 2026-10-12 on the rig (Chrome 143,
force-stopped before each run, the header page above scrolled ~150 px, long-press `alpha` on row 008):

| press | old build | new build |
|---|---|---|
| `⇄ swap`, `⤒ start` (`scrolled -112 of -131`, not short), then `→ char` | `drag to (152.0, 343.0) -> HandleLost`, then `the pad cannot see a selection` | the move off the image (`0..0, srcLen=-1`) onto `Text editor`, then the corner page; `0 -> 1 -> 0`, 1 gesture each, 2 runs of 2 |
| `⇞ page` on the END (the same scroll) | not measured | off the image (`0..1`), crossed the anchor onto `0..11`, now the START; `0 -> 1 -> 0` |
| controls: `⇟ page` ×3, `⇞ page`, `⤓ end` mid-document | as before | one band each, the column kept (`14 -> 14` a row-shape on); `end` 7 pages to row 120's 33, then `33 -> 32 -> 31 -> 32` |
| control: the debug target's `TextView`, `⇟ page`, `← char`, `→ char` | as before | `11 -> 30`, then `30 -> 29 -> 30` |

**The phone confirms it (2026-10-14, OnePlus 15, Chrome 154.0.8037.127, Wikipedia's desktop skin).**
Chrome announced selections the old way (`seeded from a fresh selection`), so the extended-selection
trial was not active. The case is narrow to set up. The step's scroll must reach the page's top, and
it must fall short by no more than a line (`judgeAndDrag`). Otherwise the scroller stops listing `up`,
and the short scroll sends the step to the corner drag. So the handle, measured with the page at its
top, has to sit within a line above the band's near end (y 2033 here). `Text_editor` has its image
there and nothing selectable. On it, `⤒ start` from `interactive` with the page scrolled ~330 px
logged `scrolled -325 of -968.0 — the document's edge` and took the corner drag, which was already
confirmed. `Plain_text` does have text there. Scroll it ~375 px by hand and long-press `encoding` in the
lead (`41..49` of a wrapped 77-character node). The step then logged `scrolled -374 of -461.0`, and the
ordinary drag to (255.5, 484) logged `the drag left the edge in a node with no text (0..0, srcLen=-1)`.
It moved on to the `Plain text` heading's first caret, `Moved(41, 0, crossedNode=true)`:

| press | result |
|---|---|
| `⤒ start` on the START, 2 runs | the ordinary drag moved off the wordmark onto `0..10`, then the corner page (`cannot scroll up`) also moved off it; 2.8 s, 5 gestures; `→ char` `0 -> 1`, `← char` `1 -> 0`, 1 gesture each |
| `⇞ page` on the START, 2 runs | the ordinary drag only, off the wordmark onto `0..10`, 1.9-2.0 s, 3 gestures; `0 -> 1 -> 0`, 1 gesture each |
| control: `⇟ page` ×3 on `Text_editor` from `often` | one band each (`scrolled 1466 of 1494`, `1480 of 1508`, `1613 of 1648`), each drag straight down at its grab's column; `→ char` / `← char` `6 -> 7 -> 6` |

On `Plain_text` the third `⇟ page` landed the END on a collapsed section heading's first caret. That
was announced `0..0` and ended `HandleLost`, and the pad was blind after it. That is tracked on its own.

**A page step mid-document can cross the anchor too, and there the landing's node says nothing by
itself**, because it can be on either side of the anchor, and Chrome announces it as `0..focus` either
way. That `end` run's FIRST page step already carried the START past the anchor, and the edge kept its
name until the corner. A single `⇟ page` did worse. Measured 2026-10-05 on the rig (Chrome 143, a served
page of 120 one-line rows), `⇄ swap` on `alpha` (`8..13` of row 004), then `⇟ page`: the START landed on
row 015 and was still called the START. The next `→ char` grabbed on the START's side of the caret,
touched nothing, and escalated into a word snap: `8 -> 13` in 3 gestures. The `⇥ word` after it said "no
known word boundary yet", and `⇤ word` aimed its grab on the wrong side too.

So every page step toward the anchor checks, and mid-document `crossedTheAnchor` re-reads the anchor's
node (`refresh()`) and compares the two nodes' screen bounds. The landing is past the anchor when its node
lies wholly beyond the anchor's in the direction of travel: by row, or by column on a shared row. Where
the anchor's node cannot be re-read, the edge keeps its name. That happens when the anchor has scrolled
off screen: Chrome's `refresh()` then fails. On these pages that is never a crossing, because a page drag
only reaches an anchor that is within the band. Measured after the change, Chrome force-stopped before
each run:

| page, press | result |
|---|---|
| `⇄ swap`, `⇟ page` from `alpha` on row 004 | `landed in Rect(32, 1033 - 580, 1071), the anchor's node is at Rect(32, 333 - 580, 371) — past the anchor`, now the END: `→ char` `8 -> 9`, `← char` `9 -> 8` (1 gesture), `⇥ word` `8 -> 13` |
| scrolled 600 px, `⇞ page` on the END from `alpha`, 3 runs | past, now the START: `← char` `13 -> 12`, `→ char` `12 -> 13` (1 gesture), `⇤ word` `13 -> 8` |
| `⇟ page` ×2 on the END, then `⇞ page` with the anchor off screen, 2 runs | `the anchor's node cannot be re-read — the edge keeps its name`, then `← char` `13 -> 12`, `→ char` `12 -> 13` as the END |
| the next `⇞ page` from there, 2 runs | past (row 001 against row 004's 463), now the START; `⇞ page` to the document's start, `→ char` `0 -> 1`, `← char` `1 -> 0` |
| `⇄ swap`, `⤓ end`, 2 runs | flipped to the END on the FIRST page, then 6 more grabbed on the END's side (x 172, not 136); `← char` ×2, `→ char` `38 -> 37 -> 36 -> 37` |

The `→ char` from a word's start costs 3 gestures, as it does anywhere on Chrome (the held snap-through
in [held-pointer.md](./held-pointer.md)). In the scrolled run, a `⇥ word` with the START at y 299 ended `HandleCovered` with nothing touched,
three runs of three: Chrome's toolbar sat over that handle near the band's top. That is the toolbar refusal
([*A grab under the floating toolbar*](./toolbar-and-overlap.md)) firing on the rig for the first time.

**The phone confirms all three cases (2026-10-12, OnePlus 15, Chrome 154 with the extended-selection
flag Disabled, `en.wikipedia.org/wiki/Text_editor`).**

| case | result |
|---|---|
| `⇄ swap` on `interactive` (`4..15`), `⇟ page`, 3 runs | `landed in Rect(56, 1754 - 1151, 2010), the anchor's node is at Rect(378, 375 - 721, 445) — past the anchor`, now the END, `Moved(4, 87)` in 1.7 s and 2 gestures; `→ char` `87 -> 88`, `← char` `88 -> 87`, 1 gesture each |
| `⇞ page` on the END from `features` (`27..39`), the page scrolled, 2 runs | the scroll was under the slop, so no swipe; `past the anchor`, now the START, onto offset 0 of the caption above (`Editors like `), `Moved(39, 0)` in 0.55 s and 1 gesture; `→ char` `0 -> 1` and `3 -> 2` were exact, one `→ char` went `1 -> 3` |
| `⇟ page` ×2 on the END from `software`, then `⇞ page` | `the anchor's node cannot be re-read — the edge keeps its name`, `Moved(89, 18)`; `→ char` `18 -> 19`, `← char` `19 -> 18` as the END |

The pass also found three defects, none of them in the crossing:

- **An END in a one-character node refuses.** A long-press on `environment` took the trailing `.` into the
  selection, and that `.` is a node of its own. The END then sat in a node whose honest per-character rectangle
  is the node's whole box. The toolbar bound assumes the START is in that node too, so every press ended
  `ColumnUnknown`.
- **A START `← char` onto the caption's caret 0 was announced `0..0`.** That ended `HandleLost`, and the pad
  stayed blind afterwards, 2 runs of 2.
- **A `⇞ page` with the omnibox already hidden scrolled 56 px of a planned 230.** It read that as the
  document's edge and made the corner drag to (24, 24). Above the web contents, Chrome does auto-scroll a held
  handle, so the START ran to the article's title.

**Mid-document the crossing is read while the pointer is still down, so a START carried onto a row's
first caret becomes an END that is moved back onto the row before it.** The crossing used to be read only
after the lift. A START carried down past the anchor onto a row's first caret was then still the START when
the held drag looked at its landing, so the block's-first-caret move ([*A page drag that ends in the margin
above a block*](./page-into-blocks.md)) never ran. The lift left the END on that row's `0..0`, the press ended `HandleLost`,
and every press after it said the pad saw no selection while Chrome drew both handles. Seen 2026-12-03 on
API 26 (Chromium 138) and API 37 (Chrome 145), 1 run each. Now `dragAcross` reads the crossing as soon as
the drag settles (`crossWhileHeld`), flips the edge, re-reads the landing in the END's frame, and the
held move runs. At the document's edge the crossing is still read after the lift, as before. The "this step
started on that caret" test that sends a page INTO the block is skipped after such a crossing, because the
snapshot the step started from now reads as an END on its row's last caret, and on a page of one-line rows
every row has the same length and columns. Measured 2026-12-06 on the rig, Chrome 145 force-stopped before
each run, a served page of 60 one-line rows (`Row 0NN has alpha bravo here`, 16 px margin, 20 px text),
scrolled about 700 px, long-press `bravo` on row 018 (`18..23`):

| presses | before | after |
|---|---|---|
| `⇞ page` ×2, `⇟ page` ×2, `← char`, `→ char`, 3 runs | the second `⇟ page` `HandleLost`, then blind | `now moving the END`, then `moving back onto the last caret of the text before it`, `Moved(0, 28)` in 3 gestures and 2.1-2.6 s; `28 -> 27 -> 28`, 1 gesture each; the screenshot showed `bravo` on row 018 through row 022's end, both handles drawn |
| without the started-there guard | not run | the same crossing went INTO the row below, `28 -> 3`, 4 gestures |
| control: `⇄ swap`, `⇟ page` (a crossing onto a mid-row caret), `→ char`, `← char`, 3 runs | as before | `18 -> 18` a band down, now the END; `18 -> 19 -> 18` twice, and once `18 -> 23 -> 22` (the word-start snap-through in [held-pointer.md](./held-pointer.md)) |
| control: `⇟ page` ×2 on the END, `← char`, `→ char`, `⤓ end`, `← char` | as before | `23 -> 23` each page; `23 -> 22 -> 23`; row 060's end, then `28 -> 27` |
| control: the debug target's `TextView` from `bravo` | as before | `11 -> 12 -> 11`, `11 -> 19`, `⇟ page` `19 -> 30`, `30 -> 29` |

The same page at 560 dpi (the `handset` profile, Chrome 155, 2026-12-30), long-press `bravo` on row 014: 3 runs of 3
the first `⇞ page` crossed (now the START), the second reached row 001's `0`, and the second `⇟ page` logged `now
moving the END` and `moving back onto the last caret of the text before it`: `0 -> 28` on row 024, 3 gestures, 2.3-2.5 s.
Then `28 -> 27 -> 28`, 1 gesture each, with both handles drawn.

**A scroll that falls short means the document's edge, and the last drag then goes to the SCREEN's
corner.** The band's corner is not enough, because a document's last rows scroll no higher than the
viewport's bottom, which the docked pad covers: `end` stopped on row 394 of 400 until the target
moved. The down is on the handle, so the moves belong to the page wherever they go.

**The corner's column goes further out than 24 px where the node's outer caret needs it** (2026-12-31, the end of
[line-steps.md](./line-steps.md)).

**The corner's column is never further inward than the grab, because Chrome keeps the finger's
offset from its handle.** A START on a row's first caret is drawn left of it, so it is grabbed at
x 14 against a caret at 32 on the rig's 16 px margin. The old corner, (24, 24), moved the finger
10 px inward, and Chrome hit-tested at x 42, inside row 001's `R`. With the page at its top,
`⇞ page` ended `Moved(0, 1)` on row 001, and a `← char` was needed to reach 0. So the start corner's
x is now the lesser of 24 and the grab's x (`dragAcross`), and the end corner's the greater of its
own x and the grab's. A second defect was found in the same sitting. `⤒ start` on the END, with the
page at its top, crossed the anchor onto row 001's caret 0, which Chrome announced as `0..0`.
`holdOntoText` took that for the END on a block's first caret. It found no text before row 001,
went into the block, and ended on offset 27 of row 002. A backward corner drag never takes that branch
now, so the crossing is re-read as the START. Measured 2026-10-14 on the rig, Chrome 143
force-stopped before each run, a served page of 120 one-line rows at its top, long-press `has` on
row 003:

| press | old build | new build |
|---|---|---|
| `⇄ swap`, `⇤ word` ×2 to `0..11`, then `⇞ page` | `drag to (24.0, 24.0)`, `Moved(0, 1)` on row 001 | `drag to (14.0, 24.0)`, `Moved(0, 0)` on row 001; `→ char`, `← char` `0 -> 1 -> 0`; 3 runs of 3 |
| the same, then `⤒ start` | not measured | `Moved(0, 0)` on row 001, then `0 -> 1 -> 0` |
| `⤒ start` on the END (`8..11`) | into the block, `Moved(11, 27)` on row 002 | crossed the anchor, `Moved(11, 0)` on row 001, then `0 -> 1 -> 0` as the START; 2 runs of 2 |
| `⇞ page` on the END | not measured | the same, `Moved(11, 0)` |
| control: a mid-line START (`4..11`), `⇞ page` | as before | `drag to (24.0, 24.0)`, `Moved(4, 0)` |
| control: `⤓ end` from `has` | as before | 10 pages to row 120's end (`28`) |
| control: the debug target's `TextView` from `bravo` | as before | `11 -> 12 -> 11`, `11 -> 19`; `⇄ swap`, `⤒ start` `6 -> 0`, then `0 -> 1` |

**The phone lands both cases on row 001's offset 0. Its grab is not left of 24, so the column rule
does not change the phone's corner (2026-10-14, OnePlus 15, Chrome 154.0.8037.127).** Chrome announced
selections the old way (`seeded from a fresh selection`), so the extended-selection trial was not
active. The page was the rig's, served over `adb reverse`, with Chrome force-stopped and the service
rebound before each run, and the page at its top. Long-press `has` on row 003 (`8..11`). On the phone
the 16 px margin is 56 px, so the START on a row's first caret is grabbed at x 24.5. The corner is the
lesser of that and 24, which is 24, as before the fix. The grab is inside the 105 px side zone, and the
corner drag does not rise first. Every one was answered (`a touch-down there was answered`):

| press, 3 runs of 3 each | result |
|---|---|
| `⇄ swap`, `⇤ word` ×2 to `0..11`, then `⇞ page` | `cannot scroll up`, no swipe, `drag to (24.0, 24.0)`, `Moved(0, 0, crossedNode=true)` on row 001, 1 gesture, 0.58-0.61 s; `→ char`, `← char` `0 -> 1 -> 0`, 1 gesture each |
| the same with `⤒ start` | the same, 0.59-0.60 s |
| `⤒ start` on the END (`8..11`) | no swipe, `the edge crossed the anchor — now moving the START`, `Moved(11, 0)` on row 001, 0.60-0.62 s; then `0 -> 1 -> 0` |
| `⇞ page` on the END | the same, 0.59-0.60 s |

No run logged `into the block`. The screenshots showed row 001 through `Row 003 ` selected, with the START
handle at row 001's left margin.
