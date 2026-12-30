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
