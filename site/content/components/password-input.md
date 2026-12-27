---
title: Password Input
description: A masked text field with a show/hide toggle, cancelable visibility changes and a controller.
section: components
group: Forms
order: 60
react: https://ui-sdk.dev/docs/react/components/password-input
---

# Password Input

`PasswordInput` is a masked text field with a show/hide toggle. The root owns both the text (`value`/`defaultValue`/`onValueChange`, the [Input](/components/input) protocol) and the visibility (`visible`/`defaultVisible`/`onVisibleChange`, cancelable). The text is masked with `•` while hidden. Enter in the field calls `onSubmit` and never presses the toggle.

## Installation

```kts
implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1")
```

```kotlin
import com.mikepenz.uisdk.components.field.Field
import com.mikepenz.uisdk.components.passwordinput.PasswordInput
import com.mikepenz.uisdk.components.passwordinput.PasswordInputApi
import com.mikepenz.uisdk.components.passwordinput.PasswordInputState
import com.mikepenz.uisdk.components.passwordinput.PasswordInputVisibleReason
import com.mikepenz.uisdk.components.passwordinput.rememberPasswordInputController
```

## Composition

```text
PasswordInput                      slot "password-input"          PasswordInputScope, content(PasswordInputState)
├── PasswordInputControl           slot "password-input-control"  the text field
└── PasswordInputToggle            slot "password-input-toggle"   content(PasswordInputState)
```

The root is a `Box`; arrange the control and toggle yourself (usually in a `Row`).

## Usage

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#password-basic"
```
### Controlled

Both the text and the visibility can be controlled.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#password-controlled"
```
### Refusing a visibility change

`onVisibleChange` is called first and may cancel, for example while a policy forbids showing the password.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#password-lock"
```
### Submit and hiding after submit

`PasswordInputControl(onSubmit = ...)` runs on Enter (and the IME action). A host that submits a form can hide the text again with the controller, reporting the reason `FormSubmit`:

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#password-submit"
```
### In a Field

The text field reads the enclosing [Field](/components/field): label press focuses it, the label/description are its name, `invalid` marks it with the field's error message and `disabled` disables it.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#password-field"
```

### Autofill and Caps Lock

`state.capsLock` is on while the focused field sees Caps Lock typing. It is read off key events, so it appears with the first letter typed and soft keyboards never set it.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsP3Test.kt#p3-password-options"
```

## Own elements

Every part takes `render`, which draws its element with your own composable: put the given `modifier` on exactly one element and call `content` inside it (`PartRender<S>`, where `S` is the state the part's `content` gets). That element is then this part of this instance: slot, role, state, keys, press and focus come with the `modifier`, so give it no click or focus of its own. The part's `modifier` parameter, and marks in it such as `agentSecret()`, stay on a node around your element. `PasswordInputControl` takes a `TextPartRender`, which gets the `modifier` for the text field and a `UiTextBinding` with everything else it needs. A part of your own is a composable on the part's scope, which has the controller API as `api`. See [Build your own component](/guides/build-your-own-component).

## Styling

| Slot (`uiSlot`) | Part | State |
|---|---|---|
| `password-input` | root | `PasswordInputState` |
| `password-input-control` | text field | `InputState` through `decorationBox` |
| `password-input-toggle` | toggle button | `PasswordInputState` |

`PasswordInputState`: `visible`, `filled`, `disabled`, `readOnly`, `required`. `PasswordInputControl` takes `textStyle`, `cursorBrush` and a `decorationBox` like `Input`.

## API Reference

### `PasswordInput`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | Applied to the root. |
| `value` | `String?` | `null` | Non-null makes the text controlled. |
| `defaultValue` | `String` | `""` | |
| `onValueChange` | `((String, ChangeDetails<InputReason>) -> Unit)?` | `null` | Cancelable; see `InputReason` on [Input](/components/input). |
| `visible` | `Boolean?` | `null` | Non-null makes visibility controlled. |
| `defaultVisible` | `Boolean` | `false` | |
| `onVisibleChange` | `((Boolean, ChangeDetails<PasswordInputVisibleReason>) -> Unit)?` | `null` | Cancelable. |
| `disabled` | `Boolean` | `false` | Also true inside a disabled `Field`. |
| `readOnly` | `Boolean` | `false` | |
| `required` | `Boolean` | `false` | |
| `name` | `String?` | `null` | Name the value is submitted under in a [Form](/guides/forms) (else the `Field`'s name). |
| `autoComplete` | `PasswordAutoComplete` | `CurrentPassword` | What autofill and password managers fill in: `CurrentPassword`, `NewPassword`, `Off`. |
| `controller` | `Controller<PasswordInputApi>?` | `null` | `rememberPasswordInputController()`. |
| `content` | `@Composable PasswordInputScope.(PasswordInputState) -> Unit` | required | |

### `PasswordInputScope`

| Part | Parameters | Description |
|---|---|---|
| `PasswordInputControl` | `modifier`, `onSubmit: (() -> Unit)? = null`, `inputTransformation: InputTransformation? = null`, `textStyle`, `cursorBrush`, `decorationBox` | The text field; single line, keyboard type `Password`, autocorrect off; masked unless visible. Has no `invalid` parameter: invalidity comes from the enclosing `Field`. |
| `PasswordInputToggle` | `modifier`, `content: (PasswordInputState) -> Unit` | Button with toggleable state (on = visible). A mouse or touch press focuses the field; a key press keeps focus on the toggle. |

### `PasswordInputVisibleReason`

`TogglePress`, `FormSubmit`, `Reset`, `PageHide`, `Imperative`. The component emits `TogglePress` (toggle), `Imperative` (controller default), and `FormSubmit`/`Reset` when a surrounding `Form` submits or resets; `PageHide` is for a host to pass to `setVisible`.

### `PasswordInputApi` (controller)

| Method | Description |
|---|---|
| `value: String` | Current text. |
| `setValue(value: String, reason = InputReason.Imperative): Boolean` | Replaces the text. |
| `toggleVisible(reason = Imperative): Boolean` | Shows or hides. |
| `clear(): Boolean` | Empties the text. |
| `isVisible: Boolean` | Whether the text is shown. |
| `setVisible(show: Boolean, reason: PasswordInputVisibleReason = Imperative): Boolean` | Shows/hides; `false` when canceled or unchanged. |
| `focus()` | Focuses the text field. |

### `PasswordInputState`

| Field | Type | Description |
|---|---|---|
| `visible` | `Boolean` | The text is shown. |
| `filled` | `Boolean` | The field holds text. |
| `disabled` | `Boolean` | |
| `readOnly` | `Boolean` | |
| `required` | `Boolean` | |

## Accessibility

The toggle has role `Button` and a toggleable state (`On` while the text is visible); a disabled toggle exposes `disabled`. The control exposes the masked text (`•`) as its editable text. Label, description and error come from the enclosing `Field`.

### Keyboard

| Key | Effect |
|---|---|
| `Tab` | Field, then toggle. |
| `Enter` in the field | Calls `onSubmit`; never presses the toggle. |
| `Enter` / `Space` on the toggle | Shows or hides the text. |

## Differences from ui-sdk React

- No `form` attribute. A [Form](/guides/forms) submits the text and hides it again; hiding on `PageHide` (app backgrounded) is up to you through the controller.
- `capsLock` is inferred from key events (common code has no lock-key state).
- The masked display is an output transformation with `•`; there is no native password input, so platform password managers and "reveal" affordances are those of `BasicTextField` with `KeyboardType.Password`.
- The control has no `invalid` parameter of its own (use a `Field`).

ui-sdk React reference: https://ui-sdk.dev/docs/react/components/password-input
