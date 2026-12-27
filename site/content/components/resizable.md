---
title: Resizable
description: A group of panels separated by draggable, keyboard-operable handles, with collapsible panels and a persisted layout.
section: components
group: Data display
react: https://ui-sdk.dev/docs/react/components/resizable
---

# Resizable

Use Resizable for split views (sidebar and content, editor and preview). Panels share the group's size in percent, or keep a width in dp; handles between them are window splitters you drag or operate with the keyboard. Panels can have minimum and maximum sizes, collapse, and the layout can be controlled or saved.

## Installation

```kts
// build.gradle.kts, commonMain.dependencies
implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1")
```

```kotlin
import androidx.compose.foundation.gestures.Orientation
import com.mikepenz.uisdk.components.resizable.InMemoryResizableStorage
import com.mikepenz.uisdk.components.resizable.Resizable
import com.mikepenz.uisdk.components.resizable.ResizableReason
import com.mikepenz.uisdk.components.common.UiSize
import com.mikepenz.uisdk.components.resizable.ResizableStorage
import com.mikepenz.uisdk.components.resizable.rememberResizableController
import com.mikepenz.uisdk.components.resizable.resizableStorageKey
```

## Composition

```text
Resizable                       Resizable(orientation, layout, onLayoutChange, autoSaveId, ...) { group -> }   slot resizable
├── ResizablePanel              ResizableScope.ResizablePanel(id, defaultSize, minSize, maxSize, collapsible) { panel -> }   slot resizable-panel
├── ResizableHandle             ResizableScope.ResizableHandle(disabled, label) { handle -> }                  slot resizable-handle
└── ResizablePanel              (alternate panels and handles; a handle sits between two panels)
```

The group lays its children out itself (it is not a `Row`/`Column`): put panels and handles directly in the content, with a handle between each pair. Give the group a bounded size along its axis, and give each handle its thickness (`width` for a horizontal group, `height` for a vertical one) through its `modifier`. Handle thickness is subtracted before the panels share the rest.

## Usage

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsDataTest.kt#resizable-basic"
```

Panels without a `defaultSize` share the remaining percent evenly. A size is a share of the group or a fixed size: `UiSize.Fraction(0.3)`, `UiSize.Dp(240.dp)` (the bound holds as the group resizes).
`onLayoutChange` runs on every drag frame and key press with the layout in percent per panel (it may `details.cancel()` an uncontrolled change); `onLayoutCommit` runs once when an interaction ends.

### Collapsible panels

A `collapsible` panel collapses to `collapsedSize` (default 0, then its content leaves the accessibility tree and focus order) when its handle is dragged past half way below `minSize`, with Enter on the handle, with Home/End toward it, or with a double press. Collapsing again restores the previous size (or the minimum).

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsDataTest.kt#resizable-collapsible"
```

### Panels that keep their width

A layout in percent grows every panel with its group. Give a panel `size` or `onSizeChange` and it keeps its width in dp (height in a vertical group) instead, and the panels without either share the rest.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsDataTest.kt#resizable-width"
```

- `size` controls the width: store what `onSizeChange` reports. Without `size` the panel starts at `defaultSize` and `onSizeChange` alone is enough to keep the width.
- `onSizeChange` runs when a handle, a key or the controller changes the width, before `onLayoutChange`; `details.cancel()` refuses the change.
- A group too small for the width shows less and gives it back when it grows; the panel is told nothing. `onLayoutChange` reports the new shares (reason `Resize`) each time the group resizes.
- A collapsed panel stays collapsed as the group resizes and comes back as wide as it was. With every panel keeping a width, the last one takes what the others leave.
- A group with a controlled `layout` is sized by that alone: `onSizeChange` still reports, and `size` is not allowed.

`keyStep` on the group sets the arrow step in another unit: `UiSize.Dp(16.dp)` moves 16 dp per press. Shift+arrow still moves by `largeStep` percent.

### Controlled layout, vertical groups and the controller

`layout` (percent per panel, summing to 100) makes the group controlled: store what `onLayoutChange` reports. `orientation = Orientation.Vertical` uses Up/Down on the handles. The controller (`rememberResizableController()`) can `resize`, `collapse`, `expand` and `setLayout` panels by id or index.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsDataTest.kt#resizable-controlled"
```

### Persisting the layout

With `autoSaveId` the layout is saved to `storage` when an interaction completes and restored when the group first lays out. `storage` is any `ResizableStorage` (`getItem`/`setItem`); without one an in-memory store shared by the process (`DefaultResizableStorage`) is used. The key is `resizableStorageKey(id)` and the value looks like `[55,45]`; a panel that keeps its width is saved as that width, `["240px",45]`, and comes back that wide in a group of any size.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsDataTest.kt#resizable-auto-save"
```

## Own elements

Every part takes `render`, which draws its element with your own composable: put the given `modifier` on exactly one element and call `content` inside it (`PartRender<S>`, where `S` is the state the part's `content` gets). That element is then this part of this instance: slot, role, state, keys, press and focus come with the `modifier`, so give it no click or focus of its own. The part's `modifier` parameter, and marks in it such as `agentSecret()`, stay on a node around your element. A part of your own is a composable on the part's scope, which has the controller API as `api`.

## Styling

| Slot | Part | What to read in `content` |
|---|---|---|
| `resizable` | root | `ResizableGroupState` |
| `resizable-panel` | `ResizablePanel` | `ResizablePanelState` |
| `resizable-handle` | `ResizableHandle` | `ResizableHandleState` |

| State class | Fields |
|---|---|
| `ResizableGroupState` | `orientation`, `disabled`, `dragging`, `layout: List<Double>` |
| `ResizablePanelState` | `orientation`, `size` (percent), `collapsed`, `collapsible` |
| `ResizableHandleState` | `orientation`, `disabled`, `dragging`, `hovering`, `interaction` |

Draw the handle through its `modifier` and `content`; use `ResizablePanelState.size` where you would use `--resizable-panel-size`. Platform resize cursors are not in common Compose: the handle uses a default hand/crosshair cursor, override it with your own `pointerHoverIcon` if you need one.

## API Reference

### Resizable

| Parameter | Type | Default | Description |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | Root (slot `resizable`, described as "Resizable panels": `ScreenReaderStrings.resizablePanels`). |
| `orientation` | `Orientation` | `Horizontal` | Axis the panels are laid out on. RTL reverses a horizontal group. |
| `layout` | `List<Double>?` | `null` | Percent per panel; non-null controls the group. |
| `defaultLayout` | `List<Double>?` | `null` | Initial layout. |
| `onLayoutChange` | `((List<Double>, ChangeDetails<ResizableReason>) -> Unit)?` | `null` | Every change; `cancel()` refuses (uncontrolled). |
| `onLayoutCommit` | `((List<Double>, ChangeDetails<ResizableReason>) -> Unit)?` | `null` | Once when an interaction ends. |
| `disabled` | `Boolean` | `false` | All handles inert. |
| `step` | `Double` | `1.0` | Percent per arrow key. |
| `keyStep` | `UiSize?` | `null` | Arrow step in any unit; wins over `step`. |
| `largeStep` | `Double` | `10.0` | Percent per Shift+arrow. |
| `autoSaveId` | `String?` | `null` | Save/restore key. |
| `storage` | `ResizableStorage?` | `null` | Where to save (default: `DefaultResizableStorage` when `autoSaveId` is set). |
| `controller` | `Controller<ResizableApi>?` | `null` | From `rememberResizableController()`. |
| `content` | `@Composable ResizableScope.(ResizableGroupState) -> Unit` | required | Panels and handles. |

### Parts

| Part | Parameters |
|---|---|
| `ResizablePanel` | `id: String? = null`, `defaultSize: UiSize? = null`, `minSize: UiSize? = null`, `maxSize: UiSize? = null`, `collapsible: Boolean = false`, `collapsedSize: UiSize = Percent(0.0)`, `modifier`, `size: Dp? = null`, `onSizeChange: ((Dp, ChangeDetails<ResizableReason>) -> Unit)? = null`, `content: @Composable (ResizablePanelState) -> Unit` |
| `ResizableHandle` | `modifier`, `disabled: Boolean = false`, `label: String? = null` (accessible name), `content: @Composable (ResizableHandleState) -> Unit = {}` |

### ResizableApi, storage and reasons

| Member | Description |
|---|---|
| `layout`, `setLayout(List<Double>)` | Layout in percent; `setLayout` fits it to the panel bounds so it sums to 100. |
| `collapse(panel)`, `expand(panel)`, `resize(panel, UiSize)`, `isCollapsed(panel)` | `panel` is an id (`String`) or an index (`Int`); neighbours absorb the difference. Writes take an optional reason. |
| `UiSize` | `Fraction(0..1)`, `Dp(value)`; `Content` is for drawers only |
| `ResizableStorage` | `getItem(key): String?`, `setItem(key, value)` |
| `InMemoryResizableStorage`, `DefaultResizableStorage`, `resizableStorageKey(id)` | In-memory stores and the key (`ui-sdk:resizable:<id>`). |
| `ResizableReason` | `Drag`, `StepKey`, `Collapse`, `HandleReset`, `Resize`, `Imperative` |

## Accessibility

### Keyboard (on a focused handle)

| Key | Effect |
|---|---|
| `Tab` | Each enabled handle is a tab stop. |
| `ArrowRight` / `ArrowLeft` (`ArrowDown` / `ArrowUp` in a vertical group; swapped in RTL) | Move the handle by `step` percent, or by `keyStep` (reason `StepKey`). |
| `Shift` + arrow | Move by `largeStep`. |
| `Home` / `End` | Move as far as the bounds allow (collapsing a collapsible panel on the way). |
| `Enter` | Collapse or restore a collapsible neighbour (nothing for a handle without one). |
| `Escape` | During a drag: restore the starting layout without a commit. |
| Double press | Collapse/restore a collapsible neighbour, otherwise reset to the starting layout (`HandleReset`). |

Semantics: a handle is a slider (the window-splitter pattern) whose value is the size in percent of the panel before it, with the range from its minimum to its maximum, the state description `"50%"`, your `label` as its name, and a set-progress action. A collapsed panel with no remaining size is hidden from accessibility and cannot take focus.

## Differences from ui-sdk React

- `onLayoutChange`/`onLayoutCommit` receive `ChangeDetails<ResizableReason>`; `layout` values are `Double` percents and sizes are `UiSize`, not numbers or strings.
- Persistence is `ResizableStorage` (`InMemoryResizableStorage`, `DefaultResizableStorage`); there is no browser storage. (`docs/GAPS.md`)
- No platform resize cursors in common Compose.
- Panel size is read from `ResizablePanelState.size` instead of the `--resizable-panel-size` variable.

ui-sdk React reference: https://ui-sdk.dev/docs/react/components/resizable
