# A line break in the text: code blocks

**A line break has no box, and in highlighted code it is often a text node of its own.** Chrome 145 lists no
children for a `<code>` that holds nothing but text ([inline-seams.md](./inline-seams.md), *Hidden pieces*), so
`let a = <span>{ long: 1 }</span>`, a break, `<span>go</span>`, a break is one leaf of 23 characters, announced
as pieces of 8, 11, 1, 2 and 1. Three things followed from that, all measured 2026-12-31 on the rig (Chrome 145, 320 dpi):

- **The piece that ends the visible text does not reach the end of its parent.** `go` is 20..22 of 23. A step back
  from the paragraph below landed on it, which is right, but it was judged not to be the neighbour, and the press ended
  with corrections that had nowhere to go: `Moved` after 4 gestures, or `HandleLost`.
- **A break that is its own node has a box with no width**, `Rect(304, 911 - 304, 959)`. An edge left there is announced
  from that node, and every press after it was refused (`has no box on screen`). `→ char` off the end of any such line
  did it, and so did `← char` with the START.
- **One glyph and a break, `;` or `)` at the end of a line, never measures by itself.** The piece's box is the glyph's,
  `Rect(88, 957 - 114, 1005)`, and it answers with that box for both characters, which reads as Chrome's cold answer.
  The parent measures the glyph there and nothing after it, so `HandleLocator.isGlyphAndBreak` asks the parent.

**So a step is counted from the nearest character that has a box** (`NeighbourCaret.visible`, `NearEnd` in `TextLeaf.kt`).
The landing is right when its piece holds that character:

| step | where it ends |
|---|---|
| a shrink into the neighbour | beside the visible character |
| a grow, the break in the same piece as the visible character (a break and `b = `, or a plain `<pre>`) | between the two: the handle is drawn there |
| a grow, the break in a piece of its own | past the visible character, so the break and that character are one step |

The walk passes over any number of breaks, so a blank line in the code costs nothing extra.

**"No box" is believed only from a node that was first asked 300 ms ago or more** (`HandleLocator.isSettled`). A parent
measures its pieces one by one, and a cold piece answers nothing, exactly as a break does. Before this, a START on the
first word of a line of code found no text before it (`AtDocumentEdge`), and `→ char` right after a long-press on `text`
in `<p>Some <span>text</span>.</p>` could skip the `.` into the next paragraph. A press that finds such an answer waits
for it as for a cold caret. **A caret guessed from a box's average is not kept for the press either**: a cold `<code>` of two
lines passes the one-line test, and its guess was 370 px off.

