---
title: Date Input
description: A segmented date (and optional time) field: type digits, step with arrows, with locale order, min/max and unavailable dates.
section: components
group: Date and color
react: https://ui-sdk.dev/docs/react/components/date-input
---

# Date Input

Use Date Input for typing a date without a popup: a row of editable segments (month, day, year, and optionally hour, minute, second and AM/PM) separated by literals. Each segment is a spinbutton: digits fill it and advance, arrows step it. The value is ISO text (`2026-10-21`, or `2026-10-21T14:30` with a time granularity) and is `null` until every segment is filled with a date that exists.
For a field with a popup calendar see [Date Picker](/components/date-picker), for time only see [Time Input](/components/time-input).

## Installation

```kts
// build.gradle.kts, commonMain.dependencies
implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1")
```

```kotlin
import com.mikepenz.uisdk.components.dateinput.DateInput
import com.mikepenz.uisdk.components.dateinput.DateInputState
import com.mikepenz.uisdk.components.dateinput.DateInputScope
import com.mikepenz.uisdk.components.dateinput.rememberDateInputController
import com.mikepenz.uisdk.core.date.DateGranularity
import com.mikepenz.uisdk.core.date.DateInputReason
import com.mikepenz.uisdk.core.date.DateMatcher
import com.mikepenz.uisdk.core.date.DateSegmentType
import com.mikepenz.uisdk.core.date.HourCycle
import com.mikepenz.uisdk.core.date.IsoDate
```

## Composition

```text
DateInput / DateTimeInput  DateInput(value, onValueChange, locale, min, max, ...) { state -> }              slot date-input
└── DateInputSegment      DateInputScope.DateInputSegment(index) { segment -> }                              slot date-input-segment
```

`DateInputSegments()` is the whole field as one block: a row with a `DateInputSegment` for every entry of `info.segments` (editable ones and literal separators, in display order), each drawing its text. `segmentModifier` goes on every segment and the trailing lambda draws one. Call `DateInputSegment(index)` yourself for another arrangement.

## Usage

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsDataTest.kt#date-input-basic"
```

Empty segments show placeholders (`mm`, `dd`, `yyyy`). The default order is month/day/year. Digits fill the focused segment and advance when it cannot take another digit; ArrowUp/Down step with wrap (an empty segment starts from `today`); Left/Right move between segments; Backspace/Delete clear. `onValueChange` receives the complete ISO value, or `null` when a segment is erased, together with a `DateInputReason`. A date that does not exist (31 February) is `invalid` and not reported.
`today` is the current date on the platform clock; `timeZone` picks the zone and `today` overrides the date.

### Locale, time and constraints

`locale` selects the numeric pattern (`de-DE`: day.month.year); `pattern` overrides it. `DateInput` holds an `IsoDate`; `DateTimeInput` holds a `DateTimeValue` and its `granularity` adds hour/minute/second segments. Their clock is the `locale`'s (24-hour without one); `hourCycle` overrides it, and `HourCycle.H12` adds an AM/PM segment (typing `A`/`P` picks it). The value stays 24-hour. `min`/`max` (`IsoDate`, `DateTimeValue`) and `unavailable` (`DateMatcher`) mark values outside them `invalid` without blocking typing.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsDataTest.kt#date-input-locale"
```

### Controlled and controller

`value = Controlled(date)` (also `null`) makes the value yours. The controller can set the value, clear, paste text read with the field's pattern (`DateInputReason.Paste`) and focus a segment.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsDataTest.kt#date-input-controller"
```

Inside a `Field`, the field label names the group and a press on the label focuses the first segment.

## Own elements

Every part takes `render`, which draws its element with your own composable: put the given `modifier` on exactly one element and call `content` inside it (`PartRender<S>`, where `S` is the state the part's `content` gets). That element is then this part of this instance: slot, role, state, keys, press and focus come with the `modifier`, so give it no click or focus of its own. The part's `modifier` parameter, and marks in it such as `agentSecret()`, stay on a node around your element. A part of your own is a composable on the part's scope, which has the controller API as `api`. See [Build your own component](/guides/build-your-own-component).

## Styling

| Slot | Part | What to read in `content` |
|---|---|---|
| `date-input` | root | `DateInputState` |
| `date-input-segment` | `DateInputSegment` | `DateInputSegmentState` |

| State class | Fields |
|---|---|
| `DateInputState` | `value: IsoDate?`, `dateTime: DateTimeValue?`, `segments: List<DateSegment>`, `invalid`, `empty`, `disabled`, `readOnly`, `required` |
| `DateSegment` (core) | `type: DateSegmentType`, `text`, `value: Int?`, `min`, `max`, `editable`, `label` |
| `DateInputSegmentState` | `segment`, `index`, `focused`, `disabled`, `readOnly`, `invalid`, `interaction`, and `empty` (an editable segment without a value) |

`DateSegmentType`: `Year`, `Month`, `Day`, `Hour`, `Minute`, `Second`, `DayPeriod`, `Literal`.

## API Reference

### DateInput

| Parameter | Type | Default | Description |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | Root (slot `date-input`). |
| `value` | `Controlled<IsoDate?>?`, `DateTimeInput`: `Controlled<DateTimeValue?>?` | `null` | Non-null controls the field. |
| `defaultValue` | `IsoDate?` / `DateTimeValue?` | `null` | Initial value. |
| `onValueChange` | `((IsoDate?, ChangeDetails<DateInputReason>) -> Unit)?` (`DateTimeValue?` for `DateTimeInput`) | `null` | Complete value or `null`; called first, `cancel()` refuses. |
| `granularity` | `DateGranularity` | `Minute` | `DateTimeInput` only: `Hour`, `Minute`, `Second`. |
| `hourCycle` | `HourCycle?` | `null` | `H12` adds an AM/PM segment. `null` follows `locale`, else `H24`. |
| `locale` | `String?` | `null` | BCP 47 tag selecting the pattern. |
| `pattern` | `DatePattern` | from `locale`, else `MonthDayYear` | Segment order and separator. |
| `min`, `max` | `IsoDate?` / `DateTimeValue?` | `null` | Bounds; a value outside is `invalid`. |
| `unavailable` | `DateMatcher?` | `null` | Dates flagged invalid. |
| `names` | `DateNames` | `English` | Names used by the model. |
| `today` | `IsoDate?` | `null` | Seeds a stepped empty segment. `null` is the current date in `timeZone`. |
| `timeZone` | `String?` | `null` | IANA zone whose clock says what today is; `null` is the system time zone. |
| `disabled` | `Boolean` | `false` | No focus, no editing. |
| `readOnly` | `Boolean` | `false` | Focus works, editing does not. |
| `required` | `Boolean` | `false` | Blocks a [Form](/guides/forms) submission until the value is complete; in `DateInputState`. |
| `invalid` | `Boolean` | `false` | Shows the control as invalid; a surrounding `Field(invalid = true)` does too. In the state. |
| `name` | `String?` | `null` | Name the value is submitted under in a [Form](/guides/forms) (else the `Field`'s name). |
| `ime` | `Boolean` | `true` on Android and iOS | Adds one invisible text field (slot `date-input-ime`), so a soft keyboard can type. It holds the focus for all segments: they report it in their state and semantics but are no focus targets. |
| `controller` | `Controller<DateInputApi>?` | `null` | From `rememberDateInputController()`. |
| `content` | `@Composable DateInputScope.(DateInputState) -> Unit` | required | The segments. |

### Parts

| Part | Parameters |
|---|---|
| `DateInputSegments` | `modifier`, `segmentModifier`, `content: @Composable (DateInputSegmentState) -> Unit` (defaults to the segment text) |
| `DateInputSegment` | `index: Int`, `modifier`, `content: @Composable (DateInputSegmentState) -> Unit` (an editable segment is a spinbutton, a literal plain text) |

### DateInputApi and reasons

| Member | Description |
|---|---|
| `value`, `dateTime` | The value as `IsoDate?` and `DateTimeValue?`, `null` while incomplete. |
| `setValue(IsoDate?)`, `setDateTime(DateTimeValue?)` | Set (`null` clears); `false` when canceled or unchanged. |
| `clear()` | Clear every segment. |
| `paste(text)` | Read text with the field's pattern (reason `Paste`). |
| `focus(type: DateSegmentType? = null)` | Focus a segment (default: the first editable one). |
| `DateInputReason` | `InputChange`, `StepKey`, `Paste`, `Reset`, `Restore`, `Imperative` (`Reset`/`Restore` come from a form) |

## Accessibility

### Keyboard (on a segment)

| Key | Effect |
|---|---|
| Digits | Fill the segment and advance when it cannot take another digit. |
| `ArrowUp` / `ArrowDown` | Step by one with wrap; an empty segment starts from `today`. |
| `/` `.` `-` `:` `,` space | Move to the next segment (ignored right after it advanced by itself). |
| `PageUp` / `PageDown` | Step further (for example 10 years). |
| `Home` / `End` | Minimum / maximum. |
| `ArrowLeft` / `ArrowRight` | Previous / next editable segment (literals are skipped). |
| `Backspace` / `Delete` | Clear the segment (one digit at a time while typing); Backspace on an empty segment moves back. |
| `A` / `P` | AM / PM (12-hour clock). |
| `Ctrl`/`Cmd`+`V` | Paste a date. |

Semantics: each editable segment is a spinbutton named by its type ("month", "day", ...; `ScreenReaderStrings.dateSegment`, see [words a screen reader hears](/guides/concepts#words-a-screen-reader-hears)) with the current value and its min/max range; a disabled field exposes disabled segments; read-only fields keep focus but ignore keys.

## Differences from ui-sdk React

- No `form` attribute; a [Form](/guides/forms) receives the ISO text (`""` while incomplete), resets and restores it.
- Compose has no common locale data: `locale` selects the numeric pattern and the clock from a built-in table, and without one the order is month/day/year on a 24-hour clock (ui-sdk reads the page's language).
- `value`, `min` and `max` are `IsoDate` / `DateTimeValue` (ui-sdk: ISO strings); `unavailable` is a `DateMatcher`.
- Delete removes one digit of a partly typed segment (ui-sdk empties it), PageUp/PageDown move the year by 10 (ui-sdk: 5), and an empty segment announces its placeholder rather than "Empty".

ui-sdk React reference: https://ui-sdk.dev/docs/react/components/date-input
