---
title: Combobox
description: An input with a popup list whose value is a chosen option; single or multiple with chips, custom values and async options.
section: components
group: Selection
order: 20
react: https://ui-sdk.dev/docs/react/components/combobox
---

A combobox is a text input with a popup list. The value is a chosen **option** (a key of your data); the typed text is only a query that filters the list. Focus stays in the input and the highlight is virtual (`PickerSemantics.ActiveDescendant` on the input names the highlighted option). With `MultiCombobox` the selection shows as chips. If the value is the *text itself*, use [Autocomplete](/components/autocomplete); for a button-triggered list use [Select](/components/select).

## Installation

```kotlin
commonMain.dependencies {
    implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1") // brings ui-sdk-compose and ui-sdk-core
}
```

The library is on no remote Maven repository: use `includeBuild` or publish it to `mavenLocal()` ([Installation](/start/installation)).

```kotlin
import com.mikepenz.uisdk.components.combobox.Combobox
import com.mikepenz.uisdk.components.combobox.ComboboxReason
import com.mikepenz.uisdk.components.listpopup.AutoHighlight
import com.mikepenz.uisdk.core.list.ListOption
```

**Compose it below `UiSdkRoot`** (or a `PopupHost` of your own). `ComboboxContent` is rendered by the nearest `PopupHost` (shared layer stack, outside presses, placement). Without a host it falls back to Compose's `Popup` with no shared layer stack or window-blur dismissal.

## Composition

```text
Combobox<K>(items)
├─ ComboboxLabel                  combobox-label
├─ ComboboxChips                  combobox-chips      (MultiCombobox)
│  ├─ ComboboxChip(value)         combobox-chip
│  │  └─ ComboboxChipRemove       combobox-chip-remove
│  └─ ComboboxInput               combobox-input
├─ ComboboxValue                  combobox-value      (the selected labels as text)
├─ ComboboxTrigger                combobox-trigger    (toggles the list without taking focus)
├─ ComboboxClear                  combobox-clear
└─ ComboboxContent                combobox-content    (popup, rendered by the host)
   ├─ ComboboxSelectAll           combobox-select-all
   ├─ ComboboxList                combobox-list (+ combobox-group, combobox-group-label, combobox-separator)
   │  └─ ComboboxItem             combobox-item
   │     ├─ ComboboxItemIcon      combobox-item-icon
   │     ├─ ComboboxItemText      combobox-item-text
   │     └─ ComboboxItemIndicator combobox-item-indicator
   ├─ ComboboxEmpty               combobox-empty
   └─ ComboboxStatus              combobox-status
```

`ComboboxContent` stacks several parts in a `Column`; with `render` you lay them out. `ComboboxScope<K>` is the first level, `ComboboxContentScope<K>` the parts inside the content.

## Usage

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#combobox-basic"
```

- Typing filters the list (`filter`, default `containsFilter()`: label and `keywords`, case and accent insensitive) and opens it; ArrowDown / ArrowUp open and move the highlight; Enter chooses the highlight and puts its label into the input; Escape closes and puts the selected label back; a press outside closes and discards typed text.
- In single mode deleting all text clears the value (reason `InputChange`); Escape right after restores it. Choosing, closing and Escape put the selection's label back into the input.
- The list filters by the text typed *since it opened*; the input holds the selected label and typing edits it in place (as in ui-sdk), so appending to `Italy` filters on `Italyxyz`. Select all of the text or delete it first.
- With `ComboboxInput` inside `ComboboxContent`, `ComboboxTrigger` is the control: it is in the tab order, Enter, Space and the arrow keys open the list, focus goes to the input and returns to the trigger when the list closes.
- `ComboboxTrigger` toggles the list without taking focus from the input; `ComboboxClear` empties value and input (`ClearPress`) and keeps focus in the input.
- `onValueChange(key, details)` reports a `K?` (`MultiCombobox`: a `Set<K>`) with a `ComboboxReason`; `onQueryChange(text, details)` the input text; `onOpenChange` a `PopupReason`. Callback first; `details.cancel()` refuses uncontrolled changes; a controlled `value` / `query` follows its owner.

### Multiple values and chips

`MultiCombobox` toggles options, keeps the list open and empties the input after each choice (`keepQuery = true` keeps the text). `maxSelected` disables the unselected options once reached. Render the selection with `ComboboxChips` / `ComboboxChip` / `ComboboxChipRemove` (or `ComboboxValue` for text). Backspace in an empty input removes the last chip (`RemovePress`); ArrowLeft at the start of the input moves focus to the last chip, ArrowLeft / ArrowRight move between chips and Backspace / Delete remove the focused one. `ComboboxSelectAll` toggles every matching enabled option (unless that would exceed `maxSelected`).

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#combobox-multiple"
```

### Custom values

`allowCustomValue = { text -> key }` turns text that matches no option into the value (`Combobox` only) on Enter with nothing highlighted, or when the list closes; the reason is `InputChange`. Text that equals an option's label (case-insensitive) selects that option instead.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#combobox-custom"
```

### Async options and server-side filtering

For options from a server, pass `rememberAsyncOptions(loader = ...)` as the first argument of `Combobox` or `MultiCombobox`: it searches what is typed while the list is open (debounced, stale requests cancelled), pages when the highlight reaches the last option, reports loading and errors through `status` and keeps the labels of the selection. For a source of your own, switch the built-in filtering off with `filter = noFilter()`, feed `items`, drive it with `onQueryChange`, and report `status` and `onLoadMore`.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#combobox-async"
```

`rememberAsyncOptions` is ui-sdk's `useAsyncOptions`: it debounces the typed text, cancels the loader of a replaced search, pages with `loadMore` and keeps the previous results while loading or after an error (`options.error`, `options.reload()`). `minLength` loads nothing for shorter text and `immediate = true` loads the starting query. It works with any list component. Give `itemToLabel` when a selected key may leave `items`.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsP1Test.kt#p1-combobox-async"
```

`autoHighlight` picks what highlights automatically: `AutoHighlight.Off` (default), `Typing` (the first match while typing, so Enter chooses it), `Always` (typing, plus on open the selected option or else the first) or `Selected` (on open, only the selected option).

### Creating options and overflowing chips

`ComboboxCreate(value, onCreate)` adds a row for typed text no option is named after (`minLength` characters or more). `value` is a key no option uses. `onCreate` suspends: add the option and select it there; the row is pending meanwhile and keeps the `error` of a failure. `ComboboxChipsOverflow` shows the chips that fit on one line and counts the rest; `ComboboxValueIcon` shows the selected option's icon beside the input (single mode).

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsP1Test.kt#p1-combobox-create"
```

### Presentation and modality

`presentation = Presentation.Sheet` (or `Auto`: a sheet for touch on a small window) shows the list as a bottom sheet that is swiped down to close (reason `Swipe`, refused by `dismissible = false`). `ListPopupState.sheet` says which one you are drawing; a scrim goes into `ComboboxContent(backdrop = ...)`. The `ComboboxInput` moves into the sheet's header by itself, above your content, with the same modifier, text style and decoration (slot `combobox-sheet-input`); there is still one query, and the one left in the page is hidden from assistive technology meanwhile. A mouse or keyboard opening keeps focus in the input as it moves; a touch opening leaves the keyboard closed until the header input is tapped. The page is never made inert: `modal = true` (and a sheet, unless `modal = false`) keeps outside presses from reaching what is behind.

`emptyItems` replace the options while the search is empty. `ComboboxList` (a `LazyColumn`), `filteredItems`, `highlighted` and `ComboboxArrow` work as on [Select](/components/select).

## Own elements

Every part that has an element takes `render`, which draws that element with your own composable: put the given `modifier` on exactly one element and call `content` inside it (`PartRender<S>`, where `S` is the state the part's `content` gets). That element is then this part of this instance: slot, role, state, keys, press and focus come with the `modifier`, so give it no click or focus of its own. The part's `modifier` parameter, and marks in it such as `agentSecret()`, stay on a node around your element. `ComboboxInput` takes a `TextPartRender`, which gets the `modifier` for the text field and a `UiTextBinding` with everything else it needs. `Combobox` itself has no element, so it has none. `ComboboxList` is a lazy list and has none. A part of your own is a composable on the part's scope, which has the controller API as `api`. See [Build your own component](/guides/build-your-own-component).

## Styling

`Combobox` itself is no element: it adds no layout node and has no slot, so your layout holds only the trigger and the other parts you place (the content is rendered by the `PopupHost`).

| Slot | Part | What to read in `content` |
|---|---|---|
| `combobox-label` | `ComboboxLabel` | none; pressing it focuses the input |
| `combobox-input` | `ComboboxInput` | `PickerInputState` via `decorationBox`: `open`, `disabled`, `readOnly`, `required`, `filled`, `interaction` |
| `combobox-trigger`, `combobox-clear` | `ComboboxTrigger`, `ComboboxClear` | `ComboboxTriggerState`: `open`, `disabled`, `readOnly`, `required`, `interaction` |
| `combobox-chips`, `combobox-chip`, `combobox-chip-remove` | chips | `ComboboxChipState<K>`: `value`, `label`, `disabled` |
| `combobox-value` | `ComboboxValue` | optional `ComboboxValueState<K>`: `value`, `labels`, `label` |
| `combobox-content` | `ComboboxContent` | `ListPopupState`: `open`, `side`, `align`, `anchorWidth`, `anchorHeight`, `availableWidth`, `availableHeight`, `startingStyle`, `endingStyle` |
| `combobox-select-all` | `ComboboxSelectAll` | `ComboboxSelectAllState`: `checked`, `indeterminate`, `disabled`, `highlighted` |
| `combobox-item` | `ComboboxItem` | `OptionState`: `selected`, `highlighted`, `disabled` |
| `combobox-item-text` | `ComboboxItemText` | `ItemTextState`: `text`, `segments`, `matched` |
| `combobox-empty`, `combobox-status` | parts | `EmptyState(loading, empty, query)`, `StatusState(status, loading, count)` |
| `combobox-list`, `combobox-group`, `combobox-group-label`, `combobox-separator`, `combobox-item-icon`, `combobox-item-indicator` | structure | indicator renders while selected (or `keepMounted`) |

Further slots: `combobox-sheet-input`, `combobox-value-icon`, `combobox-arrow` (`OverlayArrowState`), `combobox-create` (`ComboboxCreateState`: `query`, `highlighted`, `pending`, `error`), `combobox-chips-overflow` (`ComboboxOverflowState`: `count`, `labels`).

## API Reference

### Combobox

| Parameter | Type | Default | Description |
|---|---|---|---|
| `items` | `List<ListEntry<K>>` | required | Options, groups, separators. |
| `value` / `defaultValue` | `Controlled<K?>?` / `K?` | `null` / `null` | Selection; `Controlled(null)` chooses nothing. `MultiCombobox`: `Set<K>?` / `Set<K>`. |
| `onValueChange` | `((K?, ChangeDetails<ComboboxReason>) -> Unit)?` | `null` | Selection changes. |
| `query` / `defaultQuery` | `String?` / `String?` | `null` / `null` (the selected label) | Input text. |
| `onQueryChange` | `((String, ChangeDetails<ComboboxReason>) -> Unit)?` | `null` | Text changes. |
| `open` / `defaultOpen` | `Boolean?` / `Boolean` | `null` / `false` | Controlled / initial open state. |
| `onOpenChange` | `((Boolean, ChangeDetails<PopupReason>) -> Unit)?` | `null` | Open changes. |
| `onOpenChangeComplete` | `((Boolean) -> Unit)?` | `null` | After the change finished. |
| `filter` | `ListFilter<K>` | `containsFilter()` | Matching and ranking. |
| `autoHighlight` | `AutoHighlight` | `Off` | `Off`, `Typing`, `Always`, `Selected`. |
| `allowCustomValue` | `((String) -> K)?` | `null` | `Combobox` only: makes unmatched text a value. |
| `maxSelected` | `Int?` | `null` | `MultiCombobox` only: limit. |
| `keepQuery` | `Boolean` | `false` | `MultiCombobox` only: keep the text after choosing. |
| `loop` | `Boolean` | `true` | Arrows wrap. |
| `status` / `onLoadMore` | `OptionsStatus` / `(() -> Unit)?` | `Idle` / `null` | Async state and paging. |
| `itemToLabel` | `(K) -> String` | `{ it.toString() }` | Label of keys missing from `items`. |
| `disabled` / `readOnly` / `required` | `Boolean` | `false` | Flags; `disabled` follows an enclosing `Field`. |
| `invalid` | `Boolean` | `false` | Shows the control as invalid; a surrounding `Field(invalid = true)` does too. In the state. |
| `dismissible` / `onDismissAttempt` | `Boolean` / `((ChangeDetails<PopupReason>) -> Unit)?` | `true` / `null` | Guard Escape, outside presses, focus loss. |
| `onHighlight` | `((K?, ListHighlightDetails) -> Unit)?` | `null` | Highlight moved. |
| `name` | `String?` | `null` | Name the value is submitted under in a [Form](/guides/forms) (else the `Field`'s name). |
| `controller` | `Controller<ComboboxApi<K>>?` | `null` | See below. |
| `emptyItems` | `List<ListEntry<K>>?` | `null` | Shown while the search is empty. |
| `presentation` | `Presentation` | `Popover` | `Popover`, `Sheet`, `Auto`. |
| `modal` | `OverlayModal?` | `null` | `True`: outside presses only close. |
| `consumeOutsidePress` | `Boolean` | `modal == OverlayModal.True` | An outside press only closes and does not reach what is behind. |
| `announcement` | `((ListAnnouncement) -> String?)?` | `null` (`defaultListAnnouncement`) | Match counts without a status part, once typing pauses (500 ms), and removed chips at once; `null` says nothing. |
| `pendingAnnouncement` | `String?` | `null` (`ScreenReaderStrings.loading`) | A creation pending for a second (`""`: silent). |
| `content` | `@Composable ComboboxScope<K>.() -> Unit` | required | The parts. |

### Parts

| Part | Parameters |
|---|---|
| `ComboboxLabel` | `modifier`, `content: () -> Unit` |
| `ComboboxInput` | `modifier`, `textStyle = TextStyle.Default`, `cursorBrush`, `decorationBox: (inner, PickerInputState) -> Unit` |
| `ComboboxTrigger` | `modifier`, `content: (ComboboxTriggerState) -> Unit` |
| `ComboboxClear` | `modifier`, `keepMounted = false`, `content: (ComboboxTriggerState) -> Unit` |
| `ComboboxChips` | `modifier`, `content: () -> Unit` |
| `ComboboxChip` | `value: K`, `modifier`, `content: (ComboboxChipState<K>) -> Unit` |
| `ComboboxChipRemove` | `value: K`, `modifier`, `content: (ComboboxChipState<K>) -> Unit` |
| `ComboboxValue` | `modifier`, `maxLabels: Int? = null`, `getMoreLabel: (Int) -> String = { "and $it more" }`, `content: ((ComboboxValueState<K>) -> Unit)? = null` |
| `ComboboxContent` | `modifier`, `side`, `align`, `sideOffset = 4.dp`, `alignOffset = 0.dp`, `collisionPadding = 8.dp`, `anchor: PopupAnchor = Element`, `arrowSize`, `arrowPadding = 6.dp`, `keepMounted = false`, `backdrop`, `content: ComboboxContentScope<K>.(ListPopupState) -> Unit` (never takes focus) |
| `ComboboxList` | `modifier`, `state`, `cacheWindow`, `groupLabel`, `separator`, `item` |
| `ComboboxItem` | `value: K`, `modifier`, `content: (OptionState) -> Unit` |
| `ComboboxItemText` | `modifier`, `content: (ItemTextState) -> Unit` |
| `ComboboxItemIndicator` | `modifier`, `keepMounted = false`, `content: () -> Unit` |
| `ComboboxItemIcon`, `ComboboxGroupLabel` | `modifier`, `content: () -> Unit` |
| `ComboboxSeparator` | `modifier` |
| `ComboboxCreate` | `value: K`, `onCreate: suspend (String) -> Unit`, `modifier`, `minLength = 1`, `content: (ComboboxCreateState) -> Unit` |
| `ComboboxChipsOverflow` | `chip: (K) -> Unit`, `modifier`, `content: (ComboboxOverflowState) -> Unit` |
| `ComboboxValueIcon` / `ComboboxArrow` | `modifier`, `content` |
| `ComboboxEmpty` / `ComboboxStatus` / `ComboboxSelectAll` | `modifier`, `content: (EmptyState / StatusState / ComboboxSelectAllState) -> Unit` |

### ComboboxReason

| Entry | Meaning |
|---|---|
| `ItemPress` | An option was chosen by press or Enter. |
| `InputChange` | Typing, pasting or deleting; also leaving the input with text that was committed (custom value) or discarded. |
| `ClearPress` | `ComboboxClear` was pressed. |
| `RemovePress` | A chip's remove part, or Backspace / Delete on a chip or an empty input, removed a value. |
| `EscapeKey` | Escape closed the list and restored the selection (or its label). |
| `SelectAll` | `ComboboxSelectAll` toggled the options. |
| `Reset` | A form reset (reported when the text entry is reset). |
| `Restore` | A form restore wrote a saved selection back (value changes; the input text that follows is `Imperative`). |
| `Imperative` | The controller changed it. |

### Controller: `ComboboxApi<K>` (`rememberComboboxController<K>()`)

`isOpen`, `setOpen(open)`, `open(): Deferred<PopupResult>`, `close()`, `toggle()`, `value`, `setValue(value)`, `clear()` (value and input), `query`, `setQuery(query)`, `highlighted: K?`, `highlight(value): Boolean` (only while open and enabled), `focus()` (the input).

## Accessibility

The input has `UiRole.Combobox` (it stays a text field), `PopupSemantics.HasPopup = "listbox"` and, while open with a highlight, `PickerSemantics.ActiveDescendant` = the highlighted label, which is also announced through a polite live region. The popup has listbox structure; options have the option role with `selected` and `disabled`, the highlighted one marked `OptionListSemantics.Highlighted`. Chips are focusable. See `docs/GAPS.md` for the ARIA approximation.

### Keyboard

| Key | Effect |
|---|---|
| Typing | Filters and opens the list. |
| ArrowDown / ArrowUp (closed) | Open; ArrowDown highlights the selected or first option, ArrowUp the last. |
| ArrowDown / ArrowUp (open) | Move the highlight. |
| Enter | Chooses the highlight; with nothing highlighted and `allowCustomValue`, commits the text. |
| Escape | Closes; restores the selection (or its label). |
| Backspace (multiple, empty input) | Removes the last chip. |
| ArrowLeft / ArrowRight (multiple) | Move between the input and the chips (mirrored in right-to-left). |

## Differences from ui-sdk React

- `ComboboxGroup` is not a part (groups are data).
- Not ported: `itemToValue`, `isItemEqualToValue` (keys are the values, equality is `==`), the `form` attribute. A [Form](/guides/forms) receives the selected keys, not the input's text.
- `ComboboxCreate` needs a `value` key of its own and `onCreate` is `suspend`.
- `presentation` defaults to `Popover`.
- In a sheet the header input is a second field on the same query, not the page's element moved.
- `multiple` is a second function, `MultiCombobox`.
- Single-value behavior is deliberately the same as ui-sdk's tested behavior: the input holds the selected label and typing edits it in place.

ui-sdk React reference: https://ui-sdk.dev/docs/react/components/combobox
