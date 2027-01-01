# An edge left on its block's outer caret: a handle dragged by hand, and the two places Chrome draws it

**A block's outer caret has no range the pad can read.** An END on the first caret is announced `0..0`, which reads as no selection, and a START on
the last one `0..length`, which reads as the first caret. The pad's own steps keep off both ([word-steps.md](./word-steps.md),
[page-into-blocks.md](./page-into-blocks.md)), so it is a handle dragged by hand that ends there. Until 2027-01-01 every press
after that said the pad could not see a selection, or grabbed the bare page (the START).

**For the END only a touch can tell where the handle is.** Chrome draws it under the block's first letter or at the end of the text above, for the
same `0..0`. Measured 2027-01-01 on the rig (320 dpi, Chrome 145), a screenshot after each drag, `<p>Some words</p>` above `Go`:

| the END came to `Go`'s first caret | the handle |
|---|---|
| straight from above, without touching `Go` first: an indented `<h2>`, 4 drags, and a `<p>`, 1 | under `Go`, 5 of 5 |
| back from inside `Go`, in a drag of its own: `<p>`, list, `<h2>` | at the end of `words`, 17 of 17 |
| in one drag from `words`, past the end of `Go` and back, with a rest at the turn | at `words`, 4 of 4 |
| the same without a rest: `<p>`, and 1 on a list | under `Go`, 8 of 8 |

- **No announcement settles it.** A drag of each of the last two rows ended with the same `0..2`, `0..1`, `0..0`, and the finger lifted at the same pixel.
- **Nor does the toolbar.** Its centre was where a handle under `Go` would put it, with the handle at `words` on the same screenshot.
- After one `<br>` the place above is a quarter of a line right of `words`, past the break's highlight. After two it is on the blank row, at its start. Under `Go` it is the same with and without a break.
- **The START's handle was at its own block's end both ways**, dragged up onto it or back down.

An earlier note said that a hand drag back from inside an indented `<h2>` leaves the handle under `Go`. Its screenshot had been taken after the
next press's own held stroke.

**So a press looks, and then steps from the text beside the block** (`SelectionDriver.offTheOuterCaret`):

1. It goes on only with the toolbar up, because a tap on a block's first caret is announced the same way. And a whole text with the START active is a START on
   its last caret only after a drag (`draggedHere`): a long-press on a one-word block after `⇄ swap` is announced the same, and its START is at the first letter.
2. It grabs at the likelier place (`OuterCaretPlace`): under the letter where the END came straight from a row above, otherwise in the text above. The
   drag goes to the near caret of the text beside the block, which is announced with a range.
3. Silence means the page was touched, not the handle. The pointer moves aside, rests and lifts (`liftOffThePage`), and the other place is tried.
4. The command then runs from the caret beside the block. After a line break that caret is a step of its own, so a character step that way ends there.
5. Where both places are silent, or nothing measures them, the status line says to nudge the handle by hand.

**A miss can leave the toolbar down with the selection still up** (1 look of 4 on the `<br>` page). A miss that clears the selection is announced as the caret it
leaves, so with nothing announced the second look goes ahead.

**Two readings of the same hand drag were wrong as well, and both sent `⇄ swap` to the wrong place:**

- A drag THROUGH a block's first caret was announced `0..0` and 73 ms later `0..7` in the paragraph below, and a range after an empty one was taken for a
  new selection, with its anchor there. It is a drag where the empty one was known for an edge, or where the next came sooner than a long-press can (`leftByADrag`).
- A drag INSIDE a block that does not hold the anchor set the anchor to that block's start. `⇄ swap`, `← char` then grabbed there, 130 px off. The anchor now stays where it was.

**Whether a line break or a new block parts the two texts is asked of the tree, and not by a common parent** (`HandleLocator.inTheSameBlock`). Chrome 145
announces from a text node inside the `<p>`, Chrome 155 from the `<p>` itself, and two of those have the page as their common parent.

**Results, Chrome force-stopped before each run.** Before, every press after such a drag moved nothing. After, `→ char`, `← char`, `← char` from `0..0` (caret 10 is the end of `words`):

| page and drag | rig, 320 dpi, Chrome 145 | handset profile, 560 dpi, Chrome 155 |
|---|---|---|
| `<p>`, `<h2>`, list: back from inside | `1, 10, 9`, 3 of 3 pages | the same, 3 of 3 |
| `<p>`, `<h2>`: in one drag from `words` | `1, 10, 9`, 2 of 2 | the same, 2 of 2 |
| START on its block's last caret, `← char` ×1, `→ char` ×2 | `1, 0, 1` | the same |
| one `<br>` | `1, 10, 9`; `← char` first ends on 10 | one text node, so no outer caret |

A look that finds the handle at once takes about 2 s in all with the step, and one that misses first about 3.6 s. 17 control runs (words, rows, citations,
`<pre>`, page steps, the `TextView`) gave the same offsets as the build before.

Where both lines are in ONE text node (Chrome 155) and a blank line parts them, an END left on the first caret below it is announced with a range and drawn on the blank line.
The look above a line break finds it there ([line-breaks.md](./line-breaks.md), *Breaks inside one node*).

Not measured on the phone.
