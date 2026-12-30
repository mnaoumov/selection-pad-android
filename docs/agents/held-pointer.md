# Character steps, the held pointer, and how a drag lands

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
2026-10-30 the app's one permission is `POST_NOTIFICATIONS`, for the optional notification ([*Run the app*](./phone-install.md)).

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
it declines on the FIRST ask and answers on a later one ([character-rects.md](./character-rects.md)), and the primer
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
reproduces the header's shape lower down, as above. That count predates the toolbar-aware aim ([toolbar-and-overlap.md](./toolbar-and-overlap.md))
and has not been re-taken.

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

**A probe that misses a handle DESTROYS the selection.** There is no way to ask whether a pixel holds
a handle — only a drag moves one, and only a moved handle announces anything — so a search has to
touch. A touch that lands on the page instead collapses the selection to a caret, which means a scan
gets **at most one wrong guess**. Any acquisition-by-probing design has to survive that, or be sure
of its first attempt.

**"An event fired" is not proof that a handle was grabbed.** A collapsing selection announces a change
just as loudly as a moving one, which produced a confident false hit at a pixel holding no handle.
The signature of a real grab is that **one edge held while the other moved, and the range stayed
non-empty**.

**Do not track a handle by where the last drag was dropped.** A word-snap leaves the handle behind
the finger, so the error accumulates until it falls outside its own touch target: measured as nine
good steps and then nothing at all. Re-derive the position every step.

**A zero-length continuation that does NOT itself continue plays fine.** The old edge hold was
`continueStroke(moveTo(end), 0, holdMs, willContinue = false)`, and the 1200 ms hold reported
completed. It is a zero-length link that continues the chain that is refused (the held-pointer
entries above). The page scroll's stillness before the lift is exactly that final stroke.
