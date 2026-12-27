---
title: Time Input
description: A segmented time field (hour, minute, optional seconds and AM/PM) with a 24-hour value and min/max.
section: components
group: Date and color
react: https://ui-sdk.dev/docs/react/components/time-input
---

# Time Input

Use Time Input for typing a time of day. It is built on the same engine as [Date Input](/components/date-input): editable spinbutton segments for hour, minute, optionally seconds and an AM/PM period. The value is 24-hour text (`HH:mm`, or `HH:mm:ss` with seconds), `null` until the field is complete.

## Installation

```kts
// build.gradle.kts, commonMain.dependencies
implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1")
```

```kotlin
import com.mikepenz.uisdk.components.timeinput.TimeGranularity
import com.mikepenz.uisdk.components.timeinput.TimeInput
import com.mikepenz.uisdk.components.timeinput.TimeInputState
import com.mikepenz.uisdk.components.timeinput.TimeInputScope
import com.mikepenz.uisdk.components.timeinput.rememberTimeInputController
import com.mikepenz.uisdk.components.timeinput.TimeInputReason
import com.mikepenz.uisdk.core.date.DateSegmentType
import com.mikepenz.uisdk.core.date.HourCycle
```

## Composition

```text
TimeInput                 TimeInput(value, onValueChange, granularity, hourCycle, min, max, ...) { info -> }   slot time-input
└── TimeInputSegment      TimeInputScope.TimeInputSegment(index) { segment -> }                                slot time-input-segment
```

`TimeInputSegments()` is the whole field as one block: a row with a `TimeInputSegment` for every entry of `info.segments`, each drawing its text. `segmentModifier` goes on every segment and the trailing lambda draws one. Call `TimeInputSegment(index)` yourself for another arrangement; `index` is the position in `info.segments` (also `DateInputSegmentState.index`).

## Usage

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsDataTest.kt#time-input-basic"
```

An empty field shows placeholders. Digits fill the focused segment and advance; ArrowUp/Down step with wrap (hour 23 wraps to 00 without touching the minutes); `onValueChange` receives the complete `HH:mm` value, or `null` when a segment is erased, with a `DateInputReason`.

### 12-hour clock, seconds, min and max

`hourCycle = HourCycle.H12` shows hours 1-12 with an AM/PM segment (typing `A` or `P` picks it) while the value stays 24-hour. `granularity = TimeGranularity.Second` adds a seconds segment (`Hour` writes `HH:00`). `min`/`max` (`HH:mm`) do not block typing: a value outside them is `info.invalid`.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsDataTest.kt#time-input-options"
```

### Controlled and controller

`value = Controlled(text)` (`Controlled(null)` is an empty field) makes the value yours. The controller sets (`HH:mm[:ss]`), clears and focuses a segment.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsDataTest.kt#time-input-controller"
```

## Own elements

Every part takes `render`, which draws its element with your own composable: put the given `modifier` on exactly one element and call `content` inside it (`PartRender<S>`, where `S` is the state the part's `content` gets). That element is then this part of this instance: slot, role, state, keys, press and focus come with the `modifier`, so give it no click or focus of its own. The part's `modifier` parameter, and marks in it such as `agentSecret()`, stay on a node around your element. A part of your own is a composable on the part's scope, which has the controller API as `api`. See [Build your own component](/guides/build-your-own-component).

## Styling

| Slot | Part | What to read in `content` |
|---|---|---|
| `time-input` | root | `TimeInputState` |
| `time-input-segment` | `TimeInputSegment` | `DateInputSegmentState` (`segment`, `index`, `focused`, `disabled`, `readOnly`, `invalid`, `interaction`, `empty`) |

| State class | Fields |
|---|---|
| `TimeInputState` | `value: String?` (24-hour), `segments: List<DateSegment>` (the visible ones), `invalid`, `empty`, `disabled`, `readOnly`, `required` |
| `DateSegment` (core) | `type` (`Hour`, `Minute`, `Second`, `DayPeriod`, `Literal`), `text`, `value`, `min`, `max`, `editable`, `label` |

## API Reference

### TimeInput

| Parameter | Type | Default | Description |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | Root (slot `time-input`). |
| `value` | `Controlled<String?>?` | `null` | 24-hour `HH:mm` (`HH:mm:ss` for seconds). |
| `defaultValue` | `String?` | `null` | Initial value. |
| `onValueChange` | `((String?, ChangeDetails<TimeInputReason>) -> Unit)?` | `null` | Complete value or `null`; called first, `cancel()` refuses. |
| `granularity` | `TimeGranularity` | `Minute` | `Hour`, `Minute`, `Second`. |
| `hourCycle` | `HourCycle?` | `null` | `H12` adds an AM/PM segment. `null` follows `locale`, else `H24`. |
| `locale` | `String?` | `null` | Chooses the clock when `hourCycle` is `null`. |
| `min`, `max` | `String?` | `null` | `HH:mm` bounds that set `invalid`. |
| `disabled`, `readOnly`, `required` | `Boolean` | `false` | State flags; `required` blocks a [Form](/guides/forms) submission until the value is complete. |
| `name` | `String?` | `null` | Name the value is submitted under in a [Form](/guides/forms) (else the `Field`'s name). |
| `ime` | `Boolean` | `true` on Android and iOS | Adds one invisible text field (slot `time-input-ime`), so a soft keyboard can type. It holds the focus for all segments: they report it in their state and semantics but are no focus targets. |
| `controller` | `Controller<TimeInputApi>?` | `null` | From `rememberTimeInputController()`. |
| `content` | `@Composable TimeInputScope.(TimeInputState) -> Unit` | required | The segments. |

### Parts and controller

| Member | Description |
|---|---|
| `TimeInputSegments(modifier, segmentModifier, content)` | All segments in a row; `content` defaults to the segment text. |
| `TimeInputSegment(index, modifier, content)` | `content: @Composable (DateInputSegmentState) -> Unit`; `index` into `TimeInputState.segments`. |
| `TimeInputApi.value` | 24-hour value, `null` while incomplete. |
| `TimeInputApi.setValue(String?)` | Set (`null` clears); `false` when malformed, canceled or unchanged. |
| `TimeInputApi.clear()` | Clear every segment. |
| `TimeInputApi.focus(type = DateSegmentType.Hour)` | Focus a segment. |
| `TimeGranularity` | `Hour`, `Minute`, `Second` |
| `TimeInputReason` | `InputChange`, `StepKey`, `Paste`, `Reset`, `Restore`, `Imperative` |

## Accessibility

Keys are those of [Date Input](/components/date-input): digits fill and advance, ArrowUp/Down step with wrap, Page keys step further, Home/End jump to the minimum/maximum, Left/Right move between segments (Left on the hour stays on it), Backspace/Delete clear, `A`/`P` pick AM/PM, Ctrl/Cmd+V pastes. Each editable segment is a spinbutton with a name (`ScreenReaderStrings.dateSegment`, see [words a screen reader hears](/guides/concepts#words-a-screen-reader-hears)), value and range; a disabled field exposes disabled segments. Inside a `Field` the label names the group.

### Keyboard

| Key | Effect |
|---|---|
| Digits | Fill the segment and advance. |
| ArrowUp / ArrowDown | Step, with wrap. |
| Page keys | Step further. |
| Home / End | Jump to the minimum / maximum. |
| ArrowLeft / ArrowRight | Move between segments (Left on the hour stays on it). |
| Backspace / Delete | Clear. |
| A / P | Pick AM / PM. |
| Ctrl/Cmd+V | Paste. |

## Differences from ui-sdk React

- No `form` attribute; a [Form](/guides/forms) receives the value (`""` while incomplete), resets and restores it. Without `hourCycle` the clock follows `locale`, else it is 24-hour (ui-sdk reads the browser locale). (`docs/GAPS.md`)
- `min`/`max` flag the value and segments `invalid`; typing is not restricted.

ui-sdk React reference: https://ui-sdk.dev/docs/react/components/time-input
