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

## Breaks inside one node

The above is about steps between nodes. A plain `<pre>` is one text node, and Chrome 155 announces a whole block as one.
Two things stopped a character step there, both until 2026-12-31:

- **A blank line.** The caret between two breaks has no box on either side, so there was no row to go to, and
  `→ char` from the end of the line above pushed along its own row for nothing. **A step now goes to the next caret that
  has a box beside it** (`HandleLocator.charactersToNextCaret`, `VisibleStep` in `TextLeaf.kt`), over any number of breaks.
- **Short lines.** `let a = { on`, a break and `}` are 14 characters in `Rect(40, 851 - 330, 945)`, and that box passes the
  one-line shape test (`SelectionObserver.boxIsOneLine`), because an average over short lines is close to a real character.
  `crossRowDelta` believed it and never asked for the rows. It now asks where the box is 1.5 times as tall as the
  character at the edge (`HandleLocator.boxMayHoldRows`). **The shape test still says "one line" there**, so
  a new caller of `sourceIsOneLine` has to expect it.

**Where the END is drawn after a break.** One announced offset, two places. After a break in the same text node as the
next character, the END is at the start of the next row. After a break that ENDS its text node, it is at the end of that
break's highlight, a row higher: on the handset profile a character's width right of `one`, and on the blank line itself after two `<br>`.
The break's highlight is as wide as a space. The START is drawn at the text in both cases. A block announced
whole does not say which case it is, so after a blank line **the END does not stop at the start of the row: the breaks and the next visible
character are one step**, `7>10` and `10>7`. The START stops there (`9>7`, `7>9`). A word step still goes through
that caret, because a word grow starts from it. With only the breaks and that one character
selected, `← char` on the END has nowhere to stop, and says that one character is left.

**One glyph and several breaks** (`;` before a blank line, in highlighted code) is one piece whose box is the glyph's, as with
one break. `ofGlyphAndBreaks` and `Glyph.aloneIn` take any number of breaks, on either side of the glyph.

**An estimated place cannot say a piece is the last one.** On a cold long-press on `text` in `<p>Some <span>text</span>.</p>`
the pad put the unmeasured piece at 6 of 10 where it is at 5, so nothing seemed to follow it, and the next press kept the
paragraph below as its neighbour. `restOf` now answers "not measured" there, and the press waits.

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

### Inside one node

2026-12-31, the same way. "Before" is the build before this fix, 1 run each. "After" is the final build or the one before it, 1 run each, after 2 or 3
runs of the builds before it. The offsets are those of the announcing node.

| page, edge | presses | before | after |
|---|---|---|---|
| `<pre>`: `let one`, two breaks, `b = two`, END after `one` | `→ → ← ←` | `7>7` in 7 gestures, 2.1 s, on every press | `7>10 10>11 11>10 10>7`, 1-2 gestures |
| the same, START on `b` | `← ← → →` | not run | `9>7 7>6 6>7 7>9` |
| the same with three breaks | `→ ← →`, and the START `← →` | not run | `7>11 11>7 7>11`, `10>7 7>10` |
| `<pre>`: `let a = { on`, a break, `}`, START on `}` | `← ← → →` | `13>13`, 2 gestures, 1.9 s | `13>12 12>11 11>12 12>13` |
| the same, END after `on` | `→ → ← ←` | not run | `12>13 13>14 14>13 13>12` |
| highlighted code, `let one = 1`, two breaks, `let`, END after `1` | `→ → ← ←` | `11>11` in 7 gestures | `11>14 14>15 15>14 14>11` |
| highlighted code, `2`, `;` and two breaks, `three`, END after `2` | `→ → ← ←` | onto the `;`, then `RowUnknown` on every press | `;`, `t` of `three`, and back |
| the same, START on `three` | `← ← → →` | `HandleLost`, then `RowUnknown` | after the `;`, before it, and back |

The handset profile (560 dpi, Chrome 155), 1 to 4 runs each, on the build before the last change (the estimated place): the same offsets on the plain `<pre>`; `<pre><code>let a = <span>{ on</span>`,
a break, `}` goes `13>12 12>11 11>12 12>13` with the START and `12>13 13>12` with the END; the code with `;` goes `24>25 25>28 28>29` and back with the
END and `27>25 25>24 24>25 25>27` with the START; and `First line here<br><br>second one` goes `15>18 18>19` and back, `17>15 15>14` and back.
A cold long-press followed at once by `→ char` on the `.` page: all 10
runs found the `.`, and the 7 presses that came after the pad saw the selection landed on it. 2 presses of 5 missed it on the builds before.

Once in 5 rig runs of the `three` page with the START, character 26 was answered with character 0's box, and the START went to the top of the block. An answer to a
one-character ask is now checked to hold one rectangle, on the guess that it was the wide ask before it. The log line `an older answer` would show it. It has not
come back in 12 rig runs and 5 on the handset profile.

**Not fixed:**

- **The END on the first caret of a line, after a break that ends its own text node** (`one</span>`, a break, `<span>two`; one
  `<br>`), where Chrome announces the whole block (155, the handset profile). See *Where the END is drawn after a break*.
  `→ char` lands there (`11>12`), and the next press misses the handle: `12>12` in 7 gestures, then `InEdgeZone` or
  `HandleLost`, with the page scrolled away. `⇥ word` over a `<br><br>` ends the same way. The same on the build before.
- **`⇤ word` onto the first caret of a block reports `HandleLost`, though the END is there.** Chrome announces that caret as
  an empty `0..0`, and the pad reads that as no selection. The same in any short paragraph (`Go`), so not about breaks.
- **On a wrap-space page the START can stick at 1 in a text that begins inside a row** (`1>1` on every `← char`, the app puts
  `0` back to `1` after the lift). The same before this fix.

Not measured on the phone.
