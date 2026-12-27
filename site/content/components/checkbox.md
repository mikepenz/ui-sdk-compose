---
title: Checkbox
description: A tri-state checkbox with an indicator part and a CheckboxGroup with a select-all parent.
section: components
group: Forms
order: 80
react: https://ui-sdk.dev/docs/react/components/checkbox
---

# Checkbox

`Checkbox` is an unstyled tri-state checkbox. Its state is the `CheckedState` enum (`Unchecked`, `Checked`, `Indeterminate`) from `ui-sdk-core`; a press turns `Indeterminate` into `Checked`. `CheckboxGroup` owns a list of checked string values for its checkboxes and a `Checkbox(parent = true)` is the group's select-all box.

## Installation

```kts
implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1")
```

```kotlin
import com.mikepenz.uisdk.components.button.Button
import com.mikepenz.uisdk.components.checkbox.Checkbox
import com.mikepenz.uisdk.components.checkbox.CheckboxGroup
import com.mikepenz.uisdk.components.checkbox.CheckboxReason
import com.mikepenz.uisdk.components.checkbox.CheckboxState
import com.mikepenz.uisdk.components.checkbox.rememberCheckboxController
import com.mikepenz.uisdk.components.field.Field
import com.mikepenz.uisdk.core.number.CheckedState
```

## Composition

```text
CheckboxGroup                  slot "checkbox-group"      content(CheckboxGroupState)   (optional)
└── Checkbox                   slot "checkbox"            CheckboxScope, content(CheckboxState)
    └── CheckboxIndicator      slot "checkbox-indicator"  content(CheckboxState)
```

## Usage

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#checkbox-basic"
```
`CheckboxIndicator` is composed only while the checkbox is checked or indeterminate (use `keepMounted = true` to keep it, for example to animate it). Space toggles, Enter never does.

### Controlled and indeterminate

`checked` takes a `CheckedState`. An indeterminate checkbox becomes checked when pressed.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#checkbox-controlled"
```
### A group of checkboxes

Give each checkbox in a `CheckboxGroup` a `value`; the group's `value` is the list of checked values, always in checkbox order. Disabled checkboxes cannot be pressed.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#checkbox-group"
```
### Select all (parent)

`Checkbox(parent = true)` shows the group's overall state (`Unchecked`, `Indeterminate`, `Checked`) and pressing it checks or unchecks everything in `allValues` (without `allValues`: all enabled checkboxes of the group). Values outside `allValues` are left alone.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#checkbox-parent"
```
### In a Field

Pressing the `FieldLabel` toggles the checkbox; the field's invalid state and error message are exposed on it.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#checkbox-field"
```
### Controller

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#checkbox-controller"
```

### In a Form and naming a group

Inside a [Form](/guides/forms) it is submitted under its `name`, a `required` one blocks submission while it has no value, and a form reset returns it to its default (reason `Reset`). A checked checkbox submits its `value` (`"on"` without one); a `CheckboxGroup` submits each checked value under the group's `name`. A group inside a `Field` or `FieldSet` takes its label (or legend), description, disabled and invalid state; its checkboxes can have labels of their own.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsP3Test.kt#p3-field-groups"
```

## Own elements

Every part takes `render`, which draws its element with your own composable: put the given `modifier` on exactly one element and call `content` inside it (`PartRender<S>`, where `S` is the state the part's `content` gets). That element is then this part of this instance: slot, role, state, keys, press and focus come with the `modifier`, so give it no click or focus of its own. The part's `modifier` parameter, and marks in it such as `agentSecret()`, stay on a node around your element. A part of your own is a composable on the part's scope, which has the controller API as `api`.

## Styling

| Slot (`uiSlot`) | Part | State passed to `content` |
|---|---|---|
| `checkbox` | root | `CheckboxState` |
| `checkbox-indicator` | `CheckboxIndicator` | `CheckboxState` |
| `checkbox-group` | `CheckboxGroup` | `CheckboxGroupState` |

`CheckboxState`: `checked` (`CheckedState`), `indeterminate` (derived), `disabled`, `readOnly`, `required`, `invalid`, `interaction` (`InteractionState`: `hovered`, `pressed`, `focused`, `focusVisible`, `selected`, `disabled`, `dragging`, `pressOffset`). `CheckboxGroupState`: `value`, `disabled`, `readOnly`, `required`.

## API Reference

### `Checkbox`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | Applied to the root. |
| `checked` | `CheckedState?` | `null` | Non-null makes it controlled (ignored inside a group for `value`/`parent` checkboxes). |
| `defaultChecked` | `CheckedState` | `CheckedState.Unchecked` | |
| `onCheckedChange` | `((CheckedState, ChangeDetails<CheckboxReason>) -> Unit)?` | `null` | Called first, cancelable. Inside a group it is called with the next state before the group's `onValueChange`; canceling it cancels the group change. |
| `value` | `Any?` | `null` | The checkbox's value inside a `CheckboxGroup`. |
| `parent` | `Boolean` | `false` | Makes it the group's select-all checkbox. |
| `disabled` | `Boolean` | `false` | Also true inside a disabled group, `Field` or `FieldSet`. |
| `readOnly` | `Boolean` | `false` | Also true inside a read-only group. |
| `required` | `Boolean` | `false` | |
| `invalid` | `Boolean` | `false` | Also true inside an invalid `Field`. |
| `controller` | `Controller<CheckboxApi>?` | `null` | `rememberCheckboxController()`. |
| `name` | `String?` | `null` | Name the value is submitted under in a [Form](/guides/forms) (else the `Field`'s name). |
| `content` | `@Composable CheckboxScope.(CheckboxState) -> Unit` | required | |

`CheckboxScope.CheckboxIndicator(modifier = Modifier, keepMounted: Boolean = false, content: @Composable (CheckboxState) -> Unit)`.

### `CheckboxGroup`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | |
| `value` | `Set<T>?` | `null` | Non-null makes it controlled. |
| `defaultValue` | `Set<T>` | `emptySet()` | |
| `onValueChange` | `((Set<T>, ChangeDetails<CheckboxGroupReason>) -> Unit)?` | `null` | |
| `allValues` | `Set<T>?` | `null` | The values the parent checkbox controls. |
| `disabled` | `Boolean` | `false` | |
| `readOnly` | `Boolean` | `false` | |
| `required` | `Boolean` | `false` | Exposed in `CheckboxGroupState`. |
| `invalid` | `Boolean` | `false` | Shows the control as invalid; a surrounding `Field(invalid = true)` does too. In the state. |
| `controller` | `Controller<CheckboxGroupApi<T>>?` | `null` | `rememberCheckboxGroupController<T>()`. |
| `name` | `String?` | `null` | Name the value is submitted under in a [Form](/guides/forms) (else the `Field`'s name). |
| `content` | `@Composable (CheckboxGroupState<T>) -> Unit` | required | |

### Reasons

| Enum | Values |
|---|---|
| `CheckboxReason` | `Press`, `Reset`, `Restore`, `Imperative` |
| `CheckboxGroupReason` | `ItemPress`, `Reset`, `Restore`, `Imperative` |

Components emit `Press`, `ItemPress` and `Imperative` (or the reason passed to the controller); `Reset`/`Restore` come from `FormHandle.reset()`/`restore()`.

### `CheckedState` (core)

`Unchecked`, `Checked`, `Indeterminate`; `isChecked`, `toggled()` (indeterminate and unchecked become checked), `CheckedState.of(Boolean)`, `CheckedState.parentOf(selected, allValues)`.

### Controllers

| `CheckboxApi` | Description |
|---|---|
| `checked: CheckedState` | |
| `setChecked(checked: CheckedState, reason = Imperative): Boolean` | Reports `reason`. |
| `toggle(): Boolean` | Like a press (indeterminate becomes checked). |
| `focus()` | |

| `CheckboxGroupApi` | Description |
|---|---|
| `value: Set<T>` | Checked values in checkbox order. |
| `setValue(value: Set<T>, reason = Imperative): Boolean` | Reports `reason`; `false` when canceled or unchanged. |

## Accessibility

Role `Checkbox` with a toggleable state: `On`, `Off` or `Indeterminate`. `disabled` and `invalid` are exposed; the group is a plain container. The label and descriptions of an enclosing `Field` are the content description.

### Keyboard

| Key | Effect |
|---|---|
| `Space` | Toggles (on key up); indeterminate becomes checked. |
| `Enter` | Does nothing. |
| `Tab` | Moves focus. |

## Differences from ui-sdk React

- State is `CheckedState`, not `true | false | "indeterminate"`.
- No `form` attribute or native checkbox; values are submitted by a [Form](/guides/forms).
- `keepMounted` is a parameter of `CheckboxIndicator` (as in ui-sdk), there is no starting/ending style data attribute: read `CheckboxState` yourself.
- `CheckboxGroup` has no role of its own (no ARIA `group`).

ui-sdk React reference: https://ui-sdk.dev/docs/react/components/checkbox
