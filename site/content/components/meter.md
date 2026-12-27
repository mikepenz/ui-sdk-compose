---
title: Meter
description: Show a measurement within a known range, such as storage used or an account quota.
section: components
group: Data display
order: 21
react: https://ui-sdk.dev/docs/react/components/meter
---

# Meter

Use a Meter for a scalar value within a known range that is not a task: storage used, a battery level, a credit score, a quota. It fills a track to show the
value and exposes the same value to assistive technology. A Meter always has a value; for work that completes (or is of unknown length) use
[Progress](/components/progress).

## Installation

```kts
// build.gradle.kts, commonMain.dependencies
implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1")
```

```kotlin
import com.mikepenz.uisdk.components.meter.Meter
import com.mikepenz.uisdk.components.meter.MeterState
```

`ValueLabelContext` (for `getValueLabel`) lives in `com.mikepenz.uisdk.components.progress`; `NumberFormatOptions`, `NumberStyle` and `NumberSymbols` in
`com.mikepenz.uisdk.core.number`.

## Composition

```text
Meter                         Meter(value) { info -> ... }             slot meter
├── MeterLabel                MeterScope.MeterLabel { }                slot meter-label
├── MeterValue                MeterScope.MeterValue { }                slot meter-value
└── MeterTrack                MeterScope.MeterTrack { }                slot meter-track
    └── MeterIndicator        MeterScope.MeterIndicator()              slot meter-indicator
```

`Meter` holds the value and range and is the semantics node. `MeterLabel` and `MeterValue` host your visible name and the formatted value (`info.text`).
`MeterTrack` gives the bar its size; `MeterIndicator` fills `percent` of the track's width.

## Usage

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#meter-basic"
```

All parts' `content` lambdas receive the same [`MeterState`](#meterstate). `MeterIndicator` applies its fill width after your modifier; size its height and paint it yourself.

### Bounds

`min` and `max` (defaults `0.0` and `100.0`; `max` must be greater than `min`) set the range. The value is clamped into it for the fill, the percentage, the range info
and the text. With a `Decimal` `format` the visible value stays `720` while the fill shows the position in `300..850`.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#meter-bounds"
```

### Format and value label

A `NumberStyle.Percent` `format` (`NumberFormatOptions`) shows the position of the value between `min` and `max`; any other style formats the value itself.
`symbols` sets the locale characters. `getValueLabel` words the value for assistive technology (the root's state
description), for example "18 of 25 seats"; `info.text` stays the formatted value.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#meter-format"
```

### A name and a format function

`MeterLabel(text = ...)` names the meter for assistive technology, as does the label of an enclosing [Field](/components/field); `MeterValue` is hidden from screen readers. `formatValue: (Double) -> String` formats the value yourself and `info.formatted` keeps it when `getValueLabel` replaces the spoken text.

## Own elements

Every part takes `render`, which draws its element with your own composable: put the given `modifier` on exactly one element and call `content` inside it (`PartRender<S>`, where `S` is the state the part's `content` gets). That element is then this part of this instance: slot, role, state, keys, press and focus come with the `modifier`, so give it no click or focus of its own. The part's `modifier` parameter, and marks in it such as `agentSecret()`, stay on a node around your element.

## Styling

| Slot | Part | What to read |
|---|---|---|
| `meter` | root | root `modifier`; semantics carry the range |
| `meter-label` | `MeterLabel` | `MeterState` |
| `meter-value` | `MeterValue` | `MeterState.text` |
| `meter-track` | `MeterTrack` | `MeterState`; give it a width |
| `meter-indicator` | `MeterIndicator` | `MeterState`; width is `percent / 100` of the track |

There is no state attribute to style by: pick colors in `content` from `info.percent` or `info.value` (for example a warning color above 90).

### MeterState

| Field | Type | Meaning |
|---|---|---|
| `value` | `Double` | The value clamped into `min..max`. |
| `percent` | `Double` | Position in `min..max`, 0 to 100. |
| `text` | `String` | The formatted value; the percentage by default. |
| `min`, `max` | `Double` | The range. |

## API Reference

### Meter

| Parameter | Type | Default | Description |
|---|---|---|---|
| `value` | `Double` | required | The reading. Clamped to `min..max`. |
| `modifier` | `Modifier` | `Modifier` | Applied to the root (slot `meter`). |
| `min` | `Double` | `0.0` | Lowest value. |
| `max` | `Double` | `100.0` | Highest value; must be greater than `min`. |
| `format` | `NumberFormatOptions?` | `null` | Formats the clamped value; a percent style formats its position in `min..max`. `null` = the percentage. |
| `symbols` | `NumberSymbols` | `NumberSymbols.Default` | Decimal, group and percent characters. |
| `getValueLabel` | `((value: Double, context: ValueLabelContext) -> String)?` | `null` | Replaces the text read by assistive technology; `info.text` is unaffected. |
| `formatValue` | `((Double) -> String)?` | `null` | ui-sdk's function form of `format`; wins over it. |
| `content` | `@Composable MeterScope.(MeterState) -> Unit` | required | The parts. |

Meter has no change callback, no controller and no `Reason` enum.

### Parts (`MeterScope`)

| Part | Parameters |
|---|---|
| `MeterLabel` | `modifier: Modifier = Modifier`, `content: @Composable (MeterState) -> Unit` |
| `MeterValue` | `modifier: Modifier = Modifier`, `content: @Composable (MeterState) -> Unit` |
| `MeterTrack` | `modifier: Modifier = Modifier`, `content: @Composable (MeterState) -> Unit` |
| `MeterIndicator` | `modifier: Modifier = Modifier`, `content: @Composable (MeterState) -> Unit = {}` |

`ValueLabelContext` is the class [documented on Progress](/components/progress#valuelabelcontext): `formatted`, `percent` (a `Double?`, never `null` for a Meter), `min`, `max`.

## Accessibility

Compose has no `meter` role: the root exposes `progressBarRangeInfo` (clamped value and `min..max`) and `stateDescription` (the `getValueLabel` result, else `info.text`). The parts add no semantics and the
visible value text is not hidden from assistive technology. A Meter is not focusable and handles no keys.

### Keyboard

None: a Meter is not interactive.

## Differences from ui-sdk React

- `locale` is `symbols: NumberSymbols`; `format` is `NumberFormatOptions`, and its function form is `formatValue`.
- `MeterState.value` is the clamped value; React's state keeps the value as given.
- No `debug`, `data-*` attributes or CSS variables; no `asChild` (a part's `render` draws its element).
- `MeterLabel` names the root only through its `text` parameter.

ui-sdk React reference: https://ui-sdk.dev/docs/react/components/meter
