---
title: Slider
description: A single-value Slider and a multi-thumb RangeSlider with a control, track, indicator and thumbs you style yourself.
section: components
group: Forms
order: 120
react: https://ui-sdk.dev/docs/react/components/slider
---

# Slider

`Slider` is a value on a number line with one thumb; `RangeSlider` has several thumbs (a range). Values lie on the `min + n * step` grid and are clamped to `[min, max]`. The parts are layout building blocks you size and paint: `SliderControl` is the press target, `SliderTrack` the rail that positions the thumbs and the indicator, `SliderIndicator` the filled part, `SliderThumb` a focusable thumb and `SliderValue` the formatted value text.

## Installation

```kts
implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1")
```

```kotlin
import com.mikepenz.uisdk.components.button.Button
import com.mikepenz.uisdk.components.field.Field
import com.mikepenz.uisdk.components.slider.RangeSlider
import com.mikepenz.uisdk.components.slider.Slider
import com.mikepenz.uisdk.components.slider.SliderApi
import com.mikepenz.uisdk.components.slider.SliderState
import com.mikepenz.uisdk.components.slider.SliderThumbState
import com.mikepenz.uisdk.components.slider.rememberRangeSliderController
import com.mikepenz.uisdk.core.number.NumberFormatOptions
import com.mikepenz.uisdk.core.number.NumberStyle
import com.mikepenz.uisdk.core.number.SliderReason
import com.mikepenz.uisdk.core.number.ThumbAlignment
```

## Composition

```text
Slider / RangeSlider         slot "slider"            SliderScope, content(SliderState)
├── SliderValue              slot "slider-value"      content(SliderState)
└── SliderControl            slot "slider-control"    content(SliderState)
    └── SliderTrack          slot "slider-track"      content(SliderState)
        ├── SliderIndicator  slot "slider-indicator"  content(SliderState)
        └── SliderThumb(modifier, index)  slot "slider-thumb"   content(SliderThumbState)
```

The root is a `Box`. Give `SliderControl` and `SliderTrack` a size along the slider axis (for example `Modifier.width(200.dp).height(24.dp)` for the control and `fillMaxWidth().height(24.dp)` for the track), and place the thumbs inside the track. `SliderThumb`'s first parameter is the thumb `index`, so for a single thumb pass the modifier by name: `SliderThumb(modifier = ...)`.

## Usage

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#slider-basic"
```
Press the track to move the nearest thumb there (and start a drag); the arrow keys step.

A finger or pen may be scrolling, so it changes nothing as it goes down. It drags once it moves past the touch slop along the slider's axis, and a tap sets the value as it lifts. A scroll that starts on the control, or a finger that stops a fling there, changes nothing. A mouse acts as it goes down.

### Change and commit

`onValueChange` reports every drag or key step together with a `SliderReason` (callback first, cancelable); `onValueCommit` fires once when an interaction ends: on release after a drag or press, and after each key step.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#slider-callbacks"
```
### Controlled

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#slider-controlled"
```
### Min, max, steps

`step` is the grid, `largeStep` (default ten steps) is what PageUp/PageDown and Shift+arrow move. The grid starts at `min`.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#slider-steps"
```
### Formatting

`format` (`NumberFormatOptions`) and `symbols` (`NumberSymbols`) format `SliderValue.text` and the thumbs' state description. Percent style multiplies by 100.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#slider-format"
```
### Range

`RangeSlider(value/defaultValue)` has one thumb per list entry. Thumbs never cross and keep `minStepsBetweenThumbs` steps apart; `onValueChange` also receives the index of the thumb that moved.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#slider-range"
```
### Vertical

`orientation = Orientation.Vertical` (`androidx.compose.foundation.gestures.Orientation`): the minimum is at the bottom, Up increases.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#slider-vertical"
```
### Thumb alignment

With `ThumbAlignment.Center` (default) the thumb's centre reaches the track ends, so the thumb overflows; with `Edge` the thumb stays inside the track.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#slider-thumb-alignment"
```
### Read-only and disabled

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#slider-states"
```
### In a Field

The field's label is the slider's content description, and pressing it focuses the first thumb.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#slider-field"
```
### Controller

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#slider-controller"
```

### A format function

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsP3Test.kt#p3-slider-format"
```

Inside a [Form](/guides/forms) a slider submits one `Double` per thumb. The label of an enclosing [Field](/components/field) names the slider and each thumb.

## Own elements

Every part takes `render`, which draws its element with your own composable: put the given `modifier` on exactly one element and call `content` inside it (`PartRender<S>`, where `S` is the state the part's `content` gets). That element is then this part of this instance: slot, role, state, keys, press and focus come with the `modifier`, so give it no click or focus of its own. The part's `modifier` parameter, and marks in it such as `agentSecret()`, stay on a node around your element. A part of your own is a composable on the part's scope, which has the controller API as `api`.

## Styling

| Slot (`uiSlot`) | Part | State passed to `content` |
|---|---|---|
| `slider` | root | `SliderState` |
| `slider-value` | `SliderValue` | `SliderState` |
| `slider-control` | `SliderControl` | `SliderState` |
| `slider-track` | `SliderTrack` | `SliderState` |
| `slider-indicator` | `SliderIndicator` | `SliderState` |
| `slider-thumb` | `SliderThumb` | `SliderThumbState` |

`SliderState`: `values`, `dragging`, `disabled`, `readOnly`, `required`, `orientation`, `text` (formatted value; ranges as `"20 – 80"`). `SliderThumbState`: `index`, `thumbValue`, `percent` (0..100 along the track), `dragging`, `disabled`, `readOnly`, `orientation`, `interaction` (`InteractionState`: `hovered`, `pressed`, `focused`, `focusVisible`, `selected`, `disabled`, `dragging`, `pressOffset`). The indicator is laid out by the track (from the first to the last thumb, or from the start for one thumb); give it only the cross-axis size.

## API Reference

### `Slider`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | |
| `value` | `Double?` | `null` | Non-null makes it controlled. |
| `defaultValue` | `Double` | `0.0` | |
| `onValueChange` | `((Double, ChangeDetails<SliderReason>) -> Unit)?` | `null` | |
| `onValueCommit` | `((Double, ChangeDetails<SliderReason>) -> Unit)?` | `null` | |
| `min` | `Double` | `0.0` | |
| `max` | `Double` | `100.0` | |
| `step` | `Double` | `1.0` | `0` means no grid. |
| `largeStep` | `Double?` | `null` | Default: ten steps. |
| `orientation` | `Orientation` | `Horizontal` | |
| `thumbAlignment` | `ThumbAlignment` | `Center` | `Center` or `Edge`. |
| `format` | `NumberFormatOptions` | `NumberFormatOptions()` | |
| `symbols` | `NumberSymbols` | `NumberSymbols.Default` | Decimal/group symbols. |
| `disabled` | `Boolean` | `false` | Also true inside a disabled `Field`. |
| `readOnly` | `Boolean` | `false` | |
| `required` | `Boolean` | `false` | |
| `invalid` | `Boolean` | `false` | Shows the control as invalid; a surrounding `Field(invalid = true)` does too. In the state. |
| `name` | `String?` | `null` | Name the value is submitted under in a [Form](/guides/forms) (else the `Field`'s name). |
| `formatValue` | `((Double) -> String)?` | `null` | ui-sdk's function form of `format`; wins over it. |
| `controller` | `Controller<SliderApi>?` | `null` | |
| `content` | `@Composable SliderScope.(SliderState) -> Unit` | required | |

### `RangeSlider`

Same as `Slider` except:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `value` | `List<Double>?` | `null` | Controlled values, one per thumb (ascending). The number of thumbs is its size. |
| `defaultValue` | `List<Double>` | `listOf(0.0, 100.0)` | |
| `onValueChange` | `((List<Double>, RangeSliderChangeDetails) -> Unit)?` | `null` | `details.thumb` is the index of the thumb that moved. |
| `onValueCommit` | `((List<Double>, ChangeDetails<SliderReason>) -> Unit)?` | `null` | |
| `minStepsBetweenThumbs` | `Int` | `0` | |
| `controller` | `Controller<RangeSliderApi>?` | `null` | `rememberRangeSliderController()`. |

### Parts

| Part | Parameters |
|---|---|
| `SliderValue` | `modifier`, `content: (SliderState) -> Unit` |
| `SliderControl` | `modifier`, `content: (SliderState) -> Unit` |
| `SliderTrack` | `modifier`, `content: (SliderState) -> Unit` |
| `SliderIndicator` | `modifier`, `content: (SliderState) -> Unit = {}` |
| `SliderThumb` | `modifier`, `index: Int = 0`, `content: (SliderThumbState) -> Unit = {}` |

### `SliderReason` (core)

| Value | When |
|---|---|
| `TrackPress` | The track was pressed. |
| `Drag` | A thumb was dragged. |
| `StepKey` | Arrow, Page, Home/End key. |
| `AccessibilityAdjust` | The semantics set-progress action (accessibility services). |
| `Imperative` | `SliderApi.setValue`, `RangeSliderApi.setValue`. |
| `Reset`, `Restore` | `FormHandle.reset()` / `restore()`. |

### `SliderApi` and `RangeSliderApi` (controllers)

| Method | Description |
|---|---|
| `value: Double` (`RangeSliderApi`: `List<Double>`) | The value; one per thumb. |
| `setValue(value, reason = Imperative): Boolean` | Reports `reason`; `false` when canceled or unchanged. |
| `focus()` (`RangeSliderApi`: `focus(index = 0)`) | Focuses a thumb. |

## Accessibility

Each thumb is a slider (progress range `min..max`, current value, step count) with a state description of the formatted value, and a set-progress action for assistive technology (reason `AccessibilityAdjust`). `disabled` is exposed; a read-only thumb is focusable. Arrow keys are flipped in right-to-left layouts.

### Keyboard

| Key | Effect |
|---|---|
| `Right` / `Up` | Increase by `step` (flipped in RTL for horizontal sliders). |
| `Left` / `Down` | Decrease by `step`. |
| `PageUp` / `PageDown` | Large step (`largeStep`, default ten steps). |
| `Shift` + arrow | Large step. |
| `Home` / `End` | Minimum / maximum (limited by neighbouring thumbs in a range). |
| `Escape` during a drag | Restores the starting value. |
| `Tab` | Moves between thumbs. |

## Differences from ui-sdk React

- Two composables: `Slider` (one value, `Double`) and `RangeSlider` (list); ui-sdk uses one `Slider` with `number | number[]`.
- `locale` is `symbols: NumberSymbols` (plus `format`); no `Intl`.
- No `form` attribute or native range input; a [Form](/guides/forms) receives one entry per thumb (ui-sdk submits a range as `start/end`).
- `SliderThumb` has no native input; its `index` is the first parameter. CSS variables (`--slider-thumb-position`, ...) are `SliderThumbState.percent` and the track's own layout.
- `details.thumb` is a separate `thumb: Int` argument of `RangeSlider.onValueChange`.

ui-sdk React reference: https://ui-sdk.dev/docs/react/components/slider
