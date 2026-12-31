# A Chromium that hides the page selection (below Android 36.1), and the help screens for it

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

**On the phone the WebView-app hint cannot be reached, because the pad reads the selection (2026-12-30, OnePlus 15,
Android 37, WebView 159.0.8154.107, a debug build of `281bde2`).** With `force-no-extended-selection` the platform counts
as below 36.1, and `HiddenSelectionProbe` still reads it, so the status line and the help did not show there either:

| app | no marker | `force-no-extended-selection` |
|---|---|---|
| Obsidian 1.16.2, a word in a wrapped paragraph | `→ char`, `← char`, `⇥ word`: `32 -> 33 -> 32 -> 35` | `→ char`: `32 -> 33`, the first probe 3 nodes in 93 ms |
| Gmail, the last word of a mail's line | `→ char`, `← char`, `⇥ word`: `16 -> 17 -> 16 -> 17` | `→ char`, `← char`: `16 -> 17 -> 16`, the first probe 1 node in 21 ms |

Outlook is not installed there. The WebView DevTools steps are for 146 to 157, so they were not run on the phone.

**The handset confirms it (2026-10-05, OnePlus 15, 36.0, Chrome 154.0.8037.92, flag at Default).** A
long-press on `editor` in `en.wikipedia.org/wiki/Text_editor`'s heading logged `selection announced from
Chrome's frame root, and below 36.1 nothing carries its range`. `→ char` then logged `node rung: no page
node reports a range either`, and the status line read `Chrome hides it: disable flag "extended selection"`.
So the root's class on the phone is the one `isBlinkRoot` expects. With the flag Disabled and Chrome
relaunched, the pad saw the selection again (`seeded from a fresh selection`), and `→ char` from `for` in a
body paragraph went `61 -> 62` in 1 gesture and 0.71 s. The flag was put back to Default afterwards.

**That same sitting found two defects.** From the heading's last word, `editor`, both
per-character asks were refused, so the END handle was placed by the node's average across the heading's
block-wide box, at x 2477 against glyphs ending near x 680. That press now refuses, which is confirmed on the phone ([*A block-level
node's `getBoundsInScreen`*](./handle-aim.md)). The grab was also inside
the pad's `✕`. The pad's pass-through relayout was logged 1 ms after the grab was dispatched, and the pad
window was destroyed 40 ms after the press ended. The pad stayed gone until a rebind. That half is fixed
(the entry after [*A press can carry the handle UNDER the pad*](./toolbar-and-overlap.md)).
