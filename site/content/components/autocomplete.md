---
title: Autocomplete
description: A text input that suggests values while typing without restricting what can be typed; inline completion and recent items.
section: components
group: Selection
order: 30
react: https://ui-sdk.dev/docs/react/components/autocomplete
---

Autocomplete is a text input with a popup of suggestions. Its value is the **text** (a `String`), not an option: the user can submit anything, suggestions only help. Focus stays in the input, the highlight is virtual. Use [Combobox](/components/combobox) when the value must be one of the options.

## Installation

```kotlin
commonMain.dependencies {
    implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1") // brings ui-sdk-compose and ui-sdk-core
}
```

The library is on no remote Maven repository: use `includeBuild` or publish it to `mavenLocal()` ([Installation](/start/installation)).

```kotlin
import com.mikepenz.uisdk.components.autocomplete.Autocomplete
import com.mikepenz.uisdk.components.autocomplete.AutocompleteReason
import com.mikepenz.uisdk.core.list.listOptionsOf
```

**Compose it below `UiSdkRoot`** (or a `PopupHost` of your own). `AutocompleteContent` is rendered by the nearest `PopupHost` (shared layer stack, outside presses, placement). Without a host it falls back to Compose's `Popup` with no shared layer stack or window-blur dismissal.

## Composition

```text
Autocomplete(items)
├─ AutocompleteLabel                autocomplete-label
├─ AutocompleteInput                autocomplete-input
├─ AutocompleteTrigger              autocomplete-trigger   (toggles the list, never takes focus)
├─ AutocompleteClear                autocomplete-clear
└─ AutocompleteContent              autocomplete-content   (popup, rendered by the host)
   ├─ AutocompleteList              autocomplete-list (+ autocomplete-group, autocomplete-group-label, autocomplete-separator)
   │  └─ AutocompleteItem           autocomplete-item
   │     ├─ AutocompleteItemIcon    autocomplete-item-icon
   │     └─ AutocompleteItemText    autocomplete-item-text
   ├─ AutocompleteEmpty             autocomplete-empty
   └─ AutocompleteStatus            autocomplete-status
```

Items are `ListEntry<String>` (use `listOptionsOf("a", "b")` for plain strings, or `ListOption(value, label, keywords, disabled)`, `ListGroup`, `ListSeparator`).

## Usage

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#autocomplete-basic"
```

- Typing filters the suggestions (`filter`, default `containsFilter()`) and opens the list; the text stays exactly as typed.
- ArrowDown / ArrowUp move the highlight (opening a closed list) without changing the text. Enter **with** a highlight fills the label and closes (`ItemPress`, and `onSubmit` only with `submitOnSelect`); Enter **without** one runs `onSubmit` with the typed text; Escape closes and keeps the text. In a [Form](/guides/forms) the form submits after `onSubmit`, unless it calls `event.preventDefault()`. Keys pressed while an input method composes are left to it.
- `onValueChange(text, details)` reports a `String` with an `AutocompleteReason`; `details.cancel()` refuses an uncontrolled change; a controlled `value` follows its owner.

### Inline completion

`inlineComplete = true` appends the rest of the first matching suggestion as **selected** text after what was typed. End or ArrowRight accepts it (reason `ListNavigation`); Backspace removes it without re-completing; Escape removes it and closes (`EscapeKey`).

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#autocomplete-inline"
```

### Recent items and opening on focus

`emptyItems` replace `items` while the field is empty (recent searches, popular choices); `openOnFocus` opens the list when the input receives keyboard focus. `autoHighlight = AutoHighlight.Typing` highlights the first match while typing so Enter chooses it; `submitOnSelect` also runs `onSubmit` when a suggestion is chosen.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#autocomplete-recent"
```

`status` / `AutocompleteStatus` / `onLoadMore` behave as on [Select](/components/select) for async suggestions (`filter = noFilter()` when your source already filtered).

### Presentation and modality

`presentation = Presentation.Sheet` (or `Auto`: a sheet for touch on a small window) shows the list as a bottom sheet that is swiped down to close (reason `Swipe`, refused by `dismissible = false`). `ListPopupState.sheet` says which one you are drawing; a scrim goes into `AutocompleteContent(backdrop = ...)`. In a sheet the `AutocompleteInput` moves into the sheet's header by itself, above your content, with its modifier, text style and decoration (slot `autocomplete-sheet-input`, still one text); the one in the page stays in place, hidden from assistive technology. A mouse or keyboard opening keeps focus in the input, a touch opening leaves the on-screen keyboard closed until the header input is tapped. `modal` works as on [Combobox](/components/combobox).

`AutocompleteList` (a `LazyColumn`), `filteredItems`, `highlighted`, `AutocompleteArrow`, the content's `anchor` / `arrowSize` / `arrowPadding` / `keepMounted` / `backdrop`, `announcement` and [`rememberAsyncOptions`](/components/combobox) work as on Select and Combobox.

## Own elements

Every part that has an element takes `render`, which draws that element with your own composable: put the given `modifier` on exactly one element and call `content` inside it (`PartRender<S>`, where `S` is the state the part's `content` gets). That element is then this part of this instance: slot, role, state, keys, press and focus come with the `modifier`, so give it no click or focus of its own. The part's `modifier` parameter, and marks in it such as `agentSecret()`, stay on a node around your element. `AutocompleteInput` takes a `TextPartRender`, which gets the `modifier` for the text field and a `UiTextBinding` with everything else it needs. `Autocomplete` itself has no element, so it has none. `AutocompleteList` is a lazy list and has none. A part of your own is a composable on the part's scope, which has the controller API as `api`. See [Build your own component](/guides/build-your-own-component).

## Styling

`Autocomplete` itself is no element: it adds no layout node and has no slot, so your layout holds only the trigger and the other parts you place (the content is rendered by the `PopupHost`).

| Slot | Part | What to read in `content` |
|---|---|---|
| `autocomplete-label` | `AutocompleteLabel` | none; pressing it focuses the input |
| `autocomplete-input` (`autocomplete-sheet-input` in a sheet's header) | `AutocompleteInput` | `PickerInputState` via `decorationBox`: `open`, `disabled`, `readOnly`, `required`, `filled`, `interaction` |
| `autocomplete-trigger`, `autocomplete-clear` | parts | `AutocompleteTriggerState`: `open`, `disabled`, `readOnly`, `required`, `interaction` |
| `autocomplete-content` | `AutocompleteContent` | `ListPopupState` (`open`, `side`, `align`, `anchorWidth`, `anchorHeight`, `availableWidth`, `availableHeight`, `startingStyle`, `endingStyle`) |
| `autocomplete-item` | `AutocompleteItem` | `OptionState`: `highlighted`, `disabled` (`selected` is always false) |
| `autocomplete-item-text` | `AutocompleteItemText` | `ItemTextState`: `text`, `segments`, `matched` |
| `autocomplete-empty`, `autocomplete-status` | parts | `EmptyState`, `StatusState` |
| `autocomplete-list`, `-group`, `-group-label`, `-separator`, `-item-icon` | structure | none |

## API Reference

### Autocomplete

| Parameter | Type | Default | Description |
|---|---|---|---|
| `items` | `List<ListEntry<String>>` | `emptyList()` | Suggestions. |
| `emptyItems` | `List<ListEntry<String>>?` | `null` | Shown while the text is empty. |
| `value` / `defaultValue` | `String?` / `String` | `null` / `""` | The text. |
| `onValueChange` | `((String, ChangeDetails<AutocompleteReason>) -> Unit)?` | `null` | Text changes. |
| `open` / `defaultOpen` | `Boolean?` / `Boolean` | `null` / `false` | Controlled / initial open state. |
| `onOpenChange` | `((Boolean, ChangeDetails<PopupReason>) -> Unit)?` | `null` | Open changes. |
| `onOpenChangeComplete` | `((Boolean) -> Unit)?` | `null` | After the change finished. |
| `onSubmit` | `((String, SelectEvent) -> Unit)?` | `null` | Enter with nothing highlighted (or a chosen suggestion with `submitOnSelect`); the form submits next unless `preventDefault()` is called. |
| `filter` | `ListFilter<String>` | `containsFilter()` | Matching and ranking. |
| `inlineComplete` | `Boolean` | `false` | Append the first match as selected text. |
| `autoHighlight` | `AutoHighlight` | `AutoHighlight.Off` | Highlight the first match while typing. |
| `openOnFocus` | `Boolean` | `false` | Open when the input gets focus. |
| `submitOnSelect` | `Boolean` | `false` | Choosing a suggestion also submits. |
| `loop` | `Boolean` | `true` | Arrows wrap. |
| `status` / `onLoadMore` | `OptionsStatus` / `(() -> Unit)?` | `Idle` / `null` | Async state and paging. |
| `presentation` / `modal` | `Presentation` / `OverlayModal?` | `Popover` / `null` | Sheet, and outside presses that only close. |
| `consumeOutsidePress` | `Boolean` | `modal == OverlayModal.True` | An outside press only closes and does not reach what is behind. |
| `announcement` | `((ListAnnouncement) -> String?)?` | `null` (`defaultListAnnouncement`) | Match counts without a status part, once typing pauses (500 ms); `null` says nothing. |
| `disabled` / `readOnly` / `required` | `Boolean` | `false` | Flags; `disabled` follows an enclosing `Field`. |
| `invalid` | `Boolean` | `false` | Shows the control as invalid; a surrounding `Field(invalid = true)` does too. In the state. |
| `dismissible` / `onDismissAttempt` | `Boolean` / `((ChangeDetails<PopupReason>) -> Unit)?` | `true` / `null` | Guard dismissal. |
| `onHighlight` | `((String?, ListHighlightDetails) -> Unit)?` | `null` | Highlight moved. |
| `name` | `String?` | `null` | Name the value is submitted under in a [Form](/guides/forms) (else the `Field`'s name). |
| `controller` | `Controller<AutocompleteApi>?` | `null` | See below. |
| `content` | `@Composable AutocompleteScope.() -> Unit` | required | The parts. |

### Parts

| Part | Parameters |
|---|---|
| `AutocompleteLabel` | `modifier`, `content: () -> Unit` |
| `AutocompleteInput` | `modifier`, `textStyle`, `cursorBrush`, `decorationBox: (inner, PickerInputState) -> Unit` |
| `AutocompleteTrigger` | `modifier`, `content: (AutocompleteTriggerState) -> Unit` |
| `AutocompleteClear` | `modifier`, `keepMounted = false`, `content: (AutocompleteTriggerState) -> Unit` |
| `AutocompleteContent` | `modifier`, `side`, `align`, `sideOffset = 4.dp`, `alignOffset = 0.dp`, `collisionPadding = 8.dp`, `content: AutocompleteContentScope.(ListPopupState) -> Unit` (never takes focus) |
| `AutocompleteList` | `modifier`, `groupLabel`, `separator`, `item: (ListOption<String>) -> Unit` |
| `AutocompleteItem` | `value: String`, `modifier`, `content: (OptionState) -> Unit` |
| `AutocompleteItemText` | `modifier`, `content: (ItemTextState) -> Unit` |
| `AutocompleteItemIcon`, `AutocompleteGroupLabel` | `modifier`, `content: () -> Unit` |
| `AutocompleteSeparator` | `modifier` |
| `AutocompleteEmpty` / `AutocompleteStatus` | `modifier`, `content: (EmptyState / StatusState) -> Unit` |

### AutocompleteReason

| Entry | Meaning |
|---|---|
| `InputChange` | Typing, pasting or deleting text. |
| `ItemPress` | A suggestion was chosen (Enter or press). |
| `ListNavigation` | An arrow key filled in a suggestion (inline completion), or End / ArrowRight accepted it. |
| `EscapeKey` | Escape removed the inline completion. |
| `ClearPress` | `AutocompleteClear` was pressed. |
| `Reset` | A form reset (reported when the text entry is reset). |
| `Restore` | A form restore wrote saved text back. |
| `Imperative` | The controller changed it. |

### Controller: `AutocompleteApi` (`rememberAutocompleteController()`)

`isOpen`, `setOpen(open)`, `open(): Deferred<PopupResult>`, `close()`, `toggle()`, `value: String`, `setValue(value): Boolean`, `clear()`, `highlighted: String?`, `highlight(value): Boolean`, `focus()`.

## Accessibility

The input has `UiRole.Combobox` (it stays a text field) and exposes the active descendant (`PickerSemantics.ActiveDescendant`) while a suggestion is highlighted, which is also announced through a polite live region; the popup has listbox structure and options have the option role, the highlighted one marked `OptionListSemantics.Highlighted`. See `docs/GAPS.md` for the ARIA approximation.

### Keyboard

| Key | Effect |
|---|---|
| Typing | Filters and opens the suggestions. |
| ArrowDown / ArrowUp | Open a closed list and move the highlight; the text only changes with `inlineComplete`. |
| Enter | Fills the highlighted suggestion and closes, or submits the typed text. |
| Escape | Closes and keeps the text (removes an inline completion first). |
| End / ArrowRight | Accept an inline completion. |
| Backspace | Removes an inline completion without re-completing. |

## Differences from ui-sdk React

- `AutocompleteGroup` is not a part (groups are data rendered by `AutocompleteList`). No `form` attribute; a [Form](/guides/forms) submits, resets and restores the text, and Enter submits the form (after `onSubmit`, unless it calls `preventDefault()`).
- `presentation` defaults to `Popover`. `Restore` is an extra: ui-sdk's `Autocomplete` has no `restore` reason.
- `filter` accepts a `ListFilter` (`containsFilter()`, `startsWithFilter()`, `fuzzyFilter()`, `noFilter()` or your own) instead of the strings `"contains"`, `"startsWith"`, `"fuzzy"` and `false`.
- Items are `ListEntry<String>`; the value type is always `String`.

ui-sdk React reference: https://ui-sdk.dev/docs/react/components/autocomplete
