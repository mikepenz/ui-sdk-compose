---
title: Input
description: A single-line or multiline text field on BasicTextField with a cancelable value protocol, an InputGroup and a clear button.
section: components
group: Forms
order: 30
react: https://ui-sdk.dev/docs/react/components/input
---

# Input

`Input` is an unstyled text field, single-line or multiline, built on `BasicTextField`. It follows the ui-sdk value protocol: `value` makes it controlled, `defaultValue` seeds it, and `onValueChange(text, details)` runs **before** the state changes and may call `details.cancel()` to refuse the change. `Escape` empties a filled field. `InputGroup` wraps an `Input` with text and buttons around it, and `InputClear` is a ready-made clear button.

## Installation

```kts
implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1")
```

```kotlin
import com.mikepenz.uisdk.components.button.Button
import com.mikepenz.uisdk.components.input.Input
import com.mikepenz.uisdk.components.input.InputApi
import com.mikepenz.uisdk.components.input.InputGroup
import com.mikepenz.uisdk.components.input.InputReason
import com.mikepenz.uisdk.components.input.InputState
import com.mikepenz.uisdk.components.input.rememberInputController
import com.mikepenz.uisdk.core.token.SubmitShortcut
```

## Composition

```text
InputGroup                      slot "input-group"
├── Input                       slot "input"         decorationBox(inner, InputState)
└── InputClear                  slot "input-clear"   content(InputState)   (InputGroupScope member)
```

`Input` also works on its own. `InputClear` is only available inside an `InputGroup` (it is a member of `InputGroupScope`).

## Usage

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#input-basic"
```
`decorationBox` wraps the inner text field: draw the border, placeholder and icons there and call `inner()` exactly once.

### Controlled

Pass `value` and update it from `onValueChange`. The field shows whatever the parent stored, so the parent may rewrite the text (here: upper case) or refuse a change by not storing it.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#input-controlled"
```
### Refusing a change

For an uncontrolled field, `details.cancel()` reverts the change.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#input-cancel"
```
### Submit

`onSubmit` runs when Enter is pressed (the hardware keyboard equivalent of the IME action; set the IME action label with `keyboardOptions`).

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#input-submit"
```
### Read-only, disabled, invalid

`readOnly` fields are focusable but take no input; `disabled` fields are not focusable; `invalid` exposes the semantics `error`. All three are visible in `InputState` for styling. Inside a [Field](/components/field), `disabled` and `invalid` follow the field.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#input-states"
```
### Group and clear button

`InputClear` empties the group's `Input` with reason `ClearPress` and keeps focus in it. It is composed only while there is text to clear (not while the input is empty, disabled or read-only), and its content receives the input's `InputState`. Pressing the group's own area also focuses the input.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#input-clear"
```
### Controller

`rememberInputController()` gives imperative access. `controller.call { ... }` runs on the attached `InputApi` and returns `null` while no field is attached; write methods return `false` when the change was canceled.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#input-controller"
```
### Transformations

`inputTransformation` and `outputTransformation` are the foundation `BasicTextField` transformations: the first filters what is typed (refused changes never reach `onValueChange`), the second changes what is displayed without changing the value.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#input-transformation"
```

### Multiline

`Input(multiline = true)` is ui-sdk's `Textarea`: the same value protocol, state, controller and slot. `rows` is the visible line count.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#textarea-basic"
```
#### Submit with Enter

With `submitShortcut = SubmitShortcut.Enter`, Enter calls `onSubmit(text)` and Shift+Enter inserts a newline. Without `onSubmit` (or without a shortcut) Enter always inserts a newline.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#textarea-submit"
```
#### Submit with Cmd/Ctrl+Enter

With `SubmitShortcut.ModEnter`, Enter inserts a newline and Ctrl+Enter submits (Cmd+Enter on Apple platforms: `UiSdkRoot` detects it; without it or `ProvideIsApple` the default is "not Apple").

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#textarea-mod-enter"
```
#### Auto-resize

With `autoResize` the field grows with its content between `rows` and `maxRows`, then scrolls.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#textarea-auto-resize"
```
Enter is a newline unless a `submitShortcut` says otherwise, Ctrl/Cmd follows `SubmitShortcut`, and `Escape` does not clear a multiline field. Agents get `input.setValue` with lines and tabs (at most 10000 characters).

### In a Form

Inside a [Form](/guides/forms) it is submitted under its `name`, a `required` one blocks submission while it has no value, and a form reset returns it to its default (reason `Reset`). Without an `onSubmit` of its own, Enter submits the form.

## Own elements

`InputGroup` and its addons take `render`, which draws their element with your own composable: put the given `modifier` on exactly one element and call `content` inside it (`PartRender<S>`, where `S` is the state the part's `content` gets). That element is then this part of this instance: slot, role, state, keys, press and focus come with the `modifier`, so give it no click or focus of its own. The part's `modifier` parameter, and marks in it such as `agentSecret()`, stay on a node around your element. `Input` takes a `TextPartRender`, which gets the `modifier` for the text field and a `UiTextBinding` with everything else it needs. See [Build your own component](/guides/build-your-own-component).

## Styling

| Slot (`uiSlot`) | Part | State |
|---|---|---|
| `input` | the text field (the node that carries the editable text) | `InputState` via `decorationBox` |
| `input-group` | `InputGroup` root | `InputGroupState` (`filled`, `disabled`, `readOnly`) |
| `input-clear` | `InputClear` | `InputState` |

`InputState`: `filled` (has text), `disabled`, `readOnly`, `required`, `invalid`, `interaction` (`InteractionState`: `hovered`, `pressed`, `focused`, `focusVisible`, `selected`, `disabled`, `dragging`, `pressOffset`). Style the text with `textStyle` and `cursorBrush`, the box with `decorationBox` or `modifier`.

## API Reference

### `Input`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | Applied to the text field. |
| `value` | `String?` | `null` | Non-null makes the field controlled. |
| `defaultValue` | `String` | `""` | Initial text when uncontrolled. |
| `onValueChange` | `((String, ChangeDetails<InputReason>) -> Unit)?` | `null` | Called before the change is applied; `details.cancel()` refuses it. |
| `disabled` | `Boolean` | `false` | Also true when the enclosing `Field`/`FieldSet` is disabled. |
| `readOnly` | `Boolean` | `false` | Focusable, not editable. |
| `required` | `Boolean` | `false` | Exposed in `InputState`; marks the enclosing `Field` required. |
| `invalid` | `Boolean` | `false` | Marks invalid (also true when the enclosing `Field` is invalid). |
| `multiline` | `Boolean` | `false` | Several lines (ui-sdk `Textarea`). |
| `rows` | `Int` | `3` | Multiline: visible lines (minimum height). |
| `autoResize` | `Boolean` | `false` | Multiline: grow up to `maxRows` (at least `rows`). |
| `maxRows` | `Int?` | `null` | Multiline. |
| `submitShortcut` | `SubmitShortcut?` | `null` | Multiline: `Enter` (Shift+Enter is a newline) or `ModEnter` (Cmd/Ctrl+Enter submits). |
| `keyboardOptions` | `KeyboardOptions` | `KeyboardOptions.Default` | Keyboard type, IME action, capitalization. |
| `onSubmit` | `((String) -> Unit)?` | `null` | Runs on Enter / the keyboard action; multiline: on the `submitShortcut`. |
| `inputTransformation` | `InputTransformation?` | `null` | Filters typed text. |
| `outputTransformation` | `OutputTransformation?` | `null` | Changes displayed text only. |
| `textStyle` | `TextStyle` | `TextStyle.Default` | |
| `cursorBrush` | `Brush` | `SolidColor(Color.Black)` | |
| `name` | `String?` | `null` | Name the value is submitted under in a [Form](/guides/forms) (else the `Field`'s name). |
| `controller` | `Controller<InputApi>?` | `null` | From `rememberInputController()`. |
| `decorationBox` | `@Composable (inner: @Composable () -> Unit, state: InputState) -> Unit` | `{ inner, _ -> inner() }` | Wraps the inner field. |

### `InputGroup`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | Applied to the group root. |
| `content` | `@Composable InputGroupScope.(InputGroupState) -> Unit` | required | |

`InputGroupScope.InputClear(modifier = Modifier, content: @Composable (InputState) -> Unit)`.

### `InputReason`

| Value | When |
|---|---|
| `InputChange` | The user typed, pasted or deleted. |
| `ClearPress` | Escape or `InputClear` emptied the field. |
| `Reset` | `FormHandle.reset()`. |
| `Imperative` | `InputApi.setValue` / `clear`. |

### `InputApi` (controller)

| Method | Description |
|---|---|
| `value: String` | The current text. |
| `setValue(value: String, reason = Imperative): Boolean` | Replaces the text, reporting `reason`; `false` if canceled or unchanged. |
| `clear(reason = Imperative): Boolean` | Empties the field. |
| `focus()` | Focuses the field. |

`TextEntry` and `rememberTextEntry(value, defaultValue, onValueChange, filter)` are the building blocks shared by `Input` and `PasswordInput`, for writing your own text component.

## Accessibility

The text field exposes editable text and a set-text action; `disabled` and `invalid` (as the semantics `error`, text `"Invalid"` unless a `Field` supplies a message) are exposed. Inside a `Field` the label and description text are the field's content description. `InputClear` has role `Button`.

### Keyboard

| Key | Effect |
|---|---|
| typing | Edits the text (`InputChange`). |
| `Escape` | Empties a filled, editable single-line field (`ClearPress`). |
| `Enter` | Calls `onSubmit` when set; multiline: a newline, or submits with `SubmitShortcut.Enter`. |
| `Shift`+`Enter` | Multiline: newline with `SubmitShortcut.Enter`. |
| `Ctrl`/`Cmd`+`Enter` | Multiline: submits with `SubmitShortcut.ModEnter`. |
| `Enter`/`Space` on `InputClear` | Clear the field and keep focus in the input. |

## Differences from ui-sdk React

- No `form` attribute; a [Form](/guides/forms) submits, resets (to `defaultValue`) and restores it.
- Native input props (`type`, `placeholder`, `autoComplete`, `maxLength`, `pattern`, ...) are not props: use `keyboardOptions`, `decorationBox` (placeholder) and `inputTransformation` (e.g. `InputTransformation.maxLengthReject`).
- `InputClear` is a member of `InputGroupScope`, not a top-level part.
- IME composition is delegated to `BasicTextField`.

ui-sdk React reference: https://ui-sdk.dev/docs/react/components/input
