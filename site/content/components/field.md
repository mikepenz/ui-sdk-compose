---
title: Field
description: Wires one control to its label, description and error, and groups fields with FieldSet and FieldGroup.
section: components
group: Forms
order: 50
react: https://ui-sdk.dev/docs/react/components/field
---

# Field

`Field` wraps one control and wires up its label, descriptions and error message: the label text and descriptions become the control's accessible name, pressing the label focuses (or toggles) the control, the error text becomes the control's semantics `error`, and `disabled`/`invalid` flow into the control. It draws nothing and is a plain `Box`: lay out the label, control, description and error yourself (usually in a `Column`).

Controls that read the field: `Input`, `PasswordInput`, `Switch`, `Checkbox`, `Slider`, `NumberInput`, `OtpInput`, and any custom control through `FieldControl`. (`RadioGroup`, `SegmentedControl` and `ToggleGroup` do not read the field.)

## Installation

```kts
implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1")
```

```kotlin
import com.mikepenz.uisdk.components.button.Button
import com.mikepenz.uisdk.components.field.Field
import com.mikepenz.uisdk.components.field.FieldGroup
import com.mikepenz.uisdk.components.field.FieldSet
import com.mikepenz.uisdk.components.field.FieldState
import com.mikepenz.uisdk.components.input.Input
```

## Composition

```text
FieldSet                          slot "field-set"      FieldSetScope
├── FieldLegend                   slot "field-legend"   content(disabled)
├── FieldDescription              slot "field-description"
└── FieldGroup                    slot "field-group"
    └── Field                     slot "field"          FieldScope, content(FieldState)
        ├── FieldLabel            slot "field-label"    content(LabelState)
        ├── <control>             Input, Switch, Checkbox, ... or FieldControl
        ├── FieldControl          slot "field-control"  content(controlModifier, FieldState)
        ├── FieldDescription      slot "field-description"
        └── FieldError            slot "field-error"    content(FieldState)
```

`FieldLegend` and the set's `FieldDescription` are members of `FieldSetScope`; `FieldLabel`, `FieldControl`, `FieldDescription` and `FieldError` are members of `FieldScope`.

## Usage

The label text and the description text are the control's accessible name; pressing the label focuses the control.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#field-basic"
```
### Validation

`invalid = true` shows `FieldError` and marks the control invalid; `invalid = false` marks it valid; `null` leaves validity to the app. `FieldError` without `match` is shown whenever the field is invalid. The message becomes the control's semantics `error`.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#field-validation"
```
### Validating the value

`Field(validate = ...)` checks the value of the field's control: it gets a `FieldValue` (`text`, `number`, `checked`, `date`, `values`...), the same whether the control is controlled or not, and returns the error or `null`. A [Form](/guides/forms) does not submit while it returns an error. `FieldError()` draws the message; give it a `content` to style it. The error shows after a submission attempt and then follows the value; outside a `Form`, once focus has left the control. A control of your own takes part through `FormControlEffect`.

For the checks a browser does itself, `FieldRules` has `email`, `url`, `pattern`, `minLength`, `maxLength`, `min` and `max`; `FieldRules.all(...)` returns the first error of several. Each takes the message to show and passes an empty value, which `required` covers.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#field-validate"
```

### Showing an error on demand

`FieldError(match = ...)` decides visibility itself (`false` never shows it). Pass the same condition to `Field(invalid = ...)` so the control is marked invalid too: the control's semantics `error` follows the field's `invalid`, not `match`. The content receives the `FieldState` whose `message` is the error text.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#field-submit"
```
### Reading the field state

The root content receives a `FieldState`: `focused`, `required` (set by a control with `required = true`), `valid`, `invalid`, `disabled`, `message`.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#field-state"
```
### FieldSet and FieldGroup

`FieldSet(disabled = true)` disables every field and control inside. `FieldLegend` is exposed as a heading and receives the set's `FieldSetPartState`; `FieldGroup` only stacks fields.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#field-set"
```
### A custom control

`FieldControl` hands you the modifier that wires a custom control to the field (focus requester, label name, descriptions, error). Apply it to your control, and make the control focusable *after* it (`controlModifier.focusable()`), otherwise there is nothing for the label to focus.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#field-custom-control"
```

### Groups

A `RadioGroup`, `SegmentedControl`, `CheckboxGroup` or `ToggleGroup` in a field takes its name, description, error and disabled state itself; its items do not bind to the field. In a `FieldSet` the `FieldLegend(text = ...)` names it. `Progress` and `Meter` take the field's label too.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsP3Test.kt#p3-field-groups"
```

## Own elements

Every part that has an element takes `render`, which draws that element with your own composable: put the given `modifier` on exactly one element and call `content` inside it (`PartRender<S>`, where `S` is the state the part's `content` gets). That element is then this part of this instance: slot, role, state, keys, press and focus come with the `modifier`, so give it no click or focus of its own. The part's `modifier` parameter, and marks in it such as `agentSecret()`, stay on a node around your element. `FieldControl` has none: its `content` already gets the modifier of the element you draw. See [Build your own component](/guides/build-your-own-component).

## Styling

| Slot (`uiSlot`) | Part | State |
|---|---|---|
| `field` | `Field` | `FieldState` |
| `field-label` | `FieldLabel` | `FieldLabelState` (`disabled`, `required`, `focused`, `invalid`, `valid`, `interaction`, `text`) |
| `field-control` | `FieldControl` | `FieldState` |
| `field-description` | `FieldDescription` | `FieldState` (field) / `FieldSetPartState` (set) |
| `field-error` | `FieldError` (live region, polite) | `FieldState` with `message` |
| `field-set` | `FieldSet` | none |
| `field-legend` | `FieldLegend` (heading) | `FieldSetPartState` |
| `field-group` | `FieldGroup` | none |

`FieldState` fields: `disabled`, `required`, `focused`, `invalid`, `valid`, `message`, `text`.

## API Reference

### `Field`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | Applied to the root `Box`. |
| `name` | `String?` | `null` | The name its control is submitted under in a [Form](/guides/forms). |
| `disabled` | `Boolean` | `false` | Disables the control (merged with a surrounding `FieldSet`). |
| `invalid` | `Boolean?` | `null` | `true` invalid, `false` valid, `null` unspecified (`validate`, and a `Form` for a missing required value, then decide). |
| `validate` | `((FieldValue) -> String?)?` | `null` | The error of the control's value, `null` when it is fine. |
| `content` | `@Composable FieldScope.(FieldState) -> Unit` | required | |

### `FieldScope` parts

| Part | Parameters | Description |
|---|---|---|
| `FieldLabel` | `modifier`, `text: String? = null`, `content: (FieldLabelState) -> Unit` | Names the control; pressing it focuses or toggles the control. `text` is the accessible name; the default `content` draws it. |
| `FieldControl` | `modifier`, `content: (controlModifier: Modifier, FieldState) -> Unit` | For custom controls. |
| `FieldDescription` | `modifier`, `text: String? = null`, `content: (FieldState) -> Unit` | `text` is appended to the control's accessible name; the default `content` draws it. |
| `FieldError` | `modifier`, `match: Boolean? = null`, `message: String? = null`, `content: (FieldState) -> Unit` | Shown when `match == true`, or when `match` is unset and the field is invalid. `message`, or the error of `validate`, is drawn by the default `content` and becomes the control's `error` semantics and `FieldState.message`. |

### `FieldSet`, `FieldGroup`

| Composable | Parameters |
|---|---|
| `FieldSet` | `modifier`, `disabled: Boolean = false`, `content: FieldSetScope.() -> Unit` |
| `FieldSetScope.FieldLegend` | `modifier`, `text: String? = null`, `content: (FieldSetPartState) -> Unit` (`text` names a group in the set; the default `content` draws it) |
| `FieldSetScope.FieldDescription` | `modifier`, `text: String? = null`, `content: (FieldSetPartState) -> Unit` |
| `FieldGroup` | `modifier`, `content: @Composable () -> Unit` |

### `FieldState`

| Field | Type | Description |
|---|---|---|
| `disabled` | `Boolean` | The field or an enclosing set is disabled. |
| `required` | `Boolean` | The control has `required = true`. |
| `focused` | `Boolean` | The control has focus. |
| `invalid` | `Boolean` | `Field(invalid = true)`. |
| `valid` | `Boolean` | `Field(invalid = false)`. |
| `message` | `String?` | The message of the `FieldError` currently shown, otherwise `null`. |
| `text` | `String?` | The `text` of the label or description part drawing this state. |

### Helpers for building controls

| API | Description |
|---|---|
| `LocalFieldContext` | The enclosing `FieldContext` (`disabled`, `invalid`, `focused`, `required`, `name`, `state`), `null` outside a field. |
| `Modifier.fieldControl(disabled, required, invalid, onPress)` | Wires a control to the field. |
| `fieldDisabled(disabled)`, `fieldInvalid(invalid)` | Merge a control's own flags with the field's. |

## Accessibility

The control's content description is the label text followed by the description texts. An invalid field puts the error message (or `"Invalid"`) in the control's semantics `error`; `FieldError` is a polite live region, so the message is announced when it appears. `FieldLegend` is a heading.

### Keyboard

`Field` adds no key handling. Pressing the label with the pointer focuses the control (or toggles a checkbox/switch).

## Differences from ui-sdk React

- Draws no DOM: no `for`/`id`/`aria-describedby` wiring but the semantics equivalents above; `FieldControl` is not a native input but a modifier-provider.
- `FieldError(match = ...)` is a Boolean (or unset); ui-sdk's `ValidityKey` matches such as `"valueMissing"` and native constraint validation do not exist.
- Submit handling lives in [Form](/guides/forms): only missing `required` values are checked for you.
- A `Slider` takes the field's label for its root and thumbs; pressing the label focuses the first thumb.

ui-sdk React reference: https://ui-sdk.dev/docs/react/components/field
