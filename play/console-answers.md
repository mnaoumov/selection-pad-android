# Play Console answers

What to enter in the Play Console forms, written down once so the answers are consistent with the
listing, the in-app disclosure and the privacy policy — and so the next release does not have to
re-derive them. Each answer says why, because a reviewer's follow-up question is answered from the
reason, not from the checkbox.

## App content → Accessibility API (the Permissions Declaration)

**Is the app an accessibility tool (`isAccessibilityTool`)?** No.

The flag is for apps whose primary purpose is helping people with disabilities — screen readers,
switch access, braille. Selection Pad helps anyone who finds dragging a selection handle
imprecise, and that audience certainly includes people with motor impairments, but claiming the
flag would be arguable, and the ordinary declaration lane exists for exactly this kind of app. The
service config deliberately does not set it (`app/src/main/res/xml/accessibility_service_config.xml`).

**The form as the Console has it now** (filed by the owner, 2026-11-16, under Policy and programs →
App content → Accessibility services):

| field | answer |
| --- | --- |
| How the app uses the Accessibility API | App functionality |
| Does it collect or share sensitive data through the API | No |
| Video | https://www.youtube.com/watch?v=7wPNcEYCsR8 (unlisted) |
| Acknowledgement | ticked |

That form has no free-text field and no Submit button of its own. A saved declaration goes to
review with the next change set sent from **Publishing overview**. The two texts below were written
for an older version of the form, which had a free-text field. They stay as the answer to a
reviewer's follow-up question.

**Core functionality that uses the API:**

> Selection Pad moves the text selection in other apps, where no keyboard can reach — for example
> on a web page in a browser, where Android offers no cursor keys and the only way to adjust a
> selection is to drag its handle by finger. The app shows a small floating pad of buttons. Each
> press uses the Accessibility Service API to (1) read where the current selection starts and ends,
> from TYPE_VIEW_TEXT_SELECTION_CHANGED events and the on-screen bounds of the source node and of
> the selection toolbar window, and (2) dispatch a drag gesture (dispatchGesture) on the selection
> handle that the other app already shows, moving it by one character or one word. The pad itself
> is a TYPE_ACCESSIBILITY_OVERLAY window. No other API can do this: the accessibility selection
> actions do not work on non-editable text such as web page content, and an input method is only
> invoked for editable fields.
>
> In an editable text field the pad moves the selection by the field's own rules instead. On
> Android 13 and newer the service sets flagInputMethodEditor and, through
> AccessibilityService.getInputMethod(), sends the focused field the keys a keyboard extends a
> selection with: Shift with an arrow (a character or a line), Ctrl+Shift with an arrow (a word),
> Shift+Page Up or Down (a page), Ctrl+Shift+Home or End (the field's start or end). It reads back
> only the new selection offsets (InputMethod.onUpdateSelection). It never calls
> getSurroundingText, commitText, deleteSurroundingText or any other method that reads or changes
> the text. Where the selection's focus has to be the other end, it asks for the same range the
> other way round (ACTION_SET_SELECTION, or the input connection's setSelection). Without this, a
> field whose handles cannot be dragged, such as a code editor in a web page, could be stepped only
> by single characters.

**Data the service accesses, and what happens to it:**

> Only positions: selection offsets, text lengths and on-screen rectangles, including the rectangles
> of an app's own selection-handle views, which it finds by their resource ids. The service never reads
> the text content, and the keys it sends to a text field only move the selection, never change the
> text. None of it is stored, and nothing is transmitted — the app has no INTERNET
> permission, so it has no network access. Its only permission is POST_NOTIFICATIONS, for an optional
> notification that shows or closes the pad; it is off by default and requested only when the user
> turns it on in the app. The only thing
> the app keeps is its own pad settings (whether the pad was closed, docked or floating, where it
> was moved, whether the selection menu is hidden, whether the notification is on), in its private on-device preferences, so a
> restart of the service does not undo them.

**Prominent disclosure:** shown by the launcher activity (`MainActivity`) during normal use, before
the user is sent to Accessibility settings. It states what is accessed and why, and requires an
affirmative choice: *"I understand — open Accessibility settings"* or *"No thanks"*. Declining
leaves the service off. The review video shows it (see `review-video.md`).

The full text is on that consent step, with nothing collapsed, and it fits one screen without
scrolling. The launcher opens on the consent step until the user agrees (the app records the
consent) or the service is already on. After that it opens on its normal screen, which has an
**Accessibility disclosure** button that shows the same text on request (owner, 2026-11-11). Play
requires the disclosure before the access is granted, not on every visit, so the consent step is
the part the review covers.

**Video link:** the unlisted YouTube upload of the review video,
https://www.youtube.com/watch?v=7wPNcEYCsR8 (release 3, `versionCode` 3).

**The drawn-handle steps (2026-12-07) add `flagReportViewIds`** to the service config, so the pad can find
Moon+ Reader's own handle views by resource id. The data answer above names it; the release that carries
it goes out with the declaration saved again.

**The text-field key steps (2026-12-04) change the service config** (`flagInputMethodEditor`), the
disclosure, the service description and the privacy policy. The form's answers stay as they are:
the use is still app functionality, and nothing sensitive is collected or shared. The video above
predates the key steps and does not show them. The release that carries them goes out with the
declaration saved again, and with a new take of the video that shows one key step in a text field
after the disclosure (`review-video.md`), so the review sees the new disclosure text and the new use.

## App content → Data safety

- **Does the app collect or share any of the required user data types?** No.
- **Is all user data encrypted in transit?** Not applicable — the app transmits nothing. (The form
  only asks this when something is collected; answering "no data collected" skips it.)
- **Account deletion:** not applicable — there are no accounts.

Why "no" is accurate rather than convenient: Play defines *collection* as transmitting data off the
device. Data processed only on the device is not collected, and this app cannot transmit — it has
no INTERNET permission, which is enforced by the kernel rather than promised.

## App content → other declarations

| form | answer | why |
| --- | --- | --- |
| Privacy policy | URL of `play/privacy-policy.md` in the public repository | required for every app, and for any app using the Accessibility API. The form also asks for the link "within your app": the launcher screen's **Privacy policy** button opens the same URL with a VIEW intent, so no INTERNET permission is needed |
| Ads | No ads | there is no ad code |
| App access | All functionality is available without special access | no login, no account |
| Content rating | Utility / productivity questionnaire; no violence, no user-generated content, no sharing of location or personal information | it is a text-selection tool |
| Target audience | 13-15, 16-17 and 18 and over (13 and over) | the app is a tool anyone old enough to read a web page can use, so excluding teenagers would be untrue. Only an under-13 group puts the whole app under the Families policy, and none is ticked. The Console then says the app must comply whenever a child uses it, which it does by construction: no content, no ads, no data collected, no INTERNET permission |
| News app | No | |
| Government app | No | |
| Financial features | None | |
| Health | None | |

## Store listing

- **App name, short and full description:** `listing/en-US/`.
- **App icon, 512 × 512 PNG:** rendered from `graphics/icon.svg` (see `README.md`).
- **Feature graphic, 1024 × 500 PNG:** rendered from `graphics/feature-graphic.svg`.
- **Phone screenshots:** at least two; see `README.md` for how they are taken.
- **Category:** Tools.
- **Contact email:** the developer account's.
