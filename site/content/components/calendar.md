---
title: Calendar
description: A WAI-ARIA date grid for single, multiple and range selection with min/max, unavailable dates, locales and several months.
section: components
group: Date and color
react: https://ui-sdk.dev/docs/react/components/calendar
---

# Calendar

Use Calendar for picking dates in place: a booking widget, a date filter, the body of a [Date Picker](/components/date-picker). It is a date grid that supports single, multiple and range selection, disabled and unavailable dates, week starts, localized names, several months side by side and complete keyboard navigation. You compose the header and the cells; the component owns the dates.

Dates are `IsoDate(year, month, day)` and a selection is a `DateSelection` (`Empty`, `Single`, `Multiple`, `Span`). `today` is the current date on the platform clock (in `timeZone` when given), read once when the calendar is first composed; pass `today` to override it.

## Installation

```kts
// build.gradle.kts, commonMain.dependencies
implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1")
```

```kotlin
import com.mikepenz.uisdk.components.calendar.Calendar
import com.mikepenz.uisdk.components.calendar.CalendarScope
import com.mikepenz.uisdk.components.calendar.WeekdayFormat
import com.mikepenz.uisdk.components.calendar.rememberCalendarController
import com.mikepenz.uisdk.core.date.CalendarMode
import com.mikepenz.uisdk.core.date.DateMatcher
import com.mikepenz.uisdk.core.date.DateNames
import com.mikepenz.uisdk.core.date.DateRange
import com.mikepenz.uisdk.core.date.DateSelection
import com.mikepenz.uisdk.core.date.IsoDate
import com.mikepenz.uisdk.core.date.PageBy
```

## Composition

```text
Calendar                     Calendar(value, onValueChange, month, mode, min, max, ...) { info -> }   slot calendar
├── CalendarPrevious         CalendarScope.CalendarPrevious { nav -> }                                slot calendar-previous
├── CalendarHeading          CalendarScope.CalendarHeading { heading -> }                             slot calendar-heading
├── CalendarNext             CalendarScope.CalendarNext { nav -> }                                    slot calendar-next
├── CalendarMonthSelect      CalendarScope.CalendarMonthSelect { select -> }                          slot calendar-month-select
├── CalendarYearSelect       CalendarScope.CalendarYearSelect { select -> }                           slot calendar-year-select
└── CalendarGrid             CalendarScope.CalendarGrid(offset) { grid -> }                           slot calendar-grid
    ├── CalendarWeekdays     CalendarScope.CalendarWeekdays(weekNumberHeader) { index -> }            slot calendar-weekdays
    │   └── CalendarWeekday  CalendarScope.CalendarWeekday(index) { weekday -> }                      slot calendar-weekday
    └── CalendarWeeks        CalendarScope.CalendarWeeks(weekNumber) { cell -> }                      slots calendar-weeks, calendar-week
        └── CalendarDay      CalendarScope.CalendarDay(date) { day -> }                               slot calendar-day
```

`CalendarMonth` is a whole month as one block: the grid, its weekday headers and a day per cell. Give `cellModifier` a size so the columns line up; `day` and `weekday` draw the inside of a cell. Compose the parts above yourself for week numbers or `onPress`. The examples on this page share one body, an extension on `CalendarScope`: previous, heading, next, then one `CalendarMonth` per shown month (`offset` 0 is the first). It also holds a helper that prints any selection.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsDataTest.kt#calendar-parts"
```

`CalendarWeeks` calls your lambda once per cell with a `CalendarGridCell` (`date`, `outside`, `hidden`); `CalendarDay` takes `cell.date`. The root is a `Box`.

## Usage

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsDataTest.kt#calendar-basic"
```

The grid is one tab stop: the selected date, else `today`, else the first enabled date. While that day is not on screen (months in a lazy list, a day you leave out), Tab still enters the grid: a day on screen takes focus and becomes the stop. A press selects a day and focuses it. The day cell exposes its ISO date through `CalendarDateKey`/`SemanticsPropertyReceiver.calendarDate`, the full spoken date as its description and `Today`/`Unavailable`/`Range start`/`Range end` as its state description.

### Multiple dates, min, unavailable

`CalendarMode.Multiple` toggles dates and keeps them sorted. `min`/`max` disable dates outside the bounds (and the previous/next buttons at the edge months); `unavailable` (a `DateMatcher`: `Dates`, `Range`, `Weekdays`, `Before`, `After`, `Predicate`, `AnyOf`) dims dates that stay focusable but cannot be picked. `deselectable` lets a press clear the selected date in single mode.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsDataTest.kt#calendar-multiple"
```

### Ranges

`CalendarMode.Range`: the first press sets an anchor (`onAnchorChange`), hovering or moving focus previews the range (`CalendarDayState.preview`), the second press completes it in either order (a `DateSelection.Span`), Escape cancels an unfinished range. `minDays`/`maxDays` reject ranges that are too short or too long, and a range that contains an unavailable date is rejected unless `allowUnavailable`.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsDataTest.kt#calendar-range"
```

### Locale, names, several months

`locale` picks the first weekday (`de-DE` starts on Monday; `weekStartsOn` 0 = Sunday overrides it). There is no common locale data: pass localized `DateNames` for month and weekday names. `weekdayFormat` (`Long`, `Narrow`, `Short`, `TwoLetter`) and `monthFormat` (`NameStyle`) choose the label width. `months = 2` shows two grids and `pageBy = PageBy.Page` makes previous/next move by that many months. `fixedWeeks` always shows six rows, `showOutsideDays = false` hides the neighbouring days (they keep their space), and `CalendarWeeks(weekNumber = ...)` adds ISO week numbers when weeks start on Monday.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsDataTest.kt#calendar-locale"
```

A screen reader hears a day as `Friday, October 16, 2026`: the names come from `names`, the order from `ScreenReaderStrings.calendarDay` ([words a screen reader hears](/guides/concepts#words-a-screen-reader-hears)). Another language sets both.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsDataTest.kt#calendar-words"
```

### Hearing a press

`onValueChange` reports a change, so a press on the day already selected says nothing there: it keeps the date, as in ui-sdk. `CalendarDay(onPress = ...)` hears every press of a day, after it has selected, with what pressed it (pointer, Enter or Space, a screen reader's click). A disabled or hidden day has no press. ui-sdk React has no such prop; you give its day element an `onClick`.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsDataTest.kt#calendar-press"
```

### Controlled value and month, selects, controller

`value` and `month` control the calendar: store what `onValueChange` and `onMonthChange` report (`DateValueReason`, `MonthChangeReason`); `details.cancel()` refuses an uncontrolled change. `CalendarMonthSelect`/`CalendarYearSelect` hand you the options and a `select(value)` function (the years run from `min` to `max`, or ten either side of the shown year). The controller sets the value or month and moves focus.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsDataTest.kt#calendar-controlled"
```

### Time zone

`timeZone` picks today and the first month from that zone's clock.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsP4Test.kt#p4-calendar-timezone"
```

## Own elements

Every part takes `render`, which draws its element with your own composable: put the given `modifier` on exactly one element and call `content` inside it (`PartRender<S>`, where `S` is the state the part's `content` gets). That element is then this part of this instance: slot, role, state, keys, press and focus come with the `modifier`, so give it no click or focus of its own. The part's `modifier` parameter, and marks in it such as `agentSecret()`, stay on a node around your element. A part of your own is a composable on the part's scope, which has the controller API as `api`. `CalendarWeekdays` and `CalendarWeeks` have no state (`PartRender<Unit>`): your element lays the headers out as a row and the week rows as a column; the week rows themselves are not replaceable.

## Styling

| Slot | Part | What to read in `content` |
|---|---|---|
| `calendar` | root | `CalendarRootState` |
| `calendar-previous`, `calendar-next` | buttons | `CalendarNavState` |
| `calendar-heading` | heading | `CalendarHeadingState` (polite live region) |
| `calendar-month-select`, `calendar-year-select` | selects | `CalendarSelectState` |
| `calendar-grid` | `CalendarGrid` | `CalendarGridState` |
| `calendar-weekdays`, `calendar-weekday` | header | `CalendarWeekdayState` |
| `calendar-weeks`, `calendar-week` | rows | `CalendarGridCell` (per cell) |
| `calendar-day` | `CalendarDay` | `CalendarDayState` |

| State class | Fields |
|---|---|
| `CalendarRootState` | `selection`, `month` (first shown, day 1), `mode`, `disabled`, `readOnly`, `focused`, `anchor: IsoDate?` |
| `CalendarHeadingState` | `month`, `label` (`October 2026`, `October – November 2026`) |
| `CalendarNavState` | `month` (the target month), `disabled`, `interaction` |
| `CalendarSelectState` | `value`, `options: List<CalendarSelectOption(value, label, selected)>`, `disabled`, `select: (Int) -> Boolean` |
| `CalendarGridState` | `month`, `label`, `weekdays` (0 = Sunday), `weeks: List<List<CalendarGridCell>>`, `weekNumbers`, `disabled` |
| `CalendarWeekdayState` | `weekday`, `label`, `name` (spoken full name) |
| `CalendarDayState` | `date`, `label`, `selected`, `today`, `outside`, `disabled`, `unavailable`, `hidden`, `focused`, `rangeStart`, `rangeEnd`, `inRange` (`rangeMiddle`), `preview`, `interaction` |

`disabled` marks every day that cannot be picked (out of `min`/`max`, unavailable, or an end the range being picked cannot take). `inRange` includes both ends (`rangeMiddle` does not), and while a range is being picked `rangeStart`, `rangeEnd` and `inRange` describe the pick.

## API Reference

### Calendar

| Parameter | Type | Default | Description |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | Root (slot `calendar`). |
| `mode` | `CalendarMode` | `Single` | `Single`, `Multiple`, `Range`. |
| `value` | `DateSelection?` | `null` | Selection (variant matches `mode`); non-null controls it (`DateSelection.Empty` controls an empty calendar). |
| `defaultValue` | `DateSelection` | `Empty` | Initial selection. |
| `onValueChange` | `((DateSelection, ChangeDetails<DateValueReason>) -> Unit)?` | `null` | Called first; `cancel()` refuses. |
| `month` | `IsoDate?` | `null` | First shown month; non-null controls it. |
| `defaultMonth` | `IsoDate?` | `null` | Initial first shown month. |
| `onMonthChange` | `((IsoDate, ChangeDetails<MonthChangeReason>) -> Unit)?` | `null` | The shown month changed. |
| `onFocusedChange` | `((IsoDate, ChangeDetails<FocusedDateReason>) -> Unit)?` | `null` | The focused date is about to change; `cancel()` keeps it. |
| `onAnchorChange` | `((IsoDate?, ChangeDetails<AnchorReason>) -> Unit)?` | `null` | Range anchor set or cleared. |
| `min`, `max` | `IsoDate?` | `null` | Selectable bounds. |
| `unavailable` | `DateMatcher?` | `null` | Dates that cannot be picked. |
| `disabled` | `Boolean` | `false` | No tab stop; presses ignored. |
| `readOnly` | `Boolean` | `false` | Focus works, selection does not. |
| `deselectable` | `Boolean` | `false` | A press clears the selected date (single). |
| `months` | `Int` | `1` | Months shown (one `CalendarGrid(offset)` each). |
| `pageBy` | `PageBy` | `Month` | Previous/next move one month or `months` months. |
| `locale` | `String?` | `null` | BCP 47 tag; sets the first weekday. |
| `weekStartsOn` | `Int?` | `null` | 0 = Sunday .. 6; default from `locale`, else Sunday. |
| `names` | `DateNames` | `DateNames.English` | Month and weekday names. |
| `weekdayFormat` | `WeekdayFormat` | `Short` | Weekday header width. |
| `monthFormat` | `NameStyle` | `Long` | Month name width. |
| `fixedWeeks` | `Boolean` | `false` | Always six rows. |
| `showOutsideDays` | `Boolean` | `true` | Show neighbouring days. |
| `today` | `IsoDate?` | `null` | The current date. `null` reads the clock in `timeZone`. |
| `timeZone` | `String?` | `null` | IANA zone whose clock says what today is (`currentDate(timeZone)`); `null` is the system time zone. |
| `minDays`, `maxDays` | `Int?` | `null` | Range length limits (days, ends included). |
| `allowUnavailable` | `Boolean` | `false` | Ranges may contain unavailable dates. |
| `controller` | `Controller<CalendarApi>?` | `null` | From `rememberCalendarController()`. |
| `content` | `@Composable CalendarScope.(CalendarRootState) -> Unit` | required | The parts. |

### Parts

| Part | Parameters |
|---|---|
| `CalendarPrevious`, `CalendarNext` | `modifier`, `label: String` (accessible name; default from `ScreenReaderStrings`), `content: @Composable (CalendarNavState) -> Unit` |
| `CalendarHeading` | `modifier`, `content: @Composable (CalendarHeadingState) -> Unit` |
| `CalendarMonthSelect`, `CalendarYearSelect` | `modifier`, `content: @Composable (CalendarSelectState) -> Unit` |
| `CalendarMonth` | `modifier`, `offset: Int = 0`, `cellModifier`, `weekday: @Composable (CalendarWeekdayState) -> Unit`, `render`, `day: @Composable (CalendarDayState) -> Unit` (both default to the label) |
| `CalendarGrid` | `offset: Int = 0`, `modifier`, `content: @Composable (CalendarGridState) -> Unit` |
| `CalendarWeekdays` | `modifier`, `weekNumberHeader: (@Composable () -> Unit)? = null`, `content: @Composable (index: Int) -> Unit` |
| `CalendarWeekday` | `index: Int`, `modifier`, `content: @Composable (CalendarWeekdayState) -> Unit` |
| `CalendarWeeks` | `modifier`, `weekNumber: (@Composable (Int) -> Unit)? = null`, `content: @Composable (CalendarGridCell) -> Unit` |
| `CalendarDay` | `value: IsoDate`, `modifier`, `onPress: ((ChangeSource) -> Unit)? = null` (every press, also one that changes nothing), `content: @Composable (CalendarDayState) -> Unit` |

### CalendarApi, data and enums

| Member | Description |
|---|---|
| `value`, `setValue(DateSelection)` | Selection (reason `Imperative` unless one is passed); `false` when disabled, read-only, canceled, unchanged, the wrong shape for the mode or containing an unpickable date. |
| `month`, `setMonth(IsoDate)`, `previous()`, `next()` | Shown month (the write methods take a reason; `previous`/`next` default to `Imperative`). |
| `focus(date = null)` | Focus a date (turning months) or the tab-stop date. |
| `DateSelection` | `Empty`, `Single(date)`, `Multiple(dates)`, `Span(range: DateRange)` |
| `IsoDate(year, month, day)`, `DateRange(start, end)` | Dates (`weekday` 0 = Sunday, ISO `toString`, `IsoDate.parse`). |
| `DateMatcher` | `Dates`, `Range(from, to)`, `Weekdays`, `Before`, `After`, `Predicate`, `AnyOf` |
| `CalendarMode`, `PageBy`, `WeekdayFormat`, `NameStyle` | Enums: `Single/Multiple/Range`, `Month/Page`, `Long/Narrow/Short/TwoLetter`, `Long/Short/Narrow` |
| `DateValueReason` | `ItemPress`, `InputCommit`, `PresetPress`, `ClearPress`, `Reset`, `Restore`, `Imperative` |
| `MonthChangeReason` | `PreviousPress`, `NextPress`, `SelectChange`, `KeyboardNavigation`, `FocusChange`, `Imperative`, `ItemPress` |
| `FocusedDateReason` | `ItemPress`, `ListNavigation`, `Imperative`, `FocusIn` |
| `AnchorReason` | `ItemPress`, `EscapeKey`, `Imperative` |
| `DateNames(months, monthsShort, weekdays, weekdaysShort, weekdaysNarrow)` | Localized names (12 months and 7 weekdays, Sunday first). |
| `CalendarDateKey`, `calendarDate` | Semantics key carrying a day cell's ISO date. |

## Accessibility

### Keyboard (in the grid)

| Key | Effect |
|---|---|
| `Tab` | One tab stop in the grid. |
| `ArrowLeft` / `ArrowRight` | Previous / next day (swapped in RTL); crossing a month edge turns the month. |
| `ArrowUp` / `ArrowDown` | Previous / next week. |
| `Home` / `End` | Start / end of the week. |
| `PageUp` / `PageDown` | Previous / next month. |
| `Shift`+`PageUp` / `PageDown` | Previous / next year. |
| `Enter` / `Space` | Select the focused date. |
| `Escape` | Cancel an unfinished range. |

Semantics: the grid is named by its month and carries collection info; each day is described by its full date, `selected`, `disabled` (out of `min`/`max`) and a state description with `Today`/`Unavailable`/`Range start`/`Range end`, and has a click action for assistive technology. The full date and the state words come from `LocalScreenReaderStrings` ([words a screen reader hears](/guides/concepts#words-a-screen-reader-hears)). The heading is a heading and a polite live region; weekday headers are named by the full weekday. Outside days are pressable but not focusable; hidden outside days are removed from the tree.

## Differences from ui-sdk React

- Dates are `IsoDate` and selections `DateSelection`, not ISO strings/arrays.
- `unavailable` is a `DateMatcher` (`Dates`, `Range`, `Weekdays`, `Before`, `After`, `Predicate`) instead of the dates/`{from,to}`/`{weekday}` union.
- Today is read once, when the calendar is first composed. Names come from `DateNames`; `locale` only selects the first weekday.
- The root and the part tree are Kotlin scopes; the state is read from the `CalendarDayState` fields instead of `data-*` attributes.
- In a several-month view a day outside its month is not de-duplicated.

ui-sdk React reference: https://ui-sdk.dev/docs/react/components/calendar
