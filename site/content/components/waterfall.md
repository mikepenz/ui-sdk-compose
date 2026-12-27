---
title: Waterfall
description: A WAI-ARIA treegrid of spans on a time axis, for traces, build timelines and request waterfalls.
section: components
group: Data display
react: https://ui-sdk.dev/docs/react/components/waterfall
---

# Waterfall

Use Waterfall to show nested spans (a request trace, a build, a profile) as rows with a bar positioned in a shared time window. Spans nest, start collapsed, can be selected, and the whole grid is keyboard-navigable as a treegrid. You draw the rows, the axis and the bars; `Modifier.waterfallSpan` places a bar from the percentages in the row state.

## Installation

```kts
// build.gradle.kts, commonMain.dependencies
implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1")
```

```kotlin
import com.mikepenz.uisdk.components.waterfall.Waterfall
import com.mikepenz.uisdk.components.waterfall.WaterfallItem
import com.mikepenz.uisdk.components.waterfall.WaterfallRange
import com.mikepenz.uisdk.components.waterfall.rememberWaterfallController
import com.mikepenz.uisdk.components.waterfall.waterfallSpan
```

## Composition

```text
Waterfall                          Waterfall(items, range, value, expanded, cells, ...) { state -> }   slot waterfall
├── WaterfallHeaderRow             WaterfallScope.WaterfallHeaderRow { }                               slot waterfall-header-row
│   ├── WaterfallColumnHeader      WaterfallScope.WaterfallColumnHeader { }                            slot waterfall-column-header
│   ├── WaterfallAxis              WaterfallScope.WaterfallAxis(maxTicks) { ticks -> }                 slot waterfall-axis
│   │   └── WaterfallTick          WaterfallScope.WaterfallTick(time) { tick -> }                      slot waterfall-tick
│   └── WaterfallMark              WaterfallScope.WaterfallMark(time) { mark -> }                      slot waterfall-mark
├── WaterfallRows                  WaterfallScope.WaterfallRows(rowModifier) { row -> }   (one WaterfallRow per visible span)
└── WaterfallRow                   WaterfallScope.WaterfallRow(value) { row -> }                       slot waterfall-row
    ├── WaterfallRowHeader         WaterfallRowScope.WaterfallRowHeader { row -> }                     slot waterfall-row-header
    ├── WaterfallIndicator         WaterfallRowScope.WaterfallIndicator { row -> }                     slot waterfall-indicator
    ├── WaterfallCell              WaterfallRowScope.WaterfallCell(index) { row -> }                   slot waterfall-cell
    └── WaterfallBar               WaterfallRowScope.WaterfallBar { row -> }                           slot waterfall-bar
```

The root is a `Column`, a row is a `Row`: give each part its width through its `modifier` so the header cell, the axis and the bar line up. The bar is always the last grid cell; `cells` (default `1`) adds `WaterfallCell`s before it.

## Usage

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsDataTest.kt#waterfall-basic"
```

`WaterfallItem(value, label, start, duration, children)` uses milliseconds on one clock. The window defaults to the earliest start to the latest end (`waterfallExtent`). `WaterfallRows` renders a row for every visible span; `row.bar` is a `WaterfallBarMetrics` (`start`, `size` in percent, `outside`), `row.barLabel` the accessible text ("Starts at 100 ms, lasts 200 ms").
Tab enters the grid on the first row (one tab stop). Right expands a span, then walks into its cells; Left walks back, then collapses or goes to the parent; Enter/Space or a press select a row; the indicator toggles without selecting.

### Controlled value, window, cells and formatting

`value` (`Controlled(selected)`, also for `null`) and `expanded` control the selected span and the open spans: store what `onValueChange`/`onExpandedChange` report. `range` fixes the window (spans outside are clamped, fully outside bars have `size` 0), `format` turns milliseconds into text for the axis and the default bar label, `getBarLabel` replaces the label, and `cells = 2` adds a focusable cell before the bar.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsDataTest.kt#waterfall-controlled"
```

## Own elements

Every part that has an element takes `render`, which draws that element with your own composable: put the given `modifier` on exactly one element and call `content` inside it (`PartRender<S>`, where `S` is the state the part's `content` gets). That element is then this part of this instance: slot, role, state, keys, press and focus come with the `modifier`, so give it no click or focus of its own. The part's `modifier` parameter, and marks in it such as `agentSecret()`, stay on a node around your element. `WaterfallRows` only loops, so it has none. A part of your own is a composable on the part's scope, which has the controller API as `api`.

## Styling

| Slot | Part | What to read |
|---|---|---|
| `waterfall` | root | `WaterfallState` (`range`, `value`, `expanded`) |
| `waterfall-header-row`, `waterfall-column-header` | header | — |
| `waterfall-axis`, `waterfall-tick`, `waterfall-mark` | axis, tick, mark | `WaterfallTickData` (`time`, `label`, `position` 0..100, `outside`); hidden from accessibility (axis) |
| `waterfall-row` | `WaterfallRow` | `WaterfallRowState` |
| `waterfall-row-header`, `waterfall-indicator`, `waterfall-cell`, `waterfall-bar` | row parts | `WaterfallRowState` |

| State class | Fields |
|---|---|
| `WaterfallState` | `range: WaterfallRange`, `value: String?`, `expanded: Set<String>` |
| `WaterfallRowState` | `value`, `label`, `expanded`, `selected`, `branch`, `level` (1 at the top), `index` (visible position), `bar: WaterfallBarMetrics`, `barLabel`, `interaction` |
| `WaterfallBarMetrics` | `start`, `size` (percent of the window), `outside` |
| `WaterfallTickData` | `time`, `label`, `position`, `outside` |

## API Reference

### Waterfall

| Parameter | Type | Default | Description |
|---|---|---|---|
| `items` | `List<WaterfallItem>` | required | Nested spans. |
| `modifier` | `Modifier` | `Modifier` | Root (slot `waterfall`). |
| `range` | `WaterfallRange?` | `null` | Time window in ms; `null` = `waterfallExtent(items)`. |
| `value` | `Controlled<String?>?` | `null` | Selected span. |
| `defaultValue` | `String?` | `null` | Initially selected span. |
| `onValueChange` | `((String?, ChangeDetails<WaterfallValueReason>) -> Unit)?` | `null` | Called first; `cancel()` refuses. |
| `expanded` | `Set<String>?` | `null` | Open spans; non-null controls. |
| `defaultExpanded` | `Set<String>` | `emptySet()` | Initially open spans. |
| `onExpandedChange` | `((Set<String>, ChangeDetails<WaterfallExpandedReason>) -> Unit)?` | `null` | Open spans changed. |
| `onHighlight` | `((String, Int) -> Unit)?` | `null` | Keyboard focus moved to a row (value, visible index). |
| `format` | `(Double) -> String` | `::defaultWaterfallFormat` | Milliseconds to text (`120 ms`, `1.5 s`). |
| `getBarLabel` | `((WaterfallItem, Double, Double) -> String)?` | `null` | Accessible bar text from item, start, duration. |
| `cells` | `Int` | `1` | Grid cells per row including the bar. |
| `controller` | `Controller<WaterfallApi>?` | `null` | From `rememberWaterfallController()`. |
| `content` | `@Composable WaterfallScope.(WaterfallState) -> Unit` | required | The parts. |

### Parts

| Part | Parameters |
|---|---|
| `WaterfallHeaderRow` | `modifier`, `content: @Composable () -> Unit` (a `Row`) |
| `WaterfallColumnHeader` | `modifier`, `content: @Composable () -> Unit` |
| `WaterfallAxis` | `modifier`, `maxTicks: Int = 6`, `content: @Composable (List<WaterfallTickData>) -> Unit` |
| `WaterfallTick`, `WaterfallMark` | `modifier`, `time: Double`, `content: @Composable (WaterfallTickData) -> Unit = {}` |
| `WaterfallRows` | `rowModifier: (WaterfallVisibleRow) -> Modifier = { Modifier }`, `content: @Composable WaterfallRowScope.(WaterfallRowState) -> Unit` |
| `WaterfallRow` | `value: String`, `modifier`, `content: @Composable WaterfallRowScope.(WaterfallRowState) -> Unit` |
| `WaterfallRowHeader`, `WaterfallIndicator`, `WaterfallBar` | `modifier`, `content: @Composable (WaterfallRowState) -> Unit` |
| `WaterfallCell` | `modifier`, `index: Int = 0`, `content: @Composable (WaterfallRowState) -> Unit` |
| `Modifier.waterfallSpan(start, size)` | Places an element at `start`..`start + size` percent of the parent's width (mirrored in RTL); takes no horizontal layout space. |
| `WaterfallScope.rows` | The visible `WaterfallVisibleRow`s. |

### WaterfallApi, data and enums

| Member | Description |
|---|---|
| `value`, `setValue(String?)` | Selected span (reason `Imperative` unless one is passed). |
| `expanded`, `setExpanded(Set)`, `isExpanded(v)`, `expand(v)`, `collapse(v)`, `toggle(v)`, `expandAll()`, `collapseAll()` | Open spans; `setExpanded`, `expand` and `collapse` take an optional reason. |
| `reveal(value)`, `focus(value = null)` | Expand ancestors and focus the row; focus a row or the tab stop. |
| `WaterfallItem(value, label, start, duration, children = null)` | A span in ms. |
| `WaterfallRange(start, end)` | Window; `length`. |
| `visibleWaterfallRows(items, expanded)`, `waterfallExtent(items)`, `waterfallBar(item, range)`, `waterfallTicks(range, maxTicks, format)`, `waterfallPosition(time, range)`, `defaultWaterfallFormat(ms)`, `defaultWaterfallBarLabel(item, format)`, `waterfallKey(...)` | Pure helpers behind the component. |
| `WaterfallValueReason` | `ItemPress`, `Imperative` |
| `WaterfallExpandedReason` | `TriggerPress`, `ListNavigation`, `Imperative` |

## Accessibility

### Keyboard

| Key | Effect |
|---|---|
| `Tab` | One tab stop on the first row. |
| `ArrowDown` / `ArrowUp` | Next / previous row, keeping the cell. |
| `ArrowRight` | Expand a collapsed span; on an open span or a leaf move into the cells. Swapped in RTL. |
| `ArrowLeft` | Move back through the cells; on the row collapse an open span, otherwise go to the parent. Swapped in RTL. |
| `Home` / `End` | First / last row (first / last cell when inside a row). |
| `Ctrl`/`Cmd`+`Home` / `End` | First / last row, keeping the cell. |
| `PageDown` / `PageUp` | Ten rows. |
| `Enter` / `Space` | Select the row. |
| Characters | Focus the next row whose label starts with the text. |

Semantics: a row is `selected`, carries collection item info (visible index, level) and expand/collapse actions with the state description `expanded`/`collapsed` (none on Android, where TalkBack says the state from the actions); a bar is described by `barLabel`; the axis is hidden from accessibility. `aria-rowcount`/`rowindex` for virtualized traces are left to the caller.

## Differences from ui-sdk React

- `format` is a `(Double) -> String` lambda, not `Intl` unit options with a `locale`.
- `range` is a `WaterfallRange`, not a `[start, end]` pair; `getBarLabel` takes `(item, start, duration)`.
- Bars are placed with `Modifier.waterfallSpan` from `WaterfallRowState.bar` instead of the `--waterfall-start`/`--waterfall-size` CSS variables.
- `onHighlight` takes `(value, index)`; it reports keyboard moves only.

ui-sdk React reference: https://ui-sdk.dev/docs/react/components/waterfall
