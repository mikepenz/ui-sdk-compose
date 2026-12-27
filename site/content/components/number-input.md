---
title: Number Input
description: A locale-aware numeric text field with step buttons, keyboard stepping, wheel and scrub-area support.
section: components
group: Forms
order: 130
react: https://ui-sdk.dev/docs/react/components/number-input
---

# Number Input

`NumberInput` is a numeric text field. Typing accepts only partial or valid numbers; Enter and blur *commit* (clamp to `min`/`max`, snap to the step grid, format); the arrow keys, step buttons, mouse wheel and a scrub area change the value in steps. Numbers are written and parsed with `NumberSymbols` and `NumberFormatOptions` (decimal/group symbols, currency, percent, units), so there is no dependency on a platform locale.

## Installation

```kts
implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1")
```

```kotlin
import com.mikepenz.uisdk.components.button.Button
import com.mikepenz.uisdk.components.numberinput.NumberInput
import com.mikepenz.uisdk.components.numberinput.NumberInputApi
import com.mikepenz.uisdk.components.numberinput.NumberInputState
import com.mikepenz.uisdk.components.numberinput.rememberNumberInputController
import com.mikepenz.uisdk.core.number.NumberFormatOptions
import com.mikepenz.uisdk.core.number.NumberInputReason
import com.mikepenz.uisdk.core.number.NumberStyle
import com.mikepenz.uisdk.core.number.NumberSymbols
```

## Composition

```text
NumberInput                           slot "number-input"                    NumberInputScope, content(NumberInputState)
├── NumberInputGroup                  slot "number-input-group"
│   ├── NumberInputControl            slot "number-input-control"            decorationBox(inner, NumberInputState)
│   ├── NumberInputIncrement          slot "number-input-increment"          content(NumberInputStepState)
│   └── NumberInputDecrement          slot "number-input-decrement"          content(NumberInputStepState)
├── NumberInputScrubArea              slot "number-input-scrub-area"         content(NumberInputScrubAreaState)
└── NumberInputScrubAreaCursor        slot "number-input-scrub-area-cursor"  (composed only while scrubbing)
```

All parts are members of `NumberInputScope`; the root is a `Box`, arrange the parts yourself (`NumberInputGroup` is also just a `Box`).

## Usage

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#number-basic"
```
The step buttons are not focusable (not in the tab order) and repeat while held (after 400 ms, every 60 ms). `NumberInputStepState.atBound` is `true` for the button that steps towards a reached bound.

A mouse steps as the button goes down. A finger or pen steps once when it lifts, or once it has been held for 400 ms and then repeats, so a gesture that only passes over a button changes nothing: a scroll, a swipe or drag a parent takes, a finger that lifts off the button or one that stops a fling. A click action (a screen reader, the agent bridge) steps once.

### Controlled and commit

`value` (`Controlled(number)`, `Controlled(null)` = empty) makes it controlled. `onValueChange` reports every valid change (also while typing); `onValueCommit` reports once an interaction ends: typing committed with Enter/blur, a step key or step button released, a scrub ended. Enter clamps to the bounds: a typed 150 with `max = 99` commits as 99.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#number-controlled"
```
### Steps

`step` is the grid (measured from `min`, or 0); `largeStep` (default ten steps) is used by Shift+arrow and PageUp/PageDown; `smallStep` (default a tenth of a step) by Alt+arrow. `defaultValue` is snapped to the grid.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#number-steps"
```
### Formatting and locale

`format` selects the style (`Decimal`, `Percent`, `Currency`, `Unit`, compact, fraction digits, sign display) and `symbols` the decimal/group separators (`NumberSymbols.Default`, `CommaDecimal`, `SpaceGrouped` or your own). Typed text is parsed with the same symbols. Fraction digits are limited by the format; use a `step` that matches the precision you need (a `step` of `1` snaps values to whole numbers).

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#number-format"
```
### Mouse wheel

With `wheel = true`, scrolling over the field steps the value, but only while the field has focus (scrolling up increments).

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#number-wheel"
```
### Scrub area

`NumberInputScrubArea` changes the value by dragging: `pixelsPerStep` pixels (default 8) per step, right/up increase for `Horizontal`/`Vertical`. The value is committed when the drag ends; a press without movement commits nothing. `NumberInputScrubAreaCursor` is composed only while scrubbing: use it for a replacement cursor.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#number-scrub"
```
### Read-only and disabled

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#number-states"
```
### Controller

`increment(large)` and `decrement(large)` step like the buttons (reason `Imperative` unless you pass one); `setValue(null)` empties the field.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#number-controller"
```

### Scrubbing from outside, one button off

`NumberInputScrubArea(controller)` may sit anywhere. `NumberInputIncrement(disabled = true)` turns off one direction; `NumberInputStepState.canStep` says whether a press would step.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsP3Test.kt#p3-number-scrub-outside"
```

## Own elements

Every part takes `render`, which draws its element with your own composable: put the given `modifier` on exactly one element and call `content` inside it (`PartRender<S>`, where `S` is the state the part's `content` gets). That element is then this part of this instance: slot, role, state, keys, press and focus come with the `modifier`, so give it no click or focus of its own. The part's `modifier` parameter, and marks in it such as `agentSecret()`, stay on a node around your element. `NumberInputControl` takes a `TextPartRender`, which gets the `modifier` for the text field and a `UiTextBinding` with everything else it needs. A part of your own is a composable on the part's scope, which has the controller API as `api`. See [Build your own component](/guides/build-your-own-component).

## Styling

| Slot (`uiSlot`) | Part | State passed to `content` |
|---|---|---|
| `number-input` | root | `NumberInputState` |
| `number-input-group` | `NumberInputGroup` | `NumberInputState` |
| `number-input-control` | `NumberInputControl` | `NumberInputState` via `decorationBox` |
| `number-input-increment` / `-decrement` | step buttons | `NumberInputStepState` |
| `number-input-scrub-area` | `NumberInputScrubArea` | `NumberInputScrubAreaState` |
| `number-input-scrub-area-cursor` | `NumberInputScrubAreaCursor` | `NumberInputState` |

`NumberInputState`: `value` (`Double?`), `text`, `disabled`, `readOnly`, `required`, `scrubbing`. `NumberInputStepState`: `atBound`, `disabled`, `interaction` (`InteractionState`: `hovered`, `pressed`, `focused`, `focusVisible`, `selected`, `disabled`, `dragging`, `pressOffset`). `NumberInputScrubAreaState`: `scrubbing`, `orientation`, `disabled`.

## API Reference

### `NumberInput`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | Applied to the root. |
| `value` | `Controlled<Double?>?` | `null` | The value (`null` = empty). |
| `defaultValue` | `Double?` | `null` | |
| `onValueChange` | `((Double?, ChangeDetails<NumberInputReason>) -> Unit)?` | `null` | Called first, cancelable. |
| `onValueCommit` | `((Double?, ChangeDetails<NumberInputReason>) -> Unit)?` | `null` | |
| `min` | `Double?` | `null` | Unbounded when `null`. |
| `max` | `Double?` | `null` | |
| `step` | `Double?` | `null` | `NaN` means 1, or with a percent format the smallest percent it shows (`0.01`). |
| `largeStep` | `Double?` | `null` | Default: ten steps. |
| `smallStep` | `Double?` | `null` | Default: a tenth of a step. |
| `format` | `NumberFormatOptions` | `NumberFormatOptions()` | |
| `symbols` | `NumberSymbols` | `NumberSymbols.Default` | |
| `wheel` | `Boolean` | `false` | Wheel steps while focused. |
| `disabled` | `Boolean` | `false` | Also true inside a disabled `Field`. |
| `readOnly` | `Boolean` | `false` | |
| `required` | `Boolean` | `false` | |
| `invalid` | `Boolean` | `false` | Shows the control as invalid; a surrounding `Field(invalid = true)` does too. In the state. |
| `name` | `String?` | `null` | Name the value is submitted under in a [Form](/guides/forms) (else the `Field`'s name). |
| `controller` | `Controller<NumberInputApi>?` | `null` | |
| `content` | `@Composable NumberInputScope.(NumberInputState) -> Unit` | required | |

### Parts (`NumberInputScope`)

| Part | Parameters |
|---|---|
| `NumberInputGroup` | `modifier`, `content: @Composable (NumberInputState) -> Unit` |
| `NumberInputControl` | `modifier`, `textStyle: TextStyle`, `cursorBrush: Brush`, `decorationBox: (inner, NumberInputState) -> Unit` |
| `NumberInputIncrement`, `NumberInputDecrement` | `modifier`, `content: (NumberInputStepState) -> Unit` |
| `NumberInputScrubArea` | `modifier`, `orientation: Orientation = Horizontal`, `pixelsPerStep: Double = 8.0`, `content: (NumberInputScrubAreaState) -> Unit` |
| `NumberInputScrubAreaCursor` | `modifier`, `content: @Composable (NumberInputState) -> Unit` |

### `NumberInputReason` (core)

| Value | When |
|---|---|
| `InputChange` | Typing. |
| `InputCommit` | Enter or blur committed the typed text. |
| `StepKey` | Arrow, Page, Home/End key. |
| `IncrementPress`, `DecrementPress` | The step buttons. |
| `Wheel` | The mouse wheel. |
| `Scrub` | The scrub area. |
| `Imperative` | `NumberInputApi.setValue/increment/decrement`. |
| `Reset`, `Restore` | `FormHandle.reset()` / `restore()`. |

### `NumberInputApi` (controller)

| Method | Description |
|---|---|
| `value: Double?` | |
| `setValue(value: Double?, reason = Imperative): Boolean` | Clamped. |
| `increment(large: Boolean = false): Boolean` | One step up (a large step with `large`). |
| `decrement(large: Boolean = false): Boolean` | |
| `focus()` | Focuses the text field. |

### Formatting types (core)

`NumberFormatOptions(style: NumberStyle, currency, currencyAfter, unit, unitSeparator, minimumIntegerDigits, minimumFractionDigits, maximumFractionDigits, useGrouping, signDisplay: SignDisplay, compact)`, `NumberStyle` (`Decimal`, `Percent`, `Currency`, `Unit`), `NumberSymbols(decimal, group, minus, plus, percent, compact)` with `Default`, `CommaDecimal`, `SpaceGrouped`.

## Accessibility

The text field exposes editable text and is named by an enclosing `Field`. The step buttons have role `Button` and a click action (so assistive technology can step), but are not focusable. `disabled` is exposed.

### Keyboard

| Key | Effect |
|---|---|
| `Up` / `Down` | Step up/down (`StepKey`). |
| `Shift` + arrow, `PageUp` / `PageDown` | Large step. |
| `Alt` + arrow | Small step. |
| `Home` / `End` | Go to a finite `min` / `max`. |
| `Enter` | Commits the typed text (clamp, snap, format). |
| blur | Commits as well. |

The step buttons are outside the tab order.

## Differences from ui-sdk React

- `locale` is `symbols: NumberSymbols` plus `format`; there is no `Intl` and no platform locale lookup.
- No `form` attribute; a [Form](/guides/forms) receives the number (`""` when empty).
- Values are snapped to the `step` grid when set, so a `defaultValue` off the grid (e.g. `1234.5` with `step = 1`) is rounded; choose `step` to match the precision.
- No `data-*` attributes; `atBound`, `scrubbing`, `canStep` are state fields.
- A step button held with a mouse keeps repeating while the pointer is off it (ui-sdk pauses until it comes back), and a click with Alt, Control or Command steps too (ui-sdk ignores it). A finger or pen behaves as in ui-sdk.

ui-sdk React reference: https://ui-sdk.dev/docs/react/components/number-input
