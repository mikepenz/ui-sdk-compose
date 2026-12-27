---
title: Observing changes and undo
description: Hear every change the controls ask for, undo them with a history, and tell an assistant's edits from the user's.
section: guides
order: 3
---
Every change a control asks for goes through `ChangeDetails` (see [Controlled and uncontrolled](/guides/controlled-and-uncontrolled)). `ObserveChanges(observer) { }` hears all of them below it in one place, like ui-sdk's `observe`, and `HistoryRecorder` is an observer that can put values back:

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsP5Test.kt#p5-observe"
```

## What is reported

An `ObservedChange` carries the control's `ref`, `label` and `component`, the state `key`, the new and `previous` value, the `reason` (and its kebab-case `reasonId`), the `source` and a `restore` function. Canceled changes are not reported, and neither are values your app sets itself.

- **Reported:** every component's value or state: the `rememberControllable` components (keys `value`, `checked`, `pressed`, `open`, `page`, ...), slider, number, OTP, date, time, color and token inputs, date picker, calendar, rating, carousel (`page`), text fields, the `open` state of popups, the text of search boxes (`query`) and the `:compose` behaviors: reorder, transfer, tree reorder, move, resize, area, spans, tree, selection, cell range, preview, scroll picker, inline edit and input history.
- **Not reported:** resizable panels, toasts, preferences, carousel autoplay on/off, and state you own yourself (the `TextFieldState` of `TriggerMenu` and `ToolbarInput`). Report them with `rememberChangeReporter().report(value, previous, details)`.
- **Secrets:** `PasswordInput`, `OtpInput` and an `Input` with a password keyboard type report `"[redacted]"` and cannot be restored. Mark anything else, such as a card number, with `ChangeScope(redacted = true)`.
- **History** records `value`, `checked` and `pressed` by default, so opening a popup or typing in a search box is not an undo step. Pass `History(keys = ...)` to change that.
- **Undo** needs a `restore`, which spans and tree reorder don't offer. It works while the control is on screen; a controlled one gets an ordinary `onValueChange` (the same reason, or `Restore` for slider, inputs, date and color controls) and may refuse.

`ChangeScope(ref, label, component, redacted)` names one control; with `redacted = true` its values arrive as `"[redacted]"` and cannot be restored, also under a `ChangeScope` nested inside it. Without a scope each control gets a ref of its own and no `label` or `component`. Put `ObserveChanges` **above** `PopupHost`, so popup content is heard too.

## Sources and events

`withSource(ChangeSource.Agent) { ... }` tags every change made inside the block, whatever the control would have reported. `HistoryRecorder.undoSource(ChangeSource.Agent)` then takes back only those. The block runs synchronously on the UI thread; a change made later, from a coroutine or callback started inside it, is not tagged.

For changes made with a key in the `:compose` behaviors, `details.event` holds the key event.
