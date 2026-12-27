---
title: Trigger Menu
description: A menu that opens at the caret while the text before it matches a trigger such as @, / or #, with arguments and async items.
section: components
group: Selection
order: 70
react: https://ui-sdk.dev/docs/react/components/trigger-menu
---

A trigger menu opens beside the caret of a text editor while the text before the caret matches a **trigger** (`@` mentions, `/` commands, `#` tags) and inserts the chosen item. Focus never leaves the editor and the highlight is virtual. Triggers decide where they may begin (after a space, only at the start of a line), how long the query may be and which characters it may contain; items come as data or from an async `loader`; a chosen command can ask for typed **arguments** in order.

## Installation

```kotlin
commonMain.dependencies {
    implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1") // brings ui-sdk-compose and ui-sdk-core
}
```

The library is on no remote Maven repository: use `includeBuild` or publish it to `mavenLocal()` ([Installation](/start/installation)).

```kotlin
import com.mikepenz.uisdk.components.triggermenu.TriggerMenu
import com.mikepenz.uisdk.components.triggermenu.TriggerDefinition
import com.mikepenz.uisdk.components.triggermenu.TriggerItem
import com.mikepenz.uisdk.components.triggermenu.TriggerArgument
import com.mikepenz.uisdk.components.triggermenu.TriggerBoundary
```

**Compose it below `UiSdkRoot`** (or a `PopupHost` of your own). `TriggerMenuContent` is rendered by the nearest `PopupHost` and anchored to the caret (the editor adapter reports where a text offset is on screen). Without a host it falls back to Compose's `Popup` with no shared layer stack, outside-press handling or window-blur dismissal. The `ProvideIsApple` inside `UiSdkRoot` decides which modifier the reopen shortcut `ctrl+space` means.

## Composition

```text
TriggerMenu(triggers)
├─ TriggerMenuInput               trigger-menu-input    (a single-line text field over textState)
├─ TriggerMenuHint                trigger-menu-hint     (ghost text of the pending argument)
├─ TriggerMenuStatus              trigger-menu-status
└─ TriggerMenuContent             trigger-menu-content  (popup at the caret, never takes focus)
   ├─ TriggerMenuList             trigger-menu-list
   │  └─ TriggerMenuItem          trigger-menu-item
   │     ├─ TriggerMenuItemIcon   trigger-menu-item-icon
   │     └─ TriggerMenuItemText   trigger-menu-item-text
   └─ TriggerMenuEmpty            trigger-menu-empty
```

`TriggerMenuScope.keys()` is a `@Composable` that returns the key-handling `Modifier` for a custom editor element (`TriggerMenuInput` applies it already). The editor is the `textState` (`TextFieldState`) behind `TriggerMenuInput`, or any `TextEditorAdapter` passed as `editor`.

## Usage

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#trigger-menu-basic"
```

- **Matching:** the text before the caret is searched for the trigger closest to the caret. `TriggerBoundary.Word` (default) needs the trigger at the start of the text or after whitespace (`hi @al` matches, `mail@al` does not); `Start` only at the start of the text or a line (a leading space escapes a slash command); `Any` anywhere. `spaces` (default 0) is how many spaces the query may contain, `pattern` tests each character, `maxLength` caps it.
- **Items:** `TriggerItem(value, label, keywords, disabled, after, arguments)`, narrowed by the trigger's `filter` (default `containsFilter()`, label and keywords) and capped by `maxVisible`. A disabled item is listed but the highlight skips it.
- **Keys:** ArrowUp / ArrowDown move; Enter chooses the highlighted item (with nothing highlighted Enter is left to the editor) and Tab chooses too, but never sends (an item with `after = Submit` is inserted only); Escape dismisses the match so typing does not reopen it and `shortcut` (default `ctrl+space`) reopens it; moving the caret out of the match closes the menu. Only typing opens it: focus, a caret moved into a match and a prefilled field do not (`shortcut` does). Focus stays in the editor.
- **Choosing** runs `onSelect(value, details)` and, unless `details.preventDefault()` was called, inserts at once: what `insert` builds, else a token in an editor that takes them (a [Token Input](/components/token-input): `TriggerDefinition.type`, the item's value, its label and argument values), else the label after the trigger and a space (`@Alan `). `onSelect` may suspend: the token is `Pending` until it returns, `details.updateToken(label = ..., data = ...)` completes it, and an exception removes it; `pendingAnnouncement` is spoken after a second. `TriggerItem.after` is `Compose` (close, keep composing), `Continue` (insert the trigger again for another item) or `Submit` (ask the editor to send; choosing with Tab does not).
- `onQueryChange(query, details)` hears the query (`details.match`); `onOpenChange(open, details)` reports a `TriggerMenuReason`.

### Commands with arguments

A chosen item with `arguments` asks them in order. `TriggerMenuHint` shows the ghost text of the pending argument, the state's `argument` names it, and arguments with `items` show suggestions. Tab accepts the current argument (the typed text or the highlighted suggestion) and advances; Enter finishes once only optional arguments remain; Backspace at the start of an argument goes back to the previous one. `onSelect` runs when the item and all its arguments are done, with `details.arguments` (name to value). Free text is accepted when an argument has no `items` or `allowCustomValue`.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#trigger-menu-command"
```

### Async items

A trigger's `loader = { query -> items }` supplies the items for the query instead of `items` (its results are **not** filtered again); `TriggerMenuState.status` and `TriggerMenuStatus` report `OptionsStatus.Loading` / `Error` while it runs. Set `status` on the root for your own async source.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#trigger-menu-loader"
```

`keepOpenWhenEmpty = true` keeps the menu open while nothing matches so a `TriggerMenuEmpty` can say so (otherwise it closes until something matches; ui-sdk infers this from the part, which Compose cannot see before the popup is composed). A custom editor implements `TextEditorAdapter` (`textBefore`, `selection`, `rectAt`, `replace`, `subscribe`, `composing`, `submit`, and `takesTokens`, `replaceWithToken`, `resolveToken` if it holds tokens); `textFieldAdapter(state, scope, rectAt, onSubmit)` / `rememberTextFieldAdapter(...)` adapt a `TextFieldState`.

### Groups and long lists

`TriggerItem(group = "Format")` lists items under a `TriggerMenuGroupLabel`; items of one group are gathered where the group first appears. `TriggerMenuList` is a `LazyColumn`, so it virtualizes long lists, and takes `groupLabel` and `separator` slots, and `TriggerMenuContent` takes `arrowSize` / `arrowPadding` (for `TriggerMenuArrow`), `keepMounted` and `anchor`.

## Own elements

Every part that has an element takes `render`, which draws that element with your own composable: put the given `modifier` on exactly one element and call `content` inside it (`PartRender<S>`, where `S` is the state the part's `content` gets). That element is then this part of this instance: slot, role, state, keys, press and focus come with the `modifier`, so give it no click or focus of its own. The part's `modifier` parameter, and marks in it such as `agentSecret()`, stay on a node around your element. `TriggerMenuInput` takes a `TextPartRender`, which gets the `modifier` for the text field and a `UiTextBinding` with everything else it needs. `TriggerMenu` itself has no element, so it has none. `TriggerMenuList` is a lazy list and has none. A part of your own is a composable on the part's scope, which has the controller API as `api`. See [Build your own component](/guides/build-your-own-component).

## Styling

`TriggerMenu` itself is no element: it adds no layout node and has no slot, so your layout holds only the trigger and the other parts you place (the content is rendered by the `PopupHost`). Its `content` lambda receives `TriggerMenuState`: `open`, `trigger` (the active trigger text), `query`, `argument`, `status`, `count`.

| Slot | Part | What to read in `content` |
|---|---|---|
| `trigger-menu-input` | `TriggerMenuInput` | `TriggerMenuInputState` via `decorationBox`: `open`, `trigger` |
| `trigger-menu-hint` | `TriggerMenuHint` | `(argument name, hint text)`; renders nothing while no argument is pending |
| `trigger-menu-status` | `TriggerMenuStatus` | `StatusState`: `status`, `loading`, `count` |
| `trigger-menu-content` | `TriggerMenuContent` | `ListPopupState` (`side`, `align`, `anchorWidth`, `availableHeight`, ...) |
| `trigger-menu-list`, `trigger-menu-item` | list | `OptionState`: `highlighted`, `disabled` |
| `trigger-menu-item-text` | `TriggerMenuItemText` | `ItemTextState` (the typed query is not highlighted: it belongs to the trigger) |
| `trigger-menu-item-icon`, `trigger-menu-empty` | parts | `EmptyState` for the empty part |

## API Reference

### TriggerMenu

| Parameter | Type | Default | Description |
|---|---|---|---|
| `triggers` | `List<TriggerDefinition>` | required | What opens menus. |
| `textState` | `TextFieldState` | `rememberTextFieldState()` | The text of `TriggerMenuInput`. |
| `editor` | `TextEditorAdapter?` | `null` | A custom editor instead of the built-in field. |
| `open` | `Boolean?` | `null` | `false` forces it closed; `null`/`true` follow the match. |
| `onOpenChange` | `((Boolean, ChangeDetails<TriggerMenuReason>) -> Unit)?` | `null` | Open changes; `cancel()` refuses popup-driven dismissals only. |
| `onOpenChangeComplete` | `((Boolean) -> Unit)?` | `null` | After the change finished. |
| `onQueryChange` | `((String, TriggerQueryDetails) -> Unit)?` | `null` | The query changed. |
| `onSelect` | `(suspend (String, TriggerSelectDetails) -> Unit)?` | `null` | An item (and its arguments) was chosen. |
| `pendingAnnouncement` | `String?` | `null` (`ScreenReaderStrings.loading`) | A suspending `onSelect` still running after a second. |
| `onSubmit` | `(() -> Unit)?` | `null` | For `after = Submit` with the built-in field. |
| `keepOpenWhenEmpty` | `Boolean` | `false` | Stay open without matches. |
| `status` | `OptionsStatus` | `Idle` | Async state of your own source. |
| `autoHighlight` | `AutoHighlight` | `Always` | Highlight the first match, so Enter and Tab choose it. `Typing`: once a query is typed. |
| `onHighlight` | `((String?, ListHighlightDetails) -> Unit)?` | `null` | Highlight moved. |
| `loop` | `Boolean` | `true` | Arrows wrap. |
| `shortcut` | `String` | `"ctrl+space"` | Reopens a dismissed match. |
| `dismissible` / `onDismissAttempt` | `Boolean` / `((ChangeDetails<PopupReason>) -> Unit)?` | `true` / `null` | Guard Escape, outside presses, focus-out. |
| `controller` | `Controller<TriggerMenuApi>?` | `null` | See below. |
| `content` | `@Composable TriggerMenuScope.(TriggerMenuState) -> Unit` | required | The parts. |

### Data types

| Type | Fields |
|---|---|
| `TriggerDefinition` | `char: String`, `boundary = Word`, `spaces = 0`, `pattern: ((Char) -> Boolean)? = null`, `maxLength: Int? = null`, `type: String? = null`, `items: List<TriggerItem> = emptyList()`, `loader: (suspend (String) -> List<TriggerItem>)? = null`, `filter: ListFilter<String> = containsFilter()`, `maxVisible: Int? = null`, `insert: ((TriggerItem, Map<String, String>) -> String)? = null` |
| `TriggerItem` | `value`, `label = value`, `keywords`, `disabled = false`, `after: TriggerAfter = Compose`, `arguments: List<TriggerArgument>` |
| `TriggerArgument` | `name`, `hint = "<name>"`, `required = true`, `items: List<String>? = null`, `allowCustomValue = false` |
| `TriggerBoundary` | `Any`, `Word`, `Start` |
| `TriggerAfter` | `Compose`, `Continue`, `Submit` |
| `TriggerMatch` | `trigger`, `start`, `query`, `end`; `findTriggerMatch(textBefore, triggers, offset = 0)` |
| `TriggerSelectDetails` | `trigger`, `item`, `arguments: Map<String, String>`, `source`, `defaultPrevented`, `preventDefault()` |
| `TextEditorAdapter` | `textBefore(length): TextBefore?`, `selection(): TextRange?`, `rectAt(offset): Rect?`, `replace(start, end, content)`, `subscribe(listener): () -> Unit`, `composing() = false`, `submit()`, `takesTokens = false`, `replaceWithToken(start, end, token): Token?`, `resolveToken(id, resolved)` |

### Parts

| Part | Parameters |
|---|---|
| `TriggerMenuInput` | `modifier`, `textStyle`, `cursorBrush`, `decorationBox: (inner, TriggerMenuInputState) -> Unit` |
| `TriggerMenuHint` | `modifier`, `content: (argument: String, hint: String) -> Unit` (default draws the hint) |
| `TriggerMenuStatus` | `modifier`, `content: (StatusState) -> Unit` |
| `TriggerMenuContent` | `modifier`, `side`, `align`, `sideOffset = 4.dp`, `alignOffset = 0.dp`, `collisionPadding = 8.dp`, `content: TriggerMenuContentScope.(ListPopupState) -> Unit` |
| `TriggerMenuList` | `modifier`, `item: (ListOption<String>) -> Unit` (groups and separators are not rendered) |
| `TriggerMenuItem` | `value`, `modifier`, `content: (OptionState) -> Unit` |
| `TriggerMenuItemText` | `modifier`, `content: (ItemTextState) -> Unit` |
| `TriggerMenuItemIcon` | `modifier`, `content: () -> Unit` |
| `TriggerMenuEmpty` | `modifier`, `content: (EmptyState) -> Unit` |

### TriggerMenuReason

| Entry | Meaning |
|---|---|
| `InputChange` | Typing, pasting or deleting started, extended or ended a match. |
| `CaretMove` | The caret left the match (arrows, Home / End, click). |
| `ItemPress` | An item was chosen. |
| `EscapeKey` | Escape dismissed the match. |
| `ClosePress` | A close part was pressed. |
| `OutsidePress` | A press outside the menu. |
| `FocusOut` | Focus left the editor and the menu. |
| `WindowBlur` | The window lost focus. |
| `AnchorHidden` | The anchor stopped rendering. |
| `Imperative` | The controller (or code) did it. |
| `Shortcut` | The reopen shortcut ran. |

### Controller: `TriggerMenuApi` (`rememberTriggerMenuController()`)

`isOpen`, `setOpen(open)` (closes without dismissing the match; reopening needs a match), `close()`, `open(trigger = null)` (types the trigger at the caret when there is no match), `query`, `match`, `insert(content)` (replaces the match or inserts at the caret), `choose(value)` (as Enter would), `focus()` (the editor).

## Accessibility

The input exposes `PickerSemantics.ActiveDescendant` with the highlighted label while the menu is open, which is also announced through a polite live region; the popup has listbox structure and items the option role, the highlighted one marked `OptionListSemantics.Highlighted`. `TriggerMenuStatus` is a polite live region. See `docs/GAPS.md` for the ARIA approximation.

### Keyboard

| Key | Effect |
|---|---|
| ArrowDown / ArrowUp | Move the highlight (skipping disabled items). |
| Enter | Chooses the highlight; in an argument finishes when only optional arguments remain; left to the editor with nothing highlighted. |
| Tab | Chooses the highlight, or accepts the current argument and advances. It never submits. |
| Escape | Dismisses the match; typing does not reopen it. |
| `shortcut` (Ctrl+Space) | Reopens a dismissed match. |
| Backspace at the start of an argument | Back to the previous argument. |
| Caret moves out of the match | Closes the menu. |

## Differences from ui-sdk React

- Groups are data (`TriggerItem.group`), so there is no `TriggerMenuGroup` part. Not ported: the `container` prop and `details.insert` on `onSelect` (use `TriggerDefinition.insert` or `preventDefault()` plus `TriggerMenuApi.insert`). Instead of resolving to a partial token, `onSelect` calls `details.updateToken(...)`.
- `keepOpenWhenEmpty` replaces React's inference from the presence of a `TriggerMenuEmpty` part.
- The built-in editor is a single-line `BasicTextField` over a `TextFieldState`; other editors need a `TextEditorAdapter`. IME composition pauses matching (`composing()`), it is not otherwise handled.
- `open` is `Boolean?`: `false` forces the menu closed; it cannot force it open without a match.

ui-sdk React reference: https://ui-sdk.dev/docs/react/components/trigger-menu
