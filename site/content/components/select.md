---
title: Select
description: A trigger that opens a popup listbox, with typeahead, search, groups, multiple values and async options.
section: components
group: Selection
order: 10
react: https://ui-sdk.dev/docs/react/components/select
---

Select is a button that opens a popup listbox to choose one option (`MultiSelect` chooses several). The options are **data** (`items`: options, groups, separators) that drive the labels, the filtering and the keyboard; you render them in `SelectList`. Focus moves onto the popup, the highlight is virtual, and typing on the closed trigger selects the next matching option. Use [Combobox](/components/combobox) when the user should type to filter in an input, [Menu](/components/menu) for actions.

## Installation

```kotlin
commonMain.dependencies {
    implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1") // brings ui-sdk-compose and ui-sdk-core
}
```

The library is on no remote Maven repository: use `includeBuild` or publish it to `mavenLocal()` ([Installation](/start/installation)).

```kotlin
import com.mikepenz.uisdk.components.select.Select
import com.mikepenz.uisdk.components.select.SelectReason
import com.mikepenz.uisdk.components.listpopup.OptionsStatus
import com.mikepenz.uisdk.core.list.ListOption
import com.mikepenz.uisdk.core.list.ListGroup
import com.mikepenz.uisdk.core.list.ListSeparator
```

**Compose it below `UiSdkRoot`** (or a `PopupHost` of your own). `SelectContent` is rendered by the nearest `PopupHost` (shared layer stack for Escape and outside presses, placement against the window). Without a host it falls back to Compose's `Popup` with no shared layer stack or window-blur dismissal.

## Composition

```text
Select<K>(items)
├─ SelectLabel                   select-label
├─ SelectTrigger                 select-trigger
│  └─ SelectValue                select-value
├─ SelectClear                   select-clear
└─ SelectContent                 select-content   (popup, rendered by the host)
   ├─ SelectInput                select-input     (optional search field)
   ├─ SelectSelectAll            select-select-all
   ├─ SelectList                 select-list  (+ select-group, select-group-label, select-separator)
   │  └─ SelectItem              select-item
   │     ├─ SelectItemIcon       select-item-icon
   │     ├─ SelectItemText       select-item-text
   │     └─ SelectItemIndicator  select-item-indicator
   ├─ SelectEmpty                select-empty
   └─ SelectStatus               select-status
```

`SelectContent` stacks several parts in a `Column`; with `render` you lay them out. `SelectScope<K>` holds the first level, `SelectContentScope<K>` the parts inside the content.

## Usage

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#select-basic"
```

- **Opening:** press, Enter, Space or ArrowDown on the trigger. The highlight starts on the selected option, else the first; disabled options are skipped.
- **In the list:** arrows (wrapping unless `loop = false`), Page keys, Home / End move the highlight while real focus stays on the content; Enter or Space choose; Alt+ArrowUp chooses and closes; typing jumps to the next option starting with the typed text; Escape closes without choosing (focus returns to the trigger).
- **Closed trigger:** typing selects the next matching option without opening (`SelectReason.ListNavigation`).
- A press on a disabled option does nothing; a press outside closes the list (`outside-press`).
- `onValueChange(key, details)` reports a `K?` (`MultiSelect`: a `Set<K>`) with a `SelectReason`; `onOpenChange(open, details)` a `PopupReason`. Callback first; `details.cancel()` refuses an uncontrolled change.

### Multiple values and select all

`MultiSelect` toggles options and keeps the list open (typeahead on the closed trigger is off). `SelectValue(maxLabels, getMoreLabel)` collapses long selections; `SelectSelectAll` toggles every matching enabled option (reason `SelectAll`) and reports `checked` / `indeterminate`.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#select-multiple"
```

### Search and groups

A `SelectInput` inside the content filters the options by the typed query (closing empties it); focus moves to it when the list opens and arrows, Enter and Escape still drive the list. `ListGroup`s and `ListSeparator`s are data: a group with no match disappears, a separator stays only between remaining entries. `SelectEmpty` shows while nothing matches. `filter` is `containsFilter()` (case and accent insensitive, label and `keywords`) by default; `startsWithFilter()`, `noFilter()`, `fuzzyFilter()` or your own `ListFilter { option, query -> score }` replace it (`0.0` hides an option, higher scores sort first; `query` arrives already folded).

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#select-search"
```

### Controlled value

Pass `value` and store what `onValueChange` reports; not storing a change refuses it. `SelectClear` (hidden while empty unless `keepMounted`) empties the value with reason `ClearPress` and returns focus to the trigger.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#select-controlled"
```

### Async options and paging

`status` (`OptionsStatus.Idle`, `Loading`, `Error`) describes externally supplied options: the list is a polite live region while loading and `SelectStatus` reports the count. `onLoadMore` runs when the highlight reaches the last option so you can append the next page.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#select-async"
```

### Presentation and modality

`presentation = Presentation.Sheet` (or `Auto`: a sheet for touch on a small window) shows the list as a bottom sheet that is swiped down to close (reason `Swipe`, refused by `dismissible = false`). `ListPopupState.sheet` says which one you are drawing; a scrim goes into `SelectContent(backdrop = ...)`. A sheet makes the page inert unless `modal = false`. With a popover, `modal = true` makes the page inert and `consumeOutsidePress = true` (ui-sdk `modal="pointer"`) only keeps an outside press from reaching what is behind.

### Long lists

`SelectList` is a `LazyColumn`: only visible rows are composed and the list follows the highlight. Bound its height (and set a width where rows differ: it is as wide as the widest visible row); `state` is its `LazyListState` and `cacheWindow` what stays composed beyond the viewport. For your own virtualization, `SelectContentScope` exposes `filteredItems` and `highlighted`, and `OptionState.index` is the option's position among the matches.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsP1Test.kt#p1-select-sheet"
```

### Aligning the selected option, scroll arrows

`SelectContent(alignItemWithTrigger = true)` opens with the selected option over the trigger where there is room (not for touch). `SelectScrollUpArrow` / `SelectScrollDownArrow` take the `ScrollState` (or `LazyListState`) of your list, show only while there is more in that direction and scroll while hovered or pressed.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsP1Test.kt#p1-select-align"
```

`emptyItems` replace the options while the search is empty (recent choices). With a `SelectInput` and no `SelectStatus`, the match count is spoken once typing pauses (`"3 results"`, `"No results"`, `"Loading"`), never just because the list opened; `SelectEmpty` says "no match" in your words instead. Pass `announcement` to reword it, or return `null` for silence.

## Own elements

Every part that has an element takes `render`, which draws that element with your own composable: put the given `modifier` on exactly one element and call `content` inside it (`PartRender<S>`, where `S` is the state the part's `content` gets). That element is then this part of this instance: slot, role, state, keys, press and focus come with the `modifier`, so give it no click or focus of its own. The part's `modifier` parameter, and marks in it such as `agentSecret()`, stay on a node around your element. `SelectInput` takes a `TextPartRender`, which gets the `modifier` for the text field and a `UiTextBinding` with everything else it needs. `Select` itself has no element, so it has none. `SelectList` is a lazy list and has none. A part of your own is a composable on the part's scope, which has the controller API as `api`. See [Build your own component](/guides/build-your-own-component).

## Styling

`Select` itself is no element: it adds no layout node and has no slot, so your layout holds only the trigger and the other parts you place (the content is rendered by the `PopupHost`).

| Slot | Part | What to read in `content` |
|---|---|---|
| `select-label` | `SelectLabel` | none; pressing it focuses the trigger |
| `select-trigger` | `SelectTrigger` | `SelectTriggerState`: `open`, `disabled`, `readOnly`, `required`, `placeholder`, `interaction` |
| `select-value` | `SelectValue` | optional `SelectValueState<K>`: `value`, `labels`, `label`, `placeholder` |
| `select-clear` | `SelectClear` | `SelectClearState.disabled` |
| `select-content` | `SelectContent` | `ListPopupState`: `open`, `side`, `align`, `anchorWidth`, `anchorHeight`, `availableWidth`, `availableHeight`, `startingStyle`, `endingStyle` |
| `select-input` | `SelectInput` | `PickerInputState`: `open`, `disabled`, `readOnly`, `required`, `filled`, `interaction` |
| `select-select-all` | `SelectSelectAll` | `SelectSelectAllState`: `checked`, `indeterminate`, `disabled`, `highlighted` |
| `select-list`, `select-group`, `select-group-label`, `select-separator` | list structure | group label text via `groupLabel` / `SelectGroupLabel` |
| `select-item` | `SelectItem` | `OptionState`: `selected`, `highlighted`, `disabled` |
| `select-item-text` | `SelectItemText` | `ItemTextState`: `text`, `segments` (`MatchSegment(text, match)`), `matched` |
| `select-item-indicator`, `select-item-icon` | parts | the indicator renders only while selected (or with `keepMounted`) |
| `select-empty` | `SelectEmpty` | `EmptyState`: `loading`, `empty`, `query` |
| `select-status` | `SelectStatus` | `StatusState`: `status`, `loading`, `count` |
| `select-value-icon` | `SelectValueIcon` | the selected key (`Select`) |
| `select-arrow` | `SelectArrow` | `OverlayArrowState`: `side`, `align`, `offset`, `clamped` |
| `select-scroll-up-arrow`, `select-scroll-down-arrow` | scroll arrows | none |

Size the popup to the trigger with `ListPopupState.anchorWidth` and cap it with `availableHeight`. Style by `Modifier` and these states; see [Styling](/guides/styling).

## API Reference

### Select

`MultiSelect` has the same parameters with `value: Set<K>?`, `defaultValue: Set<K>` and `onValueChange: (Set<K>, details)`.

| Parameter | Type | Default | Description |
|---|---|---|---|
| `items` | `List<ListEntry<K>>` | required | Options (`ListOption(value, label, keywords, disabled)`), groups (`ListGroup(label, items)`), `ListSeparator`. |
| `value` | `Controlled<K?>?` | `null` | Controlled selection; `Controlled(null)` chooses nothing. |
| `defaultValue` | `K?` | `null` | Initial selection. |
| `onValueChange` | `((K?, ChangeDetails<SelectReason>) -> Unit)?` | `null` | Selection changes. |
| `open` / `defaultOpen` | `Boolean?` / `Boolean` | `null` / `false` | Controlled / initial open state. |
| `onOpenChange` | `((Boolean, ChangeDetails<PopupReason>) -> Unit)?` | `null` | Open changes. |
| `onOpenChangeComplete` | `((Boolean) -> Unit)?` | `null` | After the change finished. |
| `query` / `defaultQuery` | `String?` / `String` | `null` / `""` | Search text (controlled / initial). |
| `onQueryChange` | `((String, ChangeDetails<SelectReason>) -> Unit)?` | `null` | Search text changes (reason `InputChange` or `Imperative`). |
| `filter` | `ListFilter<K>` | `containsFilter()` | Matching and ranking. |
| `status` | `OptionsStatus` | `Idle` | Async state. |
| `onLoadMore` | `(() -> Unit)?` | `null` | Highlight reached the last option, or it was scrolled into view. |
| `itemToLabel` | `(K) -> String` | `{ it.toString() }` | Label of a selected key that is not in `items`. |
| `loop` | `Boolean` | `true` | Arrows wrap. |
| `disabled` / `readOnly` / `required` | `Boolean` | `false` | Flags; `disabled` also follows an enclosing `Field`. |
| `invalid` | `Boolean` | `false` | Shows the control as invalid; a surrounding `Field(invalid = true)` does too. In the state. |
| `dismissible` | `Boolean` | `true` | `false` refuses Escape, outside presses and focus loss. |
| `onDismissAttempt` | `((ChangeDetails<PopupReason>) -> Unit)?` | `null` | Hears refused dismissals. |
| `onHighlight` | `((K?, ListHighlightDetails) -> Unit)?` | `null` | Highlight moved (`index`, `source`). |
| `name` | `String?` | `null` | Name the value is submitted under in a [Form](/guides/forms) (else the `Field`'s name). |
| `controller` | `Controller<SelectApi<K>>?` | `null` | See below. |
| `emptyItems` | `List<ListEntry<K>>?` | `null` | Shown while the search is empty. |
| `presentation` | `Presentation` | `Popover` | `Popover`, `Sheet`, `Auto`. |
| `modal` | `OverlayModal?` | `null` | `True` makes the page inert; `null` only for a sheet. |
| `consumeOutsidePress` | `Boolean` | `modal == null \|\| modal == OverlayModal.True` | An outside press only closes and does not reach what is behind. |
| `announcement` | `((ListAnnouncement) -> String?)?` | `null` (`defaultListAnnouncement`) | Match count of a searched list without a status part, once typing pauses (500 ms); `null` says nothing. |
| `content` | `@Composable SelectScope<K>.() -> Unit` | required | The parts. |

### Parts

| Part | Parameters |
|---|---|
| `SelectLabel` | `modifier`, `content: () -> Unit` |
| `SelectTrigger` | `modifier`, `content: (SelectTriggerState) -> Unit` |
| `SelectValue` | `modifier`, `placeholder: String = ""`, `maxLabels: Int? = null`, `getMoreLabel: (Int) -> String = { "and $it more" }`, `content: ((SelectValueState<K>) -> Unit)? = null` (default draws text) |
| `SelectClear` | `modifier`, `keepMounted = false`, `content: (SelectClearState) -> Unit` |
| `SelectContent` | `modifier`, `side: Side? = null` (bottom), `align: Align? = null`, `sideOffset = 4.dp`, `alignOffset = 0.dp`, `collisionPadding = 8.dp`, `anchor: PopupAnchor = Trigger`, `arrowSize: DpSize? = null`, `arrowPadding = 6.dp`, `initialFocus = Content`, `finalFocus = Trigger`, `keepMounted = false`, `alignItemWithTrigger = false`, `backdrop`, `content: SelectContentScope<K>.(ListPopupState) -> Unit` |
| `SelectInput` | `modifier`, `textStyle = TextStyle.Default`, `cursorBrush`, `decorationBox: (inner, PickerInputState) -> Unit` |
| `SelectList` | `modifier`, `state = rememberLazyListState()`, `cacheWindow`, `groupLabel`, `separator`, `item` |
| `SelectItem` | `value: K`, `modifier`, `content: (OptionState) -> Unit` |
| `SelectItemText` | `modifier`, `content: (ItemTextState) -> Unit` (default text) |
| `SelectItemIndicator` | `modifier`, `keepMounted = false`, `content: () -> Unit` |
| `SelectItemIcon`, `SelectGroupLabel` | `modifier`, `content: () -> Unit` |
| `SelectSeparator` | `modifier` |
| `SelectEmpty` | `modifier`, `content: (EmptyState) -> Unit` |
| `SelectStatus` | `modifier`, `content: (StatusState) -> Unit` |
| `SelectSelectAll` | `modifier`, `content: (SelectSelectAllState) -> Unit` |
| `SelectValueIcon` | `modifier`, `content: (K) -> Unit` (in `SelectScope`, `Select` only) |
| `SelectArrow` | `modifier`, `content: (OverlayArrowState) -> Unit` (set `arrowSize` on the content) |
| `SelectScrollUpArrow` / `SelectScrollDownArrow` | `state: ScrollableState`, `modifier`, `content` |

### SelectReason

| Entry | Meaning |
|---|---|
| `ItemPress` | An option was chosen by press, Enter or Space. |
| `ListNavigation` | Typeahead on the closed trigger selected an option. |
| `ClearPress` | `SelectClear` was pressed. |
| `SelectAll` | `SelectSelectAll` toggled the matching options. |
| `InputChange` | The search text changed (query callbacks). |
| `Reset` | A form reset restored the default value. |
| `Restore` | A form restore wrote a saved value back. |
| `Imperative` | The controller changed it. |

Open changes use `PopupReason` (see the [Popover](/components/popover) page).

### Controller: `SelectApi<K>` (`rememberSelectController<K>()`)

`isOpen`, `setOpen(open)`, `open(): Deferred<PopupResult>`, `close()`, `toggle()`, `value: Set<K>`, `setValue(value): Boolean` (ignored while disabled or read-only), `clear()`, `query`, `setQuery(query)`, `focus()` (the trigger).

### Shared list-popup types

`OptionState(selected, highlighted, disabled)`; `OptionsStatus { Idle, Loading, Error }`; `ListPopupState`, `EmptyState`, `StatusState`, `ItemTextState`, `PickerInputState` as in the styling table; `PickerSemantics.ActiveDescendant`; `fuzzyFilter()`; core `ListEntry`, `ListOption`, `ListGroup`, `ListSeparator`, `ListFilter`, `containsFilter`, `startsWithFilter`, `noFilter`, `ListHighlightDetails(index, source)`.

## Accessibility

The trigger is a button with `UiRole.Combobox` (Spinner on Android, combo box on desktop; Compose has no `Role` for it), `PopupSemantics.HasPopup = "listbox"` and `Expanded`; the content has a listbox structure (`CollectionInfo` with the match count) and each item the option role with `selected`, `disabled` and `OptionListSemantics.Highlighted` for the virtual highlight (there is no focusable per-option node: focus stays on the content or the search input, and the highlighted option's label is announced through a polite live region). Compose has no listbox role, so these are the closest `Role` plus custom keys (see `docs/GAPS.md`).

### Keyboard

| Key | Effect |
|---|---|
| Enter / Space / ArrowDown on the trigger | Opens the list. |
| Letters on the closed trigger | Select the next matching option (`ListNavigation`). |
| ArrowDown / ArrowUp | Move the highlight (skips disabled options, wraps with `loop`). |
| Home / End, Page keys | First / last, paging (Home/End stay with the field while a search input is present). |
| Letters (open, no search) | Jump to the next option starting with them. |
| Enter / Space | Choose the highlight (Space is typing while a search input is present). |
| Alt+ArrowUp | Choose the highlight and close. |
| Escape | Close without choosing; focus returns to the trigger. |

## Differences from ui-sdk React

- `SelectGroup` is not a part: groups are data and render through `SelectList` with the slots `select-group` / `select-group-label`.
- Not ported: `virtualFocus` (the highlight is always virtual), `itemToValue` / `isItemEqualToValue` (keys are the values, equality is `==`), the `form` attribute.
- `modal="pointer"` is `consumeOutsidePress`, on unless `modal` is `OverlayModal.False` or `TrapFocus`. `presentation` defaults to `Popover`.
- `value` is always a `Set<K>` (empty = none); React uses `T | T[] | null`.
- The selected value's label comes from `items` (and `emptyItems`); `itemToLabel` only covers other keys.

ui-sdk React reference: https://ui-sdk.dev/docs/react/components/select
