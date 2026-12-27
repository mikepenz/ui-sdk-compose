---
title: Progress
description: Show a task's progress, or an indeterminate state while its progress is unknown.
section: components
group: Data display
order: 20
react: https://ui-sdk.dev/docs/react/components/progress
---

# Progress

Use Progress for a task that will finish: an export, an upload, a multi-step setup. It holds a value within a range (or no value at all while the
amount of work is unknown) and exposes the range and the formatted value to assistive technology. For a reading that does not "complete"
(storage used, a battery level) use [Meter](/components/meter). Progress is unstyled: you draw the track and the indicator.

## Installation

```kts
// build.gradle.kts, commonMain.dependencies
implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1")
```

```kotlin
import com.mikepenz.uisdk.components.progress.Progress
import com.mikepenz.uisdk.components.progress.ProgressRootState
```

The parts are members of `ProgressScope` and need no import. `ProgressStatus`, `NumberFormatOptions`, `NumberStyle` and `NumberSymbols` come from
`com.mikepenz.uisdk.core.number`.

## Composition

```text
Progress                      Progress(value) { info -> ... }          slot progress
├── ProgressLabel             ProgressScope.ProgressLabel { }          slot progress-label
├── ProgressValue             ProgressScope.ProgressValue { }          slot progress-value
└── ProgressTrack             ProgressScope.ProgressTrack { }          slot progress-track
    └── ProgressIndicator     ProgressScope.ProgressIndicator()        slot progress-indicator
```

- `Progress` holds the value and the range and is the semantics node (range info + state description).
- `ProgressLabel` is the visible name; pass `text` to make it the accessible name too.
- `ProgressValue` hosts the formatted value: its content receives a [`ProgressRootState`](#progressrootstate); show `info.text`.
- `ProgressTrack` gives the bar its size (give it a width). `ProgressIndicator` fills `percent` of the track's width with `fillMaxWidth(fraction)`.

## Usage

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#progress-basic"
```

Every part's `content` lambda receives the same `ProgressRootState` (value, percent, status, text, min, max). `ProgressIndicator` applies the fill width
*after* your modifier, so size its height and paint it yourself.

### Indeterminate

Pass `value = null` when you do not know how much work is done. The root reports `ProgressBarRangeInfo.Indeterminate`, sets no state description (no
percentage is announced), `info.status` is `ProgressStatus.Unknown`, `info.text` is empty and the indicator gets no width: animate it yourself, keyed on
`info.indeterminate`.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#progress-indeterminate"
```

### Changing the value

Pass the latest value as the task advances; there is no change callback. `info.status` is `Progressing` while the value is below `max` and
`Complete` once it reaches it.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#progress-controlled"
```

### Bounds

`min` and `max` default to `0.0` and `100.0`; `max` must be greater than `min` (otherwise composition throws). A value outside the range is clamped for the fill,
the percentage, the range info **and** `info.value` / `info.text`. A value of 3 between 1 and 5 fills half the track.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#progress-bounds"
```

### Format and locale

`format` takes `NumberFormatOptions` (a locale-neutral subset of `Intl.NumberFormat`). A `NumberStyle.Percent` format shows the **position of the value between
`min` and `max`** (30 in `10..50` reads `50%`); any other style shows the clamped value itself. `symbols` carries the decimal/group/percent characters (`NumberSymbols.Default`, `CommaDecimal`, `SpaceGrouped` or your own). Without `format` the text is the
percentage (`"40%"`).

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#progress-format"
```

### Value label

`getValueLabel` words the value for assistive technology (the root's state description) when the formatted value says too little. `info.text`, what you
draw, stays the formatted value. It receives the clamped value (`null` while indeterminate) and a `ValueLabelContext` with `formatted`, `percent`,
`min` and `max`.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#progress-value-label"
```

### A name and a format function

`ProgressLabel(text = ...)` names the progress bar for assistive technology, as does the label of an enclosing [Field](/components/field). `ProgressValue` is hidden from screen readers, which hear the value from the root. `formatValue` formats the value yourself; `info.text` shows it, whatever `getValueLabel` says to assistive technology.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsP3Test.kt#p3-progress-format"
```

## Own elements

Every part takes `render`, which draws its element with your own composable: put the given `modifier` on exactly one element and call `content` inside it (`PartRender<S>`, where `S` is the state the part's `content` gets). That element is then this part of this instance: slot, role, state, keys, press and focus come with the `modifier`, so give it no click or focus of its own. The part's `modifier` parameter, and marks in it such as `agentSecret()`, stay on a node around your element.

## Styling

Every part is a `Box` with a slot; style it with `Modifier` (size, background, shape) or by reading the state in `content`.

| Slot | Part | What to read |
|---|---|---|
| `progress` | root | the root `modifier`; semantics carry the range |
| `progress-label` | `ProgressLabel` | `ProgressRootState` |
| `progress-value` | `ProgressValue` | `ProgressRootState.text` |
| `progress-track` | `ProgressTrack` | `ProgressRootState`; give it a width |
| `progress-indicator` | `ProgressIndicator` | `ProgressRootState`; width is `percent / 100` of the track, none while indeterminate |

### ProgressRootState

| Field | Type | Meaning |
|---|---|---|
| `value` | `Double?` | The clamped value; `null` while indeterminate. |
| `percent` | `Double?` | Position in `min..max`, 0 to 100; `null` while indeterminate. |
| `status` | `ProgressStatus` | `Unknown` (indeterminate), `Progressing` (below `max`), `Complete` (at `max`). |
| `text` | `String` | The formatted value; empty while indeterminate. |
| `min`, `max` | `Double` | The range. |
| `indeterminate` | `Boolean` | Computed: `value == null`. |

## API Reference

### Progress

| Parameter | Type | Default | Description |
|---|---|---|---|
| `value` | `Double?` | required | Current value; `null` is indeterminate. Clamped to `min..max`; NaN and infinities count as indeterminate. |
| `modifier` | `Modifier` | `Modifier` | Applied to the root (slot `progress`). |
| `min` | `Double` | `0.0` | Lowest value. |
| `max` | `Double` | `100.0` | Highest value; must be greater than `min`. |
| `format` | `NumberFormatOptions?` | `null` | Formats the clamped value; a percent style formats its position in `min..max`. `null` = the percentage. |
| `symbols` | `NumberSymbols` | `NumberSymbols.Default` | Decimal, group and percent characters. |
| `getValueLabel` | `((value: Double?, context: ValueLabelContext) -> String)?` | `null` | Replaces the text read by assistive technology; `info.text` is unaffected. |
| `formatValue` | `((Double) -> String)?` | `null` | ui-sdk's function form of `format`; wins over it. |
| `content` | `@Composable ProgressScope.(ProgressRootState) -> Unit` | required | The parts. |

There is no `onValueChange`, no controller and no `Reason` enum: Progress only displays state.

### Parts (`ProgressScope`)

| Part | Parameters |
|---|---|
| `ProgressLabel` | `modifier: Modifier = Modifier`, `content: @Composable (ProgressRootState) -> Unit` |
| `ProgressValue` | `modifier: Modifier = Modifier`, `content: @Composable (ProgressRootState) -> Unit` |
| `ProgressTrack` | `modifier: Modifier = Modifier`, `content: @Composable (ProgressRootState) -> Unit` |
| `ProgressIndicator` | `modifier: Modifier = Modifier`, `content: @Composable (ProgressRootState) -> Unit = {}` |

### ValueLabelContext

| Field | Type | Meaning |
|---|---|---|
| `formatted` | `String` | The value formatted by `format`/`symbols` (or the percentage). Empty while indeterminate. |
| `percent` | `Double?` | 0 to 100, `null` while indeterminate. |
| `min`, `max` | `Double` | The range. |

## Accessibility

Compose has no `progressbar` role; the root exposes `progressBarRangeInfo` (current value and `min..max`, or `Indeterminate`) and, when the text is not
empty, `stateDescription` (the `getValueLabel` result, else the formatted value). The parts add no semantics of their own and are not hidden from assistive technology, so the visible value can be read
in addition to the root's description: give the visible text `Modifier.clearAndSetSemantics { }` if that is a problem for your design. Progress is not focusable.

### Keyboard

None: Progress is not interactive and takes no focus.

## Differences from ui-sdk React

- `locale` is `symbols: NumberSymbols` (no `Intl`); `format` is `NumberFormatOptions`, and its function form is `formatValue`.
- `ProgressRootState.value` is the **clamped** value; React's state keeps the value as given.
- No `debug`, no `data-*` attributes (state is the `ProgressRootState` passed to each part's content), no `--progress-value` CSS variable (read `info.percent`).
- `ProgressLabel` names the root only through its `text` parameter; `min >= max` throws instead of being ignored.
- No `asChild`: parts are composables with a `modifier`, a `render` for their element and `content`.

ui-sdk React reference: https://ui-sdk.dev/docs/react/components/progress
