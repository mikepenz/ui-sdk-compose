---
title: Controlled and uncontrolled
description: Who owns a component's value: null means uncontrolled, callbacks run first and receive ChangeDetails with a reason, a source and cancel().
section: guides
order: 3
---
Every stateful component follows ui-sdk's ownership rules. They are the same for `Switch`, `Tabs`, `Select`, `Slider`, `Popover` and the rest.

```viz controlled
Input -> onXChange(value, details) runs first -> details.cancel() stops here -> uncontrolled: the component writes; controlled: you pass the new value back.
```

## The rules

| Rule | Detail |
|---|---|
| `null` means uncontrolled | Pass `value` / `checked` / `open` / `page`… as non-null to control it. `defaultX` seeds the uncontrolled state once. |
| Callback first | `onXChange(value, details)` runs **before** any write. |
| `details.cancel()` | Uncontrolled: the write is skipped. Controlled: the component never writes; you "cancel" by not applying the value in your handler. In both cases calling `cancel()` makes the code that asked (a controller method, `change(...)`) see that the change was refused. |
| Same value, no event | Setting the current value again does not call the callback. |
| Controlled must echo | In controlled mode the UI only changes when you pass the new value back. |
| Reasons and sources | `details.reason` is a per-component enum, `details.source` a `ChangeSource`. |

`ChangeSource` has seven values: `Mouse`, `Touch`, `Pen`, `Keyboard`, `Virtual`, `Programmatic`, `Agent`. Reasons are per component: `SwitchReason.Press`, `TabsReason.ListNavigation`, `SelectReason.ItemPress`, and for everything popup-based the shared `PopupReason` (`TriggerPress`, `EscapeKey`, `OutsidePress`, `FocusOut`, `ClosePress`, `Imperative`, …). A `PopupReason` has an `.id` such as `"escape-key"`. The imperative controller reports `Imperative`; the form controls' write methods take a `reason` to report instead. `FormSubmit`, `Reset` and `Restore` come from a [Form](/guides/forms). `FindInPage` has no equivalent here (see [Known gaps](/guides/known-gaps)).

## Uncontrolled

The component owns the state. Use the callback to observe, and read `details.reason` and `details.source` to react differently to a click and a key press:

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsGuidesTest.kt#uncontrolled-switch"
```

A mouse click reports `(true, SwitchReason.Press, ChangeSource.Mouse)`; Space on the focused switch reports the same with `ChangeSource.Keyboard`.

## Refusing a change in uncontrolled mode

Call `details.cancel()` inside the callback. The write is skipped, so the UI stays as it was:

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsGuidesTest.kt#cancel-uncontrolled"
```

## Controlled

You store the value. The callback proposes a new value; applying it is your decision, so refusing a change is simply not applying it:

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsGuidesTest.kt#controlled-switch"
```

While `allowed` is `false` a click changes nothing; once it is `true` the same click is applied and echoed back.

### Typed values and owners that answer late

:::: details Text, number, date, code and token fields
A text, number, date, code or token field shows a key before its owner has answered. An echo of an earlier key never overwrites newer ones, any other new value wins, and `details.cancel()` refuses at once. An owner that says nothing has refused too: 500 ms after the last key or answer its value is written back. `LocalOwnerAnswerTimeout` (`components.common`) sets that wait for a subtree; `Duration.INFINITE` never takes silence for a refusal, which is for owners that may take any time, such as a value that goes through a flow and a repository:

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsGuidesTest.kt#late-owner"
```

A change made by an [agent](/agents/bridge) waits two frames only, so that the agent learns at once whether the value took.
::::

### Controlled `null`

:::: details Controlled(null): controlled and empty
Where `null` is a legal value (nothing selected, an empty field), the parameter is `Controlled<T?>` (`compose.change`): `null` leaves the component uncontrolled, `Controlled(null)` is controlled and empty. Never `x?.let(::Controlled)`: an empty `x` would hand the value back to the component. Selects take it too (`value = Controlled(key)`); multiple choice and `DateSelection.Empty` need no wrapper.
::::

## Commit callbacks

Continuous controls (Slider, color areas, drag) call `onValueChange` on every step and `onValueCommit(value, CommitDetails<Reason>)` **once** when the interaction ends (drag released, Enter or blur, code completed). Persist on commit, preview on change.

## Open state of popups

Popup components use `open` / `defaultOpen` / `onOpenChange(open, ChangeDetails<PopupReason>)`, and `onOpenChangeComplete(open)` after the transition. `dismissible = false` plus `onDismissAttempt` refuses Escape, outside press and focus-out; explicit Close parts and the controller still close it. See [Popups and layers](/guides/popups-and-layers).

## Controllers

A controller is an imperative handle for code that is not part of the composition (a toolbar button, a shortcut, a test). Create it with `rememberXController()`, pass `controller = c`, and call through it:

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsGuidesTest.kt#switch-controller"
```

`controller.call { api -> … }` returns `null` (and does nothing, never throws) until the component has attached. Write methods on the API return `false` when the change was canceled or ignored, and report the reason `Imperative` with source `Programmatic`.

## Writing your own controllable value

:::: details rememberControllable
Components you build use `rememberControllable(value, defaultValue, onChange)`: read `state.value`, write only through `state.change(newValue, reason, source)`. It calls the callback first, writes when uncontrolled and not canceled, and returns `false` for "no change or canceled". `state.request(...)` tells those apart (`ChangeResult.Unchanged`, `Refused`, `Requested`), and `rememberControllable(..., controlled = true)` keeps a `null` value controlled. [Build your own component](/guides/build-your-own-component) shows it in a complete component.
::::
