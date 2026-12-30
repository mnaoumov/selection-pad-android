# Project history: the closed work, the open work, and the spikes' verdicts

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
(two block-step cases, in [block-steps.md](./block-steps.md), both fixed on the rig: the step into a row of several nodes is confirmed on the phone, and `word →` onto a block's trailing `.` is confirmed there too, with the block step that follows it; the toolbar under a paged handle is fixed and confirmed on the phone, which
found four more under [*Page, start and end*](./page-steps.md): a collapsing top bar read as the document's edge (fixed on the rig, which cannot show the collapse; on the phone, page and end now run to the article's real end, but the collapse did not recur, so the fix's own branch is unexercised; with the omnibox already hidden, a short `⇞ page` scroll still read as the edge there, and now the page must also stop listing that scroll direction, fixed on the rig; on the phone the scroll then ran in full, so the short case did not recur), `start` ending
blind on an image (fixed on the rig; on the phone the move off the image landed on a hidden header button, and the walk now skips controls, which is fixed on the rig and confirmed on the phone; a page step that reaches the top used to land on the image itself, and every page drag now holds and moves off it, fixed on the rig and confirmed on the phone; a `start` from the page's top used to set off Chrome's pull-to-refresh, and now does not swipe at all, which is fixed on the rig and confirmed on the phone), a START handle at the left margin (inside OxygenOS's own edge-gesture strip; the pad now names that instead of failing silently, confirmed on the phone at both margins, and such a press now stops at the first swallowed touch-down, fixed on the rig and confirmed on the phone, which also showed that the strip lets through a grab whose first move is vertical; every zone touch-down now rises past the slop first, and margin steps work on the phone at both margins), and a swipe that can open a heads-up notification (no touch-down lands in another app's window now; fixed on the rig and confirmed on the phone, where the pass also found that a press after a hand scroll can grab at a node's pre-scroll position, which now refuses instead, fixed on the rig and confirmed on the phone); the blind pad on Android 36.0 now names the Chrome flag that fixes it, confirmed on the phone; a
heading's block-wide box taken for its text now refuses instead of aiming, fixed on the rig and confirmed on the phone, in [handle-aim.md](./handle-aim.md); the grab that closed the pad through its own
`✕` is fixed on the rig and confirmed on the phone); and Play distribution. The test rig is now a repo asset — see [*The test rig*](./test-rig.md).

A handle inside a **wrapped** node was on that list and is no longer: the row it needs comes from the
platform's own per-character rectangle, which Chrome does supply for page content once the node has
been asked twice, for every character except the space a line wraps at (read from its neighbour). The gotcha that said otherwise had stood since the first spike and was the costliest
thing in these files; it is rewritten in [character-rects.md](./character-rects.md), with the measurement.

The boundary rework itself was measured on the rig on 2026-09-23: the long-press seed, the retrace and
both halves of the no-poisoning guard all hold, and the `word ←`-collapses-onto-the-anchor claim that
sat in these files unmeasured turned out to be false. All of it is in [word-steps.md](./word-steps.md).

**The application id was `dev.mnaoumov.asc` until 2026-10-30**, and the repo was `android-selection-control`. Log lines quoted in these files from before that date carry the old id; every command here uses the new one. Internal names (`AscAccessibilityService`, the `ASC` log tag, the `asc_test` AVD, the `ascUpload*` properties) kept their `asc`, because Play binds none of them.

Nothing about this project's plan lives here — `AGENTS.md` and `docs/agents/` hold build, run and measured mechanics only.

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
 (measured 2026-11-11, [*Run the app*](./phone-install.md)). Play policy
 itself is not the obstacle the first spike assumed — it "permits the use of the AccessibilityService API across a
 wide range of applications", with a declaration-and-disclosure lane for apps that are not
 `isAccessibilityTool`. See `the gesture spike's notes` for the policy read and the precedent.
