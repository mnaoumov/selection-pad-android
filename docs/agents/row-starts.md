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

## A row that starts with a piece of its paragraph, on a page where nothing says so

`<p>Simple text editors, such as <span>Notepad</span>, are …</p>`, with no link in it, and the line wraps before `Notepad`.
Measured 2027-01-01, Chrome force-stopped before each run. The START stands on 36, the end of `Notepad`, which starts at 29.

**`← char` from 36 went a whole word.** 36 is a border between two texts but not the paragraph's outer caret, so Chrome
snaps by the word to 29, the row's first caret, and the pad lifted there to walk back. With no handle there, the walk ended on 29
or in another text. `heldCorrect` now makes that walk with the finger down, and it was exact on both Chromes.

**Chrome 145 tells by its announcements** (`rehomedFrom`), **Chrome 155 does not**: it announces `29` of the paragraph's 61 with the
handle and without. So the row's start is read from the paragraph's own rectangles (`HandleLocator.rowStartAfterBlank`): a
character without a box, and the next one on a lower row. That is asked only of an element, because a real text node
(`chromeRole` `staticText`) has its handle on every caret. It does three things:

1. **The raise**: `rowStartRaise` gives it to a character or word step where such a start is within 24 characters.
2. **The handle**: where a START came there in one jump (a word snap, a line step, a `⇥ word` from the row above), `drawTheHandle` goes one
   character back and onto the caret again. A 1 px move or a wait did not draw it after `↑ line`. A step of one character needs
   nothing, because its raise and its pull back are two moves.
3. **`⇥ word` down onto it** holds the finger (`walkBackTo`), where every other walk back is a released drag.

**A paragraph with no `<span>` looks the same on Chrome 155**, and has its handle anyway, so it pays for the two moves too: `↑ line` onto
a row's first caret takes 1.2 to 1.5 s, and took 0.8 s. A second announcement of the same caret means the handle is there, but plain text
never makes one, so it cannot tell the two apart.

Handset profile (560 dpi, Chrome 155). "Before" is `a4d6d11`, 1 run a row. After: 3 runs of the first two rows, 1 of the others.

| presses | before | after |
|---|---|---|
| `← char` ×4, `→ char`, `← char` | `38>37 37>36 36>29 29>29`, `InEdgeZone`, no handle | `38>37 37>36 36>35 35>34 34>35 35>34`; the third is 6 gestures, 2.3 s |
| `⇤ word` ×2, `← char`, `→ char` | `38>36 36>29 29>29`, `InEdgeZone`, no handle | `38>36 36>29 29>28 28>29`, handle |
| `← char` ×3, `⇤ word`, `← char` | the third press went into the next paragraph | `36>35 35>29 29>28`, handle |
| `⇤ word` ×2, `← char`, `⇤ word`, `⇥ word`, `→ char` | the second press went into the next paragraph | `36>29 29>28 28>26 26>29 29>30`, handle |
| from the paragraph below: `⇤ word`, `↑ line`, `→ char`, `← char` | `0>29`, `InEdgeZone`, no handle | `0>29 29>30 30>29`, handle |
| plain text, the first four presses of row 2 | `38>36 36>29 29>28 28>29`, 1.8 s for the second | the same, 1.9 s |
| `Notepad` in a link, `⇤ word` ×2, `← char`, `→ char` | `2>0 0>0 0>9 9>0`, handle | the same |

Rig (320 dpi, Chrome 145), the same page, offsets there in each text's own frame (36 is the end of `Notepad` in the paragraph, 6 its
last letter's caret). The first row is 3 runs on each build, the others 1:

| presses | before | after |
|---|---|---|
| `← char` ×4, `→ char`, `← char` | `2>1 1>36 36>0 0>28 28>0 0>28`; the third is 7 gestures, 2.4 to 2.8 s | `2>1 1>36 36>6 6>5 5>6 6>5`; the third is 6 gestures, 2.1 to 2.3 s |
| `⇤ word` ×2, `← char`, `→ char` | `2>36 36>0 0>28 28>0`, handle | the same |
| from the paragraph below: `⇤ word`, `↑ line`, `→ char`, `← char` | `↑ line` did not move | `↑ line` lands on `Notepad`'s first caret, then `0>1 1>0`, handle |

Controls on the rig, both builds, 1 run each: the links, superscript, `<span>`, two-row, `<pre>`, text-less and gap pages with either edge, word
and line steps, and the debug target's `TextView`. Every press ends where it did.

Not measured on the phone.
