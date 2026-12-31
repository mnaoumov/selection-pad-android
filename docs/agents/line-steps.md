# Line steps

## Line steps

**`↑ line` and `↓ line` move the edge to the same column on the previous or next visual row (2026-12-03).**
`HandleLocator.nextRow` finds that row from character rectangles, in the edge's own node and then in the text
leaves beyond it. `SelectionDriver.lineStep` then does one held drag through the page step's landing code
(`holdOntoText`). A run of line steps remembers its column (`lineGoal`), so a step through a short row returns
to it. Any other press, or another selection, starts a new column. On the document's first or last row the edge
goes to that row's end, like the desktop, and the next press ends `AtDocumentEdge`. Where the page can still
scroll, the press ends `BeyondOffScreen`. A step that ends under the pad scrolls the page
(`bringIntoReach(keepInView)`). The docked grid is six buttons wide now, with `⇄ swap` on the second row.

- **A grow goes to the new row's far end and slides back**, because a grow snaps by word and a shrink does not.
  One straight drag to column 318 landed on 352, 328, 306, 316 and 330 (Chrome 145).
- **A `TextView` does not change line where the finger does, so the held pointer is pushed on until the edge is
  on the row** (`pushOntoRow`). `Editor.HandleView` absorbs a downward move first, and
  `getCurrentLineAdjustedForSlop` wants half a line more. On the rig's 42 px lines a down step took 42 px and
  three pushes of 10.5 px every time. An up step took none.
- **A `TextView` snaps a shrink that changes line too**, so there both directions go by the far end. Its rows
  end at the view, because its selection cannot leave it.
- **A `TextView` announces its range low end first whichever handle moves**, so `crossedTheAnchor` took every
  START move down for a crossing and flipped the pad to the END. It is now Blink-only.

Measured 2026-12-03 on the rig, Chrome 145 (force-stopped first) and the debug target:

| presses | result |
|---|---|
| Chrome, END at column 318: `↓` ×9 over one-line rows, a short `Hi.` and a six-line paragraph, then `↑` ×4 | `17, 3 (Hi.), 17, 17, 60, 100, 144, 179, 224`, then `179, 144, 100, 60`; every landing within 6 px of the column wherever the row reaches it, `↓` 2 gestures and ~1.0 s, `↑` 1 gesture and ~0.7 s |
| Chrome, rows of several nodes with a link, a bold word and a `<sup>`, then a heading: `↓` ×3, `↑` ×3 | back on the same 7; the first `↓` ended on `[4]`'s end, because the wrapped node after it was not measured yet and the row was taken to end there |
| Chrome, START: `↑`, `↑` (no row above on screen), `↓` ×2 | `8 -> 8` a row up, `BeyondOffScreen` with 0 gestures, then `8`, then across the anchor onto `Hi.` as the END |
| Chrome, after `⤓ end`: `↓` | `AtDocumentEdge`, 0 gestures; `↑` then ended `InGestureBar`, the last row's old limit |
| `TextView`, END: `↓` ×4, `↑` ×4 from 9 | `49, 87, 125, 167`, then `127, 87, 49, 9`; the 127 is a word's end two characters past the column. `↓` 5 gestures and ~1.9 s, `↑` 2 and ~1.1 s |
| `TextView`, START: `↑` ×4, `↓` ×5 from 164 | `123, 85, 45, 6`, back through `45, 85, 123, 164`, then 169, the app's one-character floor |
| controls: `char`, `word`, `⇟ page`, `⤓ end` on both | as before |

**A held `↓ line` goes on past the pad (2026-12-30).** Rig, Chrome 145, a served page of wrapped paragraphs, the pad
docked at the bottom: about 1 s a row, and the run kept its column. On the row at the pad the step logged `the step left
the handle at (374, 1153), out of reach (below y 1152) — scrolling 441.5`, and the run went on from there. The next
scroll came eight rows later. A step that scrolls takes about 2.4 s. A tap on the pad stopped the run at its next step.

**The phone confirms them (2026-12-30, OnePlus 15, Android 37, Chrome 159.0.8154.112, 560 dpi, a debug build of `339e277`),
with four defects left.** `en.wikipedia.org/wiki/Text_editor`, Chrome force-stopped before the sitting, and the debug target:

| presses | result |
|---|---|
| lead, END at x 703: `↓` ×4, `↑` ×4, page cold | 703, 693, **266**, 703, then 696, 693, 703, 703, back on the same character; `↓` 0.6 to 0.9 s, `↑` 0.6 s |
| the same `↓` ×4, page warm | every row kept the column |
| lead, START at x 444: `↓` ×3, `↑` ×3 | 451, 434, 427, then 434, 441, 444, back on the same character |
| END at x 938, through the row with `[1][2][3]`: `↓` ×2, `↑` ×2 | on `[3]` at about 945, 934, and back to 938; a caret after the citation costs 1 s more, because its first ask is refused |
| held `↓` from plain text, pad docked at the bottom | 24 rows in 25 s, column 462 kept; two scrolls, 2.1 s each, at y 2180; a tap stopped it |
| `↓` from the last row above an image | `BeyondOffScreen`, 0 gestures |
| after `⤓ end`: `↓` ×2, `↑`, `↓` | `AtDocumentEdge` twice, 0 gestures; then a row up and back, with the row under the pad |
| START to the first row: `↑` ×8 | the title's first caret (0), then `AtDocumentEdge`, 0 gestures |
| `TextView`, END from 15: `↓` ×4, `↑` ×3 | `56, 94, 135, 181`, then `135, 94, 56`; `↓` takes five pushes and 2.2 s, against three on the rig |
| six-button row | no caption cut off |

- **A cold row was taken to end at its first measured node (fixed, see below).** The 266 above is the end of a link whose
  wrapped neighbour was not measured yet. The second time over, the row ended at 1197.
- **A leaf of `.` and a collapsed space was refused for good (fixed, see below).** It is 2 characters in a 14 x 70 px box.
- **On a `TextView`'s first row `↑ line` ended on 1, not 0 (fixed, see the end of this file).** The START's grab is 31.5 px left of its caret at 560 dpi, and the
  finger stops at `EDGE_INSET`, 24 px, which hit-tests inside the first character.
- **OxygenOS lets a `TextView`'s START cross its END** (`50..56` became `56..88`), and the pad went on calling the dragged edge
  the START. The rig's `TextView` stops one character short instead.

**Three rows the pad could not measure are fixed in `HandleLocator` (2026-12-30).** Rig, Chrome 145, a served page, Chrome
force-stopped before each run, the END unless the row says otherwise:

| row | before | after |
|---|---|---|
| `into a <a>card reader</a>. <a>Magnetic …`, where the line wraps after the `.`: `↓` ×2, `↑` ×2 from `into` | `NeighbourUnmeasured`, every press | `80 -> 3 -> 15 -> 3 -> 80`, back on the same character, 3 runs of 4. In the fourth, on a starved guest, both `↑` ended one character off |
| the same row, `⇥ word` onto the `.`, then any press | `RowUnknown`, for good | `→ char`, `← char` `1 -> 1` (next row) `-> 1 -> 11` (the link's end), `↓` and `↑` out of it and back |
| the same row, the START: `↑` from the row below | not measured | onto `1..2` of the `.` leaf, then `← char`, `→ char`, `↓`, `↑` `1 -> 0 -> 1 -> 17 -> 1` |
| a row that opens on a link, with a wrapped leaf after it, cold: `↓` from column 538 | `0..7` of the link, x 176, 2 runs of 2 | the row answers after 100 ms and keeps the column, x 544, 2 runs of 2 |
| only the wrap space left in the edge's node: `↓` from `new` | `NeighbourUnmeasured` after 1 s | `75 -> 27 -> 75` (`↓`, `↑`), 2 runs of 2 |

- **A box with room for one glyph is that glyph's rectangle** (`SelectionObserver.isOneGlyph`). For `. ` at a wrap Chrome
  answers the node's own box for both characters, warm or cold, so the rectangles cannot say which it is. The shape can:
  two characters in 12 x 44 px are too narrow for a line of two and too wide for two lines of one. This holds in
  `characterRect` too, so every other step can leave such a leaf, and a one-character node no longer costs the 1 s wait.
- **A row that an unmeasured leaf may go on in is not finished** (`RowSearch.Unmeasured.soFar`). `lineStep` waits for that leaf
  as it does for an unmeasured row, up to 1 s, and then takes the row as far as it answered.
- **`rowRects` asks for one character more on each side of its range.** A range that is only a wrap space never answers, and
  the character beside it says whether the node is cold or the range is just empty.
- A held `↓` run crosses the `.` row and goes on past a scroll. It kept its column over six rows.
- Controls at 320 dpi: one-line rows, `→ char`, `← char`, `⇥ word`, `↑`, `↓`, `⇟ page` gave `33 -> 1 -> 33 -> 4`, then a row up, a
  row down and a page on column 4. The wrapped `TextView` gave `9 -> 49 -> 87 -> 49`, as before.
- **560 dpi, the `handset` profile, Chrome 155:** the `.` row, cold, 1 run; the cold row, 2 runs of 3 (`↓` and `↑` back to the same
  character); the lone wrap space, 1 run; `⇥ word` ×4, `→ char`, `← char` ×2 through the `.`, 1 run, all as at 320 dpi. The third
  cold-row run measured the row right, and then another app's window covered the screen for a moment, so the pad did not
  touch. The `TextView` gave `51 -> 89 -> 130 -> 89 -> 51`.
- **The timings of that evening say nothing.** The guest was starved of processor time (*A `netsimd` that spins* in
  [emulator-profiles.md](./emulator-profiles.md)), and most presses took 3 to 8 s. The one run in a quiet minute took 0.9 to 1.0 s for `↓` and
  0.65 s for `↑`, as in the first table. The phone has not run this build.

**A drag to the document's edge goes as far out as the node's own outer caret needs (2026-12-31, `SelectionDriver.documentEdgeX`).**
The finger keeps its offset from the caret, `HandleLocator.handleInset`, which is 18 px at 320 dpi and 31.5 px at 560 dpi. A fixed
stop at `EDGE_INSET` (24 px) therefore missed a caret that is nearer the screen's side than about 56 px at 560 dpi. Now the finger goes to whichever is
furthest out: the inset, the grab, or the x that puts the edge on caret 0 (or on the last one). An unmeasured caret leaves the inset.
The first or last row's line step and the corner drag of `⤒ start` and `⤓ end` both use it. Measured on the `handset` profile (560 dpi):

| press | before | after |
|---|---|---|
| `TextView`, text at x 32, START at 10: `↑ line` | finger to 24, `10 -> 1`; again from there, `1 -> 1` | finger to 0.5, `10 -> 0`, 3 runs of 3; again, `AtDocumentEdge` |
| the same START: `⤒ start` | finger to 24, `10 -> 1` | finger to 0.5, `10 -> 0`, 2 runs of 2 |
| after it, from the edge: `→ char`, `← char` | `1 -> 2 -> 1` | `0 -> 1 -> 0`, touching down at x 0.5 and 38.5 |
| `TextView`, last caret at x 1228 of 1272 (font scale 1.66), END: `↓ line`, `⤓ end` | finger to 1248, `25 -> 30` | finger to 1259.4, `25 -> 30` |
| Chrome, body margin 8 px and 16 px, START: `↑ line` on row 1, `⤒ start` from row 3 | `12 -> 0` | `12 -> 0`, finger to 0 at 8 px and to 24 at 16 px |

- **The END's mirror had no failing case here.** The inset left the caret 11.5 px short, less than half of the last `o`.
  A narrower last character nearer the side would miss.
- **No back gesture started**: the target stayed in front after every press. The finger touches down on the handle and only ends at the
  side. A press that touches down there rises first, as every zone stroke does ([screen-edge-zones.md](./screen-edge-zones.md)). OxygenOS has not run this build.
- A caret nearer the side than `handleInset` cannot be reached exactly, because the finger stops at the screen's edge.
