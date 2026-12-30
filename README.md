# Selection Pad

[![Buy Me a Coffee](https://img.shields.io/badge/Buy%20Me%20a%20Coffee-ffdd00?logo=buy-me-a-coffee&logoColor=black)](https://www.buymeacoffee.com/mnaoumov) [![License](https://img.shields.io/github/license/mnaoumov/selection-pad-android)](https://github.com/mnaoumov/selection-pad-android/blob/main/LICENSE)

Cursor and selection control for Android text that **no keyboard can reach** — text that is
selectable by touch but not editable: a web page in a browser, a reading view, a rendered document.

Android gives you a caret and arrow keys only inside an editable field. Everywhere else, adjusting a
selection means dragging a handle with your finger and hoping it lands on the right character. This
app gives that text the same precise, one-character-at-a-time control an editable field has.

<!-- markdownlint-disable MD033 -->
<a href="https://github.com/mnaoumov/selection-pad-android/blob/HEAD/play/screenshots/handset-1-chrome.png"><img src="play/screenshots/handset-1-chrome.png" alt="The pad docked over Chrome, with a phrase selected word by word" width="270"></a>

<a href="https://github.com/mnaoumov/selection-pad-android/blob/HEAD/play/screenshots/handset-demo.gif"><img src="play/screenshots/handset-demo.gif" alt="A selection walking four characters, then two words, one press of the pad at a time (sped up 3×)" width="270"></a>

<details><summary>More screenshots</summary>

<div>
<a href="https://github.com/mnaoumov/selection-pad-android/blob/HEAD/play/screenshots/handset-2-launcher.png"><img src="play/screenshots/handset-2-launcher.png" alt="The app's own screen, where the settings are" width="270"></a>
<a href="https://github.com/mnaoumov/selection-pad-android/blob/HEAD/play/screenshots/tablet7-1-chrome.png"><img src="play/screenshots/tablet7-1-chrome.png" alt="The pad docked over Chrome on a tablet" width="270"></a>
<a href="https://github.com/mnaoumov/selection-pad-android/blob/HEAD/play/screenshots/tablet7-2-launcher.png"><img src="play/screenshots/tablet7-2-launcher.png" alt="The app's own screen on a tablet" width="270"></a>
</div>

</details>
<!-- markdownlint-enable MD033 -->

## How it works

The obvious approach does not work, and establishing that is most of what this repo knows.

**Accessibility selection actions stop at the editable-text boundary.** `ACTION_SET_SELECTION` and
the movement-granularity actions are exactly the API for this, and Chrome's page nodes refuse them:
they report `sel=false edit=false`, `performAction` returns `false`, and granularity-with-extend
returns `true` while moving nothing. That was measured on a real device, not inferred, and it rules
out the entire action-based route.

**So the app drives the target app's own selection UI instead.** An accessibility service
synthesises the touch gestures a person would make — `dispatchGesture` performs the long-press that
starts a selection, then drags the resulting handle by an exact number of pixels. Where the handles
are comes from `TYPE_VIEW_TEXT_SELECTION_CHANGED` events (character offsets plus the source's screen
bounds) combined with the node tree. **No screenshot analysis is involved.**

That gesture half generalises across surfaces — it was measured working in Chrome, Obsidian's
editing and reading views, Google Keep, Google Docs and Gecko via Tor. The *observation* half does
not generalise as cleanly: Google Docs, for instance, fires no selection event at all, so the app
falls back to reading the node tree.

**In a text field that is being edited, the pad sends keys instead (Android 13 and newer).** The
service is also an input method beside the keyboard (`flagInputMethodEditor`), and sends the focused
field the keys a desktop keyboard extends a selection with: Shift with an arrow for a character or a
line, Ctrl+Shift with an arrow for a word, Shift+Page Up or Down, and Ctrl+Shift+Home or End. The
field moves its own selection by its own rules and reports the new offsets back, so a code editor in
a web page, whose handles cannot be aimed at, gets word, line and page steps too. The keys never
change the text, and the service reads none of it.

A floating pad provides the controls: move by character, word, line or page, move either edge, and swap which
edge is moving. The app's own screen opens with a short how-to, and the pad's top-left corner says what to do next. The pad's `⚙ app` button opens the app's own screen, where the settings are. A Quick Settings tile shows or hides the pad from the notification panel, so does
an optional ongoing notification you turn on in the app (a tap on it shows or hides the pad, and its Settings button opens the app). The
system's accessibility button does not: a shortcut you give Selection Pad in Accessibility settings turns the whole service off and on, so while you have one the app shows the steps to remove it, and says so when a shortcut has turned the pad off. The pad hides while the
phone is locked, so it never shows on the lock screen, and comes back after you unlock if it was showing.

## Repository layout

| path | what it is |
| --- | --- |
| `app/` | the product — the accessibility service, the handle locator and the floating pad |
| `spike/` | a throwaway, adb-driven diagnostic service. **Not app code**, never promoted |
| `play/` | the Google Play listing: text, privacy policy, declaration answers, store graphics |

`app/` and `spike/` are **separate Gradle projects** with separate wrappers; the root `settings.gradle.kts`
deliberately does not include `spike/`. The spike is kept because it is how every mechanism above
was measured, and how the next one will be.

## Building

```
./gradlew phone
```

That builds the debug APK, installs it on the attached phone and turns the pad on. It ignores
emulators; with more than one phone attached, pick one with `-Pserial=<serial>`. To build only, run
`./gradlew :app:assembleDebug`, then install by hand and enable **Selection Pad** in Settings →
Accessibility.

`minSdk` is 26 (Android 8.0), `targetSdk` 36, application id `dev.mnaoumov.selectionpad`. Below Android 13 the app cannot offer its Quick Settings tile, so you add the tile by hand, and the notification needs no permission. Below Android 10 the tile shows no subtitle.

A release bundle for Google Play is `./gradlew :app:bundleRelease`; `play/README.md` covers the upload
key, which lives outside the repository, and everything else the listing needs.

### Turning the service on after `adb install`

Settings > Accessibility > Downloaded apps > Selection Pad has the service's switch, and turning it on
goes through Android's own "full control" dialog. That holds for an `adb install` too: on the
OnePlus 15 (2026-11-11) no restricted-setting block appeared. `scripts\pad.ps1 on` does the same from
the command line. `docs/agents/phone-install.md` has the measurement.

## Permissions

The service declares `canPerformGestures` — that is the whole mechanism — and
`flagRetrieveInteractiveWindows`, which is needed to locate the floating selection toolbar when a
node's bounds do not hug its text. It also declares `flagInputMethodEditor`, for the key steps in a
text field above; it sends only selection keys through it, never text. `flagReportViewIds` lets it find
an app's own selection-handle views by their resource ids (Moon+ Reader's `dot1` and `dot2`), whose
boxes it drags; it reads no text there.

It deliberately does **not** claim `isAccessibilityTool`. This is an ordinary app on the ordinary
distribution lane; claiming that flag would be arguable and risky.

The app requests **no INTERNET permission** and has never had one. Its one permission is
`POST_NOTIFICATIONS`, for the optional ongoing notification that shows or closes the pad. That
notification is off by default, and Android asks for the permission only when the user turns it on
in the app.

## Status

Working and measured on a physical device. The selection loop closes: a press moves the selection by
exactly one character or one word, and the app verifies the result rather than assuming it.

`AGENTS.md` carries the build mechanics and an index of `docs/agents/`, which has the measured behaviour of each surface and the
gotchas — including several claims that looked obvious and turned out to be false when measured.

## See also

| Project | Features | How `Selection Pad` differs |
| --- | --- | --- |
| [`CleverKeys`](https://github.com/tribixbite/CleverKeys) | An Android keyboard; TrackPoint-style cursor navigation; clipboard history; swipe typing | Same goal inside editable fields: a keyboard reaches only a focused text field; this one moves the selection in text that can be selected but not edited, such as a web page; it is not a keyboard |
| [`Hacker's Keyboard`](https://github.com/klausw/hackerskeyboard) | A full PC-style keyboard with arrow, Ctrl and Shift keys | Same goal inside editable fields: its arrows move the caret and selection only where a text field has focus; this one works on text that has no field |
| [`Universal Copy`](https://play.google.com/store/apps/details?id=com.camel.corp.universalcopy) | An accessibility service that copies text from any app, including apps that block selection; OCR of text in images; detection of addresses, emails and phone numbers; quick actions such as translate and share; a scroll mode across screens | Different approach: it reads the screen's text and offers it in its own picker; this one never reads the text, and moves the app's own selection one character or word at a time |
| [`Unexpected Keyboard`](https://github.com/Julow/Unexpected-Keyboard) | A lightweight Android keyboard; arrow keys and modifiers reached by swiping on a key | Same goal inside editable fields: it reaches only a focused text field; this one works where no keyboard appears |
| [`Voice Access`](https://support.google.com/accessibility/android/answer/6151854) | Voice control of Android; its text-editing commands select a word or phrase, select to the beginning or end, and move the cursor by characters, words or lines | Different input: spoken commands, listed for text editing; this one is an on-screen pad that drives the target app's own selection handles, with no voice |

Last searched for similar projects on 2026-11-27.

## Licence

MIT. See [LICENSE](LICENSE).

## Support

<!-- markdownlint-disable MD033 -->

<a href="https://www.buymeacoffee.com/mnaoumov" target="_blank"><img src="https://cdn.buymeacoffee.com/buttons/v2/default-yellow.png" alt="Buy Me A Coffee" height="60" width="217"></a>

<!-- markdownlint-enable MD033 -->

### Filing an issue (for AI agents and humans)

Open issues through the [issue forms](https://github.com/mnaoumov/selection-pad-android/issues/new/choose), not as blank issues.

Filing from the CLI or the API (`gh issue create --body`, or an AI agent filing for you) skips the form, and `gh issue create --template` cannot load an issue form. In that case, open the matching form in [`.github/ISSUE_TEMPLATE/`](https://github.com/mnaoumov/selection-pad-android/tree/HEAD/.github/ISSUE_TEMPLATE), copy every field as a `### <label>` heading in the form's order, and fill in each one. Always state the version you used and your operating system.
