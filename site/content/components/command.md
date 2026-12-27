---
title: Command
description: A command palette: a search input over an always-visible list of commands with groups, shortcuts, nested pages and async actions.
section: components
group: Selection
order: 40
react: https://ui-sdk.dev/docs/react/components/command
---

Command is a search field over a list of **commands** that is always visible (it is not a popup): fuzzy filtering, ranking, groups, per-command shortcuts that run even while the command is filtered out, nested pages (a command that opens a sub-list) and suspending actions with pending / failed states. Place it on a page, or inside a [Dialog](/components/dialog) or [Popover](/components/popover) to build a palette. Focus stays in the input; the highlight is virtual.

## Installation

```kotlin
commonMain.dependencies {
    implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1") // brings ui-sdk-compose and ui-sdk-core
}
```

The library is on no remote Maven repository: use `includeBuild` or publish it to `mavenLocal()` ([Installation](/start/installation)).

```kotlin
import com.mikepenz.uisdk.components.command.Command
import com.mikepenz.uisdk.components.command.CommandAction
import com.mikepenz.uisdk.components.command.CommandGroup
import com.mikepenz.uisdk.components.command.CommandSeparator
import com.mikepenz.uisdk.components.command.CommandEntry
```

**PopupHost.** Command itself is inline and uses no popup, so it works without a host. The usual way to show it is in an overlay (see the palette example), and that overlay must be composed below `UiSdkRoot` (or a `PopupHost` of your own). `mod+k` resolves to Ctrl or Cmd through the `ProvideIsApple` inside `UiSdkRoot`.

## Composition

```text
Command(items)               slot command
├─ CommandInput              command-input
├─ CommandList               command-list (+ command-group, command-group-label, command-separator)
│  └─ CommandItem            command-item
│     ├─ CommandItemIcon     command-item-icon
│     ├─ CommandItemText     command-item-text
│     └─ CommandShortcut     command-shortcut
├─ CommandEmpty              command-empty
└─ CommandStatus             command-status
```

Items are data: `CommandAction(value, label = value, keywords, disabled, shortcut, items, onSelect)`, `CommandGroup(label, actions)` and the `CommandSeparator` object. (Inside the content lambda, `CommandSeparator()` is the *part*; the data object is used in the list you build outside.) Pages are a state of `Command`, not a part.

## Usage

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#command-basic"
```

- **Filtering:** the default `filter` is `fuzzyFilter()`: letters in order match and the best match ranks first, so `nf` finds "New file" and "Find in files"; labels and `keywords` are matched. The best match is highlighted while typing (`autoHighlight`, default `true`), and `CommandEmpty` shows when nothing matches (groups without matches and orphan separators disappear).
- **Keys:** arrows move (wrapping unless `loop = false`, skipping disabled commands), Enter runs the highlighted command, a press runs the pressed one; Escape clears the search, then goes back a page; Backspace in an empty search goes back a page.
- **Running:** `onAction(value, details)` receives the command's `value`, with `details.reason` (`ItemPress` for Enter and presses, `Shortcut`) and `details.source`. A command's `onSelect(event)` runs first and `event.preventDefault()` skips the action and the page change.
- **Shortcuts:** `shortcut = "mod+n"` runs the command while focus is inside the `Command`, **even when the command is hidden by the filter**; `CommandShortcut` renders the platform text (`Ctrl+N`, `⌘N`; wrapped in direction marks) and `mod` follows `ProvideIsApple`.
- **Pages:** a command with `items` opens a page of sub-commands on Enter or press (reason `ItemPress`); the search starts empty on the page, and going back restores the search typed before. `CommandState.page` is the value of the command that opened the current page (`null` on the first).

### Async actions

`onAction` and a command's `onSelect` are suspending functions; the action does not wait for `onSelect`, so call `preventDefault()` before suspending. While either runs the command is `pending` (it cannot be run again), and an exception is kept in `error` until the next run; the item content reads both from `CommandItemState`.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#command-async"
```

### A command palette in a dialog

`Command` composes with `Dialog`: open it with an app-wide `mod+k` shortcut, let the dialog move focus to the search input and close the dialog when a command ran.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#command-palette"
```

`value` / `defaultValue` control the highlighted command, `query` / `defaultQuery` the search text and `pages` / `defaultPages` the page stack; each reports through its callback with a `CommandReason` and `details.cancel()` refuses. `emptyItems` replace the commands while the first page's search is empty (recent commands). `status` / `onLoadMore` mark and page async commands, as on [Select](/components/select).

### Long command lists and announcements

`CommandList` is a `LazyColumn` (bound its height; `state`, `cacheWindow`); `filteredItems` and `highlighted` serve your own virtualization. Without a `CommandStatus` the match count is spoken once typing pauses (`announcement` rewords it; return `null` for silence), and `pendingAnnouncement` (default `"Loading"`, `""` for silent) is spoken once a command has been pending for a second.

## Own elements

Every part that has an element takes `render`, which draws that element with your own composable: put the given `modifier` on exactly one element and call `content` inside it (`PartRender<S>`, where `S` is the state the part's `content` gets). That element is then this part of this instance: slot, role, state, keys, press and focus come with the `modifier`, so give it no click or focus of its own. The part's `modifier` parameter, and marks in it such as `agentSecret()`, stay on a node around your element. `CommandInput` takes a `TextPartRender`, which gets the `modifier` for the text field and a `UiTextBinding` with everything else it needs. `CommandList` is a lazy list and has none. A part of your own is a composable on the part's scope, which has the controller API as `api`. See [Build your own component](/guides/build-your-own-component).

## Styling

| Slot | Part | What to read in `content` |
|---|---|---|
| `command` | root | `CommandState`: `page` (`String?`), `loading` |
| `command-input` | `CommandInput` | `PickerInputState` via `decorationBox`: `open` (always true), `disabled`, `readOnly`, `required`, `filled`, `interaction` |
| `command-list`, `command-group`, `command-group-label`, `command-separator` | structure | none |
| `command-item` | `CommandItem` | `CommandItemState`: `highlighted`, `disabled`, `pending`, `error` |
| `command-item-text` | `CommandItemText` | `ItemTextState`: `text`, `segments`, `matched` |
| `command-item-icon` | `CommandItemIcon` | none |
| `command-shortcut` | `CommandShortcut` | the formatted text string |
| `command-empty` | `CommandEmpty` | `EmptyState`: `loading`, `empty`, `query` |
| `command-status` | `CommandStatus` | `StatusState`: `status`, `loading`, `count` |

## API Reference

### Command

| Parameter | Type | Default | Description |
|---|---|---|---|
| `items` | `List<CommandEntry>` | required | Actions, groups, separators. |
| `modifier` | `Modifier` | `Modifier` | Root `Box`. |
| `emptyItems` | `List<CommandEntry>?` | `null` | Shown while the first page's search is empty. |
| `value` / `defaultValue` | `Controlled<String?>?` / `String?` | `null` | Highlighted command; `Controlled(null)` highlights none. |
| `onValueChange` | `((String?, ChangeDetails<CommandReason>) -> Unit)?` | `null` | Highlight changes. |
| `query` / `defaultQuery` | `String?` / `String` | `null` / `""` | Search text. |
| `onQueryChange` | `((String, ChangeDetails<CommandReason>) -> Unit)?` | `null` | Search text changes. |
| `pages` / `defaultPages` | `List<String>?` / `List<String>` | `null` / `emptyList()` | Page stack (values of the commands that opened pages). |
| `onPagesChange` | `((List<String>, ChangeDetails<CommandReason>) -> Unit)?` | `null` | Page stack changes. |
| `onAction` | `(suspend (String, CommandActionDetails) -> Unit)?` | `null` | Runs a command. |
| `filter` | `ListFilter<String>` | `fuzzyFilter()` | Matching and ranking. |
| `autoHighlight` | `AutoHighlight` | `AutoHighlight.Always` | Highlight the best match. |
| `loop` | `Boolean` | `true` | Arrows wrap. |
| `status` / `onLoadMore` | `OptionsStatus` / `(() -> Unit)?` | `Idle` / `null` | Async state and paging. |
| `announcement` | `((ListAnnouncement) -> String?)?` | `null` (`defaultListAnnouncement`) | Match counts without a status part, once typing pauses (500 ms); `null` says nothing. |
| `pendingAnnouncement` | `String?` | `null` (`ScreenReaderStrings.loading`) | A command pending for a second. |
| `controller` | `Controller<CommandApi>?` | `null` | See below. |
| `content` | `@Composable CommandScope.(CommandState) -> Unit` | required | The parts. |

### Data types

| Type | Members |
|---|---|
| `CommandAction` | `value: String`, `label = value`, `keywords: List<String> = emptyList()`, `disabled = false`, `shortcut: String? = null`, `items: List<CommandEntry>? = null` (opens a page), `onSelect: (suspend (SelectEvent) -> Unit)? = null` |
| `CommandGroup` | `label: String`, `items: List<CommandAction>` |
| `CommandSeparator` | data object |
| `SelectEvent` | `source: ChangeSource`, `defaultPrevented`, `preventDefault()` |
| `CommandActionDetails` | `source: ChangeSource`, `reason: CommandReason` |

### Parts

| Part | Parameters |
|---|---|
| `CommandInput` | `modifier`, `textStyle`, `cursorBrush`, `decorationBox: (inner, PickerInputState) -> Unit` |
| `CommandList` | `modifier`, `groupLabel: (String) -> Unit`, `separator: () -> Unit`, `item: (ListOption<String>) -> Unit` |
| `CommandItem` | `value: String`, `modifier`, `content: (CommandItemState) -> Unit` |
| `CommandItemText` | `modifier`, `content: (ItemTextState) -> Unit` |
| `CommandItemIcon`, `CommandGroupLabel` | `modifier`, `content: () -> Unit` |
| `CommandShortcut` | `modifier`, `shortcut: String? = null` (default: the current command's), `content: (String) -> Unit` (default draws text); renders nothing without a shortcut |
| `CommandSeparator` | `modifier` |
| `CommandEmpty` / `CommandStatus` | `modifier`, `content: (EmptyState / StatusState) -> Unit` |

### CommandReason

| Entry | Meaning |
|---|---|
| `ListNavigation` | An arrow key (or Page / Cmd+arrow) moved the highlight. |
| `ItemHover` | The pointer moved over an item. |
| `InputChange` | Typing changed the query (and so the best match). |
| `ItemPress` | An item was chosen (it ran, or opened a page). |
| `Shortcut` | An item's shortcut ran. |
| `Back` | Backspace in an empty search went back a page. |
| `EscapeKey` | Escape cleared the search or went back a page. |
| `ItemRemoved` | Declared to match ui-sdk; nothing in this module emits it yet (a vanished highlight is replaced through `InputChange`). |
| `Imperative` | The controller changed it. |

### Controller: `CommandApi` (`rememberCommandController()`)

`value`, `setValue(value): Boolean` (highlight), `query`, `setQuery(query)`, `pages`, `setPages(pages)`, `push(page)`, `pop()`, `run(value = null): Boolean` (like Enter; `false` when missing, disabled or pending), `focus()` (the input).

## Accessibility

The input has `UiRole.Combobox` and exposes `PickerSemantics.ActiveDescendant` with the highlighted label, which is also announced through a polite live region while the input has focus; the list has listbox structure and commands the option role with `disabled`, the highlighted one marked `OptionListSemantics.Highlighted`; `CommandShortcut` carries the key-shortcut description. See `docs/GAPS.md` for the ARIA approximation.

### Keyboard

| Key | Effect |
|---|---|
| Typing | Filters and highlights the best match. |
| ArrowDown / ArrowUp | Move the highlight (wraps unless `loop = false`, skips disabled). |
| Enter | Runs the highlighted command (opens its page if it has `items`). |
| Escape | Clears the search; with an empty search goes back a page; otherwise not consumed. |
| Backspace (empty search) | Goes back a page. |
| A command's `shortcut` | Runs it, even when it is filtered out: while focus is inside the Command, and under a `ShortcutHost` from anywhere (not behind a modal popup). A key without Ctrl, Meta or Alt stays text while a field has focus. |
| Home / End | Stay with the text field. |

## Differences from ui-sdk React

- No `CommandPage` part and no `CommandGroup` / `CommandItem` `page` prop: pages are `CommandAction.items` plus the `pages` state.
- Data classes `CommandAction` / `CommandGroup` replace the React item objects; `onSelect` receives a `SelectEvent`.
- `onAction` and `onSelect` are `suspend`; React's can return a promise.

ui-sdk React reference: https://ui-sdk.dev/docs/react/components/command
