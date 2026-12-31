# Apps that announce no selection: re-select advice, Telegram, Moon+ Reader

**A selection on screen that nothing announces is asked about once, never again (`ReselectAdvice`, 2026-12-03).** A closed
tester in Obsidian's reading mode (Android 16) read "tap elsewhere, then long-press" on every press, did so each time,
and nothing changed. The rig does not reproduce it. Obsidian 1.15.1 on WebView 158, with `force-no-extended-selection`,
announces from `android.webkit.WebView` (`srcLen=0`, `chromeRole` present), and every press got the hidden-selection
line: a paragraph, list items, and a note switched from edit to reading mode. Without the marker, `→ char`, `← char`
and `⇥ word` on a list item went `51 -> 52 -> 51 -> 56`. So what that phone announced is still not known. Three changes
cover what it could have been:

- **A late announcement:** a press on a selection whose toolbar is up waits up to 1.5 s for it, once for each selection.
- **A caret announced after the hidden selection**, in the same app and not in an editable field, no longer clears
  `chromeHidesSelection`. This has not been seen on a device.
- **Nothing announced at all:** the first press asks for a new selection. When a toolbar with another window id is up and
  still nothing readable came, the line reads `<app> keeps its selection to itself — drag its own handles by hand`, and
  `lifecycle.log` records the package. A readable announcement starts it over.

A selection event with no range or no source node is now logged with its class and length.
`adb shell run-as dev.mnaoumov.selectionpad touch files/force-no-announcements`, then `rig.ps1 rebind`, drops every
announcement on a debuggable build. Measured with it in Obsidian: press 1 waited 1587 ms and asked, press 2 on the
same selection asked at once, and a press after a tap and a new long-press showed the last line whole, in 4 lines. The
app reads as `This app` there, because the app cannot see every package's label. The debug target's `TextView` went
`11 -> 12 -> 11 -> 19`. The phone gives the same with the marker (2026-12-30, OnePlus 15, Android 37, Obsidian 1.16.2):
press 1 waited 1614 ms and asked, and after a tap and a new long-press, press 2 waited 1515 ms and showed the last line
whole, in 3 lines.

**In Telegram the pad never asks for a new selection (`DrawnText`, 2026-12-03).** A closed tester selected a word in a
received message and read `tap elsewhere, then long-press`. Telegram's source (13.4.3) says why nothing helps: message
text is drawn by the app, `TextSelectionHelper` draws the highlight and the handles and shows its own toolbar, and that
file holds no accessibility event or node. The message's node has text and no selection range. So the first press now says
`Telegram keeps its selection to itself — drag its own handles by hand`, with no wait, unless a web page is on screen. The
list holds only packages whose source was read (Telegram's three). Forks get `ReselectAdvice`'s one request. The message
field is an `EditText` and is not touched by this. The pad could only drag Telegram's handles blind: it can read neither
where they are nor what a drag did, and a screenshot is ruled out by the project's premise.

Measured on the rig with `DrawnTargetActivity` built under `applicationId = "org.telegram.messenger.beta"` and installed
beside the pad (Telegram itself needs an account): the new line on the first `→ char`. Under the app's own id the same page
got `waited 1523ms` and the re-select line. Telegram itself has not been run.

**A text field's selection is left alone once a message is selected after it (`DrawnText.selectedAfterField`,
2026-12-30).** The field keeps its input session and its range while the message's own highlight is up, so `→ char`
moved the field (11 to 12) instead of showing the line above. Offsets cannot tell the two apart, and the message
announces nothing. What can is the copy menu: a toolbar window that appeared after the field last reported a selection
(`AccessibilityWindowInfo.transitionTimeMillis`, Android 14 and newer) and is further than 56 dp from the field's box
(`FIELD_MENU_REACH_DP`) belongs to a message. The time compared is the field's own report, because the remembered
announcement is stamped again at every press. Measured on the rig (API 37) with the page above started with
`--ez field true`, which adds an `EditText`:

| presses | result |
|---|---|
| `bravo` in the field: `→ char`, `← char` | `11 -> 12 -> 11` by keys |
| then a word in the drawn text: `→ char`, `⇥ word`, `⇄ swap`, `← char` | the Telegram line each time, `bravo` still selected in the field |
| then `charlie` in the field, the message's menu still up: `→ char`, `⇥ word` | `19 -> 20 -> 25` |

The field's box was 320..411 px, its own toolbar 228..324 and the message's menu 566..662. A message whose menu opens
within 56 dp of the field cannot be told apart, and below Android 14 there is no time to compare. Telegram itself may
also clear the field's selection by itself; that is not known.

**A remembered selection counts only while its screen is in front (`RememberedSelection`, 2026-12-03).** Leaving an app
announces nothing, so the last announcement outlived its screen. A closed tester selected a word in Moon+ Reader, plainly
on screen, and read `scrolled out of view`. The rig reproduces that line with a selection left in one screen and
`adb shell am start -n dev.mnaoumov.selectionpad/.DrawnTargetActivity` in front, a debug page that draws its own text,
highlight and menu and announces nothing: the press logged `the moving edge's node cannot be re-read`. Moon+ Reader itself
was run on 2026-12-06 and has that shape (the entry after the table). Now:

- **The selection is left behind** when no window on screen is its app's, or when the app has moved to another window and
  the node no longer answers. An app window whose tree cannot be read yet decides nothing. It is kept, not forgotten.
  The press then takes the unannounced path above, the hidden-selection hint of a browser left behind is not shown, and
  the mask follows the app in front.
- **`Outcome.Unplaced`** replaces `OffScreen` off Blink, when the selection was announced with no box or one outside the
  page, or when its node stopped answering with the toolbar still up. The line is `this app doesn't say where its text
  is — drag its own handles by hand`. Nothing has scrolled there, so it must not ask for a scroll.
- `--ez announce true` makes the debug page announce a range from a view with no size.

Measured 2026-12-03 on the rig, `→ char` each time:

| case | result |
|---|---|
| selection in `TargetActivity`, then the drawn page | asked to re-select; after a second long-press `announced neither this selection nor the one before it` and the drag-by-hand line |
| selection in Chrome 145, then the drawn page | `the last selection announced was in com.android.chrome, on a screen no longer in front` |
| the drawn page with `announce` | `no box on screen (Rect(0, 0 - 0, 0))`, `Unplaced`; the whole line shown in 4 lines |
| controls: the debug target, Chrome 145, `WebViewTargetActivity` | `11 -> 12 -> 11`, `⇥ word` `11 -> 19`; `21 -> 22 -> 21`, `⇥ word` `21 -> 26`, after `⇄ swap` `10 -> 9`; `17 -> 18 -> 17` |

**Moon+ Reader announces nothing and shows no toolbar window, and its handles are views of their own
(2026-12-06).** Run on the rig: `com.flyersoft.moonreader` 10.8, the free build from APKMirror (an `.apkm`,
installed with `rig.ps1 install-apk`), on a four-paragraph `story.txt`. The Pro build from moondownload.com
(`com.flyersoft.moonreaderp`) closes itself at once outside Russia and Belarus ("This version works for Russian &
Belarusian paid users only"), so it could not be measured. What the reader shows the service:

- **The page is one custom `android.view.View`** (`txtTextView01`, `[48,184][672,857]`) with no text in the tree.
- **A long-press selects a word, and nothing is announced**: no `TYPE_VIEW_TEXT_SELECTION_CHANGED`, so every press
  logged `nothing announced`.
- **Its menu (`HighlightBar`: Copy, Highlight, Note, Dict., More) is a view inside the reader's own window**, so
  `HandleLocator.toolbarBounds` finds no toolbar window. The pad therefore said `long-press a word to select it first`
  with `quick` plainly selected, which is what a closed tester met ("the pad does not work in the reader").
- **Its handles are `ImageView`s of their own, `dot1` and `dot2`** (96 x 116 px, `[61,399][157,515]` and
  `[141,399][237,515]` around `quick`). Hand drags of `dot2` by +8, +16 and +30 px moved its box to x 149, 167 and 198,
  and the screenshot showed `quick brow` selected. So the selection follows the finger by character, and the handle's
  box follows the edge. (That reading was taken with a dump between moves, and a dump ends the touch; see the next entry.)

**So the pad drags Moon+ Reader's own handle views, by their boxes, and reads no text (`DrawnHandles`, 2026-12-07).**
`flagReportViewIds` in the service config lets it find `dot1` and `dot2` by resource id
(`findAccessibilityNodeInfosByViewId`); it reads their boxes and nothing else. Four things had to be measured:

- **While the finger is down, the box follows it pixel for pixel, and only the lift snaps the caret.** A held grab moved
  by 1 px moved the box by 1 px (`Rect(181, 399 …)` to `Rect(182, 398 …)`), and after the lift it was back where it began.
  So "drag until the box moves" says nothing about characters. A step is a released drag instead, 2 dp longer each time
  (4, 8, 12 … px at 320 dpi), from the box's centre, until a lift leaves the box somewhere new. The caret is the box's
  horizontal centre. A line step does the same vertically, 6 dp longer each time, and a run of line steps aims at the
  column the run began on.
- **`dot1` is not always the start.** After an END dragged up past the START, `dot2` sat at the row above's end and
  `dot1` at the old start, so the ids keep their views and the pad orders the two by row (tops within an eighth of a box)
  and then by column. When a step leaves the moving box before the other one, the pad moves the other edge from then on,
  as with `⤒ start` in page text. Rows are 45 px apart and the boxes 116 px tall, so "overlapping boxes" is not a row.
- **A row's end caps the caret however far the finger goes**, and the caret after a row's trailing space is the next
  row's first caret, drawn at the end of the row above. From `lazy|` at a row's end, reaches up to 32 px right left the
  box where it was. So a character step that gets nowhere within 12 dp wraps: a line step down, then released drags
  along the new row from the screen's left edge inward, 2 dp further each time, until a lift leaves the box off where
  the step began (`← char` mirrors it, a line up and from the right edge). Moving to the margin in one drag on the old row
  would carry the edge to that row's start.
- **A new selection is two moved boxes.** Nothing is announced, so the pad notes the boxes at each step and each swap;
  when both moved, it is a new selection and the pad moves its END again. A swap pressed straight after a long-press
  notes them first, or the next step would undo it.

Word, page, start and end steps touch nothing and say `only char and line steps work in this app`. A press with neither
handle on screen says `long-press a word to select it first`, since then nothing is selected there. A move reports
`moved forward` or `moved back` (`Outcome.HandleMoved`), with no count, because no text was read. Measured 2026-12-07 on
the rig, Moon+ Reader 10.8 on `story.txt`, the pad docked at the bottom:

| presses | result |
|---|---|
| long-press `quick`, then a held 1 px grab (the first build) | the box followed the pointer, then snapped back at the lift: `HandleMoved` reported with nothing moved, which is why the step is released drags |
| `quick br`: `→ char` ×3 | `quick bro`, `quick brow`, `quick brown`, one character each, 2-4 drags and 0.9-1.7 s; the screenshot showed `quick brown` |
| `← char` ×2, `↓ line`, `↑ line` | back to `quick br`; down onto `dog while the`, the column kept within 3 px; back up |
| `⇄ swap`, `← char`, `→ char` | the START `109 -> 101 -> 109`, `The quick br` and back |
| `⇄ swap`, `↑ line` from the paragraph's first row | the END went up past the START into the gap between paragraphs, which the reader maps to the previous paragraph's end (x 601, not the column); `now moving the start`, then `← char` moved that START one character, onto the `.` |
| a tap on empty page, `→ char` | the handles left the tree: `long-press a word to select it first`, nothing touched |
| a new long-press (`fox`, then `lazy`) while the START was moving, then `→ char` | before the fix the step moved the START; after it the END moved |
| `lazy` at a row's end: `→ char` ×2, `← char` ×2 | onto the space (`lazy |`, x 640 on the same row), then after `d` of `dog` on the next row (8 sideways tries, the line step, 14 sweep drags, about 7 s), then back the same way |
| long-press `dog` at a row's start, `⇄ swap`, `← char`, `→ char` | the START up onto `lazy|` (the space taken in), then back to the row's start, about 6 s each |
| `↓ line` ×1, `↑ line` ×2, `↓ line` from `do` | x 107 aimed every time: landed 103, 94, 103, 107, 103 (before the goal column: 99, 103, 107, drifting a character a round trip) |
| `⇥ word`, `⇞ page` | `only char and line steps work in this app`, nothing touched |
| control: the debug target's `TextView` from `bravo` | `11 -> 12 -> 11`, `⇥ word` `11 -> 19` |

The Pro build has the same ids under its own package, but it could not be run (it closes outside Russia and Belarus).
A wrap costs about 7 s because its sweep starts at the screen's edge, 48 px from the text there; nothing tells the pad
where the text margin is.

**The same steps pass at 560 dpi (2026-12-30).** The `handset` profile, Moon+ Reader 10.8 on `story.txt`, the pad
docked at the bottom, handles 168 x 203 px, rows 81 px apart:

| presses | result |
|---|---|
| `quick`: `→ char` ×3, `← char` ×2 | `quick br` and back to `quick `, one character each, 0.6-1.4 s |
| `↓ line`, `↑ line` | one row each, the column kept within 2 px, 1.0 and 1.4 s |
| `⇄ swap`, `← char`, `→ char` | the START `107 -> 93 -> 107` |
| `lazy` at a row's end: `→ char` ×2, then `← char` ×2 | onto the space (4.1 s; the line step goes down and the drag to the margin comes back onto it), then after `d` of `dog` (11 s, 16 sweep drags); back in 1.4 s |
| `dog` at a row's start, `⇄ swap`: `← char` ×2, `→ char` ×2 | the START onto the space after `lazy` (4.5 s), into `lazy` (1.3 s), back, and onto `dog` (4.1 s) |
| `near`: `↑ line` from the END past the START, `← char` | `moved back; now moving the start`, then the START one character |
| `⇄ swap`, a tap, a long-press on another word, `→ char` | `a new selection`, the END moved |
| `⇥ word`, `⇟ page`, `⤓ end` | `only char and line steps work in this app`, nothing touched |
| a tap on empty page, `→ char` | `long-press a word to select it first` |

While a selection is up, a long-press elsewhere only clears it, so tap first. A tap in the middle of the page with
nothing selected opens the reader's own menu. The phone has not run any of this.
