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
  The parent measures the glyph there and nothing after it, so `HandleLocator.ofGlyphAndBreak` asks the parent. The
  same goes for a break and one glyph (a break and `}`), where the glyph is the second character.

**So a step is counted from the nearest character that has a box** (`NeighbourCaret.visible`, `NearEnd` in `TextLeaf.kt`).
The landing is right when its piece holds that character:

| step | where it ends |
|---|---|
| a shrink into the neighbour | beside the visible character |
| a grow, the break in the same piece as the visible character (a break and `b = `, or a plain `<pre>`) | between the two: the handle is drawn there |
| a grow, the break in a piece of its own | past the visible character, so the break and that character are one step |

The walk passes over any number of breaks at the end of a node. An edge with only breaks between it and its own node's
end leaves the node from there too (`HandleLocator.onlyBlanksBeyond`), and at the end of the page it says so.

**"No box" is believed only from a node that was first asked 300 ms ago or more** (`HandleLocator.isSettled`). A parent
measures its pieces one by one, and a cold piece answers nothing, exactly as a break does. Before this, a START on the
first word of a line of code found no text before it (`AtDocumentEdge`), and `→ char` right after a long-press on `text`
in `<p>Some <span>text</span>.</p>` could skip the `.` into the next paragraph. A press that finds such an answer waits
for it as for a cold caret. **A caret guessed from a box's average is not kept for the press either**: a cold `<code>` of two
lines passes the one-line test, and its guess was 370 px off.

## Measured

2026-12-31, the rig at 320 dpi, Chrome 145, served pages, Chrome force-stopped and the service rebound before each run.
"Before" is one run of the build before the fix. The numbers are the offsets each press went from and to, in the node
that announced it.

| the block's end, edge | presses | before | after |
|---|---|---|---|
| `<span>go</span>` + break, END | `→ ←` | `2>1 1>2`, 4 gestures and a correction that failed (also seen as `HandleLost`) | `2>1 1>2`, 2 gestures, 0.9-1.3 s |
| the same, START from the paragraph below | `← →` | `0>0`, then every press refused (`has no box on screen`) | `0>1 1>0` |
| `<span>go</span>;` + break, END | `→ → ← ←` | `1>1` in 4 gestures, 2.0 s | `2>1 1>1 1>1 1>2` |
| the same, START | `←` | `HandleLost`, 13 gestures, 9.3 s | `0>1`, 3 gestures |
| `go` + two breaks, END | `→ ←` | `HandleLost`, then blind | `2>1 1>2` |
| a `<span>`, a break of its own, a `<span>`, END at the end of the first | `→ →` | `3>1` in 2.4 s, then every press refused | `3>1 1>2`, and back |
| a `<span>`, then a break and text in one node, END | `→ → →` | jumped into the paragraph below | `3>1 1>2 2>3`, and back |
| a break and `}` with nothing after it, START from below | `← ←` | `0>1`, then `HandleLost` | `0>1 1>3` |

A `<pre>` without a break at its end, and one with a break inside a node, were right before and still are.

Repeats and controls on the final build: each row above ran 2 or 3 times over the last builds with the same offsets. The
`.` after a cold long-press: 7 runs of 7 right (2 of 7 wrong before). One of the 7 met the cold answer (`adjacent: the next
node (49 chars ...)`), asked again and had the `.` after 100 ms. The wrap-space page, citations, `<span>`s, wrapped rows and
the debug target's `TextView` move as on the build before. `⇥ word` through a code block now stops at each word: from `{`
over a break it goes `3>1 1>4 4>8`, where it jumped to the paragraph below (`3>8`).

**The handset profile (560 dpi, Chrome 155)**, 1 run each on the final build: this Chrome announces from the whole `<code>` or
paragraph, not from its pieces, and the END rows above went exactly there and back (`22>1 1>22`, `12>13 13>1 1>13`,
`11>12 12>13 13>14` and back), as did `;` with the START (`0>13 13>0`) and the `.` after a long-press (`9>10 10>1 1>10`).

**Not fixed:**

- **A blank line in the middle of one node**, `let one`, two breaks, `b = two` in a plain `<pre>`: `→ char` from the end of
  the first line moves nothing (`7>7`, 7 gestures, 2.4 s) on every press. No row change is found, because the character
  the step asks about is a break too, and the edge is not at its node's end, so there is no block step either.
- **`← char` with the START on the first character of a line, inside one node**: `13>13` before a `}` on its own line, on the
  handset profile, on the build before the fix too. The same cause: the character asked about is the break. Chrome 155
  announces whole blocks, so it meets this on every line of code.
- **`⇤ word` onto the first caret of a block reports `HandleLost`, though the END is there.** Chrome announces that caret as
  an empty `0..0`, and the pad reads that as no selection. The same in any short paragraph (`Go`), so not about breaks.
- **On a wrap-space page the START can stick at 1 in a text that begins inside a row** (`1>1` on every `← char`, the app puts
  `0` back to `1` after the lift). The same before this fix.

Not measured on the phone.
