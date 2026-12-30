# The pad's window: taps, the toolbar mask, docking, minimising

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

**The box is never drawn over the pad (2026-12-30).** Chrome puts its toolbar partly under the docked pad when the END sits just
above the pad, as after a `⇟ page`. The box used to cover the whole toolbar there, so it hid the status line and most of the
header, the button its own label names included (seen on the phone on 2026-12-29, toolbar at about y 2150..2300, pad from y 2180).
The mask's window is still the whole toolbar, but `ToolbarMask.Cover` leaves the pad's rectangle (`Pad.screenBounds`) undrawn. So a
small pad in the middle of a toolbar still has both ends covered. The label goes into the biggest piece left
(`ToolbarMask.labelPiece`), and a cut piece under 140 x 20 sp gets no label (`labelFits`): it reads as part of the pad's edge. A
toolbar wholly under the pad gets no box. The log line names the cut: `mask -> Rect(...), less the pad's Rect(...)`.
Measured on the rig (720x1520, Chrome, `play/screenshots/page.html`), each with a screenshot:

| pad | toolbar | what showed |
|---|---|---|
| docked at the bottom, clear of it | `(32,689)-(515,785)` | the whole toolbar covered, with its label (the control) |
| docked at the bottom from y 1152, after `⇟ page` | `(32,1091)-(515,1187)` | 61 px above the pad, whole label, header readable |
| floating, y 363..1170 | the same | 17 px strip below the pad, no label |
| floating, y 363..1170 | `(32,351)-(515,447)` | 12 px strip above the pad, no label |
| minimised and floating, x 0..176 | the same | the label moved into the right-hand piece |
| docked at the top, y 159..479 | the same | nothing drawn |

The mask is `FLAG_NOT_TOUCHABLE`, deliberately: the toolbar sits right beside the selection, which is
where the handles are, and a touchable overlay there would eat the service's own gestures. So the
hidden toolbar is still pressable blind — masking hides it without disabling it.

**Closing the pad hides the overlay and leaves the service connected**, on purpose. The `✕` at the
right of the status line hides the pad and nothing more. It was written while the Accessibility
switch was missing ([phone-install.md](./phone-install.md)), when `disableSelf` would have stranded the user behind it, needing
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
  flow-control gotcha under [*The test rig*](./test-rig.md)). The rig's boot is still the only place it has fired.
- **The header buttons are only as wide as their captions, but at least 48 dp.** Four `Button`s at
  their default 88 dp minimum took 308 px each, so the status line was a 40 px column, its text wrapped
  a letter a line, and the pad grew to half the screen.
- **A press works with the pad at the top:** `→ char` from `charlie` went `19 -> 20` in 5 gestures, the
  `TextView` word-snap cost recorded in [held-pointer.md](./held-pointer.md). `contentBand` already cuts a pad off whichever edge it is on,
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
