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

**After one break the pad finds out which place it is by touching** (`SelectionDriver.fromAboveTheBreak`, `BreakPlace`, since 2026-12-31).
The rectangles are the same in both cases. `HandleLocator.endAboveBreak` computes the upper place: after one break, a quarter of the line's
height right of the last character, on that character's row. A grab there moves back along the row, over the break:

- The handle is there: the selection shrinks by the break at once, and the press goes on from there with the pointer still down.
- It is not: the sideways move on the page announces nothing, the selection stays, and the press takes its usual way.

**A miss is a touch on the page, and three things can go wrong with it.** All measured 2026-12-31:

- **The first move has to be well past the touch slop.** After one of 29 px at 560 dpi, slop plus one, the selection was gone about half a second later
  (`24..24`), which looks like a long-press on the page (not confirmed). The grab makes the detour of `detourBack` first.
- **The lift has to be far from the touch-down.** Lifted where it went down, the selection was gone in 1 run of 11 on the rig. By hand, 12 px away and back
  cleared it 2 times of 2, as a tap does. The pad now lifts 3 slops away, to the right, where an unscrolled page cannot follow.
- **The lift has to be slow.** Otherwise Chrome 145 can leave its selection toolbar hidden, with the selection still there. The press then
  ends `HandleLost`, and the next one in a side zone is refused. That was 11 of 48 runs on the rig with the usual 60 ms lift, and none of 10 with 300 ms
  (`HeldPointer.SLOW_LIFT_MS`). That Chrome takes the quick lift for a fling is a guess.

Which place comes first:

| what the pad knows | first |
|---|---|
| the END was announced twice at the same offsets (`noteEnd`) | above |
| the last look in this text found it above, or did not | as it was then |
| nothing yet, a character step | the start of the row |
| nothing yet, any other step, the row surely after a break | above, because its first move can leave the row, and on the page that is a scroll |
| nothing yet, a row that may be a soft wrap | the start of the row, and no look above |

A row is surely after a break when the whole of it would have fitted beside the row before it (`HandleLocator.isSurelyABreak`), by the box of the node or its
parent. A break at the end of a full row is not told from a wrap, and there the old failure is still possible.
A stop touch ends Chrome's drag and is silent too, so a stopped press never looks and learns nothing from a look.

- **The second announcement is what moves the handle up.** By hand on `one</span>`, a break, `<span>function`: the END dragged onto 12 and lifted after
  one announcement of `8..12` was grabbed at the start of its row, 8 of 8. After one more touch event on the same caret Chrome announced
  `8..12` again, and the END was no longer there, 4 of 4. After a `<br>`, and after a held `← char`, it can be above with one announcement, so one says nothing.
- **Silence at the start of the row says little too.** In a plain `<pre>` a `← char` always starts with a silent move, and a `→ char` onto a word's first
  letter is silent until the word's middle. So a text where a look failed and none ever succeeded gets no second one
  (`BreakPlace.worthALook`) until a `→ char` has made all its six pushes for nothing.
- **The cost is one slower press a text**, by 1 to 2 s, in plain code: `17>18` took 5 gestures and 3.0-3.4 s on the rig where it took 3 and 1.2 s.
- **A failed look does not have the last word, since 2027-01-01** (`SelectionDriver.lastLookAbove`). One caret can have the handle below for one press and above for a later one. On `<p>Some words<br>Go</p>`
  (560 dpi) a look for a `⇤ word` missed, rightly, `→ char` then left the END above on the same caret, and the press after it never looked: `← char` failed in 3 runs of 4, and `⇥ word`, `⇤ word`
  and `↓ line` in 1 of 1. Each dragged the page. Now a press that moved nothing and has not looked yet looks above before it gives up, and a `← char` does so as soon as its move onto the other row
  is silent, because a real handle announces that one. After a look that missed, all four then work, 1 run each: 2.9 s for `← char`, 3.6 to 4.7 s for the others. The text's later presses look above first.
  Whether that first look misses changes from run to run: in 5 of 6 `↓ line` runs on this build it did not, and the last look was not needed.
- **Nothing looks above after a press has moved the END**, so a press must not lift on the caret after a break. A `⇥ word` from a side gesture zone did, until 2027-01-01, and ended
  `HandleLost`. It now makes the whole step in one touch, as from anywhere else ([word-steps.md](./word-steps.md), *from the end of a row*).

**After two or more breaks the END hangs from the blank row** (`BreakPlace.blankRowPitch`, `blankRowX`, since 2027-01-01). `⇤ word` stops on that caret, and so does a handle dragged by hand.
The same look finds it, with three differences:

- **No rectangle says where the blank row is.** Its height up is one break's share of the way between the two texts. It starts where the rows beside it start, in centred text at the
  middle they share, and in right-aligned text at their right side. Chrome rounds its rectangles to whole CSS pixels, so the two middles can be 2 px apart at 560 dpi.
- **One break back is the blank row's start, a caret nothing measures.** So that move only proves the grab, and the pointer then goes up to the end of the text before the breaks
  (`upFromTheBlankRow`). Every command goes on from there: `← char` is done, `→ char` goes back down past the first letter.
- **A line step still counts from the blank row** (`lineStep`'s `seenAt`). `↓ line` takes the row below it, in the handle's column and never on the caret it came from, and `↑ line` the row above it.

**The same `⇤ word` leaves the handle at either place.** Of 7 `⇤ word` landings followed by a `↓ line` on left-aligned `<br><br>` and `<br><br><br>` pages, 6 had it on the blank row and 1 at the start of its own.
From its own row `↓ line` goes to the paragraph below, which is right there.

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

A START that stuck at 1 in a text beginning inside a row is fixed since: [row-starts.md](./row-starts.md).

### The END after one break that ends its text node

2026-12-31, the handset profile (560 dpi, Chrome 155, which announces the whole block), served pages, Chrome force-stopped and the service
rebound before each run. "Before" is 1 run of the build before the fix. "After" is the final build, 1 run, with the same offsets as 1 or 2 runs of the build before it.

| page, the END after | presses | before | after |
|---|---|---|---|
| `<span>one</span>`, a break, `<span>two</span>` | `→ → ← ←` | `11>12 12>12`, then `InEdgeZone` twice | `11>12 12>13 13>12 12>11`, 1-3 gestures |
| `<span>one`, a break, `</span>b = two` | `→ → ← ←` | the same | the same as above |
| `First line here<br>second one` | `→ → ← ←` | `15>16 16>16`, then `InEdgeZone` twice | `15>16 16>17 17>16 16>15`, 1-4 gestures |
| `First line here<br><br>second one` | `⇥ word`, `→ ←`, `⇤ word` | `InEdgeZone`, `17>17`, `InEdgeZone`, `HandleLost` | `15>23 23>24 24>23 23>17` |
| `<span>one</span>`, a break, `<span>function</span> two` | `⇥ ⇤ ⇥ word`, `→` | `InEdgeZone` three times, `12>12` | `11>20 20>12 12>20 20>21` |
| the same | `→`, `⇥ ⇤ word`, `←` | `11>12`, then `InEdgeZone` three times | `11>12 12>20 20>12 12>11` |
| a plain `<pre>`, and `<span>one</span>` with the break in the next text | `→ → ← ←` | `11>12 12>13 13>12 12>11` | the same offsets |
| `function two` again | `→`, `↓ line` | `11>12 12>12` | `11>12 12>23` |
| the same | `→`, `↑ line` | `11>12 12>12` | `11>12 12>0` |
| `<p>Some words<br>Go</p>` | `⇥ ⇤ ⇤ word`, `→ ←` | `InEdgeZone` three times, `11>11`, `InEdgeZone` | `10>13 13>11 11>10 10>11 11>10` |

Controls on the rig (320 dpi, Chrome 145), 47 runs on the build before the fix and 47 on one shortly before the final build, 1 run each: the pages of the two tables above, a wrap space, citations, `<span>`s, wrapped rows and the debug target's
`TextView`. 46 gave the same offsets. The other is `⇥ ⇥ ⇤ ⇤ word` over the blank line before `b = two`: `7>10 10>13 13>11 11>10`, where it was `7>12 12>16 16>13 13>12` and ran past
the `b`. The final build repeated 12 of them, the word steps among them, with the same offsets.

### The END after two breaks

2027-01-01, the handset profile, the same way, 1 run each unless the row says otherwise. Each run starts with `⇥ word`, `⇤ word` from the word before the breaks, and the presses come after it.
"Before" is the build before the fix.

| page, the END after the breaks | presses | before | after |
|---|---|---|---|
| `First line here<br><br>second one` | `→ ←` | `17>17` in 7 gestures, then `InEdgeZone` | `17>18 18>15`, 5 and 2 gestures, 2.8 and 1.0 s |
| the same | `← →` | not run | `17>15 15>18`, 2.2 and 1.1 s |
| the same | `↓ line` | `17>17`, 4 gestures | `17>18`, 2.1 s, 4 runs of 5; the fifth had the handle on its own row |
| the same | `↑ line` | not run | `17>0` across the anchor, on the START |
| the same | `⇥ word`; `⇤ word` | not run | `17>23`; `17>15` |
| three `<br>` | `→ ←`; `← →`; `↓ line` | not run | `18>19 19>15`; `18>15 15>19`; `18>19` |
| highlighted code, a blank line between two `<span>`s | `→ ←`; `← →`; `↓ line` | not run | `9>10 10>7`; `9>7 7>10`; `9>10` |
| a plain `<pre>` with a blank line, where the handle is on its own row | `→ ←`; `← →`; `↓ line` | not run | `9>10 10>7`, the first 3.7 s with a look that misses; `9>7 7>10`; into the paragraph below |
| two `<br>`, an indent of 60 px; a line height of 2 | `→ ←` | not run | `17>18 18>15` |
| two `<br>`, centred | `→ ←`; `← →`; `↓ line` | not run | `17>18 18>15`; `17>15 15>18`; `17>22`, the column's middle |
| two `<br>`, aligned to the right (the END came there by a `⇥ word` that failed, see above) | `← ← →` | not run | `17>15 15>14 14>15` |
| `Some words<br><br>Go`, the END dragged by hand back onto `Go`'s first caret | `← → →`; `→ ← ←`; `↓ line` | `InEdgeZone`, `12>12` | `12>10 10>13 13>14`; `12>13 13>10 10>9`; `12>13` |

The pages with one break, 12 runs on the same profile on a build from before the last look was added, gave the same offsets as in the tables above, except the last `← char` on `<p>Some words<br>Go</p>`, which is now *A failed look does not have the last word*.
Controls on the rig (320 dpi, Chrome 145), 44 runs on the final build, 1 each, a `<br><br>` among them: 43 gave the offsets of the builds before it, and the other (`← →` after the `<br><br>`) was not run on those. That
Chrome announces the text after a `<br>` as a node of its own, so the END never comes to the caret after the breaks there, and no press needed the last look.

### `⇥ word` over a break from a side gesture zone

2027-01-01, the handset profile (560 dpi, Chrome 155, 105 px zones), the same way, 1 run each unless the row says otherwise. Each press is the first after the long-press, with the END's handle in the zone.
"Before" is the build before the fix.

| page, long-press on the last word of the first row | before | after |
|---|---|---|
| `First line here<br>second one`, aligned to the right | `HandleLost`, 10 gestures, 7.5 s | `15>22`, 2 gestures, 1.1-1.3 s, 3 runs |
| the same with two breaks | `HandleLost`, 10 gestures, 7.5 s (the build before the blank-row fix too, 8.0 s) | `15>23`, 1.0-1.3 s, 4 runs |
| the same with three breaks | not run | `15>24`, 1.0 s, 2 runs |
| one break, two breaks, left-aligned text in a box at the right margin | `HandleLost`, 8.0 s; not run | `15>22`; `15>23`, 2 runs each |
| `It<br>second one` at the left margin; two breaks | `2>9`, 4 gestures, 2.7 s; not run | `2>9`; `2>10`, 2 gestures, 1.0-1.2 s, 2 runs each |
| a right-aligned row that wraps at a space | `34>39`, 3 gestures, 2.0 s | `34>39`, 2 gestures, 1.1 s, 2 runs |
| `First line here<br>a second one` | `HandleLost`, 7.7 s | `15>18`, past the space, the one-letter case of [word-steps.md](./word-steps.md). It is the same with the handle outside the zone. |

The presses after it work too: `⇥ ⇤ ⇥ word` `15>22 22>16 16>22`, `⇥ word`, `→ ←` `15>23 23>24 24>23`. With `force-swallow-edge-zone` the press stops after its one touch-down, in 0.3 s.
Twelve controls of the tables above on the same profile gave the same offsets. On the rig (320 dpi, Chrome 145) a `<br>` parts two nodes, and the step over it goes by the block step, which this does not
change. Its wrapped right-aligned row took 1 gesture and 0.8 s where it took 3 and 1.4 s, and 13 controls gave the offsets of the earlier builds.

Not measured on the phone.
