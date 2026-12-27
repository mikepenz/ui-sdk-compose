---
title: Radio
description: A single-choice RadioGroup with a roving tab stop, arrow-key selection and an indicator part.
section: components
group: Forms
order: 100
react: https://ui-sdk.dev/docs/react/components/radio
---

# Radio

`RadioGroup<T>` is single choice: one value (or none) out of several `Radio`s. The group is one tab stop: Tab enters on the checked radio (or the first enabled one), arrow keys move to the next enabled radio **and check it**, Space checks and Enter never does. The value type `T : Any` is yours (strings, enums, ids).

## Installation

```kts
implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1")
```

```kotlin
import com.mikepenz.uisdk.components.button.Button
import com.mikepenz.uisdk.components.radio.RadioGroup
import com.mikepenz.uisdk.components.radio.RadioGroupApi
import com.mikepenz.uisdk.components.radio.RadioGroupReason
import com.mikepenz.uisdk.components.radio.RadioState
import com.mikepenz.uisdk.components.radio.rememberRadioGroupController
```

## Composition

```text
RadioGroup<T>              slot "radio-group"       RadioGroupScope<T>, content(RadioGroupState<T>)
└── Radio(value)           slot "radio"             RadioScope<T>, content(RadioState)
    └── RadioIndicator     slot "radio-indicator"   content(RadioIndicatorState)
```

The group root is a `Box`: lay the radios out yourself (`Column`/`Row`).

## Usage

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#radio-basic"
```
`RadioIndicator` is composed only while its radio is checked (`keepMounted = true` keeps it).

### Uncontrolled, with reasons

`defaultValue` seeds an uncontrolled group. Reasons: `ItemPress` (click, Space), `ListNavigation` (arrows), `Imperative` (controller).

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#radio-uncontrolled"
```
### Controlled, with no selection

A group is controlled when `value` is not `null`: `value = Controlled(selected)`, also while `selected` is `null` (nothing checked).

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#radio-nullable"
```
### Read-only

A read-only group keeps focus movement but never changes. A `disabled` group is not focusable; a `disabled` radio is skipped by the arrows.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#radio-readonly"
```
### Controller

`setValue(value)` checks a radio like a user press; `setValue(null)` clears the selection. Disabled radios and read-only/disabled groups refuse it.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#radio-controller"
```

### In a Field or Form

A group inside a `Field` (or a `FieldSet` with a `FieldLegend`) takes its label, description, disabled and invalid state; pressing the label focuses the checked radio. Inside a [Form](/guides/forms) it is submitted under its `name`, a `required` one blocks submission while it has no value, and a form reset returns it to its default (reason `Reset`).

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsP3Test.kt#p3-field-groups"
```

## Own elements

Every part takes `render`, which draws its element with your own composable: put the given `modifier` on exactly one element and call `content` inside it (`PartRender<S>`, where `S` is the state the part's `content` gets). That element is then this part of this instance: slot, role, state, keys, press and focus come with the `modifier`, so give it no click or focus of its own. The part's `modifier` parameter, and marks in it such as `agentSecret()`, stay on a node around your element. A part of your own is a composable on the part's scope, which has the controller API as `api`.

## Styling

| Slot (`uiSlot`) | Part | State |
|---|---|---|
| `radio-group` | `RadioGroup` | `RadioGroupState<T>` |
| `radio` | `Radio` | `RadioState` |
| `radio-indicator` | `RadioIndicator` | `RadioIndicatorState` |

`RadioState`: `checked`, `disabled`, `readOnly`, `required`, `interaction` (`InteractionState`: `hovered`, `pressed`, `focused`, `focusVisible`, `selected`, `disabled`, `dragging`, `pressOffset`). `RadioGroupState<T>`: `value`, `disabled`, `readOnly`, `required`. `RadioIndicatorState`: `checked`, `disabled`, `readOnly`, `required`.

## API Reference

### `RadioGroup<T : Any>`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | |
| `value` | `Controlled<T?>?` | `null` | The checked value. |
| `defaultValue` | `T?` | `null` | |
| `onValueChange` | `((T?, ChangeDetails<RadioGroupReason>) -> Unit)?` | `null` | Called first, cancelable. |
| `disabled` | `Boolean` | `false` | |
| `readOnly` | `Boolean` | `false` | |
| `required` | `Boolean` | `false` | Exposed in state only. |
| `invalid` | `Boolean` | `false` | Shows the control as invalid; a surrounding `Field(invalid = true)` does too. In the state. |
| `loop` | `Boolean` | `true` | Arrows wrap at the ends. |
| `controller` | `Controller<RadioGroupApi<T>>?` | `null` | `rememberRadioGroupController<T>()`. |
| `name` | `String?` | `null` | Name the value is submitted under in a [Form](/guides/forms) (else the `Field`'s name). |
| `content` | `@Composable RadioGroupScope<T>.(RadioGroupState<T>) -> Unit` | required | |

### `RadioGroupScope<T>` parts

| Part | Parameters |
|---|---|
| `Radio` | `value: T`, `modifier = Modifier`, `disabled: Boolean = false`, `content: @Composable RadioScope<T>.(RadioState) -> Unit` |
| `RadioScope.RadioIndicator` | `modifier = Modifier`, `keepMounted: Boolean = false`, `content: @Composable (RadioIndicatorState) -> Unit` |

### `RadioGroupReason`

`ItemPress`, `ListNavigation`, `Reset`, `Restore`, `Imperative`. The component emits `ItemPress`, `ListNavigation` and `Imperative` (or the reason passed to the controller); `Reset`/`Restore` come from `FormHandle.reset()`/`restore()`.

### `RadioGroupApi<T>` (controller)

| Method | Description |
|---|---|
| `value: T?` | The checked value. |
| `setValue(value: T?, reason = Imperative): Boolean` | Like a user press, reporting `reason`; `false` for a disabled radio, a disabled/read-only group, a canceled or unchanged value. |
| `focus()` | Focuses the checked radio, or the first enabled one. |

## Accessibility

The group has the radio-group role, each radio role `RadioButton` with `selected`; `disabled` is exposed. Left/Right swap in right-to-left layouts.

### Keyboard

| Key | Effect |
|---|---|
| `Tab` | Enters on the checked radio (else the first enabled), leaves the group. |
| `Down` / `Right` | Next enabled radio, checks it (wraps with `loop`). |
| `Up` / `Left` | Previous enabled radio, checks it. |
| `Home` | First enabled radio (checks it). |
| `Space` | Checks the focused radio. |
| `Enter` | Does nothing. |

## Differences from ui-sdk React

- Generic value type `T : Any` instead of a string; `value` is `Controlled<T?>?`.
- No `form` attribute or hidden native radios; the value is submitted by a [Form](/guides/forms), as the object itself.

ui-sdk React reference: https://ui-sdk.dev/docs/react/components/radio
