---
title: Segmented Control
description: Single choice shown as joined segments, with a selection indicator that follows the checked or hovered item.
section: components
group: Forms
order: 110
react: https://ui-sdk.dev/docs/react/components/segmented-control
---

# Segmented Control

`SegmentedControl<T>` is single choice shown as joined segments, with the keyboard model of a radio group: Tab enters on the checked item (or the first enabled one), arrows on **both** axes move to the next/previous enabled item and check it, Space checks and Enter never does. `SegmentedControlIndicator` is an overlay placed behind the checked item that reports its pixel bounds, so a design layer can animate a sliding highlight.

## Installation

```kts
implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1")
```

```kotlin
import com.mikepenz.uisdk.components.button.Button
import com.mikepenz.uisdk.components.segmentedcontrol.SegmentedControl
import com.mikepenz.uisdk.components.segmentedcontrol.SegmentedControlApi
import com.mikepenz.uisdk.components.segmentedcontrol.SegmentedControlIndicatorState
import com.mikepenz.uisdk.components.segmentedcontrol.SegmentedControlItemState
import com.mikepenz.uisdk.components.segmentedcontrol.Orientation
import com.mikepenz.uisdk.components.segmentedcontrol.SegmentedControlState
import com.mikepenz.uisdk.components.segmentedcontrol.SegmentedControlReason
import com.mikepenz.uisdk.components.segmentedcontrol.rememberSegmentedControlController
```

## Composition

```text
SegmentedControl<T>              slot "segmented-control"            SegmentedControlScope<T>, content(SegmentedControlState<T>)
├── SegmentedControlIndicator    slot "segmented-control-indicator"  content(SegmentedControlIndicatorState)
└── SegmentedControlItem(value)  slot "segmented-control-item"       content(SegmentedControlItemState)
```

The root is a `Box`. Place the indicator as a sibling of the items (typically first, in a `Box` with the items' `Row`); it takes no layout space.

## Usage

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#segmented-basic"
```
### Uncontrolled, with reasons

`defaultValue` seeds an uncontrolled control. Reasons: `ItemPress` (click, Space), `ListNavigation` (arrows), `Imperative` (controller). Disabled items are skipped by the arrows and cannot be pressed.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#segmented-uncontrolled"
```
### Orientation

`orientation` is for styling and accessibility only: the arrows always work on both axes. With `loop = false` they stop at the ends.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#segmented-vertical"
```
### Indicator and hover

The indicator content receives `SegmentedControlIndicatorState`: `bounds` (an `IndicatorBounds` in px: `left`, `top`, `right`, `bottom`, `width`, `height` relative to the control; `null` before the target is placed), `visible`, `direction` (the last move on screen: `None`, `Left`, `Right`, `Up`, `Down`) and `orientation`. With `followHover = true` it moves behind the hovered enabled item.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#segmented-indicator"
```
### Read-only

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#segmented-readonly"
```
### Controller

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#segmented-controller"
```

### In a Field or Form

The control takes the label, description, disabled and invalid state of an enclosing [Field](/components/field). Inside a [Form](/guides/forms) it is submitted under its `name`, a `required` one blocks submission while it has no value, and a form reset returns it to its default (reason `Reset`).

## Own elements

Every part takes `render`, which draws its element with your own composable: put the given `modifier` on exactly one element and call `content` inside it (`PartRender<S>`, where `S` is the state the part's `content` gets). That element is then this part of this instance: slot, role, state, keys, press and focus come with the `modifier`, so give it no click or focus of its own. The part's `modifier` parameter, and marks in it such as `agentSecret()`, stay on a node around your element. A part of your own is a composable on the part's scope, which has the controller API as `api`.

## Styling

| Slot (`uiSlot`) | Part | State |
|---|---|---|
| `segmented-control` | root | `SegmentedControlState<T>` |
| `segmented-control-item` | `SegmentedControlItem` | `SegmentedControlItemState` |
| `segmented-control-indicator` | `SegmentedControlIndicator` | `SegmentedControlIndicatorState` |

`SegmentedControlState<T>`: `value`, `disabled`, `readOnly`, `required`, `orientation`. `SegmentedControlItemState`: `checked`, `disabled`, `readOnly`, `required`, `orientation`, `direction` (`ActivationDirection`), `interaction` (`InteractionState`: `hovered`, `pressed`, `focused`, `focusVisible`, `selected`, `disabled`, `dragging`, `pressOffset`). `SegmentedControlIndicatorState`: `orientation`, `direction`, `visible`, `bounds`.

## API Reference

### `SegmentedControl<T : Any>`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | |
| `value` | `Controlled<T?>?` | `null` | The checked value. |
| `defaultValue` | `T?` | `null` | |
| `onValueChange` | `((T?, ChangeDetails<SegmentedControlReason>) -> Unit)?` | `null` | Called first, cancelable. |
| `disabled` | `Boolean` | `false` | Makes items unfocusable. |
| `readOnly` | `Boolean` | `false` | Blocks changes. |
| `required` | `Boolean` | `false` | Exposed in state only. |
| `invalid` | `Boolean` | `false` | Shows the control as invalid; a surrounding `Field(invalid = true)` does too. In the state. |
| `loop` | `Boolean` | `true` | Arrows wrap. |
| `orientation` | `Orientation` | `Horizontal` | Styling/accessibility only. |
| `controller` | `Controller<SegmentedControlApi<T>>?` | `null` | |
| `name` | `String?` | `null` | Name the value is submitted under in a [Form](/guides/forms) (else the `Field`'s name). |
| `content` | `@Composable SegmentedControlScope<T>.(SegmentedControlState<T>) -> Unit` | required | |

### Parts

| Part | Parameters |
|---|---|
| `SegmentedControlItem` | `value: T`, `modifier = Modifier`, `disabled: Boolean = false`, `content: @Composable (SegmentedControlItemState) -> Unit` |
| `SegmentedControlIndicator` | `modifier = Modifier`, `followHover: Boolean = false`, `content: @Composable (SegmentedControlIndicatorState) -> Unit = {}` |

### Enums and types

| Type | Values |
|---|---|
| `SegmentedControlReason` | `ItemPress`, `ListNavigation`, `Reset`, `Restore`, `Imperative` (`Reset`/`Restore` come from a form) |
| `Orientation` | `Horizontal`, `Vertical` |
| `ActivationDirection` | `None`, `Left`, `Right`, `Up`, `Down` |
| `IndicatorBounds` | `left`, `top`, `right`, `bottom`, `width`, `height` (Int, px) |

### `SegmentedControlApi<T>` (controller)

| Method | Description |
|---|---|
| `value: T?` | |
| `setValue(value: T?, reason = Imperative): Boolean` | Like a user press, reporting `reason`; disabled items and a read-only/disabled control refuse it. |
| `focus()` | Focuses the checked item, or the first one. |

## Accessibility

The root has the radio-group role and each item role `RadioButton` with `selected`; `disabled` is exposed. Left/Right swap in right-to-left layouts.

### Keyboard

| Key | Effect |
|---|---|
| `Tab` | Enters on the checked item (else the first enabled), leaves the control (one tab stop). |
| `Left` / `Right` / `Up` / `Down` | Next/previous enabled item, checks it (both axes, wraps with `loop`). |
| `Space` | Checks the focused item. |
| `Enter` | Does nothing (checks only inside a `Toolbar`). |

Inside a `Toolbar` the items join the toolbar's tab stop, arrows follow the toolbar and only move focus, Space/Enter check, and disabled items stay focusable.

## Differences from ui-sdk React

- Generic value type `T : Any`; `value` is `Controlled<T?>?`.
- No `form` attribute; the value is submitted by a [Form](/guides/forms).
- The indicator's CSS variables (`--segmented-control-indicator-*`) are `IndicatorBounds` in `SegmentedControlIndicatorState.bounds`; there are no `data-*` attributes.

ui-sdk React reference: https://ui-sdk.dev/docs/react/components/segmented-control
