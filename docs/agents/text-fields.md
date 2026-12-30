# Text fields: selection actions and keyboard keys

## Text fields in a web page (`TextField`)

**A text field whose handles cannot be aimed at is asked to move its selection, one character at a time
(2026-12-03).** A closed tester met `lost the handle` in Obsidian's edit mode. Obsidian's CodeMirror editor is one
`EditText` node holding the whole note (554 characters, box `48,254..662,1520`). The platform refuses every
per-character ask on it, its leaves are not a partition of its text, and its selection is not announced: the pad
reads it from the node rung. With the toolbar up a press ended `RowUnknown`. With it down (any selection not made by
touch) it ended `HandleLost` in 30 ms with nothing touched, which is the tester's line. But `ACTION_SET_SELECTION`
works on an EDITABLE Blink node, so `AscAccessibilityService.perform` uses it when the focused node is editable Blink
with a range, and the toolbar is down or the moving caret is still refused after 300 ms. A `<textarea>` and an
`<input>` in Chrome 145 are measured, so they keep their drags. Four things about it:

- **The field goes on reporting the old range after the action, however long you wait.** So the pad remembers what
  it asked for, until the report changes or the toolbar is back. A touch makes the report true, and so does the
  editor redrawing its text (Obsidian shows a list marker when the edge enters it: 554 to 549 characters).
- **The action takes the handles and the toolbar down.** A tap on the selected text brings both back.
- **Only characters.** A jump to offset 554 of 554 was accepted and did nothing, and nothing can see that. Word and
  line granularity need accessibility focus: without it the action returns false, and with it the selection jumped to
  `5..13`. Below Android 13, or where the field has no input session, those steps say `a text field — use char
  here, or your keyboard's arrows` and touch nothing. On Android 13 and newer the keys do every unit
  (*Text fields by keys*, below).
- **A focused field reporting a caret means a range remembered from another node is gone**, so the press ends
  `NoSelection`. One had dragged where an unfocused `<textarea>`'s handle used to be. That refusal was added last and
  has not fired on the rig.

Measured on the rig, Obsidian 1.15.1 on WebView 158, keyboard up, the pad docked over it:

| presses | result |
|---|---|
| `→ char` x3, `← char`, `⇄ swap`, `← char` x2, `→ char` | one character each, about 120 ms; the highlight matches |
| a tap on the selection, then `← char` | exact, from the range the field then reported |
| `→ char` x8 from `her` into the next list item and `← char` x8 back; the START the other way | across the marker and back to `her` |
| a held `→ char` | 27 characters in about 4 s, stopped by a tap |
| `⇥ word`, `⤓ end`, `↓ line` | the message, nothing touched |
| with `force-no-extended-selection` | the same |
| controls: page text, `<textarea>`, `<input>`, the debug target's `TextView` | dragged as before |

## Text fields by keys (`FieldKeys`)

**On Android 13 and newer every step in a focused text field is the field's own keyboard step (2026-12-04).** The
service declares `flagInputMethodEditor`, so Android makes it an input method beside the keyboard
(`AccessibilityService.onCreateInputMethod`). While a field has input, the service gets that field's input connection,
and `FieldKeys` sends it the keys a desktop keyboard extends a selection with: Shift with `DPAD_LEFT`/`RIGHT` for a
character, Ctrl+Shift with them for a word, Shift with `DPAD_UP`/`DOWN` for a line, Shift with `PAGE_UP`/`PAGE_DOWN`, and
Ctrl+Shift with `MOVE_HOME`/`MOVE_END` for the field's ends. The field reports each new selection through
`InputMethod.onUpdateSelection`, and the pad goes by that report. It takes every press where the app in front has an
input session and that session reports a non-empty selection, ahead of the drags and of `TextField`. Page text has no
input session, so it keeps the drags. The owner decided to build it, along with the new disclosure, privacy policy and
declaration texts. The disclosure still fits one screen: 1280 px in a 1313 px viewport on the rig.

Things that had to be measured to get there:

- **The connection reports the range low end first, whichever way it runs.** A selection whose focus was its start
  still came as `6..63`, so the report never says which end is the focus. `FieldKeys` keeps the focus it left
  (`FocusAt`, per input session). Without that, it turns the selection round before each key: the same range with the
  moving edge last.
- **A backward `setSelection` through the connection ends Chrome's input session in a `contenteditable` block when the
  range spans two paragraphs** (2 runs of 2). Within one paragraph it worked. So the selection is turned round with
  `ACTION_SET_SELECTION` on the field's node, in the node's own offsets. The two frames differ by the paragraph breaks:
  the node said `8..52` where the connection said `8..54`. Unlike after a bare `ACTION_SET_SELECTION`, the node's range
  follows every key step. The connection's `setSelection` is used only where no node is found, or where the node
  refuses the action. Chrome's address bar does refuse it.
- **In a `contenteditable` block the input focus can be Chrome's `FrameLayout`**, and the selection is announced from
  a paragraph inside the block. So the field is also looked for among the announced node's ancestors (`editableAbove`).
  Where no node is found at all, the session's package and the app in front decide.
- **A native `TextView` extends only while Shift is held in its text's meta state** (`ArrowKeyMovementMethod.isSelecting`).
  A bare Shift+arrow, Shift only in the event's meta, moved a caret in Chrome's address bar. So every modifier key
  goes down before the key and up after it (`KEYCODE_SHIFT_LEFT`, `KEYCODE_CTRL_LEFT`).
- **A step that lands exactly on the anchor leaves a caret**, from which the pad cannot step. So the press sends the key
  once more, past the anchor, as a desktop keyboard's next press would. Where nothing lies past it (`⤒ start` with the
  anchor at 0), the range is asked for again, low end first, and the press says `AtDocumentEdge`.
- **A step past the anchor hands the moving over to the other edge** (`SelectionDriver.moveInField`), as on the desktop.
  A selection the field reports with both ends moved, while no step runs, or a new input session, is a new selection,
  and the pad moves its END again (`newSelectionInField`).
- **A long-press in a field puts the keyboard up** (`mInputShown=true` in `dumpsys input_method`), and every key step
  above ran with it up. Whether the session stays open to the pad with the keyboard hidden is not measured: Back
  cleared the selection rather than hiding the keyboard.

Measured 2026-12-04 on the rig, Chrome 145 and Chromium 157 force-stopped before each run, a served page with a
12-line `<textarea>`, a three-paragraph `contenteditable` `<div>` and an `<input>`:

| field, presses | result |
|---|---|
| `<textarea>`, long-press `bravo` (`6..11`): `⇥ word` ×2, `→ char`, `↓ line`, `⇤ word` | `11 -> 19 -> 25 -> 26 -> 68 -> 63`, one key each, about 80 ms after the key; the screenshot showed `bravo` to `juliet` selected |
| the same, then `⇄ swap`, `← char`, `⇤ word`, `→ char` ×2, `⇥ word` ×3 | the START `6 -> 5 -> 0 -> 1 -> 2 -> 5 -> 11`, then onto the anchor at 19, once more, `19..25`, now the END |
| `<textarea>`: `⇟ page`, `⇞ page`, `⤓ end`, `⤒ start` | `1..63 -> 63..184` (past the anchor), `-> 0..63`, `-> 63..329`, `-> 0..63` |
| `contenteditable`, long-press `three` (`8..13`): `⇥ word`, `↓ line`, `⇄ swap`, `← char`, `⇤ word`, `⇄ swap`, `→ char`, `⇟ page`, `⤒ start` | `13 -> 18 -> 54`, START `8 -> 7 -> 4`, END `54 -> 55 -> 90`, `-> 0..4`, now the START |
| `<input>` after Select all: `⇤ word` ×2, `⇄ swap`, `⇥ word`, `← char`, `↑ line`, `⤓ end` | `31 -> 26 -> 18`, START `0 -> 5 -> 4 -> 0`, `-> 18..31`, now the END |
| Chrome's address bar, `bravo` of a typed `alpha bravo charlie delta echo`: `⇥ word`, `← char`, `⇄ swap`, `⇤ word`, `→ char`, `⤓ end`, `⤒ start` | `11 -> 19 -> 18`, START `6 -> 0 -> 1`, `-> 18..30`, `-> 0..18`; before the modifier keys, every press left a caret |
| `⇄ swap`, then a long-press on another word in the `<textarea>`, `→ char` | `a new selection in a text field: moving the END again`, `158 -> 159` |
| Chromium 157 `<textarea>`: `⇥ word`, `↓ line`, `⇄ swap`, `⇤ word`, `→ char`, `⤓ end` | `11 -> 19 -> 60`, START `6 -> 0 -> 1`, `-> 60..329` |
| controls: page text in Chrome, the debug target's `TextView` (`→ char`, `← char`, `⇥ word`) | no input session, dragged as before: `17 -> 23 -> 24`; `11 -> 12 -> 11 -> 19` |

Obsidian, the case this was built for, is not on the rig, and the phone has not run it. Below Android 13 the flag bit is
unused (`AccessibilityServiceInfo` defines `0x8000` only from 33), and nothing calls the input method. On the `api30`
profile the build bound, and the debug target's `TextView` went `11 -> 12 -> 11 -> 19` by drags, with no crash.
