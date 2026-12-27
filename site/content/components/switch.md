---
title: Switch
description: A role-switch toggle with a thumb part; Space toggles, Enter never does.
section: components
group: Forms
order: 70
react: https://ui-sdk.dev/docs/react/components/switch
---

# Switch

`Switch` is an unstyled on/off control with the accessibility role `Switch`. The root draws nothing: give it a size and a track, and draw the thumb inside `SwitchThumb` from the `SwitchState` (`checked`, ...). It follows the ui-sdk value protocol: `checked` makes it controlled, `defaultChecked` seeds it, `onCheckedChange(checked, details)` runs first and may `cancel()`.

## Installation

```kts
implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1")
```

```kotlin
import com.mikepenz.uisdk.components.button.Button
import com.mikepenz.uisdk.components.field.Field
import com.mikepenz.uisdk.components.switch.Switch
import com.mikepenz.uisdk.components.switch.SwitchReason
import com.mikepenz.uisdk.components.switch.SwitchState
import com.mikepenz.uisdk.components.switch.rememberSwitchController
```

## Composition

```text
Switch              slot "switch"         SwitchScope, content(SwitchState)
└── SwitchThumb     slot "switch-thumb"   content(SwitchState)
```

## Usage

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#switch-basic"
```
Space toggles; Enter never does (it is left to the form); a click toggles too.

### Controlled

Pass `checked` and store the new value in `onCheckedChange`.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#switch-controlled"
```
### Reason and source

`details.reason` is `SwitchReason.Press` for user presses (`Reset`/`Restore` come from a form, `Imperative` or the reason you pass from the controller); `details.source` is the `ChangeSource` (`Keyboard`, `Mouse`, `Touch`, `Pen`, `Virtual`, `Programmatic`).

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#switch-reason"
```
### Refusing a change

For an uncontrolled switch, `details.cancel()` keeps the old value.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#switch-cancel"
```
### In a Field

Inside a [Field](/components/field) the label and description name the switch and pressing the field label toggles it.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#switch-field"
```
### Read-only, disabled, invalid

A read-only switch is focusable but cannot change. A disabled switch is not focusable. `invalid` exposes the semantics `error` (also when the enclosing `Field` is invalid).

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#switch-states"
```
### Controller

`controller.call { ... }` runs on the attached `SwitchApi`; write methods return `false` when canceled or unchanged.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#switch-controller"
```

### In a Form

Inside a [Form](/guides/forms) it is submitted under its `name`, a `required` one blocks submission while it has no value, and a form reset returns it to its default (reason `Reset`). A switch submits only while on (`"on"`).

A controller write can report a reason of your choice:

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsP3Test.kt#p3-controller-reason"
```

## Own elements

Every part takes `render`, which draws its element with your own composable: put the given `modifier` on exactly one element and call `content` inside it (`PartRender<S>`, where `S` is the state the part's `content` gets). That element is then this part of this instance: slot, role, state, keys, press and focus come with the `modifier`, so give it no click or focus of its own. The part's `modifier` parameter, and marks in it such as `agentSecret()`, stay on a node around your element. A part of your own is a composable on the part's scope, which has the controller API as `api`.

## Styling

| Slot (`uiSlot`) | Part | State passed to `content` |
|---|---|---|
| `switch` | root | `SwitchState` |
| `switch-thumb` | `SwitchThumb` | `SwitchState` |

`SwitchState`: `checked`, `disabled`, `readOnly`, `required`, `invalid`, `interaction` (`InteractionState`: `hovered`, `pressed`, `focused`, `focusVisible`, `selected`, `disabled`, `dragging`, `pressOffset`). Size and track come from the root `modifier`; position or animate the thumb from `checked`.

## API Reference

### `Switch`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | Applied to the root. |
| `checked` | `Boolean?` | `null` | Non-null makes it controlled. |
| `defaultChecked` | `Boolean` | `false` | Initial value when uncontrolled. |
| `onCheckedChange` | `((Boolean, ChangeDetails<SwitchReason>) -> Unit)?` | `null` | Called first; `details.cancel()` refuses. |
| `disabled` | `Boolean` | `false` | Also true inside a disabled `Field`/`FieldSet`. |
| `readOnly` | `Boolean` | `false` | |
| `required` | `Boolean` | `false` | Exposed in state; marks the enclosing `Field` required. |
| `invalid` | `Boolean` | `false` | Also true inside an invalid `Field`. |
| `controller` | `Controller<SwitchApi>?` | `null` | `rememberSwitchController()`. |
| `name` | `String?` | `null` | Name the value is submitted under in a [Form](/guides/forms) (else the `Field`'s name). |
| `content` | `@Composable SwitchScope.(SwitchState) -> Unit` | required | |

`SwitchScope.SwitchThumb(modifier = Modifier, content: @Composable (SwitchState) -> Unit = {})`.

### `SwitchReason`

| Value | When |
|---|---|
| `Press` | A user press (keyboard, pointer, field label, semantics click). |
| `Imperative` | `SwitchApi.setChecked` / `toggle`. |
| `Reset`, `Restore` | `FormHandle.reset()` / `restore()`. |

### `SwitchApi` (controller)

| Method | Description |
|---|---|
| `checked: Boolean` | Current value. |
| `setChecked(checked: Boolean, reason: SwitchReason = Imperative): Boolean` | Sets the value, reporting `reason`. |
| `toggle(reason: SwitchReason = Imperative): Boolean` | Flips the value. |
| `focus()` | Focuses the switch. |

## Accessibility

Role `Switch` with a toggleable state (`On`/`Off`); `disabled` and `invalid` (semantics `error`) are exposed. The label and descriptions of an enclosing `Field` are the content description. The switch is one focus stop.

### Keyboard

| Key | Effect |
|---|---|
| `Space` | Toggles (on key up). |
| `Enter` | Does nothing. |
| `Tab` | Moves focus; a disabled switch is skipped. |

## Differences from ui-sdk React

- No `value`, `form` or hidden native checkbox; inside a [Form](/guides/forms) a checked switch submits `"on"`.
- The thumb is a part you draw; no `data-*` attributes (read `SwitchState`).
- No `debug` prop.

ui-sdk React reference: https://ui-sdk.dev/docs/react/components/switch
