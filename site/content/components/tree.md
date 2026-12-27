---
title: Tree
description: A WAI-ARIA tree over nested data with expand/collapse, single or multiple selection, tri-state checkboxes and full keyboard support.
section: components
group: Data display
react: https://ui-sdk.dev/docs/react/components/tree
---

# Tree

Use Tree for hierarchical data such as a file explorer, a settings outline or a category picker. You pass nested `TreeItemData`; the tree computes the visible rows (collapsed branches are not composed), owns expansion, selection, checkboxes and focus, and you draw each row.

## Installation

```kts
// build.gradle.kts, commonMain.dependencies
implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1")
```

```kotlin
import com.mikepenz.uisdk.components.tree.Tree
import com.mikepenz.uisdk.components.tree.rememberTreeController
import com.mikepenz.uisdk.core.selection.SelectionReason
import com.mikepenz.uisdk.core.tree.TreeActivation
import com.mikepenz.uisdk.core.tree.TreeCheckStrategy
import com.mikepenz.uisdk.core.tree.TreeCheckedState
import com.mikepenz.uisdk.core.tree.TreeItemData
import com.mikepenz.uisdk.core.tree.TreeSelectionMode
import com.mikepenz.uisdk.core.tree.treeFromPaths
```

## Composition

```text
Tree                          Tree(items, value, expanded, checkable, ...)   (several: MultiTree) { rootState -> }   slot tree
├── TreeItems                 TreeScope.TreeItems { item -> }        (one TreeItem per visible row)
└── TreeItem                  TreeScope.TreeItem(value) { item -> }                                  slot tree-item
    ├── TreeItemLabel         TreeItemScope.TreeItemLabel { }        (the focus target of the row)   slot tree-item-label
    ├── TreeItemIndicator     TreeItemScope.TreeItemIndicator { }                                    slot tree-item-indicator
    └── TreeItemCheckbox      TreeItemScope.TreeItemCheckbox { }                                     slot tree-item-checkbox
```

Rows are flat: a child is not nested inside its parent's composable, it is a sibling row with `TreeItemState.level`. Indent with the level. `TreeScope.rows` exposes the visible `TreeRow`s (`item`, `parent`, `level`, `index`) if you want to render them yourself.
Put the indicator and the checkbox *inside* the `TreeItemLabel`: the label is the row you press and focus.

## Usage

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsDataTest.kt#tree-basic"
```

`TreeItemData(value, label, children = null, disabled = false, href = null)`: `children = null` is a leaf, an empty list is a branch without children yet. Values must be unique strings. Tab enters the tree on one tab stop (the `current` item, else the first selected, else the first item). Right expands a branch then enters it, Left collapses or goes to the parent. A disabled item stays focusable but cannot be selected, checked or expanded; pressing a branch label expands it (`expandOnPress`), the indicator only toggles.

### Controlled expansion and selection

`expanded` and `value` control the tree: store what `onExpandedChange`/`onValueChange` report. With `activation = TreeActivation.Manual` arrows move focus only; Enter selects and runs `onAction`. Every callback runs first and may `details.cancel()`.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsDataTest.kt#tree-controlled"
```

### Multiple selection

`MultiTree`: Space selects, Shift+Up/Down extends, Ctrl/Cmd+A selects all visible rows, a plain click replaces and Ctrl/Cmd or touch toggles. `Tree(selectable = false)` disables selection.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsDataTest.kt#tree-multiple"
```

### Checkboxes

`checkable = true` adds a tri-state checkbox: checking a branch checks its leaves and a partly checked branch is `Indeterminate`. Space checks the focused item. `checkStrategy` shapes the reported value: `Leaf` (checked leaves, the default), `Trunk` (outermost fully checked nodes), `Branch` (every fully checked node) or `Independent` (no cascading).

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsDataTest.kt#tree-checkable"
```

### From paths

`treeFromPaths` builds `TreeItemData` from slash-separated paths: folders first, a trailing `/` makes an empty folder, duplicates collapse. Values are the full paths.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsDataTest.kt#tree-paths"
```

### Controller

`rememberTreeController()` exposes `expandAll`, `collapseAll`, `reveal` (expands the ancestors and focuses the item) and more. Writes return `false` when canceled or unchanged; `target` is `null` before the tree is composed.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsDataTest.kt#tree-controller"
```

### Asynchronous children

Give a branch an empty `children` list and pass `loadChildren`. The row is `loading` until it returns, then opens; if it throws the row is `failed` and the next expand retries. Loading and failure are announced through `AnnouncerHost`.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsP4Test.kt#p4-tree-async"
```

## Own elements

Every part that has an element takes `render`, which draws that element with your own composable: put the given `modifier` on exactly one element and call `content` inside it (`PartRender<S>`, where `S` is the state the part's `content` gets). That element is then this part of this instance: slot, role, state, keys, press and focus come with the `modifier`, so give it no click or focus of its own. The part's `modifier` parameter, and marks in it such as `agentSecret()`, stay on a node around your element. `TreeItems` only loops, so it has none. A part of your own is a composable on the part's scope, which has the controller API as `api`.

## Styling

| Slot | Part | What to read in `content` |
|---|---|---|
| `tree` | root | `TreeRootState` (`mode`, `checkable`, `disabled`) |
| `tree-item` | `TreeItem` | `TreeItemState` |
| `tree-item-label` | `TreeItemLabel` | the row: use the `TreeItemState` of the enclosing item |
| `tree-item-indicator` | `TreeItemIndicator` | `TreeItemState.expanded` |
| `tree-item-checkbox` | `TreeItemCheckbox` | `TreeItemState.checked` |

| State class | Fields |
|---|---|
| `TreeRootState` | `mode: TreeSelectionMode`, `checkable`, `disabled` |
| `TreeItemState` | `value`, `label`, `expanded`, `selected`, `checked: TreeCheckedState`, `disabled`, `branch`, `level` (1 at the top), `current`, `interaction: InteractionState`, `loading`, `failed`, `pending` |

## API Reference

### Tree

| Parameter | Type | Default | Description |
|---|---|---|---|
| `items` | `List<TreeItemData>` | required | Nested data. |
| `modifier` | `Modifier` | `Modifier` | Root (slot `tree`, a `Column`). |
| `selectable` | `Boolean` | `true` | `Tree` only; `false` turns selection off. Several items: `MultiTree`. |
| `activation` | `TreeActivation` | `Automatic` | `Tree` only. `Automatic`: moves select; `Manual`: Enter/Space/press only. |
| `expanded` | `Set<String>?` | `null` | Expanded branch values; non-null controls expansion. |
| `defaultExpanded` | `Set<String>` | `emptySet()` | Initially expanded branches. |
| `onExpandedChange` | `((Set<String>, ChangeDetails<TreeExpandedReason>) -> Unit)?` | `null` | Called first; `cancel()` refuses. |
| `expandOnPress` | `Boolean` | `true` | Pressing a branch label also expands it. |
| `value` | `Controlled<String?>?` (`MultiTree`: `Set<String>?`) | `null` | Selected value(s); non-null controls selection. |
| `defaultValue` | `String?` (`MultiTree`: `Set<String>`) | `null` (empty) | Initial selection. |
| `onValueChange` | `((String?, ChangeDetails<SelectionReason>) -> Unit)?` (`MultiTree`: `Set<String>`) | `null` | Selection changed. |
| `checkable` | `Boolean` | `false` | Show/handle checkboxes. |
| `checked` | `Set<String>?` | `null` | Checked values (shaped by `checkStrategy`); non-null controls. |
| `defaultChecked` | `Set<String>` | `emptySet()` | Initially checked. |
| `onCheckedChange` | `((Set<String>, ChangeDetails<TreeCheckedReason>) -> Unit)?` | `null` | Checked values changed. |
| `checkStrategy` | `TreeCheckStrategy` | `Leaf` | Which keys a checked value holds. |
| `current` | `String?` | `null` | The current item: first tab stop; its ancestors open. |
| `disabled` | `Boolean` | `false` | Disables selecting, checking and expanding. |
| `focusableWhenDisabled` | `Boolean` | `true` | Disabled items stay focusable. |
| `onAction` | `(suspend (String) -> Unit)?` | `null` | Enter on an item; the item is `pending` until it returns, and pressing it again does not run it twice. |
| `controller` | `Controller<TreeApi>?` | `null` | From `rememberTreeController()`. |
| `loadChildren` | `(suspend (String) -> Unit)?` | `null` | Loads a branch with an empty `children` list on first expand; update `items` inside. |
| `pendingAnnouncement` | `String` | `""` | Spoken when an action is still pending after a second. |
| `announcement` | `((TreeAnnouncement) -> String?)?` | `null` | Words `Loading`, `LoadFailed`, `Expanded`, `Collapsed`; `null` result says nothing. |
| `onHighlight` | `((String, Int) -> Unit)?` | `null` | Keyboard focus moved to an item (value, visible row). |
| `content` | `@Composable TreeScope.(TreeRootState) -> Unit` | required | The parts. |

### Parts

| Part | Parameters |
|---|---|
| `TreeItems` | `content: @Composable TreeItemScope.(TreeItemState) -> Unit` (one `TreeItem` per visible row) |
| `TreeItem` | `value: String`, `modifier`, `content: @Composable TreeItemScope.(TreeItemState) -> Unit` |
| `TreeItemLabel` | `modifier`, `content: @Composable () -> Unit` |
| `TreeItemIndicator` | `modifier`, `content: @Composable () -> Unit` (a press always toggles, never selects) |
| `TreeItemCheckbox` | `modifier`, `content: @Composable () -> Unit` (a press toggles per the strategy) |

### TreeApi, data and enums

| Member | Description |
|---|---|
| `expanded`, `isExpanded(value)`, `expand(value)`, `collapse(value)`, `toggle(value)`, `expandAll()`, `collapseAll()` | Expansion (reason `Imperative`; `expand`/`collapse` take another). |
| `setExpanded(values)`, `setValue(values)`, `setChecked(values)` | Replace expansion, selection or checked values; each takes a reason. |
| `value`, `checked`, `checkedState(value)` | Selection, checked values, tri-state of one item. |
| `reveal(value)`, `focus(value = null)` | Expand ancestors and focus; focus the item or the tab stop. |
| `TreeItemData(value, label, children = null, disabled = false, href = null)` | Nested data; `href` is carried but not used by the component. |
| `treeFromPaths(paths: List<String>): List<TreeItemData>` | Build items from paths. |
| `TreeSelectionMode` | `Single`, `Multiple`, `None` |
| `TreeActivation` | `Automatic`, `Manual` |
| `TreeCheckStrategy` | `Leaf`, `Trunk`, `Branch`, `Independent` |
| `TreeCheckedState` | `Unchecked`, `Checked`, `Indeterminate` |
| `TreeExpandedReason` | `ItemPress`, `TriggerPress`, `ListNavigation`, `FindInPage`, `Imperative` (`FindInPage` is never emitted) |
| `TreeCheckedReason` | `ItemPress`, `Imperative` |
| `SelectionReason` (value changes) | `ItemPress`, `ListNavigation`, `SelectAll`, `EscapeKey`, `Lasso`, `Imperative` |

## Accessibility

### Keyboard

| Key | Effect |
|---|---|
| `Tab` | One tab stop on the tree. |
| `ArrowDown` / `ArrowUp` | Next / previous visible item (selects in automatic single mode). |
| `ArrowRight` | Expand a closed branch; on an open one move to its first child; nothing on a leaf. Swapped in RTL. |
| `ArrowLeft` | Collapse an open branch; otherwise go to the parent. Swapped in RTL. |
| `Home` / `End` | First / last visible item. |
| `*` | Expand the sibling branches of the focused item. |
| `Alt`+`ArrowRight` / `Alt`+`ArrowLeft` | Expand / collapse the branch and all its descendants. |
| `Enter` | Select the item and run `onAction`. |
| `Space` | Check the item when `checkable`, else select it. |
| `Shift`+`ArrowDown` / `ArrowUp` | Extend the selection (multiple). |
| `Ctrl`/`Cmd`+`A` | Select all visible items (multiple). |
| Characters | Typeahead on labels. |

Semantics: each label exposes `selected`, `disabled` and the state description `expanded` or `collapsed` for branches; the indicator is a button with the state description `Expanded`/`Collapsed`; On Android a branch label has no such state description: its expand and collapse actions have TalkBack say the state. A checkbox exposes the tri-state toggle state. Focus lives on the label.

## Differences from ui-sdk React

- Items are `TreeItemData` rendered as flat rows with `level`, not nested `TreeItem`/`TreeGroup` parts; `paths` input is the standalone `treeFromPaths` function.
- No `keepMounted` or `hiddenUntilFound`: collapsed rows are simply not composed. `loadChildren` gets no abort signal, the coroutine is cancelled instead. (`docs/GAPS.md`)
- `branch` is derived from `children` (`null` = leaf, empty list = branch without children).
- `FindInPage` exists in `TreeExpandedReason` but nothing emits it.

ui-sdk React reference: https://ui-sdk.dev/docs/react/components/tree
