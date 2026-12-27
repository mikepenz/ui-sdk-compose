---
title: OTP Input
description: A one-time-code field: one hidden text field shown as visual slots, with paste, autofill and undo support.
section: components
group: Forms
order: 140
react: https://ui-sdk.dev/docs/react/components/otp-input
---

# OTP Input

`OtpInput` is a one-time-code field. Underneath it is **one** text field (a single focusable node holding the whole code, invisible); the slots are only a display of that text: `maxLength` slots, each showing one character. Characters outside the `pattern` are dropped when typed, pasted or autofilled, pasted separators vanish (`123-456` fills six slots), typing into a full code is ignored, and undo/redo work. `onValueCommit` fires when a change fills every slot.

## Installation

```kts
implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1")
```

```kotlin
import com.mikepenz.uisdk.components.button.Button
import com.mikepenz.uisdk.components.otpinput.OtpInput
import com.mikepenz.uisdk.components.otpinput.OtpInputApi
import com.mikepenz.uisdk.components.otpinput.OtpInputState
import com.mikepenz.uisdk.components.otpinput.OtpInputSlotState
import com.mikepenz.uisdk.components.otpinput.rememberOtpInputController
import com.mikepenz.uisdk.core.otp.OtpPattern
import com.mikepenz.uisdk.core.otp.OtpInputReason
import com.mikepenz.uisdk.core.otp.OtpSlot
```

## Composition

```text
OtpInput                      slot "otp-input-container"   OtpInputScope, content(OtpInputState)
│                             (inside: the invisible text field, slot "otp-input")
├── OtpInputGroup             slot "otp-input-group"       content(OtpInputState)
│   └── OtpInputSlot(index)   slot "otp-input-slot"        content(OtpInputSlotState)
└── OtpInputSeparator         slot "otp-input-separator"
```

The root is a `Box` holding the invisible text field (it fills the root, behind your content); each slot forwards a press to it. Lay the groups, slots and separators out yourself (usually in a `Row`).

## Usage

The slot content shows the character, or a fake caret on the next empty slot while focused:

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#otp-basic"
```
Typing fills the slots; pasting `123-456`, an SMS autofill or an IME commit inserts several characters at once and is handled as a paste (separators and other characters outside the pattern are dropped, the rest is truncated to `maxLength`).

### Callbacks

`onValueChange(code, details)` reports every change with an `OtpInputReason` (callback first, cancelable): `InputChange` for typing and deleting, `Paste` for a multi-character insert, `Undo`/`Redo`, `Imperative`. `onValueCommit` fires only when a change fills every slot (not on delete, undo or redo).

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#otp-callbacks"
```
### Pattern

`pattern` is `OtpPattern.Digits` (default), `Letters` (ASCII), `Alphanumeric` or `OtpPattern.Custom { char -> Boolean }`. Set `keyboardType` to match (default `KeyboardType.NumberPassword`).

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#otp-pattern"
```
### Controlled

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#otp-controlled"
```
### Controller

`setValue` filters and truncates like typing (here `"12-34-56"` becomes `1234`) and fires the commit when the code is full.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#otp-controller"
```
### Read-only and disabled

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#otp-states"
```
Pressing a filled slot selects it, so typing replaces that character; pressing an empty slot puts the caret at the end of the code.

## Own elements

Every part takes `render`, which draws its element with your own composable: put the given `modifier` on exactly one element and call `content` inside it (`PartRender<S>`, where `S` is the state the part's `content` gets). That element is then this part of this instance: slot, role, state, keys, press and focus come with the `modifier`, so give it no click or focus of its own. The part's `modifier` parameter, and marks in it such as `agentSecret()`, stay on a node around your element. A part of your own is a composable on the part's scope, which has the controller API as `api`. See [Build your own component](/guides/build-your-own-component).

## Styling

| Slot (`uiSlot`) | Part | State passed to `content` |
|---|---|---|
| `otp-input-container` | root | `OtpInputState` |
| `otp-input` | the invisible text field | none (semantics only) |
| `otp-input-group` | `OtpInputGroup` | `OtpInputState` |
| `otp-input-slot` | `OtpInputSlot` | `OtpInputSlotState` |
| `otp-input-separator` | `OtpInputSeparator` | `OtpInputState` |

`OtpInputState`: `value`, `slots` (`List<OtpSlot>`), `focused`, `complete`, `disabled`, `filled` (derived). `OtpInputSlotState`: `slot` (`OtpSlot(index, char: Char?, active, hasFakeCaret)`), `focused`, `disabled`, `filled` (derived). `active` is true for the slot holding the caret or inside the selection (only while focused); `hasFakeCaret` for an active empty slot.

## API Reference

### `OtpInput`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | Applied to the root. |
| `value` | `String?` | `null` | Controlled code. |
| `defaultValue` | `String` | `""` | |
| `onValueChange` | `((String, ChangeDetails<OtpInputReason>) -> Unit)?` | `null` | Called first, cancelable. |
| `onValueCommit` | `((String, ChangeDetails<OtpInputReason>) -> Unit)?` | `null` | When a change fills every slot. |
| `maxLength` | `Int` | `6` | Number of slots, at least 1. |
| `pattern` | `OtpPattern` | `OtpPattern.Digits` | Accepted characters. |
| `keyboardType` | `KeyboardType` | `KeyboardType.NumberPassword` | |
| `disabled` | `Boolean` | `false` | Also true inside a disabled `Field`. |
| `readOnly` | `Boolean` | `false` | |
| `required` | `Boolean` | `false` | |
| `invalid` | `Boolean` | `false` | Shows the control as invalid; a surrounding `Field(invalid = true)` does too. In the state. |
| `name` | `String?` | `null` | Name the value is submitted under in a [Form](/guides/forms) (else the `Field`'s name). |
| `controller` | `Controller<OtpInputApi>?` | `null` | |
| `content` | `@Composable OtpInputScope.(OtpInputState) -> Unit` | required | |

### Parts (`OtpInputScope`)

| Part | Parameters |
|---|---|
| `OtpInputGroup` | `modifier`, `content: @Composable (OtpInputState) -> Unit` |
| `OtpInputSlot` | `index: Int`, `modifier`, `content: @Composable (OtpInputSlotState) -> Unit` |
| `OtpInputSeparator` | `modifier`, `content: @Composable (OtpInputState) -> Unit = {}` |

### `OtpPattern` and `OtpInputReason` (core)

| Type | Values |
|---|---|
| `OtpPattern` | `Digits`, `Letters`, `Alphanumeric`, `Custom(test: (Char) -> Boolean)` |
| `OtpInputReason` | `InputChange`, `Paste`, `Undo`, `Redo`, `Reset`, `Restore`, `Imperative` (`Reset`/`Restore` come from a form) |

### `OtpInputApi` (controller)

| Method | Description |
|---|---|
| `value: String` | The code. |
| `setValue(value: String, reason = Imperative): Boolean` | Filtered and truncated like typing; fires the commit when full. |
| `clear(): Boolean` | Empties the code. |
| `focus()` | Focuses the text field. |

## Accessibility

Assistive technology sees one text field holding the whole code. Groups, slots and separators are hidden from the semantics tree (`clearAndSetSemantics`), so they do not add nodes; give the code a name with an enclosing [Field](/components/field). `disabled` is exposed.

### Keyboard

| Key | Effect |
|---|---|
| characters | Typed into the code; characters outside the pattern are ignored. |
| `Backspace` / `Delete` | Delete (no commit). |
| `Left` / `Right` / `Home` / `End` | Move the caret (handled by the text field; the selection is mirrored into `OtpSlot.active`). |
| `Ctrl`/`Cmd` + `Z` | Undo (`Undo`). |
| `Ctrl`/`Cmd` + `Y`, `Ctrl`/`Cmd` + `Shift` + `Z` | Redo (`Redo`). |

## Differences from ui-sdk React

- Part names `OtpInput*` (ui-sdk: `OTPInput*`).
- No `autoComplete`, `inputMode` or `textAlign` props: the field always asks for one-time-code autofill (`ContentType.SmsOtpCode`; on iOS the keyboard's `oneTimeCode` content type); use `keyboardType` and `modifier` for the rest. Whether a code is offered depends on the platform and its autofill service; web and desktop offer none.
- `pattern` is an `OtpPattern` (`Digits`, `Letters`, `Alphanumeric`, `Custom`), not strings/`RegExp`.
- No `form` attribute; a [Form](/guides/forms) receives the code, Enter submits it, and a `required` one must be complete.

ui-sdk React reference: https://ui-sdk.dev/docs/react/components/otp-input
