# The START on the first caret of a row

A row often begins with a text node of its own: a link or a `<span>` after the space its line wraps at. Its first
caret is also the last caret of the text above it. **Chrome tells those two apart, and draws the START's handle on
only one of them.** All of this was measured 2026-12-31 on the rig (Chrome 145, 320 dpi) on
`<p><a href="#">Simple text editors</a>, such as <a href="#">Notepad</a>, are common on desktops.</p>`
(20 px, 16 px margins), which wraps after `, such as `:

| announced | the START's handle | how it gets there |
|---|---|---|
| `0..10` of `, such as ` | **not drawn** | a word snap, or the first moment of any drag onto it |
| `0..0` of `Notepad` | drawn, under the `N` | a second pointer move while the finger is a little higher than usual |

**A START left without a handle cannot be repaired.** The next press grabs at nothing (`HandleLost`), and a hand drag of the END
moved the START up a row. So the character, word and line steps do not lift there: they release through `SelectionDriver.releaseWithHandle`,
which runs `drawTheHandle` first. Page and document steps lift through it as well, but go there at the usual height.

- **Reading it**: `startAfterSeam` reads the first form as `0..length` of the text on the next row, where the text above ends in
  a character without a box (`HandleLocator.endsInBlank`). `rehomedFrom` keeps the announcement, and `hasNoHandle` goes by that.
- **The finger's height**: Chrome takes half a line off it to find the row, but not while no handle is drawn. At the usual height the
  held pointer's next nudge was then on the paragraph below, the one after it on the link again, and the selection flipped
  between the two on every frame (`never went quiet`), so a lift ended in either. A quarter of a line higher
  (`ROW_START_RAISE`) both readings are on the row. `rowStartRaise` decides before the grab, because the raise has to be there
  when the snap comes. It goes by the character's height, because two short rows can pass for a one-line box.
- **A text that starts the row and wraps itself** needs the raise only on its first row, and gets it only there.
- **`↑ line` and `↓ line`** go by the row's first caret on their way to the column, so they are raised where a text starts the row.
- **After a word snap a nudge is not enough**: the finger is ahead of the edge. One character back, then onto the caret.
- **`⇤ word` holds the finger there** (`growHeld`), where every other word grow is a released drag.
- **A piece of a paragraph** (a `<span>` in a `<p>` with no links, [inline-seams.md](./inline-seams.md), *Hidden pieces*) is read in the
  paragraph's frame, whose box is several rows. There the row and its height come from the character's rectangle.

A wrap inside ONE text node has none of this: the caret is announced from that node, and its handle is drawn.

**The END has its own rule**: it skips that caret ([block-steps.md](./block-steps.md), *An END on the caret after a node-ending
wrap space has no handle*).

## A step onto a text's first caret has to leave room for the pull back

A grow is pulled back 1 px before it lifts ([held-pointer.md](./held-pointer.md)), and the aim onto an outer caret stops a quarter of a character
inside the box ([handle-aim.md](./handle-aim.md)). On a narrow character the two together reached the middle between the carets. The comma
of `, are` has a rectangle 10 px wide and the next caret 8 px in: 2.5 px and 1 px left the pointer 0.5 px from the middle, and
the lift put the START back on 1 on every press. Each alone fixed it: no pull back, or an inset of 1 px. `OuterCaretAim` now goes by the
distance between the carets, and takes the pull back off the inset.

## Results

Chrome force-stopped and the service rebound before each run. The START is moved, from `are` in the last text, after `⇄ swap`. "Handle" is the START's,
looked for in the screenshot after the last press. "Before" is `58e3eca`. One run a row unless it says more.

| page and presses | before | after |
|---|---|---|
| the page above, `← char` ×5 | `2>1 1>1 1>1 …`, 11 presses of 11 | `2>1 1>0 0>6 6>5 5>4 …`, 3 runs of 3, handle |
| the same page, `⇤ word` ×2, `← char`, `→ char`, `← char` | `2>0 0>0`, `0>0` in 7 gestures, `HandleLost`, no handle | `2>0 0>0 0>9 9>0 0>9`, 3 runs of 3, handle; the second word step 8 gestures, 2.6 s (6 and 2.3 s before) |
| `Notepad` in a `<span>`, the rest as above | the same as the row above | `2>0 0>0 0>9 9>0`, handle |
| from `paragraph`: `⇤ word`, `↑ line`, `→ char`, `← char` | `8>0 0>0`, `HandleLost`, no handle | `8>0 0>0 0>1 1>0`, 2 runs of 2, handle |
| `Notepad`, a `.` in a `<span>`, then a `<b>`: `⇤ word` ×3, `← char`, `→ char` | `0>0 0>0`, `HandleLost`, no handle | `0>0 0>0 0>7 7>6 6>7`, handle |
| no links, `Notepad` in a `<span>`: `⇤ word` ×2, `← char`, `→ char` | `2>7`, `HandleLost`, no handle | `2>36 36>0 0>28 28>0`, handle |
| plain text, the same presses | `19>17 17>10 10>9 9>10`, handle | the same |

Controls: 28 runs on each build (rows, citations, `<span>`s, code blocks, `↑ line`/`↓ line`, the debug target's `TextView`) gave the same offsets,
but for the page above. So did 4 runs of page and document steps over 14 copies of its paragraph.

The handset profile (560 dpi, Chrome 155, margins of 20 px so that the line wraps at the same place), 1 run each:

| page and presses | before | after |
|---|---|---|
| `← char` ×4, `→ char` | `2>1 1>0 0>0` (5 gestures, 3.8 s) | `2>1 1>0 0>6 6>5 5>6` |
| `⇤ word` ×2, `← char`, `→ char` | `2>0 0>0 0>0 0>6` | `2>0 0>0 0>9 9>0` |
| a link that starts the row and wraps: `⇤ word` onto its first caret, `→ char`, `← char` ×2 | `12>0`, `HandleLost` in 13 gestures and 9.8 s, `0>0 0>0` | `12>0 0>1 1>0 0>9` |
| `⇤ word`, `↑ line`, `→ char`, `← char` | not measured | `8>0 0>0 0>1 1>0` |

**Not fixed: `← char` out of a text and into a piece of the same paragraph goes a whole word.** On the `<span>` page the START at 36
is not on its node's outer caret, because the node is the paragraph. So the step is not seen as leaving a text, Chrome
snaps by the word, and `36>35` lands on 29, the first caret of the row, in 7 gestures and 2.5 s. The handle is drawn and the next press is right.
Chrome 155 announces that whole page in the paragraph's frame from the start, so there is no `rehomedFrom` to go by and nothing raises the
finger: `36>29`, flips, and the next press ends `InEdgeZone`, on both builds.

Not measured on the phone.
