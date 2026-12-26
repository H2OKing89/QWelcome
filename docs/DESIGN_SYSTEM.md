# Hello by QKing Design System

This document defines the shared UI conventions for the Android app. Prefer the
components in `ui/components/` over styling Material components at individual
call sites.

## Spacing

Use a 4dp base grid. The common values have distinct roles:

| Spacing | Use |
| --- | --- |
| 4dp | Tight visual adjustment, icon-to-label correction |
| 8dp | Related inline controls and button groups |
| 12dp | Internal panel rhythm and compact list-item padding |
| 16dp | Screen edges, standard panel padding, section separation |
| 24dp | Separation between major sections |
| 32dp | Rare large separation or empty-state breathing room |

The use of both 12dp and 16dp is intentional: 12dp groups content inside a
compact component, while 16dp establishes screen and section structure.

## Colours And Corners

One colour, one meaning:

| Colour | Meaning |
| --- | --- |
| `primary` (lavender) | It can be tapped, or it is the one in use |
| `error` | Delete, discard, or something is wrong |
| `LocalCyberColors.success` | Done |
| `onSurfaceVariant` (grey) | Help texts, symbols that only decorate, menu dots |
| `onSurface` (white or black) | Titles and texts, and the arrow and symbols in the bar at the top |
| `secondary` and `tertiary` containers | Labels such as "New" and calm notes, never a control |

Never make a text paler with `alpha`: it must stay readable in the sun. Only what is switched off may be pale,
but not the line that says why it is off.

Take corners from `MaterialTheme.shapes`, never from a number: `small` (12dp) for buttons, fields and menus,
`medium` (16dp) for cards, `extraLarge` (28dp) for sheets and dialogs.

## Icons

No cloud: nothing in this app leaves the phone by itself. No two entries of one menu share a symbol.


Use these glyph sizes consistently:

| Size | Use |
| --- | --- |
| 16dp | Chips, compact metadata, trailing dismiss icons |
| 18dp | Inline status and dense row actions |
| 24dp | Standard toolbar and standalone action icons |

Interactive icon controls must retain a minimum 48dp touch target regardless of
glyph size. Icons that repeat adjacent text or selected-state semantics are
decorative and use a null content description. Icons that communicate unique
meaning require a localized content description.

## Components

- Use `NeonPanel` for grouped form or tool content.
- Use `NeonButton` for commands. Use `PRIMARY` once per action group,
  `SECONDARY` for alternatives, and `TERTIARY` for cancel, disclosure, and
  low-emphasis actions.
- Use `NeonOutlinedField` for string-backed form fields. Stateful multiline
  editors may use `BasicTextField` with the shared editor chrome.
- Use `NeonDiscardDialog` for unsaved-change confirmation.
- Use `NeonNote` for calm information about something the app did by itself. It leaves when the
  user carries on, so it has no close button. `NeonWarningBanner` is for things that need attention.
- Raw Material components remain appropriate for structural controls such as
  app bars, icon buttons, checkboxes, switches, chips, dropdown items, and
  dialog containers.

## Dialogs

Dialog actions follow the same hierarchy as screen actions:

- Confirm: `NeonButtonStyle.PRIMARY`
- Alternate action: `NeonButtonStyle.SECONDARY`
- Cancel or keep editing: `NeonButtonStyle.TERTIARY`
- Destructive confirm: primary style using `MaterialTheme.colorScheme.error`

Keep action labels short enough to wrap safely on compact screens and under
large font scaling.

## Scrolling And Editors

A screen-level `verticalScroll` is acceptable for forms containing single-line
fields. Do not place a multiline editor with its own scrolling behavior inside
that container. Multiline editing belongs in a dedicated dialog or un-nested
layout with `imePadding()`.

## Words

- The app is "Hello by QKing". "Hello" alone is fine inside a sentence. Always write "Wi-Fi".
- Sentence case everywhere: "Check for updates". Capitals only for names such as GitHub, QR and PDF.
- One word per thing: template, in use, your profile, network name, customer name. A missing detail is named like
  its button (`PLACEHOLDER_LABELS`).
- Errors say what happened and what to do: "Couldn't save your profile. Try again." No class names, bytes,
  JSON, HTTP or text of an exception. The log gets the kind of error, never what somebody pasted.
- The built-in message is the owner's text. Do not reword it.

## Feedback

- Confirm an action once, where it happened.
- A buzz tells the result: `haptic.worked()` when the app says that something worked, `haptic.failed()` when
  something is missing or failed. One tap gives one buzz at most, and a press alone gives none. No sounds.
- An Undo bar uses `SnackbarDuration.Long`. A new bar replaces the old one instead of
  queueing behind it, and the bar leaves as soon as Undo would overwrite something new.
- On the intake form, a message never takes the place of the Undo bar, because the previous
  customer's details would go with it. It appears as a toast instead.
- Ignore a repeat tap without a message when the first tap has already worked.
- When the app removes something by itself, say so where it was and keep the message until the next
  entry. A toast sent while the app is coming back is lost before anyone sees it. Leftover Wi-Fi options are
  the exception: they are reset without a message, because nothing of a customer was removed.
