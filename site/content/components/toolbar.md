---
title: Toolbar
description: One tab stop for a row (or column) of buttons, links, fields, toggles and custom controls, moved with arrow keys.
section: components
group: Navigation
order: 43
react: https://ui-sdk.dev/docs/react/components/toolbar
---

# Toolbar

Use a Toolbar for a set of related controls (an editor's formatting bar). The whole toolbar is one tab stop (roving focus); arrow keys move between heterogeneous items: buttons, links, a text field,
the items of a `ToggleGroup`/`SegmentedControl` placed inside, or any custom control hosted with `ToolbarItem`. Arrows only move focus, they never press anything.

## Installation

```kts
// build.gradle.kts, commonMain.dependencies
implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1")
```

```kotlin
import com.mikepenz.uisdk.components.toolbar.Toolbar
import com.mikepenz.uisdk.components.toolbar.Orientation
import com.mikepenz.uisdk.components.toolbar.rememberToolbarController
```

## Composition

```text
Toolbar                  Toolbar(orientation, loop, disabled, controller) { }                  slot toolbar
├── ToolbarButton        ToolbarScope.ToolbarButton(onClick) { item -> }                       slot toolbar-button
├── ToolbarLink          ToolbarScope.ToolbarLink(onClick) { item -> }                         slot toolbar-link
├── ToolbarInput         ToolbarScope.ToolbarInput(state: TextFieldState)                      slot toolbar-input
├── ToolbarItem          ToolbarScope.ToolbarItem { modifier, item -> }                        slot toolbar-item
├── ToolbarGroup         ToolbarScope.ToolbarGroup(disabled) { group -> }                      slot toolbar-group
└── ToolbarSeparator     ToolbarScope.ToolbarSeparator { }                                     slot toolbar-separator
```

The root is a `Row` (horizontal) or `Column` (vertical); `ToolbarGroup` lays its items out the same way. `ToggleGroup`, `Toggle` and `SegmentedControl` detect the toolbar and join its focus order.

## Usage

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#toolbar-basic"
```

A button runs `onClick` on click, Enter and Space; a link on click and Enter only. A disabled button stays focusable (set `focusableWhenDisabled = false` to remove it from the order). `ToolbarInput` wraps a
`BasicTextField(TextFieldState)`: Home, End and the arrows along the text stay with the caret, and an arrow leaves the field only when the caret is collapsed at the matching edge.

### Disabled group

`ToolbarGroup(disabled = true)` (and `Toolbar(disabled = true)`) disables every item inside, which stay focusable.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#toolbar-disabled-group"
```

### Vertical

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#toolbar-vertical"
```

### Custom items

`ToolbarItem` hosts any other control. Apply the modifier it hands to `content` to the focusable element (or, with `hostsFocus = true`, to the `modifier` parameter of a control that owns its focus target, like a text field).
`keepKey` returns `true` for keys the control keeps for itself (Left/Right of a slider here); the toolbar then does not move focus.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#toolbar-custom-item"
```

### Filling the width

As in every part scope of the library, the parts of a `Toolbar` have no `RowScope` (the toolbar can be a column, and `render` can draw any element), so `Modifier.weight` is not there by itself. Draw the root with a `Row` of your own and hand its scope to the content:

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#toolbar-weight"
```

### Controller

`controller.call { it.focus() }` focuses the item that holds the tab stop (the last focused one, or the first enabled).

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#toolbar-controller"
```

## Own elements

Every part takes `render`, which draws its element with your own composable: put the given `modifier` on exactly one element and call `content` inside it (`PartRender<S>`, where `S` is the state the part's `content` gets). That element is then this part of this instance: slot, role, state, keys, press and focus come with the `modifier`, so give it no click or focus of its own. The part's `modifier` parameter, and marks in it such as `agentSecret()`, stay on a node around your element. A part of your own is a composable on the part's scope, which has the controller API as `api`. `ToolbarInput` takes a `TextPartRender`, which gets the `modifier` for the text field and a `UiTextBinding` with everything else it needs. `ToolbarItem` has no `render`: its `content` already gets the modifier of the element you draw.

## Styling

| Slot | Part | What to read |
|---|---|---|
| `toolbar` | root | `modifier` |
| `toolbar-button`, `toolbar-link`, `toolbar-item` | items | `ToolbarItemState` (`disabled`, `orientation`, `interaction`) |
| `toolbar-input` | `ToolbarInput` | `ToolbarItemState` via `decorator` |
| `toolbar-group` | `ToolbarGroup` | `ToolbarState(disabled, orientation)` |
| `toolbar-separator` | `ToolbarSeparator` | `ToolbarSeparatorState(orientation)`: draw a line across the toolbar |

## API Reference

### Toolbar

| Parameter | Type | Default | Description |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | Root (slot `toolbar`). |
| `orientation` | `Orientation` | `Horizontal` | Arrow axis and layout. |
| `loop` | `Boolean` | `true` | Arrows wrap. |
| `disabled` | `Boolean` | `false` | Disable every item (they stay focusable). |
| `controller` | `Controller<ToolbarApi>?` | `null` | From `rememberToolbarController()`. |
| `content` | `@Composable ToolbarScope.() -> Unit` | required | The items. |

### Parts (`ToolbarScope`)

| Part | Parameters |
|---|---|
| `ToolbarButton` | `onClick: () -> Unit`, `modifier`, `disabled = false`, `focusableWhenDisabled = true`, `content: @Composable (ToolbarItemState) -> Unit` |
| `ToolbarLink` | `onClick: () -> Unit`, `modifier`, `content: @Composable (ToolbarItemState) -> Unit` |
| `ToolbarInput` | `state: TextFieldState`, `modifier`, `disabled = false`, `focusableWhenDisabled = true`, `render: TextPartRender? = null` (draws the text field), `decorator: @Composable (inner, ToolbarItemState) -> Unit` (default draws `inner`) |
| `ToolbarItem` | `modifier`, `disabled = false`, `focusableWhenDisabled = true`, `keepKey: ((NavEvent) -> Boolean)? = null`, `hostsFocus = false`, `content: @Composable (Modifier, ToolbarItemState) -> Unit` |
| `ToolbarGroup` | `modifier`, `disabled = false`, `content: @Composable ToolbarScope.(ToolbarState) -> Unit` |
| `ToolbarSeparator` | `modifier`, `content: @Composable (ToolbarSeparatorState) -> Unit = {}` |

`ToolbarApi`: `focus()`. A disabled `ToolbarInput` is focusable but read-only. `ToolbarButton`, `ToolbarLink`, `ToolbarInput` and `ToolbarItem` throw when used outside a `Toolbar`.

| State class | Fields |
|---|---|
| `ToolbarState` | `disabled`, `orientation` |
| `ToolbarItemState` | `disabled`, `orientation`, `interaction: InteractionState` |
| `ToolbarSeparatorState` | `orientation` (of the toolbar), `lineOrientation` (which way the line runs) |
| `Orientation` | `Horizontal`, `Vertical` |

## Accessibility

Buttons expose `Role.Button` (disabled when disabled); links have no role; groups mark themselves disabled when disabled. There is no `toolbar` role. The toolbar is a single tab stop, so keep the
items reachable by arrow keys and name them (button content or content description).

### Keyboard

| Key | Effect |
|---|---|
| `Tab` | One tab stop: enters on the last focused item (the first at first), next Tab leaves. |
| `ArrowRight` / `ArrowLeft` | Horizontal: next/previous item (swapped in RTL). Inside a text field only when the caret is at the edge. |
| `ArrowDown` / `ArrowUp` | Vertical toolbar. |
| `Home` / `End` | First / last item (kept by a text field for the caret). |
| `Enter`, `Space` | Press the focused button (links: Enter only); toggles press with Space. |

## Differences from ui-sdk React

- `ToolbarInput` takes a `TextFieldState` (a `BasicTextField`), not a DOM input; a custom control goes in `ToolbarItem` (`keepKey`, `hostsFocus`).
- No `data-*`/`aria-orientation`/`toolbar` role; `Toolbar` has no `focusableWhenDisabled` at root level (set per item).
- The controller is `Controller<ToolbarApi>` with `focus()` only, like React.
- `ToolbarSeparatorState.orientation` is the toolbar's; ui-sdk's separator `orientation` is `lineOrientation`.

ui-sdk React reference: https://ui-sdk.dev/docs/react/components/toolbar
