# Selection Pad — Privacy Policy

*Effective 2026-12-04. Applies to the Android app **Selection Pad** (`dev.mnaoumov.selectionpad`).*

## The short version

Selection Pad collects nothing and sends nothing, and the only thing it stores is its own pad
settings. It cannot connect to the
internet at all: the app has **no internet permission**, so the operating system itself prevents it
from sending anything off the device. The only permission it can ask for is permission to show a
notification, and it asks only if you turn that notification on.

## What the app accesses, and why

Selection Pad is an **accessibility service**. It uses Android's Accessibility Service API for one
purpose: moving the text selection in other apps, where no keyboard can reach — for example on a
web page in a browser.

While you have the service turned on, it uses that access to:

- **Receive selection-change events** from the app in front of you. From these it uses the
  *position* of the selection: where it starts and ends, as character counts and as rectangles on
  the screen.
- **Look up the on-screen position and size** of the text element holding the selection, and of
  the selection menu the other app shows, so it knows where that app's selection handles are. Where
  an app draws its handles as views of its own (Moon+ Reader), it finds those two views by their
  names in that app and uses only their position on the screen.
- **Perform touch gestures** — a drag on a selection handle, or a long press — once per button you
  press on the pad, to move the selection exactly as your own finger would.
- **Ask a text field to move its selection**, by its start and end positions, where the field has
  no handle to drag.
- **Send keys to the text field you are editing** (Android 13 and newer), once per button you press:
  the keys a keyboard extends a selection with — Shift and Ctrl held with an arrow, Page Up, Page
  Down, Home or End. For this Android lets the service act as an input method beside your keyboard,
  and an input method could read the field's text or type into it. Selection Pad does neither: it
  sends only those keys, which move the selection and never change the text, and the field tells it
  only where the selection now starts and ends.

It **does not read the text** you select or any other text on screen. It uses the *length* of a
text element, the *positions* of the selection and the *rectangles* its characters occupy, never
the characters themselves. It never types, pastes or deletes anything.

## What the app stores

Nothing of the above. It keeps the position of the current selection in memory only while it is
working on it, and no file, database or setting holds any of it.

The one thing it does store is **the pad's own settings**: whether you closed the pad, whether it
is docked or floating, where you moved it, whether the other app's selection menu is hidden, whether
the app has offered its Quick Settings tile, and whether you turned its notification on.
These sit in the app's private storage on your device, so that they survive Android restarting the
service, and are removed when you uninstall the app. They say nothing about any text or any other
app.

The app writes diagnostic lines to the device's system log (logcat), as Android apps commonly do.
Those lines contain only numbers — offsets, pixel positions and timings — never text, and the app
does not read or transmit them.

The app also keeps a short record of its own service starting and stopping (times, process numbers
and the reason Android gives), in its private storage, so that a problem can be diagnosed after the
system log has rotated. It holds no text. It leaves the device only if you tap **Share diagnostic
log** and pick an app to send it with yourself. The shared text also names the app version, the
Android version and the device model.

## The optional notification

If you turn it on in the app, Selection Pad shows an ongoing notification with a button that shows
or closes the pad. Android asks you to allow notifications first; that is the only permission the
app ever asks for, and you can say no. The notification says only whether the pad is shown. It is
drawn by your phone and is never sent anywhere. Turning the switch off removes it.

## What the app shares

Nothing, with anyone, unless you share the diagnostic log yourself as above. There is no network access, no analytics, no advertising, no crash
reporting and no third-party code that could do any of these.

## Your control

The service does nothing until you turn it on yourself in **Settings → Accessibility**, after the
app has explained what it does and you have agreed. Turning it off there stops it completely.
Uninstalling the app removes it entirely.

## Children

Selection Pad is not directed at children and collects no information from anyone.

## Changes

If this policy ever changes, the new version will be published at this same address with a new
effective date. Because the app has no internet access, any change to what it can do requires a
new version of the app that you install yourself.

## Contact

Questions about this policy: open an issue on the project's public repository, or use the
developer contact address shown on the app's Google Play listing.
