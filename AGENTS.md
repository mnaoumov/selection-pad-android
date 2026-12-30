# Selection Pad

**Selection Pad** (repo `selection-pad-android`, application id `dev.mnaoumov.selectionpad`) is an Android app giving **cursor and selection control where no keyboard can reach** — text that is
selectable by touch but *not* editable: a web page in a browser, a read-only view.

Tracked centrally in a private tracker. Six items are closed and hold the history: **the first spike**
(NO-GO — the accessibility selection actions stop at the editable-buffer boundary), **the gesture spike** (GO —
`dispatchGesture` drives the target app's own selection UI, plus the per-app observation matrix),
**The pad build** (the pad itself, built and measured), **the held-pointer fix** (the held pointer, and why a
character step now costs one gesture), **the swap-edge fix** (the swap button, and the one reading of "where
the moving edge is" that both edges now share), and **the paging fix** (page, start and end, driven to the
document's ends on the rig). Read the gesture spike for the mechanism, the pad build for what the pad
does, and the held-pointer fix for everything a continued stroke will and will not tolerate.

Open work is split by shape, one item each in that same store, and named there rather than here:
locating a handle that the aimed-at drop misses; the defects the handset pass of 2026-10-05 found
(two block-step cases, under *Gotchas*, both fixed on the rig: the step into a row of several nodes is confirmed on the phone, and `word →` onto a block's trailing `.` is confirmed there too, with the block step that follows it; the toolbar under a paged handle is fixed and confirmed on the phone, which
found four more under *Page, start and end*: a collapsing top bar read as the document's edge (fixed on the rig, which cannot show the collapse; on the phone, page and end now run to the article's real end, but the collapse did not recur, so the fix's own branch is unexercised; with the omnibox already hidden, a short `⇞ page` scroll still read as the edge there, and now the page must also stop listing that scroll direction, fixed on the rig; on the phone the scroll then ran in full, so the short case did not recur), `start` ending
blind on an image (fixed on the rig; on the phone the move off the image landed on a hidden header button, and the walk now skips controls, which is fixed on the rig and confirmed on the phone; a page step that reaches the top used to land on the image itself, and every page drag now holds and moves off it, fixed on the rig and confirmed on the phone; a `start` from the page's top used to set off Chrome's pull-to-refresh, and now does not swipe at all, which is fixed on the rig and confirmed on the phone), a START handle at the left margin (inside OxygenOS's own edge-gesture strip; the pad now names that instead of failing silently, confirmed on the phone at both margins, and such a press now stops at the first swallowed touch-down, fixed on the rig and confirmed on the phone, which also showed that the strip lets through a grab whose first move is vertical; every zone touch-down now rises past the slop first, and margin steps work on the phone at both margins), and a swipe that can open a heads-up notification (no touch-down lands in another app's window now; fixed on the rig and confirmed on the phone, where the pass also found that a press after a hand scroll can grab at a node's pre-scroll position, which now refuses instead, fixed on the rig and confirmed on the phone); the blind pad on Android 36.0 now names the Chrome flag that fixes it, confirmed on the phone; a
heading's block-wide box taken for its text now refuses instead of aiming, fixed on the rig and confirmed on the phone, under *Gotchas*; the grab that closed the pad through its own
`✕` is fixed on the rig and confirmed on the phone); and Play distribution. The test rig is now a repo asset — see *The test rig* below.

A handle inside a **wrapped** node was on that list and is no longer: the row it needs comes from the
platform's own per-character rectangle, which Chrome does supply for page content once the node has
been asked twice, for every character except the space a line wraps at (read from its neighbour). The gotcha that said otherwise had stood since the first spike and was the costliest
thing in this file; it is rewritten under *Gotchas*, with the measurement.

The boundary rework itself was measured on the rig on 2026-09-23: the long-press seed, the retrace and
both halves of the no-poisoning guard all hold, and the `word ←`-collapses-onto-the-anchor claim that
sat in this file unmeasured turned out to be false. All of it is under *Gotchas* below.

**The application id was `dev.mnaoumov.asc` until 2026-10-30**, and the repo was `android-selection-control`. Log lines quoted below from before that date carry the old id; every command here uses the new one. Internal names (`AscAccessibilityService`, the `ASC` log tag, the `asc_test` AVD, the `ascUpload*` properties) kept their `asc`, because Play binds none of them.

Nothing about this project's plan lives here — this file is build/run mechanics only.

## Filing an issue (for AI agents and humans)

Open issues through the [issue forms](https://github.com/mnaoumov/selection-pad-android/issues/new/choose), not as blank issues.

Filing from the CLI or the API (`gh issue create --body`, or an AI agent filing for you) skips the form, and `gh issue create --template` cannot load an issue form. In that case, open the matching form in [`.github/ISSUE_TEMPLATE/`](https://github.com/mnaoumov/selection-pad-android/tree/HEAD/.github/ISSUE_TEMPLATE), copy every field as a `### <label>` heading in the form's order, and fill in each one. Always state the version you used and your operating system.

## Status

**The app exists as of 2026-09-03** — the repo root is the product (`app/`), and `spike/` remains a
throwaway diagnostic, first for the first spike, then the gesture spike, then the pad build's probes. Nothing under `spike/` is app code and
none of it was promoted; it is kept because it is how every mechanism below was measured, and how the next
one will be.

The two builds are **separate Gradle projects**: `spike/` has its own wrapper and settings, and the root
`settings.gradle.kts` deliberately does not include it.

- **the first spike — NO-GO.** Chrome page text does not support `ACTION_SET_SELECTION`. Page nodes report
 `sel=false edit=false`, `performAction` returns `false`, granularity-with-extend returns `true` and
 moves nothing. Only editable nodes work.
- **the gesture spike — GO.** `dispatchGesture` needs no selection action: a synthesised long-press selects page text
 on the first try, and a synthesised drag moves the resulting handle. Handle positions come from
 `TYPE_VIEW_TEXT_SELECTION_CHANGED` (character offsets plus the event source's screen bounds) combined
 with the node tree — **no screenshot analysis required**. Measured 20/20 on the full loop.
- **The gesture half generalises; the observation half does not.** The long-press selected text on all six
 tested surfaces that have text selection (Chrome, Obsidian editing and reading, Keep, Docs, Gecko via
 Tor). But **Google Docs fires no selection event at all** while reporting `textSelectionStart/End` on its
 node — the exact opposite of Chrome — so both rungs must be implemented. Sheets selects *cells*, not
 text. Full matrix in `the gesture spike's notes`.
- **Distribution is the open problem, and Play is the answer to it.** The gesture spike read a missing
 enable toggle on OxygenOS 16 as ECM blocking a sideloaded service. That was the accessibility-button
 flag's `INVISIBLE_TOGGLE` page: since the flag was removed, an `adb install` gets the switch
 (measured 2026-11-11, *Run the app*). Play policy
 itself is not the obstacle the first spike assumed — it "permits the use of the AccessibilityService API across a
 wide range of applications", with a declaration-and-disclosure lane for apps that are not
 `isAccessibilityTool`. See `the gesture spike's notes` for the policy read and the precedent.

## The intended product (decided 2026-08-30)

An **always-on selection pad** — cursor buttons that extend the selection the way a desktop keyboard does
(`Shift+Right`, `Ctrl+Shift+Right`, `Ctrl+Shift+PageDown`, `Ctrl+Shift+End`, and the Left / PageUp / Home
mirrors). It is a **closed loop**: each press reads the current selection, moves it one step, reads again.

**The pad is an accessibility overlay, NOT an `InputMethodService`** — an IME only appears when an editable
field has focus, so it could never show over a browser page. The overlay is a `TYPE_ACCESSIBILITY_OVERLAY`
window added with `WindowManager.addView`, which needs no `SYSTEM_ALERT_WINDOW`, so the pad itself
needs no permission. (the gesture spike named `attachAccessibilityOverlayToDisplay` for this; that API does not work from
an ordinary app — see the overlay section below.) **Measured 2026-09-02: a finger press reaches its buttons,
and its presence does not perturb the selection loop at all.**

**The granularity risk is answered (2026-09-02) — see `the pad build's notes` for the measurement.** Chrome hands
over both granularities for free, split by direction of travel: **growing** the selection moves it a whole
word at a time, **shrinking** it moves one character at a time. Neither needs a character of text read. The
open part is now handle *location* outside Chrome: Obsidian's block-width node bounds put the derived
handle nowhere near the real one, and the loop cannot close there.

## Why an AccessibilityService and not a keyboard

An `InputMethodService` reaches its target through `InputConnection`, which exists **only** where an
editable field has focus. A browser page has none, so no IME is ever invoked there — which is why every
existing solution (Gboard's editing pad, SwiftKey, CleverKeys, Hacker's Keyboard) stops at the same
boundary.

The first spike showed `AccessibilityService`'s *selection actions* stop at that **same** boundary. The gesture spike showed
`dispatchGesture` does not: it drives the target app's own selection UI, so the reach becomes "anywhere
the user can already select by touch" rather than "anywhere there is an editable buffer".

## Gotchas that will mislead you if you do not know them

**`getActionList` lies, and so does a `true` return.** Native read-only `TextView`s in
`com.android.settings` advertise `ACTION_SET_SELECTION`, and `performAction` on them **returns `true`** —
while producing no selection at all (`textSelectionStart/End` stays `-1..-1`, nothing on screen). Never
treat an advertised action, or a `true` return, as evidence that anything happened.

**`refreshWithExtraData(EXTRA_DATA_TEXT_CHARACTER_LOCATION_KEY)` on page content is a request to LOAD,
not a query that lies — and that is the single most expensive mistake recorded in this file.** From the
first spike onwards it was written down as "it lies": it returns `true` with a correctly-sized array in
which every `RectF` is just the whole node's bounds, against a control (Chrome's own editable omnibox)
that returns real per-character rects. Every word of that is true of the **first** call. What nobody had
done was ask twice. The first request is what makes Chrome compute the node's inline text boxes;
**a later request on the same node returns real per-character rectangles**, each carrying its own line's
bottom — which is the ROW that a wrapped node's bounds cannot supply and the whole of the wrapped-handle
defect.

Measured on the rig 2026-09-23, against the three-line 81-character paragraph of the `ERR_INVALID_URL`
page, Chrome force-stopped first so nothing was warm:

```
press 1  locate: per-character rects are the node's own bounds here — the platform is not answering
press 2  locate: a measured rect gave the END handle its own row — caret=320.0 lineBottom=863.0 charPx=8.0
```

**80 ms apart**, same selection, nothing else touched — and 863 is the third line's bottom, not the
node's. Dragging the handle at that x with the row it derived grew the selection `new` → `new web`,
on the third line of a wrapped paragraph, which is the thing this project had concluded was impossible.

So the rule is: **ask once to make it measure, ask again to be answered.** `HandleLocator.primeCharacterRects`
does the first ask on the selection ANNOUNCEMENT rather than on the press, which buys the gap for free —
a human takes hundreds of milliseconds to reach a button — and `characterGeometry` deliberately does not
memoise a refusal, so the press that follows re-asks instead of being handed the primer's null.

**The primer fires on every NON-EMPTY selection, not only a wrapped one.** It was first gated on a box
measured to wrap, and a one-line node paid for that on its first press, sized by the node's average
instead of the glyph it crosses. Measured 2026-09-24 on the rig, Chrome force-stopped both times, the
same long-press on `Google` on `chrome://version` and one `char →`:

| primer | the press's ask | reach | time |
|---|---|---|---|
| wrapped nodes only | refused (the node's own box) | 15.54 px, the average | 1100 ms |
| every non-empty selection | answered | 12.0 px, the space it crossed | 639 ms |

Both landed on 7 in one gesture, because a space is forgiving; the reach is the difference that matters
on a narrow glyph. A caret is excluded on purpose: an editable field announces one on every keystroke
and the pad never steps a caret. On a `TextView`, which answers on the first ask, the prime is not
wasted for a rightward press: the success is memoised on that announcement and the press reads it.

**It also fires when a press ENDS, because the announcements a press causes arrive while it is busy,
where nothing primes.** A grow that carries the edge into a new node therefore used to leave that node
unasked, and the next press was cold. Measured 2026-09-24 on `ERR_INVALID_URL`, Chrome force-stopped:
a `word →` from `terms` into the wrapped paragraph, then a `char ←` 3 s later. Before, that press was
refused and grabbed under the third line (y 891); after, it read `lineBottom=767` and grabbed at y 795
on the first.

**A second trap sits on top of it: do not cache the "no".** The rung memoises per announcement so a step
pays one IPC rather than two, and the first version cached the refusal too. That is invisible and total:
the second press on an unchanged selection returned the memo without asking, so the answer Chrome was by
then ready to give could never arrive, and the whole thing read as a permanent refusal. Only a successful
answer is cached now.

**On a cold Chromium 157 the second ask can be refused too, so a press whose caret is refused asks
again before it aims.** Measured 2026-10-13 on the rig, Chromium r1709360 force-stopped before each run,
a served page of one-line `<p>` rows (`padding-top: 300px`), long-press `delta` on row 003, then `→ char`
about 2 s later. In 3 runs of 6 the primer's ask and the press's ask were both refused. The END was then
placed by the `<p>`'s block-wide box, caret 688 against glyphs ending at 502, and grabbed at x 706,
inside the 60 px right edge zone. It missed and ended `HandleLost`. The toolbar was up, but it was
pushed in from the right edge (`130..688`), so the END's ceiling was dropped. Unpushed, that ceiling would have
been 786 anyway, above the average. Now `perform` checks the moving caret on a Blink node, and when the platform
refuses it, re-asks every 100 ms for up to 1 s (`awaitCaretMeasured`), once per announcement. After
the change, 6 cold runs of 6 went `33 -> 1 -> 33`, then `⇥ word` `33 -> 4`. 2 of the 6 needed the wait,
and both were answered on the first re-ask, 100 ms in. Chrome 143 needed it once in 2 runs, and the
debug target's `TextView` never asks (`11 -> 12 -> 11`, `11 -> 19`). With the refusal marker, the wait
runs its whole second and the average's miss remains. Nothing on that row can rule it out.

**A third trap: the whitespace a line WRAPS at has no box, and Chrome answers for it with the node's
own bounds however often it is asked.** Loaded or not, that one index never becomes honest, and a word
grow parks the end edge on exactly that index whenever the word ends a line. Measured 2026-09-24 on the
rig against one 259-character, seven-line paragraph (a plain `<p>` served over `adb reverse`), Chrome
force-stopped before each run, the primer's ask plus two presses 3 s apart:

| selection | the index asked | answered? |
|---|---|---|
| `reader`, line 1 | 12, a space inside the line | yes, on the second ask |
| `selecting`, line 2 | 53, a space inside the line | yes, on the second ask |
| `missing`, line 7 | 243, a space inside the line | yes, on the second ask |
| `phrase`, end of line 2 | 62, the space line 2 wraps at | **never** |

The same refusal came back for the paragraph cut to 80 and to 160 characters, as a bare `<div>`, as
bare body text, and as a text run beside an `<em>`, so length and structure are ruled out. The
`ERR_INVALID_URL` control answered on the second ask in the same sitting. The caret has a character on
each side, so `characterGeometry` now asks the other one when the first is refused. For offset 62 that
is index 61, read from its right edge. The press then logs
`index 62 has no box of its own — the caret was read from 61` and aims at the handle Chrome actually
draws: (602, 1075) against a handle drawn at about (605, 1075).

**A step whose next character is on another row has to change row, not reach sideways.** A rightward
reach from the end of a line has nothing to enter, and `word →` from `small` at the end of line 1 ended
`HandleLost` three presses in three. `SelectionDriver.crossRowDelta` reads the carets of the current and
the destination offset from the same rectangles; when their bottoms differ, the handle travels to the
other row's caret. That applies to every step: the grow, the held first travel, and the walk-back and
held corrections, which is the mirror case of a shrink from a line's first word. Measured 2026-09-24 on
the rig, the same paragraph served lower down (`padding-top: 300px`) so the toolbar stays above:

| press | before | after |
|---|---|---|
| `word →` from `23..28` (`small`, end of line 1) | `HandleLost` | `28 -> 40`, the end of `frustration` on line 2 |
| `char →` from 28 | not measured | `28 -> 29`, 1 gesture |
| `char ←` from 29 | not measured | `29 -> 28`, 1 gesture, back up to line 1 |
| `word ←` from 29 | not measured | `29 -> 28`, 1 gesture |

**Chrome's grow is CHARACTER-granular across a row change.** One drag aimed 18 px into line 2 landed on
32, inside `frustration` (29..40), and even a drag aimed at line 2's own caret landed on 31. So a word
grow across a wrap is two stages (`changeRowThenGrow`): change row, walk a same-row shrink back onto the
row's first character, which is exact, then grow along the row from there as from any boundary. That
first character is recorded as a boundary only when the character between the rows has no box of its
own (`HandleLocator.hasOwnBox`), i.e. the line wraps at a space. No grow that changed row goes through
`recordBoundary`: the first version did, and 32, 34 and 35 went into the set.

**On Chrome the row change is two moves, never one diagonal line.** A grow goes straight down (or up)
onto the other row at the handle's column, then along that row onto the caret. A shrink goes along its
own row first, then onto the other row. A straight line from a line's last caret to the next line's
first sweeps back along the first line before it leaves it. Once it passes the anchor's column, Chrome
stops following the drag. Measured 2026-10-13 on the rig, Chrome 143, a served `As source code is text,
editors have features for it.` that wraps after `features`. Long-press `features` (`37..45`), then
`→ char`. The grab from (678, 887) to (50, 925) landed on `37..40`, and six held pushes along line 2
announced nothing: `Moved(45, 40)` in 8 gestures, 2 runs of 2. A hand drag on the same line
(`input motionevent`) also left `37..40`. A hand drag straight down and then left landed on `37..46`.
Going down first grows the edge to the other row's end, `37..53`. The slide back along that row is a
shrink, which is character-granular. `heldCharacterStep` holds the pointer between the two moves on
Blink, and so does `changeRowThenGrow` (`overTheWrapThenLift`), which then lifts. A `TextView` keeps the
one line. After the change, Chrome force-stopped before each run:

| presses | result |
|---|---|
| `→ char`, `← char`, `→ char`, `← char` from `features`, 2 runs | `45 -> 46 -> 45`, 2 gestures each, 0.85-1.09 s |
| `⇄ swap` on `for` (`46..49`), then `← char`, `→ char`, `← char`, 2 runs | `46 -> 45 -> 46 -> 45` on the START, 2 gestures each |
| `⇥ word` from `features` | the row change landed on 46 (before: `40..40`, `HandleLost`); the grow on from there is the margin defect below |
| `→ char`, `← char`, `→ char` from the caption's `are` (`14..17`), line 2 at x 110 | `17 -> 18 -> 17 -> 18`, 2-3 gestures |
| `⇥ word` ×2, `← char`, `⇤ word` from `are`, 2 runs | `17 -> 23` (`often`), `23 -> 32` (`included`), `32 -> 31`, `31 -> 24` |
| controls: one-line rows, `→ char`, `← char`, `⇥ word`; the debug target's `TextView` from `bravo` | `20 -> 1 -> 20`, `20 -> 4`; `11 -> 12 -> 11`, `11 -> 19` |

The grow from line 2's first caret of the `features` paragraph now works too. The END handle there
is at x 50, inside the rig's 60 px left gesture zone, and Chrome holds an edge on a word's start, so the
grab is silent. That silence used to be read as a swallowed touch-down. The press now checks the
toolbar instead (*A silent zone touch-down is answered when the toolbar went down*, under the edge-zone
entries below): `→ char` from 46 goes `46 -> 47`, and `⇥ word` from `features` goes `45 -> 49`.

**The phone confirms the two-move row change (2026-10-14, OnePlus 15, Chrome 154.0.8037.127).** Chrome
announced selections the old way (`seeded from a fresh selection`), so the extended-selection trial was
not active. The page was served with `body{margin:0 40px; padding-top:300px; font:20px sans-serif}`, so
every line starts at x 140, outside OxygenOS's 84 px strip. `As source code is text, editors have
features for it.` wraps after `editors`, and the next paragraph wraps after `shown`. Chrome was
force-stopped before each run. Long-press the line's last word, then:

| press | result |
|---|---|
| `→ char` from `editors` (`24..31`), 3 runs of 3 | `wrap: first move to (1098.5, 1600.0) -> 24..53` (straight down, the other row's end), then along it to `24..32`, `Moved(31, 32)` in 2 gestures and 0.96-1.12 s |
| `← char` back | first move along line 2's row (`24..53`), then up onto line 1, `Moved(32, 31)` in 2 gestures and 0.82-0.86 s |
| `⇥ word` from 31 | row change to 32, grow try 1 silent, try 2 onto 36 (the end of `have`), 4 gestures, 1.57-1.60 s |
| the same from `shown` (`23..28`), 1 run | `28 -> 29 -> 28`, 2 gestures each; `⇥ word` `28 -> 33` (the end of `here`) |

The screenshot after `⇥ word` showed `editors have` selected.

**The grow escalation stops at the screen's edge.** Each reach is clamped to the screen, and the press
ends once the previous reach was already off it. Measured `word →` from the end of a paragraph's last
line: six tries, the last clamped to x 719, instead of the escalation running on to a 360 px reach.

**So does the walk-back's, and every dispatched point is clamped under both.** `StrokeDescription`
THROWS on a path with negative bounds (`Path bounds must not be negative`), and the throw kills the
process: the pad vanishes mid-press and the system restarts the service a second later. Measured
2026-09-24 on the rig: a walk back from 64 to 63 at the start of a line escalated leftward from a handle
at x 84, and its seventh try aimed below 0. `walkBackTo` now stops once its previous reach was already
off the screen, and `AscAccessibilityService.onScreen` clamps every point a stroke visits, the slop
detours and `HeldPointer`'s links included, so no caller's arithmetic can take the service down again.

**The lie is DETECTABLE, and that is what makes the priming safe.** A rectangle that is both as wide and
as tall as the node it came from is the node's bounds repeated, and a rectangle that is genuinely one
character is smaller than its node by whole characters *and* whole lines — nothing real sits in between.
So the rung *asks*, *checks*, and falls through when the answer is the box; the worst case is one wasted
round trip, and the primer throws its answer away by design.

**Descending the node tree for something finer than the paragraph does NOT work on Chrome — measured,
and it is the rung that stays unproven.** A wrapped Chrome text node is a **leaf**: `childCount` is 0 on
an 81-character three-line paragraph and on a 55-character one on `chrome://version`, so there is no
per-line or per-word child to interpolate across. `HandleLocator.lineNodeGeometry` is that rung and it
reports the negative itself (`the wrapped source is a leaf (81 chars) — the tree has nothing finer`); it
is kept for the surfaces whose trees are not Chrome's, with the caveat that **its success path has never
once fired on a measured surface**, so it is a guarded fallback rather than something proven.

**And `uiautomator dump` is NOT how to answer that question.** The dump shows Chrome's paragraphs as
leaves — and it also never listed the 7-character node that a selection inside one of them announced as
its source, so the two disagree in the direction that matters. Only a walk of the live
`AccessibilityNodeInfo` says what the service can see.

**Asking it for rectangles is not reading text.** It is asked with indices and answers with `RectF`s, so
it has the same standing as `text?.length` — a measurement of the glyphs, never a look at them. Worth
saying out loud, because the name sits close enough to the trust property to read as a breach.

**A selection event is a change notification, not a state query.** `TYPE_VIEW_TEXT_SELECTION_CHANGED` only
fires when the range CHANGES — re-selecting the same word is silent — and nothing lets you *ask* what is
currently selected, because `textSelectionStart/End` stays `-1` on page nodes. Track it from the stream.

**A newer Chrome announces a page selection from the frame's ROOT, with `-1..-1`, and the range is on
that root's `AccessibilityNodeInfo.getSelection()`.** This is Chromium's `AccessibilityExtendedSelection`
feature. In 154 it is off in the code and switched on by a server-side trial, which is how the handset's
Chrome 154.0.8037.59 got it on 2026-09-30. On Chromium's `main` it is on by default. The event's source
is the whole `WebView` (`srcLen=0`) and no page node reports a range, so to the old reader every press
was "the pad cannot see a selection". The root's `Selection` holds an anchor and a focus, each a node and an
offset. androidx records whether each offset counts characters or children in two
`...SELECTION_START/END_OFFSET_TYPE` extras. `SelectionObserver.extendedRange` reads them and rewrites the
range into the shape the old event had: the focus node as the source, `anchor..focus` when the anchor is
in that node and `0..focus` when it is not. So nothing downstream changed. `getSelection` is a **36.1** API
(`SDK_INT_FULL`), so the app compiles against 36.1. On a 36.0 device Chrome sends the root event and can
attach no range at all. Measured 2026-10-01 on the rig (API 37) with Chromium snapshot r1709360
(`AndroidDesktop_x64`'s `ChromePublic.apk`): `main`'s build said "cannot see a selection" on every press.
The fix seeded `bravo` at `14..19` and stepped char, word, wrapped-line and START-edge presses. The press
results were the rig's Chrome 143's to the gesture, on the same page and the same sequence.

**The handset IS that 36.0 device, so the pad is blind there while the trial is on.** Measured 2026-10-05
on the OnePlus 15 (`ro.build.version.sdk_full` 36.0, Chrome 154.0.8037.92), with a temporary probe on the
root announcement. The `WebView` root's extras carry the two `...OFFSET_TYPE` keys (0 or 1) and nothing
else about the selection: no anchor, no focus, no offset. Every press said "the pad cannot see a
selection" while Chrome showed one. **`chrome://flags#enable-accessibility-extended-selection` set to
Disabled**, followed by a relaunch, turns the old announcement back on, and every handset measurement
below was taken that way. The flag was put back to Default afterwards. Until the phone gets 36.1, that
flag is the only way the pad works there. (By 2026-12-04 the phone runs Android 37, under *The browser-named hint* below.)

**So the pad names the flag instead of saying "re-select".** `SelectionObserver.chromeHidesSelection` is
set by a `-1..-1` announcement from a Blink frame root (class `android.webkit.WebView`) that yields no
range below 36.1. A press then walks the tree once more (the node rung), and when the toolbar shows a
selection the status line reads `<browser> hides the selected text from Selection Pad — tap here to fix it`.
The check is about the Chromium engine, so it fires in Brave, Edge and the rest too, and until 2026-11-27 the
line said `Chrome` in all of them, with no steps: a tester in Brave read that as wrong browser detection. The
browser is named by the app label of the announcement's package (`<queries>` for web links makes it visible),
else `This browser`. A tap on the line opens `FlagHelpActivity`: why, in plain words, then the steps (open the
flags page, search `extended selection`, set "Accessibility Extended Selection" to Disabled, Relaunch), a
button that copies the flags address and one that opens the browser. The pad steps aside while it is in front.
The flags address comes from `BrowserFlags`. Only `chrome://flags` has been opened on a device with this flag
on it. `brave://flags`, `edge://flags` and the rest are the browsers' documented addresses, not measured here,
and the screen says what to do when the setting is not there. A browser not in the table gets "its flags page".
The screen ran on the rig on 2026-12-02, in the entry after the marker file below, but not yet on the phone.
No other rung exists on 36.0: `getSelection` and `ACTION_SET_EXTENDED_SELECTION` are both 36.1, and no
page node reports `textSelectionStart/End`. A tap that clears the selection is announced from the root the
same way, so the message is gated on the toolbar, which a cleared selection takes down.

**The rig reproduces it with a debug marker file.** On a debuggable build,
`adb shell run-as dev.mnaoumov.selectionpad touch files/force-no-extended-selection`, then `rig.ps1 rebind`, makes
the service treat the platform as below 36.1 (it logs `debug: treating the platform as below 36.1`); `rm`
it and rebind to undo. Measured 2026-10-05 on the rig with Chromium r1709360: with the marker, a long-press
on `bravo` logged `selection announced from Chrome's frame root, and below 36.1 nothing carries its range`,
and the press logged `node rung: no page node reports a range either`, on four presses over three
long-presses; the screenshot showed the flag message. Without it, the same page stepped `19 -> 20 -> 21`
exactly. A run straight after a reinstall announced nothing at all and got the old "re-select" message,
which is the pre-existing no-event case, not this one.

**The browser-named hint and its help screen work on the rig (2026-12-02, the marker file on, a served page of one-line rows,
`has` long-pressed, then `→ char`).** The rig's Chrome is 145 now. Its flag is off by default, so it was set to Enabled
to reproduce the hidden selection. With the flag at Default and the marker on, the same press just went `11 -> 12`.

| check | result |
|---|---|
| status line, Chromium 157 and Chrome 145 | `Chromium hides …` and `Chrome hides the selected text from Selection Pad — tap here to fix it`, so `<queries>` is enough to read the label; all of it in 4 lines, with the pad docked at the bottom, and on Chrome at the top too |
| tap on it | `FlagHelpActivity`, no pad on screen (`aside: hiding the pad for the flag help screen`), the why, the five steps, `chrome://flags` and three buttons |
| `Copy chrome://flags` | the toast, and a paste in Chromium's address bar gave `chrome://flags` |
| `Open Chromium`, `Open Chrome` | that browser in front and the pad back |
| tap on `select some text first`, `moving the start` (straight after the hint) and `Selection Pad` | nothing |
| the steps followed on Chrome 145: Disabled, Relaunch, select again, `→ char` | `11 -> 12`, 1 gesture |

**Chrome's Relaunch button is at the bottom of the flags page, under the docked pad, and the minimised `▲ pad` handle covers
about half of it.** So step 4 used to be impossible to follow with the pad at the bottom. It now says to tap "to top" on the pad
first (`BrowserFlags.MOVE_PAD_CAPTION`, which `Pad.edgeLabel` shares). It says so only there, because a pad at the top covers
the address bar and the flags search box.

**On the phone the hint can no longer be reached, and Chrome's flags page has no flag left to switch (2026-12-04, OnePlus 15).**
The phone now runs Android 37 (`ro.build.version.sdk_full` 37.0), so Chrome's selection comes through `getSelection` and
`chromeHidesSelection` never fires there. The Play build (0.4, which carries the hint) is not debuggable, so the
`force-no-extended-selection` marker cannot stand in. Chrome is 158.0.8127.107 and WebView 158.0.8127.46. `chrome://flags`
opens, and a search for `extended selection` reads "No matching experiments" on both the Available and Unavailable tabs, as
Chromium's source says for 158. No other Chromium browser is installed (no Brave or Edge), so `brave://flags` and
`edge://flags` are still unmeasured. With no flag to change, the Relaunch bar never shows, so the pad's cover of it was not
checked on the phone. The removal itself is tracked on its own.

**So a browser at Chromium 158 or newer gets the reason, not the steps (2026-12-05).** `BrowserFlags.installedMajor`
reads the browser's `versionName`, but only for packages that number their releases by Chromium (Chrome and its
channels, `org.chromium.chrome`, Edge, Kiwi). Brave, Vivaldi, Opera and Samsung Internet number their own releases,
so they keep the steps and the "if the setting is not there" note. At 158 or newer the status line ends `see why`,
and `FlagHelpActivity` explains that the setting is gone, with no buttons. The launcher's how-to, which shows only
below 36.1, gives no browser warning at all at 158 or newer since 2026-12-06, because the pad reads such a selection
itself (the next entry). A debuggable build takes the version from
`files/force-browser-version` (e.g. `158.0.8127.107`), so the rig's Chromium 157 can stand in. Measured 2026-12-05 on
the rig, Chromium 157 with `force-no-extended-selection`, long-press `Authors` on `chrome://version`, then `→ char`:
with the marker at 158 the line read `Chromium hides … tap here to see why` and the tap opened the reason alone;
without it the same press logged `a browser at Chromium 157` and the tap opened the five steps. The how-to's new text
was not seen, because the rig is above 36.1.

**Chromium 158 still leaks the page selection through accessibility focus and a character traversal.**
`WebContentsAccessibilityImpl.updateMovementAtGranularityFromSelection` (158) seeds its granularity index from
`getSelectionAsTextOffsetsForNode`, which resolves the page selection into the accessibility-focused node, editable or
not. With the spike on WebView 158.0.8127.46 (`WebViewTargetActivity`, `alpha` long-pressed on a row, `12..17`):
`focus` on that row, then `gran <i> 1 true true` traversed `17..18` and `gran <i> 1 true false` `16..17`. A row
without the selection traversed `0..1` and `27..28` (its length), so the two directions agree only on the node that
holds the endpoint. Re-focusing resets the index. Page text nodes never report `textSelectionStart/End`
(`PopulateAccessibilityNodeInfoSelection` sets it for text fields only), and the root's extras hold only the two
offset types.

**So below 36.1 the pad reads a hidden page selection that way (`HiddenSelectionProbe`, 2026-12-06).** Chromium 158's
source (`WebContentsAccessibilityImpl.java`, `web_contents_accessibility_base.cc`) says what it gives and what it
does not. The traversal is seeded only from the selection's FOCUS. A node holding only the anchor is seeded with
nothing, like any other node, and the anchor offset goes into `mSelectionStartIndex`, which no event carries. The move
changes no selection, because `setSelection` acts only on a focused editable node. Chrome's handle drag makes the
dragged handle the focus (`SelectBetweenCoordinates(base = the fixed handle, extent = the dragged one)`), so after a
press the focus is the edge the pad moved. How it is built:

- **The probe.** For each candidate node, it gives the node accessibility focus and moves forward one character. A
  start past 0 is the focus. A start at 0 is a focus at 0 only if a backward move from a fresh focus has nothing to
  cross. A node that sends nothing forward holds the focus at its end. Re-focusing the node that already has focus
  does nothing, and focusing back the node that last had it "restores" the old index. So a node focused last time is
  first passed over by focusing its parent. Focus is cleared at the end, so no focus box is left on the page.
  `ProbeVerdictTest` holds the reading.
- **The candidates.** First the node the focus was last found in, then the on-screen Blink text leaves, nearest
  first to the last point a stroke visited (within 3 s), else to the toolbar. At most 12 are tried.
- **When it runs.** At the start of a press whose last announcement was hidden. Mid-press, too: every hidden
  announcement goes to the probe instead of becoming the root's empty snapshot. While the selection is being read
  this way (`SelectionObserver.hiddenMode`), `awaitChange` asks for a probe as soon as a gesture ends, because
  Chromium announces a hidden move from the root up to 300 ms later. Before that change, a held word walk read its
  pushes as silent and stopped on 24 inside `here`. An unchanged focus makes no new snapshot, so a push that moved
  nothing reads as silent. The waits (`awaitChange`, `awaitQuiet`, `awaitAnnouncement`) go on while a probe runs.
- **The reading's shape.** `anchor..focus` when the anchor is known to be in the focus node, else `0..focus`: the old
  event's two shapes, so nothing downstream changed. With no selection toolbar up, a reading the user made is a
  caret (`focus..focus`): a tap leaves the focus where it was tapped, and a range always has its toolbar.
- **The anchor and the edge** (`SelectionDriver.noteHiddenSelection`). The toolbar's centre is the selection's, so
  in a one-line node the anchor's caret mirrors the focus's about it. `HandleLocator.caretNearest` takes the caret
  within 10 dp of that point. A focus caret more than 8 dp left of the centre is the START. With the anchor known, the
  reading is judged fresh against the last hidden reading, like an announcement (both edges moved means a long-press,
  and both edges are seeded). The edge is then set from the focus, because a hand drag of the START after a long-press
  reads as one new selection. After `⇄ swap` the old moving edge becomes the probe's anchor
  (`SelectionObserver.keepHiddenAnchor`). The focus caret is asked for every 100 ms for up to 1 s first, because a cold
  WebView refused both asks once.

Measured 2026-12-06 on the rig with `force-no-extended-selection`, `WebViewTargetActivity` (WebView 158.0.8127.46),
long-press `bravo` on a row (`18..23`), the app force-stopped before most runs. Sequence: `→ char`, `← char`,
`⇄ swap`, `← char`, `→ char`, `⇤ word`, `⇄ swap`, `⇥ word`, `↓ line`, `← char`.

| run | result |
|---|---|
| without the marker (the control) | `23 -> 24 -> 23`, START `18 -> 17 -> 18`, `18 -> 12`, END `23 -> 28`, `↓ line` onto the next row's 28, then `28 -> 27` |
| with the marker, 3 runs | identical, press for press; the first probe tried 2-3 nodes in 64-371 ms, later ones 1 node in 8-80 ms; char steps took 1 gesture and 0.6-1.1 s |
| long-press, a hand drag of the START onto `alpha`, then `← char`, `→ char`, `⇄ swap`, `→ char`, `← char` | `its focus is the START at 12, its anchor at 23`; START `12 -> 11 -> 12`, END `23 -> 24 -> 23` |
| long-press `here` (the row's end), `→ char` ×2, `← char` ×2, `⇥ word` | `28 -> 1` into the next row, `1 -> 2 -> 1`, `1 -> 28` back, `28 -> 4` |
| a long-press on a space (a caret), then `→ char` | `no selection toolbar is up, so the focus at 11 is a caret`, then the pad cannot see a selection; nothing touched |
| Chromium 157 (`org.chromium.chrome`), a served page of 80 rows, `→ char`, `← char`, `⇟ page` ×2, `← char`, `→ char`, `⇞ page` | `23 -> 24 -> 23`, one band each page (`scrolled 706 of 718`), `23 -> 22 -> 23`, `⇞ page` back a band |
| control: the debug target's `TextView` | `11 -> 12 -> 11`, `11 -> 19` |

No focus box was drawn, nothing scrolled, and a later long-press drew a selection as usual. Long-presses once stopped
selecting after the spike's probing; with these probes that did not happen in about a dozen long-presses. A focus
on a node's offset 0, which a block step lands on mid-press, is sometimes not found ("no node holds it"). The driver
then works from the previous reading, as it does from an empty `0..0` announcement, and the block steps above came out
right. No phone below 36.1 has run any of this: the OnePlus 15 runs Android 37 now.

**A real platform below 36.1 confirms the probe, with no marker (2026-12-06, the `api35` rig profile, API 35, WebView
158.0.8127.0 from the Chromium snapshot at position 1727419, just before the 158 branch point).** Every announcement
came from the `android.webkit.WebView` root with `srcLen=0`, and the probe read the focus there, as the marker had
made API 37 do. It also showed that the anchor's mirror cannot use a toolbar pushed in from a screen side. API 35's
four-item toolbar is 558 px wide on the 720 px screen and is held 16 dp from each side, so it centres on the selection
only for a selection centred between about x 327 and 393. A long-press on `bravo` (`18..23`) put it at `130..688`,
centred at 409 against the selection's 423. The mirror then placed the anchor on 16, two characters out. The first
`← char` after `⇄ swap` carried the START from 18 to 15 while the pad said it moved one. A long-press on `has` near
the left margin put it at `32..590`, and the END at 11 read as the START (`→ char` moved the END while the pad said
the START). So a toolbar with a side within 24 dp of the screen's (`HandleLocator.BOUND_SLACK_DP`) places no anchor,
and pushed from the left it gives no START verdict (`SelectionDriver.noteHiddenSelection`). The anchor was then not
known, a swap refused with "can't see the start", and the moving edge still stepped (the WORD move in the entry after
the table now places it). A swap with the anchor not known
used to keep the END's own offset as the anchor, so a second swap read `23..24` and the `⇥ word` after it ended
`HandleLost`. The swap now keeps an edge as the anchor only where it was known. Measured with the fixes,
`WebViewTargetActivity` and the WebView shell (`SystemWebViewShell.apk`) on a served page of 80 rows:

| case | result |
|---|---|
| long-press `bravo` (pushed toolbar): `→ char`, `← char`, `⇄ swap`, `← char`, `⇄ swap`, `⇥ word`, `↓ line`, `← char` | `23 -> 24 -> 23`; the START refused (`not in the announcing node`), 0 gestures; back on the END, `23 -> 24` (the next word's start, with no known end), `↓ line` onto the next row's 24, `24 -> 23` |
| long-press `bravo`, a hand drag of the START onto `alpha` (`12..23`, toolbar centred at 373, not pushed), then `← char`, `→ char`, `⇄ swap`, `→ char`, `← char` | `its focus is the START at 12, its anchor at 23`; START `12 -> 11 -> 12`, END `23 -> 24 -> 23`, 1 gesture each |
| long-press `has` (toolbar pushed from the left), `→ char`, `← char` | the END at 11, `11 -> 12 -> 11` |
| a tap (a caret), then `→ char` | `no selection toolbar is up, so the focus at 14 is a caret`, nothing touched |
| the shell, long-press `bravo` on row 003, `→ char`, `← char`, `⇟ page` x2, `← char`, `→ char`, `⇞ page` | `23 -> 24 -> 23`, one band each page, `23 -> 22 -> 23`, `⇞ page` a band back up |

The Chromium 158 app itself (`ChromePublic.apk` from the same snapshot) could not be measured there. On that guest it
drew its page black, aborted at start with `--disable-gpu` ("GPU acceleration is required"), and aborted with Vulkan
switched off. The WebView shell runs the same Blink and accessibility code.

**So with a pushed toolbar the anchor comes from a WORD move instead (`HiddenSelectionProbe.wordStartBefore`,
2026-12-06).** Chromium 158's source shows that no event carries the anchor. `updateMovementAtGranularityFromSelection`
puts it in `mSelectionStartIndex`, and `finishGranularityMove` passes that only to `setSelection`, which acts on an
editable node alone. But a long-press selects one word, so its focus, the END, is that word's end, and its anchor is the
word's start. After the probe has found the focus, the node is focused afresh and moved back one WORD. When the word
it crosses ends exactly at the focus, its start is the anchor. A focus inside a word, or after a space, crosses a word
that ends elsewhere, and then nothing is read. The candidate is used only when the toolbar is pushed, the focus is the
END, the start's caret is measured on the focus's row, and the selection's centre is on the far side of the toolbar's
centre (`PushedToolbarFit`). An unpushed toolbar still places the anchor by the mirror. The word move took 33-131 ms.

**A swap pressed before any step used to be undone.** The hidden selection is read on the first press after it is made,
and that reading set the edge from its focus, the END. So `⇄ swap`, then `← char`, moved the END. A swap now reads an
unread hidden selection first, after the same wait for a late announcement that a step makes. On a page just opened,
the long-press was announced only after the swap (`announcement: waited 754ms`).

Measured 2026-12-06 on the `api35` rig profile, no marker, `WebViewTargetActivity` (WebView 158.0.8127.0), a tap to
clear before each long-press:

| case | result |
|---|---|
| long-press `bravo` (`18..23`, toolbar `130..688`): `→ char`, `← char`, `⇄ swap`, `← char`, `→ char` | `crossed 18..23 ... its start is 18`, the toolbar fits, `its anchor at 18`; `23 -> 24 -> 23`, then the START `18 -> 17 -> 18`, 1 gesture each |
| long-press `has` (`8..11`, toolbar `32..590`, pushed from the left), `⇄ swap` first, then `← char`, `→ char`, `← char`, on a page just opened | the START `8 -> 7 -> 8 -> 7`, 1 gesture each |
| long-press `has` on another row, `⇄ swap`, `← char`, `⇤ word`, `→ char` | the START `8 -> 7`, `7 -> 4` (`002`'s start), `4 -> 5` |
| long-press `here` (`24..28`, the row's end), `⇄ swap`, `← char`, `⇤ word`, `⇄ swap`, `→ char`, `← char` | the START `24 -> 23 -> 18`; the END `28 -> 1` into the next row, then back to 28 |
| long-press `bravo`, `⇄ swap`, `← char`, `→ char`, `⇄ swap`, `⇥ word` | the START `18 -> 17 -> 18`; the END `23 -> 28` |
| long-press `bravo`, then the START dragged by hand onto `alpha` (toolbar centred at 373, not pushed): `← char`, `→ char`, `⇄ swap`, `→ char`, `← char` | the word move read nothing (`crossed 8..11, no word ends at the focus`), the mirror placed the anchor at 23 as before; START `12 -> 11 -> 12`, END `23 -> 24 -> 23` |
| long-press `bravo`, then the END dragged by hand onto `here`'s end (`18..28`), `⇄ swap`, `← char`, `→ char` | read as a long-press of `here`: anchor 24, truly 18. Each START press grabbed at caret 24, inside the selection, where no handle is, and ended `Moved(24, 24)` (7 gestures) or after 5 silent grows. The selection survived |
| control: the debug target's `TextView`, `bravo`, `⇄ swap`, `← char`, `→ char`, `⇄ swap`, `→ char`, `⇥ word` | the START `6 -> 5 -> 6`, the END `11 -> 12`, then to 19 |

So the one case it read wrong was a hand drag of the END that stops on a word's end, which looks exactly like a
long-press of that word in the table's second-to-last row.

**A long-press sends `TYPE_VIEW_LONG_CLICKED`, and a drag does not, so a hand drag since the long-press places no word
anchor (`SelectionObserver.handMovedSinceLongPress`, 2026-12-06).** Every event the WebView sent was logged on the
`api35` profile (WebView 158, no marker). A long-press sends a long-click from the `android.webkit.WebView` just before
its ONE root announcement. That holds after a clearing tap, and over an existing selection on the same row and on
another. A tap sends a click and two root announcements. A hand drag of the END sends no long-click: a drag onto the
next word's end sent two announcements, and a one-character drag one. So the service subscribes to
`typeViewLongClicked`, and the observer counts the root announcements made between presses since a page's long-click.
Two or more means a hand moved a handle. Then the word move is not asked, and the anchor of an earlier reading in the
same node is kept where there is one (a long-click clears it). Otherwise the anchor is not known, and a swap refuses
with "nudge the start handle by hand once".

**A cold WebView holds its announcements back until something reads its tree, and then sends ONE for the long-press
and the drag together.** After a rebind, the long-click arrived on time, but the only root announcement came when the
next press read the tree, so the drag counted as nothing and was read as a long-press of `here`. So the long-click
reads the page's tree (`refresh()` and its first child), and the announcements then flow: 1 at the long-press, 2 and
3 at the drag. A press waiting for its first announcement also counts what arrives (`userMadeNow`).

Measured 2026-12-06 on `api35`, no marker, `WebViewTargetActivity`, a tap to clear before each long-press unless said:

| case | result |
|---|---|
| long-press `bravo`, END dragged by hand onto `here`'s end, `⇄ swap`, `← char`; cold after a rebind, then 2 runs warm | `a handle was moved by hand since the long-press ... no anchor read before it in this node`; the `← char` refused (`the START edge is not in the announcing node`), 0 gestures, status `nudge the start handle by hand once`, selection intact. Before: anchor 24, `Moved(24, 24)` in 7 gestures |
| long-press `bravo`, `→ char`, END dragged by hand onto `here`'s end, `⇄ swap`, `← char`, `→ char` | `keeping the anchor read before, 18`; the START `18 -> 17 -> 18`, 1 gesture each |
| long-press `bravo`, `⇄ swap`, `← char`, `→ char` | anchor 18 by the word move; the START `18 -> 17 -> 18` |
| then long-press `here` over that selection, no tap, the same presses | anchor 24; the START `24 -> 23 -> 24` |
| long-press `has` (toolbar pushed from the left), `⇄ swap`, `← char`, `→ char`, `← char` | the START `8 -> 7 -> 8 -> 7` |
| control: the debug target's `TextView`, `bravo`, `→ char`, `← char`, `⇥ word` | `11 -> 12 -> 11`, `11 -> 19` |

Chrome's long-click has not been seen: it is accepted from a node with a `chromeRole` too, and where none arrives the
pad keeps the word anchor as before. A hand drag of the START followed by one of the END, with no press between, would
keep an anchor that the START drag moved. That case has not been measured.

**An app that is not a browser gets WebView's own help, because a browser's flags page changes nothing there
(2026-12-02).** A tester met the hint in Outlook, whose mail is a WebView. `WebViewHelp.isBrowser` says yes for a
package in `BrowserFlags` and for one that opens an `https` address with NO host, which is how Android tells a
browser. An app that opens only its own site's links does not match. For any other app the status line and
`FlagHelpActivity` go by the version of `WebView.getCurrentWebViewPackage()`. The flag's history was read in Chromium's
source at each release tag (`ProductionSupportedFlagList.java`, `content_features.cc`):

| version | the flag |
|---|---|
| up to 145 | not in WebView DevTools |
| 146 to 157 | in WebView DevTools as `AccessibilityExtendedSelection`; off by default to 155, on from 156 |
| 158 and newer | removed, from `chrome://flags` too; every page selection is announced from the root, whatever the Android version |

So at 146 to 157 the screen gives the DevTools steps and a button that opens its Flags page (`com.android.webview.SHOW_DEV_UI`
with `fragment-id` 2). The other versions get `tap here to see why` and no steps, because nothing can be switched. **The same removal
makes the browser steps useless from Chrome 158, and below Android 36.1 the pad reads page text through
`HiddenSelectionProbe` instead (*So below 36.1 the pad reads a hidden page selection*, above).**

The rig's WebView is 158.0.8127.46. On its Flags page a search for `extended` found only `AutofillExtendZipCodeValidation`.
`adb shell am start -n dev.mnaoumov.selectionpad/.WebViewTargetActivity` opens a debug page in a WebView, and
`files/force-webview-version` (a version such as `157.0.1`) makes a debuggable build take it for the installed one. Measured
2026-12-02 with `force-no-extended-selection`, long-press `alpha`, `→ char`:

| WebView | result |
|---|---|
| 158 (real) | `is not a browser, so its page is a WebView's (WebView 158)`, status `... tap here to see why`; the tap opened the reason with only **Done** |
| 157 (the marker) | the five steps; **Open WebView DevTools** opened its Flags page, which first asked for the notification permission |

The first press after the page opened said `tap elsewhere, then long-press the text again`: on a guest still busy from
its boot, the announcement came 1.4 s after that press. No WebView from 146 to 157 was run, so turning the flag off there
is not measured.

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
`11 -> 12 -> 11 -> 19`.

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
where the text margin is. The phone has not run any of this.
**The handset confirms it (2026-10-05, OnePlus 15, 36.0, Chrome 154.0.8037.92, flag at Default).** A
long-press on `editor` in `en.wikipedia.org/wiki/Text_editor`'s heading logged `selection announced from
Chrome's frame root, and below 36.1 nothing carries its range`. `→ char` then logged `node rung: no page
node reports a range either`, and the status line read `Chrome hides it: disable flag "extended selection"`.
So the root's class on the phone is the one `isBlinkRoot` expects. With the flag Disabled and Chrome
relaunched, the pad saw the selection again (`seeded from a fresh selection`), and `→ char` from `for` in a
body paragraph went `61 -> 62` in 1 gesture and 0.71 s. The flag was put back to Default afterwards.

**That same sitting found two defects.** From the heading's last word, `editor`, both
per-character asks were refused, so the END handle was placed by the node's average across the heading's
block-wide box, at x 2477 against glyphs ending near x 680. That press now refuses, which is confirmed on the phone (*A block-level
node's `getBoundsInScreen`* below). The grab was also inside
the pad's `✕`. The pad's pass-through relayout was logged 1 ms after the grab was dispatched, and the pad
window was destroyed 40 ms after the press ended. The pad stayed gone until a rebind. That half is fixed
(the entry after *A press can carry the handle UNDER the pad*).

**`from`/`to` are ANCHOR and FOCUS, not min and max.** Drag the *start* handle below the anchor and they
arrive reversed — `from=27 to=19`. Taking `from` as the left edge therefore derives the RIGHT handle's
pixel, so each step grabs the wrong handle and the selection flips end over end; measured 2026-09-02 as six
straight oscillating steps before the cause was visible. Normalise with `min`/`max` everywhere.

**Long-pressing inside an existing selection does not re-select.** The range never changes, so no event
fires, and anything waiting on the announcement is left with nothing to work from. Clear the selection with
a tap somewhere neutral before a long-press that is meant to start over.

**A drag that misses the handle is not a no-op — it is a tap on the page.** Lost-handle drags logged
`TYPE_VIEW_CLICKED` and, once, followed a link and navigated the page out from under the run. An app must
not dispatch a drag when it does not know where the handle is.

**The landed offset is NOT a function of where the finger ends up.** Measured 2026-09-03 on one
Chrome node, three drags all ending at exactly x=741.5: from the handle at 712 it left the offset at
16, from 777.6 it gave 18, from 755.75 it gave 16 again. Same final pixel, three answers. Whatever
Chrome does on a handle drag keeps something from the grab, so a step cannot be computed as "put the
finger at x(target)" however good the pixel model is — which is why a character step still costs two
to seven gestures of read-and-correct rather than one. Do not rebuild the aim on the assumption that
it is a pure function; it is not.

**A character step costs one gesture and about a third of a second (the held-pointer fix, 2026-09-03).** Measured on
the OnePlus 15 against `TargetActivity`'s one-line block: **sixteen consecutive presses, eight each
way — 11 to 19 and back to 11 — every one moving exactly one character**, at **310-599 ms**, one
gesture on thirteen of the sixteen. Before: 0.7-2.3 s and two to seven gestures. A long press starts
a run that stepped sixteen characters in about six seconds, one per step, stopped by a tap. The
no-permission property survived then (`aapt2 dump permissions` printed the package line and nothing). Since
2026-10-30 the app's one permission is `POST_NOTIFICATIONS`, for the optional notification (*Run the app*).

Re-measured 2026-09-03 for the START edge and it holds there too: **sixteen presses, 12 to 4 and back
to 12, one character and one gesture each, 320-361 ms**. But **"held, it does not snap" is not
universal** — on the same fixture the END edge at offset 24 lands on 23, reports it, and is snapped
back to 24 by the app *after* the lift, so that one press can never get past it. See the two entries
below; do not treat the no-snap property as a law when reading the loop.

**A step is sized by the character it CROSSES, not by the node's average — and the platform will
measure that character for you.** `pixelsPerCharacter` used to divide a one-line node's width by its
length, which describes the string rather than the glyph in front of the handle, and proportional
text puts those a long way apart. Measured against `TargetActivity`'s `alpha bravo charlie delta
echo`, whose average is 27.73 px on the phone and 16.03 px on the rig: a reach of one *average*
character left from offset 24 crosses the `t` at index 23 and moved **two real characters** on both
devices. The correction that follows then travels most of an average character to cross a narrow one,
which parks the pointer in the far half of the target's cell — and the app, which follows the pointer
while the finger is down and finalises to the nearest boundary when it lifts, rounds it back. That is
the whole of the "one offset the press can never get past" above.

`refreshWithExtraData(EXTRA_DATA_TEXT_CHARACTER_LOCATION_KEY)` answers honestly on a `TextView`, so
the one-line path now asks it and keeps the average only where it declines. On Chrome page content
it declines on the FIRST ask and answers on a later one (the gotcha above), and the primer
makes that later ask the first press, so a one-line node is sized by a real glyph there too. It must be asked for the
character the step CROSSES: leftward that is the one BEFORE the caret (`offset - 1`), and asking the
other way measures the glyph the step is walking away from. Measured on the rig, same fixture, back
to back: leftward from 25, the average sized every reach at 16.03 and needed a correction at the
`t`; the real widths came back 20, 12, 12, 19 px and every step was exact in one gesture. Twelve
rightward presses from `6..11` net **+9 characters** against **+4** for the average, with one
`HandleLost` against two and one backwards press against three.

**Read the selection back AFTER the lift — the held path's answer is not final until then.** A
release is asynchronous: the chain notices it at the end of the link in flight and then plays a lift,
so `releaseHeld` followed by reporting in the same breath answers before the target app has
finalised its own drag. Five presses in a row announced `24 → 23`, each true when it was said, and
the selection was back at 24 every time — a dead button the pad could not see, because it had stopped
looking. Every held exit now lifts, settles and reports the offset that survived; the log shows it as
`held: lifting` BEFORE the `-> Moved(...)` line rather than after. Nothing downstream needed
changing: `madeProgress` already treats an unchanged offset as no progress and stops a repeat run,
and the status line already says "didn't move".

**Chrome finalises a GROWING drag one character further on at the lift, so a grow pulls the held
pointer back 1 px before it lets go.** Measured 2026-09-24 on the rig, against a served page with a
centred 13 px `Google LLC`, the shape of `chrome://version`'s header: one `char →` from `0..6` held at
7 with the pointer 2 px into the `L`, and the lift turned it into 8 on seven presses of seven, cold
and warm. Nearest-boundary rounding cannot explain it (2 px into a 16 px glyph is 7). The direction of
the last move does, and the controls say so: a press whose held correction ended with a shrinking move
was never revised; a 1 px push forward before the lift was revised three times in three; a 1 px pull
back was revised never, 4 of 4, and then 25 of 26 Chrome presses over three nodes. The same 1 px on the
debug target's `TextView` left 16 of 16 presses exact, so `pullBackThenRelease` is not gated by
surface. The distance is not the point, only which way the pointer last moved, so it is the smallest
move there is.

**Chrome ignores a SHORT held shrink, so a silent one-character held correction lifts and walks back
released.** Measured 2026-09-24 on the rig, on a served one-line `Chrome is made by Google` at 32 px:
held corrections of -11.7 px (12 -> 11, back over an 18 px `a`), -5.2 px (8 -> 7, over an 8 px `i`)
and -6.5 px (18 -> 17, over a 10 px glyph) announced nothing, even after the wait. A -19.5 px one in
the same run moved. The press used to release on the overshoot and report `Moved(10, 12)`. Now
`releaseThenWalkBack` lifts, settles and hands over to `walkBackTo`. After the change, 36 of 36 Chrome
`char` presses over three lines moved exactly one character, four of them this way, at 1.4–1.6 s
and 3 gestures against ~0.8 s and 1.

**A one-line node's grab is aimed at the MEASURED caret now, but that was not what caused most of the
+2s.** `HandleLocator.locate`'s one-line branch used to interpolate by the node's average character, so
the grabs on `Chrome is made by Google` sat exactly 16 px apart per offset (146, 162, … 258) across glyphs
of 8 to 30 px. It now takes the caret from `characterGeometry`, which the primer has usually already
asked, and keeps the average only where the platform declines. The row stays `bounds.bottom`. Measured
2026-09-24 on the rig, Chrome force-stopped before each run, old build against new in one sitting, `char →`
along three served one-line nodes:

| line | presses | detours, old aim | detours, measured aim |
|---|---|---|---|
| `Chrome is made by Google`, from 6 | 16 | 6, 9, 10, 18 | 9, 10, 18 (two runs, identical) |
| `alpha bravo charlie delta`, from 11 | 12 | 12, 19, 20 | 12, 19, 20 |
| `mint oil ink lilt wax`, from 4 | 12 | 6, 11, 15 | 6, 11, 15 |

Every press moved exactly one character in both builds. The measured aim removed the one detour where
the average was furthest off (16 px at offset 6 of the first line). Everywhere else the same offsets
overshoot whichever aim is used: at offset 6 of `mint oil ink lilt wax` the grab moved 14.6 px and the
press still landed on 8. At offset 9 of the first line, the average and the measured caret were the same
pixel. So the rest of the +2 landings depend on where the step goes, not on where the grab starts. They
were the grab's slop detour (the entry after next). The debug target's `TextView` took 16 of 16 presses, 8 each way from `bravo`, exactly
one character each, with an aim that moved by up to 14 px.

A second +2 sat beside it: the held first travel was floored at `STEP_PX` = 12 even when the glyph
had been measured, so the 8 px `i` and `l` of `oil` were overshot, 6 -> 8, and a held correction
back to 7 announced nothing. That floor is gone; `pixelsPerCharacter` already bounds its answer.
The reported shape now reads `reach=10.0 -> 0..7`, pulls back, and stays on 7.

**On Chrome the held grab's detour stops just past the touch slop, because Chrome keeps the lead a
snap built up.** The grab used to travel 60 px past the handle before coming back to its destination.
That visit grows the selection, often past the next word's middle, where Chrome snaps to the word's
end. The return is a shrink, and Chrome's shrink keeps the distance between the snapped edge and the
finger, so the edge stops one character past the finger. Measured 2026-09-24 on the rig by logging
every announcement during the grab: `char →` from 9 of `Chrome is made by Google` announced 10, 14, 13,
12, 11 and stopped on 11 with the pointer on 10's caret. From 17 it snapped to 23, the end of `Google`,
and came back only to 20. A visit that stayed short of a word's middle (from 8: 10, then 9) came back
exactly. So the detour is now as long as the reach, or one pixel past the slop (17 px here) when the
reach is shorter, which is `drag`'s `pastTarget = false`. The page is recognised by the
`AccessibilityNodeInfo.chromeRole` key in the source node's extras, which Chrome and WebView set on
every node. Its class name is `android.widget.TextView`, so the class cannot say it.

A short detour does not reach the next word's middle, so from a word's START Chrome holds the edge and
the grab announces nothing. There the held pointer now pushes on through the snap (`heldSnapThrough`)
and walks back from the word's end. Releasing to the released grow instead took 3-7 gestures and once
ended where it began (`Moved(9, 9)` in 4.1 s). Chrome force-stopped before each run, served page:

| run | presses | extra gestures, 60 px detour | extra gestures, short detour |
|---|---|---|---|
| `Chrome is made by Google`, `char →` from 6 | 16 | from 9, 10, 17, 18 | from 10, 15, 18 (two runs, identical) |
| `alpha bravo charlie delta`, `char →` from 11 | 12 | from 12, 19, 20 | from 12, 20 |
| `mint oil ink lilt wax`, `char →` from 4 | 12 | from 6, 11, 15 | from 5, 9, 13 |
| `Google`, swapped, `char ←` from 18 | 12 | not measured | from 17, 14, 9 |
| `char ←` from 24 after four `word →` | 10 | not measured | none |

Every press in every run moved exactly one character. Each remaining extra-gesture press starts at a
word's start in its direction of travel. Where Chrome held the edge, the push-through took 3-4
gestures and 1.35-1.75 s. Where the short grab still crossed a short word's middle (`by`, `oil`,
`lilt`, `is`) and snapped, a released walk-back took 2 gestures and 1.2-1.5 s.
The mid-word and space +2s are gone (1 gesture, about 0.8 s). A shrink has no word to snap into, and 10 of 10
took one gesture. Detouring toward the anchor was also measured, and it was worse: the return is then a grow, which
Chrome ended one character SHORT about as often as the long detour ended long. The debug target's
`TextView` keeps the 60 px detour, and 16 of 16 presses from `bravo` still moved exactly one character.

**`chrome://version` itself cannot show any of this on the rig.** Its header sits right under the
omnibox, so Chrome puts the floating toolbar BELOW the selection, over the handle, and every grab there
lands on the toolbar and ends `HandleLost` (eight of eight). Measure the lift on a served page that
reproduces the header's shape lower down, as above. That count predates the toolbar-aware aim below
and has not been re-taken.

**A grab under the floating toolbar presses a toolbar BUTTON, which is worse than a miss: it acts.**
Near the top of the viewport Chrome puts the toolbar below the selection, over the handle. The mask
cannot help, because it must not take touches. Measured on the rig against a served paragraph on the
first lines of the page: a `word →` grab landed on **Select all**, and the pad read the whole-page
selection as `Moved(12 -> 24)`; another opened the overflow menu. A touch goes to the window that owns
the pixel of the down, and the toolbar does not always cover the whole handle. After a long-press on
line 1 the toolbar's touchable region was `(32,431)-(515,527)`, the line bottom 409..415 and the aim
437, so the handle's top band was bare. `HandleLocator.clearOfToolbar` moves the aim to just outside
the toolbar's nearer edge (2 dp), when that stays within 12 dp of the handle's centre and below the
text line. Otherwise it returns null, and the press ends `HandleCovered` with nothing touched.
Measured 2026-09-24, Chrome force-stopped each time, all three of the original repros:

| selection | toolbar top | aim | outcome |
|---|---|---|---|
| `reader`, line 1 | 431 | 437 -> 427 | `12..13`, 1 gesture, no button pressed |
| `selecting`, line 2 | 491 | 495 -> 487 | `53..54`, 1 gesture, no button pressed |
| `phrase`, end of line 2 | 491 | 495 -> 487 | nothing pressed; ends `HandleLost` at the line end, selection intact |

The third one's `HandleLost` is the end-of-line step failure, not the toolbar. The window list's
bounds for the toolbar are its touchable region. `dumpsys window` shows the PopupWindow's frame as the
much larger `(0,415)-(547,831)`, so do not read the toolbar's extent off the frame. The toolbar also
moves after the first drag, lower or sideways, so every grab re-checks it. The refusal path first fired
on the rig on 2026-10-05: a START at y 299, just under the band's top, under a toolbar at
`(32,261)-(515,357)`, ended `HandleCovered` in 19 ms with 0 gestures (*Page, start and end*).

**A `TextView`'s selection handles are windows too, and they are smaller than the toolbar.** Each
handle is a `PopupWindow` of its own in the target's package, 88x80 on the rig and centred on the
handle, so a lookup that took the smallest non-full-screen window found the handle and refused every
`TextView` step as `HandleCovered` in ~10 ms, with 0 gestures. `HandleLocator.toolbarBounds` now keeps
only a window whose node tree holds a clickable node. The toolbar's buttons are clickable, and the
handle's bare `View` is not. Measured 2026-09-24 on the rig: the two handle windows read
`clickable=false` and the toolbar `(80,384)-(482,480)` read `clickable=true`. `char →` and `char ←`
from `charlie` and from `bravo` all moved again. On Chrome's served page the toolbar below `reader`
was still found and the aim still moved off it (y 419 -> 403), `10 -> 11` in 1 gesture. Chrome draws
its handles inside the page, so there the toolbar was always the only candidate.

**A `TextView` snaps a grow that starts on a word boundary, and the grab can land BACKWARDS. The
platform's source says why.** The framework source is on this machine
(`%LOCALAPPDATA%\Android\Sdk\sources\android-36.1\android\widget\Editor.java`), and
`SelectionHandleView.updatePosition` holds three rules. Every one of them was then seen on the rig
(2026-09-24, `alpha bravo charlie delta echo`):

- **The word snap.** Growing from a boundary, the handle keeps its previous offset until the finger
 passes the MIDDLE of the word it is entering, and then it jumps to that word's END. From inside a
 word it moves one character at a time. So `char →` from the end of `bravo` (11) announces nothing
 for any reach short of half of `charlie`, and then lands on 19. Getting to 12 means overshooting to
 19 and shrinking back, because shrinking is always character-granular.
- **The first move event is always read as a shrink.** `mPrevX` is unset at touch-down, so the
 first move has `xDiff == 0`, is not "expanding", and goes through the shrinking branch at the
 finger's offset. The held grab also detours 60 px outward (`SLOP_DETOUR_PX`), which is about half
 a word, so where a grab lands depends on how the move events happen to be sampled. Measured
 landings for a one-character `char →`: 11 -> 12, nothing, 9 or 10; and 12 -> 13, nothing, 19 or
 11. The backwards ones are the whole of the old "moves the edge BACKWARDS" defect. The START edge
 does the mirror image (5 -> 8 on a `char ←`).
- **The touch-up filter.** On lift, an offset that changed in the last 150 ms is reverted to the
 one before it, if that one had held for 350 ms. This is the lift-time snap-back recorded above.

The pad now treats a landing that is not past the press's origin as not yet a step: it escalates,
pushing a held pointer through the snap (`heldSnapThrough`). Any walk-back of more than one
character is done released, because a held shrink out of a snap overshot three times in three
while the released one with the same reach was exact. That walk-back is sized by the measured
glyphs of the whole run (`HandleLocator.characterRun`, by its outer edges), not by one glyph times a count. Over 24
`char →` presses from `bravo` every one landed exactly one character on. About one press in five
still pays for the snap: 1.3–4.6 s and up to seven gestures, against 0.7–1 s and one gesture.

**The first travel aims at exactly ONE character, in both directions** — not at the released path's
[`CHARS_PER_ATTEMPT`] overshoot and not backed off by `BOUNDARY_BIAS`. Both deviations were measured
and both cost accuracy: 1.5 characters lands on +2 wherever growing is character-granular, and
0.65 of a character lands too near the boundary to hold — every left press announced `21 -> 20` and
the selection was back at 21 by the next press, ten times running. Aiming short is safe because a
word-snapping target simply announces nothing and the step falls back to the released path, which
escalates properly.

That `21 -> 20` measurement is the same defect as the entry above, seen from the other end: what put
the pointer too near the boundary to hold was a fraction of an AVERAGE character, and the app's
lift-time finalisation rounded it back. The first travel is a whole character for that reason too,
and now a whole *real* character wherever the platform will measure one.

**The pad steps on RELEASE, never while a finger is on the glass**, and that is forced by the
mechanism rather than chosen: see the entry below. A tap is one step, a press held past the platform
long-press timeout arms a run that starts when the finger lifts, and any touch stops a run — which
costs nothing, because that touch would end the run's tracking anyway.

**"Any touch" means anywhere on the pad window, not only a direction button.** Until 2026-11-11
only the direction buttons asked to stop. On the OnePlus 15 a tap on the status line, which reads
`repeating — tap to stop`, did nothing, and a held `→ char` ran on for about 25 s, across a line
wrap and into the next node. Now the pad's root (`Pad.TouchGate`) stops a run, or a press in flight
such as a document sweep, on every touch-down that reaches the window: the status line, the header,
the gaps between buttons and every button. The touch that stops is consumed whole, so it does not
also step, close the pad, open the app or swap the edge. It logs `pad: a touch-down at (x, y)
stopped the run — consumed`, and the status line reads `stopped`. A second touch then works as
usual. So a `✕` pressed during an `⤓ end` sweep stops the sweep first, and a second `✕` closes the
pad. The stop takes effect between steps: a char step already in flight finishes, and no step
follows it. Measured 2026-11-11 on the rig, the debug target's wrapped block, a held `→ char`:

| touch during the run | result |
|---|---|
| a tap on the status line, (113, 1217) | `stop requested`, `touch-down at (113.0, 1217.0) stopped the run — consumed`; the step in flight ended `36 -> 37` and nothing followed |
| a tap on `→ char` | `stopped the run — consumed`; the step in flight ended, no step after, 2 runs of 2 |
| a tap on `✕`, (680, 1290) | the same, and the pad stayed up |
| control: a tap on `← char` with no run | `44 -> 43`, 1 gesture |

**The phone confirms it (2026-11-11, OnePlus 15, the debug build of `a82e71e`, Chrome on
`en.wikipedia.org/wiki/Text_editor`, the old announcement in effect).** Chrome was force-stopped
and reloaded before each sweep run. Long-press `interactive` (`4..15`), then:

| touch | result |
|---|---|
| `→ char` held 0.9 s, then a tap on the status line at (216, 2290) 2.5 s later, 3 runs of 3 | the run stepped `15 -> 16`, then into the link `software` (`16 -> 1`); the tap logged `stop requested` and `touch-down at (216.0, 2290.0) stopped the run — consumed`; the step in flight ended (`1 -> 2` twice, `Moved(2, 2)` once, below) and no step followed |
| `⤓ end`, then a tap on the header above the status line at (216, 2196) 2.5 s later, 3 runs of 3 | `stopped the run — consumed`, then the sweep ended after 2 page steps, `Moved(15, 17)` in 3.5 s and 4 gestures (once `Moved(15, 13)` in 4.8 s, its second page left on a silent move onto a caret); the pad stayed up |
| `⤓ end`, then a tap on `✕` at (1172, 2280) 2.5 s later, 3 runs of 3 | the same: the sweep stopped after 2 page steps and the pad window stayed; a second `✕` 5 s later closed it |
| control: `⤓ end` with no touch | 4 page steps to the footer, `Moved(15, 12)` in 7.1 s and 8 gestures |

All 15 shell taps reached the pad, so the rig's lost-tap problem below did not show on the phone.
Two things differ from the rig's account. **The status line does not keep `stopped`**: the step in
flight reports when it ends, and its result replaced it, so after the char runs it read `moved 1 → 2`
(it now adds `— stopped`, below).
**A stop touch that lands while the held grab is down ends Chrome's drag** (a real touch ends the
target app's tracking, the held-pointer entry below). In 1 run of 3 the grab from `0..2` of
`software` then announced nothing, and the press went on with six snap-through pushes on a drag
Chrome had dropped, `Moved(2, 2)` in 2.0 s and 7 gestures. The selection was intact and nothing
followed.

**So a stopped press lifts at its next escalation, and the status line adds `— stopped`
(2026-11-11).** `SelectionDriver.liftedOnStop` runs before every push that escalates a press: a held
correction, a snap-through push, a word walk's next push, an inline push, a released walk-back drag
and a released grow's retry. Once a stop is requested it logs `stop: a touch asked the press to stop
— lifting at <n> rather than pushing on`, lifts, and reports the offset that survived the lift. A
correction that is already on its target finishes as before, because it costs nothing more. Page
steps keep their own checks between pages. The status line reads the step's own result plus
` — stopped`, e.g. `didn't move — stopped`. A stopped press teaches no side-zone verdict, because the
silence after a stop touch is the dropped drag's. The rig loses shell taps made while the held
pointer is down (next entry), and two stop taps of two were lost in this sitting, so
`adb shell run-as dev.mnaoumov.selectionpad touch files/force-stop-after-grab`, then `rig.ps1 rebind`,
requests a stop as each held char grab is judged, on a debuggable build (it logs `debug: requesting a
stop as the held grab is judged`). `rm` it and rebind to undo. Measured 2026-11-11 on the rig, Chrome
143, a served `Chrome is made by Google` at 32 px, long-press `Chrome` (`0..6`), then `→ char`:

| press | result |
|---|---|
| no stop, `→ char` from 7 (a word's start), the build with the fix, 2 runs | the grab silent, then 6 snap-through pushes, `Moved(7, 7)` in 5.1 s and 7 gestures; and once the push snapped to 9 and walked back, `Moved(7, 8)` in 3 gestures, as before |
| marker on, `→ char` from 6 | the grab landed on 7, its target, so no lift: `Moved(6, 7)` in 1 gesture; status `moved 6 → 7 — stopped` |
| marker on, `→ char` from 7, 3 runs of 3 | the grab silent, then `stop: ... lifting at 7`, `Moved(7, 7)` in 1.6-2.8 s and 1 gesture; the screenshot showed `Chrome ` still selected and `didn't move — stopped` |

The guest was at a load average of 15-60 through the sitting, so the times are long.

**The phone confirms it with a real stop touch (2026-11-11, OnePlus 15, the debug build of `41c2494`,
Chrome on `en.wikipedia.org/wiki/Text_editor`, the old announcement in effect).** Long-press
`interactive` (`4..15`), then `→ char` (`15 -> 16`, 1 gesture). The next `→ char` leaves the node for
the link `software`, and its held grab is silent there. Without a stop, that press pushes on with three
`inline: push` moves and a pull back, and ends `Moved(16, 1, crossedNode=true)` in 1.7 s and 5 gestures.
With a tap on the status line at (216, 2290) 0.35 s after the press (`adb shell "input tap 636 2448;
sleep 0.35; input tap 216 2290"`), Chrome was force-stopped and reloaded before runs 2 and 3:

| press | result |
|---|---|
| that `→ char`, 3 runs of 3 | `stop requested`, `touch-down at (216.0, 2290.0) stopped the run — consumed`, the grab `-> nothing`, then `stop: a touch asked the press to stop — lifting at 16 rather than pushing on`, `Moved(16, 16)` in 640-645 ms and 1 gesture; the screenshot showed `interactive ` still selected and the status line `didn't move — stopped` |
| a held `→ char` run, the status line tapped 2.5 s in | the stop landed while the step into `software` (`1 -> 2`) was in flight, and that grab landed on its target, so there was no lift: `Moved(1, 2)` in 1 gesture, status `moved 1 → 2 — stopped` |

Unlike the rig, the phone's shell taps made while the held pointer is down reached the pad every time.

**On the rig an `adb shell input tap` made while the held pointer is down can be lost.** Shell
taps and `dispatchGesture` are both injected input (`deviceId=-1`), and `InputDispatcher` logged
`Inconsistent event` while they overlapped. 3 taps of 7 in that sitting (two on the status line, one
on `→ char`) never reached the pad at all, with no line in the app's log, on a guest at a load
average of 15-26. A real finger is another device, so the phone should not see this, but on the rig
tap again when a tap leaves no line.

**A chain's idle link: one pixel, VERTICAL, and the bookkeeping must follow it.** A chain has to keep
dispatching to stay down, and while the loop waits for an announcement it has nowhere to go. Four
measurements, in the order they were forced:

- **The next link's path must START where the last one ended**, including an idle link's own nudge.
 A version that moved the pointer but deliberately left its recorded position alone — "an idle link
 stands still" — broke every chain in the app two links after the grab, while the identical chain
 from `spike`, whose links always carry a real destination, ran ten and lifted cleanly. The
 mismatch is reported as a cancelled link, never as an error.
- **A zero-length continuation is refused**, with the same cancelled-link symptom. This narrows the
 "a `moveTo`-only path is fine" note: fine to build and fine as a FINAL stroke, not as a
 continuation — and `pressdrag`, which uses one as a continuation, is itself recorded as never
 having worked.
- **A sub-pixel nudge is unreliable.** Half a pixel lands on a new pixel or not depending on the
 fraction the handle happens to sit at, so chains died on about half the presses, in a pattern that
 followed the handle's x rather than anything about timing.
- **A whole pixel SIDEWAYS is too much.** Near a character boundary it flips the offset back and
 forth, the settle never goes quiet, and "did that move?" stops meaning anything — two presses of
 eight hit the settle cap and one moved two characters. Vertically none of this applies: the handle
 hangs below its line, a pixel is nowhere near leaving its touch target, and a vertical move cannot
 change a horizontal offset.

**Held, a silent correction means WAIT, not move again.** Released, a gesture that announced nothing
really did nothing, so retrying is right. Held, the pointer has already travelled and silence only
means the announcement is late — correcting again applies the same reach to a pointer that already
moved. Measured: two corrections of -18 px computed from one stale reading of `18`, landing on 16
instead of 17. The settle also needs a total cap, not just a quiet one, or a flapping selection makes
a press last for ever.

**Continued strokes DO stay down. What stops is the target app's handle drag, and what stops it is
the user's own finger.** Measured 2026-09-03 (the held-pointer fix) with `spike`'s `held` command, which is driven by
broadcast and so can run a chain with nothing touching the screen — the control every earlier round
was missing. Corrects the earlier entry here, which blamed Chrome for ending its drag; that was wrong.

- **The chain never dies.** Ten links and a clean lift, every time, on both targets — and it survives
 a real tap and a resting finger too. Every link reports `completed=true`.
- **But any real touch permanently ends the app's tracking.** A single brief tap mid-chain killed the
 selection's movement from that link onwards and it never recovered, while the chain itself ran to a
 clean lift. A finger resting through the chain does the same for as long as it is down. Matched
 runs from the same selection: 9 of 10 links moved untouched, 3 of 10 with a finger down, 2 of 10
 after one tap. **So a held chain cannot span pad presses — the press is what ends it.**
- **The lift does NOT snap.** Three links landed `10..12` and it was still `10..12` after the lift and
 900 ms of settle. The snap belongs to the RELEASED path, not to lifting as such.
- **One press = one chain, and it is exact.** Five consecutive grab-move-lift presses cost
 **318–329 ms and one chain each**, against 0.7–2.3 s and two to seven gestures released.

The chain mechanism is solved: continue each stroke from the previous gesture's `onCompleted`,
immediately — continuing 300 ms later after reading the selection back never grabs anything, and a
timer that fires early is worse, because dispatching while a gesture plays cancels it.

**A `moveTo`-only path does not THROW, but it is not usable as a continuation either.** `spike`'s
`point` is exactly that path and `tap` and `long` build strokes from it happily, so the old claim
that constructing one throws is withdrawn. What it cannot do is continue a chain: dispatched as a
continuation it comes back cancelled, silently, as the entry above records. `pressdrag`'s settle
stroke is such a continuation, which is a candidate reason `pressdrag` has never worked.

The still-true half of the old entry: the landed offset is a function of the final pixel **and the
lift**. Held, the handle stays exactly where it is put; released, the app snaps it somewhere of its
own. That is why the released path needs several read-and-correct rounds per character, and it is
exactly what a held press does not have to pay.

**The earlier Chrome result — one move, then nothing through twelve destinations — was a wrapped
paragraph.** Its node bounds are the union of four line boxes, so the interpolated handle sits below
the *last* line rather than on the selection, and nothing was ever grabbed. That is the handle-location defect,
not a held-pointer one. Re-measuring on a one-line node is what turned the whole picture around.

**Interpolation needs a box that hugs its text, and a `TextView` does not give you one.** The debug
target's blocks were `MATCH_PARENT` at first, so a 30-character node reported itself 1208 px wide;
every derived handle landed hundreds of pixels right of the real one and every press failed. It read
exactly like a gesture problem and was a fixture problem — the blocks are `WRAP_CONTENT` now. Worth
remembering before blaming the loop for a target whose node bounds are wider than its text.

**An overlay's `LayoutParams` x/y are inset by the status bar; `dispatchGesture` coordinates are raw
screen pixels.** Ask for (60, 1040) and the window lands at y=1181 — 141 px lower, the status bar's
height. Mixing the two coordinate spaces silently misplaces everything, and it cost one wrong
conclusion here: a tap computed against the REQUESTED footprint missed the overlay by 11 px, landed
on the page, and read as "gestures pass through the overlay" when the opposite is true. **Read the
real bounds back from the `windows` command**, which reports the accessibility window list in screen
pixels, rather than trusting what was asked for.

**The accessibility window list lags a window move.** Query it in the same breath as
`updateViewLayout` and it still reports the OLD bounds; a second later it is right. Anything that
places a window and then reasons about where it landed has to re-read, not read once.

**A probe that misses a handle DESTROYS the selection.** There is no way to ask whether a pixel holds
a handle — only a drag moves one, and only a moved handle announces anything — so a search has to
touch. A touch that lands on the page instead collapses the selection to a caret, which means a scan
gets **at most one wrong guess**. Any acquisition-by-probing design has to survive that, or be sure
of its first attempt.

**"An event fired" is not proof that a handle was grabbed.** A collapsing selection announces a change
just as loudly as a moving one, which produced a confident false hit at a pixel holding no handle.
The signature of a real grab is that **one edge held while the other moved, and the range stayed
non-empty**.

**"No toolbar" straight after a drag is not "no selection".** The target app takes its toolbar down
for the whole of a handle drag and puts it back after, so the safety check that a silent drag has
not destroyed the selection (`selectionStillOnScreen`, the toolbar's presence) reads "gone" every
time it is asked in that gap. It was asked 6 ms after the settle, and every silent grow on Chrome
ended `HandleLost` with the selection intact, so the escalation that would have passed the next
word's middle never ran. `awaitSelectionOnScreen` now re-reads it for up to 900 ms before believing
it. Measured 2026-09-24 on the rig, a served one-line `alpha extraordinarily wonderful`: three silent
grow tries in a row each found the toolbar gone and back **25 ms** later, and the fourth crossed the
word. On a `TextView` the toolbar is already back when asked, so the wait costs nothing there.

**The floating toolbar's horizontal centre tracks the selection's centre** to within ~6 px (measured:
toolbar 615.5, highlight 621.5, handle midpoint 616.5), and it keeps tracking as the selection
changes (720.5 after widening, matching the wider highlight). Since the handles are symmetric about
it and the anchor handle does not move while one edge is dragged, the moving handle is
`2 × centre − anchor` — **selection geometry with no node bounds and no text**, which is what `track`
uses where interpolation cannot work.

**The event's source node follows the MOVING end of the selection.** Grow a selection past its node
and the next event describes the node containing the new end, with that node's own bounds — usually
single-line and tight — so interpolation starts working again by itself. Measured: a three-line
selection drove four clean `servo` steps because its source had become the single-line node holding
the end. The genuinely hard case is therefore narrow: **a line wrap INSIDE one node**, the only place
where the source stays coarse while the end moves.

**Only the MOVING edge is derivable; the other one is not.** `low`/`high` are offsets into the
SOURCE node, not into the selection, so on a multi-line selection the non-moving edge computes to
nonsense — a start handle at x=26 whose real position was ~556, a line higher. Derive the edge being
moved and never the other.

**The floating toolbar pins the selection's START, not its end.** Its vertical position moved ten
pixels across a deliberate three-line selection — it cannot be used to find the moving handle's row.

**The mirror identity holds only while BOTH handles are on the same row.** `moving = 2·centre −
anchor` tracked a handle from 663.5 to 873.5 across four steps on a node where interpolation is
useless — and then broke the moment the selection's end crossed to another line, because the start
handle stays on the first line while the end handle moves to the last, so the toolbar centre is no
longer their midpoint and the handle row being assumed is the wrong one. The drag then lands on the
page and destroys the selection. Track the handle's ROW as well as its column, or stop at the wrap.

**Do not track a handle by where the last drag was dropped.** A word-snap leaves the handle behind
the finger, so the error accumulates until it falls outside its own touch target: measured as nine
good steps and then nothing at all. Re-derive the position every step.

**A node's bounds are the UNION of its line boxes when its phrase wraps.** Chrome's nodes do hug their
text, but a phrase running across three lines reports one box covering all three (`196 2314 1060
2507` for 63 characters), and interpolating an offset across that is meaningless. This is a *different*
failure from Obsidian's, where a 4-character node reports the full content width — two causes, one
symptom, and a fix for one need not fix the other.

**What a wrapped node actually denies you is the ROW, not the column.** Every rung takes `y` from
`bounds.bottom`, which on a union of line boxes is the **last** line — right only when the moving edge
happens to be sitting there. An x can be estimated and corrected by the loop; a row cannot, because a
handle one line out is not a near miss but a touch on the page. That is why `SelectionDriver`'s scan now
*refuses* on a box measured to wrap (`HandleLocator.scanRowIsKnown`) instead of hunting sideways along a
row it has no reason to believe: a sideways search is only ever as good as the row it searches, and a
miss there costs the user their selection. **The toolbar-mirror rung is gated the same way**: it answers
with a column and borrows the same `bounds.bottom` row, and on a cold wrapped node it once aimed a drag
under the third line while the edge sat on the first.

That refusal is deliberately narrow — it fires only where the wrap is **measured**
(`sourceLength > 0 && !sourceIsOneLine`). A surface that announces no length at all (Gecko sends
`srcLen = -1`) cannot be classified either way, and keeps the behaviour it had, so nothing that might be
working is taken away to fix something that is not.

**Do not read node identity off bounds alone.** Neighbouring nodes on the same line have plausible
bounds and entirely different text: a probe's caret landed on the node holding `" for editing text
files."` and was briefly taken for a finer view of the node holding `", shown here, are often
included…"`. Check the text (or the length) before concluding two nodes describe the same run.

**Our own overlay eats our own dispatched gestures.** A gesture aimed inside the overlay's real
footprint hits the overlay — it will even fire the overlay's own button — and a selection handle
sitting under it cannot be driven at all, at any reach. Removing the overlay unblocks the identical
drag at the identical pixel immediately. So anything that dispatches must first ensure it is not
covering the point it is about to touch.

**A press can carry the handle UNDER the pad, so the check is made at every touch-down, not once
per press.** Measured 2026-09-24 on the rig, the served seven-line paragraph: `word →` from `phrase`,
at the end of line 2, changed row onto line 3 at y 1193, inside the docked pad (y 1152–1472). Every drag
after that landed on the pad. The walk back onto the row's first character announced nothing at any
reach, and the next press's fourteen grows did the same. The per-press check had missed it twice:
it ran before the row change, and it placed the handle at the wrapped node's `bounds.bottom`, which
is the last line (y 1487), below the pad. `clearThePadFor` now makes the pad transparent the moment a
drag, a hold or a grab is about to touch down inside it, and the press's end makes it solid again.
After that, three cold runs of three went `62 -> 65` (the end of `on`) in 4 gestures and 1.5 s, and
the walk back reached 63 on its second try.

**Making the pad transparent is asynchronous, and a touch-down dispatched in the same breath lands on
the pad.** `updateViewLayout` takes effect on the pad's next traversal, and the input system picks the
flag up after that. On the handset (2026-10-05) a grab aimed inside the `✕` reached it, and the lift
clicked it and closed the pad. On the rig a served word was placed so that its END handle sat inside the `✕`
(aim (610, 1189), `✕` at 528..704 x 1168..1264). There the grab's touch-down reached the pad 2 ms after
dispatch. The held grab and all six snap-through pushes announced nothing, and a released drag from the
same pixel afterwards moved the edge: `Moved(19, 20)` in 2.2 s and 8 gestures. Two fixes, and both are needed:

- **The pad's root (`Pad.TouchGate`) swallows every touch while the pad is meant to let touches
  through**, so a touch that still beats the flag presses nothing and closes nothing. It logs
  `pad: a touch-down ... swallowed`.
- **`clearThePadFor` runs the touch-down only once the flag can be relied on**: after two frames, and
  no sooner than `PASS_THROUGH_SETTLE_MS` = 100 ms. With two frames alone (7-18 ms on the rig), three
  grabs of four were still swallowed. The one 56 ms wait was clean. With the 100 ms floor, 6 runs of 6
  went `19 -> 20` in 1 gesture and about 0.8 s, nothing was swallowed, and the pad stayed. Only a press
  whose touch-down falls inside the pad pays the wait.

**The phone confirms it (2026-10-10, OnePlus 15, portrait, Chrome 154.0.8037.127 with the
extended-selection flag Disabled).** A served one-line `alpha bravo xy` at 20 px, placed so that
`bravo`'s END handle sat inside the `✕` (aim (1077.5, 2220), `✕` at 948..1256 x 2196..2364). Long-press
`bravo` (`6..11`), then `→ char`. Every run logged `the pad lets touches through after 100 ms` (101 once),
and none logged `swallowed`. The grab was accepted and the press went `11 -> 12` in 1 gesture and 0.80-0.83 s.
The pad stayed, and its status line read `moved 11 → 12`. That held in 3 runs of 3, so 100 ms is long enough
on the phone too.

**The announced offsets are LOCAL to the event's source node.** When a selection grows past a node's edge
the source switches to the newly-covered node and the offsets restart from it — the run below stepped
`…46, 47, 48` on a 48-character node and then reported `0..4` on the next one. There is no document-wide
offset anywhere in this mechanism.

**The caret between two adjacent nodes can be announced in EITHER node's frame.** Measured 2026-09-24 on
`ERR_INVALID_URL`, Chrome force-stopped: `char ←` from `0..1` of the paragraph landed on `9..15` of
`"chrome://terms/"`. That is the paragraph's offset 0 in the previous node's frame, as its length, and it
is exactly one character. A target of `sourceLength - 1` read it as an overshoot and took one more character
off. So a step that crosses a node is reckoned across the seam as if the nodes were adjacent
(`SelectionDriver.crossedTarget`): leftward `length + start - 1`, rightward `start + 1 - previous length`.
Where that falls outside the landing node, the held path takes its landing as the step. After the fix, cold:
`char ←` 1 → 15 in 1 gesture, `char →` 15 → 1, and `char ←` from 15 → 14 inside the node.

**The correction that follows a crossing can land on the seam in the OTHER frame too.** Measured 2026-09-24,
Chrome force-stopped: long-press `terms` (`9..14`), `char →`. The grab crossed to `0..2` of the paragraph, the
target was 0 (the seam), and the released walk-back reached it, but Chrome announced it as `9..15`, in the
previous node's frame. `walkBackTo` then read 15 as fifteen characters short of 0 and dragged the handle across
the whole node, which destroyed the selection. A held correction did the same once (`1 -> 9..15`, read as 15
back). So `heldCorrect` and `walkBackTo` now carry the snapshot whose node the target is counted in, and a
landing in another node is judged by `SelectionDriver.isSeamOf`. If that landing is the seam, it is the target.
Anywhere else the walk stops where it is, because correcting it would need a grow reckoned in a frame it does not
share. After the fix, four cold runs of `char →`, `char →`, `char ←`, `char ←` went 14 → 15 → 1 → 15 → 14.
That is 16 presses of 16 exact, with the seam walk-back taking 2 gestures and about 1 s. The held-correction
branch is built but has not fired again on the rig.

**From a block's last caret the next character is in another BLOCK, on another row, and a reach
along the row has nothing to enter.** Measured 2026-10-01 on the rig, a served page of one-line `<p>`
rows, `delta` (`28..33`, the END on the row's last caret): `word →` grew sideways eight times and
`char →` pushed six times, all silent, on Chrome 143 and on Chromium r1709360 alike. `crossRowDelta`
cannot help, because it only changes row inside one wrapped node. So `SelectionDriver.blockStep` finds
the neighbouring text node in the tree (`HandleLocator.adjacentNodeCaret`, geometry and length only)
and travels to its row. Three things about that had to be measured:

- **The neighbour's first caret is announced as an EMPTY range.** A hand drag of the END handle onto
 row 004's caret 0 was announced `0..0` in row 004's frame, which the pad reads as no selection, and
 every press after it said so. The same drag onto caret 1 was announced `0..1`, exactly. So a grow
 goes ONE character into the next block. A shrink back out (END at `0..1`, `char ←`) goes on to the
 previous block's END rather than stopping on that empty caret. The START edge mirrors both.
- **The order of the two moves is what makes it land.** A grab aimed straight at row 004's caret 1
 was announced `0..0`. Going straight down onto the row first (`0..33`), then sliding left onto the
 caret, was exact on `0..1`, because along the new row that slide is a shrink. A shrink back
 goes the other way round: along its own row first, then onto the other row.
- **A `<p>`'s inline text node reports the `<p>` as its parent, and the `<p>` reports NO children.**
 So the walk climbs past a parent that does not list the node. What it finds next is the next `<p>`,
 whose box is the block's (`32..688`, against the text's `32..502`). Its first per-character ask is
 refused, so the primer asks it on the announcement. Where the second ask is refused too, a one-line
 block is placed by its average, which is good for the row. The slide along the row is aimed again
 from the landing's own geometry.

Measured after the change, Chrome force-stopped before each run:

| presses | result |
|---|---|
| `char →`, `char ←` from `delta` on row 003, three cold runs | `33 -> 1` (row 004) then `1 -> 33`, 2 gestures, 0.85–1.0 s each |
| `char →` ×2, `char ←` ×3 after that | `1 -> 2 -> 1`, then `1 -> 33` back into row 003, all exact |
| `word →` ×2 from `delta` | `33 -> 4` (row 004's `row `, 1.9 s, 4 gestures), then `4 -> 7` |
| START edge from row 004's `0`: `char ←`, `char →`, `word ←` | `0 -> 32` (row 003), `32 -> 0`, `0 -> 28` (`delta`'s start) |
| `char →`, `char ←`, `word →` from row 006 into the wrapped paragraph | `33 -> 1` (`A`), `1 -> 33`, `33 -> 2` |
| the same END sequence on Chromium r1709360 | identical, press for press |

The word grow ends on the next word's START (`row ` with its space), because after the crossing the
edge is mid-word and Chrome's word walk steps on through the space (the word-walk entries below). Two
controls are unchanged. `chrome://terms`'s inline seam, which is on ONE row, went 14 → 15 → 1 → 15 → 14
in one gesture each, with no block step. And a `TextView` never takes one, because its selection
cannot leave its view (`blockStep` is Blink-only).

**A grab whose move is straight up or down takes no sideways detour.** The grab's slop detour is
horizontal, toward the destination's side. A block grow's first move has no horizontal travel, so the
detour went right. For a START at a row's first caret, that is a shrink. Measured 2026-10-13 on the rig,
Chrome 143, a served page of one-line `<p>` rows with a 16 px margin. Long-press `row` on row 002, `⇄ swap`,
`⇤ word` to `0..8`, then `← char`. The grab at x 14 detoured to x 31, and Chrome moved the START to 1 and
held it there through the move up. The press reported `Moved(0, 1)`, one character the wrong way. A
detour to the left is no better: it was clamped to x 0, and from there Chrome stopped following the drag.
Hand drags with `input motionevent` showed both, and a straight move up from the handle put the START on
row 001. So `HeldPointer.grab` skips the detour when it is short (Blink) and the move's own vertical travel
is past the slop. The page steps' held drags are vertical too, so they lost their detour as well. After
the change, Chrome force-stopped before each run:

| presses | result |
|---|---|
| `← char`, `→ char`, `← char`, `← char` from `0..8` of row 002, 3 runs | `0 -> 19` (row 001, 2 gestures, ~1.0 s), `19 -> 0`, `0 -> 19`, `19 -> 18` |
| control: END `→ char`, `← char`, `⇥ word` from `here` on row 002, 2 runs | `20 -> 1 -> 20`, then `20 -> 4`, as before |
| control: `⇟ page` ×2, `← char`, `→ char`, `⇞ page`, `⤓ end`, `← char`, 2 runs | one band each, `8 -> 7 -> 8`, `end` to row 040's 20, then `20 -> 19` |
| control: the debug target's `TextView` from `bravo` | `11 -> 12 -> 11`, `11 -> 19`, `⇟ page` `19 -> 30`, `30 -> 29 -> 30` |

**The phone confirms it (2026-10-14, OnePlus 15, Chrome 154).** Chrome announced selections the old way
(`seeded from a fresh selection`), so the extended-selection trial was not active. The page was a served
page of one-line `<p>Row 0NN has alpha bravo here</p>` rows, 20 px, `padding-top: 300px`, so each row's
text node has the `<p>`'s block-wide box (`56..1218`). Long-press `has` on row 003 (`8..11`), then `⇄ swap`
and `⇤ word` ×2 to `0..11`. A long-press on `Row` itself seeds nothing, because a first word looks like a
drag into the node, and the swap after it then refuses (`EdgeUnknown`); since 2026-10-30 a long-press after
a clearing tap seeds it (*After a swap on a selection spanning nodes*). Chrome was force-stopped before
runs 2 and 3:

| press, 3 runs of 3 | result |
|---|---|
| `← char` from row 003's first caret | grab at (24.5, 1866) `via 24.5 to 24.5`, no detour, inside the left side zone and answered; first move `-> 0..28` of row 002, then `27..28`, `Moved(0, 27, crossedNode=true)` in 2 gestures and 0.98-1.00 s; the screenshot showed the `e` of row 002's `here` and row 003's `Row 003 h` selected |
| `→ char` back | `27 -> 0` of row 003, 2 gestures, 0.81-0.84 s |
| `← char` again | `0 -> 27` of row 002, 2 gestures, 0.97-0.98 s |
| control: END on `here` (`24..28`) `→ char`, `← char`, then `⇟ page` ×2, `← char`, `→ char` | `28 -> 1` of row 004 in 2 gestures and 1.09 s, `1 -> 28`; each page one band (`scrolled 1362 of 1393`, `1799 of 1823`), its drag straight down (`via 1028.5 to 1028.5`), the column kept (`28 -> 28`); `28 -> 27 -> 28`, 1 gesture each |
| control: the same from the START on `here` (the swap carried over) | `24 -> 25 -> 24`; the first `⇟ page` crossed the anchor and moved the END from then on, and the second landed one column short (`24 -> 23`); `23 -> 22 -> 23` |

**On a real article the next block's first row is several nodes, and the step lands in the wrong one.**
Measured 2026-10-05 on the handset (Chrome 154, the extended-selection flag Disabled), on Wikipedia's
`Text_editor`. From `cost.`, the END on 143 of 143, `char →` was announced `Moved(143, 1, crossedNode=true)`
in 2 gestures and 0.96 s. But the next paragraph opens `As ` (3 characters), then the link
`source code` (11), then ` is text, …` (58). The straight-down move landed in the 58-character node,
under the handle's column, and the slide aimed at that node's offset 1. The selection grew by
`As source code ` rather than by `A`. `char ←` from there (`1 -> 11`, the end of `source code`) and
`word →` (`11 -> 3`, onto ` is`) were each exact in 1 gesture. The rig's rows were one node each, so
the rig could not show this.

**So the slide aims at the NEIGHBOUR's caret unless the move landed in the neighbour, and a landing in
any other node of the row is moved onto it.** The tree walk's answer carries the neighbour's length and
box (`NeighbourCaret`). A landing is that node when the length matches and the columns overlap. The row is
not compared, because the walk read row 002's `<p>` at y 479..517 and the announcement from inside it
gave y 525..563 for the same 33 characters. `crossedTarget` counts one character into whatever node the
edge is in, so a landing in the wrong node used to pass as the step. Now `intoTheNeighbour` moves the held
pointer by the distance between the landed handle and the neighbour's, up to twice, and lets go if the
edge is still elsewhere. Measured 2026-10-05 on the rig, Chrome force-stopped before each run, a served
page with `<p>As <a>source code</a> is text, …</p>` and `<p>Al <a>link</a> then more text after it.</p>`
under one-line rows:

| press | old build | new build |
|---|---|---|
| `char →` from `delta` into `As …`, 3 runs | slid to x 278 (` is text`'s offset 1) twice → `0..4` of ` is text`; once `0..3` of `As ` | `0..3` of `As `, walked back to `0..1`, 8 runs of 8, 3 gestures, ~1.05 s |
| `char →` from `delta` into `Al …`, 3 runs | slid to x 146 twice → `0..1` of ` then …`, i.e. grew by `Al link ` | `0..1` of `Al `, 6 runs of 6, 2 gestures, ~1.0 s |
| `char ←` back out of `As ` / `Al ` | not measured | `1 -> 33` of the row above, 9 of 9 |
| one-line rows, `char →`, `char ←` ×2, `word →` | as before | `33 -> 1 -> 33 -> 32 -> 33`, 3 runs of 3 |
| `word →` ×2 from `delta` into `As …` | not measured | `33 -> 3` (all of `As `), then `3 -> 6` |

The correction move itself fired only in one run of a build whose node test also compared rows and so
misread row 002 as another node: from `0..2` it moved the pointer 18 px and landed on `0..1`, the
target, in one move. No landing in a wrong node has occurred with the final test, so that branch is
unproven against a real wrong node.

**The phone confirms the slide (2026-10-05, OnePlus 15, Chrome 154.0.8037.92 with the extended-selection
flag Disabled, `en.m.wikipedia.org/wiki/Text_editor`).** This was the same case that failed on the phone before.
Long-press `cost` (`138..142`), then `char →` to 143 in 1 gesture and 0.73 s. Then `char →` again: the
straight-down move landed in the 58-character ` is text, …` node (`0..19`) and logged `landed in another
node ... sliding to the neighbour's caret`. The slide then landed on `0..1` of the 3-character `As `, and
the screenshot showed `A` highlighted and nothing else. That took 2 gestures and 0.95-0.97 s. `char ←` from
there logged `srcLen=3` and went `1 -> 143`, back onto `cost.`, in 2 gestures and 0.82-0.85 s. Each
direction worked 3 runs of 3. On the phone the slide alone was enough. The correction move (`moving the
pointer`) never fired, so it is still unproven against a real wrong node.

**When the next block's text starts RIGHT of the handle's column, the move down lands on its first
caret, and the slide onto caret 1 is a grow, so it goes on to the row's far end first and slides back.**
Measured 2026-10-14 on the rig, Chrome 143, a served page of one-line `<p>`s, each followed by an `<h2>`
indented with `padding-left` (`margin-top: 160px`, so both are on screen). The tree walk's neighbour is
the `<h2>`, whose box is its padding box (`21..576`), not its text (`576..720`). From a paragraph's last
caret, `→ char` went straight down at the handle's column, x 466, and landed on `0..0` of the heading's
text node. That is the heading's first caret, left of the text. The slide right to x 614 was a grow from
a word's start, which Chrome holds, so it stayed on `0..0`, and the lift collapsed the selection
(`HandleLost`, then "the pad cannot see a selection"). `intoTheNextBlock` now hands an empty landing
whose length is the neighbour's to `pastTheNearCaret`. That moves the held pointer to the landing's own
row end (a grow, `0..8`), then back onto caret 1 aimed by the landing's own geometry (a shrink), which is
what `intoTheBlock` does for a page drag. The neighbour is then rebuilt from the landing, so its padding
box is never used again. Chrome force-stopped before each run:

| press | old build | new build |
|---|---|---|
| `→ char` from `charlie.`'s end (36) into `Encoding 1`, 3 runs | `0..0`, then `HandleLost` in 868 ms, 2 gestures | `36 -> 1` in 1.34-1.41 s and 4 gestures (the slide lands on 3 and walks back released) |
| then `→ char`, `← char`, `← char` | blind | `1 -> 2 -> 1`, 1 gesture each, then `1 -> 36` back into the paragraph, 2 gestures |
| `⇥ word` from 36 | not measured | the same crossing, then the word walk to `0..7`; `Encoding` ends at the screen's edge, so its last caret cannot be aimed at |
| START mirror: `Go far now` indented above `Para 1 is short.`, START on its 0, `← char`, `→ char`, `← char` | not measured | `0 -> 15 -> 0 -> 15`, 2 gestures each. The move up lands on `0..16`, not empty, so the new path does not fire |
| controls: one-line rows `here` `→ char`, `← char`, `⇥ word`; the debug target's `TextView` from `bravo` | as before | `28 -> 1 -> 28`, `28 -> 4`; `11 -> 12 -> 11`, `11 -> 19` |

**The phone confirms it (2026-10-14, OnePlus 15, Chrome 154).** Chrome announced selections the old way
(`seeded from a fresh selection`), so the extended-selection trial was not active. The rig's page zooms
out on the phone, and there the heading's text starts left of the paragraph's end. So the page was
reshaped: `<p>Para N has charlie.</p>`, each followed by an `<h2>Encoding N</h2>` with
`padding-left: 210px` (26 px bold, `margin-top: 160px`). The paragraph ends at about x 607 and
`Encoding` starts at about x 795, and `1` wraps onto a second line. Chrome was force-stopped and the
service rebound before each run. Long-press `charlie` (`11..18`), then:

| press, 3 runs of 3 | result |
|---|---|
| `→ char` | `18 -> 19`, 1 gesture, 0.73-0.74 s |
| `→ char` | `the move onto its row left the edge on the neighbour's near caret — on along its row to (1248.0, 2186.0) first, then back`, then `along the row -> 0..8, then back to (874.5, 2186.0) -> 0..1`, `Moved(19, 1, crossedNode=true)` in 3 gestures and 1.21 s; the screenshot showed `charlie.` and the heading's `E` selected |
| `→ char`, `← char`, `← char` | `1 -> 2 -> 1`, 1 gesture each, then `1 -> 19` back into the paragraph, 2 gestures, 0.91-0.95 s |
| control: one-line rows, `here` on row 002, `→ char`, `← char`, `⇥ word`, 1 run | `28 -> 1 -> 28`, 2 gestures each; `28 -> 4` in 6 gestures, with no move along the row |

No press ended `HandleLost` or said `cannot see a selection`.

**On a cold Chrome the tree walk places that heading's first caret by its PADDING box, so the move
lands on its second line, and the landing is read as the heading's text by its length and rows.** The
`<h2>`'s first per-character asks can both be refused, and then `adjacentNodeCaret` falls back to the
box's average. The box is `Rect(21, 909 - 576, 991)`, the padding box, so the caret came out at its
LEFT edge and its bottom, `(76.5, 991)`, which is left of `1` on the heading's second line. The move
there landed on `0..9` of the heading's text node (`Rect(576, 909 - 720, 991)`). `NeighbourCaret.holds`
compares columns, which do not overlap, so the corrections were aimed by the padding box, off the
screen (x -405, then -904.5), and the press ended `Moved(36, 9)` with `Encoding ` selected. Now
`NeighbourCaret.isTextBesideBox` takes a landing with the neighbour's length and the same top and bottom
as the neighbour, in other columns, as the neighbour, and it goes through `pastTheNearCaret`. The slide
back onto caret 1 now takes the caret's own row when that differs from the pointer's (`caret 1 is -41.0px
off the row the pointer is on`). Measured 2026-10-14 on the rig, Chrome 145.0.7632.218 force-stopped
before each run, long-press `charlie` in `Paragraph 1`:

| presses | before | after |
|---|---|---|
| `⇥ word` ×2, 6 runs | padding-box placement in 2 of 6, `Moved(36, 9)`, `Encoding ` selected | padding-box placement in 4 of 6, each `0..9 -> 0..10 -> 0..1`, then the word walk to 7 (the screen's edge), 9 gestures; the other 2 measured, unchanged (10 gestures) |
| `→ char` ×2, `← char` ×2, 15 runs | not measured | `35 -> 36 -> 1 -> 36 -> 35` in all 15, the crossing in 3-4 gestures; the padding-box placement in 4 of them |
| controls: one-line rows, `bravo` `⇥ word`, `→ char`, `← char`, `⇥ word`, 2 runs; the debug target's `TextView` from `bravo` | as before | `23 -> 28 -> 1 -> 28 -> 4`; `11 -> 12 -> 11`, `11 -> 19` |

An earlier batch of 4 `→ char` runs, whose logs were not kept, ended two presses `HandleLost` (the
second `→ char` once, and a `← char` once). 15 logged runs after it did not repeat either.

**The phone has no regression, but the padding-box placement never happened there, so the fix's branch
did not fire (2026-10-14, OnePlus 15, Chrome 154.0.8037.127).** Chrome announced selections the old way
(`seeded from a fresh selection`), so the extended-selection trial was not active. The rig's page zooms
out on the phone, so it was reshaped: `<p>Para N has charlie.</p>` and `<h2>Encoding N</h2>` with
`padding-left: 210px` and `padding-top: 120px`. `Encoding` starts at about x 795, right of the END's
column (x 609), and `1` wraps. On the phone the heading's text node reports the `<h2>`'s block-wide box
(`Rect(56, 1397 - 1218, 1614)`), and the tree walk finds that same box. So the walk and the landing
cannot disagree about which box is the text's. Chrome was force-stopped and the service rebound before
each run. Long-press `charlie` (`11..18`), then:

| presses | result |
|---|---|
| `→ char` ×2, `← char` ×2, 4 runs of 4 | `18 -> 19 -> 1 -> 19 -> 18`; the crossing landed on `0..0` and went `along the row -> 0..8, then back … -> 0..1` in 3 gestures and 1.2 s; the step back out took 2 gestures |
| `⇥ word` ×2, 3 runs of 3 | `18 -> 19` (the block's last caret) in 1 gesture, then `19 -> 8` in 11 gestures and 3.6 s; the screenshot showed `charlie.` and `Encoding` selected |

In every run the walk read the heading's first caret as measured (`puts the caret at (847.0, 1506.0)`,
the first line's bottom), never by its average, so `isTextBesideBox` is still shown only on the rig.

**An END on the caret after a node-ending wrap space has no handle, so a step skips that caret.**
On the phone (2026-10-14, Wikipedia's `Text_editor`) the lead's `, such as ` (10 characters, one line)
ends in the space the line wraps at, and the link `Notepad` starts the next line. From `as` (`7..9`),
`→ char` found no rung: the node is one line, so `crossRowDelta` declines, and 9 is not its outer caret,
so `blockStep` and `inlineNeighbour` decline. Six pushes along the row announced nothing. The rig
reproduces it with a served `<p><a>Simple text editors</a>, such as <a>Notepad</a>, are common on
desktops.</p>` (20 px, 16 px margins), which wraps after `as `. Hand drags (`input motionevent`) show
the trap:

- Straight down from the END handle, then left onto `Notepad`'s first caret, landed on `7..10`. That
  is the caret after the space, and Chrome then drew no END handle. A drag from where it would be, at
  the line's end or at the next line's start, touched the page (the second collapsed the selection),
  and every press after it ended `ColumnUnknown`.
- From `0..1` of `Notepad`, a drag back onto its caret 0 was announced `7..10` again.
- A START on that caret IS drawn, at the next line's start, and is announced `0..len` in `Notepad`'s frame.

So for the END the caret is skipped. `blockStep` also leaves the node from one short of its end when
the last character has no box and the one before it has (`HandleLocator.outerIsWrapSpace`, asked twice
so a cold node does not pass). It goes one character into the next node, past the space. The mirror is
`← char` from `0..1` of `Notepad`: `adjacentNodeCaret` reads the previous node's last caret from the
character inside the space and marks it `pastWrapSpace`. The target is then counted one further
(`blockTarget`), so the step lands on 9, not 10. The START keeps the plain block step. Measured
2026-10-14 on the rig, Chrome 143 force-stopped before each run:

| press | before | after |
|---|---|---|
| `→ char` ×2, `← char` ×2 from `as`, 6 runs | `Moved(9, 9)` in 2.5 s and 8 gestures | `9 -> 1` (`Notepad`'s `N`, 2 gestures, ~1.0 s) `-> 2 -> 1 -> 9` (2 gestures, ~0.9 s) |
| `← char` from a hand drag onto `0..1` of `Notepad` | `Moved(1, 9)` in 2.8 s and 9 gestures (it wanted 10) | `1 -> 9` in 2 gestures |
| `⇥ word` from `as`, 4 runs | `HandleLost` | `9 -> 2` of `, are …`, the next word's start, as the word walk ends on Chrome; 9 gestures, ~3.1 s |
| START: `⇄ swap`, then `→ char` from 9, `← char` ×2 | not measured | `9 -> 0` of `Notepad` (2 gestures), `0 -> 9`, `9 -> 8` |
| controls: `have` wrapping inside one node; row 002's `here` into the next block; the debug target's `TextView` | as before | `36 -> 37 -> 36`, `⇥ word` `36 -> 45`; `28 -> 1 -> 28`; `11 -> 12 -> 11`, `11 -> 19` |

The row 002 `⇥ word` went `28 -> 5`, inside `Simple`, on the old build too. That is a word walk defect
of its own and is tracked separately.

**The phone confirms it (2026-10-14, OnePlus 15, Chrome 154.0.8037.127, `en.wikipedia.org/wiki/Text_editor`
at its top).** Chrome announced selections the old way (`seeded from a fresh selection`), so the
extended-selection trial was not active. The lead wraps after `, such as ` (10 characters, `Rect(780, 1366 -
997, 1436)`), and `Notepad` (7, `Rect(56, 1457 - 273, 1527)`) starts the next line. Chrome was force-stopped
and the service rebound before each run:

| press, 3 runs of 3 | result |
|---|---|
| long-press `as` (`7..9`), `→ char` | `the edge is on its block's last caret but for the wrap space`; the move straight down landed in a 1-character citation node (`Rect(427, 1450 - 448, 1506)`), and the slide moved it onto `0..1` of `Notepad`, `Moved(9, 1, crossedNode=true)` in 2 gestures and 1.0 s; the screenshot showed `as N` selected with the END handle under the `N` |
| then `→ char`, `← char`, `← char` | `1 -> 2 -> 1`, 1 gesture each; then `adjacent: … one in: its last character is a wrap space`, `1 -> 9`, 2 gestures, 0.8 s |
| `⇥ word` from `as` | the same crossing, then the word walk `1 -> 7`, `Moved(9, 7, crossedNode=true)` in 7 gestures and 2.4 s; `as Notepad` selected. On the phone the `.` after `Notepad` is a node of its own, so the walk ends on the link's end |
| START: long-press `such`, `→ char` ×4 (`6 -> 9 -> 1`), `⇥ word`, `⇄ swap`, a hand nudge of the START to 3, `→ char` ×7, `← char` | `3 -> 4 -> … -> 9`, 1 gesture each; then the plain block step, `9 -> 0` of `Notepad` in 2 gestures and 0.8 s (`Notepad` alone selected); `← char` `adjacent: … read from the character inside its wrap space`, `0 -> 9`, 2 gestures, 1.0 s |

No press ended `HandleLost`, said `cannot see a selection` or took six silent pushes.

**A superscript's box sits above its line, so "another row" means more than half a line away.**
`blockStep` used to call any neighbour whose bottom differed by more than 1 px another row. A `<sup>`
node's box ends above the line's: on a served `…<span>debugging environment</span>.<sup>[4]</sup> More
text after.` at 20 px, `[4]` ended at y 1029 and the `.` before it at 1045. So `char ←` from `0..1` of
`[4]` was taken as a step into the previous block. The first move landed correctly on `0..1` of the `.`,
but the second move, down onto the `.`'s row, landed in ` More text after.`. The press ended
`Moved(1, 21)` in 4 gestures and 2.3 s. `onTheSameRow` now also calls a gap under half the shorter
one-line box's height the same row. Rows of 38 px sit 46 px apart, so it does not merge them. It falls
back to the 1 px test where either box wraps. Measured 2026-10-13 on the rig, Chrome 143 force-stopped
before each run:

| press | old build | new build |
|---|---|---|
| `char ←` from `0..1` of `[4]`, with the refusal marker | block step, landed in ` More text after.`, 4 gestures | `the same row`, onto `0..1` of `.` in 1 gesture, ~0.6 s, 3 runs of 3 |
| the `char ←` after it | not measured | back to 21 of `environment`, 1 gesture |
| the same presses with the platform answering | not measured | identical, 1 run |
| controls: `char →`, `char ←` across one-line rows 003/004, `word →` into row 004 | as before | `33 -> 1 -> 33`, 2 gestures each; `word →` `33 -> 4` |
| control: the debug target's `TextView` from `bravo` | as before | `11 -> 12 -> 11`, `word →` `11 -> 19` |

A move that ends in another node is now always reported as a crossing (`perform`'s report), because
two nodes' offsets say nothing next to each other. That `char ←` is `0..1` of `[4]` to `0..1` of `.`,
which read as `Moved(1, 1)`, "didn't move", and would have stopped a repeat run.

**The phone confirms it (2026-10-14, OnePlus 15, Chrome 154.0.8037.127, `en.wikipedia.org/wiki/Text_editor`).**
Chrome announced selections the old way (`seeded from a fresh selection`), so the extended-selection
trial was not active. On the phone the shapes differ from the rig's. ` environment.` is one 13-character
node with its `.`, `Rect(318, 1779 - 661, 1849)`, and `[4]` is three 1-character nodes whose boxes end
21 px above it (`[` is `Rect(658, 1775 - 679, 1828)`). A long-press on `environment` selected
`environment.[4`, and every per-character ask on the reference was refused, with the caret wait
running its whole second. Then `← char` three times:

| press | result, 3 runs of 3 |
|---|---|
| `← char` from `0..1` of `4` | onto `0..1` of `[`, `Moved(1, 1, crossedNode=true)` in 1 gesture, 1.6 s |
| `← char` from `0..1` of `[` | `next block: the neighbour's row is 21.0px off this one's, under half a line — the same row`, onto `1..13` (the seam, after the `.`), 1 gesture, 1.6-1.7 s; the status line read `moved into another block` |
| `← char` from 13 | `13 -> 12`, the end of `environment`, 1 gesture, 0.57 s |

No press logged `next block: the edge is on its block's first caret`, `HandleLost` or `cannot see a
selection`, and the screenshots showed one character fewer selected each time.

**Chrome draws a superscript caret's handle at its LINE's bottom, not the superscript box's, so a
row change out of one can land a line too far.** Chrome keeps the finger's offset from its own handle
and hit-tests at the handle's midline, so a row change has half a line of slack. The pad's delta comes
from the superscript's box, which ends above the line. On the handset (2026-10-14, Wikipedia's
`Text_editor`) `→ char` from `0..1` of `]` in `Notepad.[1][2][3]`, back down into the Mousepad caption
whose `Editors like ` holds the anchor, landed on the caption's second line, past the anchor:
`Moved(0, 18)` in 2 gestures, the selection on `Mousepad, shown here, are`, in 1 run of 2. The rig
reproduces it with `Lead text row is here.<sup><a><span>[</span>1<span>]</span></a></sup>` above the
served thumbnail page, the `<sup>` styled `vertical-align:12px; font-size:11px`. Its box ended at y 329
and its line at 355, and Chrome drew the START handle at about 355..395. Hand drags (`input motionevent`)
onto the caption's row changed line between 10 and 18 px past the aim, on a 33 px line. A plain
`<sup>` (14 px gap) stayed on line 1. So `intoTheNeighbour` now does two more things when a block step
lands in a node other than the neighbour:

- **It locates the landing with the pointer held** (`locateHeld`), re-asking every 100 ms for up to
  1 s. The caption's wrapped tail was cold, and the press used to let go there.
- **A SHRINK moves back a row as well** (`ontoTheNeighbour`), by the gap between the landed handle and
  the neighbour's, when that gap is half the neighbour's line or more in the direction of travel. A
  grow keeps its row, because its neighbour's row can come from a block's box.

Measured 2026-10-14 on the rig, Chrome 143 force-stopped before each run. Long-press `like`, `⇄ swap`,
`⇤ word` to `0..12`, then the presses below:

| press | old build | new build |
|---|---|---|
| `← char` from the caption's caret 0 | onto `]`, 2 gestures | the same, 3 runs of 3 |
| `→ char` back | `18..63` of `, shown here, …` on line 2, `letting go`, `Moved(0, 18)` in 2 gestures, `Mousepad, shown here, are` selected; 1 run of 1 | landed on line 2, `located after 100ms`, the pointer moved 34 px up, `0..12`, 3 gestures, 2.3 s; `Editors like` selected; 4 runs of 4 |
| then `→ char`, `← char` | not reached | `0 -> 1 -> 0`, 1 gesture each, 3 runs of 3 |
| control: the page without the `<sup>`, the same presses, 2 runs | `0 -> 21 -> 0`, `0 -> 1 -> 0` | the same |
| control: one-line rows, END `→ char`, `← char`, `⇥ word`; START `← char`, `→ char`, `← char`, 2 runs | `29 -> 1 -> 29`, `29 -> 4`; `0 -> 28 -> 0 -> 28` | the same |
| control: the debug target's `TextView` from `bravo` | `11 -> 12 -> 11`, `11 -> 19` | the same |

**The phone runs the fix with no regression, but its step back did not land on the second line, so the
correction did not fire there (2026-10-14, OnePlus 15, Chrome 154.0.8037.127,
`en.wikipedia.org/wiki/Text_editor`).** Chrome announced selections the old way (`seeded from a fresh
selection`), so the extended-selection trial was not active. Chrome was force-stopped and the service
rebound before each run. The page was scrolled about 700 px by hand, which hid the omnibox and put the
caption at y 1590..1646, above the pad. Long-press `like` seeded `8..12`, then `⇄ swap` and `⇤ word`
went `8 -> 0` in 4 gestures:

| press, 3 runs of 3 | result |
|---|---|
| `← char` from the caption's caret 0 | `first move -> 0..1`, which landed in `Notepad.`'s `.` node and slid on along the row, ending on the last `]` of `[3]`. That was `Moved(0, 0, crossedNode=true)` in 2 gestures and 1.06 s. The screenshot showed `]` and the image selected through `Editors like` |
| `→ char` back | `first move -> 0..1, then to (164.5, 1691.0) -> 0..12`, landing on the caption's first line, `Moved(0, 0, crossedNode=true)` in 2 gestures and 1.87-1.90 s. `Editors like` was selected and the image was not |
| then `→ char`, `← char` | `0 -> 1 -> 0`, 1 gesture each, 0.58-0.76 s |

None of the runs logged `in another node ... back onto the neighbour's row`, `located after` or `letting go`.
On the phone the move down lands on the caption's first row, unlike the rig's line 2, so
`ontoTheNeighbour` is still proven only on the rig.

**A char grow from a node's outer caret into the next node ON THE SAME ROW aims at that node's first
character, not by the node it leaves.** The `char →` from `environment`'s end used to reach 20 px,
`environment`'s average, past the 12 px `.` node, and the grab's slop detour (17 px here) went further
still. It landed on `0..1` of `[4]`, two characters on, and `crossedTarget`, which takes the two nodes
to be adjacent, took that as the step. `SelectionDriver.inlineNeighbour` now finds the next text leaf
where `blockStep` declines because it is on the same row, and the grab aims one character into it. A
landing in any other node is moved onto it by `intoTheNeighbour`, the block step's correction. Measured
2026-10-13 on the rig, Chrome force-stopped before each run, `→ char` ×2, `← char` ×2 from `environment`:

| run | before | after |
|---|---|---|
| Chrome 143, refusal marker on | `21 -> 1` of `[4]`, 4 runs of 4 | `21 -> 1` of `.` `-> 1` of `[4]` `-> 1` of `.` `-> 21`, 1 gesture each, 3 runs of 3 |
| Chrome 143, marker off | not measured | the same, 3 runs of 3 |
| Chromium 157, marker off | not measured | the first press onto `.`, 1 gesture; the next two are the Chromium 157 defects above, unchanged |
| control: `chrome://terms` seam, `→ char` ×2, `← char` ×2 from `terms` | `14 -> 15 -> 1 -> 15 -> 14` | the same, now through the new aim, 3 runs of 3 |
| control: one-line rows, `→ char`, `← char`, `⇥ word` from `delta` | `33 -> 1 -> 33`, `33 -> 4` | the same (the block step), 2 runs of 2 |
| control: the debug target's `TextView` | `11 -> 12 -> 11`, `11 -> 19`; `→ char` from `echo` `AtDocumentEdge` | the same |

The correction move did not fire in these runs: the aimed grab landed in the right node every time.

**The phone confirms it (2026-10-14, OnePlus 15, Chrome 154.0.8037.127, `en.wikipedia.org/wiki/Text_editor`).**
Chrome announced selections the old way, so the extended-selection trial was not active. There ` environment.`
keeps its `.`, but the lead's `Notepad.[1][2][3]` does not: `Notepad` (7 characters, a link, `Rect(56, 1457 -
273, 1527)`), then a 1-character `.` node, then `[`, `1`, `]` as 1-character nodes whose boxes end 21 px higher.
Long-pressing the link opens its context menu, so long-press `as` on the line above and drag the END by hand
(`input swipe 1028 1485 285 1580 1200`) onto `0..7` of `Notepad`. Then, 3 runs of 3, the last with Chrome
force-stopped first:

| press | result |
|---|---|
| `→ char` from `0..7` | `inline: leaving the node for the next one on its row (1 chars)`, onto `0..1` of the `.` (`srcLen=1`), `Moved(7, 1, crossedNode=true)` in 1 gesture, 0.71-0.76 s; the screenshot showed `Notepad.` selected and not `[` |
| `→ char` again | `the same row`, then `inline:` onto `0..1` of `[`, 1 gesture, 1.8 s with the caret wait; no `inline: push`, so the phone keeps a caret inside `[1]`, as Chrome 143 does |
| `← char`, `← char` | back onto the `.`, then onto `0..7` of `Notepad`, 1 gesture each |

The correction move (`moving the pointer`) did not fire, so it is still unproven against a real wrong node.

**Chromium 157 announces an END on an inline seam from the node AFTER it, as `0..0`.** The END's frame
in a node without the anchor is `0..focus`, so a focus on that node's first caret is an empty range,
and the pad read it as no selection. Measured 2026-10-13 on the rig, Chromium r1709360 with the refusal
marker, the same served page: long-press `environment` (`10..21`), `→ char`. The held grab moved the END
exactly one character, past the `.`, and Chromium announced it as `0..0` of `[4]` (`srcLen=3`). The press
ended `HandleLost`, and every press after it said "the pad cannot see a selection". So
`SelectionDriver.endBeforeSeam` reads such an END as the last caret of the text leaf before it in tree
order (`HandleLocator.textLeafBefore`): `0..length`, or `anchor..length` when that leaf holds the
anchor. It does so only when that leaf is on the same row, by bottoms or by tops within half the
shorter box, so a wrapped node's first line counts. A block's first caret is announced `0..0` too, and
its handle is on its own row, so that one is left alone. As with the START's `0..0`, `perform` believes
the reading only while the toolbar is up. Chromium force-stopped before each run:

| press | before | after |
|---|---|---|
| `→ char` from `environment`, marker on, 3 runs (one after `⇄ swap` ×2) | `0..0` of `[4]`, `HandleLost`, then blind | `0..0` of `[4]` read as `0..1` of `.`, `Moved(21, 1)`, 1 gesture, 0.73-0.89 s |
| `← char` back, then `→ char` again | not measured | `1 -> 21` in 2 gestures, then `21 -> 1` again |
| the same `→ char`, marker off | not measured | identical, 1 gesture |
| control: Chrome 143, marker off: `→`, `→`, `←`, `←` | not measured | `21 -> 1` (`.`) `-> 1` (`[4]`) `-> 1` (`.`) `-> 21`, 1 gesture each, with no re-homing |
| control: one-line rows on Chromium 157, `→ char` across rows 003/004 and back | as before | `33 -> 1 -> 33`, 2 gestures each, with no re-homing |

**The phone's Chrome does not announce that seam as `0..0`, and nothing there regressed (2026-10-14,
OnePlus 15, Chrome 154.0.8037.127, `en.wikipedia.org/wiki/Text_editor`).** Chrome announced selections
the old way, so the extended-selection trial was not active. On the phone the `.` is inside the
13-character ` environment.` node, so the seam before `[4]` is that node's last caret. A long-press on
`environment` sometimes selected `environment.[4` (`0..1` of the `4` node), so the END was walked back
with `← char` ×3: `4` → `[` → `1..13` → `1..12`. Then:

| press, 3 runs of 3 | result |
|---|---|
| `→ char` from `1..12` | `1..13` of ` environment.`, `Moved(12, 13)` in 1 gesture, 0.72-0.73 s; the screenshot showed `environment.` selected and the status line `moved 12 → 13` |
| the next `→ char` | `inline: leaving the node for the next one on its row`, onto `0..1` of `[`, 1 gesture, 0.71-0.74 s |
| `← char`, `← char` | `1 -> 13` (the seam, in ` environment.`'s frame), then `13 -> 12`, 1 gesture each |

No press logged `an END announced 0..0` or `the pad cannot see a selection`. So `endBeforeSeam` did not
fire on the phone, and the rig's Chromium 157 remains the only place it has.

**Chromium 157 keeps no handle position INSIDE `[4]`, so from the `.` the smallest step is to `[4]`'s
end.** The grab aimed one character into `[4]` was announced `0..0` of `[4]`, the same caret it started
on. The held correction then counted its target in the `.`'s 1-character frame, as 2, and the snap-through,
sized by the `.`'s 12 px, pushed on to `0..1` of ` More text after.`, past `[4]` and the space, 2 runs of 2.
Released drags by hand (`input swipe`, the END handle 18 px right of its caret, `[4]` at x 460..500)
show the shape. From the seam, drags to x 500 and 510 stayed on the seam, and one to 520 put the edge on
`[4]`'s end. From that end, drags back to 500, 494 and 488 all went back to the seam, and one to 506 stayed.
So `SelectionDriver.throughTheNeighbour` pushes the held pointer on by the NEIGHBOUR's average character,
never past its far caret, until the edge leaves the seam. `backFromTheSnap` then shrinks back toward the
neighbour's first character with the pointer still down. Where that lands back on the seam, it puts the
pointer back where the snap was and takes the neighbour's end as the step. Measured 2026-10-13 on the rig,
Chromium force-stopped before each run, long-press `environment`, then `→ char` ×2 and `← char` ×2:

| run | before | after |
|---|---|---|
| Chromium 157, marker off, 3 runs | `21 -> 1` (`.`) `-> 1` of ` More text after.`, 3-4 gestures | `21 -> 1` (`.`) `-> 3` (`[4]`'s end, 4-5 gestures, 1.4-1.6 s) `-> 1` (`.`, 1 gesture) `-> 21` |
| Chromium 157, refusal marker on, 2 runs | the same skip | the same as marker off |
| control: Chrome 143, 2 runs | `21 -> 1 -> 1 -> 1 -> 21`, 1 gesture each | unchanged, never enters the push |
| control: one-line rows on Chromium 157, `→ char`, `← char`, `⇥ word` from `delta` | `33 -> 1 -> 33`, `33 -> 4` | the same in the runs whose first press grabbed (see below) |
| control: the debug target's `TextView` from `bravo` | `11 -> 12 -> 11`, `11 -> 19` | the same |

A shrink from `[4]`'s end lands on the `.`'s end, which is the same seam, so the two presses mirror each
other.

**The GRAB can snap there too, and it goes through the same judgement.** After `→ char` ×3 to ` More`
and `← char` ×2 back to the `.`'s end, the `→ char` grab from x 480 to 490 landed straight on `[4]`'s end.
The held correction then lifted for a walk of two, and the released walk-back went back to the seam:
`Moved(1, 1)`, "didn't move". Now a grab that lands in the inline neighbour goes to `backFromTheSnap`.
Measured 2026-10-13 on the rig, Chromium r1709360, no marker, Chromium force-stopped before each run: that
press went `1 -> 3` in 3 gestures and 2.2 s, 3 runs of 3 (it logs `the app keeps no caret between the seam
and 3`). The whole sequence went `21 -> 1 -> 3 -> 1`, `1 -> 3 -> 1`, `1 -> 3 -> 1`. The controls are
unchanged: Chrome 143 went `21 -> 1 -> 1 -> 2 -> 1 -> 1`, and the debug target's `TextView` went
`11 -> 12 -> 11`, `11 -> 19`. Three of the five rows runs ended their first press before any of this code ran. On a cold
Chromium the `<p>`'s text node reported the block's box, so the END was aimed by its average at x 706,
inside the right edge zone. One run grabbed there and ended `HandleLost`, and two refused with `InEdgeZone`.

**A short phrase that starts late on a line and wraps passes the one-line test, and its box then puts
its first carets on its LAST line.** ` More text after.` after `[4]` is `(32, 997 - 678, 1093)`: two lines,
each across the whole width, so its 17 characters average 38 px over a 96 px box, a ratio of 0.4, which
the one-line test reads as one line. Wrapping did not divide the width, so nothing about the shape
says it wraps. Where Chromium had not measured it, its first caret was placed by that average at x 70
and at the box's bottom, on the second line. A `→ char` from `[4]`'s end then took it for another row,
took the block step, and grew into the next paragraph (`Moved(3, 27)`). A `← char` from its `0..1`
grabbed at y 1121, on the second line, with the handle drawn on the first, and ended `HandleLost`.
Three fixes, all in `HandleLocator`:

- **The neighbour's caret is read at the seam** (`seamCaret`) when the neighbour's box is half again
  taller than the source's one-line box, starts on its row (tops forward, bottoms backward, within half
  its height), and reaches back past the seam. A node that stays on the row never does that.
- **An unmeasured caret inside such a node is placed along the row it continues** (`rowContinuedFrom`):
  from the end of the node before it, by that node's average, and refused where that runs past the box.
  The step is sized by the same average (`seamAverage`).
- **A measured caret a line above a one-line box's bottom gives the row** (`measuredRowAbove`), where
  the row used to stay `bounds.bottom` regardless.

Measured 2026-10-13 on the rig, Chromium r1709360 force-stopped before each run, long-press
`environment`, then the presses below:

| run | before | after |
|---|---|---|
| `→ char` ×3, marker on or off | `21 -> 1 -> 3`, then `3 -> 0` of the next paragraph, via `0..27` (marker off) | `21 -> 1 -> 3 -> 1` of ` More`, the last in 1 gesture, 8 runs of 8 |
| then `← char`, `→ char`, `← char`, `← char`, marker on | `← char` `HandleLost`, then blind | `1 -> 3` (`[4]`'s end) `-> 1 -> 3 -> 1` (`.`), 1 gesture each, 2 runs of 2 |
| `→ char` ×4, `← char` ×2, `→ char`, `← char`, marker off | `← char` from `0..1` grabbed at y 1121, `HandleLost` | `21 -> 1 -> 3 -> 1 -> 2`, `2 -> 1 -> 3`, `3 -> 1`, `1 -> 3`, 2 runs of 2 |
| control: Chrome 143, `→ char` ×3, `← char` ×2 | `21 -> 1 -> 1 -> 2 -> 1 -> 1` | the same |
| control: one-line rows, `→ char`, `← char`, `⇥ word` from `delta`, Chrome 143 | `33 -> 1 -> 33`, `33 -> 4` | the same |
| control: the debug target's `TextView` from `bravo` | `11 -> 12 -> 11`, `11 -> 19` | the same |

On Chromium the rows control's first `→ char` ended `HandleLost` at x 706, the cold `<p>` box defect
above; its `← char` and `⇥ word` were exact.

**The phone confirms the step into the wrapped phrase and back (2026-10-14, OnePlus 15, Chrome 154.0.8037.127).**
Chrome announced selections the old way (`seeded from a fresh selection`), so the extended-selection
trial was not active. The page was a served copy with Wikipedia's citation markup:
`<p>Editors run code and provide a <span>debugging environment</span>.<sup><a><span>[</span>4<span>]</span></a></sup>
More text after it, which wraps.</p>`, 20px, `padding-top: 300px`. On the phone `[`, `4` and `]` are 1-character
nodes, and ` More text after it, which wraps.` is 33 characters at `Rect(56, 1607 - 1207, 1775)`. It starts on
`]`'s row and wraps onto a second line. Chrome was force-stopped before each run. Long-press `debugging`, then `⇥ word`
to 21, then the presses below:

| press, 3 runs of 3 | result |
|---|---|
| `→ char` ×4 | `21 -> 1` (`.`) `-> 1` (`[`) `-> 1` (`4`) `-> 1` (`]`), 1 gesture each |
| `→ char` from `]`'s end | the held grab at y 1712 on the first line, onto `0..1` of the 33-character phrase (the space after `[4]`), 1 gesture, 1.77 s with the caret wait; the caret came from `at the seam: it wraps on from this node's row` in 2 runs and was measured in 1 |
| `← char`, `→ char`, `← char`, `← char` | `0..1` of `]`, then the phrase, then `]`, then `4`, 1 gesture each; each `← char` from the phrase logged `the measured caret is on a line above the box's bottom (1691.0 against 1775) — the box wraps` and took 0.58-0.59 s |

No press ended `HandleLost` or went into the next paragraph, and the screenshot after the step showed `[4]` and
the space selected. With a BARE `<sup>[4]</sup>` on the same page, the phone's Chrome announced every edge at
that seam from the `<p>` itself (`srcLen=0`), and the pad went blind. That is the next entry.

**A selection can be announced from a node with no text of its own, in that node's frame, and it is
re-homed onto the text leaf that holds the focus.** On the phone (2026-10-14, Chrome 154.0.8037.127, the
old announcement in effect), a served `<p>Editors run code and provide a <span>debugging
environment</span>.<sup>[4]</sup> More text after it, which wraps.</p>` was announced from the `<p>`:
an `android.view.View` with `srcLen=0` and the paragraph's box. Its offsets count the `<p>`'s text
leaves end to end: `Editors run code and provide a ` (31), `debugging environment` (21), `.` (1),
`[4]` (3), ` More text after it, which wraps.` (33). So a long-press on `environment` came as `41..55`,
which is `environment.[4`. The highlight covered `[4` above the line. A `→ char` from `.` landed on
`31..54`, one character into `[4]`, where it was aimed. The pad has no node to aim by there, so every
press after it ended `HandleLost` in about 410 ms with 1 gesture. With Wikipedia's citation markup
(`[`, `4`, `]` as nodes of their own) the same steps were announced from the leaves.

`SelectionObserver.inTextLeaf` now walks such a node's text leaves in tree order, sums their lengths,
and rewrites the range into the leaf holding the focus, in the shape the old event had: `anchor..focus`
when the anchor is in that leaf too, `0..focus` when it is not. A focus on a seam is in both leaves.
An END (the focus after the anchor) goes in the leaf before it, because a `0..0` in the leaf after reads
as no selection, and a START goes in the leaf after it, at its offset 0. A walk that meets an image or a
control leaves the announcement as it arrived. Chrome's image link, a `View` with no text over an `Image`
with a file name, is announced as `0..0` and has its own rule in the driver. An extended selection
whose focus is a text offset in such a node is read the same way. That shape has not been seen.

**The rig's browsers do not announce this way, so a debug marker makes them.** Chrome 143 and Chromium
r1709360 announced every step on the same served page from the leaves. `adb shell run-as dev.mnaoumov.selectionpad
touch files/force-container-frame`, then `rig.ps1 rebind`, rewrites a Blink leaf's announcement into the
frame of its nearest ancestor with no text, on a debuggable build. It logs `debug: announcing <a>..<f> in
its parent's frame as ...`, and that rewrite is then fed through the re-homing. `[4]`'s own parent
is the `<sup>`, which carries `[4]` too, so the marker climbs past it. `[4]` is announced from a `TextView`
that the `<p>` does not list, where the `<p>` lists a `View` with the same box and length, so that is
how it is matched. A leaf's `0..focus` does not say where an anchor in another leaf is, so the anchor last
simulated in the same container stands in for it. `rm` the file and rebind to undo. Measured 2026-10-14
on the rig, the browser force-stopped before each run:

| run | marker on, re-homing off | marker on, re-homing on |
|---|---|---|
| Chrome 143, long-press `environment`, `→ char` ×4, `← char` ×4, 2 runs | announced from the `<p>` as `41..52`, `srcLen=0`; every press `HandleLost` in 430-510 ms, 1 gesture (1 run of 3 presses) | `21 -> 1` (`.`) `-> 1` (`[4]`) `-> 2 -> 3 -> 2 -> 1 -> 1` (`.`) `-> 21`, 1 gesture each, every landing re-homed |
| Chrome 143, long-press `debugging`, `⇥ word`, `→ char` ×3, `← char` | not run | `9 -> 21` in 7 gestures, then `21 -> 1` (`.`) `-> 1` (`[4]`) `-> 2 -> 1`, 1 gesture each |
| Chrome 143, long-press `More`, `⇄ swap`, `← char` ×3, `→ char` ×3 | not run | the START `1 -> 0` (re-homed as `5..0` of ` More…`, the leaf after the seam) `-> 2` of `[4]` `-> 1 -> 2 -> 0 -> 1`, 1 gesture each |
| Chromium 157 (through the extended rung), long-press `environment`, `→ char` ×3, `← char` ×3, 2 runs | not run | `21 -> 1 -> 3 -> 1`, then `1 -> 3 -> 1 -> 21`, the same as without the marker (Chromium keeps no caret inside `[4]`) |

The controls, without the marker, are unchanged and log no re-homing. The same page on Chrome 143 went
`21 -> 1 -> 1 -> 2 -> 1 -> 1 -> 21`, and on Chromium 157 `21 -> 1 -> 3 -> 1 -> 3 -> 1 -> 21`, the last
press in 4 gestures with or without the marker. `⤒ start` on a page that opens with `<a><img></a>`
moved off the image's `0..0` onto the heading, and `0 -> 1 -> 0` followed. The one-line rows went
`28 -> 1 -> 28` and `⇥ word` `28 -> 4`. The debug target's `TextView` went `11 -> 12 -> 11` and `11 -> 19`.

**The phone confirms it (2026-10-14, OnePlus 15, Chrome 154).** Chrome announced selections the old way
(`seeded from a fresh selection`), so the extended-selection trial was not active. The page was the
served `<p>` above (20px sans-serif, `padding-top: 300px`, `margin: 16px`), there was no marker, and Chrome
was force-stopped before each run. The phone announces only some landings from the `<p>`. A selection
whose focus is inside `[4]`, or on one of `[4]`'s seams, comes from the `<p>` (`srcLen=0`, 5 text leaves).
Every other landing comes from its own leaf, as before:

| sequence, 3 runs of 3 | result |
|---|---|
| long-press `environment`, then `→ char` ×2, `← char` ×2 | `41..55` re-homed onto leaf 4 (`[4]`, a `View` of 3) as `0..2`, i.e. `environment.[4`; then `2 -> 3`, `3 -> 1` of ` More …` (`inline:`), `1 -> 3`, `3 -> 2`, 1 gesture each, 0.56-1.08 s |
| long-press `debugging`, `⇥ word` ×2, `→ char` ×3, `← char` ×3 | `9 -> 10 -> 21`, then `21 -> 1` of the 1-character `.` leaf, `1 -> 1` of `[4]` (`31..54` re-homed as `0..1`), `1 -> 2`, then back `2 -> 1 -> 1` (`.`) `-> 21`, 1 gesture each |
| a rebind, long-press `More` (`1..5`), `⇄ swap`, `← char` ×5 | the START `1 -> 0` (the seam), `0 -> 2` of `[4]`, `2 -> 1 -> 0`, then onto `0..1` of `.`, 1 gesture each, 0.70-0.87 s; the last screenshot showed `.[4] More` selected |

No press ended `HandleLost` or said `cannot see a selection`. Three announcements fell on a seam, and each was
re-homed by the edge's rule. `41..56`, the END after `]`, went into the leaf before it, as `0..3` of `[4]`.
`61..56`, the START on that same caret, went into the leaf after it, as `5..0` of ` More …`. `61..53`, the START
between `.` and `[`, went into `[4]` as `0..0`. The next step left, onto the seam between `environment` and `.`,
was announced from `debugging environment` itself on its last caret, so it was `startAfterSeam` that read it
as the `.`'s first caret.

The task's single `⇥ word` from `debugging` did not reach 21. On the phone that long-press was announced from
its own leaf as `0..9`. That reads as a drag into a node not seen before (`not a fresh selection`), so nothing
was seeded, and the word walk stopped on 10, the next word's start, as it does wherever no end is known. A
second `⇥ word` went on to 21. The active edge also outlived a fresh selection then: a run that did not rebind
first had its `⇄ swap` move the END instead. A fresh selection resets it to the END since 2026-10-30.

**`word →` from the word before a block's trailing `.` lands on the block's last caret, and that is
not Chrome's next-word-start hold.** Measured 2026-10-05 on the handset, Wikipedia's `Text_editor`: from
`cost` (`138..142`) the first grow landed on 143, past the period. `landedOnNextWordStart` read it as the
hold, and eleven more reaches along the row announced nothing: `Moved(142, 143)` in 4.8 s and 12 gestures.
Along that row there is no next word. So when a one-character landing from a known boundary is a caret
`blockStep` would leave from (`SelectionDriver.endsItsBlock`), the press ends there, and the next `word →`
takes the block step. An inline node's end is not caught, because its neighbour is on the same row and
`blockStep` declines. Measured on the rig, Chrome force-stopped before each run, a served page whose
row 003 ends `charlie cost.`:

| press | old build | new build |
|---|---|---|
| `word →` from `cost` (`28..32` of 33) | `32 -> 33` in 5.5 s, 12 gestures | `32 -> 33` in 0.35–0.41 s, 1 gesture, 3 runs of 3 |
| `word →` again | not measured | `33 -> 4` of row 004 (`row `), 1.9 s, 4 gestures, 3 of 3 |
| control: `word →` ×2 from `alpha` on the same row | not measured | `13 -> 19`, then `19 -> 20` read as the hold and escalated on to 27, as before |

**The phone confirms both presses (2026-10-05 and 2026-10-10, OnePlus 15, Chrome 154.0.8037.92 with the
extended-selection flag Disabled, `en.m.wikipedia.org/wiki/Text_editor`).** Long-press `cost` seeded
`138..142`, and `word →` logged `landed on 143, one past the boundary 142, and that is the block's outer
caret — taking it as the step`. That is `Moved(142, 143)` in 1 gesture and 353-357 ms, against 12 gestures and
4.8 s before the fix. The second `word →` took the block step. The move onto the next row landed in the
58-character ` is text, …` node (`0..19`), the slide moved it onto `0..1` of `As `, and the word walk held at 3:
`Moved(143, 3, crossedNode=true)` in 5 gestures and 2.1 s. The screenshot showed `cost.` and `As ` selected.
That is the same shape as the rig's `33 -> 4`. The first press has run twice, once per sitting, and the second once.

**A block-level node's `getBoundsInScreen` is the block box, not the text box.** Long-pressing the centre
of an `h1` whose bounds run 56..1218 but whose glyphs end at 547 hits empty space and selects nothing.
Inline nodes hug their text; block nodes do not.

**A selection inside such a node can be announced from the block, and its average then aims nowhere
near the handle.** On the handset (Chrome 154, the extended-selection flag Disabled), `editor` in
Wikipedia's `Text editor` heading was announced from an 11-character node with the heading's
block-wide box. Both per-character asks were refused, and the END was aimed at x 2477 against glyphs
ending near 680. The rig shows the box but not the refusal. On a served
`<h1><span>Text editor</span></h1>` (`28px serif`, `padding-top: 300px`), Chrome 143's node hugs its
text (`average=322.0`), and Chromium 157's has the block's box (`Rect(32, 913 - 688, 979)`, against
glyphs ending at 322). Both answer the second ask, so the box is never used there.

**So where the platform refuses, the toolbar decides whether the average may be used**
(`HandleLocator.averageOutrunsToolbar`). The toolbar's centre tracks the selection's, and the other
edge is inside the box, so `END <= 2·centre − box.left` and `START >= 2·centre − box.right`. Where the
fresh selection was made in this node, both edges are tested, because a box that misplaces one
misplaces both. An average outside those bounds, beyond 24 dp of slack, refuses with nothing touched.
The press ends `ColumnUnknown` ("this block won't say where its text ends"), because the acquire scan
would probe along the row from the toolbar, and a missed probe is a touch on the page. A toolbar
within 24 dp of a screen edge has been pushed in and its centre moved, so the bound it tightens is
dropped. On `editor` it sat at x 32, centred at 311 against the selection's ~241. The tighter rule,
that each edge is on its own side of the centre, is not used for the same reason. Measured
2026-10-05 on the rig with Chromium 157 and the marker file below, Chromium force-stopped before
each run:

| press | before | after |
|---|---|---|
| `char →` from `editor` (`5..11`) | grab at x 706 against a handle drawn at ~344; `HandleLost` in 505 ms, 1 gesture | `ColumnUnknown` in 28-45 ms, 0 gestures, 3 runs of 3 |
| `word →`, `⤓ end` | not measured | `ColumnUnknown`, 0 gestures |
| `⇄ swap`, `char ←` (the START) | grab at x 312, which is the END handle: shrank to `5..9`, then `HandleLost` | `ColumnUnknown` in 28 ms, 0 gestures |

The controls are unchanged. Chrome 143 with the marker, whose box hugs: `char ←`, `char →`, and
after a swap `char ←`, each one character in 1 gesture. `Text` at the left margin, `char →` exact.
Chromium 157 without the marker: `char ←`, `char →`, `⇄ swap`, `char ←`, `char →`, each exact in 1
gesture. The debug target's `TextView` with the marker: `char →`, `char ←`, `word →` (19 -> 25), each
exact. With no toolbar on screen there is no bound and the average is used as before.

**The phone confirms the refusal, and shows that the double refusal happens only on a cold Chrome**
(2026-10-10, OnePlus 15, landscape, Chrome 154 with the extended-selection flag Disabled,
`en.wikipedia.org/wiki/Text_editor`). Chrome was force-stopped before each cold run. In each one,
long-pressing `editor` seeded `5..11` from an 11-character node with the heading's block-wide box
`Rect(326, 596 - 2587, 732)`. The first `→ char` logged `the box's average puts the carets at
1353.7273..2587.0, which the toolbar centred at 1058.0 rules out` and ended `ColumnUnknown` in 22-25 ms
with 0 gestures. The status line read `this block won't say where its text ends`, the selection was
intact and the pad stayed. That happened in 3 cold runs of 3. The next `→ char` on the same selection,
and every first press against a warm Chrome (3 of 3), was answered (`one-line caret measured=823.0
average=2587.0`). That press took the block step onto `0..1` of the `Article` tab in 2 gestures and
1.06-1.08 s. On the way, the move onto the row landed in `Talk` and slid to the neighbour's caret. So
the refusal is the cold first press's, and the press after it works.

**`adb shell run-as dev.mnaoumov.selectionpad touch files/force-refuse-character-rects`, then `rig.ps1 rebind`,
makes every per-character ask refuse** on a debuggable build (it logs `debug: refusing every
per-character ask`), which is how the rig reproduces that phone case. `rm` it and rebind to undo.

**The toolbar bound needs the OTHER edge inside the box, so it is asked only where the anchor is
in the announcing node.** `END <= 2·centre − box.left` holds only while the START is at or right
of `box.left`. An END grown into a later inline node is announced `0..focus` there, with the anchor,
and so the START, in an earlier node to the left. On the handset (2026-10-12, Wikipedia) the END sat
in `environment.`'s 1-character `.` node, `Rect(675, 1810 - 703, 1863)`. Its average, 703, was the
true caret, and a toolbar centred at 585 refused it on every press (`ColumnUnknown`). A 1-character
node's honest rectangle is its whole box, so the per-character ask could not vouch for it either.
`averageOutrunsToolbar` now returns false when the other edge is not known to be in the node, for
the START as well (its bound needs the END at or left of `box.right`). Measured 2026-10-12 on the rig
with the refusal marker, Chrome 143, Chrome force-stopped before each run, a served
`<p>… a <span>debugging environment</span>.<sup>[4]</sup> …</p>` (long-press `environment`, then
`→ char` lands `0..1` of the 3-character `[4]` node, `Rect(460, 1093 - 500, 1133)`, toolbar centred
at 349.5):

| press, END in `[4]` | old build | new build |
|---|---|---|
| `→ char`, `← char`, `⇞ page` | `ColumnUnknown` each, 0 gestures (`carets at 460.0..473.3, which the toolbar centred at 349.5 rules out`) | `1 -> 2 -> 1`, 1 gesture each, 3 runs of 3 |
| `⇞ page` (page at its top) | not measured | no swipe, crossed the anchor onto the heading's offset 0, then `0 -> 1 -> 0` as the START, 2 runs of 2 |
| control: `editor` in `<h1><span>Text editor</span></h1>` on Chromium 157 (box `32..688`) | `ColumnUnknown` | `ColumnUnknown` on the END and, after `⇄ swap`, on the START, 3 runs of 3 |

**The phone confirms it (2026-10-14, OnePlus 15, Chrome 154.0.8037.127, `en.wikipedia.org/wiki/Text_editor`).**
Chrome announced selections the old way (`seeded from a fresh selection`), so the extended-selection
trial was not active. Scroll the page until `debugging environment.[4]` is above the pad, then long-press
`environment`. That seeded `1..12`, and Chrome then announced `0..1` of the 1-character `.` node,
`Rect(675, 1887 - 703, 1940)`. The `[4]` beside it is three 1-character nodes. Every per-character ask
was refused, and `awaitCaretMeasured` waited its whole second each time. No press logged `the box's average
puts the carets at` or ended `ColumnUnknown`:

| press, END in the `.` node | result |
|---|---|
| `⇞ page` | no swipe (`a scroll of -44.0 is under 56.0 px`), the held drag crossed the anchor onto the caption above, now the START, `Moved(1, 0)` in 1.7 s and 1 gesture; `→ char` `0 -> 1`, `← char` `1 -> 0`, 1 gesture each |
| `→ char`, `← char`, `→ char`, `← char` from a fresh selection | `inline: leaving the node for the next one on its row`, onto `0..1` of `[4]`'s `[` (`Rect(700, 1565 - 721, 1618)`), then back onto the `.`, 2 runs of 2, 1 gesture each, 1.6-1.8 s with the 1 s wait; the screenshot showed `environment.` selected |

**On a cold Chrome the heading's first press no longer reaches the refusal, because the caret wait answers it
first.** Chrome was force-stopped before each of 3 runs. Long-press `editor` in the `Text editor` heading
seeded `5..11` from the heading's block-wide box (`average=1218.0`). Each first `→ char` logged `the platform
will not measure the END's caret yet`, then `warm: measured after 100ms` and `one-line caret measured=549.0`.
It then took the block step onto `0..1` of the `Article` tab, `Moved(11, 1)` in 1.1 s and 2 gestures, and the
screenshot showed `editor` and `A` selected. That held in 3 runs of 3. The 2026-10-10 refusal predates the
wait (*On a cold Chromium 157 the second ask can be refused too*), so on the phone the toolbar bound is now
only reached where the wait's second runs out. That did not happen here.

A second sitting the same day (Chrome 154.0.8037.127, the extended-selection trial not active) repeated it
exactly: 3 cold runs of 3, `measured after 100ms`, then `Moved(11, 1)` in 1.09-1.11 s and 2 gestures. With the
refusal marker (`force-refuse-character-rects`), 2 cold runs of 2 logged `warm: still refused after 1000ms`, and
the toolbar bound then ended the press `ColumnUnknown` in 1.06 s with 0 gestures and the selection intact. After
an answered cold press, a margin grab is still made: `⇄ swap` on `allows` (`6..12`), then `→ char`, grabbed at
x 24.5 in the side zone, was swallowed by OxygenOS, and only then refused (`InEdgeZone` in 495 ms, 1 gesture).
Neither press logged `not learning from this press`, because neither aim was an average.

**Long-pressing a link opens Chrome's link context menu**, not a selection.

**`screencap` returns pure black on `FLAG_SECURE` apps** — Tor Browser is one. The "only a screenshot is
evidence" rule cannot be honoured there, so corroborate with the selection event plus the floating
action-mode window and say which evidence you actually have.

**Handle geometry is per-app.** Chrome draws teardrops below the baseline; Google Keep draws circles at
the selection's top-left and bottom-right. Do not hardcode one offset pair.

**Nothing can tell you whether an offset is a word boundary. Only a SNAP can, and a snap reports a
destination rather than classifying an origin.** This is the reasoning behind
`SelectionDriver.knownBoundaries`, and it is worth having in full, because every route out of it was
considered and each one is closed:

- *Ask the app.* Growing snaps to a boundary — but growing from a boundary and growing from mid-word
 both land on one, so the landing says nothing about where it started. The probe also moves the
 selection, so answering "is the edge on a boundary?" requires performing the step being asked
 about.
- *Ask the geometry.* Per-character rects on page content DO exist, once the node has been asked
 twice (the gotcha above), so this reason has changed — but the conclusion has not. A space is not
 distinguishable from a narrow glyph by width, so a rectangle cannot say whether the edge sits on a
 word boundary, and trying to make it would be reading the text by another route.
- *Ask the granularity actions.* `ACTION_NEXT_AT_MOVEMENT_GRANULARITY` with the WORD mask returns
 `true` and moves nothing on page content — one of the earliest NO-GO measurements here.
- *Ask the toolbar.* Its centre tracks the selection's centre, which gives a width in pixels and no
 word structure at all.
- *Ask a screenshot.* Ruled out by the project's premise, and `screencap` is black on `FLAG_SECURE`
 apps anyway.

So there are exactly **two** sources of boundary knowledge, both of them landings rather than
classifications: an offset a **grow** snapped to, and both edges of a selection the user has just
**long-pressed**. A shrink reveals nothing whatsoever — it is character-granular, so where it stops
says only where the finger was. Recording a shrink's landing as a boundary is therefore not an
approximation but a falsehood, and it was one: every character step wrote its landing into the set,
and `word ←` then jumped to a mid-word offset and the pad announced it as a word.

**A fresh selection is distinguishable from a moved handle with no text and no timer** — a long-press
replaces BOTH edges, while a handle drag moves one and leaves the anchor. That is what lets the two
free boundaries be harvested, and it fails safe: an unrecognised long-press seeds nothing, which is
the old behaviour.

**Across a node change, "both edges changed" says nothing, because the offsets restart in the new
node's frame.** A hand drag of the END handle from row 003 into row 015 of a served page logged
`seeded from a fresh selection at 0..27`, with 27 simply where the finger stopped. So a crossing is
judged against what the selection last announced in the node it lands in (`isFreshSelection`). A node it
has not been in announces a drag as `0..focus`, so an announcement there starting at 0 is a drag.
Measured 2026-09-28 on the rig, Chrome, a served page of one-line rows:

| announcement | before the fix | now |
|---|---|---|
| END dragged from `bravo` (row 004) to `bra\|vo` in row 005 | would seed `[0, 17]`, mid-word | `0..19` then `0..17`, nothing seeded; `⇤ word` then says "no known word boundary yet" |
| the same END dragged back into row 004, inside `charlie` | would seed `[14, 21]` | `14..21`, not fresh; the set keeps `[14, 19]` |
| long-press `alpha` in row 005, while row 002's `charlie` is selected | seeded | `[8, 13]`, seeded |
| long-press `row`, the FIRST word of row 006 | seeded | `0..3`, nothing seeded |

The last row is the price. A long-press on a node's first word looks exactly like a drag into it,
so it seeds nothing, which is the fail-safe direction.

**The "starts at 0" test reads the announcement as it ARRIVED, not as the moving edge's frame
rewrote it.** With the START moving, `inMovingFrame` turns `0..focus` into `focus..length`, so a
START dragged into an unseen node read as a long-press there. Measured 2026-10-14 on the rig, Chrome
143, a served page of `Row 001 …`, `Earlier text ends with cost.`, `As <a>source code</a> is text, …`,
`Plain text exclusively alpha bravo charlie` and `Row 005 has alpha bravo here`. Long-press `alpha` on
row 005, `⇄ swap`, `← char`, then the START dragged by hand up onto the seam after `As `. Partway the
service logged `seeded from a fresh selection at 31..32` in the `Plain text …` paragraph, every run, so
the anchor's node and the boundary set moved onto a node that held neither edge's anchor.
`isFreshSelection` now takes `observer.announced` for that test. After the change, Chrome
force-stopped before each run:

| sequence | result |
|---|---|
| the START drag above, 3 runs of 3 | `a handle dragged into another node at 31..32: not a fresh selection`, and at `0..42` and `0..11`; nothing seeded |
| then `← char`, `→ char` ×2, `← char` ×2, 2 runs of 2 | `0 -> 2` (of `As `) `-> 0 -> 1 -> 0 -> 2`, 1 gesture each, `boundaries=[]` |
| control: long-press `alpha` on row 001, `→ char`, END dragged by hand down to row 005 | `0..22`, `0..4`, `0..42`, `0..8`, each `not a fresh selection` |
| control: a tap, then long-press `alpha` on row 005 | `seeded from a fresh selection at 12..17` |

**The phone confirms it (2026-10-14, OnePlus 15, Chrome 154.0.8037.127).** Chrome announced selections
the old way (`seeded from a fresh selection`), so the extended-selection trial was not active. The same
served page, over `adb reverse`. The service was rebound and Chrome force-stopped before each run.
Long-press `alpha` on row 005 (`12..17`), `⇄ swap`, `← char` (`12 -> 11`, 1 gesture), then the START
dragged by hand (`input motionevent`) from its handle at (431, 1450) up through the `Plain text …`
paragraph onto the seam after `As `:

| sequence, 3 runs of 3 | result |
|---|---|
| the START drag | `a handle dragged into another node at 10..42: not a fresh selection` (the `Plain text …` paragraph), then at `0..11` (re-homed off `As `'s last caret by `startAfterSeam`); nothing seeded |
| then `← char`, `→ char` ×2, `← char` ×2 | `0 -> 2` (of `As `) `-> 0 -> 1 -> 0 -> 2`, 1 gesture each, 0.58-0.75 s, `boundaries=[]`; the screenshot showed the selection starting at the space after `As` |
| control: a tap, then long-press `alpha` on row 005 | `seeded from a fresh selection at 12..17` |

**All three of those claims are now measured, not reasoned** (2026-09-23, the rig, against the debug
target's `alpha bravo charlie delta echo` whose boundaries are 5, 11, 19 and 25, so every expected
number was known before the press):

- **The seed.** A long-press on "charlie" logged `seeded from a fresh selection at 12..19:
 boundaries=[12, 19]` — its two boundaries exactly, once, and never again across the thirteen pad
 presses that followed. The fail-safe half showed itself by accident: long-pressing the *same* word a
 second time seeded nothing, because reproducing both edges is indistinguishable from a no-op.
- **The retrace.** Three `char →` (19 → 20 → 21 → 22, one gesture each), then one `⇤ word`:
 `shrink 1: 22 -> target 19, lose 3` and `Moved(fromOffset=22, toOffset=19) in 399ms, 1 gesture(s)`.
 One gesture, straight to the boundary. `no known word boundary yet` appeared nowhere in the sitting.
- **No poisoning, in both directions.** `boundaries=[12, 19]` on every press line of the run and
 nothing else, ever. Four `char ←` landed on 18, 17, 16, 15 and added none of them; a `⇤ word` from
 15 then targeted **12**, not one of those four landings, which is the whole point. The two
 directions are caught by different halves of `recordBoundary` — `char →` by the "moved more than one
 character" test, `char ←` on the END edge by `growsSelection` — and both were exercised.

**A boundary learned by a grow that crossed into the next node survives the next press.** This is
the fourth claim, and it needed a node crossing, so it was measured on Chrome's `ERR_INVALID_URL`
page on 2026-09-24. A long-press on `terms` seeded `[9, 14]` in the 15-character `"chrome://terms/"`
node. One `word →` then grew across into the 81-character wrapped paragraph and landed on `0..1`.
The press after it read:

```
WORD_RIGHT edge=END at 9..14 moving=14 srcLen=15 oneLine=true boundaries=[9, 14]
  grow try 1: handle=(470.0, 795.0) reach=21.0 -> 0..1 bounds=Rect(48, 731 - 584, 863)
WORD_RIGHT edge=END at 0..1 moving=1 srcLen=81 oneLine=false boundaries=[1]
```

So `[9, 14]`, the offsets of the node that was left, are gone, and `1`, the crossing's landing, is
kept. That is the ordering `recordBoundary` exists for: it re-keys before it adds. The controls:

- **A grow inside one node does not re-key.** Three `word →` presses from `4..11` in the first node
 gave `[4, 11]`, then `[4, 11, 13]`, then `[4, 11, 13, 15]`.
- **A node change with no grow clears.** A long-press in the second node seeded `[9, 14]`, and one
 in the first node then seeded `[4, 11]` and not the union. Both nodes are 15 characters long, so
 the bounds in the key are what told them apart. (The key is the node's own identity since
 2026-09-28, which tells them apart too; see *Page, start and end* for why bounds stopped being enough.)
- **A scroll does NOT clear, and that is correct.** `Google` seeded `[0, 6]` on `chrome://version/`.
 After the page scrolled ~90 px, the next press still read `[0, 6]`, and its grab was aimed at the
 new row (y 375). The key is taken from the last *announcement*, and a scroll announces nothing. The
 node and its offsets are unchanged, so keeping the set is the right answer. The earlier plan
 expected a clear here, and that expectation was wrong.

**A crossing is held to the same tests as a grow inside one node, and a CHARACTER step's crossing is
never recorded.** `recordBoundary` used to believe any landing across a node outright, on the theory
that a grow only crosses by snapping. A held `char →` crosses where the finger is. Measured 2026-09-24,
Chrome force-stopped: from `9..15` of `"chrome://terms/"` the grab landed on `0..2`, inside `might`,
and the next press read `boundaries=[2]`. From `9..14`, with 14 seeded by the long-press, it landed on
`0..2` too, three characters on, so no distance test separates it from a snap. After the change,
three presses of three left the set empty. The other crossings now need a known origin and a grow of
more than one character, counted across the seam (`grownAcrossSeam`). The `word →` from `terms`
above still records 1.

**A held character step records NO boundary at all, inside a node as well as across one.** It used to
record its first landing from a known boundary, on the theory that a `TextView` snaps there to the
next word's end. On Chrome that landing is where the grab's 60 px outward detour left the handle.
Measured 2026-09-24 on the error page, Chrome force-stopped: `char →` from 21, the end of
`temporarily` (seeded `[10, 21]`), landed on 23 or 24, inside `down` (22..26), and that offset went
into the set. The next `word →` then started from a "known boundary" mid-word, and a released
walk-back from it recorded 24 as the next word's start. After the change, three presses of three still
ended on 22 in 2 gestures, the set stayed `[10, 21]`, and the `word →` after each landed on 26 twice.
The third run landed on 27. That was a separate defect, a late walk announcement, and it is fixed
(see *From the next word's START* below).

The alternative was to keep the recording and detour the grab toward the anchor, as the word walk
does. It was measured and refused. Chrome then landed on 22 exactly, 4 presses of 4. But on the
`TextView`, the grab from `bravo`'s end announced nothing 2 times of 3 and fell back to the released
path, at 4-7 gestures and 2-9 s a press.

Dropping the recording has cost the `TextView` nothing that was measured. With the outward detour the
grab does not snap there: 6 presses of 6 went 11 -> 12 in one gesture at about 1 s, before and after
the change. The snaps that do happen are recorded by the held snap-through and the released grow.

**A grow snaps only when it STARTS on a word boundary, so a landing counts as a boundary only when
the grow started on one the set already knows.** `SelectionHandleView.updatePosition` snaps only
while `mInWord` is false, and `mInWord` is recomputed from the handle's own offset. From inside a word
the handle follows the finger one character at a time. Measured 2026-09-24 on `alpha bravo charlie
delta echo`: two `char →` took the end to 21, inside `delta`, and a `word →` with a 1.5-character
reach landed on 23. The pad announced that as a word and put 23 into the set. `recordBoundary` now
refuses a grow whose origin is not a known boundary, and logs `not recording <n>`.

**`word →` from such an edge walks the HELD pointer one character at a time until the handle holds
still** (`growToWordEnd`). Once it reaches the word's end, `mInWord` turns false and the handle waits
for the finger to pass the middle of the next word. So a silent push means the edge is on a word's
end, and that is recorded. It takes ONE silent push when the push was sized by a glyph the platform
measured, which cannot stay inside its own cell, and two when it was sized by an average. Same
fixture, same sitting: 21 walked 22, 23, 24, 25, then two silent pushes, so the step ends on 25 in
2.0 s and 6 gestures; with the one-push rule (2026-09-24) the same walk ends on 25 in 2.1 s and 5.
`⇤ word` from there then retraced to 19 in one gesture. From 13 inside `charlie` the walk ended on 19.

**Chrome does not hold at the word's end: it steps on through the space and holds at the next
word's START.** Measured 2026-09-24 on the error page, from 19 inside `temporarily` (10..21): the walk
went 20, 21, 22 one character a push, was silent once at 22, and then jumped to 26, the end of
`down`. So on Chrome the walk stops on a boundary the set already KNOWS, which after a long-press is
the word's own end: three presses of three landed on 21 in 2 gestures. A jump of more than one is
still taken as the step and recorded nowhere.

**From the next word's START, Chrome's walk reads silent and the push lands late.** Measured 2026-09-24
on the error page, Chrome force-stopped: long-press `temporarily` (10..21), `char →` to 22, the start of
`down`, then `word →`. The grab and the second push both read `10..22`. Then the walk let go and handed
the press to the plain grow. By then the second push's announcement of 26, the end of `down`, had
arrived. So the grow started from 26 and went one more, into `or`, and the press reported `26 -> 27`
in 1 run of 3. `releaseThenGrow` now lifts, waits for the announcements to stop, and grows only if the
edge is still where the press began. After the change, 6 runs of 6 reported `22 -> 26` in 2 gestures and
0.8-2.0 s, every one through the late-push branch. The debug target's walk still went `21 -> 25` in 1.

**Where the set knows no end, Chrome's walk stops on the next word's START**, at the first silent
push, which is the one-push rule above. Measured 2026-09-24 on a served copy of the error page's
sentence, Chrome force-stopped each run: long-press `temporarily` (21..32), three `char ←` to 29, then
`word →` with the known-boundary stop switched off for the measurement, which was then the only way to
get a mid-word Chrome edge with no known end (see below; a `char →` from a word's start now gets one). Before: 30, 31, 32, 33, silent once, then a jump
to 37, the end of `down`. After: stopped on 33 in 5 gestures and 1.8 s, three runs of three, recording
33. The next `word →` then grew from 33 to 37 in 2. The stop is a word's start, so the step includes the
space. Shrinking one more to the word's end would assume one space between words, and nothing measures
that.

**A walk back over several characters is sized by the run's outer EDGES, not by its widths added up,
because Chrome's per-character rectangles overlap.** A `char` step from a word boundary, in the
direction of travel, snaps a whole word and walks back. Measured 2026-09-24 on the served sentence,
Chrome force-stopped: `char →` from 21 (the start of `temporarily`) snapped to 32, and the shrink back
aimed at 22 landed on 21, three rounds of three, `Moved(21, 21)` in 12.7 s and 22 gestures. `char ←`
from 32 on the START edge did the mirror. The ten widths of `emporarily` came back as 18, 30, 20, 20,
12, 18, 12, 8, 8, 16, 162 px in all, between carets 150 px apart. Every width is even, i.e. whole page
pixels at 2x, so each rectangle looks rounded out. The finger stopped 12 px short, inside the `t`, and
Chrome rounded the edge back onto the origin. `HandleLocator.characterRun` now returns the run's left
and right edges, and `measuredReach` uses their difference. After the change, three presses of three
each way: `21 -> 22` in 8 gestures and 5-6 s, and `32 -> 31` in 6 gestures and 3.7 s. Most of that time
is the grow's escalation up to the snap. The walk back itself landed in one drag. The debug target's
`TextView` walk-backs (19 -> 12, 14 -> 11, 25 -> 19) still land in one drag.

**Two things made that walk look like a granularity problem when it was not.** It used to land on 22
in one push from 20, which read as Chrome jumping the end. It was the `STEP_PX` = 12 floor on the
walk's reaches, the same floor the held char step had already dropped. The 12 px grab over an 8 px
`l` left the pointer 4 px into the `y`, so the next push, one `y` wide, ended 4 px into the space.
With the floor gone, the grab's usual 60 px slop detour went past the destination first and carried
the handle into `down`: four grabs of four landed on 23, and Chrome kept it there when the pointer
came back. The walk's grab now detours toward the anchor (`grabAndHold(detourBack = true)`). The
debug target's walk is unchanged by both: 21 -> 25 through `delta`, on the hold.

**Each push goes to the next MEASURED caret, not one glyph's width on from the pointer, because the
widths overlap and the pointer drifts ahead.** Measured 2026-10-14 on the rig, Chrome 143, a served
`<p><a>Simple text editors</a>, such as …</p>` under one-line rows: `⇥ word` from `here` (`24..28`)
took the block step onto `0..1` of the link, and the walk went `0..2`, `0..3`, then `0..5`, reported
as a word. The link's carets for offsets 1 to 5 are 56, 64, 100, 122 and 132, and the `i`, `m` and `p`
it crossed are 10, 38 and 24 px wide, about 2 px more than the gaps between carets. The grab put the
pointer 18 px right of the caret, and the pushes took it to 84, 122 and 146, which is 2, 4 and then
6 px further ahead. At 146 it was nearer the caret of 5 than of 4, so the push moved two characters,
and the walk took that as a snap. Chrome keeps the finger's offset from its handle from the touch-down,
so `SelectionDriver.caretAim` puts the pointer at the next caret plus the grab's offset. It falls back
to a width where a caret is unmeasured or on another row. After the change, Chrome force-stopped
before each run:

| presses | before | after |
|---|---|---|
| `⇥ word`, `⇥ word`, `← char` from `here`, 4 runs | `28 -> 5`, inside `Simple`, 5 gestures | `28 -> 7` (`Simple `, the next word's start) in 9 gestures and ~3.5 s, then `7 -> 11` (`text `), `11 -> 10` |
| control: `→ char` ×2 from `alpha` on row 004, `⇥ word` ×2, `← char`, 2 runs | `19 -> 23 -> 28`, `28 -> 27` | the same |
| control: the debug target's `TextView`, `→ char` ×2 from `charlie`, `⇥ word` | `21 -> 25` | `21 -> 25` |

A `TextView`'s rectangles do not overlap, so there the aim is the old one to the pixel. Its walk from
21 landed on 25 at the grab in some sittings and walked 22, 23, 24, 25 in others. The old build did
both, and the grab's coordinates were identical, so that is the grab's sampling (the word-snap entry
above), not this change.

**The phone confirms it (2026-10-14, OnePlus 15, Chrome 154.0.8037.127).** Chrome announced selections
the old way (`seeded from a fresh selection`), so the extended-selection trial was not active. The page
was the rig's, served over `adb reverse`, and Chrome was force-stopped and the service rebound before
each run. On the phone the link is `Rect(56, 1313 - 626, 1401)` and the grab's offset is 31.5 px. The
measured carets for offsets 2 to 8 are 108, 168, 210, 224, 262, 276 and 301. Long-press `here` on row
002 (`24..28`), then:

| press, 3 runs of 3 | result |
|---|---|
| `⇥ word` | the move onto the row landed in `, such as ` and slid onto `0..1` of the link. Each of the seven pushes logged `word walk: aiming at the measured caret of <n>` first, and the first six went `0..2` through `0..7`, one character each. The seventh was silent (`held at 7 after a measured push — a word boundary`), and the press ended `Moved(28, 7, crossedNode=true)` in 3.1-3.3 s and 9 gestures; the screenshot showed `here` and `Simple ` selected |
| `⇥ word` | `7 -> 11` (`text `), grow try 2, 2 gestures, 0.76 s |
| `← char` | `11 -> 10`, 1 gesture, 0.57-0.62 s; the screenshot showed `Simple tex` selected |

No grab logged a side gesture zone. The block step's slide ended at x 117.5 (run 1) or 129.5, and the
walk's grab started at x 125.5, all right of OxygenOS's 84 px strip.

**A caret at the screen's side has no handle, so a step stops on the last caret whose handle stays on
screen.** Chrome draws the END handle right of its caret and the START handle left of it. Measured
2026-10-14 on the rig, Chrome 145, a served `<h2>Encoding 1</h2>` indented so that `Encoding` ends at
x 720, the screen's right edge. `⇥ word` into it walked `0..2` … `0..7`. The push for caret 8 was aimed
at 720 plus the grab's 18 px and clamped to 719, which Chrome reads as caret 7. The walk then took the
silence as a hold and recorded 7 as a word boundary. A hand drag that grabbed the handle 4 px from its
caret did reach 8, and Chrome then drew no END handle at all. The next `← char` grabbed at 719 into
nothing, ended `InEdgeZone`, and taught the side-zone verdict that the ROM swallows touch-downs. So
`SelectionDriver.caretPastScreen` asks whether the next caret on the same row is within 2 dp of the
screen's side (`SCREEN_EDGE_HANDLE_DP`). A grow there ends `PastScreenEdge` with nothing touched ("the
next character is at the screen's edge"). The word walk stops on the caret before it, records no
boundary, and reports `Moved` with `stoppedAtScreenEdge` ("stopped at the screen's edge"). Chrome
force-stopped before each run:

| presses | before | after |
|---|---|---|
| long-press `charlie`, `⇥ word` ×2, 6 runs | `36 -> 7` in 11 gestures, `boundaries=[7]` | `36 -> 7` in 10 gestures, `stoppedAtScreenEdge`, `boundaries=[]`, 4 runs; the other 2 are the cold-`<h2>` block step below |
| then `→ char`, `⇥ word` | `7 -> 7` in 2 gestures, "didn't move" | `PastScreenEdge` in 6-12 ms, 0 gestures |
| then `← char`, `→ char` | not measured | `7 -> 6 -> 7`, 1 gesture each |
| control: one-line rows, `here` on row 002: `→ char`, `← char`, `⇥ word` ×2 | `28 -> 1 -> 28`, `28 -> 4 -> 7` | the same |
| control: the debug target's `TextView` from `bravo` | `11 -> 12 -> 11`, `⇥ word` to 19, 25, 30, then `AtDocumentEdge` | the same |

In 2 of the 6 cold runs the block step into the heading read its caret from the `<h2>`'s padding box
on the second line (`growing into the next one at (94.5, 1019.0)`), landed on `0..9`, and never
reached the walk. That is older than this change and tracked on its own.

**The phone confirms it (2026-10-14, OnePlus 15, Chrome 154.0.8037.127).** Chrome announced selections
the old way (`seeded from a fresh selection`), so the extended-selection trial was not active. The rig's
indented `<h2>` does not keep its shape on the phone, so the page was `<p>Para N has charlie.</p>`, each
followed by `<h2>Encoding<br>N</h2>` with `text-align: right` and `margin: 100px -16px 0 0` (26 px bold).
`Encoding` then ends at x 1272, the screen's right edge. Chrome was force-stopped and the service rebound
before each run. Long-press `charlie` (`11..18`), then:

| press, 3 runs of 3 | result |
|---|---|
| `⇥ word` ×2 | `18 -> 19`, then the block step onto `0..2` and the walk `0..3` … `0..7`; `the next caret is at x 1272.0, where its handle would be drawn off the screen — stopping on 7`, `Moved(19, 7, crossedNode=true, stoppedAtScreenEdge=true)` in 3.3-3.4 s and 10 gestures; the status line read `stopped at the screen's edge`, and the screenshot showed `Encodin` selected |
| then `→ char`, `⇥ word` | `PastScreenEdge` in 4-14 ms, 0 gestures; the next press read `boundaries=[]` |
| then `← char`, `→ char` | `7 -> 6 -> 7`, 1 gesture each, 0.57-0.74 s. Both grabs (x 1245.5 and 1193.5) were in OxygenOS's right strip, rose 42 px first, and were answered |

A first try of the page kept `Encoding 1` on one line (`white-space: nowrap`, `html{overflow-x:hidden}`),
so the `g` ran past the screen's edge. There Chrome scrolled the page sideways under the walk: the heading's
box went from x 56 to 7. The walk went on to `0..8`, then jumped to `0..10`, the heading's end
(`Moved(19, 10)`), and `stoppedAtScreenEdge` never fired. Where the content can scroll sideways, the word
is not at the screen's edge.

**The same hold catches a released `word →` from a word's end: one character on is the next word's
START, not a step.** Measured 2026-09-24 on the served seven-line paragraph, Chrome force-stopped:
from 43, the end of `of`, a 1.5-glyph reach landed on 44, the start of `selecting`, and the pad used to
report that as the word. A `TextView` never lands there from a boundary; it announces nothing until the
middle is passed. So `growOneUnit` now takes a one-character landing from a known boundary as Chrome's
hold (`landedOnNextWordStart`). It records the hold as a boundary and escalates from the ORIGIN's
handle, so the reaches follow the schedule a silent try would have had. It also records wherever the
resumed try lands, because from the hold Chrome snaps by word. Three presses of three: 43 -> 53
(`selecting`) in 5 gestures and 2.2-2.6 s, and 53 -> 55 over the one-letter ` a` in 2 gestures. The
next press then starts on a known boundary instead of falling into the walk. The one case it gets
wrong is a one-letter word grown from its own START, where +1 really is the word; the press then ends
a space too far.

**A word grow's drag goes straight at its reach: the slop detour must not travel PAST it.** Every
released drag used to detour 32 px (twice the touch slop) beyond the handle before coming back, so a
miss reads as a scroll rather than a tap. Chrome sees that visit. From 40, the end of `frustration`, the
detour passed the middle of `of` (41..43) and snapped to its end, and the return shrank one character at
a time to the finger: `word →` landed on 42, mid-word, three cold runs of three, and 42 went into the
set as a snap. `growOneUnit` now drags word grows with `pastTarget = false`, which keeps the detour at
the reach, or at one pixel past the touch slop when the reach is shorter. Measured 2026-09-24 on the rig,
Chrome force-stopped before each run, three `word →` from `frustration`, three runs of three: 40 -> 41,
escalated to 43 (`of`) in 2 gestures and 0.7 s; 43 -> 53 (`selecting`) in 5; 53 -> 55 (` a`) in 2. The
set held `[29, 40, 41, 43, 44, 53]` and nothing mid-word. The debug target's `TextView` went 11 -> 19 ->
25 -> 30 from `bravo`, every press exact. Two variants were measured and refused. A detour toward the
anchor was exact on Chrome, but on the `TextView` it put the handle back inside `bravo`, and from mid-word
the grow is character-granular (11 -> 12 -> 14, recorded). A 1 px pull-back before the lift changed
nothing on Chrome, so it is not there.

**`word ←` onto the anchor does NOT collapse the selection — a dragged handle has a one-character
floor.** This paragraph used to claim the opposite, reasoned from the desktop's `Ctrl+Shift+Left` and
never measured. Measured 2026-09-23 on the rig, three times from two different starting selections,
identical every time: the retrace picks the anchor correctly, the first drag gets to within one
character of it, and every gesture after that accomplishes nothing while the reach escalates.

```
WORD_LEFT edge=END at 12..19 moving=19 srcLen=30 oneLine=true boundaries=[12, 19]
 shrink 1: 19 -> target 12, lose 7 x 19.0px, reach=-126.35 -> 12..13
 shrink 2: 13 -> target 12, lose 1 x 19.0px, reach=-22.8 -> nothing
 shrink 3..8: identical, reach escalating -33.25 -> -85.5 -> nothing
WORD_LEFT -> Moved(fromOffset=19, toOffset=13) in 3648ms, 8 gesture(s)
```

**The control is what makes it the platform's floor rather than the retrace's arithmetic**: a plain
`char ←` from that same one-character selection also moves nothing and reports `HandleLost` in 627 ms.
So the other half of the old claim — "a char step from a one-character selection has always done the
same" — is false in the same direction. The target app keeps the last character selected and its
handles up; nothing goes blind, and the pad says `moved 19 → 13`, which is honest.

**On Chrome the floor is not a floor: the correction onto the anchor CROSSES it.** Measured
2026-09-24 on the served seven-line paragraph: `word ←` from `23..28` (`small`) reached `23..24` on
the first drag, and the correction onto 23 carried the handle over the anchor to `22..23`, the space
before the word, reported as `HandleLost`. The selection was no longer the one the user made.

**So `word ←` now targets the floor, never the anchor** (`shrinkByWord`): a retrace whose nearest
boundary IS the anchor aims one character short of it, and a press that starts one character from
the anchor touches nothing and ends `AtFloor` ("one character left — the app keeps it"). Measured
after the change, Chrome force-stopped each time, three runs of three: `28 -> 24` in 1 gesture and
0.4-0.9 s, then `AtFloor` in 0 ms and 0 gestures. The `TextView` START edge does the same from
`12..19` after a swap: `12 -> 18` in 1 gesture, then `AtFloor`. A boundary short of the anchor is
still the target: from `23..40`, `word ←` went to 29 and then 28, as before.

The floor applies only while the anchor is known to be in the announcing node. That is the node
of the last fresh selection (`anchorNodeKey`). After a grow into the next node, Chrome announces
`0..1` in THAT node's frame, and the `0` is where the node starts, not the anchor. A shrink from there
legitimately crosses the seam, so it is left alone: from `terms` grown into the paragraph, `word ←`
from `0..1` still crossed back to `9..14`.

The `TextView` END edge does the same, measured 2026-09-24 once the toolbar lookup stopped taking
the handle's own window for the toolbar: from `6..11` (`bravo`), `word ←` went `11 -> 7` in 1 gesture,
and the next one ended `AtFloor` with 0 gestures. `char ←` from a one-character selection is not guarded either. The anchor it would need is the same
unknown across a node seam.

**A walk-back correction that Chrome answers with the SAME offset is a silent one, and has to lengthen.**
Chrome re-announces the selection during a drag and settles back, so `awaitChange` returns a snapshot
rather than nothing. `walkBackTo` used to lengthen its reach only when nothing was announced, so it reset
its silent count and repeated the identical drag. Measured 2026-09-28 on the rig, a served page of
one-line rows: long-press `bravo` (`14..19`), END dragged by hand to 22 inside `charlie`, `⇤ word`. The
first drag landed on 20, one short of the 8 px space, and seven more went to x 340.8 and announced
`14..20` each time (`Moved(22, 20)` in 2.9 s and 8 gestures). An unchanged offset in the same node now
counts as a silent probe. After the change, Chrome force-stopped before each run, three runs of three:
`22 -> 20 -> 20 -> 19`, the third drag 4.4 px longer, in 3 gestures and 1.06-1.11 s. The debug target's
`TextView` retrace (`charlie`, three `char →`, `⇤ word`) still went `22 -> 19` in 1 gesture.

**The handle aim is in dp: `HANDLE_DROP_DP` = 14 and `HANDLE_INSET_DP` = 9. It was once raw pixels
taken off the handset, and on any other density that missed Chrome's handle entirely.**
`HandleLocator` aims at the source node's `bounds.bottom + handleDrop`, and `caret ± handleInset`,
both scaled by the live display density. They used to be the literals 57 and 30 — the gesture spike's
measurement on the handset, which is 560 dpi (3.5x). On the rig (320 dpi, 2x) that put the aim ~30 px
below the handle. Measured 2026-09-23 by scanning a live selection's own handle colour out of a
screenshot — a diagnosis, never something to aim at:

| target | node bottom | end handle | centre | real drop | old aim | outcome |
|---|---|---|---|---|---|---|
| `TextView` (debug target), 320 dpi | 545 | y 545..588 | 566 | 21 px | 602 | grabbed, every step exact |
| Chrome page content, 320 dpi | 767 | y 774..817, x 218..261 | 794 | 27 px | 824 | `HandleLost`, selection destroyed |
| Chrome page content, `wm density 480` | 1151 | y ~1155..1205 | ~1180 | 29 px | 1208 | `HandleLost` |

**Both real devices agree once the pixels are divided by the density.** The handset put the handle
centre 50..57 px below the text, which is 14..16 dp; the rig puts it 27..29 px below, which is 14 dp.
The inset is 30 px there and ~21 px here, 8.5 and ~10 dp. The one outlier is the `wm density 480`
override of a running guest, where the drop stayed at 29 px while the handle grew. That was once read
as "density does not explain it". It is one override of a guest nobody restarted, against two real
devices that agree, so it does not decide the question. At 14 dp the override case is aimed 13 px off
centre, still inside the handle.

**Why a `TextView` never showed it.** Its handle was 35 px from the old aim and every press worked,
because the platform's own `HandleView` takes touches well past its drawn circle. Chrome's composited
handle does not: a ~25 px-radius circle, and a touch outside it lands on the page and collapses the
selection. So **a debug-target pass says nothing about the aim on page content** — measure on Chrome.

**Measured after the change, 2026-09-24, on the rig:** every grab on `chrome://terms/` aimed at
y 795 against the 794 centre. `word →` from `9..14` grabbed and grew across the node's edge into the
wrapped paragraph; `char ←`, `char →` and `word →` after it each moved. Before, every one of those
presses was `HandleLost`. The debug target still steps exactly at y 573 (545 + 28).

**At the handset's density it grabs: measured 2026-09-28 on the `handset` emulator profile** (the
phone's 1272x2772 at 560 dpi, *The AVD* below), Chrome force-stopped before each run, against a
served page of one-line nodes. There the aim is 49 px below the node and 31.5 px outside the caret.
Chrome drew the END handle's circle about 37 px below the node's bottom and 39 px right of the caret,
with a radius of about 39 px, so the aim sat 12-15 px from its centre. Three long-pressed words
(`bravo`, `charlie`, `made`), each followed by `char →`, `char ←` and `word →`: nine presses of nine
grabbed, none `HandleLost`. Every char press moved exactly one character in one gesture (0.58-0.75 s),
and the word presses went `19 -> 25` (to the end of `delta`) and `14 -> 17` (to the end of `by`).
**The real phone confirms it (2026-10-05, OnePlus 15, Chrome 154 with the extended-selection flag
Disabled, `en.m.wikipedia.org/wiki/Text_editor`).** Every `char` and `word` grab was accepted: from
`interactive`, `char →` went `15 -> 16` in 1 gesture and 0.71 s, aimed 49 px below a node bottom of
1341. From `cost`, `char →` went `142 -> 143` (0.72 s) and `char ←` went `143 -> 142` (0.57 s). Across
the paragraph seam, `char ←` and `word →` each moved in 1 gesture. None of these ended `HandleLost`.

### Page, start and end

**Chrome does not auto-scroll a held selection handle. Not the pad's, and not a finger's.** The
page buttons used to drag the handle to the screen's corner and hold it there, waiting for the
target app's edge auto-scroll. Measured 2026-09-28 on the rig, a served page of 400 one-line rows:
the pad's press reported `Moved` after 1560 ms and the page did not move by a pixel. The selection
simply stopped at the last visible row. The control was an injected finger (`input motionevent`)
dragged from the handle to y 1460 and held there five seconds, still and then jiggling by 20 px.
The selection followed the finger, and the page never scrolled. The spike's old `scrollY=3` was
the whole of the auto-scroll evidence, and it does not hold up.

**Above the web contents it does.** A held handle dragged to the screen's top corner, (24, 24), which
is in the status bar and above the omnibox, makes Chrome scroll the page under it to the top. On the
handset (2026-10-12, Wikipedia) a mistaken corner drag from mid-article carried the START to the
article's title. On the rig (2026-10-13, Chrome 143) one from row ~020 reached row 001's offset 0. So
a corner drag is only ever safe at the document's real edge, which is what the next section guards.

**So a page step scrolls with a swipe and then drags the handle across the visible band.**
Scrolling does not move a selection at all; only the drag does. A handle scrolled off screen
cannot be grabbed. So the swipe puts the moving handle at the near end of the band, and the drag
takes it to the far end (`SelectionDriver.pageStep`). The band is the page's outermost scrollable
node with the docked pad cut off: `[0,313][720,1152]` for Chrome on the rig. Measured the same day,
Chrome force-stopped first:

| press | result | time, gestures |
|---|---|---|
| `page ↓` from `bravo` on row 003 | row 014, same column, scroll 346 px | 1.25 s, 2 |
| `page ↓` × 3 more | 11 rows each (a 689 px band), the column kept | 1.22–1.28 s, 2 each |
| `end` from row 002 | the last character of row 400, 36 pages | 56.9 s, 72 |
| `page ↑` × 3, START edge | 11 rows each | ~1.3 s, 2 each |
| `start` from row 310, START edge | offset 0 of row 001, 30 pages | 50.4 s, 60 |
| `char →`, then `word →`, after 4 pages | 19 → 20 → 27, the anchor far off screen | 0.7 s, 1; 1.5 s, 4 |

The swipe stands still for 150 ms before it lifts, so it cannot fling. It scrolls 10–25 px less
than it travels, which is Chrome's touch slop, and the handle is re-located from the node's re-read
bounds after it, never predicted. The swipe starts at the band's far edge, beyond the moving handle,
in the half of the band the handle is not in, a quarter of the way in. It never starts within 42 dp
of the screen's top or bottom. Where nothing scrolls (the debug target's `TextView`), there is no
swipe: `page ↓` there went 11 → 30 in 1 gesture, and `page ↑` on the START edge 6 → 0.

**A planned scroll shorter than twice the touch slop is not swiped at all**
(`PAGE_SCROLL_SLOP_MULTIPLE`). A swipe that lifts inside the slop is a tap on the page, which
clears the selection. The drag then starts where the handle already is, a little short of the band's end.
Measured 2026-10-12 on the rig (Chrome 143, a served page of one-line rows, a hand scroll first so the
handle sat near the band's bottom), `⇞ page` then `→ char`:

| planned scroll | old build | new build |
|---|---|---|
| 13 px | `the selection changed during the scroll`, `HandleLost` in 783 ms; `→ char` `the pad cannot see a selection` | no swipe, 1 gesture, ~0.6 s; `→ char` `6 -> 7`, 2 runs of 2 |
| 23 px | swiped, `scrolled 4 of 23`, 2 gestures, 1.7 s | no swipe, 1 gesture, 0.58 s; `→ char` `6 -> 7` |
| 19, 23, 13 px on the START edge | not measured | no swipe; `→ char` / `← char` `0 -> 1 -> 0` |
| 33 px, and `page ↓` ×2 (348, 768 px) | swiped as before | swiped as before (`scrolled 16 of 33`), `← char` after it exact |

**The phone confirms it (2026-10-14, OnePlus 15, Chrome 154, `en.wikipedia.org/wiki/Text_editor`, the
page scrolled ~600 px by hand).** Chrome announced selections the old way, so the extended-selection
trial was not active. On the phone the slop is about 28 px, so the threshold logged as `56.0 px`. The
band was `Rect(0, 337 - 1272, 2180)`, and `⇞ page`'s near end was y 2033, so a word on the line whose
box ends at y 2013 (handle at 2062) plans a 29 px scroll. Every run below logged `a scroll of … is under
56.0 px, inside the touch slop — no swipe`, and the press then moved in 1 gesture:

| press | result |
|---|---|
| `⇞ page` on the START from `onto` (`1..5`), 2 runs | `scroll=29.0`, no swipe, the drag passed the image and was re-homed onto the hatnote, `Moved(1, 11)` in 0.57-0.63 s; `→ char` `11 -> 12`, 1 gesture |
| `⇄ swap`, `⇞ page` on the END from `onto` | `scroll=29.0`, no swipe, crossed the anchor, now the START, `Moved(5, 15)` in 0.62 s; `→ char` `15 -> 16` |
| `⇟ page` on the START from `use` on the hatnote's first line (handle at y 473 against a near end of 442) | `scroll=31.0`, no swipe, crossed the anchor, now the END, `Moved(8, 9)` in 0.62 s; `← char` `9 -> 8` |
| control: `⇞ page` from `onto` one line lower | `scroll=148.0`, swiped from (954, 361.5), `scrolled 119 of 148` |

**On the handset, the toolbar used to end a page run after one or two pages.** Measured 2026-10-05 on the
OnePlus 15 (portrait, Chrome 154 with the extended-selection flag Disabled) against
`en.m.wikipedia.org/wiki/Text_editor`. The band is `[0,337][1272,2180]`.

| press | result | time, gestures |
|---|---|---|
| `page ↓` ×2 from `interactive` | one band each (scrolls of 899 and 1771 px), the column kept | 1.6 s, 2 each |
| the third `page ↓` | `HandleCovered`: `nowhere to start a scroll clear of the toolbar` | 22 ms, 0 |
| `end` from `interactive` | one page, then the same refusal | 1.6 s, 2 |
| `⤓ end`, then a tap on `← char` 300 ms in | `stopped by a touch during the scroll`, selection intact | 0.75 s, 1 |
| `⇄ swap`, `⤒ start` from `software` | the page's first selectable text, the Wikipedia wordmark | 3.1 s, 4 |
| `⇄ swap` on a selection spanning paragraphs, then `← char` and `⇞ page` | both refused, "can't see the end — nudge its handle once", nothing touched | — |

The refusal had one cause. After the drag, the handle sits at y ≈ 2033..2055, just above the pad.
Chrome puts its toolbar below the selection, in that strip. On the phone the toolbar is wider than
half the screen, so it covers both swipe columns (25 % and 75 %), and `swipeStart` tried only one y.
The rig's toolbar never covered both. The `handset` profile reproduces it. On a served page of 400
one-line rows, Chrome's `Copy / Share / Select all / ⋮` toolbar measured `(121, 2058)-(971, 2226)`,
and the 75 % column is x 954.

**So when the toolbar covers both columns, the swipe starts beside it, on the band's side.** That
point is just inside the toolbar's nearer edge, in the column away from the handle only, because it
is on the handle's own row. It is used only when the swipe's end is still on the screen. Measured
2026-10-05 on the `handset` profile, Chrome force-stopped each run: `page ↓` ×4 from `bravo` moved
one band each, 1.8-1.9 s and 2 gestures. Presses 3 and 4 took the fallback (`scrolled 1655 of 1662`).
`end` went 22 pages to row 400 in 42.6 s and 44 gestures, the fallback included. Before, it stopped
on page 3.

**The swipe also waits for the toolbar, because a swipe placed while it is down lands on it.**
Chrome takes the toolbar down for the drag and puts it back after, below the handle, where the swipe
starts. Inside an `end` sweep the next page's swipe was placed in that gap. On the `handset` profile
it logged `toolbar=null` and `scrolled 0 of 1638`. That reads as the document's edge, so the corner
drag ended the sweep on page 3 with the selection at the screen's corner. Two `page ↓` runs in the
same sitting failed the same way. `pageStep` now places the swipe after
`awaitSelectionOnScreen`. Every measured wait was 25-225 ms.

**Even once it is back, the window list's toolbar can be the previous page's, so the swipe keeps
off the toolbar's whole ROW and away from the handle.** Measured 2026-10-14 on the rig (Chrome 143,
cold, a served page of six one-line rows and forty 340-character wrapped paragraphs, `⤓ end` from
`alpha` on row 002). The listed toolbar kept its width, but its left edge was anywhere from x 32 to 125
and its top anywhere from y 1085 to 1129 from one page to the next. Where the list put it over the
column away from the handle only, the swipe used to start in the handle's own column, at (540, 1138).
That was 41 px below the handle in one run, and 85 px in another. Both scrolled 0, and Chrome took its
toolbar down. In the second, the grab after it moved the END from 164 straight to 341, the document's
end, which is what `Select all` does. A first fix that kept the start just beside the listed toolbar
(14 px above its top) still scrolled 0 twice in 4 sweeps, and one of those ended the sweep 17 pages in.
So `swipeStart` now refuses any start on the toolbar's row, whatever its listed x, and any start
within the handle's reach (`PAGE_CLEARANCE_DROPS`, 42 dp). Then, when the toolbar is on the row, the
swipe starts in the away column, above both the listed toolbar and the handle by that reach
(`toolbar on the swipe's row; starting the scroll at (180.0, 1009.0)`). Chrome puts the toolbar just
beyond the moving handle, so that start is clear of it wherever it really is. After the change:

| run | result |
|---|---|
| `⤓ end`, cold, 5 runs | every sweep to the last paragraph's end (`17 -> 341`), 25-28 pages, 49-57 s; no `no toolbar after the scroll`, and the only short scrolls were the document's edge |
| `⇟ page` ×3, `← char`, `→ char`, `⇞ page` ×2, 2 runs | a page each; `268 -> 267 -> 268`, `226 -> 225 -> 226`, 1 gesture each |
| the debug target's `TextView` from `bravo` | `11 -> 12 -> 11`, `11 -> 19`, `⇟ page` `19 -> 30`, `30 -> 29 -> 30` |

A page step whose scroll falls short but does not reach the edge still advances less than a band
(`scrolled 370 of 738`). The old build did the same from the usual start (`496 of 814` from
(180, 1138)), so that shortfall is older than this change.

**The phone confirms it (2026-10-14, OnePlus 15, Chrome 154.0.8037.127).** Chrome announced selections
the old way (`seeded from a fresh selection`), so the extended-selection trial was not active. Chrome
was force-stopped and the service rebound before each run. Long-press `alpha` on row 002 of the rig's
page (served over `adb reverse`), or `that` in the lead of `en.wikipedia.org/wiki/Text_editor` at its
top, then `⤓ end`:

| page, 3 runs of 3 | result |
|---|---|
| the served page | `17 -> 341`, the last paragraph's end, in 20 pages, 34.1-34.4 s and 40 gestures. Pages 3 to 20 each logged `the toolbar Rect(56, 2115..2125 - 1114, 2269..2279) is on the swipe's row; starting the scroll at (954.0, 1887..1901)`, 147 px (42 dp) above the handle (y 2034-2045), and scrolled 1676-1687 of about 1750 px. The last page found the edge by `down=false` |
| Wikipedia | 4 pages to the footer's last node (`0..12`), 6.9-7.0 s and 8 gestures. Chrome put the toolbar above the selection there, so no page's toolbar was on the swipe's row, and every swipe started at y 2155.5 |

No page logged `no toolbar after the scroll` or `scrolled 0 of`. Control on the served page: `⇟ page` ×3
went one band each (`17 -> 56`, then the column kept), the third through the toolbar-row start, then
`← char` `56 -> 55` and `→ char` `55 -> 56`, 1 gesture each.

**A swipe that scrolls NOTHING mid-document is swiped again, once, from somewhere else.** On the rig
(2026-10-15, Chrome 143, a served page of 720 px margins and indented `<h2>`s ending in `Encoding 30`
over a 1500 px `<div>`), 1 `⤓ end` sweep of 4 stopped on `Encoding 30`'s 3. Its last swipe started at
(180, 1138), the start every other page used, logged `no toolbar after the scroll` and `scrolled 0 of
1009`, and the drag after it went nowhere. The selection was intact. What took the touch is not known:
12 more runs of the same sweep, with the toolbar now logged on every swipe line (`toolbar=...`), were
all clean. On those, the toolbar over a handle under the pad sat at `(205, 175)-(688, 271)`, nowhere
near the swipe. Now `judgeAndDrag` swipes once more when the scroll travelled less than the touch slop
and the scroller still lists the step's direction. The second start keeps a handle's reach from the
first (`swipeStart`'s `avoid`) and logs `the swipe scrolled 0 of … and the page can still scroll —
swiping again from (…)`. `adb shell run-as dev.mnaoumov.selectionpad touch files/force-dead-swipe`, then
`rig.ps1 rebind`, leaves every page step's first swipe undispatched on a debuggable build (it logs
`debug: not dispatching the swipe`). `rm` it and rebind to undo. Measured 2026-10-15 on the rig, Chrome
143 force-stopped before each run, long-press `charlie`, then `⤓ end`, `← char`, `→ char`:

| run | result |
|---|---|
| marker on, 2 runs | every swipe retried from (540, 1138) (9 and 8 retries), `Moved(35, 11)` in 10 page steps, 29-31 s and 40-42 gestures; then `11 -> 10 -> 11` |
| marker off, 2 runs | no retry, `Moved(35, 11)` in 22 s and 32 gestures; then `11 -> 10 -> 11` |
| control: one-line rows, `⇟ page` ×2, `← char`, `→ char` | one band each (`scrolled 586 of 600`, `692 of 718`), then `17 -> 16 -> 17` |

The undispatched swipe is not the rig's own failure, so the retry has not yet met a real zero scroll.

**`start`'s last drag lands on the first node's offset 0, and Chrome announces that as `0..0`.**
The node does not hold the anchor, so Chrome announces it as `0..focus`, and the focus is 0. The pad
read that as an empty selection. The step ended `HandleLost`, and every press after it said "the pad
cannot see a selection" while Chrome still showed one. That was the wordmark on the phone.
`inMovingFrame` now reads a START-edge `0..0` in a node without the anchor as `0..length`. A caret
that a tap leaves on a node's first character looks the same. So `perform` believes that reading
only while the toolbar is up. Measured 2026-10-05, both profiles: `start` from a fresh selection after
`⇄ swap` ended `Moved(…, 0)` on row 001, and `char →` then went `0 -> 1`, `1 -> 2` and back, 1
gesture each. A tap onto row 005's first character, then `char →`, logged `a caret on a node's first
character and no toolbar` and touched nothing. The rig's `page ↓` ×3 and `end` (26 pages to row 400)
were unchanged.

**A caret just after an image can be announced from the IMAGE's side, as a `0..0` in a node with no
text.** On the handset (2026-10-12, Wikipedia's `Text_editor`) a START `← char` from caret 1 of a figure
caption (`Editors like `) moved exactly one character, and Chrome drew the handle on the caption's
first caret. But the press logged `-> 0..0` and `HandleLost`, and every press after it said "the pad
cannot see a selection". That happened 2 times in 2. The rewrite above skips a snapshot whose node has
no text, so it never applied. The rig reproduces it with a served copy of the thumbnail markup
(`<figure>` as a table, `<a><img></a>`, then a `<figcaption>` opening `Editors like `). A START moved
onto the caption's first caret, whether by hand or by `→ char` back out of the block above, was
announced `0..0` from the image's link: an `android.view.View` with `srcLen=-1` and the image's box.
So for the START edge, `inMovingFrame` now re-homes such a `0..0` onto the first caret of the next
text leaf in tree order (`rehomedOntoText`, via `HandleLocator.textLeafAfter`), and then applies the
rewrite above to it. A page drag still sees the landing as it arrived (`Snapshot.rehomedFrom`), so
its move off a text-less node is unchanged. The held grab's log line now names the landing's node
(class, length and box, never its text). Measured 2026-10-13 on the rig, Chrome 143 force-stopped
before each run:

| press | result |
|---|---|
| START dragged by hand onto the caption's caret 0, then `→ char`, `← char` ×2, `→ char` | `0 -> 1 -> 0`, 1 gesture each, then `0 -> 21` into the lead row above and back `21 -> 0`, each re-homed, 2 gestures |
| START dragged onto caret 1, then `← char`, `→ char`, `← char`, `← char` | `1 -> 0 -> 1 -> 0`, then out into the row above, nothing blind |
| `⇞ page` on the START from the paragraph below (the drag passes the image) | the corner drag's text-less landing re-homed, `Moved(10, 0)` on the lead row; `→ char` / `← char` `0 -> 1 -> 0` |
| control: the debug target's `TextView`, `char →`, `char ←`, `word →` from `bravo` | `11 -> 12 -> 11`, then `11 -> 19` |

On the rig the `1 -> 0` press itself was announced from the caption, so only the hand drag and the
`→ char` from the row above produced the image-side `0..0` there. The re-homing is for the START only,
because the START is the only edge that has been seen announced this way.

**On the phone the re-homing fires, but there the `0..0` is the caret BEFORE the image** (2026-10-14,
OnePlus 15, Chrome 154, `en.wikipedia.org/wiki/Text_editor`). Chrome announced selections the old way,
so the extended-selection trial was not active. Long-press `features`, then `⇞ page`. The drag landed on
the image (`0..0, srcLen=-1`) and moved on to the caption's first caret, `Moved(…, 0, crossedNode=true)`
in 1.9 s and 3 gestures, with the image not selected. `→ char` then went `0 -> 1` in 1 gesture. `← char`
grabbed at x 192.5 and held the pointer at x 161.5, left of the caption's left edge (196). It logged `a caret
announced from a node with no text (in View srcLen=-1 Rect(196, 337 - 1074, 1030)) — reading it as the
first caret of the text after it` and `Moved(1, 0)` in 1 gesture and 0.7 s, and the pad stayed sighted.
But the screenshot showed the whole image selected, with the START handle at the image's bottom-left,
about (160, 1070). So every press after it grabbed at the caption's row (y 1163), where no handle was:

| press, after the re-homed `← char` | result, 2 runs of 2 |
|---|---|
| `→ char` | held grab and 12 grow tries silent, `HandleLost` in 6.3-7.3 s, the selection intact |
| `← char` | held grab and 6 snap-throughs to x 0 silent, `Moved(0, 0)`, "didn't move" |

No press said `the pad cannot see a selection`, so the blindness this entry fixes is gone on the phone.
What remains is that an image-side `0..0` can be either caret, and the pad cannot yet tell which. That
is tracked on its own.

**The `← char` went past the caption's box, and that is what selected the image.** The step is sized by
the character it crosses, and on the phone the `E`'s rectangle starts at x 193 while the caption's box
starts at 196. So the pointer stopped 3 px left of the caption, and Chrome hit-tested the figure beside it,
which put the START before the image. The rig's rectangles start at the box, so the pad's step stayed on
the caption there. A hand drag (`input motionevent`) 6 px further left selected the image on the rig too,
announced exactly as the caret after it: `0..0` from the image's link, `srcLen=-1`, the image's box. Two
changes:

- **A step onto a node's outer caret aims a quarter character inside the node's box** (`insideTheNode`),
  on Blink and for a one-line box. It logs `aim: … would put caret 0 on or past the edge of the node's box`.
  Inside the box the nearest caret is still the outer one.
- **The toolbar says which caret it is** (`startBeforeAnImage`). Chrome puts its toolbar above a
  selection's start when it fits. With the START on the caption, it sits over the image's lower part. With
  the image selected, the rig put it wholly above the image (`273..369` against an image top of 385). The
  phone put it below the caption (`1212..1366` against a caption top of 1030), because the image's own top
  left no room. So a re-homed START is the caret before the image when the toolbar is wholly above the
  image, or below the text's first row with room for it above. `→ char` then carries the START from the
  image's bottom-left onto the text's first caret (`offTheImage`). Every other press ends `EdgeUnknown`
  ("can't see the start — nudge its handle once") with nothing touched.

The phone also showed that a START re-homed into the node that holds the ANCHOR was handed back as the
image's `0..0`, so the pad went blind. `inMovingFrame` now reads it as `0..anchor`.

Measured 2026-10-14 on the rig (Chrome 143, the served thumbnail page) and on the phone (OnePlus 15,
Chrome 154, `en.wikipedia.org/wiki/Text_editor`, the old announcement in effect). Long-press `like` in the
caption, then `⇄ swap` and `⇤ word` to `0..12`. On the phone Chrome was force-stopped and the service
rebound before each run:

| press | rig | phone, 2 runs of 2 |
|---|---|---|
| `→ char`, `← char`, `→ char`, `← char` | `0 -> 1 -> 0 -> 1 -> 0`, aimed at 96 instead of 92, 1 gesture each | the same, aimed at 172.25 instead of 161.5, 1 gesture each, 0.56-0.74 s; the screenshots show `Editors like` selected and the image not |
| START dragged by hand onto the caret before the image, then `← char` | `the toolbar … is wholly above the image`, `EdgeUnknown` in 42 ms, 0 gestures | `the toolbar … is below the text's first row`, `EdgeUnknown` in 11-15 ms, 0 gestures |
| then `→ char` | `carrying the START from the image's corner (92.0, 653.0)`, onto `0..12`, 1 gesture | from `(164.5, 1051.0)`, onto `0..12`, 1 gesture, 0.57 s; the image no longer selected |
| then `→ char`, `← char` | `0 -> 1 -> 0`, 1 gesture each | not run; the `← char` from caret 0 took the block step into `Notepad.[1][2][3]` |

The controls are unchanged: `⇞ page` from the paragraph below through the image to the lead row, then
`0 -> 1 -> 0` and `AtDocumentEdge`, and the debug target's `TextView` (`11 -> 12 -> 11`, `11 -> 19`). In
one phone run the `→ char` back out of `]` into the caption, which holds the anchor, crossed the anchor
and left the selection on `Mousepad, shown here, are often in…`. That block step is older than this
change, and it is tracked on its own.

**The phone confirms the toolbar fallback, and finds four defects the rig did not show** (2026-10-05,
OnePlus 15, Chrome 154.0.8037.92 with the extended-selection flag Disabled,
`en.m.wikipedia.org/wiki/Text_editor`). The mobile skin collapses every section after the lead, so
expand a few before measuring. Otherwise the page ends after two bands and every later press is
the document's real edge.

| press | result |
|---|---|
| `page ↓` ×3 from `interactive` | one band each, 1.58–1.59 s and 2 gestures; presses 2 and 3 logged `the toolbar Rect(56, 2136 - 1114, 2290) covers both columns; starting the scroll at (318.0, 2111.5)` |
| the fourth `page ↓`, and `end`'s fourth page | `scrolled 1382 of 1537 — the document's edge` (1540 for `end`), mid-article, then the corner drag |
| `⇄ swap`, `⤒ start` from `interactive` | the wordmark, `Moved(4, 0)` in 1.58 s and 2 gestures |
| `→ char` after that | `nothing announced — the pad cannot see a selection` |
| `⤒ start` from `Rich`, the first word of its line | the grab at x 24.5 announced nothing, `Moved(0, 0)` |

- **A collapsing top bar reads as the document's edge.** The fourth swipe hid Chrome's omnibox (the
 band's top went from 337 to 141), and the scroll came up about 158 px short, against the usual
 31–35 px. The same collapse, landing after the bounds were re-read, made an earlier first press's
 grab miss by the omnibox's 196 px.
- **The wordmark is an `android.widget.Image` with no text**, so its `0..0` comes from a node of length 0, and
 `inMovingFrame`'s rewrite (above) skips any snapshot with `sourceLength <= 0`. Row 001 on the served
 page was text, which is why the profile passed. Fixed on the rig, below. On the phone the move off the image then landed on the header's hidden `Search` button, so the pad was still blind. The walk now skips controls, which is fixed on the rig and confirmed on the phone (after the crossing table below).
- **A START handle at the left margin is not grabbed.** The touch-down falls in OxygenOS's own edge-gesture
 strip, which stock Android's exclusion does not reach. Not fixable from the pad; it now says so, below.
- **An upward page swipe starts at y 361**, where heads-up notifications appear. Straight after one
 `start` press, a WhatsApp chat was in the foreground, with no real finger on the screen.

**So `start` and `end` hold their last drag, and step off an image onto the text beyond it.**
`toDocumentEdge` grabs, holds at the screen's corner, and reads where the edge landed. Where that is a
node with no text (`srcLen <= 0`, or class `android.widget.Image`, whose text Chrome sets to the file
name when nothing else names it), the pointer moves on to the outer caret of the next text node in
tree order, without lifting: the first caret for `start`, the last for `end`. From the corner that move
is a shrink, so it lands on the caret. The tree walk under it (`adjacentTextLeaf`) also skips images
now. Before the change, on the rig against a served page opening with `<a><img alt=…></a>`, the corner
drag was announced `0..1` from the link's text-less `android.view.View` (`srcLen=-1`), and the next
`→ char` ended `HandleLost`. A bare `<img>` was announced `0..0` from the `Image`, with `srcLen=8`.
Measured 2026-10-05 after the change, on the rig, Chrome force-stopped before each run:

| page, press | result |
|---|---|
| `<a><img></a>` first, `⤒ start` on the START edge, then `→ char` ×2, `← char` | `0..0` of row 001, then `0 -> 1 -> 2 -> 1`, 1 gesture each, 3 runs of 3 |
| the same page and a bare `<img>` first, `⤒ start` on the END edge | the move off the image fired 4 of 4, onto row 001's caret 0 (the END edge then went blind; fixed, see the entry below) |
| a bare `<img>` last, `⤓ end` | the corner flapped between the image and row 120, the move landed on `0..38`, then `38 -> 37 -> 36 -> 37`, 2 runs of 2 |
| text only, `⤒ start` and `⤓ end` | unchanged: `0..0` of row 001 and `0..38` of row 120, the char presses after them exact |

The START edge on the bare-`<img>` page never reached the image in four runs: the corner stopped on
row 001's caret 0. The `Image` reading was therefore exercised only through the END-edge and `end` runs.
A `start` now costs 3 gestures and ~2.0 s where the image is met, against 2 and ~1.6 s.

**`start` on the END edge carries the END past the anchor, and from then on the pad moves the START.**
That is the desktop's `Ctrl+Shift+Home` with the focus at the end: the anchor stays, and the selection
becomes the document's start up to it. Chrome's handle drag does the same. Before the fix, Chrome
announced the landing as `0..0` in row 001's frame. Read as an END, that is an empty selection, so the
press ended `HandleLost` and every `→ char` / `← char` after it logged nothing (4 runs of 4). Now a
corner drag on the anchor's side checks whether it crossed (`SelectionDriver.crossedTheAnchor`): in the
anchor's own node by the anchor/focus order turning over, anywhere else by the landing being outside
the anchor's node. When it did, `crossTheAnchor` flips the active edge without `⇄ swap`'s side effects,
and the status line adds `now moving the start`. `end` on the START edge is the mirror. Measured
2026-10-05 on the rig, Chrome 143, a fresh service process before each run:

| page, press | result |
|---|---|
| text only, `⤒ start` on the END from `alpha` (`8..13` of row 004), then `→ char` ×2, `← char` | `Moved(13, 0)`, now the START: `0 -> 1 -> 2 -> 1`, 1 gesture each, 3 runs of 3; the screenshot showed row 001's `r` up to row 004's `alpha` |
| `<a><img></a>` first, the same presses | the move off the image, then the same, 2 runs of 2 |
| `⇄ swap`, `⤓ end` on the START, then `← char` ×2, `→ char` | `Moved(8, 38)` on row 120, now the END: `38 -> 37 -> 36 -> 37`, 2 runs of 2 |
| controls: `⤒ start` on the START, `⤓ end` on the END | unchanged, no flip |
| the debug target's `TextView`, `⤒ start` on the END from `bravo` | the handle stops on 7, one short of the anchor, so no flip; `7 -> 8 -> 9 -> 8` |

**The phone confirms the crossing, but the move off the image still leaves the pad blind there, and a
`start` from the page's top reloads the page** (2026-10-10, OnePlus 15, Chrome 154 with the
extended-selection flag Disabled, `en.wikipedia.org/wiki/Text_editor`). With the page scrolled about
440 px, long-press `interactive` (`4..15`), then `⤒ start` on the END. The scroll fell short (`scrolled -441
of -1084.0 — the document's edge`), and the press logged `the edge crossed the anchor — now moving the
START`. The status line read `moved into another block; now moving the start`, and the screenshot showed
the selection from the wordmark up to the start of `interactive`. But the wordmark is where it started:
the walk beyond it found the header's `Search` button (an `android.widget.Button` whose 6-character text is
the search icon's label, never drawn) and said it `is wrapped and will not measure`, so nothing moved it
on. With `⇄ swap` first, the same corner drag landed on the wordmark, announced as `0..0, srcLen=-1`, which
is how the phone's wordmark reads. The move off the image fired, and it aimed at that `Search` button.
The selection then started on the search icon. In both runs `→ char` and `← char` logged `nothing
announced — the pad cannot see a selection`. So the walk has to skip nodes that are not page text.

With the page already at its top, the same `⤒ start` swiped downward from (954, 361.5), and that is
Chrome's pull-to-refresh: the page reloaded and the selection was gone. The pad read the reload as a
1130 px scroll and reported `Moved(4, 15)`. A hand `input swipe` from the same point showed the refresh
spinner.

**So a page step first asks the page whether it can scroll that way, and where it cannot, it does not
swipe.** `contentBand`'s scroller lists its scroll actions, and Chrome keeps them current: at the page's
top it lists `ACTION_SCROLL_DOWN` and `ACTION_SCROLL_FORWARD` only, mid-page all four, at the bottom
`ACTION_SCROLL_UP` and `ACTION_SCROLL_BACKWARD` only. `pageStep` reads the directional pair where the
node lists one, else forward/backward, and when the step's way is missing it goes straight to the
document-edge corner drag (`the page cannot scroll up — already at the document's edge, no swipe`). A
scroller that lists none keeps the old swipe. Measured 2026-10-12 on the rig (Chrome 143, force-stopped
before each run, a served page of an `<h1>` and 120 one-line rows, `alpha` on row 005 long-pressed with
the page at its top):

| press | old build | new build |
|---|---|---|
| `⤒ start` on the END | swiped down from (540, 285), `scrolled 0 of -385`, `Moved(13, 13)`; the page came back scrolled to row 012 with no selection | no swipe, `now moving the START`, onto the heading's offset 0 (`0..11`), 1 gesture, ~0.6 s, 2 runs of 2 |
| `⤒ start` on the START, `⇞ page` on the START | not measured | no swipe, onto the heading's offset 0, 1 gesture, ~0.6 s, 3 runs of 3; `→ char` / `← char` after it `0 -> 1 -> 0` |
| `⇟ page` at the page's bottom, START on row 108 | not measured | no swipe, crossed the anchor onto row 120's end, then `← char` `33 -> 32` |
| controls: `⇞ page` scrolled 700 px; `⤓ end` from the top | as before | both swiped as before; `end` ran 7 pages and found the edge by the short scroll |

On the old build the first run's swipe landed on Chrome's "Translate page?" bar, which hid the defect.
Serve such a page with `<html lang=en>`.

**The phone confirms it (2026-10-13, OnePlus 15, Chrome 154.0.8037.127 with the extended-selection flag
Disabled, `en.wikipedia.org/wiki/Text_editor` at its very top with the wordmark on screen).** There the
scroller listed `[16908346, 4096]`, i.e. `up=false down=true`. Every press below logged `the page cannot
scroll up — already at the document's edge, no swipe`. No refresh spinner appeared, the page did not
reload, and the selection survived. Long-press `interactive` (`4..15`):

| press | result |
|---|---|
| `⇄ swap`, `⤒ start` | the corner drag landed on the wordmark (`0..0, srcLen=-1`) and moved on to the heading, `Moved(4, 0)` in 0.82 s and 2 gestures; `→ char` `0 -> 1`, 1 gesture |
| `⇄ swap`, `⇞ page` | the same, 0.85 s and 2 gestures; `→ char` `0 -> 1` |
| `⤒ start` on the END | `the edge crossed the anchor — now moving the START`, `Moved(15, 0)` in 0.87 s; `→ char` `0 -> 1`, `← char` `1 -> 0`, 1 gesture each |
| `⇞ page` on the END | the same crossing, `Moved(15, 0)` in 0.86 s |
| control: page scrolled ~550 px by hand, `⇞ page` from `simple` | `up=true down=true` (`[16908344, 16908346, 4096, 8192]`), swiped from (954, 361.5), `scrolled 32 of 61`, one band; `→ char` after it `10 -> 11` |

**So the walk skips controls: a button's text is its label, not page text.** `adjacentTextLeaf` now
passes over any node of a class in `HandleLocator.NOT_PAGE_TEXT_CLASSES`, along with its children: the
image, and Button, ImageButton, ToggleButton, CheckBox, RadioButton, Switch, EditText, Spinner, SeekBar and
ProgressBar. The landing test `holdsNoText` reads the same set, so a corner drag that lands on such a
control moves on too. The rig's served page reproduces the phone's header: `<a><img src=/wordmark.svg></a>`,
then `<button>` holding an icon `<svg>` and a clipped `<span>Search</span>`, then `<h1>Text editor</h1>`,
then 120 one-line rows. Chrome reports that button as `android.widget.Button` with the text `Search`, as on
the phone. An `aria-label` alone comes through as a content description, with no text, so it never
reproduced the defect. Measured 2026-10-12 on the rig (Chrome 143, force-stopped before each run, page
scrolled ~400 px, long-press `alpha` on row 005):

| press | old build | new build |
|---|---|---|
| `⇄ swap`, `⤒ start`, then `→ char`, `← char` | `adjacent: the next node (6 chars …) is wrapped and will not measure`, `HandleLost`; the next press `the pad cannot see a selection` | onto `0..11` of `Text editor`, 3 gestures, ~1.9 s; `0 -> 1 -> 0` (or `-> 2 -> 1`), 1 gesture each, 3 runs of 3 |
| `⤒ start` on the END (the anchor crossed), then `→ char`, `← char` | not measured | `now moving the START`, onto `0..11`; `0 -> 1 -> 0`, 1 gesture each, 2 runs of 2 |
| control: `→ char`, `← char` across rows 004/005 from `delta` | as before | `33 -> 1 -> 33`, the block step, 2 gestures each |

**The phone confirms it (2026-10-12, OnePlus 15, Chrome 154.0.8037.127, `en.wikipedia.org/wiki/Text_editor`,
the page scrolled about 300 px with the omnibox showing).** Long-press `interactive` (`4..15`), then `⤒ start`.
Every run logged `the drag left the edge in a node with no text (0..0, srcLen=-1)` and `adjacent: the next
node (11 chars at Rect(56, 596 - 1218, 732))`, i.e. the `Text editor` heading, not the `Search` button. The
press ended `Moved(…, 0, crossedNode=true)` in 1.9-2.0 s and 3 gestures, and the screenshot showed the
selection starting on the heading's `T`. `→ char` then went `0 -> 1` in 1 gesture and 0.57 s, and `← char`
`1 -> 0` in 1 gesture and 0.70 s, with no `cannot see a selection`.

| press | runs | result |
|---|---|---|
| `⇄ swap`, `⤒ start` on the START, `→ char`, `← char` | 3 of 3 | onto `0..11` of the heading; `0 -> 1 -> 0` |
| `⤒ start` on the END (the anchor crossed), `→ char`, `← char` | 3 of 3 | `now moving the START`, `Moved(15, 0)`; `0 -> 1 -> 0` |

The START handle on the heading's first caret is drawn at the left margin, and every grab there (x 24.5 and
76.5, y 781) logged `is in a side gesture zone` and was answered. So at that height OxygenOS's edge strip
did not swallow the grab, unlike the margin grabs lower down recorded under *A handle at the screen's side
margin*. Chrome's extended-selection flag was at Default for this whole pass: the change to Disabled was lost
to a force-stop straight after it. With the flag at Default this Chrome announced the selection the old way
(`seeded from a fresh selection`), so the server trial that blinded the pad (*The handset IS that 36.0
device*) was not active on the phone that day.

**With the omnibox hidden, the same `⤒ start` opened the Quick Settings shade.** The band's top was the
status bar's bottom (141), and the downward swipe started at y 165.5. OxygenOS pulled its shade down over
the screen, the page scrolled 0, and the grab then refused (`another app's window Rect(0, 0 - 1272, 2772)`),
`Obstructed` with the selection intact.

**So the top guard on a swipe's start is now measured from the status bar, not from the screen's top.**
Before this, an upward page's swipe started no higher than 42 dp from the screen's top: 147 px on the phone,
which is 6 px below a 141 px status bar. Now it starts no higher than 42 dp below the deepest of the status bar
(`statusBars`, visible or not), the top `systemGestures` zone and the `mandatorySystemGestures` zone
(`GestureDispatcher.systemTopInset`). The rig cannot show the shade itself. On stock Android only a swipe that
starts INSIDE the status bar opened it: probes from y 60 and 140 did, and ones from 170, 178 and 190 did not.
The rig's Chrome also never hides its omnibox. So the rig reproduces the band's shape with a served page that
calls `requestFullscreen()` on a tap. That hides the status bar, the band's top reads 159, and the
mandatory gesture zone is `[0,0][720,183]`. Click the `Viewing full screen` hint's `Got it` once, or it is
the foreign window the swipe moves around. Measured 2026-10-13 on the rig, Chrome 143 force-stopped before
each run, 200 one-line rows, three hand scrolls, long-press `alpha`, `⇞ page`, `← char`, `→ char`:

| build | swipe from | result |
|---|---|---|
| old | (540, 173), inside the 183 px gesture zone | scrolled -314 of -331; stock let it through |
| new, 3 runs | (540, 267), 183 + 84 | scrolled about -356 of -377, then `← char` and `→ char` one character each |
| new, omnibox shown (band top 271), 2 runs, then `⇟ page` ×2 | (540, 285), unchanged | as before; `⤓ end` ran to row 200's end |

**The phone confirms it (2026-10-14, OnePlus 15, Chrome 154, `en.wikipedia.org/wiki/Text_editor`).** Chrome
announced selections the old way (`seeded from a fresh selection`), so the extended-selection trial was not
active. The phone's top `mandatorySystemGestures` zone is `[0,0][1272,183]`, deeper than its 141 px status bar,
so the guard is 183 + 42 dp (147) = 330. Hand scrolls did not hide the omnibox on a tab that had been open a
while, even after a pull-to-refresh. After `am force-stop com.android.chrome` and reopening the page, the
first hand scroll (`input swipe 600 1500 600 1060 600`) hid it, and the band's top read 141. Then long-press
`interactive` (`4..15`), `⇄ swap`, and the press. The service was rebound before each run, because the active
edge outlived a fresh selection then (no longer, since 2026-10-30), so a `⇄ swap` straight after the previous
run's swap moved the END instead.

| press | result |
|---|---|
| `⤒ start` on the START, 3 runs | `scroll swipe from (954.0, 330.0)`, the shade stayed up and Chrome kept the focus, `scrolled -451..-455 of -1094..-1098` with the band going `141 -> 337` and `up=false`, so the document's edge; the corner drag moved off the wordmark onto the heading, `Moved(4, 0)` in 1.9 s and 3 gestures |
| `⤒ start` on the END (the previous run's swap carried over), 1 run | the same swipe from (318.0, 330.0), `scrolled -448 of -1091`, crossed the anchor, now the START, `Moved(15, 0)` |
| `⇞ page` on the START, 3 runs | `scroll swipe from (954.0, 330.0)`, the shade stayed up, `scrolled -448..-455`, the edge by `up=false`, `Moved(4, 0)` in 1.9 s and 3 gestures |

No press ended `Obstructed`. Every scroll fell about 640 px short because the page reached its top, and the
omnibox came back during it. The scroller had stopped listing `up`, so these were real edges, not the
2026-10-12 short scroll from y 165.5.

**An ordinary page step can land on the image too, so every page drag is held, not only the corner's.**
When the page reaches its top inside a step whose scroll is not short, there is no corner drag, and the
step's released drag to the band's top landed on the wordmark. It ended `HandleLost`, and the pad could
not see the selection after it: a released drag cannot be taken back off an image, because nothing
locates a handle there. `holdOntoText` now does every page step's drag, to the band's far end or to the
corner, and moves off a text-less landing the same way. Measured 2026-10-12 on the rig (Chrome 143,
force-stopped before each run, the header page above scrolled ~150 px, long-press `alpha` on row 008):

| press | old build | new build |
|---|---|---|
| `⇄ swap`, `⤒ start` (`scrolled -112 of -131`, not short), then `→ char` | `drag to (152.0, 343.0) -> HandleLost`, then `the pad cannot see a selection` | the move off the image (`0..0, srcLen=-1`) onto `Text editor`, then the corner page; `0 -> 1 -> 0`, 1 gesture each, 2 runs of 2 |
| `⇞ page` on the END (the same scroll) | not measured | off the image (`0..1`), crossed the anchor onto `0..11`, now the START; `0 -> 1 -> 0` |
| controls: `⇟ page` ×3, `⇞ page`, `⤓ end` mid-document | as before | one band each, the column kept (`14 -> 14` a row-shape on); `end` 7 pages to row 120's 33, then `33 -> 32 -> 31 -> 32` |
| control: the debug target's `TextView`, `⇟ page`, `← char`, `→ char` | as before | `11 -> 30`, then `30 -> 29 -> 30` |

**The phone confirms it (2026-10-14, OnePlus 15, Chrome 154.0.8037.127, Wikipedia's desktop skin).**
Chrome announced selections the old way (`seeded from a fresh selection`), so the extended-selection
trial was not active. The case is narrow to set up. The step's scroll must reach the page's top, and
it must fall short by no more than a line (`judgeAndDrag`). Otherwise the scroller stops listing `up`,
and the short scroll sends the step to the corner drag. So the handle, measured with the page at its
top, has to sit within a line above the band's near end (y 2033 here). `Text_editor` has its image
there and nothing selectable. On it, `⤒ start` from `interactive` with the page scrolled ~330 px
logged `scrolled -325 of -968.0 — the document's edge` and took the corner drag, which was already
confirmed. `Plain_text` does have text there. Scroll it ~375 px by hand and long-press `encoding` in the
lead (`41..49` of a wrapped 77-character node). The step then logged `scrolled -374 of -461.0`, and the
ordinary drag to (255.5, 484) logged `the drag left the edge in a node with no text (0..0, srcLen=-1)`.
It moved on to the `Plain text` heading's first caret, `Moved(41, 0, crossedNode=true)`:

| press | result |
|---|---|
| `⤒ start` on the START, 2 runs | the ordinary drag moved off the wordmark onto `0..10`, then the corner page (`cannot scroll up`) also moved off it; 2.8 s, 5 gestures; `→ char` `0 -> 1`, `← char` `1 -> 0`, 1 gesture each |
| `⇞ page` on the START, 2 runs | the ordinary drag only, off the wordmark onto `0..10`, 1.9-2.0 s, 3 gestures; `0 -> 1 -> 0`, 1 gesture each |
| control: `⇟ page` ×3 on `Text_editor` from `often` | one band each (`scrolled 1466 of 1494`, `1480 of 1508`, `1613 of 1648`), each drag straight down at its grab's column; `→ char` / `← char` `6 -> 7 -> 6` |

On `Plain_text` the third `⇟ page` landed the END on a collapsed section heading's first caret. That
was announced `0..0` and ended `HandleLost`, and the pad was blind after it. That is tracked on its own.

**A page drag that ends in the margin above a block can leave the END on that block's first caret,
and Chrome announces it `0..0`, so it moves back onto the end of the text before it.** Measured on the
phone (2026-10-14, Wikipedia's `Plain_text`): the third `⇟ page` put the END on a collapsed section
heading's first caret, logged `an END announced 0..0 … the text before it is not on its row`, ended
`HandleLost`, and every press after it said "the pad cannot see a selection". `endBeforeSeam` leaves
such a `0..0` alone on purpose, because the handle is drawn on the block's own row. The rig reproduces
it with a served page whose drag lands in the margin left of an indented `<h2>` (`padding-left: 420px`,
`margin-top: 80px`): Chrome puts the END on the heading's caret 0. Now `holdOntoText` sees such a
landing with the pointer still down (`endOnBlocksFirstCaret`) and moves it onto the previous text
leaf's last caret (`backOntoPreviousText`, `adjacentNodeCaret(forward = false, oneIn = false)`). That
move is a shrink, so it lands on the caret, and the page gives up that one character. Measured
2026-10-14 on the rig, Chrome 143 force-stopped before each run:

| page, press | old build | new build |
|---|---|---|
| a 720 px margin above `Encoding 1`, `⇟ page` from `charlie`, then `← char`, `→ char`, 3 runs | `HandleLost` in 1.7 s, then `the pad cannot see a selection` | `27 -> 36` (the paragraph's end) in 2.0 s and 3 gestures; `36 -> 35 -> 36`, 1 gesture each |
| an 80 px margin above `Encoding 8` after 21 rows, `⇟ page` ×2, `← char`, 2 runs | not measured | the second page moved back onto `Body row 7`'s end, `26 -> 31` (a whole band), then `31 -> 30` |
| controls: one-line rows `⇟ page` ×2 and `⤓ end`; the debug target's `TextView` `⇟ page`, `← char`, `→ char` | as before | as before (`11 -> 30 -> 29 -> 30`); the `end` stop on a cold wrapped node is the open defect below |

**The phone confirms it (2026-10-14, OnePlus 15, Chrome 154).** Chrome announced selections the old way
(`seeded from a fresh selection`), so the extended-selection trial was not active. On the same served
80 px page, long-press `alpha` in `Paragraph 1`, then `⇟ page` ×3. Pages 2 and 3 each logged `the drag
left the END on a block's first caret` and moved back onto `Body row 15`'s and `Body row 31`'s end
(`Moved(25, 32, crossedNode=true)` in 2.0 s and 3 gestures). The screenshot showed the selection up to
`Body row 31 alpha bravo charlie.` with its handle drawn there, and `← char`, `→ char` went
`32 -> 31 -> 32`, 1 gesture each.

**A margin taller than a page used to stall, so a step that started on the caret it would move back to
goes INTO the block instead.** Where nothing but margin lies between the previous block and the heading,
every page lands in the same margin, and moving back put the END on the same caret: on the rig's 720 px
page the second `⇟ page` went `36 -> 36`, "didn't move", and `⤓ end` stopped there. Now, when the text
before the block is the step's own node and the step started on its last caret, `intoTheBlock` moves the
held pointer along the block's row to its end (a grow, `0..8` of `Encoding 1`), then slides back toward
caret 1 (a shrink), and lets go. A slide that reaches `0..0` goes back to the row end. The slide lands on
3, not 1, because the grow snapped to the word's end and Chrome's shrink keeps that lead. A page does
not count characters, so that is left alone. The block's caret is read from the landing's own text
node, not from the tree walk. The walk finds the `<h2>`, whose box was `(21, 1269 - 576, 1351)` against
its text's `(576, 1269 - 720, 1351)`. A cold node is re-asked every 100 ms for up to 1 s, with the
pointer held. The same move is taken where the text before the block refuses to measure, which used to
end the press `HandleLost`. Measured 2026-10-14 on the rig, Chrome 143 force-stopped before each run, a
served page of thirty one-line `<p>`s, each followed by an `<h2>` 720 px below it and indented 420 px.
Long-press `charlie` in `Paragraph 1`, then:

| press | before | after |
|---|---|---|
| `⇟ page` ×4, then `← char`, `→ char`, 4 runs | `35 -> 36`, then `36 -> 36` on every page | `35 -> 36` (`Paragraph 1`'s end), `36 -> 3` (into `Encoding 1`, 3 gestures, ~1.2-2.3 s), `3 -> 36` (`Paragraph 2`'s end), `36 -> 3` (`Encoding 2`); then `3 -> 2 -> 3`, 1 gesture each |
| `⤓ end` | stopped on page 2 | 56 pages to `Encoding 29` in 134 s (the caret wait answered after 100 ms 8 times); an earlier build without the wait or the cold fallback ran 47 and 32 pages and ended on a cold node |
| controls: the 80 px page above, `⇟ page` ×2, `← char`, `→ char`, 2 runs; the debug target's `TextView` from `bravo` | as before | `35 -> 26 -> 23 -> 22 -> 23`; `11 -> 12 -> 11`, `11 -> 19`, `⇟ page` `19 -> 30`, `30 -> 29 -> 30` |

The `⤓ end` run stopped at `Encoding 29` on a page whose swipe from (180, 1138) scrolled 0 of 1011 px
mid-document (`short, but the page can still scroll down, so not the edge`). That did not come back
once the swipe kept off the toolbar's row (the entry above): three later sweeps of the same page ran
about 60 pages each with no short scroll (2026-10-14, Chrome 143). But each one stopped on `Encoding 30`'s
offset 3, and that was a defect of its own: the next entry.

**The phone confirms it (2026-10-14, OnePlus 15, Chrome 154.0.8037.127), on a page reshaped to the
phone.** Chrome announced selections the old way (`seeded from a fresh selection`), so the
extended-selection trial was not active. The rig's page does not keep its shape on the phone. With
`padding-left: 420px` wider than the 363 CSS px viewport, Chrome zooms the page out to about 2.3 px per
CSS px, and each heading's text starts at its box's right edge and runs past the screen's right edge. So
the move along the heading's row stays inside `Encoding` and never passes the word's middle, and Chrome
holds `0..0`. At 340px the page still zooms and the heading wraps. At 720px of margin and no zoom, the
heading lands at y 2668..2772, under the gesture bar, and every press after the step is refused
(`InGestureBar`). The page that keeps the rig's shape has `Para N has charlie.` paragraphs, `<h2>`s with
`padding-left: 190px` (text at x ~723..1180, right of the END's column, x 641) and `margin-top: 530px`,
so the heading lands just under the pad's top. Chrome was force-stopped before each run. Long-press
`charlie` (`11..18`), then:

| press, 3 runs of 3 | result |
|---|---|
| `⇟ page` | `moving back onto the last caret of the text before it`, `18 -> 19`, 3 gestures, 1.9 s |
| `⇟ page` | `the text before it is where this step started — into the block instead`, `along the row -> 0..10, then onto caret 1 -> 0..1`, `Moved(19, 1, crossedNode=true)`, 4 gestures, 2.1-2.3 s |
| `⇟ page` ×2 | `1 -> 19` (`Para 2`'s end), then `19 -> 1` into `Encoding 2` the same way |
| `← char`, `→ char` | `1 -> 19` (the step out of a block's first character), 2 gestures; `19 -> 1` (`next block: along the row -> 0..10, then back … -> 0..1`), 3 gestures |
| `⤓ end` | 62 page steps, 30 of them into a heading, to `Encoding 30` in 130 s and 215 gestures |

The heading's row is under the pad, and the held pointer's moves along it still reach Chrome. The sweep
ended on 9 of `Encoding 30`, not on its end. On the phone that heading wraps (`Encoding` / `30`), and
the closing move onto its last caret aimed at (871.5, 2026), the pointer's row, not the caret's.
The phone also showed a page step leaving the END on a row below the screen, which no later press can
reach, and on the zoomed page, a margin step whose settle never went quiet (1 run of 3), and a node that
could not be re-read after page 1 (1 run of 3). Both are tracked on their own.

**A heading's text box can end LEFT of its own first glyph, so the move into it goes to the screen's
side.** On the phone (2026-10-14, Chrome 154, `padding-left: 420px` `<h2>`s) the heading's box was
`Rect(36, 1892 - 1009, 2033)` while `Encoding` was drawn from about x 1010 past the screen's right edge.
The row end was taken from the box (1040.5), which is not past caret 1 (1075.5), so every page step
moved back and a `⤓ end` sweep ended `Moved(35, 36)` at page 2, reported as a move. The `handset`
profile reproduces it with a 44 px `<h2>` indented 420 px. Chrome then zooms the page out, and the
heading's box read `Rect(32, 1834 - 897, 2048)`, with caret 1 measured at 946 and the glyphs running
from ~903 past 1272. Now `intoTheBlockAt` moves along the row to the screen's side (`screenWidth -
EDGE_INSET`) when the box's end is short of caret 1 (`the block's box ends at 897, short of its caret 1
(975.5) — growing along its row to the screen's edge instead`). A first word wider than the space left
on screen is passed at its middle that way. Where even the screen's side is not past caret 1, or the
move along it does not enter the block, the step goes back and reports `stopped at the screen's edge`
(`blockBeyondScreenEdge`), and so does a sweep that ends on it. Measured 2026-10-14 on the `handset`
profile, Chrome 143 force-stopped before each run, long-press `charlie` in `Paragraph 1`:

| page, presses | before | after |
|---|---|---|
| the zoomed page, `⇟ page` ×3, `← char`, `→ char`, 3 runs | `35 -> 36`, then `36 -> 36` on every page (`not past its caret 1`) | `35 -> 36`, `36 -> 2` (into `Encoding 1`, 3 gestures, 1.2-1.4 s), `2 -> 36` (`Paragraph 2`'s end); `36 -> 35 -> 36` |
| the zoomed page, `⤓ end` | not measured | 62 page steps to `Encoding 30`'s end (`35 -> 11`) in 160 s; then `11 -> 10 -> 11` |
| control: the same page with a 26 px `<h2>`, not zoomed, `⇟ page` ×4, `← char`, `→ char` | `35 -> 36 -> 3 -> 36 -> 3` | the same; the box ended at 1021 short of caret 1 (1082.5), so the move went to the screen's side there too |
| control: the debug target's `TextView` from `bravo` | as before | `11 -> 12 -> 11`, `11 -> 19`, `⇟ page` `19 -> 30`, `30 -> 29` |

The `stopped at the screen's edge` report has not fired: on these pages the screen's side was always
past caret 1.

**A settle that never goes quiet on that seam is read for the block's caret it passed over.** On the
phone (1 run of 3) page 2's drag logged `an END announced 0..0` in `Encoding 1` nine times in 600 ms and
`settle: never went quiet`. The block's-first-caret move never ran, the lift took the `0..0`, the press
ended `HandleLost`, and the pad was blind. The paragraph's end and the heading's `0..0` are one caret in
two frames, so the settle most likely ended on the paragraph's frame. `SelectionObserver` now keeps its
last 32 announcements (`announcedSince`), and where a page drag's settle ends on the step's own node at
its last caret, a block's-first-caret announcement since the scroll is taken as the landing
(`flappedOntoBlocksFirstCaret`). The rig's settles went quiet in every run above, so that branch has not
fired.

**The phone confirms the move to the screen's side (2026-10-14, OnePlus 15, Chrome 154.0.8037.127).**
Chrome announced selections the old way (`seeded from a fresh selection`), so the extended-selection
trial was not active. The pages were the ones that failed before, `padding-left: 420px` `<h2>`s 720 CSS px
below one-line `<p>`s: a four-paragraph cut ending in a 1500 px `<div>`, and the thirty-paragraph page.
In this sitting Chrome did not zoom either page out. Each heading's box read `Rect(36, … - 1009, …)`,
with `Encoding` drawn from about x 1010 past the screen's right edge and the number wrapping onto a
second line. Chrome was force-stopped and the service rebound before each run. Long-press `charlie` in
`Paragraph 1` (`28..35`), then:

| page, presses, 3 runs of 3 each | result |
|---|---|
| the four-paragraph cut, `⤓ end`, `← char`, `→ char` | page 1 moved back onto the paragraph's end (`35 -> 36`). Every later step into a heading logged `the block's box ends at 1009, short of its caret 1 (1072.5) — growing along its row to the screen's edge instead`, then `along the row -> 0..8, then onto caret 1 -> 0..2`. The sweep ran 10 page steps to `Encoding 30`'s end, `Moved(35, 11, crossedNode=true)` in 21.9-22.0 s and 33 gestures, and the screenshot showed all of `Encoding 30` selected. Then `11 -> 10 -> 11`, 1-2 gestures each |
| the thirty-paragraph page, `⇟ page` ×4, `← char`, `→ char` | `35 -> 36 -> 2 -> 36 -> 2`, each step into a heading through the same screen's-side move, 4 gestures and 2.2 s; then `2 -> 1 -> 2`, 1 gesture each; the screenshot showed `En` of `Encoding 2` selected |

Before the fix, the four-paragraph sweep ended `Moved(35, 36)` at page 2, 3 runs of 3. No press ended
`HandleLost` or said `cannot see a selection`. No settle logged `never went quiet`, so
`flappedOntoBlocksFirstCaret` still has not fired anywhere, and `stopped at the screen's edge` did not
fire either.

**The flap is between the heading's `0..0` and its own line break, so a settle that never goes quiet
takes the block's first caret wherever it ended.** On the phone (2026-10-14, Chrome 154, the 720 px page
with `padding-left: 420px` headings) a `⤓ end` sweep ended `HandleLost` on page 24 in 1 run of 2. The
settle logged `never went quiet`, but neither the block's-first-caret move nor the paragraph-frame test
fired, and the log did not say what the settle ended on. Now the `never went quiet` line names it, and a
flapping page drag logs every distinct shape it passed over. The next handset run showed the shape: 18
announcements alternating `0..0` and `0..9` of `Encoding NN` (11 characters, wrapped after `Encoding `),
ending on `0..9`. So `flappedOntoBlocksFirstCaret` now takes the last block's-first-caret announcement
since the scroll whenever the settle never went quiet, not only when it ended on the step's own node.
Measured 2026-10-14 on the phone (OnePlus 15, Chrome 154.0.8037.127, the old announcement in effect),
Chrome force-stopped and the service rebound before each run, long-press `charlie` in `Paragraph 1`,
then `⤓ end`, `← char`, `→ char`:

| runs | result |
|---|---|
| 7 sweeps | every one 62 page steps to `Encoding 30`'s end, `Moved(35, 11, crossedNode=true)` in 131-134 s and 215 gestures; then `11 -> 10 -> 11` |
| the flap to `0..9` | in 2 of 7 (one page each): `the settle never went quiet and ended elsewhere … — taking that`, then `into the block instead`, `along the row -> 0..6, then onto caret 1 -> 0..1`, the step `Moved(37, 1)` |
| a flap that ended on `0..0` itself | 5 settles in 4 of 7, taken by the existing block's-first-caret move |

The rig still never flaps: on the 720 px page `⇟ page` ×4, `← char`, `→ char` logged no `never went
quiet`.

**Below the document's last text a page drag moves the END, but Chrome announces nothing, so the
pointer is moved back onto the last caret before it lets go.** The gap page ends with a 1500 px empty
`<div>`. The last page's drag from `Encoding 30`'s offset 3 down into it logged no selection event at
all (a temporary log of every event showed none) and reported `Moved(3, 3)`, which ended the sweep. The
screenshot showed all of `Encoding 30` selected, wrapped onto two lines, with the handle under `30`. The
`← char` after it grabbed on the first line, where the pad thought the handle was, and ended
`HandleLost` in 13 gestures. A hand drag that started on the drawn handle was announced `0..11` at its
first move. So when a held page drag goes down past the END's node and announces nothing,
`ontoTheNodesEnd` moves the pointer onto that node's last caret (`characterGeometry` at its length,
re-asked for up to 1 s), and Chrome announces the move. Measured 2026-10-14 on the rig, Chrome 143
force-stopped before each run:

| page, presses | before | after |
|---|---|---|
| the gap page, `⤓ end`, `← char`, `→ char` | `Moved(35, 3)` on `Encoding 30`, 60 pages, then `HandleLost`, 2 runs | 62 pages to `0..11` (`moving onto its last caret at (634.0, 402.0)`), then `11 -> 10 -> 11`, 1 gesture each |
| the same page cut to four paragraphs, `⤓ end`, `← char`, `→ char`, `⇤ word`, 3 runs | not measured | `35 -> 11` in 21-24 s, then `11 -> 10 -> 11`; `⇤ word` "no known word boundary yet" |
| control: 120 one-line rows, `⇟ page` ×2, `← char`, `→ char`, `⤓ end` | as before | one band each, `23 -> 22 -> 23`, `end` to row 120's end with no move onto a caret |
| control: the debug target's `TextView` from `bravo` | as before | `11 -> 12 -> 11`, `11 -> 19`, `⇟ page` `19 -> 30`, `30 -> 29` |

The START's mirror, a drag up into empty space above the document's first text, was not measured.

**The phone confirms it where the last heading is one line (2026-10-14, OnePlus 15, Chrome 154.0.8037.127).**
Chrome announced selections the old way (`seeded from a fresh selection`), so the extended-selection
trial was not active. The rig's own page does not get there on the phone. With `padding-left: 420px`,
`Encoding 1` starts at x ~1010 and runs past the screen's right edge, and the page is not zoomed out. So
page 2's step into it logged `the block's row end (1040.5) is not past its caret 1 (1075.5) — moving back`,
landed back on `Paragraph 1`'s end, and the sweep ended `Moved(35, 36)` after 2 pages, 3 runs of 3. That
is the row-off-the-screen shape tracked with the zoomed-out page steps. So the page was reshaped: four
`<p>Para N has charlie.</p>`, each followed by an `<h2>` 530 CSS px below it with `padding-left: 150px`,
and the 1500 px `<div>`. There `Encoding 30` fits on one line (`Rect(56, 169 - 1218, 277)`). Chrome was
force-stopped and the service rebound before each run. Long-press `charlie` (`11..18`), then:

| press, 3 runs of 3 | result |
|---|---|
| `⤓ end` | 10 page steps, four of them into a heading (`along the row -> 0..10, then onto caret 1 -> 0..1`). The ninth logged `the drag announced nothing past the END's node (in TextView srcLen=11 …) — moving onto its last caret at (1151.5, 326.0)` and landed on `0..11`. The tenth found the edge, and the sweep ended `Moved(18, 11, crossedNode=true)` in 20-21 s and 32 gestures; the screenshot showed all of `Encoding 30` selected |
| `← char`, `→ char` | `11 -> 10 -> 11`, 1 gesture each, 0.56-0.73 s |

No press ended `HandleLost`.

**Where the last heading wraps, the phone's move onto its last caret is not announced, so the pointer
moves onto the caret before it and back.** On the phone (2026-10-14, Chrome 154, the 530 px page with
`padding-left: 190px`) `Encoding 30` wraps after `Encoding`, and `⤓ end` ended `Moved(18, 9)` in 3 runs
of 3. The last page's drag announced nothing, and the move went to `(871.5, 2026.0)`, while the node's
box read `Rect(56, 172 - 1218, 389)`. The aim was right, though. The box was the snapshot's from before
the drag, and the per-character rectangle is live. In the screenshot after the press, the heading had
moved down to about y 1750..1970, with `30` selected and the END handle drawn under it at about y 1995.
So during the drag Chrome scrolled the page and put the END on 11, and it announced neither the drag nor
the move onto the caret. The pad kept 9, the line break. The rig's Chrome 143 and Chromium 157 do not
scroll there, and on a wrapping copy of the page (`padding-left: 190px` at 30 px) the move was announced
`8 -> 11`. Now, when the move is not announced as the node's last caret, `ontoTheNodesEnd` moves the held
pointer onto caret `length - 1` and then back onto `length`. Each move changes the offset, so Chrome
announces both, whatever it had before. `adb shell run-as dev.mnaoumov.selectionpad touch files/force-silent-node-end`,
then `rig.ps1 rebind`, keeps the first move inside the empty space on a debuggable build, so it is not
announced, as on the phone. It logs `debug: moving within the empty space`. `rm` it and rebind to undo.
Measured 2026-10-14 on the rig, Chrome 143 force-stopped before each run, a served page of three
paragraphs and headings ending in a wrapping `Encoding 30` over a 1500 px `<div>`, long-press `charlie`,
then `⤓ end`, `← char`, `→ char`:

| run | result |
|---|---|
| marker on, 9 runs | the last page's drag announced nothing in 4 (in the other 5 it was announced `11` itself). In each of the 4: `the move onto the last caret announced nothing — moving onto caret 10 … then back onto 11`, `onto caret 10 -> 0..10`, then `Moved(35, 11)` in 16 gestures and 15.5-15.9 s; `11 -> 10 -> 11`, 1 gesture each |
| marker off, 2 runs | `Moved(35, 11)` in 13 gestures; `11 -> 10 -> 11` |
| control: the debug target's `TextView` from `bravo` | `11 -> 12 -> 11`, `⇟ page` `12 -> 30` |

In one marker run whose drag was announced, the `← char` after the sweep ended `HandleLost`, with the
heading's first line under the omnibox (`9..10`). That is not this path. It is Chrome re-anchoring the
selection (the next entry).

**On the phone the fallback fires, and the move onto caret 10 is not announced either, so the sweep
still ends on 9 (2026-10-14, OnePlus 15, Chrome 154.0.8037.127).** Chrome announced selections the old
way (`seeded from a fresh selection`), so the extended-selection trial was not active. The page was the
original failure's, the 530 px page with `padding-left: 190px` headings, and Chrome was force-stopped and
the service rebound before each run. Long-press `charlie` in `Para 1` (`11..18`), then:

| press, 3 runs of 3 | result |
|---|---|
| `⤓ end` | 62 page steps, 30 of them into a heading. The last page's grab at (752.5, 438) announced nothing, then `moving onto its last caret at (871.5, 2020..2030)`, then `the move onto the last caret announced nothing — moving onto caret 10 at (804.5, 1994..2010), then back onto 11`, and `onto caret 10 -> nothing`. The sweep ended `Moved(18, 9)` in 130-132 s and 217 gestures. The screenshot showed all of `Encoding 30` selected, with the END handle under `30` at about (875, 1975) |
| `← char` | `edge=END at 0..9`, grabbed at (752.5, 1982), where caret 9 would be, 120 px left of the drawn handle; `HandleLost` in 5.9 s and 10 gestures, the selection intact |
| `→ char` | `Moved(9, 9)` in 2.0 s and 7 gestures |

So after that drag Chrome follows none of the held pointer's moves, not only the move onto the node's
end. The pad keeps 9, and every press after the sweep misses. Where the last heading fits on one line,
the move onto its last caret is announced (the entry before this one).

**That reading was one page late. The page BEFORE the last one had already put the END on 11, but
was announced on 9, so the moves onto the node's end now follow that drag too.** The pad itself caused
the scroll in the run above. The last page grabbed at caret 9's spot, 120 px left of the drawn handle,
and missed it. Its drag down then scrolled the page, which moved the heading from y 172 to about 1730.
With nothing held, none of the moves after it could be announced. The phone shows the earlier miss on a
cut of the page: `Para 1`, `Encoding 1`, `Para 2`, `Encoding 30` and the 1500 px `<div>`. The page step
into `Encoding 30` reported `moved 1 → 9`, and the screenshot taken straight after it showed all 11
characters selected, with the handle under `30`. On the way down Chrome announced the line break, and
once the pointer was below the text it announced nothing. Now `holdOntoText` also hands a drag to
`ontoTheNodesEnd` when its last announcement is short of that node's end and the drag ended more than
two handle drops below the node's box. The move onto the last caret is then silent, because Chrome
already has the END there, so the move onto caret 10 and back gets it announced. Measured 2026-10-14 on
the phone (OnePlus 15, Chrome 154.0.8037.127, the old announcement in effect), Chrome force-stopped and
the service rebound before each run. Long-press `charlie` in `Para 1` (`11..18`), then:

| page, presses | before | after |
|---|---|---|
| the cut page, `⤓ end`, `← char`, `→ char` | `Moved(18, 9)` in 13 s, 1 run | `the drag was last announced on 9 of 11, and it ended below that node`, then the move onto 11 and back, `Moved(18, 11)` in 12.6-12.8 s and 19 gestures; `11 -> 10 -> 11`, 1 gesture each, 4 runs of 4. In a 5th run Chrome announced 11 during the drag itself |
| the 530 px page, the same presses, 3 runs | `Moved(18, 9)` (above) | the same branch on the last heading, `Moved(18, 11)` in 130.6-131.3 s and 215 gestures; `11 -> 10 -> 11`, 1 gesture each; the screenshot showed `Encoding 30` selected and `moved 10 → 11` |
| rig (Chrome 143): the 720 px page cut to four headings, the same presses, 4 runs | `Moved(35, 11)` | unchanged in 3, through the silent-drag branch. The 4th stopped on `Encoding 30`'s 3, because its swipe from (180, 1138) found no toolbar and scrolled 0 px. That is the swipe, not this change |
| rig: one-line rows, `⇟ page` ×2, `← char`, `→ char` | one band each | the same, `17 -> 16 -> 17` |

**Chrome can re-anchor a selection when a handle drag starts, so a grab that changes both edges in one
node is reported as `AnchorMoved`, not read as a step.** On the page above, after `⤓ end`, the anchor is
two blocks up and the END is on `Encoding 30`'s 11. `← char`'s held grab from (500, 373) to (464, 373)
was announced `9..10` in the heading's frame, where an anchor outside the node gives `0..10`. That was not
a misreading. The screenshot showed only `3` selected, with the START handle drawn under it, and the
`→ char` after it went `9..11`. Chromium's `TouchSelectionController::OnDragBegin` calls
`SelectBetweenCoordinates(base, extent)`, with the FIXED handle's last reported point as the base. It
checks neither that the point is current nor that the handle is visible. So an anchor far off screen can
be re-selected wherever that point lands, and here it landed on `30`'s line. The pad cannot see that point
and cannot undo the move. So reading `9..10` as the END on 10 would report a step on a selection the user
no longer has. `SelectionDriver.lostOrReanchored` tells a re-anchor from a miss. A miss collapses the
selection. A re-anchor leaves it non-empty in the same node with both edges changed
(`HandleLocator.reanchored`). The press ends `AnchorMoved` ("the app moved the other end too — check the
selection"), and the pad takes the anchor as it now stands, in this node. It covers the held char grab, the
wrap's row change and the walk-back, which used to end `HandleLost` there.

`adb shell run-as dev.mnaoumov.selectionpad touch files/force-reanchor`, then `rig.ps1 rebind`, makes a held char
grab's landing read as re-anchored one character behind the moving edge, on a debuggable build (it logs
`debug: announcing <a>..<b> as re-anchored on <n>`). `rm` it and rebind to undo. Measured 2026-10-14 on the
rig, Chrome 143 force-stopped before each run, long-press `charlie` in paragraph 1, then `⤓ end` and
`← char`:

| run | result |
|---|---|
| the build before the change, 21 runs over two sittings | `11 -> 10` in 20, `9..10` and `HandleLost` in 1 (the screenshot as above) |
| the new build, marker on, 3 runs | in the first, Chrome re-anchored by itself: `9..10`, `the app moved the anchor too: 0..11 -> 9..10`, `AnchorMoved` in 417 ms; the screenshot showed `3` selected and that status line. In the other two the marker made it, `AnchorMoved` in 374-453 ms |
| the new build, no marker, 3 runs, then `→ char` | `11 -> 10 -> 11`, 1 gesture each |
| control: the debug target's `TextView` from `bravo` | `11 -> 12 -> 11`, `11 -> 19` |

Both re-anchoring runs ended the sweep with a last page that scrolled 0-2 px. So did runs that did not
re-anchor, so that shape does not decide it. What does is not known.

**The phone runs the `AnchorMoved` path with the marker (2026-10-14, OnePlus 15, Chrome 154.0.8037.127).**
Chrome announced selections the old way (`seeded from a fresh selection`), so the extended-selection
trial was not active. The page was a served page of one-line `<p>Row 0NN has alpha bravo here</p>` rows
(20 px, `margin: 0 40px`, `padding-top: 300px`). Long-press `here` on row 002 (`24..28`), then a hand
drag (`input swipe`) of the END into row 003, which announced `0..13` there, a node away from the
anchor. Then `← char`:

| run | result |
|---|---|
| marker on, 3 runs of 3 | `debug: announcing 0..12 as re-anchored on 11`, `the app moved the anchor too: 0..13 -> 11..12 in the same node`, `AnchorMoved` in 323-331 ms and 1 gesture; the status line read `the app moved the other end too — check the selection`, and the pad stayed up |
| control, marker removed and the service rebound, `← char` then `→ char` | `13 -> 12` in 1 gesture and 0.58 s; `12 -> 13` in 3 gestures and 1.16 s, because 12 is the start of `alpha` and Chrome holds a grow there (the held snap-through, then a walk back) |

Chrome itself did not re-anchor in any of these runs, so the phone has shown the path only through the marker.

**A page step can leave the END on a block at the screen's bottom, below the gesture-bar floor, so
the step scrolls the page until the handle is back in reach.** A drag that ends in the margin above a
block puts the END on that block's first caret, wherever the block is. On the handset (2026-10-14,
Chrome 154, one-line `<p>`s, each followed by an indented `<h2>` 720 px below it) the second `⇟ page`
went into `Encoding 1` exactly as designed, `Moved(19, 1)`. But the heading's row was
`Rect(56, 2668 - 1218, 2772)`, so its handle was at y 2821, below the 2772 px screen, and every press
after it ended `InGestureBar`. With the heading indented 150 px instead, the first page landed straight
on `0..10` of the heading, with its handle off the screen in the same way. The rig reproduces it with a
served page of one-line `<p>`s, each followed by an `<h2>` with `margin-top: 570px` and
`padding-left: 200px`. Long-press `charlie` at (300, 595), then `⇟ page` ×2. In 2 runs of 3 the old
build left the END on the heading's row at `1421..1472` with the handle at y 1500. Every press after
that ended `InGestureBar`, and `⤓ end` stopped after 3 pages.

So `bringIntoReach` runs after every page step that moved and is not at the document's edge. It
re-locates the moving handle. Where the handle is at or past the screen's bottom, too deep in the
bottom gesture zone for `clearOfGestureBar`, or above the band's top, it swipes the page by the
distance back to the band's travel end, starting at `swipeStart`. The scroll does not move the
selection, so the step's outcome stands. It repeats at most 3 times (`REACH_SCROLLS`), because a box
that runs off the screen is reported clipped to it.

Three more defects had to be fixed before that held:

- **A `← char` from caret 1 of a block whose previous text has scrolled off the top landed on the
  block's `0..0`.** The press ended `HandleLost`, and the pad was blind after it. `blockStep` declines
  there, because no neighbour is on screen. `nothingToShrinkInto` now refuses the press with
  `BeyondOffScreen` when the page can scroll that way. The status line follows the press's direction now
  ("the text before it is above — scroll up a little"), where it used to follow the active edge.
- **A move back onto a row that the band's top has cut off lands nowhere.** `Para 2`'s box was
  `Rect(32, 271 - 688, 281)`. A move aimed at its handle ended `HandleLost`, and so did one aimed half a
  line higher. `cutOffAtTheTop` is true when a box starts at the band's top and is under half as tall as
  the taller of the step's node and the landing. In that case the step goes into the block instead.
  Where the block cannot be entered either, `backToGrab` moves the pointer back to where it grabbed.
- **The landing's box can read empty as the drag lands**, as `Rect(432, 1472 - 652, 1472)`, while the
  screenshot shows the heading drawn under the pad. `intoTheBlock` re-reads an empty box every 100 ms
  for up to 1 s. In both sweeps where it came up, the first re-read was answered (`Rect(432, 1421 - 678, 1472) after 0ms`).

`intoTheBlockAt` also refuses a row end that is not past caret 1, and a row that is clamped by more
than its own line. That covers the handset's zoomed-out page, where `growing along the block's row to
(1040.5, 2822.0), then back onto its caret 1 at 1072.5` moved LEFT, landed `0..0` and left the pad blind.
The rig cannot zoom a page that way, so that guard is unmeasured.

Measured 2026-10-14 on the rig, Chrome 143 force-stopped before each run:

| page, presses | old build | new build |
|---|---|---|
| the 570 px page, `⇟ page` ×2, `← char`, `→ char`, `⇟ page`, `← char`, `→ char`, 8 runs over the last two builds | the handle at y 1500, then `InGestureBar` (2 runs of 3) | in 4 runs the step went into the heading and `reach: ... scrolling 432.0`, then `BeyondOffScreen` in 10-31 ms with 0 gestures, `1 -> 2`, and the next page went into the next heading. In 4 runs it landed reachable: `19 -> 1 -> 19 -> 1 -> 19 -> 18 -> 19` |
| the same page, `⤓ end` | stopped after 3 pages, on `InGestureBar` | 32 pages to `Encoding 30`'s end (11) in 139 s. A second run stopped on page 24, because a full-screen window from another app (`Rect(0, 0 - 720, 1520)`) left nowhere to start the reach scroll, and the press then refused with `InGestureBar`, the selection intact |
| control: the 720 px page with headings indented 420 px, `⇟ page` ×3, `← char`, `→ char`, 3 runs | `35 -> 36 -> 3 -> 36` | the same, then `36 -> 35 -> 36` |
| control: one-line rows, `⇟ page` ×2, `← char`, `→ char` | one band each | the same, `17 -> 16 -> 17` |
| control: the debug target's `TextView` from `bravo` | as before | `⇥ word` `12 -> 19`, `⇟ page` `19 -> 30`, then `30 -> 29 -> 30` |

`backToGrab` fired twice in the sweeps of a build without the box re-read, and both times Chrome
announced nothing, so the pad was blind. With the re-read it did not fire again, so it is unproven.

**The phone confirms the reach scroll (2026-10-14, OnePlus 15, Chrome 154.0.8037.127).** Chrome announced
selections the old way (`seeded from a fresh selection`), so the extended-selection trial was not active.
The pages were one-line `<p>`s, each followed by an `<h2>` 720 CSS px below it, indented 190 px
(`gap190`), 150 px (`gap150`) or 420 px with a 1440 px margin (`gap`, the case where the heading's box
ends short of its text). Chrome was force-stopped and the service rebound before each run. On the phone
the first page's scroll hides the omnibox, and every step into a heading left its handle at y 2821 or
2822, below the 2772 px screen:

| page, presses | result |
|---|---|
| `gap190`, long-press `charlie`, `⇟ page` ×2, `← char`, `→ char`, `⇟ page`, 3 runs of 3 | each page went into the next heading (`along the row -> 0..10, then onto caret 1 -> 0..1`), then `reach: the step left the handle at (804.5, 2821.0), out of reach (below y 2660) — scrolling 788.0`, the node now at `Rect(56, 1912 - 1218, 2020)`, 3.3-3.4 s and 5 gestures; `← char` `BeyondOffScreen` in 13-17 ms, 0 gestures; `→ char` `1 -> 2`, 1 gesture |
| `gap150`, long-press `has`, `⇟ page`, `← char`, `→ char`, 3 runs of 3 | the same: into `Encoding 1`, scrolled 788 px back into reach; `BeyondOffScreen`, then `1 -> 2` |
| `gap`, long-press `charlie`, `⇟ page`, 3 runs, one with `← char`, `→ char` after it | `the block's box ends at 1009, short of its caret 1 (1072.5) — growing along its row to the screen's edge instead`, onto `0..2` or `0..3`, then the reach scroll (789 px); `3 -> 2 -> 3`, 1 gesture each |
| `gap190`, `⤓ end` from `charlie`, then `← char`, `→ char`, 2 runs of 2 | 32 page steps in 105 s, 30 of them scrolled back into reach, to `Encoding 30`; no `InGestureBar` |
| control: Wikipedia's `Text_editor`, `interactive`, `⇟ page` ×2, `← char`, `→ char`, 2 runs of 2 | one band each (`scrolled 899-903 of 934`, `1760-1764 of 1792`), no reach scroll; `16 -> 15 -> 16`, 1 gesture each |

No press ended `InGestureBar`, `HandleLost` before the sweep's end, or said `cannot see a selection`. On
`gap` the screen's-edge move enters the heading, so the `not past its caret 1 — moving back` guard
was not reached on the phone and remains unmeasured. The `⤓ end` sweep ended `Moved(18, 9)` on
`Encoding 30`, which wraps there. Chrome selected all 11 characters, but the move onto the last caret and
the one onto caret 10 were both unannounced, so the pad kept 9. The `← char` after it ended `HandleLost`
and `→ char` "didn't move", 2 runs of 2. That is the wrapped-last-heading defect, tracked on its own.

**A page step mid-document can cross the anchor too, and there the landing's node says nothing by
itself**, because it can be on either side of the anchor, and Chrome announces it as `0..focus` either
way. That `end` run's FIRST page step already carried the START past the anchor, and the edge kept its
name until the corner. A single `⇟ page` did worse. Measured 2026-10-05 on the rig (Chrome 143, a served
page of 120 one-line rows), `⇄ swap` on `alpha` (`8..13` of row 004), then `⇟ page`: the START landed on
row 015 and was still called the START. The next `→ char` grabbed on the START's side of the caret,
touched nothing, and escalated into a word snap: `8 -> 13` in 3 gestures. The `⇥ word` after it said "no
known word boundary yet", and `⇤ word` aimed its grab on the wrong side too.

So every page step toward the anchor checks, and mid-document `crossedTheAnchor` re-reads the anchor's
node (`refresh()`) and compares the two nodes' screen bounds. The landing is past the anchor when its node
lies wholly beyond the anchor's in the direction of travel: by row, or by column on a shared row. Where
the anchor's node cannot be re-read, the edge keeps its name. That happens when the anchor has scrolled
off screen: Chrome's `refresh()` then fails. On these pages that is never a crossing, because a page drag
only reaches an anchor that is within the band. Measured after the change, Chrome force-stopped before
each run:

| page, press | result |
|---|---|
| `⇄ swap`, `⇟ page` from `alpha` on row 004 | `landed in Rect(32, 1033 - 580, 1071), the anchor's node is at Rect(32, 333 - 580, 371) — past the anchor`, now the END: `→ char` `8 -> 9`, `← char` `9 -> 8` (1 gesture), `⇥ word` `8 -> 13` |
| scrolled 600 px, `⇞ page` on the END from `alpha`, 3 runs | past, now the START: `← char` `13 -> 12`, `→ char` `12 -> 13` (1 gesture), `⇤ word` `13 -> 8` |
| `⇟ page` ×2 on the END, then `⇞ page` with the anchor off screen, 2 runs | `the anchor's node cannot be re-read — the edge keeps its name`, then `← char` `13 -> 12`, `→ char` `12 -> 13` as the END |
| the next `⇞ page` from there, 2 runs | past (row 001 against row 004's 463), now the START; `⇞ page` to the document's start, `→ char` `0 -> 1`, `← char` `1 -> 0` |
| `⇄ swap`, `⤓ end`, 2 runs | flipped to the END on the FIRST page, then 6 more grabbed on the END's side (x 172, not 136); `← char` ×2, `→ char` `38 -> 37 -> 36 -> 37` |

The `→ char` from a word's start costs 3 gestures, as it does anywhere on Chrome (the held snap-through
above). In the scrolled run, a `⇥ word` with the START at y 299 ended `HandleCovered` with nothing touched,
three runs of three: Chrome's toolbar sat over that handle near the band's top. That is the toolbar refusal
(*A grab under the floating toolbar*) firing on the rig for the first time.

**The phone confirms all three cases (2026-10-12, OnePlus 15, Chrome 154 with the extended-selection
flag Disabled, `en.wikipedia.org/wiki/Text_editor`).**

| case | result |
|---|---|
| `⇄ swap` on `interactive` (`4..15`), `⇟ page`, 3 runs | `landed in Rect(56, 1754 - 1151, 2010), the anchor's node is at Rect(378, 375 - 721, 445) — past the anchor`, now the END, `Moved(4, 87)` in 1.7 s and 2 gestures; `→ char` `87 -> 88`, `← char` `88 -> 87`, 1 gesture each |
| `⇞ page` on the END from `features` (`27..39`), the page scrolled, 2 runs | the scroll was under the slop, so no swipe; `past the anchor`, now the START, onto offset 0 of the caption above (`Editors like `), `Moved(39, 0)` in 0.55 s and 1 gesture; `→ char` `0 -> 1` and `3 -> 2` were exact, one `→ char` went `1 -> 3` |
| `⇟ page` ×2 on the END from `software`, then `⇞ page` | `the anchor's node cannot be re-read — the edge keeps its name`, `Moved(89, 18)`; `→ char` `18 -> 19`, `← char` `19 -> 18` as the END |

The pass also found three defects, none of them in the crossing:

- **An END in a one-character node refuses.** A long-press on `environment` took the trailing `.` into the
  selection, and that `.` is a node of its own. The END then sat in a node whose honest per-character rectangle
  is the node's whole box. The toolbar bound assumes the START is in that node too, so every press ended
  `ColumnUnknown`.
- **A START `← char` onto the caption's caret 0 was announced `0..0`.** That ended `HandleLost`, and the pad
  stayed blind afterwards, 2 runs of 2.
- **A `⇞ page` with the omnibox already hidden scrolled 56 px of a planned 230.** It read that as the
  document's edge and made the corner drag to (24, 24). Above the web contents, Chrome does auto-scroll a held
  handle, so the START ran to the article's title.

**Mid-document the crossing is read while the pointer is still down, so a START carried onto a row's
first caret becomes an END that is moved back onto the row before it.** The crossing used to be read only
after the lift. A START carried down past the anchor onto a row's first caret was then still the START when
the held drag looked at its landing, so the block's-first-caret move (*A page drag that ends in the margin
above a block*, above) never ran. The lift left the END on that row's `0..0`, the press ended `HandleLost`,
and every press after it said the pad saw no selection while Chrome drew both handles. Seen 2026-12-03 on
API 26 (Chromium 138) and API 37 (Chrome 145), 1 run each. Now `dragAcross` reads the crossing as soon as
the drag settles (`crossWhileHeld`), flips the edge, re-reads the landing in the END's frame, and the
held move runs. At the document's edge the crossing is still read after the lift, as before. The "this step
started on that caret" test that sends a page INTO the block is skipped after such a crossing, because the
snapshot the step started from now reads as an END on its row's last caret, and on a page of one-line rows
every row has the same length and columns. Measured 2026-12-06 on the rig, Chrome 145 force-stopped before
each run, a served page of 60 one-line rows (`Row 0NN has alpha bravo here`, 16 px margin, 20 px text),
scrolled about 700 px, long-press `bravo` on row 018 (`18..23`):

| presses | before | after |
|---|---|---|
| `⇞ page` ×2, `⇟ page` ×2, `← char`, `→ char`, 3 runs | the second `⇟ page` `HandleLost`, then blind | `now moving the END`, then `moving back onto the last caret of the text before it`, `Moved(0, 28)` in 3 gestures and 2.1-2.6 s; `28 -> 27 -> 28`, 1 gesture each; the screenshot showed `bravo` on row 018 through row 022's end, both handles drawn |
| without the started-there guard | not run | the same crossing went INTO the row below, `28 -> 3`, 4 gestures |
| control: `⇄ swap`, `⇟ page` (a crossing onto a mid-row caret), `→ char`, `← char`, 3 runs | as before | `18 -> 18` a band down, now the END; `18 -> 19 -> 18` twice, and once `18 -> 23 -> 22` (the word-start snap-through above) |
| control: `⇟ page` ×2 on the END, `← char`, `→ char`, `⤓ end`, `← char` | as before | `23 -> 23` each page; `23 -> 22 -> 23`; row 060's end, then `28 -> 27` |
| control: the debug target's `TextView` from `bravo` | as before | `11 -> 12 -> 11`, `11 -> 19`, `⇟ page` `19 -> 30`, `30 -> 29` |

**A handle at the screen's side margin sits inside the system's edge-gesture zone, and only stock
Android lets the grab through.** A START on a line's first character is drawn beyond the caret: on
the phone, with Wikipedia's 16 dp margin, at x 0..56. Gesture navigation claims a 105 px (30 dp)
zone on each side, on the phone and on the `handset` profile alike (`dumpsys window`, `type=systemGestures`).
On stock Android that does not matter, because Chrome excludes its handles from the back gesture:
with the START at the margin, `mSystemGestureExclusion` read `(0,1788,94,1865)`, the handle itself.
Measured 2026-10-05 on the `handset` profile against a served page with a 16 px body margin: from `Source`
(`0..6`, after `⇄ swap`), every grab at x 24.5 or 55.5 landed. `char →` went `0 -> 1`, `char ←` `1 -> 0`,
1 gesture each, and `⤒ start` crossed into the paragraph above, 3 runs of 3. OxygenOS does not
honour the exclusion, it seems: the same grab on the phone announced nothing. It runs an edge gesture
of its own. `dumpsys input` lists an `edge-swipe` spy monitor and `gesture_displayid_0` regions
`[0,141]-[84,2772]` on the left, and `[1188,141]-[1272,278]` plus `[1188,548]-[1272,2772]` on the right.
`gesture_mistouch_prevention_side_enable=1` is set too. A handle drawn at x 0..56 has no pixel
outside 84, and Chrome's touch target ends at the drawn circle, so no aim inside the handle can avoid
the strip. No aim can, but the stroke's first move can: one that rises past the slop gets through
(*So every stroke that touches down in a side zone rises straight up first*, below). The pad also does
three things:

- **Every handle touch-down in a side zone is logged** (`the touch-down at (24.5, 2061.0) is in a
  side gesture zone (left 105 px, right 105 px)`). The zone is read from the service's
  `WindowMetrics` (`WindowInsets.Type.systemGestures()`), so it is empty on three-button navigation.
  The OxygenOS strip is narrower than the AOSP zone, so the check flags a little more than OxygenOS takes.
- **The grab is still made**, because stock Android takes it. Refusing every margin grab would break
  the case measured working above.
- **Only one unanswered touch-down per press.** A swallowed grab announces nothing, so the press used
  to escalate twelve drags from the same pixel, reaching inward up to 630 px. From the left edge that
  is the back gesture's own shape. Now, once a zone touch-down has been followed by no announcement,
  every later touch-down in a zone is dropped (`went unanswered — not touching`). The press then ends
  with the edge message (`the screen edge took the touch — drag this handle inward by hand once`) on the status line, instead of `lost the handle`
  or `didn't move`. A dropped drag now reports itself not completed, and every grab asks first (below),
  so the press stops at the first unanswered touch-down instead of waiting out its tries.

**`adb shell run-as dev.mnaoumov.selectionpad touch files/force-swallow-edge-zone`, then `rig.ps1 rebind`,
drops every handle touch-down in a side zone** on a debuggable build, which is how the rig reproduces
the phone. `rm` it and rebind to undo. With it, on the same page, `char →` from the margin logged
`debug: swallowed it`, then (before the stop-at-once change below) 13 dropped touch-downs, ended `HandleLost` in 3.1 s, and showed the
edge message with the selection intact. A mid-line START (`code`, `7..11`) logged no zone and stepped
`7 -> 8 -> 7`.

**The phone confirms it, at both margins (2026-10-10, OnePlus 15, Chrome 154 with the extended-selection
flag Disabled, `en.wikipedia.org/wiki/Text_editor`).** `mSystemGestureExclusion` read `SkRegion()` with the
START at the margin, so Chrome's exclusion is not there at all, or not where `dumpsys` shows it.

- **`→ char` on a START at the left margin** (`allows`, `6..12`, after `⇄ swap`). The press logged `the
  touch-down at (24.5, 1485.0) is in a side gesture zone`, the held grab announced nothing, and the next
  twelve tries logged `went unanswered — not touching`. It ended `HandleLost` in 3.5 s with the edge
  message, the selection intact and Chrome still in front, 3 runs of 3. The first grab never landed.
- **`⤒ start` on a START at the left margin** (`simple`, `25..31`, page scrolled). The scroll ran first
  (294 px), then the corner drag's one touch-down at (24.5, 1999.0) was flagged and announced nothing.
  The press ended `Moved(25, 25)` in 2.2 s with the edge message and the selection intact. The scroll
  still happens before the handle is found unreachable. From the page's top, `⤒ start` used to set off
  pull-to-refresh instead, which reloaded the page; it no longer swipes there (*Page, start and end*).
- **`→ char` on an END at the right margin** (`is`, `99..101`, its caret at x 1190). The handle is drawn
  at about x 1195..1268, all of it inside OxygenOS's right strip. The grab at (1221.5, 1810.0) was flagged
  and announced nothing, and the press ended with the edge message, selection intact, 3 runs of 3. It took
  2.0 s and 7 gestures. Those were one touch-down, then six held snap-through pushes on a pointer Chrome
  never saw. An END whose aim stayed just short of the zone (x 1161.5, `since`) stepped `80 -> 81` across
  the wrap in 1 gesture.

**So a press that a zone has swallowed stops at once, and once the ROM is known to swallow, a press
whose handle is in a zone touches nothing at all.** Every grab, and every page step's swipe, passes
through `SelectionDriver.uncovered` first, which asks `edgeZoneSwallows`. That is true for an aim in a
side zone when this press's zone touch-down went unanswered, or when the service has learned that this
ROM swallows them (`edgeZoneSwallowsHere`). The press then ends `InEdgeZone` with the edge message and
nothing touched. A held pointer whose zone grab went unanswered refuses `moveHeld` and lifts, so no
snap-through push follows. The verdict is learned from the first zone touch-down of a service
connection: `true` when it went unanswered and the press got nowhere, `false` when it was answered. It
is not kept across a rebind, because "unanswered" can also be a grab that simply missed, and a wrong
`true` would refuse every margin grab after it. For the same reason a press whose aim was a one-line box's
average (`HandleLocator.aimedByAverage`) never teaches `true`: on 2026-10-13 a cold Chromium `<p>`'s END
placed by its block box at x 706, 186 px right of the handle, went unanswered on stock Android, and every
margin grab after it was refused. Under the refusal marker that miss now logs `not learning from this
press`, and the next press grabs again. A miss whose aim was measured still teaches it, and the swallow
marker's left-margin `→ char` still ended `InEdgeZone` and then refused the next one with 0 gestures. So the first margin press of a connection on a
swallowing ROM still pays one touch, and a first page step still pays its scroll. Every later one pays
neither. Measured 2026-10-12 on the rig with the marker below (Chrome 143, a served page of one-line
rows with a 16 px body margin, 60 px zones), a rebind before each run, 3 runs of 3 each:

| press | before | after |
|---|---|---|
| `→ char`, START at the left margin (`code` → `⇄ swap` → `⇤ word` to `0..11`) | `HandleLost` in 3.1 s, 13 "gestures" | `InEdgeZone` in 23-39 ms (the one dropped grab); the next press 8-19 ms, 0 gestures |
| `← char` then `→ char`, END at the right margin (`is`, `24..26`) | not measured | `InEdgeZone` in 28-33 ms, then 10-13 ms with 0 gestures |
| `⇞ page` ×2 then `⤒ start`, START at the left margin, page scrolled | not measured | the first scrolled 346-358 px and ended `Moved(0, 0)` with the edge message in ~2.0 s; the second `⇞ page` and the `⤒ start` ended `InEdgeZone` in 11-17 ms, 0 gestures, no scroll |
| controls, no marker: the same presses | as before | `0 -> 1 -> 0 -> 1` at the left margin and `26 -> 25 -> 26` at the right, 1 gesture each; `⇞ page` crossed into the row above, then `0 -> 1 -> 0`; `a touch-down there was answered` |

The marker drops the grab without dispatching it, so the rig cannot show the phone's own shape: a grab
that IS dispatched and that Chrome never sees. There the held pointer's next push is refused
(`the grab in a side gesture zone went unanswered — lifting rather than pushing on`).

**The phone confirms the stop, the refusal and the controls (2026-10-14, OnePlus 15, Chrome 154,
`en.wikipedia.org/wiki/Text_editor`, the service re-enabled before each case so the verdict was fresh).**
Chrome announced selections the old way (`seeded from a fresh selection`), so the extended-selection trial
was not active.

| press | result |
|---|---|
| `→ char`, START at the left margin (`allows`, `6..12`, after `⇄ swap`) | grab at (24.5, 1485) flagged, announced nothing, then `refusing to touch`: `InEdgeZone` in 523 ms, 1 gesture (was 3.5 s and 13 "gestures"); the next `→ char` `InEdgeZone` in 17 ms, 0 gestures |
| the page scrolled 291 px by hand, then `⤒ start` and `⇞ page` on that START | `InEdgeZone` in 14 ms and 8 ms, 0 gestures, the page did not move, the selection intact |
| `← char`, END at the right margin (`for`, `49..52`, caret 1218) | grab at (1249.5, 2111), an inward horizontal move, announced nothing: `InEdgeZone` in 510 ms, 1 gesture; the next one 17 ms, 0 gestures |
| controls, after the ROM was learned to swallow: `features` (`18..26`) mid-line, END `→ char`, `← char`, then START `→ char`, `← char` | `26 -> 27 -> 26`, `18 -> 19 -> 18`, 1 gesture each, 0.56-0.74 s |

**OxygenOS's strip does not swallow every touch-down in it: one whose first move is vertical gets
through.** With a fresh verdict, `→ char` from the same `for` crosses the wrap, and its grab at the same
(1249.5, 2111) went straight down first. The press logged `a touch-down there was answered` and
`Moved(52, 53)` in 1.1 s and 2 gestures, and the service learned `false`. The `← char` above, from the
same pixel but moving inward along the row, was swallowed. So the strip judges the stroke, not only the
touch-down, and a verdict learned from a vertical grab says nothing about a horizontal one.

**So every stroke that touches down in a side zone rises straight up first, past the touch slop, and
OxygenOS then hands it to Chrome.** Measured 2026-10-14 on the phone with hand drags
(`input motionevent`) on a served page of one-line rows (`body{margin:0 16px; padding-top:300px;
font:20px sans-serif}`, odd rows `text-align:right`), judged by screenshot, from the same handle pixel
each time:

| first move, then 44-50 px inward | END at the right margin, (1249, 1879) | START at the left margin, (25, 1695) |
|---|---|---|
| none | swallowed, 2 of 2 | swallowed, 2 of 2 |
| up 20 px (inside the 28 px slop) | swallowed | swallowed |
| up 30, 40 or 95 px | one character, each | one character (40 px) |
| down 40 px | answered, but onto the next row | not tried |

`AscAccessibilityService.edgeLead` puts the rise into the held grab (`HeldPointer.grab`) and the
released drag: the touch slop plus 4 dp (42 px on the phone, 24 on the rig), up, because the handle
hangs below its line and a drop changes row. A first move that is already mostly vertical and past it,
a row change, gets none. The log says `rising 42.0 px first`. So every zone touch-down now has the
same first move, and the per-connection verdict is learned from the one stroke shape the pad makes.
Pad presses, same sitting, service rebound before each run:

| press | old build | new build |
|---|---|---|
| served page, END at the right margin (`here`, `23..27`): `← char` ×2 | `InEdgeZone` in 510 ms, then 12 ms with 0 gestures | `27 -> 26 -> 27 -> 26`, 1 gesture each, 0.58-0.74 s; `⇤ word` `27 -> 24` (the floor), `⇥ word` `24 -> 27`; 3 runs |
| served page, START at the left margin (`has`, `⇄ swap`, `⇤ word` ×2 to `0..10`): `→ char`, `← char`, `→ char`, `⇤ word` | `0 -> 1 -> 0 -> 1`, 3 runs of 3 | `0 -> 1 -> 0 -> 1`, then `1 -> 0`, 1 gesture each, 2 runs of 2 |
| Wikipedia `Text_editor`, START at the left margin (`allows`, `6..12`, `⇄ swap`): `→ char` ×2 | `InEdgeZone` in 500-528 ms, then 6-18 ms with 0 gestures, 2 runs of 2 | `6 -> 7 -> 6 -> 7`, 1 gesture each, 0.58-0.70 s, 2 runs of 2 |

So the left strip is not consistent. On the served page it let the old build's 45 px grab through (and
swallowed the faster hand drag), and on Wikipedia it swallowed the old 31 px grab. With the rise, both
pages answer. The rig's stock Android takes either shape, and nothing there changed: the same served
page at both margins (`27 -> 26 -> 27 -> 26`, `0 -> 1 -> 0 -> 1`, `rising 24.0 px first`), 2 runs of 2,
and the debug target's `TextView` (`11 -> 12 -> 11`, `11 -> 19`, a START swapped onto `alpha` at x 14
`0 -> 1 -> 0 -> 1`).

**The `lifting rather than pushing on` branch fired once on the phone, and on an ambiguous press.** After
that crossing the END sat on 53, the first caret of `editing` at the left margin, under the pad. The next
`→ char` grabbed at (87.5, 2206) after the 110 ms pass-through wait, announced nothing, and logged
`held: the grab in a side gesture zone went unanswered — lifting rather than pushing on`. It ended
`InEdgeZone` in 660 ms and 2 gestures instead of six pushes. But a grow from a word's start is silent on
Chrome anyway (the left-margin silent-grow defect), so whether OxygenOS swallowed that grab is not known.
The right-margin `→ char` that the branch was written for, a same-row step from an END in the strip, was
not found on this page.

**A silent zone touch-down is answered when the toolbar went down, because the target app takes it
down only for a drag it is following.** Silence alone does not say the ROM took the touch. Chrome holds
an edge on a word's START until the finger passes the word's middle, so a grab or a short grow from
there is silent on stock Android too. Measured 2026-10-13 on the rig (Chrome 143, the served
`As source code is text, editors have features for it.`, which wraps after `features`): with the END on
46, line 2's first caret, aimed at x 50 inside the 60 px left zone, `→ char` was refused as swallowed
(`InEdgeZone` in 785 ms, 2 gestures). The connection learned `true`, and every margin press after it was
refused in 17-19 ms. `⇥ word` from `features` did the same after its row change, 2 runs of 2. A
touch-down the ROM swallows never reaches the app, so its toolbar stays up. So the service records
whether the toolbar was up at a zone touch-down, and looks again when the grab completes, when a
released drag lifts, and before the held pointer is pushed (`noteToolbarAfterEdgeDown`). A toolbar that
was up and is gone means the app is following the pointer. The touch-down then counts as answered: the
pushes go on, later tries in the press are made, and the verdict learned is `false`. A touch-down
straight after another drag finds the toolbar still down from that one, which says nothing, so a zone
touch-down first waits up to 900 ms for the toolbar to come back (`awaitToolbarBeforeEdgeDown`). The
row change's lift needed 75 ms. Measured 2026-10-14 on the rig, Chrome force-stopped before each run:

| press | before | after |
|---|---|---|
| `→ char` ×2, `← char`, `→ char` from `features`, 3 runs | `45 -> 46`, then `InEdgeZone`, then refused | `45 -> 46 -> 47 -> 46 -> 47`; the grab at x 50 logged `the app took its toolbar down`, then one snap-through push, 3 gestures, ~1.07 s |
| `⇥ word`, `← char`, `→ char` from `features`, 2 runs | `InEdgeZone` in 1.33 s, then refused | `45 -> 49` (`for`) in 1.9 s and 4 gestures, grow try 1 silent and answered, try 2 landed; then `49 -> 48 -> 49` |
| the swallow marker, `→ char` ×2 from `features` | `InEdgeZone`, then refused with 0 gestures | the same: a grab that is not dispatched leaves the toolbar up |
| control: the debug target's `TextView`, `bravo` and a START swapped onto `alpha` at x 14 in the zone | `11 -> 12 -> 11`, `11 -> 19`; `0 -> 1 -> 0 -> 1` | the same |

The rig cannot show the phone's own shape: a grab that IS dispatched and that OxygenOS's strip takes.
Whether Chrome keeps its toolbar up then, which is what the check relies on, needs the phone.

**The phone confirms the fix, and it settles the ambiguous press above (2026-10-14, OnePlus 15,
Chrome 154.0.8037.127, `en.wikipedia.org/wiki/Text_editor`).** Chrome announced selections the old way
(`seeded from a fresh selection`), so the extended-selection trial was not active. Long-press `for`
(`49..52`) at the end of `… specifically intended for`, then `→ char` across the wrap onto 53, the
first caret of `editing` at the left margin, then `→ char` again. The service was rebound before each
run. A rebind drops the pad's view of the selection, so it cannot be done between the two presses, and
the crossing's own zone grab (`toolbar is still up`, then answered by the move) teaches the verdict
`false` first. That does not matter here: an unanswered zone touch-down in the press itself ends the
press whatever the verdict is.

| press, 3 runs of 3 | result |
|---|---|
| `→ char` from `for` | `52 -> 53` in 2 gestures, 1.10-1.14 s |
| `→ char` from 53 | grab at (87.5, 1534) `rising 42.0 px first`, then `the app took its toolbar down after the zone touch-down, so it is following the pointer — the silence is its own`; the grab and the first push were silent, the second push landed on 60, and the walk back reached 54: `Moved(53, 54)` in 4 gestures and 1.30-1.35 s; the screenshot showed `for e` selected |

Before the fix this press lifted after its silent grab and ended `InEdgeZone` (the `lifting rather than
pushing on` entry above). Its silence was Chrome's own hold on a word's start, not OxygenOS.

**No phone case is known in which the swallow guard fires.** With a fresh verdict before each run, the
item's two other cases were answered, 2 runs of 2 each. The END at the right margin (`for`), `← char` ×2
went `52 -> 51 -> 50`, 1 gesture each and 0.59 s. The START at the left margin (`allows` after `⇄ swap`)
went `→ char`, `← char` `6 -> 7 -> 6`, 1 gesture each and 0.57-0.73 s. Every one of those zone grabs
rose 42 px first (*every stroke that touches down in a side zone rises straight up first*), and none
logged `toolbar is still up` or ended `InEdgeZone`. So whether Chrome keeps its toolbar up for a touch
that OxygenOS takes is still unmeasured, and the guard is shown only by the rig's
`force-swallow-edge-zone` marker.

**So nothing about the edge zone is remembered across presses any more (2026-11-12).** The
per-connection verdict above (`edgeZoneSwallowsHere`) was written before the rise, and since the rise
no phone case is known in which OxygenOS takes a zone stroke. So a learned `true` could only be a grab
that missed, and it then refused every margin press until a rebind. On the OnePlus 15 (2026-11-10,
Chrome, `exler.es/blog`) a selection starting at the left text margin (`10.11.2026 17:00`) could not
have its START moved at all, and the status line blamed the edge zone. Now `edgeZoneSwallows` is true
only when THIS press's zone touch-down went unanswered: the press stops there, as before, and the next
press tries again. On a ROM that really swallows, each margin press pays its one touch-down (about
0.5 s) instead of 0 gestures. The connection's finding is still logged (`side gesture zones: a
touch-down there was answered|went unanswered`), and the 0-gesture rows in the tables above describe
the old build.

**The status line now fits the header and says what to do.** It was 12 sp with `WRAP_CONTENT` height,
and a three-line status was cut off: on the phone it read `the handle is in the screen edge's swipe`,
with `zone` gone. It now takes the header row's height (the buttons set it) and shrinks its text to
fit, from 12 down to 8 sp (`STATUS_MIN_SP`). The edge message is now `the screen edge took the touch —
drag this handle inward by hand once`, because a hand drag is what gets the pad going again.

Measured 2026-11-12 on the rig, the debug target's `alpha bravo charlie delta echo`, the START swapped
onto offset 0 (grabbed at x 14, inside the 60 px left zone):

| run | result |
|---|---|
| swallow marker on, `→ char` ×2 | each press: one dropped touch-down, then `InEdgeZone` in 67-106 ms with 1 gesture. The second press tried again rather than being refused with 0 gestures. The screenshot showed the whole edge message in 4 lines inside the header, beside `menu on` |
| no marker, `→ char`, `← char`, `→ char`, `← char` | `0 -> 1 -> 0 -> 1 -> 0`, 1 gesture each, 0.9-1.5 s, each zone grab `answered` |

**The phone confirms it (2026-11-15, OnePlus 15, the debug build of `af59684`, which carries the change,
Chrome on `exler.es/blog`, the old announcement in effect).** The date line of the original report had
scrolled off the blog, so the measurements used a body line that starts at the same 56 px text margin.
Long-press `купить` (`242..248`, the line's first word), then `⇄ swap`. The START is drawn at the left
margin and grabbed at x 38.5, inside the 105 px zone:

| run | result |
|---|---|
| no marker, `→ char` ×2 | `242 -> 243 -> 244`, 1 gesture each, 592 and 536 ms; each grab `rising 42.0 px first` and `answered` |
| swallow marker on, `→ char` ×2 | each press: `debug: swallowed it`, then `InEdgeZone` in 17 and 21 ms with 1 gesture. The second press tried again and was not refused with 0 gestures. The screenshot showed the whole edge message in 3 lines in the header, beside `menu on`, with nothing cut off |

**A grow from the document's first or last caret has nowhere to go. Unless it touches nothing, its
silence teaches the verdict wrong.** Measured 2026-10-13 on the rig (Chrome 143, no marker, so the zone
takes the grab): with the START on `0..22` of a served page's first row, `← char` grabbed at x 14,
travelled to x -4 and announced nothing, because nothing comes before the document's start. The press
ended `InEdgeZone`, the service learned that this ROM swallows, and the next `→ char` from the same
caret was refused in 25 ms. So `SelectionDriver.nothingBeyond` now runs before any char or word grow.
It refuses when the moving edge is on its node's outer caret in the direction of travel and nothing lies
beyond it. On a `TextView` that is always the case, because the selection cannot leave the view. On Blink
it is the case when no text leaf is on screen that way (`textLeafBefore/After`) and the page cannot
scroll that way (the band does not scroll, or its scroller no longer lists that direction). The press
ends `AtDocumentEdge` ("already at the start of the text") with 0 gestures. Where the page could still
scroll, the text beyond is only off screen, and the press goes ahead. Measured after the change, Chrome
force-stopped before each run:

| press | result |
|---|---|
| the repro: scrolled 150 px, `⇞ page` onto row 001's `0`, then `← char`, `⇤ word`, `→ char`, `← char`, 3 runs | `AtDocumentEdge` in 9-23 ms, 0 gestures; then `0 -> 1 -> 0`, 1 gesture each, and the zone grab logged `answered` |
| `⤓ end` onto row 120's `20`, then `→ char`, `⇥ word`, `← char`, `→ char` | `AtDocumentEdge` twice (`down=false`), then `20 -> 19 -> 20` |
| the debug target's `TextView`: `echo` (`26..30`) `→ char`, `⇥ word`; `alpha` swapped, `← char`, `→ char`, `← char` | `AtDocumentEdge`, 0 gestures; then `0 -> 1 -> 0`, and `30 -> 29` from `echo` |
| control: the START on row 002's `0`, row 001 above it, `← char` | no refusal; the block step ran as before |

**The phone confirms it at both ends (2026-10-14, OnePlus 15, Chrome 154.0.8037.127,
`en.wikipedia.org/wiki/Text_editor`).** Chrome announced selections the old way (`seeded from a fresh
selection`), so the extended-selection trial was not active.

| press | result |
|---|---|
| page at its top: long-press `interactive`, `⇄ swap`, `⤒ start` | no swipe (`up=false`), off the wordmark onto the heading's `0..11`, 2 gestures |
| then `← char`, `⇤ word` | `the START edge is on the document's start: no text node beyond it on screen, and the page cannot scroll that way`, `AtDocumentEdge` in 14 and 17 ms, 0 gestures; the status line read `already at the start of the text` |
| then `→ char`, `← char` | `0 -> 1 -> 0`, 1 gesture each; the grab at x 24.5 was in the side zone and was answered |
| long-press `that`, `⤓ end` (twice, see below) | the last page logged `up=true down=false` and `the document's edge`, and the corner drag put the END on `0..12` of the footer's last node |
| then `→ char`, `⇥ word` | `the END edge is on the document's end`, `AtDocumentEdge` in 4 and 5 ms, 0 gestures |
| then `← char`, `→ char` | `12 -> 11 -> 12`, 1 gesture each |
| control: the page scrolled ~700 px, the START on the hatnote's `0` (`For`), the heading above it off screen, `← char` | `up=true`, no refusal; the grab was made (and then went nowhere, below) |

So no press said `already at the start` with the page still able to scroll. Two defects showed up on the way,
and each is tracked on its own. The first `⤓ end` stopped after one page: it landed in a wrapped 88-character
node that a cold Chrome had not measured, logged `the moving handle cannot be located`, and ended there. A
second `⤓ end` ran four more pages to the real end. The control's `← char` has no text before it on screen, so
there is no block step to take. Its grab at x 45.5 reached sideways to x 14.5 and then x 0, the held link was
cancelled, and the press ended `Moved(0, 0)`. Chrome's magnifier stayed on screen afterwards until a tap
cleared it, and the side-zone verdict was learned as answered.

**So where the page CAN still scroll that way, the same press refuses too, and asks for a scroll.** With
no text leaf beyond the edge on screen there is no block step, and a reach along the edge's own row has
nothing to enter. `nothingBeyond` now ends such a press `BeyondOffScreen` with nothing touched, and the
status line reads "the text before it is above — scroll up a little" (or "after it is below — scroll down").
Scrolling the neighbour into view by itself was considered and not done: it chains a swipe and a block
step, either one missing costs the selection, and the user's own scroll costs one gesture. Measured
2026-10-14 on the rig (Chrome 143 force-stopped before each run, a served page of 120 one-line rows,
scrolled so row 002 is the top line and row 001 is under the omnibox). Long-press `has` on row 002, then
`⇄ swap` and `⇤ word` ×2 to `0..11`:

| press | old build | new build, 3 runs of 3 |
|---|---|---|
| `← char` | grab at (14, 339) in the side zone, to x -6, `held: LOST after 8 link(s)`, snap-through to x 0, `Moved(0, 0)` in 1.7 s and 2 gestures; the verdict learned `answered` | `BeyondOffScreen` in 9-10 ms, 0 gestures |
| `⇤ word` after it | not measured | `BeyondOffScreen` in 4-5 ms, 0 gestures |
| a hand scroll that brings row 001 in, then `← char`, `→ char` | not measured | the block step, `0 -> 27` of row 001 and back `27 -> 0`, 2 gestures each |
| control: the page at its top, the START on row 001's `0`, `← char` | `AtDocumentEdge` | `AtDocumentEdge` in 16 ms |
| control: the debug target's `TextView` from `bravo` | `11 -> 12 -> 11`, `11 -> 19` | the same |

The END's mirror, a next row below the screen's bottom, was not measured: a handle there is inside the
bottom gesture zone, where `InGestureBar` refuses first.

**The phone confirms the refusal (2026-10-14, OnePlus 15, Chrome 154.0.8037.127).** Chrome announced
selections the old way (`seeded from a fresh selection`), so the extended-selection trial was not active.
The service was rebound and Chrome force-stopped before each run.

| case, 3 runs of 3 each | result |
|---|---|
| `en.wikipedia.org/wiki/Text_editor` scrolled by hand so the hatnote `For the use of …` is the top line (omnibox hidden). Long-press `For` (`0..3`), `⇄ swap`, `← char`, `⇤ word` | `the START edge is on its node's start and no text node beyond it is on screen, but the page can scroll up (true)`, `BeyondOffScreen` in 2-6 ms, 0 gestures, both presses; the status line read `the text before it is above — scroll up a little`, no magnifier, nothing learned about the side zones |
| the rig's served page of one-line rows (16 px margin), scrolled so row 002 is the top line under the status bar. Long-press `has`, `⇄ swap`, `⇤ word` to `0..11`, then `← char`, `⇤ word` | `BeyondOffScreen` in 2-17 ms, 0 gestures, both presses |
| then a hand scroll that brings row 001 in, `← char`, `→ char` | the block step, `0 -> 27` of row 001 in 2 gestures and 1.1 s, then back `27 -> 0`, 2 gestures, 0.8 s; the zone grab was answered |

On Wikipedia the scroll back does not give the block step. The previous text leaf the walk finds is a
clipped 12-character label at the right end of the page-tools row, which `will not measure`. The press then
reaches sideways into the left side zone and ends `Moved(0, 0)` with the edge-zone message, 2 presses of
2, and the first one left the magnifier on screen. That is fixed on the rig (the entry below).

**The walk passes over text the screen's edge cuts off, and an unmeasurable neighbour on another row
refuses instead of a reach along the row.** The rig reproduces the phone's label with a served
`<h1>Text editor</h1>`, then a right-aligned row of two empty icon links and `<a style="width:40px;
overflow:hidden; white-space:nowrap; margin-right:-30px">Download PDF</a>` (`html{overflow-x:hidden}`),
then the hatnote `<p><i>For the use of editors, see <a>Help</a>.</i></p>`. Chrome clips the label's box to
`(642, 831 - 720, 877)`. Its rectangles run `642..668`, `668..691`, `689..720`, `718..720`, and then eight
of zero width at x 720, the screen's edge. Chrome's `unclipped*` extras cannot say this, because they are
not in the box's coordinates (`unclippedLeft=847`, `unclippedWidth=27`). So `HandleLocator.runsOffScreen`
passes over a text leaf whose box touches the screen's left or right edge when its first or last character
there comes back zero-width at that edge. It asks twice, because a cold node answers the first ask with its
whole box. Both ends are checked whichever way the walk goes. With only the near end checked, the `→ char`
back down from the heading found the label's first character on screen and shrank into it. Where a text leaf
beyond the edge lies wholly on another row and `adjacentNodeCaret` still cannot place its caret,
`nothingBeyond` ends the press `NeighbourUnmeasured` ("the text before it won't say where it is — try
again") with nothing touched. Measured 2026-10-14 on the rig, Chrome 143 force-stopped before each run.
Long-press `use`, `⇄ swap`, `⇤ word` ×2 to `0..11`, then:

| presses | old build | new build |
|---|---|---|
| `← char` | `the previous node (12 chars …) is wrapped and will not measure`, grab at x 12, to x -9, then x 0, `Moved(0, 0)` in 1.8 s and 2 gestures | `passing over a node (12 chars …) whose last character is beyond the screen's edge`, the block step into the heading, `Moved(0, 10)` in 1.1 s and 2 gestures, 2 runs of 2 |
| then `→ char`, `← char`, `→ char`, `→ char` | not reached | `10 -> 0` (the hatnote), `0 -> 10`, `10 -> 0`, `0 -> 1`, 2 gestures each across the block, 1 within it |
| `← char` ×2, `→ char` with `force-refuse-character-rects` | not measured | `NeighbourUnmeasured` in ~1 s (the caret wait) and then 2 ms, 0 gestures; then `0 -> 1`, 2 runs of 2 |
| controls: one-line rows, the START `0 -> 27 -> 0` across rows 002/001, the END `28 -> 1 -> 28` across rows 004/005; the debug target's `TextView` from `bravo` | as before | the same; `11 -> 12 -> 11`, `11 -> 19`, and after `⇄ swap` `6 -> 5 -> 0`, then `AtDocumentEdge` |

**The phone confirms the step up on Wikipedia, but on the rig's page the step back DOWN lands in the
clipped label (2026-10-14, OnePlus 15, Chrome 154.0.8037.127).** Chrome announced selections the old way
(`seeded from a fresh selection`), so the extended-selection trial was not active. Chrome was
force-stopped and the service rebound before each run. On `en.wikipedia.org/wiki/Text_editor` at its
top, the page-tools label is clipped at the right edge (`12 chars at Rect(1176, 963 - 1272, 1033)`).
Long-press `For` in the hatnote (`0..3` of 48), `⇄ swap`, then:

| press, 3 runs of 3 | result |
|---|---|
| the first `← char` | on a cold Chrome (runs 1 and 2) `the previous node (12 chars …) is wrapped and will not measure`, `NeighbourUnmeasured` in 5-8 ms, 0 gestures, nothing on screen; the walk after the press then logged `passing over a node … beyond the screen's edge`. In run 3 the label was already measured, and this press stepped as below |
| `← char` again | `passing over a node … beyond the screen's edge`, the block step into the `Talk` tab: the move onto its row landed in `Article`, slid onto `Talk`, and walked back released to `0 -> 3` (`k` selected), 4 gestures, 1.6-1.8 s; the zone grab at x 45.5 was answered, and no magnifier was left |
| `→ char` back, `← char` | `3 -> 0` of the hatnote (2 gestures, 0.8 s), then `0 -> 3` again (4 gestures) |

The rig's page served over `adb reverse` shows the label cut off after `Dow`, and the long-press on `use`
selects `the` (`4..7` of a 28-character `For the use of editors, see `). `⇄ swap`, `⇤ word` to `0..7`,
then, 2 runs of 2:

| press | result |
|---|---|
| `← char` | `passing over a node (12 chars at Rect(1135, 1314 - 1272, 1398)) …`, `0 -> 10` of `Text editor`, 2 gestures, 1.0 s |
| `→ char` | `adjacent: the next node (12 chars at Rect(822, 1314 - 1272, 1398))`, the label, NOT passed over; the slide landed on the label's `0..12`, `Moved(10, 0)` in 0.8 s, and the screenshot showed the selection starting at `PDF` |
| `← char`, `→ char` after it | `HandleLost` (0.5 s, 1 gesture) and `HandleLost` (4.8 s, 8 gestures), the selection intact |

On the way down the label's box read `Rect(822, …)` with the selection over it, against `Rect(1135, …)`
before, and the off-screen test did not fire. A second `⇤ word` from the hatnote's 0 passed over the label
and went into the heading, `0 -> 4`, 9 gestures, 2 runs of 2.

**A selection that passes over the label makes the phone's Chrome scroll the link's overflow, so the
text's box moves and the screen's edge no longer cuts it. The walk now also passes over text that its
PARENT's box cuts off.** A temporary probe on the walk, on the phone (2026-10-14, Chrome 154.0.8037.127,
the old announcement in effect), read the label before and after the step up. Before, the text's box was
`(1135, 1314 - 1272, 1398)`, the link's own box. Its rectangles were `1135..1186`, `1182..1226`,
`1223..1272`, then nine of zero width at 1272. After, the text's box was `(822, 1314 - 1272, 1398)`, with
rectangles from `822..872` to `1233..1272`, all of real width. The parent link (`chromeRole=link`,
`cssDisplay=inline-block`) was still `(1135, 1314 - 1272, 1432)`. So the label's first nine characters are
laid out left of the link and hidden by its `overflow: hidden`, and Chrome reports them where they are laid
out. The screenshot showed `PDF`. `HandleLocator.clippedByParent` passes over a text leaf whose box runs past
its parent's on a side when the character at that end lies wholly outside the parent's box. It asks twice,
like the screen test, and asks nothing of a leaf inside its parent's box. Long-press `the`, `⇄ swap`,
`⇤ word` to `0..7`, then the presses below. Chrome was force-stopped before each run:

| press | before | after, phone, 3 runs of 3 |
|---|---|---|
| `← char` | `0 -> 10` of `Text editor`, 2 gestures | the same, ~1.0 s |
| `→ char` | onto the label's `0..12`, `Moved(10, 0)`, then `HandleLost` twice | `passing over a node (12 chars at Rect(822, …)) whose first character is outside its parent's box Rect(1135, 1314 - 1272, 1432)`, `10 -> 0` of the hatnote, 2 gestures, 0.82 s; the screenshot showed `For the` selected and `PDF` not |
| `← char`, `→ char`, `→ char` | not reached | `0 -> 10 -> 0 -> 1`; the step up passed over the scrolled label the same way |
| control: Wikipedia's hatnote `For`, `⇄ swap`, `← char`, `→ char`, `← char`, 1 run | `0 -> 3 -> 0 -> 3` through `Talk` | the same; the page-tools label stays inside its parent and goes by the screen test |
| control: one-line rows, `here` on row 001, `→ char` ×2, `← char` ×2, 1 run | as before | `28 -> 1 -> 2 -> 1 -> 28` |
| control: the rig (Chrome 143), the same page and presses, 2 runs | `0 -> 10 -> 0 -> 10 -> 0 -> 1` | the same. The rig's Chrome never scrolls the label (its box stayed `(642, 831 - 720, 877)`), so the new test does not fire there |

**A heads-up notification is another app's window above the target, and a touch-down on it goes to the
notification.** An upward page swipe starts a quarter of a drop below the band's top: y 361 on the phone,
327 on the rig. That is where heads-ups appear. On the rig an SMS (`adb emu sms send 5551234 <text>`)
puts up a Messages heads-up that the window list reports as `(32,0)-(688,399)`. Measured 2026-10-05 on
the rig with the old build, Chrome, `⇞ page` with a heads-up up: the swipe from (180, 327) pulled the
heads-up open over the page. It scrolled 0, which read as the document's edge, and the corner drag then
selected everything up to row 001. So `foreignWindowAt` walks the window list from the top and returns
the first window under a point whose package is not the target's. The pad and the mask are skipped.
Three things use it:

- **The swipe starts beside it**, just beyond its band-side edge, the same way it starts beside a
  toolbar that covers both columns (`swipeStart`). The swipe's end must still be on the screen.
- **A grab under it refuses with nothing touched** (`uncovered`). The press ends `Obstructed`, and the
  status line says `a notification is in the way`.
- **Every dispatched touch-down checks it again** (`noteForeignWindow`), because a heads-up can arrive
  mid-press. That touch-down is dropped.

Measured with the fix, Chrome force-stopped before each run, an SMS sent 1.5 s before the press:

| press | result |
|---|---|
| `⇞ page` from `charlie` on row ~050, 3 runs | `another app's window Rect(32, 0 - 688, 399) covers (180.0, 329.0); starting the scroll at (180.0, 413.0)`, scrolled 226-250 px, Chrome still in front |
| `→ char` with the END handle at y 379-383, under the heads-up, 2 runs | `Obstructed` in 21-31 ms, 0 gestures |
| the same `→ char` and `← char` once the heads-up had gone | `19 -> 20 -> 19`, 1 gesture each |
| no heads-up: `⇞ page` ×2, `→ char` near the top, the debug target's `char →`, `char ←`, `word →` | unchanged: the swipe from y 327, every step exact |

**The phone confirms both halves (2026-10-11, OnePlus 15, Chrome 154 with the extended-selection flag
Disabled, `en.wikipedia.org/wiki/Text_editor`, four sections expanded and the page scrolled).** The heads-up
was a Clock timer expiring (`am start -a android.intent.action.SET_TIMER --ei
android.intent.extra.alarm.LENGTH <s> --ez android.intent.extra.alarm.SKIP_UI true`). Its `Time's up`
banner stays up while it rings. The window list reported it as `Rect(56, 141 - 1215, 476)`; the item had
guessed y 140-520.

| press | result |
|---|---|
| `⇞ page` from `represented` (`79..90`), banner up | `another app's window Rect(56, 141 - 1215, 476) covers (318.0, 361.5); starting the scroll at (318.0, 500.5)`, scrolled -122 of -153, Chrome still in front, banner not opened; `Moved(90, 0)` in 1.6 s and 2 gestures |
| `→ char` from `software` (`1..9`, the START), handle aimed at (857.5, 456), banner up | `grab: another app's window ... covers (857.5, 456.0) — refusing to touch`, `Obstructed` in 10 ms, 0 gestures, status `a notification is in the way`, selection intact |
| the same `→ char` once the banner had gone | `1 -> 2` in 1 gesture and 0.58 s |

Three things about driving it. `cmd notification post` does not give a heads-up, because the shell's channel has
importance 3 and no banner option. The `SET_TIMER` intent starts an activity, which takes Chrome's focus
and clears the selection, so start the timer first, bring Chrome back, and select after that. The banner also
hides itself after about a minute, so check that it is on screen before a press that is meant to meet it.

**A touch-down in the bottom system-gesture zone is the system's, whatever is drawn there, so no grab
starts in it.** On gesture navigation the zone runs above the navigation bar. The rig's
`mandatorySystemGestures` is `[0,1456][720,1520]`, against a navigation bar of `[0,1472][720,1520]`
(`dumpsys window`). An END on a document's last row hangs its handle at y 1465, under the docked pad and
9 px inside the zone. Measured 2026-10-13 on the rig, Chrome 143, a served page of 40 rows:
`⤓ end`, `← char`, then `⤒ start`. The page could not scroll down, so its scroll did nothing. The held
drag from (308, 1465) straight up then opened Recents, and the launcher came to the front. So
`uncovered` now passes every grab through `HandleLocator.clearOfGestureBar`, which works like
`clearOfToolbar`. The aim moves to 2 dp above the zone when that is within 12 dp of the handle's centre
and below the text line. Otherwise the press ends `InGestureBar` with nothing touched, and the status
line reads "the handle is on the gesture bar — scroll the text higher". As a floor under every caller,
the service drops any touch-down in the zone (`noteForeignWindow`). The zone is
`GestureDispatcher.systemBottomInset`, the deeper of the bottom `systemGestures` and
`mandatorySystemGestures` insets. A held pointer may still MOVE into the zone, as the `⤓ end` corner
drag to y 1496 does, because only the touch-down decides who owns a gesture. Measured 2026-10-14 on the
rig, Chrome 143 force-stopped before each run:

| press | result |
|---|---|
| the repro: `⤓ end`, `← char`, `⤒ start`, 3 runs | `aiming at y 1452.0 instead` each time; `← char` went `20 -> 19` in 1 gesture, and `⤒ start` paged up to the caption, with Chrome still in front |
| `← char` with a hand scroll that put the END's handle at y 1489 | `InGestureBar` in 17 ms, 0 gestures, the selection intact |
| control: the same row at y 1443, just above the zone, `← char`, `→ char` | `9 -> 8 -> 9`, 1 gesture each, the aim unchanged |
| control: the debug target's `TextView` from `bravo`: `→ char`, `← char`, `⇥ word`, `⇟ page`, `← char` | `11 -> 12 -> 11`, `11 -> 19`, `19 -> 30`, `30 -> 29` |

**The phone confirms both halves (2026-10-14, OnePlus 15, Chrome 154).** Chrome announced selections
the old way (`seeded from a fresh selection`), so the extended-selection trial was not active. On
gesture navigation the bottom `mandatorySystemGestures` zone is `[0,2660][1272,2772]`, against a
navigation bar of `[0,2716][1272,2772]`. So the aim is y 2653 (2 dp above), and a handle centre more
than 42 px (12 dp) into the zone refuses. The page was a served page of one-line `<p>Row 0NN has alpha
bravo here</p>` rows (20 px, `margin: 0 40px`, `padding-top: 300px`). Long-press `bravo` (`18..23`),
then a hand drag (`input motionevent`) that parks the row's box at the depth shown. A finger move of
522 px scrolled 483. Do not run `uiautomator dump` with a selection up: after one, the next press said
"the pad cannot see a selection" while Chrome still showed it. Read the bounds before long-pressing.
A dump with NO selection up can break the long-press too. On 2026-10-14, after two dumps of Wikipedia's
`Text_editor`, five long-presses in a row selected nothing and announced nothing, while taps still
reached the page. A Chrome force-stop and reload ended it.

| press | result |
|---|---|
| `← char`, row at `2549..2636` (handle at y 2685), 2 runs | `grab: (944.5, 2685.0) is in the bottom gesture zone (from y 2660) — aiming at y 2653.0 instead`, `23 -> 22` in 1 gesture and 0.67 s |
| `→ char` back | the same aim, `22 -> 23` in 1 gesture |
| `⇞ page` | the same aim, then the swipe from (318, 361.5) and the held drag, crossed the anchor, now the START |
| `⤒ start`, row at `2549..2633` (handle at y 2682) | the same aim, 2 pages to the document's start, `Moved(22, 0)` in 3.5 s and 4 gestures |
| `← char`, `⇞ page`, `⤒ start`, row at `..2671` (handle at y 2720) | `the handle at (941.5, 2720.0) is too deep in the bottom gesture zone (from y 2660) — refusing to touch`, `InGestureBar` in 12-18 ms, 0 gestures; the status line read `the handle is on the gesture bar — scroll the text higher` |

After every press Chrome was still the focused window. Recents and Home never opened.

**So a page step forgives a shortfall that the band's own move explains, and settles the band as well
as the node.** `pageStep` re-reads the content band after the scroll, and the document's edge now needs
a shortfall of more than a line PLUS however far the band's top and bottom moved. For the case above
that is 155 px against 98 + 196, so not the edge. A real edge hidden behind a collapse shows up on the
next page, which then scrolls nothing. `awaitBoundsSettled` compares the band along with the node's
bounds, so a settle cannot end while the controls are still sliding. And the grab re-reads the bounds
after the toolbar and the handle fade; when they moved since the settle, it settles again before it
judges or grabs (`the page moved after the scroll settled`). The rig's Chrome never hides its top
controls on these swipes (the band's top stayed at 313 on every page), so what was measured there
(2026-10-05) is only that nothing else changed: `page ↓` ×4 from `bravo` moved one band each in
1.7 s and 2 gestures, and `end` ran 18 pages to row 400 and found the edge (`scrolled 344 of 710`).

**The phone no longer ends mid-article, but the collapse did not come back to test the fix**
(2026-10-10, OnePlus 15, Chrome 154.0.8037.127 with the extended-selection flag Disabled,
`en.wikipedia.org/wiki/Text_editor` on the mobile skin, four sections expanded). Long-press
`interactive`, then `page ↓`: one band each, `scrolled 899 / 1561-1564 / 1474 / 1414-1418 of` the
planned scroll, 1.56-1.61 s and 2 gestures, and the fifth page found the article's real end
(`scrolled 504-508 of 1585`, the footer on screen), in two runs. `end` from the same word went the same
four pages and the edge, `Moved(15, 12)` in 8.1 s and 10 gestures. The band's top stayed at 337 on
every page of all three runs, so Chrome never hid its omnibox under the pad's swipes in this sitting.
A hand `input swipe` did hide it. The `band moved` and `settling again` branches therefore never fired on
the phone, and they are still proven only by the reasoning above.

The system also rebound the service once in the sitting, with no crash (the pad window was destroyed
and re-added 1.3 s later), and that dropped the pad's view of the selection.

**A short scroll still read as the edge on the phone, with the omnibox already hidden, so a shortfall
now needs the page's agreement too.** On the handset (2026-10-12, Chrome 154, Wikipedia, the omnibox
hidden by a hand scroll, band `Rect(0, 141 - 1272, 2180)`), a START `⇞ page` mid-article swiped from
y 165.5 and logged `scrolled -56 of -230.0 — the document's edge`. The band's move was not forgiven,
and the corner drag took the START to the article's title (the auto-scroll above). Why the swipe fell
short is not known: the log did not show the band after the scroll. It does now
(`scrolled … of … (band <before> -> <after>)`). Whatever the cause, the scroller's scroll actions settle
it. Chrome stops listing `ACTION_SCROLL_UP` only at the page's top (the pull-to-refresh guard reads
the same list). So `judgeAndDrag` calls a short scroll the edge only when the scroller has also stopped
listing the step's direction. Where it lists no actions, the shortfall decides alone, as before. The
ordinary drag that follows is aimed at the band as re-read after the scroll. That way a returning omnibox
cannot put the held drag above the web contents.

**`adb shell run-as dev.mnaoumov.selectionpad touch files/force-short-scroll`, then `rig.ps1 rebind`, makes
every page scroll swipe a quarter of its planned distance** on a debuggable build (it logs
`debug: every page scroll swipes a quarter of its distance`). That is how the rig reproduces the
phone's short scroll, since the rig's Chrome never hides its controls. `rm` it and rebind to undo.
Measured 2026-10-13 on the rig (Chrome 143, a served page of 200 one-line rows, scrolled ~1400 px,
long-press `long` on row 025, Chrome force-stopped before each run):

| press | old verdict | new |
|---|---|---|
| `⇞ page` on the START, marker on | `scrolled -76 of -377.0 — the document's edge`, corner drag, `Moved(23, 0)` on row 001; `← char` then `InEdgeZone` | `short, but the page can still scroll up, so not the edge`, one band (row 025 → 020); `← char` / `→ char` `23 -> 22 -> 23`, 1 gesture each, 2 runs of 2 |
| `⇞ page` on the END, marker on | not measured | one band, crossed the anchor, now the START; `27 -> 26 -> 27`, 2 runs of 2 |
| `⤒ start`, marker on | not measured | 10 ordinary pages, each short, then `up=false` → `the document's edge`, corner drag to row 001's offset 0 |
| controls, no marker: `⇞ page` ×2, `⇟ page`, `⤓ end` | as before | one band each (`scrolled -676 of -687.0`); `end` 18 pages to row 200's offset 41 via `cannot scroll down`; `← char` / `→ char` after both exact |

**The phone ran it, and the scroll did not fall short (2026-10-14, OnePlus 15, Chrome 154.0.8037.127,
`en.wikipedia.org/wiki/Text_editor` with *Plain text and rich text* expanded).** Chrome announced
selections the old way (`seeded from a fresh selection`), so the extended-selection trial was not active.
The omnibox was hidden by a hand scroll, so the band was `Rect(0, 141 - 1272, 2180)`. Hand scrolls did not
hide it on a page that had been open a while, even with the pad's service off. After the page was reloaded,
the first hand scroll hid it. Long-press `a` in `Plain text exclusively …` (`94..95` of a 227-character node),
then `⇞ page`. Every swipe started at (954, 330), and in each run the omnibox came back during the scroll:

| press | result |
|---|---|
| `⇞ page` on the START, after `⇄ swap` | `scrolled -487 of -520.0 (band Rect(0, 141 - 1272, 2180) -> Rect(0, 337 - 1272, 2180))`, then the drag to y 484, `Moved(94, 0, crossedNode=true)` in 1.66 s and 2 gestures |
| `⇞ page` on the END, 2 runs | `scrolled -739 of -772.0` and `-441 of -471.0`, the same band change; `past the anchor`, now the START, `Moved(95, 0)` in 1.70-1.74 s |
| `→ char`, then `← char`, after the START run | `0..3` of `As ` to `1..11` of `source code`, then `1 -> 0`, 1 gesture each, one character each on screen |

So each step scrolled in full and moved the START about one band, onto the paragraph above, never to the
article's title. The band after the scroll read 337, not 141, and the `short, but the page can still scroll
up` branch did not fire. Neither did the old false edge. What made the 2026-10-12 scroll fall short is still
unknown. The START landed on `As |source code`, the last caret of the 3-character `As ` node, which Chrome
announced as `0..3`. The pad reads that as offset 0. The `→ char` was right on screen, but a `← char` from there
took the block step into the previous paragraph and ended `HandleLost` with the START after `cost.`. That is
tracked on its own.

**The anchor scrolling off screen costs nothing.** The announcing node follows the moving edge, so
the moving handle is always the one on screen. The pad never needs to locate the other one.

**A HAND scroll can take the moving edge off screen, and Chrome then answers `refresh()` with a box
squashed flat against the viewport's edge.** A scroll announces nothing, so the pad keeps the
announcement's bounds. `latestWithFreshBounds` re-reads them, and it used to hand the old bounds back
whenever the re-read was empty or failed. On the handset (2026-10-11), after a 1050 px hand scroll
carried the line under the omnibox, `→ char` grabbed at y 1404, the line's row from before the scroll.
It landed on page text and left the selection as a caret in another node. On the rig (2026-10-12, Chrome 143, a
served page of one-line rows) it reproduced on the first try. Long-press `alpha` at y 1000, then
`input swipe 600 1100 600 300 1200`, then `→ char`. The grab went in at y 1051, followed by six held pushes on the
page, 7 gestures. The re-read had succeeded: the node came back as `Rect(32, 271 - 502, 271)`, zero
height, at the web contents' top. Scrolled the other way, below the screen, it came back as
`Rect(32, 1472 - 502, 1472)`. So every press now starts with `SelectionDriver.movingNodeOffScreen`. It
refuses, with nothing touched, when the node cannot be re-read, when its box is empty, or when the box
misses the page's drawn area (`ContentBand.drawn`, the band before the pad is cut off, because a handle
under the pad is reachable). The press ends `OffScreen`, "the selection is scrolled out of view —
scroll it back". Measured after the change, Chrome force-stopped before each run:

| press | result |
|---|---|
| `→ char`, `⇥ word`, `⇟ page` after the 800 px scroll, 3 runs | each refused before its first gesture, 0 gestures, the status line as above |
| the page scrolled back 800 px, then `→ char` / `← char` | `13 -> 14`, `14 -> 13`, 1 gesture each, 3 of 3 |
| control: a 150 px scroll, the row still on screen | the grab aimed at the new row (y 917), `13 -> 14 -> 13` |
| control: the row scrolled down under the pad (handle at y 1243) | `13 -> 14 -> 13`, 1 gesture each; then scrolled below the screen, refused |
| controls: `⇟ page` ×2, `⤓ end` (12 pages to row 120), `← char` ×2 and `→ char` after it, `⤒ start` | as before |
| control: the debug target's `TextView`, `char →`, `char ←`, `word →` from `bravo` | `11 -> 12 -> 11`, then `11 -> 19` |

Both branches refuse: the squashed box and a failed `refresh()`, which the gotcha above records for
an off-screen anchor. The check runs once, when a press starts. Inside a press the pad's own drags
keep the moving handle on screen, so the re-reads there are unchanged.

**The phone confirms it, and takes the same branch as the rig (2026-10-14, OnePlus 15, Chrome 154,
`en.wikipedia.org/wiki/Text_editor`).** Chrome announced selections the old way (`seeded from a fresh
selection`), so the extended-selection trial was not active. Long-press `interactive` in the lead
(`4..15`, node `Rect(378, 1271 - 721, 1341)`), then `input swipe 900 1700 900 700 1200`, which carried
the line under the omnibox. The omnibox stayed shown. `refresh()` succeeded, as on the rig, and returned
the box squashed onto the web contents' top, `Rect(378, 337 - 721, 337)`:

| press | result |
|---|---|
| `→ char` after the scroll, 3 runs | `the moving edge's node has no box on screen (Rect(378, 337 - 721, 337)) — refusing to touch`, nothing dispatched, the toolbar still up; the status line read `the selection is scrolled out of view — scroll it back` |
| `⇥ word` and `⇟ page` after it, 2 runs | the same refusal |
| scrolled back (`input swipe 900 1100 900 2100 1200`), then `→ char`, `← char`, 3 runs | `15 -> 16 -> 15`, 1 gesture each, 0.58-0.74 s |
| control: a 300 px hand scroll that keeps the line on screen, then `→ char`, `← char` | grabbed at the new row (y 1114, the node now at `995..1065`), `15 -> 16 -> 15`, 1 gesture each |

The item's scroll-back swipe started at y 600, and that is where Chrome put the floating toolbar after the
scroll, so it scrolled nothing. Start such a swipe clear of the toolbar.

**A node still on screen can stop answering `refresh()` too, and a walk down the live tree cannot find
Chrome's page text again.** On the handset (2026-10-14, Chrome 154, a zoomed-out page of one-line `<p>`s
with indented `<h2>`s 720 px below), a page step moved the END back onto `Paragraph 1`'s end at
`Rect(36, 367 - 803, 422)`, on screen. Every press after it refused with `the moving edge's node cannot be
re-read`, and nothing was announced to replace the node. The omnibox hid during that page's scroll (band
337 -> 141), so Chrome may have rebuilt its tree. The `handset` profile did not reproduce it. Now, when
`refresh()` fails, `SelectionDriver.relocatedStaleSource` logs the stale node (`stale: refresh() refused on
…`) and its parent, then walks the target's windows from their roots. It logs the nodes at the announced
box and the same-length nodes holding it. Where exactly one node of the same class and text length sits
at the announced box, `SelectionObserver.substituteSource` reads it as the source until the next
announcement. Anything else refuses as before. **On Chrome page text the walk never reaches the
announced node**, because the `<p>` lists no children (the block step's gotcha). On the rig the walk
visited 80 nodes and found only the `<p>` holding the text (`1 of the same length holding it [Rect(21, 667 -
454, 699)]`), and the stale node's parent was that `<p>`. So for page text the re-homing is unproven, and
the next phone occurrence's log says which shape the phone has.

`adb shell run-as dev.mnaoumov.selectionpad touch files/force-stale-source`, then `rig.ps1 rebind`, makes the moving
edge's node refuse `refresh()` once per announcement, on a debuggable build (it logs `debug: treating the
moving edge's node as one refresh() refuses`). `rm` it and rebind to undo. Measured 2026-10-14 on the rig:

| target, presses | result |
|---|---|
| marker on, the debug target's `TextView`, `bravo`, then `→ char`, `← char`, `⇥ word` | `1 of the same class and length at Rect(32, 496 - 513, 545)`, `reading the live node`, then `11 -> 12 -> 11`, `11 -> 19` |
| marker on, Chrome 143, `charlie` on the served page above, `← char` | `0 of the same class and length`, refused as before (`OffScreen`, 0 gestures); the `→ char` after it, the marker already spent on that announcement, went `35 -> 36` |
| control, marker off, the same page: `→ char`, `← char`, `⇟ page` ×2 | `35 -> 36 -> 35`, `35 -> 36`, then into `Encoding 1` (`36 -> 3`); no `stale:` line |

**The phone did not reproduce it (2026-10-14, OnePlus 15, Chrome 154.0.8037.127).** Chrome announced
selections the old way (`seeded from a fresh selection`), so the extended-selection trial was not active.
The page and presses were the original failure's: the zoomed-out page of one-line `<p>`s with
`padding-left: 420px` `<h2>`s 720 px below. Chrome was force-stopped and the service rebound before each
run, then long-press `charlie` in `Paragraph 1` (`28..35`). On page 1 the omnibox hid every time (band
`337 -> 143`), which was the candidate cause, and the step moved back onto `Paragraph 1`'s end as before.
`refresh()` kept answering:

| presses | result |
|---|---|
| `⇟ page` ×3 (1 run) or ×4 (3 runs), `← char`, `→ char` | `35 -> 36 -> 2 -> 36`, and `-> 2` on the fourth, then one character each way |
| `⤓ end`, `← char`, `→ char`, 2 runs | one sweep of 62 page steps to `Encoding 30`'s end (`35 -> 11`) in 132 s, then `11 -> 10 -> 11`; the other ended `HandleLost` on page 24, on a seam flap that is tracked on its own |
| `⤓ end` cut short by a tap, 3 runs | 5 page steps each, then one character each way |

No run logged `stale:` or `cannot be re-read`. So the refusal is unreproduced, and the walk's logging stays
in place for the next time it occurs.

**A scroll that falls short means the document's edge, and the last drag then goes to the SCREEN's
corner.** The band's corner is not enough, because a document's last rows scroll no higher than the
viewport's bottom, which the docked pad covers: `end` stopped on row 394 of 400 until the target
moved. The down is on the handle, so the moves belong to the page wherever they go.

**The corner's column is never further inward than the grab, because Chrome keeps the finger's
offset from its handle.** A START on a row's first caret is drawn left of it, so it is grabbed at
x 14 against a caret at 32 on the rig's 16 px margin. The old corner, (24, 24), moved the finger
10 px inward, and Chrome hit-tested at x 42, inside row 001's `R`. With the page at its top,
`⇞ page` ended `Moved(0, 1)` on row 001, and a `← char` was needed to reach 0. So the start corner's
x is now the lesser of 24 and the grab's x (`dragAcross`), and the end corner's the greater of its
own x and the grab's. A second defect was found in the same sitting. `⤒ start` on the END, with the
page at its top, crossed the anchor onto row 001's caret 0, which Chrome announced as `0..0`.
`holdOntoText` took that for the END on a block's first caret. It found no text before row 001,
went into the block, and ended on offset 27 of row 002. A backward corner drag never takes that branch
now, so the crossing is re-read as the START. Measured 2026-10-14 on the rig, Chrome 143
force-stopped before each run, a served page of 120 one-line rows at its top, long-press `has` on
row 003:

| press | old build | new build |
|---|---|---|
| `⇄ swap`, `⇤ word` ×2 to `0..11`, then `⇞ page` | `drag to (24.0, 24.0)`, `Moved(0, 1)` on row 001 | `drag to (14.0, 24.0)`, `Moved(0, 0)` on row 001; `→ char`, `← char` `0 -> 1 -> 0`; 3 runs of 3 |
| the same, then `⤒ start` | not measured | `Moved(0, 0)` on row 001, then `0 -> 1 -> 0` |
| `⤒ start` on the END (`8..11`) | into the block, `Moved(11, 27)` on row 002 | crossed the anchor, `Moved(11, 0)` on row 001, then `0 -> 1 -> 0` as the START; 2 runs of 2 |
| `⇞ page` on the END | not measured | the same, `Moved(11, 0)` |
| control: a mid-line START (`4..11`), `⇞ page` | as before | `drag to (24.0, 24.0)`, `Moved(4, 0)` |
| control: `⤓ end` from `has` | as before | 10 pages to row 120's end (`28`) |
| control: the debug target's `TextView` from `bravo` | as before | `11 -> 12 -> 11`, `11 -> 19`; `⇄ swap`, `⤒ start` `6 -> 0`, then `0 -> 1` |

**The phone lands both cases on row 001's offset 0. Its grab is not left of 24, so the column rule
does not change the phone's corner (2026-10-14, OnePlus 15, Chrome 154.0.8037.127).** Chrome announced
selections the old way (`seeded from a fresh selection`), so the extended-selection trial was not
active. The page was the rig's, served over `adb reverse`, with Chrome force-stopped and the service
rebound before each run, and the page at its top. Long-press `has` on row 003 (`8..11`). On the phone
the 16 px margin is 56 px, so the START on a row's first caret is grabbed at x 24.5. The corner is the
lesser of that and 24, which is 24, as before the fix. The grab is inside the 105 px side zone, and the
corner drag does not rise first. Every one was answered (`a touch-down there was answered`):

| press, 3 runs of 3 each | result |
|---|---|
| `⇄ swap`, `⇤ word` ×2 to `0..11`, then `⇞ page` | `cannot scroll up`, no swipe, `drag to (24.0, 24.0)`, `Moved(0, 0, crossedNode=true)` on row 001, 1 gesture, 0.58-0.61 s; `→ char`, `← char` `0 -> 1 -> 0`, 1 gesture each |
| the same with `⤒ start` | the same, 0.59-0.60 s |
| `⤒ start` on the END (`8..11`) | no swipe, `the edge crossed the anchor — now moving the START`, `Moved(11, 0)` on row 001, 0.60-0.62 s; then `0 -> 1 -> 0` |
| `⇞ page` on the END | the same, 0.59-0.60 s |

No run logged `into the block`. The screenshots showed row 001 through `Row 003 ` selected, with the START
handle at row 001's left margin.

**Rows of a scrolled page land in identical rectangles, so a node is known by its identity, not by
its bounds.** Rows 047 and 058, both 27 characters long, were both at `(32, 1007 - 424, 1045)`
either side of one page step. The bounds-and-length key read that as "did not move" and stopped
`end` after one page. `nodeKey` now uses `AccessibilityNodeInfo.hashCode`, which is the node's
own id and window, and falls back to the bounds only where an event carries no node. For the same
reason, `Moved` carries `crossedNode`. Offsets from two different nodes compare as nothing: a
page step went `19 → 19` four times running, one row-shape apart.

**Chrome announces a node that does not hold the anchor as `0..focus`.** Grow the END into later
nodes and that reads correctly as `0..19`. Carry the START into an earlier node and Chrome still
says `0..14` for a START on column 14, where the covered range would be `14..27`. `low()` read the
START at column 0, where there is no handle, and the next grab scrolled the page instead.
`SelectionDriver.inMovingFrame` rewrites such an announcement to `focus..length` for the START edge.

**A START on an inline node's LAST caret is announced `0..length`, and the rewrite above would make
that empty, so it is read in the node after it.** That caret is the seam: `As |source code` is the
end of the 3-character `As ` node and the start of the link. On the handset (2026-10-14, Wikipedia's
`Text_editor`) a `⇞ page` put the START there, Chrome announced it from `As ` as `0..3`, and the pad
left it as it arrived, so `low()` read it as offset 0, before the `A`. `← char` then took the block
step into the previous paragraph and ended `HandleLost`, and `→ char` read a one-character step as
four. `SelectionDriver.startAfterSeam` is the mirror of `endBeforeSeam`: when the next text leaf in
tree order starts on the same row, the caret is read as that leaf's offset 0 (`0..length`, or
`0..anchor` when it holds the anchor). A block's last caret is left alone, because the next block's
first caret is on another row. Measured 2026-10-14 on the rig, Chrome 143 force-stopped before each
run, a served `<p>As <a>source code</a> is text, …</p>` above two one-line rows: long-press `alpha`
on the last row, `⇄ swap`, `← char`, then the START handle dragged by hand (`input motionevent`) onto
the seam after `As `:

| press | old build | new build, 3 runs of 3 |
|---|---|---|
| `← char` from the seam | `edge=START at 0..3 moving=0`, the block step grabbed at x 14 inside the left side zone, `HandleLost` in 563 ms; the status line blamed the edge zone | `0..11` of `source code` (`a START announced on its node's last caret — reading it as the first caret of the text after it`), onto `2..3` of `As `, 1 gesture, ~0.74 s; the screenshot showed the selection starting at the space |
| then `→ char`, `→ char`, `← char`, `← char` | not reached | `2 -> 0` (the seam, re-homed) `-> 1 -> 0 -> 2`, 1 gesture each, 0.57-0.76 s |
| control: START on the last row's first caret, `← char`, `→ char`, `← char` | as before | `0 -> 41 -> 0 -> 41`, the block step, 2 gestures each |
| control: the debug target's `TextView` from `bravo` | as before | `11 -> 12 -> 11`, `11 -> 19`; after `⇄ swap`, `6 -> 5 -> 6` |

**The phone confirms it (2026-10-14, OnePlus 15, Chrome 154.0.8037.127, `en.wikipedia.org/wiki/Text_editor`
with *Plain text and rich text* expanded).** Chrome announced selections the old way (`seeded from a fresh
selection`), so the extended-selection trial was not active. Chrome was force-stopped and the service rebound
before each run. Scroll the omnibox away by hand, so the band is `Rect(0, 141 - 1272, 2180)`. A long-press on
`a` in `… is represented by a fixed-length …` selected nothing, so long-press `fixed-length` (`96..108`), then
`⇄ swap` and `← char` ×2 onto `a` (94). Then `⇞ page`: `scrolled -595..-606 of -625..-639` and a drag to
(97.5, 484), which landed the START on `As |source code`. The press logged `a START announced on its node's
last caret (in TextView srcLen=3 …) — reading it as the first caret of the text after it (11 chars …)` and
ended `Moved(94, 0, crossedNode=true)` in 1.6-1.7 s and 2 gestures. Then:

| press, 3 runs of 3 | result |
|---|---|
| `← char` | `edge=START at 0..11 srcLen=11`, `inline: leaving the node for the next one on its row (3 chars)`, onto `2..3` of `As `, 1 gesture, 0.74 s; the screenshot showed the selection starting at the space |
| `→ char`, `→ char`, `← char`, `← char` | `2 -> 0` (the seam, re-homed again) `-> 1 -> 0 -> 2`, 1 gesture each, 0.58-0.75 s; one character on screen each |

No press took the block step, ended `HandleLost` or said `cannot see a selection`. In one extra run the swap
from the run before carried over, so the END moved. `⇞ page` then crossed the anchor and put the START on the
other seam, `source code| is text`. That START was announced from `source code` (`srcLen=11`) and re-homed onto
the 58-character ` is text, …`. From there `← char` went `0 -> 10` of `source code` in 3 gestures, through the
inline push. Then `→ char`, `→ char`, `← char`, `← char` went `10 -> 0 -> 1 -> 0 -> 10`, one character each.

**The same misreading made a `⤒ start` sweep stop on a caption link below an image.** On a served
page with a lead row, then `<figure><a><img></a><figcaption>Editors like <a>Mousepad</a>, …`, then 40
rows, a page step put the START on the seam `Editors like |Mousepad`. Chrome announced it `0..13` from
`Editors like `, which the pad read as that node's offset 0, so the corner drag grabbed at (92, 707),
142 px left of the handle drawn at `Mousepad`. The grab missed the handle and scrolled the page
instead. The press reported `Moved(0, 0, crossedNode=false)`, the selection still started on
`Mousepad`, and the next presses said the node was scrolled out of view. Measured 2026-10-14 on the
rig, Chrome 143 force-stopped before each run, long-press `row` on row 002, then `⤓ end`, `← char`,
`⤒ start`: the build before `startAfterSeam` did exactly that, and with it the corner grab is at
(234, 707), on the handle. The START reaches the lead row's caret 0, 3 runs of 3, and `→ char`,
`← char` then go `0 -> 1 -> 0`. During that corner drag, the last announcement can be the image
link's `0..0`, which is re-homed onto the caption, so the press's own report names the caption. The
announcement from the lead row arrives after the press, and the next press reads `0..22` there.

**After a swap on a selection spanning nodes, the edge to move is in no announced node, so the pad
reads it where the anchor was last placed.** The announcement describes the edge that last moved. A
`page ↑` after `end` + `⇄ swap` once located the START at the END row's offset 0, `(14, 1469)`, under
the pad, and dragged across the page from there. So the press used to refuse (`EdgeUnknown`, "nudge
its handle once"), and that refusal is what the owner met on the phone (2026-10-30) as "after swap,
the pad loses the selection handle": on a Wikipedia line a link or a citation is a node of its own,
so one step carries the END out of the long-pressed word's node. The anchor does not move while the
other edge does, so `SelectionDriver.anchorAt` keeps the snapshot that placed it and its offset there.
`⇄ swap` then stands that node in for the announcement (`SelectionObserver.standIn`), in Chrome's
frame for a node without the anchor (`EdgeSwap.plan`: `offset..length` for a START, `0..offset` for
an END), until the next announcement replaces it. The refusal stays where the anchor is not known: a
handle dragged by hand into another node, which a long-press on a node's first word also looks like,
clears the record. Measured 2026-10-30 on the `handset` profile, Chrome 143, a served page of
one-line rows over `As <a>source code</a> is text, …`, long-press `here` (`24..28`) on row 002:

| presses | before | after |
|---|---|---|
| `→ char`, `⇄ swap`, `← char`, `→ char`, `⇄ swap`, `← char`, 3 runs | `28 -> 1` into `As `, then `the START edge is not in the announcing node` on every press | `28 -> 1`, `swap: the START edge is the old anchor at 24`, `24 -> 23 -> 24`, then `swap: the END edge is the old anchor at 1`, `1 -> 28` back out of `As `, 1-2 gestures each |
| `⇥ word`, `⇄ swap`, `← char`, `⇤ word` | not measured | `28 -> 3` (`As `), then the START `24 -> 23`, `23 -> 18` (the start of `bravo`) |
| control: `⇄ swap` inside one node (`alpha` on row 002), `← char`, `→ char`, `⇄ swap`, `→ char` | `12 -> 11 -> 12`, `17 -> 18` | the same |
| control: the debug target's `TextView`, `bravo`, `⇄ swap`, `← char`, `⇄ swap`, `→ char` | as before | `6 -> 5`, `11 -> 12` |

**A new selection moves its END again, and a caret before it makes it a new selection.** The swap
used to outlive the selection it was made on, so after `⇄ swap` on one word and a long-press on the
next, `⇄ swap` went back to the END: on the rig, `← char` in a `<textarea>` long-pressed after a swap
on a page row moved the end, and the swap after it the start. Now a fresh selection puts the pad
back on the END, and the status line says `new selection — moving the end`. A long-press on a node's
first word used to read as a handle dragged into that node and seed nothing. Chrome announces the
caret a clearing tap leaves (`13..13` in the tapped row), and a caret has no handles to drag, so a
range after a caret is now a fresh selection: `Row` on row 004 seeded `0..3`, and `⇄ swap`, `→ char`,
`← char` went `0 -> 1 -> 0`.

**Chrome hides its handles while the page scrolls, and a grab before they fade back finds
nothing.** The eighth page of a `start` sweep grabbed where the handle belonged, announced nothing,
and scrolled the page back. The grab now waits for the toolbar to return, which took 150–250 ms,
and 150 ms more. After that, 36 pages and 30 pages ran without a miss.

**Every page of a sweep lands on a node of its own, and a cold one is asked again before the sweep
gives up on it.** `perform`'s caret wait (*On a cold Chromium 157 the second ask can be refused too*)
covers only a press's FIRST page. On the handset (2026-10-14, Chrome 154, Wikipedia) `⤓ end` from the
lead landed the END on 68 of a wrapped 88-character node that Chrome had not measured. The next page
logged `the moving handle cannot be located` and the sweep ended after one page. Where a page step's
locate fails on a Blink node, `warmThenRetry` now asks once more and locates again. When that ask is
refused too, it re-asks every 100 ms for up to 1 s first. It does this once per announcement and node
box, so the re-locate after a page's scroll gets its own try. Measured 2026-10-14 on the rig (Chrome 143
force-stopped before each run), a served page of six one-line rows and forty 340-character wrapped
paragraphs, long-press `alpha` on row 002, then `⤓ end`:

| run | before | after |
|---|---|---|
| `⤓ end`, cold | `Moved(17, 299)` after 2 pages (`the moving handle cannot be located`), 1 run on the old build and 3 on a first version that waited only when its own probe was refused | 24 and 28 pages to the last paragraph's end (`341`), 47-55 s; a third run stopped on page 25, on the swipe defect below |
| what answered | — | the second ask on 19 of 24, 20 of 28 and 14 of 25 pages; the wait on 0, 2 and 6, each answered after 100-200 ms |
| `⤓ end` with `force-refuse-character-rects` | not measured | `still refused after 1000ms`, then the old ending after 2 pages, the selection intact |
| a tap on `← char` mid-sweep, 2 runs | — | `stopped by a touch`, then `← char` `339 -> 338` in 1 gesture |
| controls: `⇟ page` ×3, `← char`, `→ char`, 2 runs; the debug target's `TextView` | as before | one band each, then one character each way; `19 -> 20 -> 19`, `19 -> 25`, `⇟ page` `25 -> 30` |

In two earlier runs, cut short by a tap, the re-locate after page 5's scroll was refused on a node
answered before it. That is why the key includes the box. That refusal did not come back after the
change, so the post-scroll wait has not fired on the rig. On page 25 of one run, the toolbar covered the
column away from the handle, and the swipe started in the handle's own column, 41 px below it. It
scrolled nothing and ended the sweep. That is fixed (*Even once it is back, the window list's toolbar
can be the previous page's*, above).

**The phone confirms it (2026-10-14, OnePlus 15, Chrome 154.0.8037.127, `en.wikipedia.org/wiki/Text_editor`).**
Chrome announced selections the old way (`seeded from a fresh selection`), so the extended-selection
trial was not active. Chrome was force-stopped before each run. Open the article at its top,
long-press `that` in the lead (`1..5` of a 15-character node), then `⤓ end`. In all 3 runs the first
page landed the END on 68 of the same wrapped node as the original report, and the sweep went on:

| run | page 1's cold node | result |
|---|---|---|
| 1 and 3 | `the END's caret was measured on the second ask — locating again` | 4 pages to the footer, `Moved(5, 12, crossedNode=true)` in 6.8-6.9 s and 8 gestures |
| 2 | `the platform will not measure the END's caret yet — asking again for up to 1000ms`, then `page warm: measured after 100ms` | the same 4 pages, 7.1 s |

No run logged `the moving handle cannot be located` or `still refused after 1000ms`. Pages 2 and 3
moved one band each (`scrolled 1701 of 1764`, `1792 of 1820`). The fourth fell short at the page's end
(`1463 of 1830 — the document's edge`), and the corner drag put the END on `0..12` of the footer's last
node. The screenshots showed the selection running through `Related articles` to the footer. The
post-scroll re-ask did not fire on the phone either.

**A stop touch also cuts the swipe short, which reads like the document's edge.** A tap on
`← char` 8 s into `end` left one scroll 140 px short, and the corner drag took the selection to
the bottom of the screen. Every press now clears a stop flag at its start. A touch on any direction
button sets it, and a page step checks it after its scroll, before it drags. After the change, a
tap 6 s into `start` ended with `stopped by a touch during the scroll` and the selection where the
last page had left it.

**A zero-length continuation that does NOT itself continue plays fine.** The old edge hold was
`continueStroke(moveTo(end), 0, holdMs, willContinue = false)`, and the 1200 ms hold reported
completed. It is a zero-length link that continues the chain that is refused (the held-pointer
entries above). The page scroll's stillness before the lift is exactly that final stroke.

### Line steps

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

### Text fields in a web page (`TextField`)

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

### Text fields by keys (`FieldKeys`)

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

## The no-INTERNET property

`spike/app/src/main/AndroidManifest.xml` declares **no permissions at all**, deliberately, from the
first build. Verify it on any built APK rather than trusting the manifest:

```powershell
& "$env:LOCALAPPDATA\Android\Sdk\build-tools\36.1.0\aapt2.exe" dump permissions <path-to.apk>
```

A package line with nothing under it is the pass condition for the spike. **The app's pass condition is the
package line and `uses-permission: name='android.permission.POST_NOTIFICATIONS'`, and nothing else**
(since 2026-10-30, for the optional notification; see *Run the app*). INTERNET above all must never appear.
That is the locally built APK. Play's copies of 0.1 to 0.4 also list `com.android.vending.CHECK_LICENSE`, with Play's
automatic protection on (2026-12-03, `play/README.md`), so read the App bundle explorer's list too. The
installer check is off since 2026-12-04, so the next bundle should list `POST_NOTIFICATIONS` alone; that is
not read yet.

## Toolchain

Nothing is installed system-wide; the Gradle wrapper supplies Gradle (pinned by SHA-256 in
`spike/gradle/wrapper/gradle-wrapper.properties`).

| | |
|---|---|
| JDK | Android Studio's JBR — `C:\Program Files\Android\Android Studio\jbr` (21.0.10). **Must be set as `JAVA_HOME`**; there is no JDK on `PATH`. |
| Android SDK | `%LOCALAPPDATA%\Android\Sdk` (already in `ANDROID_HOME`). Platform android-36.1, build-tools 36.1.0 / 37.0.0. |
| Gradle | 9.7.1 via the wrapper |
| AGP | 9.3.2 — **has built-in Kotlin support**, so `org.jetbrains.kotlin.android` must NOT be applied; adding it fails the build with an explicit error. |
| minSdk | **26** (Android 8.0), set by `continueStroke` and `refreshWithExtraData`. Everything newer is gated on `SDK_INT`: screen size and bar insets go through `Compat.kt`, which reads `WindowMetrics` from API 30 and the display and the framework's `status_bar_height` below it; the tile offer and the `POST_NOTIFICATIONS` request are API 33 only. The below-30 paths have run on the `api26` and `api30` rig profiles (*Old platforms*, under *The test rig*). |

`cmdline-tools` is **not** installed, so there is no `sdkmanager` / `avdmanager`. AVDs are managed
through Android Studio's Device Manager.

## The test rig

**Emulator first, handset last (owner, 2026-09-27).** A change is developed and proven on the rig
until it fully works there. The OnePlus 15 comes in only afterwards, as a confirmation pass on the
finished behaviour. So "needs the phone" is never a reason for an item to wait before the rig work
is done. Where the handset differs in a way that matters (560 dpi against the rig's 320), reproduce
that difference in an emulator profile first. The handset confirmation is its own short item,
waiting on the owner, minted when the rig work ends.

**`scripts\rig.ps1` is the whole loop in one command.** It boots this project's own emulator, builds,
installs, rebinds the accessibility service, launches the debug target, reports every rectangle the
app logged, and takes a screenshot:

```powershell
.\scripts\rig.ps1 go # the lot, cold; -NoBuild to skip Gradle
.\scripts\rig.ps1 press '→/char'
.\scripts\rig.ps1 log 40
```

`press` matches the label the pad logs (`⇥/word`, `→/char`, `⤓/end`), glyph first. A partial label
works only when it is unique, so `char` alone matches two buttons and `char/right` matches none.

**The pad's rectangles are per foreground app, and only a relayout logs new ones.** Measured
2026-09-24: over the debug target the button row sat at y 1360, and over Chrome it sat at y 1312.
Switching app logged nothing, so `press` aimed at the old row 48 px low and hit `⇟ page` instead of
`⇥ word`. After changing the foreground app, run `rig.ps1 pad`. It rebinds the service, so the pad
logs where it really is (the process survives, and so does the boundary set). Until 2026-10-13 it
rebound only when the log held no pad rectangles at all, so after the first run of a sitting it
rebound nothing: the rectangles stayed the last app's, and the side-zone verdict, which a rebind is
meant to clear, carried over from run to run. It rebinds every time now. Never clear logcat
before a `press`, because that also discards the rectangles it reads.

Each step is also an action of its own — `up`, `down`, `build`, `install`, `rebind`, `target`, `pad`,
`buttons`, `blocks`, `press`, `tap`, `shot`, `log`, `status`, `avd`.

**`install` does not build.** It installs whatever APK is on disk, so after an edit run `build`
first, or `go`. Two measurements on 2026-09-28 ran against the previous APK because of it, and read
as a fix that had not worked.

**`rebind` waits for the system, not a clock.** It removes the service, waits until
`dumpsys accessibility` no longer lists it under `Bound services`, re-adds it, and waits until it is listed again.
Only then does it read the enabled list back. If the device dropped the add, it adds once more after
3 s, and if that is dropped too it throws and names `pad.ps1 on`. The old fixed 400 ms gap was enough on
the rig, but on the OnePlus 15 (2026-10-12) the re-add did not stick, and `pad.ps1 on` straight after
put it back. Measured 2026-10-13 on the rig: a plain rebind took 1.5 s, and a drop forced right after the
rebind was caught and re-added (15 s).

**The phone's "drop" was the script's own bug, not the device.** On the phone the new rebind threw after two
adds 6 runs of 6, while a hand-written remove and re-add, 0.5 s or 4 s apart and polled every 250 ms for 8-12 s,
stuck every time. The phone also has Bitwarden enabled, and the rig has nothing else. `Get-EnabledServices`
returns its list comma-wrapped, so piped straight into `Where-Object` the whole array arrived as one object.
`$array -ne $ours` was then truthy, the array passed as a single element, and the join wrote the literal
`System.String[]`. With one service in the list the filter returns nothing, which is why the rig passed.
`Restore-ServiceBinding` now assigns the list before filtering it, and `Set-EnabledServices` flattens its
input and refuses to write a stringified array. What the phone did with the bad write is not known. Each
time, the list read back afterwards held only Bitwarden. After the fix (2026-10-14, OnePlus 15), three
`rig.ps1 rebind -Serial 3C15BN001Y900000` runs of three printed `Service rebound`, with Bitwarden left
alone. `pad.ps1 status` read ON after each one, and the pad logged its 12 button rectangles again. One
`rig.ps1 pad` did the same. The retry never fired.

**It exists because a measurement should not wait on a phone being unlocked.** Almost everything
measured here before it was measured on the owner's handset, which meant every run waited on a
device being awake, unlocked and parked on the right page; twice a session stalled outright on a
locked screen, which still lists the overlay window and still swallows every injected tap, so the
run looked broken when it was only asleep. It also replaces the same six adb calls retyped a dozen
times a sitting, each one a transcription away from a wrong conclusion.

**The serial is pinned, and that is the safety property.** There is no device auto-discovery in the
script at all: it talks to `emulator-5570` and refuses everything else unless a serial is passed
deliberately. See *Never touch* — a bare adb with several devices attached picks one for you, and
"picks one for you" is how a run lands in another project's suite.

**Drive by the rectangles the app logs, never by numbers read off a screenshot.** The pad logs where
each button landed (`pad button '<label>' at x,y WxH`) and the debug target logs where each text
block landed (`target '<name>' at x,y WxH len=N`), both in raw screen pixels at layout time; `press`
and `blocks` read those lines back. Computing a coordinate from a picture instead is how a tap once
missed the pad by 11 px, landed on the page, and was written down as "gestures pass through the
overlay" — which is the opposite of the truth and cost a whole round of measurement.

**Never read the app's log with `logcat -t`.** `-t <n>` takes the last *n* lines of the WHOLE buffer
before the tag filter is applied — so on a chatty guest the app's own lines fall out of the window
and the answer is empty rather than stale. Measured 2026-09-23: the pad's twelve rectangles sat in
`logcat -d` at 17:30:31 while `-s ASC:I -d -t 80` returned nothing at 17:31:08, and `buttons` printed
"(none logged)". The rig's `Get-Log` now reads the whole tagged buffer (`-s ASC:I -d`) and takes any
tail after the filter; re-checked the same day by flooding the guest with 3000 foreign lines, after
which `-t 80` found 0 pad lines and `buttons` still listed all twelve. An ad-hoc adb read by hand
falls into the same hole, so drop the `-t` there too.

**On the OnePlus 15, Play Protect's check of adb installs is off (owner, 2026-10-15).** With
`verifier_verify_adb_installs` at `1`, every `adb install` of a debug build raised "Send app for a security
check?", and the install waited until someone answered it. A dialog left open stalled a run on
2026-10-14. If the dialog appears again, read `adb shell settings get global verifier_verify_adb_installs`
and set it back to `0`. To restore the default, run `adb shell settings put global verifier_verify_adb_installs 1`.

**On the OnePlus 15, OxygenOS's logd can stop passing a long-lived process's `ASC` lines.** It sets
`persist.logd.flowctrl.on=1`, with a quota of 300 rows and 12 KB. On 2026-10-14 a service process that
had run for about 12 minutes logged nothing for a long-press, a `⇄ swap` and a press, while `log -t ASC`
from the shell went through and the same process's other tags still showed. `pad.ps1 off`, then
`am force-stop dev.mnaoumov.selectionpad`, then `pad.ps1 on` gave a fresh process, and that one logged normally.
The ring buffer there is 256 KiB, and `logcat -G 16M` raises it.

### The AVD

`asc_test`, console port **5570**, **720x1520 at 320 dpi with 2560 MB**, x86_64 on a Play-Store
system image. `.\scripts\rig.ps1 avd` says whether this machine has it and whether its shape still
matches; the image is ~8.7 GB and so lives outside the repo, but the recipe and the check do not.

Both numbers were paid for:

- **The size.** At the phone's own 1344x2992, with Chrome under a software renderer, the guest
 wedged three times in an hour and once took the whole VM down with it. 720x1520 is stable.
- **The port.** Nothing technical forces 5570. It is simply far enough from the 5554 that the first
 emulator on a machine takes that a serial typed from memory cannot reach another project's
 emulator.

**There is no `avdmanager` here and a hand-written `config.ini` boots to a hung QEMU** rather than to
an error, so the AVD is made by cloning a provisioned one: create any x86_64 AVD in Android Studio's
Device Manager, close Studio, copy its directory and `.ini` under `~/.android/avd` while skipping
`snapshots/` and the `*.img.qcow2` backing files, repoint `path` / `path.rel`, then set the shape
above plus `fastboot.forceColdBoot=yes`. `rig.ps1 avd` prints this recipe verbatim when the AVD is
missing, which is where it belongs — the reader who needs it is at a console, not in this file.

Cold boot is ~30 s headless on an unloaded machine (75 s was measured windowed, before the rig
stopped booting that way — below). **On a loaded one it is much worse, and adb goes with
it**: with several other projects' emulators and builds running, `adb devices` itself has been
measured taking over a minute, and an `adb install` that normally takes seconds does not return.
That is contention, not a broken rig — check what else is running before believing a hang.

**But a hang on an IDLE machine is the windowed GPU path, and `-no-window` is the way round it.**
Measured 2026-09-23 with nothing else running and 19 GB free: booted windowed, the guest answered
`getprop` and took a keyevent, then stopped dead during the first `adb install` — `adb devices` still
listed it while every `adb shell` timed out and the qemu process took **0 s of CPU over 12 s**. Taken
down and rebooted, it died again a minute later, this time with the process gone outright. The
emulator's own log names the cause both times:

```
Critical: Failed to load opengl32sw (The specified module could not be found.)
Warning: Software OpenGL failed. Falling back to system OpenGL.
detected a hanging thread 'QEMU2 main loop'. No response for 15024 ms
Showing crashdialog to get consent.
```

`-gpu swiftshader_indirect` alone does NOT help — it is the Qt UI window that needs `opengl32sw`, and
without a window nothing does. Launched as

```
emulator -avd asc_test -port 5570 -no-snapshot-save -no-boot-anim -no-window -gpu swiftshader_indirect -no-metrics
```

it booted in 30 s and then survived an install, four rebinds, six activity launches and about sixty
injected presses without a wobble. `screencap` works headless, so nothing the rig does is lost. The
crash dialog is the reason a wedge looks like a hang rather than a crash: the emulator is waiting for
consent nobody can give, on a window that is minimised. **`scripts\rig.ps1 up` boots with exactly
those flags now**, so the rig is headless by default; boot by hand only to look at the guest, and
expect the wedge above if you do.

**An idle emulator filled F: with one log line. `rig.ps1` now boots it with `RUST_LOG=error` and takes
it down when nobody uses it.** The emulator starts `netsimd`, and netsimd has a loop that, once its
hostapd socket closes, logs `wifi\stats.rs:121 - Frame error: ... needed length of 1 but got 0` with
no rate limit to `%TEMP%\netsimd\netsim_stderr.log`. On 2026-09-24 an emulator `up` had started at
06:01 had written **254 GB** of it by 11:34, and F: was at 0 bytes free. Nothing had used the guest
for hours. netsimd has no flag to quiet it. Its level is `RUST_LOG`, inherited from the emulator's
environment, which is how the Obsidian integration harness capped the same flood. Three parts:

- **The cap.** `Start-Rig` launches the emulator with `RUST_LOG=error`. Measured 2026-09-24: 10
  minutes of a rig session with a press a minute left the log at 585 B, with 0 Rust info/warn lines.
  The control, the same AVD booted by hand without it, wrote 33 in its first minute. netsimd is shared
  and reads its environment once, so an emulator that joins a netsimd another project started gets
  that one's level. `up` warns when it finds a netsimd already running.
- **The idle watchdog.** Every rig command stamps `build\rig\last-used`. `up` and `go` start one
  hidden `rig.ps1 watchdog` process (pid in `build\rig\watchdog.pid`). It runs `down` once the stamp is
  older than 60 minutes, and exits by itself when the emulator goes. `-IdleMinutes <n>` changes the limit,
  and `-IdleMinutes 0` switches the idle shutdown off (the watchdog still runs, to hold the emulator lock below). Adb run by hand does not stamp, so a long hand-driven sitting should
  touch the rig now and then (`rig.ps1 status`). Measured with `-IdleMinutes 2`: down after 2.1 min,
  netsimd gone, pid file removed.
- **An unattended session's emulator goes down when that session ends, not 60 minutes later.** On
  2026-10-23 a bulk item booted `asc_test` at 11:57 and ended at 12:04. The bulk runner then gave
  away the run slots the emulator was priced for, and the emulator plus two Gradle/Kotlin
  daemons held 5.5 GB until the watchdog's hour ran out at 13:03, on a machine at 99 % CPU. Now a
  heartbeat from a session with `CLAUDE_CODE_SESSION_ATTENDED=0` also records its `CLAUDE_JOB_DIR`.
  The watchdog takes the emulator down at its next minute once that job's `state.json` reads `done`,
  `failed` or `stopped`, or the job directory is gone, so every way a session ends is covered. For a
  session that dies before its state turns terminal, the idle limit after an unattended heartbeat is
  15 min. The watchdog runs hidden, so it writes what it did to `build\rig\watchdog.log`. Measured
  2026-10-23 with a fake job directory: down 46 s after its state turned `done`, and 62 s after the
  directory was deleted, while `working` kept it up. An attended heartbeat records no job, and the
  emulator stayed up. The 15 min cap has not been waited out.
- **The build daemons idle out after 15 min too.** `gradle.properties` sets
  `org.gradle.daemon.idletimeout=900000` (Gradle's default is 3 h), and the daemon logs
  `idleTimeout=900000`. `kotlin.compiler.execution.strategy=in-process` compiles Kotlin inside the
  Gradle daemon, so there is no Kotlin daemon beside it: after a `compileDebugKotlin --rerun` the
  only JVM was the Gradle daemon. `down` does not run `gradlew --stop`, because that stops every
  daemon of this Gradle version on the machine, other projects' builds included.
- **`down` stops netsimd too**, but only when no emulator running an AVD is left on the machine,
  because the Obsidian suites' emulators share it. netsimd can outlive its emulator: in the incident,
  qemu restarted it at 11:37 after it was killed, with no `RUST_LOG`. Killing a guest leaves a short-lived
  `emulator -kill <pid> -sleep 20` helper behind, so the helper is not counted as an emulator.

**The rig takes the machine-wide emulator lock before it boots, and refuses to boot while anyone else
holds it.** Two emulators at once is what wedges a guest, and on 2026-11-09 `asc_test` ran for 22 min
beside another project's emulator. The lock is the named mutex `Local\mn-task-bulk-android-emulator-in-use`,
which the bulk task runner gives an item that boots an emulator, and its note
`F:\tmp\claude\mn-task-bulk\android-emulator-in-use.json` names the holder. A mutex belongs to the
thread that took it, and `up` exits once the guest is up, so the watchdog takes and holds it, because
the watchdog lives exactly as long as the emulator. `-IdleMinutes 0` now starts a watchdog that only
holds the lock. `up` waits for the watchdog's answer in `build\rig\emulator-lock.json` before the boot.
When another holder has the lock, `up` throws with that holder's item, project, pid and start time, and
nothing boots. When the note names the item in `MN_TASK_ITEM`, the runner already holds the lock for
this very session, and the boot goes ahead under it. `down` stops the watchdog, which hands the mutex
on as abandoned, and clears the note. `status` shows the lock. Measured 2026-11-11 while the runner held
it for another project's release item: `up` refused in about 1 s, booted nothing, and the watchdog
exited by itself. A watchdog started with `MN_TASK_ITEM` set to that holder's item logged `already held
for this item` and stayed to watch.

**`up` waits up to 120 s for the watchdog's answer, a retry waits on a live watchdog, and a watchdog
`up` gives up on is stopped (2026-12-06).** With the bulk runner at 12 slots, the watchdog's hidden
pwsh took about 25 s to start, and `up` gave up after 20 s ("gave no answer about the emulator lock").
The watchdog then took the lock a moment later and held it with nothing booted. A retry that same
second found it alive with no answer written yet and read that as a foreign holder "that left no note",
and the lock was free again only when the watchdog noticed, a minute later, that no emulator ran. Now
`$LockWaitSeconds` is 120. An `up` that finds this AVD's watchdog alive with no answer waits for its
answer, as a fresh one does. An `up` that still gets no answer stops that watchdog (`Stop-Watchdog`,
which `down` uses too), so it cannot take the lock afterwards, and the next `up` starts a fresh one.
Measured 2026-12-06 with fake watchdogs (a hidden pwsh that writes the answer after a delay): an answer
after a 4 s delay was accepted, and so was one an earlier `up`'s live watchdog gave while a retry waited. A
held answer was taken at once, a refusal threw, and a 3 s limit stopped the watchdog and removed its pid
file. Each fake pwsh took 8-45 s to start on that loaded machine. A live `up` the same day had its watchdog
take the lock about 20 s in. The guest then did not finish booting within 240 s, and the watchdog took it
down and let go of the lock.

**`rig.ps1 install-apk <file>` installs another app's package, a split bundle included.** APKMirror's
`.apkm` (and SAI's `.apks`, `.xapk`) is a zip of APKs, which `adb install` refuses with
`INSTALL_PARSE_FAILED`, even saved under a `.apk` name (2026-12-06, the free Moon+ Reader). The command
looks inside the file. A zip with `AndroidManifest.xml` at its root is a plain APK. A zip of APKs is
extracted to `build\rig\apk-<name>\`, and its splits go in with `adb install-multiple -r`, leaving out
the `split_config.<abi>.apk` files for an ABI the guest's `ro.product.cpu.abilist` does not list. An
encrypted `.apkm`, APKMirror's older format, holds neither and is refused. It needs the APKMirror Installer app instead.
The choice of splits was checked with `adb` mocked, against the real 34-split Moon+ Reader `.apkm`. It
kept 32 and dropped `armeabi_v7a` and `x86`. A live install has not run yet. The hub's hand install of the
same bundle with `install-multiple` succeeded.

### The handset profile

**`-RigProfile handset` is a second AVD with the OnePlus 15's density**, for the one thing the rig
cannot show: every dp the app aims by is 3.5 px there against 2 px on the rig. It is `asc_handset`
on `emulator-5572`, **1272x2772 at 560 dpi with 4096 MB**. That is the phone's own screen, so Chrome's
and the pad's dp layouts have the phone's shape too, not only its density. Every action takes the
flag (`rig.ps1 go -RigProfile handset`, `press '→/char' -RigProfile handset`), and its watchdog and
heartbeat files are its own, so the two emulators can run side by side. `rig.ps1 avd -RigProfile
handset` prints the recipe, which is the rig's with the shape above. It was cloned from `asc_test`,
skipping the `*.qcow2` overlays, so its userdata starts fresh and Chrome's first run has to be
clicked through once, with the service off, as on the rig.

The rig's note that the phone's full size wedged the guest predates headless boots. Headless, this
profile booted in ~40 s and ran three measurement sittings. Two things were different from the rig:

- **Right after the first boot the guest is busy**, dexopting GMS for about a minute. The first press
  sitting ran into it: Chrome's task was closed under the press and the target activity came to the
  front. Wait a minute after the first `go` before measuring.
- **4 GB is tight.** `top` showed 0.4 GB free and swap in use while idle. Nothing was killed after the
  first minute, but a Chrome that vanishes mid-press on this profile is the memory before it is the app.

### The tablet profiles

**`-RigProfile tablet7` and `-RigProfile tablet10` exist only for the Play listing's tablet
screenshots**: `asc_tablet7` on `emulator-5574` (1080x1920 at 280 dpi, sw617 dp) and `asc_tablet10`
on `emulator-5576` (1440x2560 at 320 dpi, sw720 dp), both 9:16 because Play takes no other tablet
ratio. They were cloned from `asc_test` the way `handset` was, and run 2 vCPUs. `play/README.md` has
the shapes, the capture script and the steps. **Their first boot needs an idle machine.** Under a
bulk session's budget (2 host cores at Idle priority) a 4-vCPU `tablet7` stayed `offline` for 15
minutes. With 2 vCPUs it reached `sys.boot_completed` after 19 minutes, and then `system_server`
stayed in "isn't responding" for 40 more at a guest load average of 25 (2026-11-16).

### Old platforms (API 26, API 30 and API 35)

**`-RigProfile api26` and `-RigProfile api30` exist to check the `minSdk` 26 build on old Android**:
`asc_api26` on `emulator-5578` and `asc_api30` on `emulator-5580`, both in the rig's shape (720x1520
at 320 dpi, 2560 MB). They run the `google_apis` x86_64 images, because API 26 has no x86_64 Play
Store image. With no `sdkmanager` here, each image was fetched by hand: the archive URLs are in
`https://dl.google.com/android/repository/sys-img/google_apis/sys-img2-3.xml`
(`x86_64-26_r16.zip`, `x86_64-30_r16.zip`), and each zip unpacks to `x86_64\` under
`%LOCALAPPDATA%\Android\Sdk\system-images\android-<n>\google_apis\`. The AVDs are `asc_test`'s
`config.ini` alone, with the target, sysdir and tags changed; a fresh userdata is made from the
image at the first boot. `rig.ps1 avd -RigProfile api26` prints the recipe. Both booted headless in
under a minute on a busy machine (2026-11-27, every host core at 100 %).

**`-RigProfile api35` (`asc_api35` on `emulator-5582`) is the newest platform below 36.1**, made the same way from
`x86_64-35_r09.zip` (2026-12-06). It is where a Chromium 158 page selection is hidden from the service with no debug
marker (*A real platform below 36.1 confirms the probe*, above). Its WebView is set to the Chromium snapshot's
`SystemWebView.apk` (`com.android.webview`, a valid provider slot on that image) with
`adb shell cmd webviewupdate set-webview-implementation com.android.webview`, and the snapshot's
`SystemWebViewShell.apk` opens served pages. Chromium skips its first run with
`adb shell "echo 'chrome --disable-fre --no-first-run' > /data/local/tmp/chrome-command-line"` and
`am set-debug-app --persistent org.chromium.chrome`. Two things cost a sitting there. `am start -S` on the debug pages
kills the app process, and the service with it, so open them with `--activity-clear-task` after `rig.ps1 pad`. And a
"Selection Pad isn't responding" dialog for an earlier ANR came back over the page after "Wait", taking the
long-press, until `adb shell settings put global hide_error_dialogs 1`.

Measured 2026-11-27, the debug build of this branch, with the `rig` profile run alongside as the
control (it behaved exactly as before on both targets):

| check | API 26 (8.0) | API 30 (11) |
|---|---|---|
| the debug target's `TextView`, from `bravo`: `→ char` ×2, `← char` ×2, `⇥ word`, `⇤ word`, `⇄ swap`, `← char`, `→ char`, `⇟ page`, `← char` | `11 -> 12 -> 13 -> 12 -> 11`, `11 -> 19 -> 11`, the START `6 -> 5 -> 6`, `⇟ page` `11 -> 30`, `30 -> 29`; every press exact | the same, every press exact |
| Chrome's address bar (an `EditText`), `alpha bravo charlie delta`: `→ char`, `← char`, `⇥ word`, `⇤ word`, `⇄ swap`, `← char`, `→ char` | `19 -> 20 -> 19`, `19 -> 25 -> 19`, the START `6 -> 5 -> 6` | the same |
| Chrome page text, the served one-line rows | **blind**: Chrome 69 announces a long-press on `bravo` as `0..0` from the `<p>`'s `View` (`srcLen=28`), so every press says the pad cannot see a selection | Chrome 83: `23 -> 24 -> 23 -> 22`, `⇥ word` `22 -> 23 -> 28`, the START `18 -> 17 -> 18`, `⇟ page` one band, then one character each way |
| a WebView app | **blind**, the same as Chrome: the image's WebView shell is engine 69 | not run: the image has no WebView shell |
| the docked pad's frame, against the bars | after the fix below: bottom `[0,1104][720,1424]` against a navigation bar from y 1424; top `[0,48][720,368]` under a 48 px status bar | bottom ends at 1424 against a bar from 1424; top at y 48 |
| the notification switch | posted with no permission prompt; its button closed and showed the pad | the same |
| the tile | added by hand (`settings put secure sysui_qs_tiles 'custom(dev.mnaoumov.selectionpad/.PadTileService),...'`); `tile: added to the panel`, and a tap showed and closed the pad | the same; the switch logged `no add request below API 33` and showed the add-it-by-hand toast |

Three defects showed up there, and all three are fixed:

- **Below API 30 the bottom-docked pad sat one navigation bar too high.** An overlay window is laid
  out in a frame that already ends at the bar's top, whatever its flags, so the explicit offset was
  paid twice: `[0,1008][720,1328]` against a bar from 1424. `FLAG_LAYOUT_NO_LIMITS` did not move it.
  `Pad.navigationBarHeight` is now 0 below API 30. The top is not like that: y 48 was right there.
- **A connect on an already-dead connection crashed the process.** The rig's rebind takes the
  service off and puts it back within a second, and API 26 connected the old instance first:
  `addView` threw `BadTokenException` and took the process, and with it the live connection.
  API 26 then did not bind the service again until a reboot. `Pad.show` now catches it and logs
  `pad: could not add the window`.
- **The notification switch's hint promised a permission prompt** that no Android below 13 shows.
  It now reads the shorter `notification_hint_off_no_prompt` there.

`rig.ps1`'s rebind also could not see the service bind or unbind below API 30, because
`dumpsys accessibility` has no `Bound services:` line there. It reads the user state's own
`services:{...}` instead.

**An old image's Chrome is the browser, not the app, so the API 26 page-text result above is not the
pad's: page text works on Android 8 with the last Chromium that runs there.** Chrome 69 (2018) is what
the API 26 image ships, and Play cannot update it without a signed-in account. Chromium 138 is the last
with `default_min_sdk_version = 26` (139 has 29, read in `build/config/android/config.gni` at each release
tag). Its branch point is position 1465706: `AndroidDesktop_x64/1465706/chrome-android-desktop.zip` in the
`chromium-browser-snapshots` bucket. That zip's `ChromePublic.apk` (`org.chromium.chrome`, minSdk 26,
x86_64) installs on both old profiles, and its `SystemWebViewShell.apk` installs on `api30`
(the `api26` image has its own shell with another signature). Both stay installed on those AVDs.

Measured 2026-12-03, the served one-line rows, the pad docked at the bottom, three-button navigation
(Chromium on API 26 force-stopped before each run):

| check | API 26, Chromium 138 | API 30, WebView 83 (the debug `WebViewTargetActivity` and the shell) | API 30, Chromium 138 |
|---|---|---|---|
| END `→ char`, `← char`, `⇥ word` from `bravo` | `23 -> 24 -> 23 -> 28` | the same, in both apps | the same |
| START after `⇄ swap`, `← char`, `→ char` | `18 -> 17 -> 18` | the same (debug page) | the same |
| `⇟ page`, then `← char` | one band each, 2 pages, then `23 -> 22 -> 23` | one band each in the shell, then `28 -> 27 -> 28`; the debug page cannot scroll and went to its end | one band, then `28 -> 27` |
| `↓ line`, `↑ line` | column 23 kept, 3 steps | column 23 kept (debug page) | not run |
| a row change and a word grow in a wrapped paragraph, and a step into the next block | `22 -> 23 -> 22 -> 31`; `17 -> 1 -> 2 -> 3` | not run | not run |
| `⤓ end`, then `← char`, `→ char` | `28 -> 27 -> 28` after the fix below | `28 -> 27 -> 28` (shell) | not run |
| `⤒ start` on the START | row 001's `0`, then `0 -> 1 -> 0` | not run | not run |

Two defects showed up, and both are fixed:

- **The bottom gesture zone started one navigation bar too high on API 26** (y 1328 against a bar from
  1424), so after `⤓ end` a `← char` ended `InGestureBar` with the handle plainly reachable.
  `screenHeight()` read `resources.displayMetrics`, which leaves the bar out there (1424 of 1520), and
  `systemBottomInset` then took it off again. Both sizes now come from `Compat.screenBounds`.
- **API 26's window list can leave the pad out between presses.** After `⤓ end`, presses on a handle under
  the pad and an `AtDocumentEdge` one, `⇞ page` read its band as `160..1424`, not cut at the pad, on every
  such press (4). `padBounds` now falls back to the pad's own view (`Pad.screenBounds`), and the band read
  `160..1104`, 2 runs of 2.

The control on API 37 (Chrome 145 and the debug target) did not change: `23 -> 24 -> 23 -> 28`, `⇟ page`,
`⤓ end`, and `19 -> 20 -> 19 -> 25`. One defect seen there is not about old Android: a START page drag that
crosses the anchor onto a row's first caret ends `HandleLost`, on API 26 and 37 alike. It is tracked on its own.

### The debug target

`app/src/debug/.../TargetActivity.kt` — three selectable blocks with **known offsets**, so an
expected result is a number rather than a guess, and it cannot reach a release build. Its blocks
must stay `WRAP_CONTENT`: left at `MATCH_PARENT` a 30-character node reported itself 1208 px wide,
every derived handle landed hundreds of pixels right of the real one, and every press failed — which
read exactly like a gesture problem and was a fixture problem.

**It logs its block rectangles on every RESUME, not on creation.** `am start` on an activity already
in the task stack resumes it without running `onCreate`, and while the rectangles were logged there,
`rig.ps1 target` answered `(none logged)` for a target plainly on screen, after the app had merely
been sent behind Chrome — and blamed the APK. Measured 2026-09-24 both ways: resumed (the same
`ActivityRecord` before and after) and force-stopped first, three blocks each time. `Start-Target`
also polls for them for up to 15 s rather than sleeping 2 s, because on a guest booted seconds
earlier the launch splash alone outlasted the sleep. **So `(none logged)` has had three causes** —
`logcat -t` windowing (above), a resume on an APK older than this, and a fixed sleep on a cold guest
— and knowing one of them is exactly what hides the other two.

**What it cannot express: a node crossing.** Each block is one `TextView`, so it is one accessibility
node, and a selection never leaves the view it started in. Anything about a grow carrying the moving
edge into the next node needs a target with an inline node tree.

### A newer Chrome on the guest

The image's Chrome is 143, and Play cannot update it without a signed-in account. A current Chromium
installs beside it as `org.chromium.chrome`. Get `AndroidDesktop_x64/<rev>/chrome-android-desktop.zip`
from the `chromium-browser-snapshots` bucket (`LAST_CHANGE` names the newest revision; ~500 MB), then
`adb install -r` its `apks/ChromePublic.apk`, which runs on the x86_64 guest. Click through its first run
with the service off, as for Chrome, and open pages with `-p org.chromium.chrome`.

### A multi-node target on the guest, with no network

This AVD has Chrome (`com.android.chrome`) and the guest has no usable network, which sounds like the
end of it. It is not: **`chrome://terms` is refused, and Chrome's own `ERR_INVALID_URL` page is three
adjacent inline nodes on one paragraph** — local, offline, identical every time, and reported
individually by `uiautomator dump` once the service is bound:

```
[48,731][258,767] "The webpage at " (15 chars)
[256,731][466,767] "chrome://terms/" (15 chars)
[48,731][584,863] " might be temporarily down or..." (wraps)
```

Two practical notes for driving it:

- **Chrome's first run cannot be clicked through while the pad is up.** The pad's window covers the
 bottom of the screen, which is exactly where the sign-in and notification prompts put their buttons,
 and it swallows every injected tap there. Empty
 `settings put secure enabled_accessibility_services '""'` first, finish the first run, then
 `rig.ps1 rebind`.
- **Aim by the node tree, not by the screenshot**, the same discipline the app's own logged rectangles
 buy elsewhere: `uiautomator dump` gives each inline node's bounds, and the character pitch across a
 node whose box hugs its text is `width / text.length`. `chrome://` URLs are rejected from an intent,
 so the address is typed — `input tap` the omnibox, `input text`, `keyevent 66`.

**The same page is also the WRAPPED target**, which matters because no `TextView` in the debug target
can be one: its third node, `" might be temporarily down or it may have moved permanently to a new web
address."`, is 81 characters over three lines at `[48,731][584,863]`. Long-press its third line at about
`(300, 845)` and the selection lands at offsets 65..68. `chrome://version` gives several more — the
`useragent` row is 110 characters over eight lines — and the two pages together are how the
character-rect priming above was measured.

**A page of your own is served from the host, not typed as a `data:` URL.** An `am start` of a
`data:` URI is refused ("unable to resolve Intent"), and one typed into the omnibox with `input text`
came back as a Google search twice (2026-09-24). What works: a PowerShell `HttpListener` on
`http://127.0.0.1:<port>/` on the host, `adb -s emulator-5570 reverse tcp:<port> tcp:<port>`, and an
`am start -a android.intent.action.VIEW -d http://127.0.0.1:<port>/page.html -p com.android.chrome`.
The guest has no network, but a reversed port is not network. **Keep the text away from the top of
the page** unless the toolbar is what you are measuring: a selection near the top gets its floating
toolbar BELOW it, on top of the handle, and the pad then aims at the handle's bare band.

**Force-stop Chrome between runs of that measurement.** Inline text boxes, once loaded for a node,
stay loaded, so a second run against a warm Chrome is answered honestly on the FIRST ask and proves
nothing: `adb shell am force-stop com.android.chrome` is what makes the measurement mean anything.

## Build

**The app** (repo root):

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat:app:assembleDebug
# -> app\build\outputs\apk\debug\app-debug.apk
```

**The spike** (its own build):

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
Push-Location spike
.\gradlew.bat:app:assembleDebug
Pop-Location
# -> spike\app\build\outputs\apk\debug\app-debug.apk
```

Both produce `app-debug.apk` from a `:app` module, so **check which directory you are in** before
installing — the two APKs have different application ids (`dev.mnaoumov.selectionpad` and
`dev.mnaoumov.asc.spike`) and can be installed side by side.

**The release bundle** is `:app:bundleRelease`, signed with the Play upload key when four
`ascUpload*` Gradle properties (or `ASC_UPLOAD_*` environment variables) name it, and unsigned when
none do. The key and its passwords never enter the repo, which is public; `play/README.md` has the
names, the `keytool` line and the upload order. A partial configuration fails the build by design,
because a bundle signed with nothing is refused by Play loudly while one half-configured is a
mistake that should not reach the Console.

Measured 2026-09-23 with a throwaway key: `apksigner verify` reads the release APK as signed by it,
`jarsigner -verify` accepts the `.aab`, and `aapt2 dump permissions` on the release APK prints the
package line and nothing else — the zero-permission property held for the build that ships, not
only the debug one. (Since 2026-10-30 it lists `POST_NOTIFICATIONS` as well.)

**Nothing in `play/` is generated except the two PNGs**, which `play/graphics/render.ps1` renders
from their SVGs with a headless Chrome and `.gitignore` keeps out. The launcher icon's vector and
`play/graphics/icon.svg` share one geometry and have to be changed together.

## Run the app

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat phone # builds, installs on the phone, turns the pad on
.\scripts\pad.ps1 off # on | status
```

**`.\gradlew phone` is the whole phone loop.** It builds the debug APK, installs it with
`adb -s <serial> install -r`, and writes the pad's service into the enabled list, taking it off and
putting it back when it is already there, so a reinstall rebinds. It does NOT use `installDebug`,
which installs on every attached device, emulators included. The serial is `-Pserial=` or
`ANDROID_SERIAL` when given, and otherwise the one attached device that is not an emulator. It calls
the adb on `PATH` before the SDK's: on 2026-10-30 the SDK's 37.0.0 restarted the server that the
PATH's 37.0.1 had started, and the phone was gone from `adb devices` for minutes after it. Measured
on the rig the same day with `-Pserial=emulator-5570`: the install and the enable, a second run that
rebound the service, and the refusal with only an emulator attached. On the OnePlus 15 on 2026-11-02, the debug build of `3ff57a4` installed and the service rebound with Bitwarden preserved. Its saved hidden state was respected; the floating accessibility button then showed the pad. On 2026-11-07 (the debug build of `ca3989c`) two consecutive runs were measured. The first took 12.7 s and kept the pad hidden, as saved. The second, run with the pad showing, took 3.6 s: the new process logged `service connected (pad was visible, DOCKED, locked=false)` and `lock: showing the pad`, so the pad came back after the rebind. Bitwarden stayed in `enabled_accessibility_services` after both.

`scripts\pad.ps1` is the by-hand switch. It **edits the enabled-services list in place** rather than
saving and restoring it, so anything else you rely on (a password manager's autofill service) is
preserved and a second run is a no-op. It also picks the **physical device** and ignores emulators,
per *Never touch* below.

**An `adb install` of the current build gets the service switch in Settings, so ECM does not block
it.** Measured 2026-11-11 on the OnePlus 15 in the owner's own user (user 0), with a debug build
(`versionCode` 2) installed by `adb install`: `installerPackageName=null`,
`initiatingPackageName=com.android.shell`. With the service taken out of
`enabled_accessibility_services`, Settings > Accessibility > Downloaded apps listed `Selection Pad — Off ›`.
Its page showed a **Selection Pad** switch above **Shortcut** and **App info**. A tap on it brought up
Android's own "Allow "Selection Pad" to have full control of your device?" sheet, with **Deny** and
**Allow**, and no "Restricted setting" dialog. **Allow** turned the switch on, put the service back in
the enabled list after Bitwarden, and the service connected (`lifecycle.log`: `service: created`,
`service connected`). A secondary user made for the review video showed the same earlier that day.
`appops get dev.mnaoumov.selectionpad ACCESS_RESTRICTED_SETTINGS` read `default` before and after, and
its `rejectTime` was stamped at the tap, so the platform consulted the op and let the switch through
anyway. In the same list `RustDesk Input` was drawn greyed out, which is what a restricted entry looks
like, so the guard exists on this ROM and simply does not apply to this install.

**The switch was missing until 2026-11-07, and the cause was `flagRequestAccessibilityButton`, not ECM.**
From 2026-09-03 the row's page offered only **Shortcut** and **App info**: `uiautomator dump` found one
`Switch` (`com.android.settings:id/switch_layout`), and it belonged to the Shortcut row. That was read
as ECM keying on install provenance. But a service that targets API 30+ and requests the accessibility
button gets the `INVISIBLE_TOGGLE` fragment type, whose page has no switch (*The system's accessibility
button does NOT toggle the pad*), and since the flag was removed the switch is there. So Play is no
longer forced on this app by Settings. It is still the distribution route and what a reviewer runs.
How a user's own sideload, an APK opened from a file manager, is treated was not measured: that install
has a package-installer session as its source, not the shell.

A further wrinkle worth knowing: a service enabled with `settings put` **runs**, but that Settings
row still reads `Off`. So the list is not a reliable indicator of what is actually running — check
`settings get secure enabled_accessibility_services`, or just look for the pad.

The launcher entry (**Selection Pad**) shows the Play-required disclosure, which ends in a real choice:
agree, which opens Accessibility settings, or **No thanks**, which closes the screen and leaves the
service off (both checked on the rig 2026-09-23). On the phone the settings link leads to the service's switch (2026-11-11, above).

**The full disclosure is the consent step only, not every visit (owner, 2026-11-11).** Play asks for it
before the access is granted, so the launcher opens on it until the user agrees, which records
`PadSettings.consentGiven`, or the service is already on (`Disclosure.screen`). After that it opens on
its normal screen (title **Selection Pad**), whose **Accessibility disclosure** button shows the same
text in a dialog. With consent and the service off, a row says so and opens Accessibility settings
(the switched-off row takes its place once the service has run). The text was cut to fit one screen,
and with no pad on screen the launcher keeps no clearance for it, so the consent step does not
scroll. The fit line says so: `disclosure fit (consent step): ... content 1245 px in a 1361 px
viewport (scrolls=false)` on the rig on 2026-11-12, after `pm clear` with the service off. `I
understand` then logged `launcher: consent recorded`, and Back from Settings logged `showing the normal
screen` with the off row. With the service enabled, the normal screen showed again, with the link above
**Privacy policy**. The dialog itself was not opened on the rig: the guest's system server restarted
under the machine's load before the tap, and the emulator then died. To see the consent step again,
clear the app's storage with the service off.

**The phone confirms all three (2026-11-15, OnePlus 15, a debug build carrying `5bc4e99`, so the consent
step and the dialog's step-aside).** With the service off and `pm clear`, the launcher logged `showing the consent step` and
`disclosure fit (consent step): ... content 1862 px in a 2575 px viewport (scrolls=false)`, and the
screenshot showed the whole text and its three buttons on one screen. That is in portrait. In landscape the
same step logged `content 1614 px in a 1075 px viewport (scrolls=true)`: no text of that length fits a
1272 px tall window, so the one-screen fit is a portrait property. `I understand` logged `launcher: consent
recorded` and opened `AccessibilitySettingsActivity`. Back logged `showing the normal screen`, titled
**Selection Pad**, with the "Selection Pad is off" row and its `Open Accessibility settings` button. With
the service on, **Accessibility disclosure** logged `launcher: showing the disclosure on request` and
`aside: hiding the pad for the disclosure dialog`, and the dialog showed the full text with OK clear. OK
logged `aside: done with the disclosure dialog` and `lock: showing the pad`. One defect showed on the way: when
the service connects while the normal screen is in front, the screen does not add the docked pad's clearance
until it resumes again, so its last buttons stay under the pad and cannot be scrolled out.

**The screen now follows the pad while it is in front (2026-11-16).** The clearance was applied only in
`onResume`, so **Show the pad**, the tile, the notification, a service connect, `⇅` and `–` all left the
screen padded for the pad as it was before (on the phone, `content 2602 px in a 2575 px viewport` with the pad
docked). `MainActivity.applyContentEdges` now re-pads from the live `onToggled` hook too, and `Pad`'s relayout
(edge flip, minimise) calls that hook. It logs `launcher: content padded <top> px at the top, <bottom> px at the
bottom` when the padding changes. Measured on the OnePlus 15 with the debug build of `82a13d8`, the launcher
in front throughout and no resume between steps: **Show the pad** from a hidden pad, then two swipes, left all
five last buttons clear above the docked pad. `⇅` moved the clearance to the top, and the title sat below the
pad. `pad.ps1 off` then `on`, which is the service-connect trigger, kept the buttons clear. `–` left them clear
beside the `▲ pad` handle. The rig could not run it: under a guest load average of 20-47, SystemUI never
dropped its keyguard, so the pad stayed hidden as locked. The phone's logcat had been flow-controlled
(*The test rig*), so the evidence here is the screenshots, not the log line.

**The pad steps aside while the disclosure dialog is up (2026-11-15).** On the OnePlus 15 the docked
pad drew over the dialog's last line and its OK button, so the dialog could be closed only with Back.
`MainActivity.showDisclosure` now calls `stepAside("the disclosure dialog")` before showing it and
`comeBack()` from its dismiss listener, so OK, Back, a tap outside and the screen ending all bring the
pad back (`onDestroy` dismisses a dialog still up). Like the add-tile and share-sheet step-asides, it
never writes `padVisible`. Measured 2026-11-15 on the rig, the pad docked at the bottom, consent given:
a tap on **Accessibility disclosure** logged `aside: hiding the pad for the disclosure dialog`, and the
screenshot showed the whole text and OK clear, with no pad. OK, Back and a tap outside each logged
`aside: done with the disclosure dialog`, then `lock: showing the pad`, and the pad was docked again.
The share sheet's step-aside was unchanged.

**The phone confirms it (2026-11-15, OnePlus 15, the debug build of `5bc4e99`).** With the pad docked at
the bottom and consent given, the normal screen was scrolled so **Accessibility disclosure** sat above the
pad, and a tap on it logged `aside: hiding the pad for the disclosure dialog`. The screenshot showed the
whole text down to "...stops it completely." with OK clear, and no pad on screen. OK, Back and a tap below
the dialog each logged `aside: done with the disclosure dialog`, then `lock: showing the pad`, and the pad
was docked again.

**The normal screen opens with a how-to above the switches (2026-12-02), because two of three closed testers
could not tell what the buttons did.** It says to long-press a word in another app, what each button group
does, and that the pad's top-left corner says what to do next. It stays open until **Got it**
(`PadSettings.guideDismissed`), and then **How to use the pad** opens it again. Below Android 36.1 it also
warns, before the first failure, that a Chromium browser can hide the selection, with a button to
`FlagHelpActivity`. That button names the default browser when its flags page is in `BrowserFlags`, else
the first installed one that is (`BrowserFlags.forLauncher`), so it never names Firefox, which has no such
flag. The launcher logs `how-to fit: ...`, whose "clear of the pad" figure uses the 240 dp clearance, not the
pad's real 160 dp. Measured 2026-12-02 at 360 dp: on the rig (API 37, so no browser hint) the how-to and its
**Got it** ended at y 1060, above the pad at 1152, with no scrolling. On `api30` the text and **Steps for
Chrome** ended just above the pad, and **Got it** came clear with a short scroll. A tap on **Steps for
Chrome** opened the steps with the pad aside. **Got it** logged `the how-to is put away`, and **How to
use the pad** logged `the how-to is open`.

**The phone confirms the how-to and the status lines (2026-12-29, OnePlus 15, Android 37, Chrome 159, a debug build of
`ff9a9c4`).** The how-to and **Got it** end at about y 1712, clear of the docked pad (y 2180) with no scrolling. **Got it** put it away, it
stayed away after `run-as ... kill -9`, and **How to use the pad** opened it again. The browser hint did not show, as it must not
from Android 36.1. In Chrome every status line fitted whole beside the header's buttons: `moved 5 characters forward`,
`moving the start`, `moved into the next piece of text`, `moved one character — this word's edge isn't known yet` and, with
`force-no-announcements`, `Chrome keeps its selection to itself — drag its own handles by hand`, each in 1 to 3 lines.

**Every status line is in `PadStatus`, and each one says what happened or what to do next, never only that
something is wrong (2026-12-02).** A tester read every line as an error. `PadStatusTest` fails a line
that says `lost`, `can't see`, `won't`, `couldn't` or `block`. A fresh pad reads `long-press text, then use the
buttons` instead of `Selection Pad`, and a move reads `moved 7 characters forward` instead of
`moved 12 → 19`. The offsets are still in the log. Status texts quoted in measurements before that date are
the old wording.
**A `Privacy policy` button sits under those two (2026-11-09)**, because Play's privacy-policy form says the policy must be linked "on your store listing and within your app". It opens `play/privacy-policy.md` on GitHub with a VIEW intent, so the app still asks for no INTERNET permission (`aapt2 dump permissions` on the debug build listed only `POST_NOTIFICATIONS`). Where no app can open links, a toast shows the URL. Measured on the rig on 2026-11-10: on the launcher screen, scrolled so the button sat at y 168..264, a tap logged `START u0 {act=android.intent.action.VIEW dat=https://github.com/...} ... from uid 10232 (dev.mnaoumov.selectionpad)`. Chrome's `IntentDispatcher` handed it to `ChromeTabbedActivity`, which became the top resumed activity with `capturedLink=https://github.com/mnaoumov/selection-pad-android/blob/main/play/privacy-policy.md`, and the omnibox read `github.com/mnao…`. **The phone confirms it (2026-11-11, OnePlus 15, the Play internal-test build, `versionCode` 1).** With the launcher screen scrolled so the button sat at about y 1241, clear of the docked pad, a tap logged `START u0 {act=android.intent.action.VIEW dat=https://github.com/... cmp=com.android.chrome/com.google.android.apps.chrome.IntentDispatcher} ... from uid 10585 (dev.mnaoumov.selectionpad)` with `capturedLink=https://github.com/mnaoumov/selection-pad-android/blob/main/play/privacy-policy.md`. `ChromeTabbedActivity` took the focus, and the screenshot showed the file loaded in GitHub's Preview tab, under the heading `Selection Pad — Privacy Policy`. Back returned the focus to `MainActivity`.

**Every screen is edge to edge, because the app targets API 36, so each one pads itself clear of the
bars (`SystemBars`).** On the OnePlus 15 (2026-10-30) the disclosure opened with its title and first
lines behind the framework action bar. That bar no longer pushes content down, and nothing scrolled the
lines back out. On the `handset` profile the bar was at y 135..228 and the title at 96..199. Both
activities now drop the action bar, because the disclosure has its own title. Each one pads its
`ScrollView` by `systemBars | displayCutout`, and a `ScrollView` clips to its padding, so no line is
drawn under a bar mid-scroll either. The launcher logs the check on every resume, as
`disclosure fit: first line at y 180 against a top bar of 84 (clear=true), last view at y 1848
scrolled to the end, in a 2772 px window with a bottom bar of 84 (clear=true)` on the `handset`
profile. Read that line rather than a screenshot. The status-bar icons follow the theme's day or night
mode, because the bar now sits on the window's own background.

**The phone confirms it (2026-11-09, OnePlus 15, the debug build of `3ab6340`).** The launcher logged
`disclosure fit: first line at y 237 against a top bar of 141 (clear=true), last view at y 1876
scrolled to the end, in a 2772 px window with a bottom bar of 56 (clear=true)`. The screenshot at the
top showed "Before you turn this on" as the first thing below the status bar, with no app bar. Mid-scroll,
the text was cut off at the status bar's bottom edge, and none of it was drawn under the bar. At the end,
the last button (`How to do this on my phone`) ended at about y 1860. The 240 dp kept clear for the docked
pad left about 860 px of empty background between it and the gesture bar. The app logged nothing until a
fresh process was started (`pad.ps1 off`, `am force-stop`, `pad.ps1 on`). That is the OxygenOS logd
flow-control gotcha under *The test rig*.

The pad appears as soon as the service connects. Its buttons take **real injected input** —
`adb shell input tap <x> <y>` — which is the right way to test them: the service's own
`dispatchGesture` is a different input path, and O1 was careful about that distinction.

**A tap steps once; holding a direction button arms a run that starts when the finger LIFTS, and any
touch stops it.** Nothing is dispatched while a finger is on the glass, and that is forced rather
than chosen (the held-pointer fix): a real touch ends the target app's tracking of a held pointer, so stepping on
`ACTION_DOWN` started a chain that the button's own `ACTION_UP` cancelled about 100 ms later, every
single press. The stop gesture costs nothing to implement for the same reason — the touch would end
the run's tracking regardless.

The run is still chained off completion rather than driven by a timer. A press is a closed loop, so a
fixed-interval repeat would queue steps faster than they finish and the surplus would vanish on the
`busy` guard; the next step starts when the previous one *ends*, which self-paces for free.

A run stops on the first step that does not move the selection. That is a **safety** rule, and it
matters more now that no finger is resting on a button to act as the brake: a failed step failed by
dragging where no handle was, and a drag that misses lands on the page, which on a link navigates.

**The ▤ menu button covers the target app's selection toolbar.** It cannot be suppressed — it is
Chrome's own `PopupWindow`, put up by its `ActionMode`, and no accessibility API can stop another
app drawing — so the pad paints an overlay over its bounds instead. Three things this had to get
right, each measured:

- **`FLAG_LAYOUT_IN_SCREEN` on the mask window.** Without it `LayoutParams.x/y` are measured inside
 the content area while the bounds from the accessibility window list are raw screen pixels, so the
 cover landed exactly one status bar (141 px) low — blanking the body text under the toolbar and
 leaving the toolbar itself in plain sight. It reads as a z-order problem and is not one: the
 toolbar is at layer 21000, this overlay at 631000.
- **Never refresh it mid-press.** The app takes its toolbar down for the duration of any handle drag
 and puts it back after, so following it during a press added and removed an overlay window six
 times inside one step; that press took 3.6 s, spent ten gestures and moved nothing.
- **Do not believe the first disappearance.** Same reason — hiding on the first `null` made the mask
 strobe once per gesture. It lingers ~700 ms before coming down.

**The mask says whose it is (2026-12-02), because two closed testers took a blank box in the theme's colour for a
rendering bug.** It is a rounded box in the pad's blue that reads `copy menu hidden by Selection Pad` / `▤ shows it`,
and the label shrinks from 12 to 7 sp to fit a narrow toolbar. It is opaque on purpose: the toolbar under it is opaque
too, so a translucent box would show the toolbar's buttons behind the label and never the page. The button reads
`▤ on` or `▤ off` over `copy menu`, because a bare `menu` read as the pad's own. Measured 2026-12-02 on the rig with
`menuMasked=true`, on the debug target and on Chrome 145 over a served page: the box sat on the toolbar with the label
whole, also with the guest in dark mode. `→ char`, `← char` moved one character each, and on Chrome `⇥ word` went
`23 -> 28`. The box followed each step. The button showed the app's toolbar again, and its caption kept its size. The
floating pad's header fits the longer caption. The narrowest toolbar seen was 402 px (201 dp), so the 7 sp end of the
label is not measured.
On the phone (2026-12-29) the box showed its whole label over Chrome's 1056 px toolbar, and `▤` brought the toolbar back.
**When Chrome puts the toolbar under the docked pad, the box draws over the pad's own header** (after a `⇟ page`, toolbar at about
y 2150..2300, pad from y 2180): the status line and most of `▤ copy menu`, `⚙ app`, `⇅` and `–` are hidden. The buttons still
take taps, because the box is not touchable. That is open, tracked on its own.
The mask is `FLAG_NOT_TOUCHABLE`, deliberately: the toolbar sits right beside the selection, which is
where the handles are, and a touchable overlay there would eat the service's own gestures. So the
hidden toolbar is still pressable blind — masking hides it without disabling it.

**Closing the pad hides the overlay and leaves the service connected**, on purpose. The `✕` at the
right of the status line hides the pad and nothing more. It was written while the Accessibility
switch was missing (above), when `disableSelf` would have stranded the user behind it, needing
`scripts\pad.ps1 on` to get back. The switch is there now, but turning the service off is still the
user's act in Settings, and a pad that comes back with one tap is the better close. Instead the service stays alive with no overlay, and **Show the
pad** on the launcher screen puts it back — a direct call through
`AscAccessibilityService.showPad`, which works because the activity and the service share one
process.

**The pad can get out of the way without closing (owner, 2026-10-30): flip it to the top, minimise
it, or float it.** On the phone the docked pad covered the bottom of every screen, and closing it was
the only way to reach what was under it. The header now carries `⇅` (docked only; its caption says
where the pad will go, `to top` or `to bottom`) and `–` (`min`), beside `▤` and `✕`. A minimised pad is
one small button, `▲ pad` at the bottom-right corner, `▼ pad` at the top-right, or `▣ pad` where a
floating pad was dragged, and a tap grows it back. That button is the whole window, so every touch
beside it reaches the app: on the `handset` profile the window list read
`touchableRegion=SkRegion((964,2520,1272,2688))` and nothing else. The edge and the minimised state are
stored with the rest (`PadSettings.dockEdge`, `minimised`) and survived an `install` and a rebind. The
geometry is `PadPlacement`, unit-tested. Three things were measured on the `handset` profile on
2026-10-30:

- **A docked pad at the top clears the status bar**, as the bottom one clears the navigation bar.
  In the original rig measurement, y 0 put its header at y 16, under the 84 px bar; the explicit
  offset put its window at y 84 and the `▼ pad` handle at (964, 84). On the OnePlus 15 on
  2026-11-02, WindowManager also fitted the window below the 141 px bar, so that same explicit
  y 141 put both pad and handle at y 282. Docked windows now request `FLAG_LAYOUT_IN_SCREEN`,
  `setFitInsetsTypes(0)` and `LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS`: the status/cutout and navigation
  offsets are applied once, by the pad, from the physical screen edges. This applies to the full
  pad and minimised handle. On the OnePlus 15 (2026-11-10, the Play internal-test build) the
  top-docked window read `frame=[0,141][1272,677]` and the `▼ pad` handle `[964,141][1272,309]`,
  both just under the 141 px status bar. At the bottom the pad read `[0,2180][1272,2716]` and the
  `▲ pad` handle `[964,2548][1272,2716]`, each ending at the 56 px navigation inset. The `handset`
  profile (84 px status bar, 84 px navigation bar) gives the same once on each edge (2026-11-11):
  the top-docked pad `[0,84][1272,620]` and its `▼ pad` handle `[964,84][1272,252]`, the bottom pad
  `[0,2152][1272,2688]` and its `▲ pad` handle `[964,2520][1272,2688]`. One reading, taken while
  SystemUI's not-responding dialog was still up after a cold boot, had the bottom pad at
  `[0,2236][1272,2772]`, under the navigation bar, until a rebind. **The bar's inset is not
  fixed while the guest is still settling, so a docked pad follows it (`Pad.refitDock`).** On a cold
  boot of the `handset` profile (2026-11-11) the service connected 25 s in with `locked=true`, showed
  the pad at the unlock with the correct offset, and then, for the next 5 minutes, while the Pixel
  Launcher sat in an ANR, `WindowMetrics` reported the navigation-bar inset as 84 and 0 in turn, about
  every 10-30 s. While it read 0 no gesture handle was drawn at all (the screenshot shows the pad on
  the screen's bottom edge and nothing below it), so the system really had no bar then. The offset was
  read once at layout, so the pad kept whichever value it was built with. Now `refitDock` re-reads it
  on every `TYPE_WINDOWS_CHANGED`, from the root's `OnApplyWindowInsetsListener` (used only as a
  trigger, since its values carry no bar insets, as the comment in `layoutFor` says), and 0.5, 2 and
  10 s after the pad is shown. It moves the window only when the offset changed, and logs
  `pad: docked offset 0 -> 84 (insets applied)`. In that boot it fired 16 times in 5 minutes, every
  one from the insets listener, and the frame followed each change (`[0,2152][1272,2688]` and
  `[0,2236][1272,2772]` in turn). An inset of 0 at the moment of a boot-time connect was not seen,
  because the keyguard keeps the pad hidden until the unlock. **The phone keeps the docked pad clear
  of the bars across a reboot (2026-11-11, OnePlus 15, a debug build carrying `b3b0085`).** With the pad
  shown and docked at the bottom, `adb reboot`, then the owner's PIN unlock: the service connected
  (`pad was visible, DOCKED, locked=false`) and the pad window read `[0,2180][1272,2716]` straight
  after the unlock and 20 s later, ending at the 56 px navigation inset. Docked at the top and rebooted
  again, it read `[0,141][1272,677]` at the unlock and 20 s later, just under the 141 px status bar.
  The phone's insets did not move after either boot, so `refitDock` had nothing to correct there, and
  its `docked offset` line could not be read: the `ASC` logcat was silent after the reboot (the logd
  flow-control gotcha under *The test rig*). The rig's boot is still the only place it has fired.
- **The header buttons are only as wide as their captions, but at least 48 dp.** Four `Button`s at
  their default 88 dp minimum took 308 px each, so the status line was a 40 px column, its text wrapped
  a letter a line, and the pad grew to half the screen.
- **A press works with the pad at the top:** `→ char` from `charlie` went `19 -> 20` in 5 gestures, the
  `TextView` word-snap cost recorded above. `contentBand` already cuts a pad off whichever edge it is on,
  and `clearThePadFor` checks wherever the pad is, so nothing in the driver changed.

The launcher screen keeps its 240 dp clearance at the edge the docked pad is on: with the pad at the
top, `disclosure fit` read `first line at y 1020` (84 + 96 + 840). Auto-dodge, where the pad moves by
itself when the selection is under it, was considered and not built: it moves the pad from under the
user's finger unasked. The phone's 2026-11-02 pass confirmed the header, minimise/restore,
floating handle and restart persistence, and found the doubled top inset above. The 2026-11-10 pass
(Chrome on `en.wikipedia.org/wiki/Text_editor`, the old announcement in effect) confirmed the rest.
With the pad at the top, `→ char` from `interactive` went `15 -> 16` in 1 gesture and 0.71 s. With the
pad minimised at the bottom, a long-press at (258, 2618) on the caption's `Editors`, inside the area the
full pad covered, selected that word in Chrome, and a tap on `▲ pad` expanded the pad again.

**The Play build cannot be overwritten by a debug install.** Once the phone has the Play internal-test
build, `.\gradlew phone` fails with `INSTALL_FAILED_UPDATE_INCOMPATIBLE`, because the signatures differ.
Measure against the Play build. It is not debuggable, so `run-as` and the debug marker files do not work
there, but the `ASC` log does. Uninstalling it to get a debug build onto the phone would throw away the
owner's Play install (`installerPackageName=com.android.vending`), which is the install a reviewer runs,
so leave that call to the owner.

**So a phone check installs the debug build BESIDE the Play one: `.\gradlew :app:assembleDebug -PidSuffix=.dev`** (or
`.\gradlew phone -PidSuffix=.dev`), which builds it as `dev.mnaoumov.selectionpad.dev`. It is debuggable, so `run-as` and the
marker files work. Three things to do with it (measured 2026-12-29, OnePlus 15):

- Class names keep the plain package, so the components are `dev.mnaoumov.selectionpad.dev/dev.mnaoumov.selectionpad.AscAccessibilityService`
  and `.../dev.mnaoumov.selectionpad.MainActivity`. `pad.ps1` and `rig.ps1` know only the plain id.
- Take the Play service out of `enabled_accessibility_services` for the sitting, so two pads never run at once. Its first launcher
  open shows the add-tile dialog: answer **Don't add tile**.
- At the end uninstall it, then put the Play service back in the list. The Play pad came back hidden, as it was saved.

Check `mCurrentFocus` before every injected tap, because it is the owner's phone and another app can come to the front.

**The header's `⚙ app` opens the launcher screen, where the settings are (owner, 2026-10-31).** Until then
that screen was reachable only from the launcher icon. The service starts `MainActivity` with
`FLAG_ACTIVITY_NEW_TASK or FLAG_ACTIVITY_CLEAR_TASK`, because a bound accessibility service is exempt from the
background-activity-launch limits. The pad stays as it is, because that screen keeps 240 dp clear at the
docked pad's edge. `CLEAR_TASK` is needed because `NEW_TASK` alone brought the app's existing task forward and
pushed the screen on top of it. Measured on the rig on 2026-11-01, `⚙ app` pressed over Chrome opened the
screen on top of the debug target left in the app's task, and Back then went to that target, not to Chrome.
With `CLEAR_TASK`, 3 runs of 3 opened a fresh `MainActivity` in its own task, and Back returned to Chrome with
the pad still docked. The flag also destroys the debug target, because it lives in the app's own task, so a
selection there does not survive the trip. **Chrome clears its own selection when it goes to the background**,
so after Back the pad says `select some text first`. A fresh long-press then stepped `22 -> 23 -> 22`, 1
gesture each. The header still fits on the rig's 720 px: `⚙ app` is a 96 px button at x 320, and the status
line keeps x 16..210. The floating pad's header carries it too.

**The phone confirms it (2026-11-11, OnePlus 15, the Play internal-test build, `versionCode` 1, Chrome on
`en.wikipedia.org/wiki/Text_editor`, the old announcement in effect).** The docked header showed `▤ menu on`,
`⚙ app`, `⇅ to top`, `– min` and `✕` on one row, with `Selection Pad` readable beside them. In 3 runs of 3,
`⚙ app` pressed over Chrome logged `pad: opening the app`, and `MainActivity` took the focus with no toast,
so OxygenOS lets the accessibility service start it. Back returned the focus to Chrome, with the pad still
docked. A fresh long-press on `interactive` then seeded `4..15`, and `→ char` and `← char` went `15 -> 16 -> 15`,
1 gesture each, 0.56-0.72 s.

**A Quick Settings tile toggles the pad from the notification panel (`PadTileService`).** It is
active while the pad shows and inactive while it is closed. A tap with the service off opens the
launcher screen, so the tile is never `STATE_UNAVAILABLE`, because SystemUI delivers no tap on an
unavailable tile. The tile reads `AscAccessibilityService.padShowing()` when the panel opens, and the
service calls `TileService.requestListeningState` on connect, unbind, `✕`, **Show the pad** and the
notification, so a closed panel never shows a stale state. The manifest's
`BIND_QUICK_SETTINGS_TILE` guards the bind and is not requested, so `aapt2 dump permissions` does not
list it. Only the user can put a tile in the panel. So the launcher screen asks
SystemUI to offer it (`StatusBarManager.requestAddTileService`) by itself once, the first time it
opens after the service has connected (`PadSettings.tileOffered`).

**After that, the launcher has ONE switch for the tile, and it is checked only while the tile is in
the panel (owner, 2026-10-31).** On the phone it used to be an on/off button that only enabled or
disabled the component, next to a separate Add button. Turning it back on never put the tile back, so
it looked as if Add had stopped working. A new tile also lands at the END of the panel, on its last page.
Whether the tile is in the panel is known only to the tile. So `PadTileService` records it in
`PadSettings.tileInPanel`: true from `onTileAdded` and from `onStartListening` (SystemUI binds only a
tile that is in the panel, which also covers one added before this tracking), and false from
`onTileRemoved`. The switch shows `PadTileService.inPanel`, which is that flag with the component
enabled. Off disables the component and leaves it disabled. On enables it again, then asks SystemUI to
add the tile, and the switch turns on only when the answer is added (2) or already added (1). On an
added answer the toast says the tile is on the last page and how to drag it. Both toggles on that
screen are platform `Switch` rows. Each one is driven by its click and then set to the real state. (A third,
the accessibility button's switch, is gone: see the accessibility-button entry below.) Measured 2026-11-01 on the rig: `remove-tile` logged `tile: removed from the panel`,
the switch read off, a tap showed SystemUI's dialog, `Add tile` answered 2 with `tile: added to the
panel`, and the switch read on. Off put `PadTileService` under `disabledComponents`. On again showed the
dialog. `Don't add tile` answered 0 and left the switch off, and the next try answered 1. **Stock SystemUI
keeps a disabled tile's spec in `sysui_qs_tiles`**, so on the rig the re-enabled tile was back in its old
place before the dialog. On the phone OxygenOS removes it (`OplusTileControllerImpl removeTile`). So the
rig cannot show the phone's off-then-on, which then has to answer 2. **Disabling or enabling
that component rebinds the accessibility service** (the package-changed broadcast), so the switch
costs a reconnect, and the pad's stored state carries over. Measured 2026-10-30 on the rig: the tile
closed and showed the pad (`tile: closed the pad`, `tile: showed the pad`), read inactive after `✕`
and active after **Show the pad**. With the service off, a tap opened `MainActivity`. The add request
answered 1 (already added), then 2 (added) through SystemUI's dialog after `cmd statusbar remove-tile`.
The switch put `PadTileService` under `disabledComponents` and the tile left the panel. Drive it with
`adb shell cmd statusbar add-tile|click-tile|remove-tile dev.mnaoumov.selectionpad/.PadTileService`.

**To put the tile back after an uninstall, run `.\scripts\pad.ps1 tile`, not `add-tile`.** An uninstall
drops the tile from the panel, and `install -r` (the phone loop) keeps it. On OxygenOS `add-tile` puts it
at position 7 of 26, straight after the fixed `wifi`, `cell`, `innerFake_*` and `ringermode` slots, so it
shows FIRST among the owner's tiles. The owner keeps it last. OxygenOS keeps the panel order in
`settings secure oplus_sysui_qs_tiles`. AOSP's `sysui_qs_tiles` is stale there, and it did not list the
tile while the panel showed it. A `settings put` of `oplus_sysui_qs_tiles` does not reach a running
SystemUI: on 2026-11-11 the key read last while the owner still saw the tile first, until SystemUI next
started. `cmd statusbar set-tiles <list>` does reach it. SystemUI applies the whole list live and saves
it to the key itself. `pad.ps1 tile` reads the list (`oplus_sysui_qs_tiles`, else `sysui_qs_tiles`),
takes the tile out, appends it, `set-tiles` the result and reads it back. Measured 2026-11-12 on the
OnePlus 15. The in-memory order is the `tileConfigs` of `UserQSTileAndConfig(userId=0` in `dumpsys
activity service com.android.systemui/.SystemUIService`. A `set-tiles` that moved the tile one slot
earlier showed there at once. Then:

| state before | `pad.ps1 tile` |
|---|---|
| already last | `already last of 26`, nothing written |
| `remove-tile` (an uninstall's state) | `now last of 26 (was not in the panel)` |
| `add-tile` | `now last of 26 (was 7 of 26)`; the in-memory order ends `screenrecord`, then the tile |

The owner's list afterwards was byte for byte the one before. The rig's stock path (`sysui_qs_tiles`) was
not run in this sitting. The app's own `requestAddTileService` dialog appends on the phone (the
2026-11-09 pass). **OxygenOS's Quick Settings has no edit (pencil) icon (owner, 2026-11-11):** a tile is
moved by pressing and holding it, then dragging it. The app's tile toasts say both.

**The phone confirms it (2026-11-09, OnePlus 15, the debug build of `c58d36f`).** The tile was in the
panel from an earlier pass, in the last slot of the second page. OxygenOS does not list it in
`sysui_qs_tiles`, so look at the panel, not at that setting. The app logged nothing until a fresh process
was started (the logd flow-control gotcha under *The test rig*):

| step | result |
|---|---|
| a tap on the tile, pad hidden, then again | `tile: showed the pad`, the tile drawn active; then `tile: closed the pad`, the tile inactive |
| the tile shows the pad, the pad's `✕` closes it, the panel reopened | the tile inactive (`padVisible=false`) |
| **Show the pad** on the launcher screen, the panel reopened | the tile active |
| `pad.ps1 off`, then a tap on the tile | `tile: the service is off — opening the launcher screen`, and `MainActivity` came to the front; `pad.ps1 on` bound it again |
| the **Quick Settings tile** switch off | `tile: component disabled`, `PadTileService` under `disabledComponents`, the tile gone from the panel; the rebind it causes left the service bound |
| the switch on again | `tile: component enabled`, then SystemUI's "Selection Pad wants to add the following tile" dialog; `Add tile` answered `tile: add request answered 2`, the switch read on and the tile was back in the panel's last slot, drawn active |

**The pad steps aside while that dialog is up, because it covered the dialog's buttons.** The
accessibility overlay draws above SystemUI's dialogs. In that phone pass, `Don't add tile` and `Add tile`
sat under the docked pad, so neither could be tapped until the pad's `–` minimised it. Now `offerTile`
calls `AscAccessibilityService.stepAside` before `requestAddTileService` and `comeBack` in its result
callback. `stepAside` hides the window through `LockGate` (`aside`), the same way a lock does. It never
writes `padVisible`, so a pad the user closed stays closed, and the tile and the notification still show
the user's wish. SystemUI answers whenever its dialog goes away, whether by either button, Back or a tap
outside. So the 10 min net (`ASIDE_TIMEOUT_MS`) is only for a SystemUI that never answers. A 2 min net
fired on the rig with the dialog still up, and that would have put the pad back over it. **Show the pad**
and the tile end a step-aside at once. Measured 2026-11-10 on the rig, the pad docked at the bottom and
the tile removed (`cmd statusbar remove-tile`), with the dialog brought up by the launcher's first-open
offer (`tileOffered` false). The log read `aside: hiding the pad for the add-tile dialog`. 30 s later the
window list had `ComponentSystemUIDialog` and no pad window, and the screenshot showed both buttons
clear. `Don't add tile` answered 0, and `Add tile` answered 2 in another run. Each time the log read
`aside: done with the add-tile dialog`, then `lock: showing the pad`, and the pad was back.

**The phone confirms it (2026-11-11, OnePlus 15, the Play internal-test build, `versionCode` 1).** The pad
was docked at the bottom and showing, the tile was taken out with `cmd statusbar remove-tile`, and the
launcher's **Quick Settings tile** switch was turned on:

| answer | result |
|---|---|
| `Don't add tile` | `aside: hiding the pad for the add-tile dialog`. The screenshot showed SystemUI's dialog over the bottom of the screen, with both buttons clear and no pad. Then `aside: done with the add-tile dialog`, `lock: showing the pad`, `tile: add request answered 0`, and the pad was docked again |
| `Add tile` | the same hide, then `done`, `showing the pad`, `answered 2`, `tile: added to the panel` |
| `✕` first, the tile removed, then `Add tile` | no `hiding` line, because there was nothing on screen to hide. Then `done`, `answered 2`, `added to the panel`, with no `showing the pad`. The pad stayed closed |

That pass also showed that after `remove-tile` the switch kept reading on until the launcher screen
resumed again, because it was refreshed on resume and nothing else. A tap on it then would have
disabled the component instead of offering the tile. Now `PadTileService` calls the screen's live hook
(`AscAccessibilityService.onToggled`) whenever `onTileAdded`, `onTileRemoved` or `onStartListening`
changes `tileInPanel`. It calls only the hook, not `refreshToggles`, because the tile refresh in that
would ask SystemUI to bind the tile again. Measured 2026-11-11 on the rig, with the launcher screen in
front the whole time: `remove-tile` logged `tile: removed from the panel`, then the screen's refresh
26-176 ms later, and the switch read off. `add-tile` then turned it back on the same way. **The phone
confirms it (2026-11-11, OnePlus 15, the debug build of `b92fa96`, installed after the Play build was
uninstalled).** `MainActivity` stayed the top resumed activity throughout. `add-tile` showed no dialog,
and the switch read on. `remove-tile` turned the switch off at once, with nobody touching the phone, and a
second `add-tile` turned it on again. That re-add put the tile FIRST among the panel's tiles, not last. The
`tile:` log lines could not be read there, because OxygenOS's logd dropped the app's logcat (*The test
rig*) and the ring file does not keep them, so the evidence is the switch as seen on screen. **A guest that has just cold-booted on a loaded machine can ignore `cmd statusbar`
entirely:** with a load average of 30-70 and SystemUI restarting, `remove-tile` and `set-tiles` left
`sysui_qs_tiles` unchanged for 10 minutes, and worked on a later boot.

**The pad also steps aside while Settings is the foreground app (2026-11-11).** On the OnePlus 15, with the
Play build, switching the service off in Settings → Accessibility → Selection Pad brings up OxygenOS's
"Turn off Selection Pad?" sheet, with `Keep on` and `Turn off` at about y 2450-2610. That was inside the
docked pad (y 2186-2716), so neither button could be tapped until the pad was minimised. The dialog
belongs to Settings itself. Settings is the user's own app, not a page to select text in, so the pad
leaves the whole package alone rather than guessing which of its windows is a dialog
(`LockGate.settingsAside`, `SETTINGS_PACKAGES` = `com.android.settings`). On every `TYPE_WINDOWS_CHANGED`
and `TYPE_WINDOW_STATE_CHANGED`, `updateSettingsInFront` reads the package of the topmost
`TYPE_APPLICATION` window. That window can have no tree while it animates in, and skipping it would read the
window under it, so the check then looks again every 300 ms, up to 10 times. Right after a connect the
window list can be empty, and then `rootInActiveWindow` answers, so a connect inside Settings does not flash
the pad. Like the lock and the add-tile step-aside, it never writes `padVisible`. **The tile and the
notification still win:** a toggle while the pad is stepped aside SHOWS it over Settings (`shownOverSettings`),
and it stays until Settings leaves the front. Measured 2026-11-11 on the rig:

| step | result |
|---|---|
| Accessibility settings opened, then Home | `aside: Settings came to the front`, `aside: hiding the pad while Settings is in front`; `aside: Settings left the front`, `lock: showing the pad` |
| the service's page, `Use Selection Pad` switched off | stock Android's "Turn off Selection Pad?" dialog with `Keep on` and `Turn off` clear (the rig centres it, at y 685..945); `Keep on` left the service enabled |
| the tile tapped inside Settings, 2 runs | `tile: showed the pad`, and the pad stayed through 6 s of window events in Settings; Home, then Settings again, hid it again |
| a rebind with Settings in front | `service connected`, then `aside: Settings came to the front`, with no `showing the pad` before it |
| control: Home, the debug target, `→ char` from `bravo` | the pad back, `11 -> 12` |

**The phone confirms it (2026-11-11, OnePlus 15, a debug build at `versionCode` 2, in a secondary
Android user made for the review video).** With the pad docked and showing, the launcher's **I understand**
opened Accessibility settings, and the log read `aside: Settings came to the front` and `aside: hiding
the pad while Settings is in front`. The switch was turned off there, and OxygenOS's "Turn off Selection
Pad?" sheet came up with `Keep on` and `Turn off` clear, with no pad over them. `Turn off` switched the
service off. Earlier in the same take, turning the service on in Settings logged `Settings came to the
front`, and Home logged `Settings left the front`, with the pad shown on the home screen.

**An ongoing notification shows or closes the pad from the notification list, and it is OFF by
default (owner, 2026-10-30), because it is the app's only permission (`PadNotification`).** The
manifest declares `POST_NOTIFICATIONS`, so Play lists it, but nothing asks for it until the user
turns on the launcher's `Notification` switch. With the permission held, the tap turns it on. Without it,
the tap asks, and a refusal leaves the switch off with a hint (`PadSettings.notificationDenied`).
After a second refusal Android refuses without a dialog, so from then on the tap opens the app's
notification settings (`shouldShowRequestPermissionRationale` false with the flag set). The
notification is low importance, silent, ongoing and `VISIBILITY_SECRET`, because the pad never shows
on the lock screen. It reads `Pad shown|hidden`. A tap on its body, and its first action,
`Close the pad|Show the pad`, both go through an unexported `PadNotificationReceiver` that calls
`togglePad()`. Its second action, `Settings`, opens the app. The body used to open the app, and the owner's
phone test (2026-11-04) found that wrong: a tap should only show or close the pad. The wiring is
`PadNotification.wiring`, unit-tested. Measured 2026-11-04 on the rig: a tap on the body text logged
`notification: closed the pad`, then `showed the pad`. The app did not come to the front, and the text
turned `Pad hidden`, then `Pad shown`. `Settings` brought `MainActivity` to the front. While the service is not
running (`uiautomator events`), the body and `What to do` were both `startActivity` intents.
It shows the same wish as the tile (`padShowing()`), and every place that refreshes the tile now
calls `refreshToggles`, which refreshes both. It is posted only while the service runs and the
switch is on and notifications are allowed (`PadNotification.content`), so an unbind cancels it.
Since Android 14 the user can swipe an ongoing notification away; the next change of the pad posts
it again. Measured 2026-10-30 on the rig: two refusals, then the third tap opened
`AppNotificationSettingsActivity`; allowed there, the tap turned it on and it posted `Pad shown`,
importance LOW, `vis=SECRET`, one action. In the shade its `Close the pad` closed the pad and turned
into `Show the pad`, which showed it. The pad's `✕`, **Show the pad** and the tile each moved it in
step. A lock kept `Pad shown` while the pad hid, the switch off and the service off each cancelled it,
and a rebind posted it again. `pm revoke` cancelled it, and the launcher then said the switch is on
but notifications are blocked. The accessibility overlay draws above the expanded shade on the rig,
so the docked pad covers the bottom of the notification list while it is open.

**The phone confirms it (2026-11-11, OnePlus 15, the Play internal-test build, `versionCode` 1).** The
measurements were taken on the Play build, because a debug install cannot replace it. `POST_NOTIFICATIONS`
had never been asked for:

| check | result |
|---|---|
| opening the app | no permission dialog |
| `Notification` off, tap; `Don't allow` twice; third tap | the system dialog each of the first two times, the switch left off with the hint; the third tap opened `com.oplus.notificationmanager/.AppNotificationSettingsActivity` |
| allowed there, then the switch | `notification: switch on`, a record with `importance=2` (Silent), `ONGOING_EVENT`, `vis=SECRET`, channel `pad`, and actions `Show the pad` / `Close the pad` and `Settings` |
| its toggle button, a tap on the body, `Settings` | toggled the pad both ways and the text followed. The body tap left the launcher in front, and `Settings` opened `MainActivity` |
| **Show the pad**, the pad's `✕`, `cmd statusbar click-tile` | `Pad shown` / `Pad hidden` in step each time |
| lock with the pad shown, then the owner's unlock | `SCREEN_ON -> locked=true`: no pad and no Selection Pad notification on the lock screen, and the record still read `Pad shown`. At the unlock the log read `USER_PRESENT -> locked=false` and `showing the pad`, and the pad window was back |
| the service taken out of the enabled list, then put back | the record cancelled, then `Pad shown` posted again |
| the switch off | `notification: switch off`, and the record was gone at once |

**A `uiautomator dump` moves the launcher screen's layout under the next tap.** The dump unbinds the
service, so the not-running row appears (659 px on the phone), and the dump's bounds include it. When the
service binds again, about 1 s later, the row goes and every view below it moves up. On the phone a tap
aimed at the `Notification` switch from those bounds landed on **Open battery optimization settings**.
Take a screenshot after the rebind and aim from that.

**The system's accessibility button does NOT toggle the pad, and the service must never request it.** With
`flagRequestAccessibilityButton` in `accessibility_service_config.xml` (2026-10-30 to 2026-11-07), the owner
found on the OnePlus 15 (2026-11-04) that the floating button was forced on, and that closing it left the pad
unusable: neither the tile nor the notification brought it back. The framework source on this machine says
why (`%LOCALAPPDATA%\Android\Sdk\sources\android-36.1\com\android\internal\accessibility\util\`).
`AccessibilityUtils.getAccessibilityServiceFragmentType` gives a service that targets API 30+ and requests the
button the `INVISIBLE_TOGGLE` type, which `ShortcutUtils.updateInvisibleToggleAccessibilityServiceEnableState`
calls an "Always-On" service: it is turned on when any shortcut names it and OFF when none does. So removing
the floating button (or the Settings shortcut) switched the whole service off, and Settings had no switch to
turn it back on. The same type is why Settings showed only Shortcut and App info for it, which was read as
ECM until 2026-11-11 (*Run the app*). A
`settings put` of the targets bypasses that path, which is why the 2026-11-02 phone pass, which restored the
targets that way, saw both services stay enabled. The flag cannot be set at runtime either: for API 30+
`setServiceInfo` keeps its static value (`REQUEST_ACCESSIBILITY_BUTTON_CHANGE`; a runtime switch logged
`requested=true` on the rig while `dumpsys accessibility` read `requestA11yBtn=false`). So the button cannot
toggle the pad without that coupling, and the flag is gone. `ServiceConfigTest` fails if it comes back. The
tile and the notification are the ways to show or hide the pad from outside the app.

Without the flag, a shortcut the user assigns still turns the whole service off and on, and a service turned off
that way has to be turned back on in Settings. So the launcher's `Accessibility button` switch is gone. In its place, a warning shows only while
`ButtonShortcut.assigned` finds the service in one of the three target keys, with a button that opens
Accessibility settings with this service's row highlighted (`:settings:fragment_args_key` set to the flattened
component; the direct `ACCESSIBILITY_DETAILS_SETTINGS` threw `SecurityException` on the rig). The launcher
logs `button: launcher reads the shortcut as assigned — warning shown|not assigned`.

**The phone confirms it (2026-11-09, OnePlus 15, the debug build of `af8735e`).** `.\gradlew phone` installed
it and rebound the service, and `dumpsys accessibility` read `requestA11yBtn=false`. The 2026-11-04 shortcut
had already been removed by then (`accessibility_button_targets` was empty), so it was put back with
`settings put secure accessibility_button_targets dev.mnaoumov.selectionpad/dev.mnaoumov.selectionpad.AscAccessibilityService`
to stand in for a phone that kept it across the update:

| state | result |
|---|---|
| no shortcut, after the install | the launcher logged `not assigned` and showed no warning, no floating button on screen, the service enabled and bound |
| the tile and the notification, no shortcut | the tile went `showed the pad`, then `closed the pad`; a tap on the notification body went `showed the pad` (`Pad shown`), then `closed the pad` (`Pad hidden`), with the app not brought forward |
| the shortcut put back | the floating button showed at the screen's left edge, and the launcher logged `assigned — warning shown` with the warning and its button above the battery row |
| a click on that floating button | the service unbound and was destroyed, and OxygenOS took it out of `enabled_accessibility_services` (`removeEnableService`). Only Bitwarden was left, and the notification was cancelled. That is the `INVISIBLE_TOGGLE` coupling above, so a shortcut left in place is a trap |
| the shortcut removed, then `pad.ps1 on` | the service bound again, no floating button, the launcher logged `not assigned` and hid the warning, and the tile showed and closed the pad |
| a second `.\gradlew phone` with no shortcut | `requestA11yBtn=false`, no floating button on the home screen, the service still enabled |

The warning's own button, which opens Settings → Accessibility → Selection Pad, was not driven on the phone,
because the shortcut was removed through `settings` instead.

**A closed tester met the trap first, so the app now explains it in a dialog and says why the pad went
(2026-11-27).** The report (2026-11-19, build `3 (0.3)`, which does not request the button) read "only the side
button appears and stays; the panel appears for a while, then disappears and does not open any more". That is
a shortcut the tester gave the service, and a tap on it. The rig reproduces it on stock Android: with
`accessibility_button_targets` set to the service, one tap on the floating button left
`enabled_accessibility_services` at `null`, the pad gone and the button on screen. The warning line sat in the
middle of the launcher screen, below the toggles, so three things changed:

1. **A dialog on every resume while a shortcut is assigned** (`showShortcutDialog`), with numbered steps:
   open Accessibility settings, tap Selection Pad, turn off "Selection Pad shortcut" with the service's own
   switch on, and drag a leftover floating button to the bottom to remove it. `Open Accessibility settings`
   opens the list with the row highlighted. The pad steps aside while it is up (`aside: ... the shortcut
   dialog`). The warning row moved to the top of the screen, under the title.
2. **The unbind records whether a shortcut was assigned** (`PadSettings.shortcutAtUnbind`, and the lifecycle
   line reads `service: unbound (the connected instance, shortcut assigned)`). While the service is off, the
   switched-off row, now also at the top, names the shortcut as the likely cause, with the steps to get the pad
   back (`ButtonShortcut.blamedForOff`). The warning row hides then, because the row says it.
3. **The next connect says what happened**, once (`ButtonShortcut.reconnect`): `The accessibility shortcut
   turned this off — tap here to remove it` while the shortcut is still there, and `Back on. Show or hide the
   pad with the tile or the notification` once it is gone. A tap on the first opens the launcher screen.

The consent step's toast now also says to leave the shortcut off. Measured 2026-11-27 on the rig (the debug
target's launcher, Chrome not involved):

| step | result |
|---|---|
| shortcut set, the launcher opened | `button: showing the remove-the-shortcut dialog`, `aside: hiding the pad for the shortcut dialog`; the dialog's text and both buttons clear; `Later` logged `aside: done with the shortcut dialog` |
| a tap on the floating button | `service: unbound (the connected instance, shortcut assigned)`, the enabled list `null` |
| the launcher opened again | the dialog again; behind it the switched-off row with the shortcut text at the top, and no warning row |
| the service put back, shortcut still set | `telling the user (STILL_ASSIGNED)`, the status line showing it; a tap on it logged `pad: opening the app` and `MainActivity` came to the front |
| another tap on the button, the shortcut cleared, the service put back | `telling the user (REMOVED)` |
| control: an install and a rebind with no shortcut | no notice |

**The phone confirms it (2026-12-12, OnePlus 15, the Play build 0.4, `versionCode` 4).** With
`accessibility_button_targets` set to the service and the pad docked and showing, the launcher showed the dialog with
the pad stepped aside, its text and both buttons clear; the floating button sat at the right edge beside it.
"Open Accessibility settings" opened OxygenOS's Accessibility page on its General tab, and **no row was highlighted**:
Selection Pad is one level down, under "Downloaded apps", and its page reads `Selection Pad` (the service switch),
then `Shortcut` with the subtitle `Accessibility button`, then `App info`. OxygenOS calls the row just "Shortcut", so
the dialog's step 3 and the switched-off row's step 2 now say `“Selection Pad shortcut” (on some phones just
“Shortcut”)`. Then, from the home screen:

| step | result |
|---|---|
| a tap on the floating button | `service: unbound (the connected instance, shortcut assigned)`, the service out of the enabled list; the launcher showed the dialog again, and behind it the switched-off row naming the shortcut at the top |
| another tap on it (the service back on, the shortcut still set) | `telling the user (STILL_ASSIGNED)`; the pad came up with `The accessibility shortcut turned this off — tap here to remove it` |
| a third tap, the shortcut deleted, the service put back in the list | `telling the user (REMOVED)`; the floating button gone, and the pad read `Back on. Show or hide the pad with the tile or the notification` |

Each notice was logged once. The phone's logcat was flow-controlled, so the evidence is `lifecycle.log` (read with
`dumpsys activity service`) and the screenshots.

**Turning the service on shows the pad, even one closed with `✕` (2026-12-03).** A closed tester's recording (HyperOS
tablet, build 0.3, 2026-11-28) shows the floating accessibility button used as the launcher: a tap turned the service on
and the pad came up, with the button still on screen. After a `✕` (`padVisible=false`) that stops working: the next
tap turns the service off, the one after it turns it on with a hidden pad, and nothing is seen either way. So an
unbind that finds the service out of the enabled list, or a launcher resume that does, sets
`PadSettings.offSinceConnect`, and the next connect then shows the pad (`ServiceStatus.showOnConnect`). A restart by the
system leaves the list alone, so there a closed pad stays closed. **`rig.ps1 rebind` and `pad.ps1 off`/`on` edit the list,
so they bring a closed pad back too.** The older notes that a rebind kept it hidden are from before this. `✕` also shows a
note with the way back (the launcher's **Show the pad**) when neither the tile nor the notification is on, or a shortcut is
assigned. A selection made before the service connects is not known to it, so the first press then asks to select again, as
in that recording.

**That note is an overlay of the service's own (`OverlayNote`), not a `Toast`, because the system drops the service's
toasts.** On Android 13+ the app holds `POST_NOTIFICATIONS` only once the user turns its notification switch on, and
`NotificationManagerService` drops a toast from an app whose notifications are off unless that app is in front. It logs
`Suppressing toast from package dev.mnaoumov.selectionpad by user request`, and the service is never in front. So the toast
was never shown to exactly the users it was for (rig, 2026-12-06: `POST_NOTIFICATIONS: granted=false`, three `✕` presses,
three suppressions, nothing on screen). The note is a rounded box in the pad's blue just above the navigation bar, untouchable
and gone after 5 s, and it logs `note: showing "..."`. The launcher's own toasts are shown, because it is in front.

Measured 2026-12-06 on the rig (the debug target, pad settings reset first):

| step | result |
|---|---|
| shortcut set, `✕` | the old build: no toast, `Suppressing toast`; the new build: the note `Pad closed. To show it again, open the Selection Pad app and tap “Show the pad”.` above the dock, gone 6 s later |
| a tap on the floating button, then another | `enabled_accessibility_services` read `null`, then the service; `service connected (pad was hidden, showing it because the service was turned on, ...)`, the pad on screen with `The accessibility shortcut turned this off — tap here to remove it` |
| `✕`, then `run-as ... kill -9` | `service connected (pad was hidden, DOCKED, ...)`, no pad window |
| shortcut removed, the tile in the panel, `✕` | no note |
| the how-to with the pad docked, 360 dp | its text, the last sentence included, ends at y 1080 against the pad's top at 1152; **Got it** is 1096..1168, so its bottom 16 px sit under the pad, and a tap on its visible part put the how-to away |

One thing the rig showed on the way: `am force-stop dev.mnaoumov.selectionpad` takes the service out of
`enabled_accessibility_services` on stock Android, so the next run needs `rig.ps1 rebind`.
**The pad hides while the phone is locked, and comes back at unlock only if the user had it showing
(owner, 2026-10-30).** An accessibility overlay draws over the keyguard, and on the OnePlus 15 the pad
sat on the lock screen. That is the kind of thing Play review flags. The service registers for
`SCREEN_OFF`, `SCREEN_ON` and `USER_PRESENT` (`lockReceiver`), and `LockGate` decides. The device
counts as locked from screen-off, and while the screen is on with the keyguard up
(`KeyguardManager.isKeyguardLocked`). It stays locked until `USER_PRESENT`, the swipe that dismisses
the keyguard, so a keyguard that face unlock has already passed, with the padlock drawn open, still
hides the pad. A screen that comes on with no keyguard counts as unlocked at `SCREEN_ON`. A lock never
writes `padVisible`, so a pad the user closed stays closed. A show asked for while locked, from the
tile, records the wish and waits for the unlock. The tile and the notification show and toggle
that wish, not the window, so a lock does not flip the tile off. A connect while locked (a ROM restart)
reads the state once (`deviceLocked`) and shows nothing. **The receiver is `RECEIVER_EXPORTED`, because
SystemUI sends `USER_PRESENT` under its own uid.** A `RECEIVER_NOT_EXPORTED` receiver hears only its
own app and the system, and on the rig the unlock never arrived:
`dumpsys activity broadcasts history` showed the broadcast with `caller=com.android.systemui`. All
three actions are protected broadcasts, so no other app can send them, and the manifest still asks
for no permission. Measured 2026-10-30 on the rig with the swipe keyguard on
(`locksettings set-disabled false`, whose open padlock is the phone's face-unlocked shape; the rig is
kept at `true`, so set it back):

| case | result |
|---|---|
| pad shown: lock, wake, swipe | `hiding the pad while the device is locked` at `SCREEN_OFF`; on the keyguard 0 overlay windows (the screenshot shows the lock screen bare); `USER_PRESENT -> locked=false`, `showing the pad`, 1 overlay |
| `✕`, then lock, wake, swipe | 0 overlays throughout, no `showing the pad` |
| pad shown, the process killed while locked | `service connected (pad was visible, DOCKED, locked=true)`, 0 overlays on the keyguard; shown at `USER_PRESENT` |
| the tile tapped on the keyguard, either way | `tile: showed the pad` and `tile: closed the pad`, 0 overlays either way |
| keyguard disabled: lock, wake | `SCREEN_ON -> locked=false`, shown at once |

`cmd statusbar click-tile` reaches the tile only while the panel shows the tile's page, and the rig's
tile is on page 2. Otherwise the click is queued and lands at the next expand.

**The mask shows only while the pad is showing.** `✕` used to take the mask down once and leave
masking on, and `refreshMask` runs on every accessibility event. So the next selection put the mask
back over the toolbar with no pad on screen. On the OnePlus 15 (2026-10-22) that left a blank gray block
over Chrome's toolbar, which read as a bug. The round button beside it was Android's own accessibility
shortcut, not the pad. `ToolbarMask.action` now removes the mask whenever the pad is not showing, and
`showPad` refreshes it. Measured 2026-10-23 on the rig with `menuMasked=true`. The old build, with the
pad closed after a restart, logged `mask -> Rect(80, 384 - 482, 480)` on a long-press of `charlie`, and
the screenshot showed the blank block. The new build covered the toolbar with the pad open. After `✕`
it logged `mask -> null (the pad is closed)`, and a new selection logged no mask and left the toolbar in
view. That held after a restart with the pad closed too. **Show the pad** brought the mask back on the
next selection.

**The phone confirms all four checks (2026-11-07, OnePlus 15, the debug build of `ca3989c`, Chrome on
`https://example.com`, `menuMasked=true`).** With the pad open, selecting `avoid` logged
`mask -> Rect(158, 1047 - 1216, 1201)`, and the screenshot showed Chrome's toolbar covered. `✕` logged
`mask -> null (the pad is closed)`, and a long-press on `testing` after it logged no mask, with Chrome's
Copy / Select all / Web search toolbar in plain view and no gray block. After `run-as ... kill -9` with
the pad closed, the new process logged `service connected (pad was hidden, DOCKED, locked=false)`, and a
selection of `on` logged no mask either. **Show the pad** then brought it back: selecting `needing` logged
`mask -> Rect(158, 956 - 1216, 1110)`, and the toolbar was covered again.

**The ROM restarts the service behind the user's back, so the pad's settings are stored, not held
in memory.** On the OnePlus 15 (2026-10-16) the pad kept reappearing with nobody asking for it.
Logcat showed six kill-and-restart cycles in 21 minutes. Each was `Athena: OplusClearSystemService: K
[...dev.mnaoumov.asc..., reason: 72 o-kill(72) ... with powersavemode]`, then `Process
dev.mnaoumov.asc has died`, then the accessibility manager restarting the service 1-80 s later. The
app was not on the deviceidle allowlist. `onServiceConnected` used to show the pad every time, so a
closed pad came back. `PadSettings` now keeps whether the pad is visible, docked or floating, a
floating pad's position and the menu mask, in the private preferences file `pad`. The connect logs
`service connected (pad was visible|hidden, DOCKED|FLOATING)`, so a restart shows in the log. A kill
still drops the selection state, the boundary set and any run in progress.

Measured 2026-10-16 on the rig, where `adb shell run-as dev.mnaoumov.selectionpad kill -9 <pid>` stands in for
the ROM's kill. The service was restarted within seconds each time:

| state before the kill | after the restart |
| --- | --- |
| `✕` pressed | `pad was hidden, DOCKED`, no pad window, no button rectangles logged |
| **Show the pad** pressed | `pad was visible, DOCKED`, the pad back |
| `▤ menu` and `▣ float` pressed, the strip dragged | `pad was visible, FLOATING`, the pad where it was dragged, `menu off` |

**So the rig's pad state now outlives `install` and `rebind`.** A measurement that expects the docked
pad has to start from it. To reset, delete the file AND kill the process, because a live process
keeps its preferences in memory: a `rebind` after a bare `rm` came back `FLOATING`.

```powershell
adb -s emulator-5570 shell run-as dev.mnaoumov.selectionpad rm shared_prefs/pad.xml
adb -s emulator-5570 shell run-as dev.mnaoumov.selectionpad kill -9 (adb -s emulator-5570 shell pidof dev.mnaoumov.selectionpad)
```

**The phone confirms all three rows (2026-10-17, OnePlus 15, the debug build of `d116b53`).** Each
kill was `run-as ... kill -9`, and the service came back about 1.2 s later in a new pid. `✕` wrote
`padVisible=false`, and the restart logged `pad was hidden, DOCKED` and no button rectangles. **Show
the pad** gave `pad was visible, DOCKED`. `▣ float`, a drag (`floatingX=240`, `floatingY=929`) and
`▤ menu` gave `pad was visible, FLOATING`, with the buttons at the dragged position and the toggle
reading `menu off`.

**`adb shell am kill dev.mnaoumov.selectionpad` does not kill it, so it cannot stand in for the ROM's kill.**
OplusAthena logs `kill background ... called by android.uid.shell` and the pid stays the same,
because a bound accessibility service is not a background process. Use `run-as ... kill -9`.

**The phone keeps the kill history across reboots, in `dumpsys activity exit-info dev.mnaoumov.selectionpad`.**
The ROM's kills are listed there as `reason=13 (OTHER KILLS BY SYSTEM)` with `description=o-kill(72)`
(the power-save kill) or `o-kill(322)`. A `run-as kill -9` is listed as `reason=2 (SIGNALED)`.
logcat's 256 KiB ring holds minutes, so read the exit history, not logcat, to see whether kills
happened while nobody was watching. Before the exemption it listed six `o-kill(72)` between
17:31 and 17:51 on 2026-10-16, and `o-kill(322)` at 23:30 on 2026-10-15 and at 00:21 on 2026-10-17.

**The service keeps its lifecycle in a ring file, `files/lifecycle.log`, which outlives logcat and the
process alike.** On a debug build, read it with `adb shell run-as dev.mnaoumov.selectionpad cat files/lifecycle.log`.
On any build, use one of the two readers under *`lifecycle.log` from a release build* below. Each line
has a time and the pid. `Diag.record` writes the service's create, connect, unbind and destroy, the
toggles finding the service not running, and, at each connect, every process exit since the last one,
with the system's own reason (`exit: pid 4429 at ..., reason=16 status=0 (stop dev.mnaoumov.selectionpad due
to installPackageLI)`). It keeps the last 300 lines, and it never holds page text.

**Enabled is not running, and the toggles now say so.** On the OnePlus 15 (2026-10-31) the service was in
`enabled_accessibility_services` and under `dumpsys accessibility`'s Enabled services, but not under Bound
services, with the process alive and nothing crashed. The tile, the notification and **Show the pad** all
found no service and silently opened the app. What unbound it there is not known, because logcat had
already rotated, and that is what the ring file is for. `ServiceStatus` tells three states apart: running,
enabled but not running, and off. Enabled but not running:

- the tile's subtitle reads `Not running — tap for help`, and a tap opens the launcher screen;
- the notification stays posted as `Not running — turn it off and on in Accessibility settings`, and its
  button, `What to do`, opens the launcher screen (a notification's broadcast cannot start an activity);
- the launcher screen shows a row that says what is wrong and what fixes it: turning the service off and on
  in Accessibility settings, or restarting the phone, which binds every enabled service. That row and the
  switches follow the service live while the screen is in front (`AscAccessibilityService.onToggled`).


**The app cannot get its service bound again by itself.** Measured on the rig on 2026-11-01:
`setComponentEnabledSetting` off and straight back on, on a no-op receiver and on the accessibility
service itself, left an unbound service unbound and an inert bound instance untouched, even 13 s later.
The shell cannot flip a component (`Shell cannot change component state`), so that was measured from the
app. Leaving the service's component disabled would make Android drop the service from the enabled list,
which the user would then have to turn back on in Settings, so nothing tries.

**A UiAutomation connection suspends every accessibility service while it lasts, and that is how the rig
reproduces the phone's state.** `uiautomator dump` connects and disconnects, so each dump unbinds the
service and binds a new instance about 1 s later (the ring file shows `unbound`, `destroyed`, `created`,
`connected`). That is one more reason a dump breaks a measurement. `adb shell uiautomator events` keeps the
connection open. While it runs, the service is enabled, not bound, and its process is alive, which is the
phone's shape exactly, and `pkill -f uiautomator` binds it again. Measured 2026-11-01 on the rig: with it
running, the launcher logged `showing the not-running row`, the tile tap logged `the service is enabled but not
running` and opened `MainActivity`, and the notification read the not-running text with its one action,
`What to do`, a `startActivity` PendingIntent. After the `pkill`, the row hid itself and the notification went
back to `Pad shown`. With `pad.ps1 off` the notification was cancelled, not posted as not running. Whether
something on the phone held a UiAutomation connection on 2026-10-31 is not known. Bitwarden was bound while
this service was not, which a suspension of every service does not explain on its own.

**`adb shell run-as dev.mnaoumov.selectionpad touch files/force-not-running`, then `rig.ps1 rebind`, leaves the
next connection inert** on a debuggable build: the instance is bound, but it publishes nothing, so the app
sees the service as not running (it records `debug: leaving this connection inert`). The marker is deleted on
use. The rig's `rebind` can connect twice, which uses the marker up on the first connect, so check the ring
file. Prefer `uiautomator events`, which is the real state.

**The phone confirms the suspension, the notification and the tile's tap (2026-11-11, OnePlus 15, the Play
internal-test build).** Before the run the service was bound. With `adb shell uiautomator events` running,
`dumpsys accessibility` read `Bound services:{}` with both services still enabled, so Bitwarden was suspended
too, and the process (pid 7090) stayed alive. That is not the 2026-10-31 shape, where Bitwarden stayed bound,
so a UiAutomation connection does not explain that day either. The notification turned to `Not running — turn
it off and on in Accessibility settings` with one action, `What to do`, a `startActivity` PendingIntent. A tap
on the tile logged `tile: the service is enabled but not running — opening the launcher screen`. OxygenOS's
round tiles draw a label and no subtitle, so `Not running — tap for help` is not shown on this phone. The tile
was drawn active, because it shows the pad wish. The phone was locked, so the launch waited behind the keyguard,
and the launcher row was not seen. After `pkill -f uiautomator` both services were bound again within 4 s, and
the notification read `Pad shown`.

**The launcher row shows on the phone too (2026-11-11, OnePlus 15, the debug build of `b92fa96`, unlocked).**
With the launcher screen in front, `uiautomator events` started at 16:39:41. The service logged `unbound` and
`launcher: showing the not-running row` (16:39:44.995). The screenshot showed the row between **Show the pad** and
the switches, `Selection Pad is switched on in Accessibility settings, but Android is not running it, …`, with its
`Open Accessibility settings` button. `pkill -f uiautomator` bound the service again, and the row hid itself live
(`hiding the not-running row`, 16:39:56). Start the `uiautomator events` from a process that outlives the command
(`Start-Process`): run from a PowerShell `Start-Job`, it ended about 10 s in, and the service bound again before
the screenshot.

**A switch to another Android user unbinds the service, and that explains every unbind on 2026-11-11.** The debug
build's `lifecycle.log` read on the phone the same day showed five unbinds of the connected instance, all in one
pid (10625, so the process was never killed). The `Review` user, made for the review video, was created at 14:04.
`dumpsys user` dates its start to 14:50:43, which is the second unbind's time to the second. It dates its last
entry to the foreground to 15:12:50, against an unbind at 15:12:51.365. The events buffer has `uc_switch_user: 0`
at 16:21:34.700, and the service was created and connected again at 16:21:37. So for 69 minutes the service was
enabled and unbound with its process alive, which is the 2026-10-31 shape. Here, though, user 0 was in the
background, so nothing of its UI was on screen to miss the pad. The 14:46:57 unbind fits an earlier switch to
`Review`, because `dumpsys user` keeps only the last one. The 16:38 and 16:39 unbinds are the `uiautomator events`
measurement above. The `Review` user did not exist on 2026-10-31, so it is not that day's cause. Those log lines
rotated out long ago, and that day's cause stays unknown. The ring file is in place, so the next time the tile
opens the app in the owner's own user, read `run-as dev.mnaoumov.selectionpad cat files/lifecycle.log` on a debug
build (or `dumpsys activity service`/**Share diagnostic log** on a release one), and compare the unbind's time
with `dumpsys user` and `logcat -b events | Select-String uc_switch_user`.

**`lifecycle.log` from a release build: `run-as` is refused there, so the app gives the ring out two other
ways (2026-11-11).** On the Play build `run-as` answers `package not debuggable`, and the phone cannot take a
debug build over the Play one (*The Play build cannot be overwritten by a debug install*). Neither way adds a
permission or an exported component, and the ring holds no page text.

- **Over adb, while the service is bound:** `adb shell dumpsys activity service
  dev.mnaoumov.selectionpad/.AscAccessibilityService` prints `lifecycle.log: <n> line(s)`, then the lines
  (`AscAccessibilityService.dump`). The system lets only a caller holding `DUMP` reach `dump()`, which the
  shell does and an ordinary app cannot. While the service is not bound, `dumpsys` finds no such service,
  so use the second way.
- **From the phone, bound or not:** **Share diagnostic log**, the last button on the launcher screen,
  opens the share sheet with the ring as plain text, headed by the version and SDK (`Diag.shareText`).
  The docked pad draws over the sheet's targets, so it steps aside for the sheet, the same way it does
  for the add-tile dialog, and comes back when the launcher screen is in front again. If a target app is
  picked, the pad comes back when the user returns to the launcher, or after the 10 min net.

Measured 2026-11-11 on the rig, with the debug build (the code path is the same in a release build). `dumpsys`
printed `lifecycle.log: 228 line(s)` and the ring through the latest `service connected`. A tap on the button
logged `diag: sharing 239 lifecycle line(s)` and `aside: hiding the pad for the share sheet`. The sheet showed
`Selection Pad 0.1, Android SDK 37`, then the lines, with Quick Share, Chrome and Drive targets clear of the pad.
Back logged `aside: done with the share sheet` and `lock: showing the pad`, and the pad was docked again. A tap
on the button while a `uiautomator dump` had the service unbound opened the sheet too. The phone has not run
it yet, and it needs a Play build that carries the change.

**The launcher screen asks for the battery-optimization exemption while the app lacks it.** The
row checks `PowerManager.isIgnoringBatteryOptimizations` on every resume. It opens
`ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS`, which needs no permission, and dontkillmyapp.com's
page for `Build.MANUFACTURER`, because OnePlus has its own "Allow background activity" switch that
the platform exemption does not cover. The direct `ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`
prompt was rejected. It needs the `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` permission, a second
permission the app otherwise does without, and Play allows that permission only for apps whose core function
fails without it. On the rig, both buttons opened their targets, and the row went away while
`dumpsys deviceidle whitelist +dev.mnaoumov.selectionpad` was in effect. The screen's bottom padding is 240 dp,
so the last buttons scroll up clear of the docked pad, which covered them before. With the pad docked at the top, the 240 dp go at the top instead.

The phone confirms it (2026-10-17, OnePlus 15). The row showed while the app was not exempt. **Open
battery optimization settings** opened `com.android.settings/.spa.SpaActivity`, which is "App battery
usage", the list of all apps. The dontkillmyapp.com button sent a `VIEW` of
`https://dontkillmyapp.com/...` to Chrome. After `cmd deviceidle whitelist +dev.mnaoumov.selectionpad` and
`appops set dev.mnaoumov.selectionpad RUN_ANY_IN_BACKGROUND allow`, the row was gone. The phone was left
exempt, so that it could show whether the ROM's kills stop.

**The exemption stops the ROM's kills, the nightly one included, at least for a day.** The exemption
was set at 16:18 on 2026-10-17, and the exit history was read 26 h later, at 18:37 on 2026-10-18. It
listed no `reason=13 (OTHER KILLS BY SYSTEM)` exit since the exemption, so no `o-kill(72)` and no
`o-kill(322)`. The only exits after it were two `reason=16 (PACKAGE UPDATED)`, at 19:16 and 19:18 on
2026-10-17, which were debug installs. The kills from before the exemption were still listed:
`o-kill(72)` at 17:31, 17:40, 17:42, 17:45, 17:48 and 17:51 on 2026-10-16, and `o-kill(322)` at 03:13
and 23:30 on 2026-10-15 and at 00:21 on 2026-10-17. `dumpsys deviceidle whitelist` still listed
`user,dev.mnaoumov.asc,10600`. So the battery row asks for what the service needs on OxygenOS.

**HyperOS (Xiaomi, Redmi, POCO) kills the process and does not start the service again (2026-12-03).** Closed testers'
Settings said "This service is malfunctioning" with the switch still on. That is Android's own crashed state, read in
AOSP: `AccessibilityUserState.serviceDisconnectedLocked` puts a service whose process died into `mCrashedServices`, and
binding skips it until the service connects by itself or the user turns it off and on (`removeDisabledServicesFromTemporaryStatesLocked`).
Stock Android restarts the process and the state clears. A tester's log has the kills as `reason=13`, described as
`SwipeUpClean` (swiped away in Recents) and `clean_up_mem`, and the service then stayed down for days. A tester's tablet
showed the launcher's not-running row in that state. So, on a Xiaomi maker, `BackgroundHelp` shows a row with the steps:
Autostart, Battery saver "No restrictions", the padlock in Recents, then off and on. It shows until "I have done this",
and again whenever the not-running row shows, because no public API reads Autostart. The wording is dontkillmyapp.com's
(MIUI 14 is the newest it covers; it has no Redmi or POCO page, so those go to Xiaomi's). `ExitLog` now reads the
process exits from the launcher, the tile's tap and the notification too, not only on a connect, and the shared log
names the device. `adb shell "run-as dev.mnaoumov.selectionpad sh -c 'echo Xiaomi > files/force-manufacturer'"` makes a
debuggable build take that maker. Measured 2026-12-06 on the rig, API 37:

| check | result |
|---|---|
| the marker, the launcher opened | `launcher: showing the Xiaomi row`; its text, **Open app info**, the dontkillmyapp button and **I have done this** all scroll clear of the docked pad |
| **Open app info** | Settings' `SpaActivity`, the app's page; Back returned to the launcher |
| **I have done this** | `hiding the Xiaomi row`; after a new process the row stayed hidden |
| `uiautomator events` running (enabled, not bound) | `showing the not-running row`, then `showing the Xiaomi row`, with no **I have done this**; `lifecycle.log` has the not-running line |
| `kill -9` while down, then the launcher | `exit: pid 4638 at ..., reason=2 status=9 ()` in `lifecycle.log` and no `service connected` after it; the not-running row again |
| `pkill -f uiautomator` | `service connected`, then `hiding the not-running row` and `hiding the Xiaomi row`, live |
| no marker, settings reset, not running | the not-running row and no Xiaomi row |
| the battery row, the share sheet | the new text whole; the shared text opens `Selection Pad 0.4, Android SDK 37, Google sdk_gphone16k_x86_64` |

**OxygenOS switches the service OFF when an accessibility overlay covers the whole screen, and the
menu mask once did.** On the OnePlus 15 (2026-10-17, 17:05) the owner opened the launcher screen with
`menuMasked=true`. The log read `mask -> Rect(15, -6 - 1260, 2671)`, then `mask -> null` 2.1 s later,
then `AccessibilityManagerServiceExtImpl: removeEnableService diffService=[dev.mnaoumov.asc/.AscAccessibilityService]`
and `StartupManagerMaliciousPrevent: updateGrayIndustryRecord ... dev.mnaoumov.asc`. Settings listed it
as "Abnormal device control - Blocked 1 time" under **Block suspicious app activities**. The process
stayed alive, but `enabled_accessibility_services` no longer held the service. The phone gives no
notice, and the pad simply vanishes.

The mask had taken the app's own launcher window for the selection toolbar. While an activity opens,
its animation scales the window down. `(15, -6 - 1260, 2671)` is 0.979 of the screen's width, just under
`toolbarBounds`' full-width cutoff of 0.98, and the screen has buttons. So that window passed both tests.
The rig reproduces the mask with the old build: 4 launcher opens of 4 logged a near full-screen mask
(`Rect(14, 66 - 706, 1526)` on 720x1520). Stock Android does not revoke the service for it. Three
changes:

- **`toolbarBounds` refuses a window taller than 320 dp** (`TOOLBAR_MAX_HEIGHT_DP`). A toolbar is 44-48 dp.
- **`ToolbarMask.update` refuses any rectangle over a quarter of the screen**, and logs `mask: refusing
  to cover ...`. That is the floor under every caller.
- **The launcher screen says when the service was switched off.** `PadSettings.serviceConnectedOnce`
  is set on every connect. On resume, a service that has connected before and is not in
  `enabled_accessibility_services` shows a row that says it was switched off. On OnePlus, OPPO and
  realme the row also names "Block suspicious app activities". It offers a button to Accessibility
  settings, and "I switched it off myself", which clears the flag.

Measured 2026-10-17 on the rig with the new build and `menuMasked=true`: 4 launcher opens of 4 logged no
`mask ->` line, and the debug target's toolbar was still masked (`mask -> Rect(80, 384 - 482, 480)`; the
screenshot showed it covered). With the service list emptied, the launcher showed the row. The dismiss
hid it, and the row stayed hidden once the service was back. The debug target is in this app's own
package, so an "own package is never masked" rule was tried and dropped: it took the rig's only
toolbar control with it. The owner has added Selection Pad to the phone's allowlist for that screen.
Whether the allowlist alone stops the revocation has not been measured.

**The phone confirms the fix and the notice (2026-10-17, OnePlus 15, the debug build of `17e2c02`,
`menuMasked=true`, the owner's allowlist entry in place).** The launcher screen was opened 4 times. None
of them logged a `mask -> Rect` line or `removeEnableService`, and `enabled_accessibility_services` still
listed the pad afterwards. Chrome's toolbar on `example.com` was still masked after a long-press on a word
(`mask -> Rect(56, 869 - 1114, 1023)`, 154 px, about 44 dp). After `pad.ps1 off` the launcher screen showed
the "switched off" row naming "Block suspicious app activities". "I switched it off myself" took it away.
The allowlist entry was in place, so this run checks the mask, not whether OxygenOS would still revoke a
full-screen overlay without it.

**A reinstall can leave the service listed in settings but with no accessibility connection** — it
answers commands while `windows` reports 0 and the tree comes back empty. Rewrite the
`enabled_accessibility_services` string (remove ours, put it back) to force a rebind.

## Run the spike

The spike is driven **entirely over adb**, so the target app stays foregrounded and no UI has to be
built. `MainActivity` exists only to give a launcher entry and a shortcut to the Accessibility settings.

```powershell
$d = "<device-serial>" # adb devices -l
adb -s $d install -r spike\app\build\outputs\apk\debug\app-debug.apk
```

Enable the service. This section is the gesture spike's reading, kept as it was measured. The app's own
`adb install` gets the switch (*Run the app*, 2026-11-11), so the missing toggle below was most likely the
spike's accessibility-button flag, not ECM; the spike was not re-measured.
**The by-hand route does not exist on this ROM** (the gesture spike): a sideloaded service gets no
master toggle under Settings → Accessibility → Downloaded apps, this OxygenOS build offers no "Allow
restricted settings" affordance, and `adb shell appops set … ACCESS_RESTRICTED_SETTINGS allow` fails
because uid 2000 lacks `MANAGE_APP_OPS_MODES`.

The guard is **ECM**, which protects exactly one setting today
(`AppOpsManager.OPSTR_BIND_ACCESSIBILITY_SERVICE`) and keys on install provenance: an `adb install` leaves
`installerPackageName=null` / `initiatingPackageName=com.android.shell`, which ECM treats as sideloaded.
Note the appop reads `default` for restricted and unrestricted apps alike — that is `ECM_STATE_IMPLICIT`,
"infer from install source", so it is not a usable signal. So adb is the only working path:

```powershell
$orig = (adb -s $d shell settings get secure enabled_accessibility_services).Trim # SAVE THIS
$ours = "dev.mnaoumov.asc.spike/dev.mnaoumov.asc.spike.SpikeAccessibilityService"
adb -s $d shell settings put secure enabled_accessibility_services "$orig`:$ours"
adb -s $d shell settings put secure accessibility_enabled 1
```

To restore afterwards, put the saved `$orig` back — do not blank the setting, or you disable whatever
accessibility services the owner actually relies on.

### Commands

```powershell
adb -s $d logcat -c
adb -s $d shell am broadcast -a dev.mnaoumov.asc.spike.CMD --es cmd "'<command>'"
adb -s $d logcat -s ASCSPIKE:I -d
```

**The inner quotes are load-bearing for any multi-word command.** `adb shell` joins its arguments with
spaces and hands the result to the device's shell, which splits them again — so `--es cmd "nodelong 63"`
arrives as `cmd=nodelong` with `63` taken as `am`'s package argument, the broadcast goes to a package
named `63`, and **nothing is logged at all**. The failure looks exactly like a dead service. Quote for the
device shell as well, as above.

| Command | Meaning |
|---|---|
| `windows` | List accessibility windows (needs `flagRetrieveInteractiveWindows`) |
| `dump [package]` | Depth-first walk of the active window; `package` filters what is printed, never how nodes are indexed |
| `node <i>` | Full detail on one node: action list, granularities, current selection range |
| `focus <i>` | `ACTION_ACCESSIBILITY_FOCUS` — usually required before the granularity actions will do anything |
| `select <i> <start> <end>` | `ACTION_SET_SELECTION` with start/end arguments |
| `clear <i>` | `ACTION_SET_SELECTION` with no arguments (documented as "clears the selection") |
| `gran <i> <granularity> <extend> [forward]` | `ACTION_NEXT`/`PREVIOUS_AT_MOVEMENT_GRANULARITY`. Granularity is the raw mask: 1 CHAR, 2 WORD, 4 LINE, 8 PARAGRAPH, 16 PAGE |
| `copy <i>` | `ACTION_COPY` |

Node indices are depth-first positions, and every command **re-walks the tree** rather than holding
node references, so an index from `dump` stays valid for the commands that follow it (as long as the
screen has not changed).

#### Gesture commands (the gesture spike)

`dispatchGesture` synthesises touch, which needs no selection action at all — it drives the target
app's *own* selection UI. Coordinates are **physical screen pixels** (`adb shell wm size`; the
OnePlus 15 is 1272x2772).

| Command | Meaning |
|---|---|
| `tap <x> <y>` | A ~60 ms touch |
| `long <x> <y> [ms]` | A touch held in place, default 700 ms (the platform long-press timeout is 500 ms) |
| `drag <x1> <y1> <x2> <y2> [ms]` | Touch down, move, lift — for moving a selection handle that already exists |
| `pressdrag <x1> <y1> <x2> <y2> [holdMs] [dragMs] [settleMs]` | Long-press then drag **without lifting** — the gesture a user makes to select a phrase |
| `nodetap <i>` / `nodelong <i> [ms]` | The same at the centre of node `<i>`'s `getBoundsInScreen`, so coordinates come from the tree instead of guesswork |
| `sel` | Every node reporting a selection range (`textSelectionStart/End`) or `isTextSelectable` |
| `events [n]` | The last `n` accessibility events — type, package, class, `from`/`to`/`count`, scroll — from a 300-entry ring buffer filled by `onAccessibilityEvent`. Deliberately records no text |

`pressdrag` is **three chained dispatches**, not one gesture: `continueStroke` produces a stroke for
the *next* gesture and keeps the pointer down between them, so the hold, the drag and the settle are
fired one from the previous one's callback. Its parts are logged as `[1/3 hold]`, `[2/3 drag]`,
`[3/3 settle]`; if the chain breaks, the missing part says where.

#### Granularity-probe commands (the pad build)

| Command | Meaning |
|---|---|
| `selstate` | Both observation rungs as one state: the **last announced** `SELECTION_CHANGED` (offsets, source bounds, srcLen, age) plus a node-rung scan for any `textSelectionStart/End`, and the handle pixels derived from them |
| `probe <x> <y> <dx> <count> [settleMs]` | Walks a handle from `(x,y)` in `count` drags of `dx` px, each starting where the last ended, logging the announced offsets after each step |
| `nudge <start\|end> <dx> [settleMs]` | One **closed-loop** step: derive the handle from `selstate`, drag it `dx` px, re-read. The pad's kernel |
| `servo <start\|end> <dx> <count> [settleMs]` | `nudge` repeated — the closed-loop walk, and the instrument that actually measures granularity |
| `findhandle <y> <centreX> [step] [maxProbes]` | Hunt for a handle by probing outward from a centre, for the surfaces where interpolation cannot reach it |
| `track <anchorX> <y> <dx> <count> [settleMs]` | The closed loop **without** node bounds: derive the moving handle as `2 × toolbarCentre − anchorX` before every step |
| `draghold <x1> <y1> <x2> <y2> [dragMs] [holdMs]` | Drag then **hold without lifting** (two chained strokes), for the edge auto-scroll that plain `drag` can never trigger. Chrome on the rig never auto-scrolls a held handle at all; see *Page, start and end* |

Read either walk's output as a **sequence of offsets**, not of pixels: values landing inside a word
prove character granularity; values that only ever sit on word boundaries, with several silent steps
between them, prove the app snaps. **A step logging `NO EVENT` is a measurement, not a gap** — the
framework announces changes only, so an unchanged range is silent.

**Use `servo`, not `probe`, to measure.** `probe` is open-loop in pixels, which was the original
idea — re-deriving the handle each step could in principle let the servo hide the snapping being
measured — but it does not survive contact: **a handle does not stay under the pixel the last drag
lifted at.** Measured 2026-09-02, it held for one step, went silent for eight while the finger
crossed the next node, and from step 10 was producing `TYPE_VIEW_CLICKED` and collapsed
`from == to` events, i.e. it had lost the handle and was tapping the page. `servo` re-derives the
handle from the announced range each step and is also what the pad's buttons will do.

**A gesture run is only valid while the target app stays foregrounded.** A run whose steps go silent
partway is far more likely to have been switched away than to have measured anything: check
`adb shell dumpsys activity activities | Select-String topResumedActivity` before believing a dead
sequence. One notification tap cost a whole 25-step run this way.

Handle geometry is derived by interpolating the offset across the source node's bounds, then
`HANDLE_INSET` px outside the end and `HANDLE_DROP` px below the text — 30 and 57, the gesture spike's measured
Chrome numbers. They are **Chrome's**; Keep draws circles at the selection's corners instead. They are also
the HANDSET's raw pixels (560 dpi): the spike never scaled them, so on the rig it aims ~30 px below the
handle. The app works in dp (the `HANDLE_DROP_DP` gotcha above).

#### Overlay commands (the pad build Phase 1a)

| Command | Meaning |
|---|---|
| `overlay on [w] [h] [x] [y]` | Attach a touchable box — a drag strip above two buttons — over whatever is on screen; defaults to 660x260 at (300, 2200) |
| `overlay move <x> <y>` | Move it, the scripted equivalent of dragging its strip |
| `overlay off` | Release it |
| `overlay state` | Whether one is attached, and where |

The pad carries a **drag strip** so it can be pushed around the screen (owner's request, and the
manual half of the "pad must not cover what it is about to touch" constraint). The strip's touch
listener returns `true` — it consumes — unlike the diagnostic listeners on the buttons, because a
drag must not also read as a press. Dragging updates `LayoutParams.x/y` and calls
`WindowManager.updateViewLayout`, tracking `rawX/rawY` so the arithmetic stays in screen coordinates.

Every placement logs **both** the requested position and the real screen bounds, for the reason in
the gotcha below.

**Use `WindowManager.addView` with `TYPE_ACCESSIBILITY_OVERLAY` (2032) — NOT
`attachAccessibilityOverlayToDisplay`.** That API takes a `SurfaceControl`, so views must reach it
through a `SurfaceControlViewHost`, and `setView` on a host with a **null host token is refused**:
`RuntimeException("Adding window failed")` from `ViewRootImpl.setView`, measured both before and
after attaching the surface, so it is not an ordering problem. There is no public way to mint a host
token — `InputTransferToken`'s constructor is package-private. `TYPE_ACCESSIBILITY_OVERLAY` is what
an accessibility service is entitled to, needs **no `SYSTEM_ALERT_WINDOW`**, and is API 22.

Two more that are not obvious: **a Service has no theme**, so views need a `ContextThemeWrapper` or a
`Button` inflates wrong; and `onUnbind` must remove the overlay, because one that outlives its
service cannot be told to go away — `overlay off` needs a running service to receive it.

The overlay view logs **raw MotionEvents and button clicks separately, on purpose** — a view can
receive touches and still never fire a click, and which of the two happens is the measurement.

### Gotchas

- **A `performAction` returning `true` is not proof of anything the user can see.** Always pair it with
 `adb -s $d exec-out screencap -p > shot.png`.
- **The same holds for a gesture's `onCompleted`** — it means the strokes were played, not that the
 target app did anything with them. `dispatchGesture` returning `true` means only "accepted for
 dispatch". Screenshot, every time.
- logcat truncates a single entry near 4 KB. The spike already emits one line per entry to dodge this —
 do not "tidy" that into one big log call.
- The phone must be **unlocked**; a locked screen shows only a `com.android.systemui` window and every
 dump comes back empty.
- **A locked phone still lists the pad, and still swallows every tap aimed at it.** Measured
 2026-09-03 with the screen dozing (`dumpsys power` → `mWakefulness=Dozing`, `dumpsys window` →
 `mDreamingLockscreen=true`): `dumpsys window windows` reported our overlay with a real frame and
 `isOnScreen=true`, and `adb shell input tap` on its buttons produced **no log line at all** — the
 press never arrived. So the window list is not evidence that the pad is reachable; check
 `mWakefulness` before concluding a button is broken, and take a screenshot first, because a dozing
 screen screencaps as pure black (~20 KB PNG) rather than failing.

## Never touch

`emulator-5554` / the `obsidian_test` and `obsidian_screenshots` AVDs belong to the Obsidian projects'
integration suites, which are worked in other sessions. They are started and stopped by those
suites while this project is working, so their presence in `adb devices` comes and goes — do not
read that churn as anything to do with this project, and never reach for one because it happens to
be the only device attached.

**This project's own emulator is `asc_test` on `emulator-5570`, and `scripts\rig.ps1` talks to that
serial alone.** Everything else needs a serial passed by hand. A physical device is still the right
target for anything about a real ROM's Enhanced Confirmation Mode, real handle geometry, or a real
browser — the rig is for everything else.

**The emulator does not survive a busy machine, and the failure does not look like one.** Measured
2026-09-20 with seven other jobs pinning every core: the guest boots fine, answers `adb shell` three
times, and then stops answering it at all — while its process stays alive and `adb devices` still
reports it. The control is what makes this worth writing down: **the probe was run on a guest with
nothing installed and no accessibility service enabled**, so it is neither this app nor the rebind,
both of which the earlier runs looked like they had caught. `.\scripts\rig.ps1 down` gets out of
that state (it kills by AVD command line and clears the locks a dead emulator leaves); nothing
short of a quieter machine prevents it.
