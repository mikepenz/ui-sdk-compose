---
title: Date Picker
description: A typed segmented date input, a trigger and a calendar popup for one date or a range, with presets and a clear button.
section: components
group: Date and color
react: https://ui-sdk.dev/docs/react/components/date-picker
---

# Date Picker

Use Date Picker to let people type a date or pick it from a popup [Calendar](/components/calendar). It composes a segmented input ([Date Input](/components/date-input)), a trigger, a hint, a clear button, optional presets and the calendar popup. It selects one date or one range.

The popup is rendered by `PopupHost`: compose the picker below it (the quick start of the README sets it up). `today` is the current date on the platform clock (in `timeZone` when given); pass `today` to override it.

## Installation

```kts
// build.gradle.kts, commonMain.dependencies
implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1")
```

```kotlin
import com.mikepenz.uisdk.components.datepicker.DatePicker
import com.mikepenz.uisdk.components.datepicker.rememberDatePickerController
import com.mikepenz.uisdk.core.date.CalendarMode
import com.mikepenz.uisdk.core.date.DatePickerOpenReason
import com.mikepenz.uisdk.core.date.DateRange
import com.mikepenz.uisdk.core.date.DateSelection
import com.mikepenz.uisdk.core.date.IsoDate
```

## Composition

```text
DatePicker                      DatePicker(value, open, closeOnSelect, min, max, ...) { info -> }
├── DatePickerInput             DatePickerScope.DatePickerInput(end) { DateInputState -> }                  slot date-picker-input (a DateInput)
│   └── DateInputSegment        DateInputScope.DateInputSegment(index) { }                                 slot date-input-segment
├── DatePickerTrigger           DatePickerScope.DatePickerTrigger { trigger -> }                           slot date-picker-trigger
├── DatePickerHint              DatePickerScope.DatePickerHint { hint -> }                                 slot date-picker-hint
├── DatePickerClear             DatePickerScope.DatePickerClear { clear -> }                               slot date-picker-clear
├── DatePickerPreset            DatePickerScope.DatePickerPreset(value) { preset -> }                      slot date-picker-preset
└── DatePickerContent           DatePickerScope.DatePickerContent(side, align, ...) { CalendarScope... }   slot date-picker-content
    └── (the Calendar parts)    CalendarPrevious, CalendarHeading, CalendarGrid, CalendarDay, ...          see Calendar
```

The popup content has the `CalendarScope` of the [Calendar](/components/calendar) page: the examples reuse the `DataCalendarParts` body shown there (previous, heading, next, one `CalendarMonth` per month). The input draws its segments with the `DateInputSegments()` block of [Date Input](/components/date-input).

## Usage

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsDataTest.kt#date-picker-basic"
```

Typing fills the input segment by segment; a complete valid date is committed (`DateValueReason.InputCommit`) and the calendar moves to its month. A date that does not exist, is outside `min`/`max` or is unavailable marks the picker `invalid` and is not committed. The trigger (or Alt+Down in the input or on the trigger) opens the popup; on open focus goes to the selected date, then today. Pressing a day selects it and, with `closeOnSelect` (default), closes the popup and returns focus to the trigger. Escape closes (or first cancels an unfinished range). The clear button empties the value and focuses the input.

### Range, presets, open state and locale

`DateRangePicker` takes two inputs (`DatePickerInput(end = true)` holds the end) and closes after the second date. `DatePickerPreset` picks a ready-made value and closes the popup. `open` controls the popup: store what `onOpenChange` reports (`DatePickerOpenReason`). `locale` sets the input pattern (`en-GB`: day/month/year) and the first weekday; `pattern` overrides the input order.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsDataTest.kt#date-picker-range"
```

### Controlled value, bounds and controller

`value` (`Controlled(null)` for an empty controlled picker) makes the value yours. `min`/`max`/`unavailable`/`minDays`/`maxDays` bound the selection. The controller opens, closes, sets and clears. Note that a press outside the popup (for example on your own button) dismisses it with `OutsidePress` while the button's action still runs.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsDataTest.kt#date-picker-controller"
```

### Typed and pasted text

`DatePickerTextInput` reads free text instead of fixed segments. Use it in place of `DatePickerInput`.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsP4Test.kt#p4-datepicker-text"
```

## Own elements

Every part that has an element takes `render`, which draws that element with your own composable: put the given `modifier` on exactly one element and call `content` inside it (`PartRender<S>`, where `S` is the state the part's `content` gets). That element is then this part of this instance: slot, role, state, keys, press and focus come with the `modifier`, so give it no click or focus of its own. The part's `modifier` parameter, and marks in it such as `agentSecret()`, stay on a node around your element. `DatePickerTextInput` takes a `TextPartRender`, which gets the `modifier` for the text field and a `UiTextBinding` with everything else it needs. `DatePicker` itself has no element, so it has none. A part of your own is a composable on the part's scope, which has the controller API as `api`. See [Build your own component](/guides/build-your-own-component).

## Styling

`DatePicker` itself is no element: it adds no layout node and has no slot, so your layout holds only the trigger and the other parts you place (the content is rendered by the `PopupHost`). Its `content` lambda receives `DatePickerRootState`.

| Slot | Part | What to read in `content` |
|---|---|---|
| `date-picker-input` | `DatePickerInput`, `DatePickerTextInput` | `DateInputState` (see [Date Input](/components/date-input)), `DatePickerTextInputState` |
| `date-picker-trigger` | `DatePickerTrigger` | `DatePickerTriggerState` (`open`, `disabled`, `interaction`, `invalid`) |
| `date-picker-hint` | `DatePickerHint` | `DatePickerHintState` (`placeholder` `MM/DD/YYYY`, `example`) |
| `date-picker-clear` | `DatePickerClear` | `DatePickerClearState` (`empty`, `disabled`, `interaction`) |
| `date-picker-preset` | `DatePickerPreset` | `DatePickerPresetState` (`selected`, `disabled`, `interaction`) |
| `date-picker-content` | `DatePickerContent` | `DatePickerContentState` (`open`), then the [Calendar](/components/calendar) parts |

| State class | Fields |
|---|---|
| `DatePickerRootState` | `selection`, `mode`, `open`, `disabled`, `readOnly`, `invalid` |

## API Reference

### DatePicker

| Parameter | Type | Default | Description |
|---|---|---|---|
| `value` | `Controlled<IsoDate?>?` (`DateRangePicker`: `Controlled<DateRange?>?`) | `null` | The date or range; non-null controls it. |
| `defaultValue` | `IsoDate?` (`DateRange?`) | `null` | Initial selection. |
| `onValueChange` | `((IsoDate?, ChangeDetails<DateValueReason>) -> Unit)?` (`DateRange?`) | `null` | Called first; `cancel()` refuses. |
| `open` | `Boolean?` | `null` | Popup state; non-null controls it. |
| `defaultOpen` | `Boolean` | `false` | Initially open. |
| `onOpenChange` | `((Boolean, ChangeDetails<DatePickerOpenReason>) -> Unit)?` | `null` | Popup opened/closed. |
| `month` | `IsoDate?` | `null` | First shown month. |
| `defaultMonth` | `IsoDate?` | `null` | Initial month. |
| `onMonthChange` | `((IsoDate, ChangeDetails<MonthChangeReason>) -> Unit)?` | `null` | The shown month is about to change; `cancel()` keeps it. |
| `closeOnSelect` | `Boolean` | `true` | Close once the value is complete. |
| `dismissible` | `Boolean` | `true` | Outside press/Escape may close. |
| `onDismissAttempt` | `((ChangeDetails<PopupReason>) -> Unit)?` | `null` | Veto hook for dismissals. |
| `min`, `max` | `IsoDate?` | `null` | Bounds (typed and picked dates). |
| `unavailable` | `DateMatcher?` | `null` | Dates that cannot be chosen. |
| `minDays`, `maxDays` | `Int?` | `null` | Range length limits. |
| `allowUnavailable` | `Boolean` | `false` | Ranges may contain unavailable dates. |
| `months`, `pageBy` | `Int`, `PageBy` | `1`, `Month` | Calendar layout. |
| `disabled`, `readOnly` | `Boolean` | `false` | `disabled` does not open; `readOnly` opens and keeps the value. |
| `locale` | `String?` | `null` | Input pattern and first weekday. |
| `weekStartsOn` | `Int?` | `null` | Override the first weekday. |
| `pattern` | `DatePattern` | from `locale`, else `MonthDayYear` | Order of the typed segments. |
| `names` | `DateNames` | `English` | Names for calendar and spoken text. |
| `weekdayFormat`, `monthFormat` | `WeekdayFormat`, `NameStyle` | `Short`, `Long` | Label widths. |
| `fixedWeeks`, `showOutsideDays` | `Boolean` | `false`, `true` | Calendar grid options. |
| `today` | `IsoDate?` | `null` | The current date. `null` reads the clock in `timeZone`. |
| `timeZone` | `String?` | `null` | IANA zone whose clock says what today is; `null` is the system time zone. |
| `required` | `Boolean` | `false` | Blocks a [Form](/guides/forms) submission without a complete value; `DatePickerRootState.required`/`valueMissing`. |
| `invalid` | `Boolean` | `false` | Shows the picker as invalid (an invalid `Field` does too): `error` semantics on the trigger and inputs, `invalid` in the root, trigger and text input state. |
| `presentation` | `Presentation` | `Popover` | `Popover`, `Sheet` or `Auto`. |
| `name` | `String?` | `null` | Name the value is submitted under in a [Form](/guides/forms) (else the `Field`'s name). |
| `controller` | `Controller<DatePickerApi>?` | `null` | From `rememberDatePickerController()`. |
| `content` | `@Composable DatePickerScope.(DatePickerRootState) -> Unit` | required | The parts. |

### Parts

| Part | Parameters |
|---|---|
| `DatePickerInput` | `end: Boolean = false`, `modifier`, `content: @Composable DateInputScope.(DateInputState) -> Unit` |
| `DatePickerTextInput` | `end: Boolean = false`, `modifier`, `textStyle`, `decorator: @Composable (DatePickerTextInputState, field) -> Unit` (free text; Enter or leaving the field commits) |
| `DatePickerTrigger` | `modifier`, `content: @Composable (DatePickerTriggerState) -> Unit` (named "Choose date, <date>") |
| `DatePickerHint` | `modifier`, `content: @Composable (DatePickerHintState) -> Unit` |
| `DatePickerClear` | `modifier`, `content: @Composable (DatePickerClearState) -> Unit` |
| `DatePickerPreset` | `value: DateSelection`, `modifier`, `content: @Composable (DatePickerPresetState) -> Unit` |
| `DatePickerContent` | `modifier`, `side: Side? = null`, `align: Align? = null`, `sideOffset: Dp = 4.dp`, `alignOffset: Dp = 0.dp`, `collisionPadding: Dp = 8.dp`, `title: String` (`ScreenReaderStrings.chooseDate`, "Choose date"), `content: @Composable CalendarScope.(DatePickerContentState) -> Unit` |

### DatePickerApi and reasons

| Member | Description |
|---|---|
| `value`, `setValue(DateSelection)`, `clear()` | Value (`Imperative`); `false` when refused. |
| `month`, `setMonth(IsoDate)`, `previous()`, `next()` | Shown month. |
| `focus(date = null)` | Focus a date in the open calendar. |
| `isOpen`, `setOpen(Boolean)`, `open()`, `close()`, `toggle()` | Popup (reason `Imperative` unless one is passed; the value and month writes take one too). |
| `DatePickerOpenReason` | `TriggerPress`, `OutsidePress`, `EscapeKey`, `FocusOut`, `Back`, `Swipe`, `SelectionComplete`, `KeyboardShortcut`, `ClearPress`, `Imperative` |
| `DateValueReason` | `ItemPress`, `InputCommit`, `PresetPress`, `ClearPress`, `Reset`, `Restore`, `Imperative` |

## Accessibility

### Keyboard

| Key | Effect |
|---|---|
| Digits, arrows, `Backspace` in the input | Edit the date like [Date Input](/components/date-input). |
| `Alt`+`ArrowDown` (input or trigger) | Open the calendar (reason `KeyboardShortcut`). |
| `Enter` / `Space` on the trigger | Toggle the popup. |
| Calendar keys | As in [Calendar](/components/calendar) (arrows, Page keys, Enter/Space select). |
| `Escape` | Cancel an unfinished range, then close and return focus to the trigger. |

Semantics: the trigger is named "Choose date" plus the chosen date; the input exposes an error ("Enter a valid date.") while `invalid`; the popup is titled `title` and focus moves into it on open. These words come from `LocalScreenReaderStrings` ([words a screen reader hears](/guides/concepts#words-a-screen-reader-hears)), as do the names of the inputs, the segments and the clear button. Compose has no dialog role, popup semantics use custom keys (`docs/GAPS.md`).

## Differences from ui-sdk React

- No `container`, `keepMounted`, `onOpenChangeComplete`, `startName`/`endName` or `form`: a [Form](/guides/forms) receives ISO dates under `name` (two entries for a range).
- One date (`DatePicker`) or one range (`DateRangePicker`); several separate dates are `Calendar(mode = CalendarMode.Multiple)`.
- Today is read once, when the picker is first composed. Names come from `names`; `locale` selects the typed pattern and first weekday.
- `DatePickerInput` is the segmented field (`DateInputScope` parts); `DatePickerTextInput` is the free-text input that parses typed and pasted dates.

ui-sdk React reference: https://ui-sdk.dev/docs/react/components/date-picker
