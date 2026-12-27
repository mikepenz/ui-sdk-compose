---
title: Toggle
description: A two-state (or mixed) pressed button, and ToggleGroup for single or multiple selection with one tab stop.
section: components
group: Forms
order: 90
react: https://ui-sdk.dev/docs/react/components/toggle
---

# Toggle

`Toggle` is a button with a pressed state. `ToggleGroup` makes several toggles share one value (the pressed value, or a set in `MultiToggleGroup`), as a single-choice or multi-choice group with arrow-key navigation and a single tab stop. Toggles and groups also work inside a `Toolbar`, where they join the toolbar's focus order.

## Installation

```kts
implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1")
```

```kotlin
import com.mikepenz.uisdk.components.button.Button
import com.mikepenz.uisdk.components.toggle.Toggle
import com.mikepenz.uisdk.components.toggle.ToggleGroup
import com.mikepenz.uisdk.components.toggle.Orientation
import com.mikepenz.uisdk.components.toggle.ToggleState
import com.mikepenz.uisdk.components.toggle.rememberToggleController
import com.mikepenz.uisdk.components.toggle.rememberToggleGroupController
```

## Composition

```text
Toggle                         slot "toggle"        ToggleScope, content(ToggleState)
└── ToggleIcon                 slot "toggle-icon"   content(ToggleIconState)

ToggleGroup<T>                 slot "toggle-group"  ToggleGroupScope<T>, content(ToggleGroupState<T>)
└── Toggle(value)              slot "toggle"        ToggleScope, content(ToggleState)   (member of ToggleGroupScope)
    └── ToggleIcon             slot "toggle-icon"
```

Inside a group, `Toggle(value, ...)` is a member of `ToggleGroupScope`, not the top-level composable.

## Usage

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#toggle-basic"
```
### Mixed state

`mixed = true` shows the toggle as neither pressed nor unpressed (semantics `ToggleableState.Indeterminate`); `pressed` stays a `Boolean` and `ToggleState.mixed` tells the content. A press on a mixed toggle reports `true`; you own `mixed` and clear it, e.g. in `onPressedChange`.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#toggle-mixed"
```
### Disabled

A disabled toggle leaves the tab order unless `focusableWhenDisabled` is set; it never presses.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#toggle-disabled"
```
### Icon

`ToggleIcon(mirror = true)` flips horizontally in right-to-left layouts (for directional icons only). Its content receives `ToggleIconState(mirror)`.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#toggle-icon"
```
### Controller

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#toggle-controller"
```
### Toggle group: single choice

`ToggleGroup` holds one value (`T?`): pressing a toggle unpresses the others; pressing the pressed toggle deselects it unless `deselectable = false`. Arrows move focus only and Space/Enter press (below).

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#toggle-group-single"
```
### Toggle group: multiple choice

`MultiToggleGroup` presses several; its value is a `Set<T>`.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#toggle-group-multiple"
```
### Orientation, looping, disabled items

`orientation = Vertical` swaps the arrow axis to Up/Down; `loop = false` stops at the ends. Disabled toggles stay reachable by arrows and ignore presses.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#toggle-group-vertical"
```
### Item callback and cancel

An item's `onPressedChange` runs before the group's `onValueChange`; canceling it cancels the group change. `details.reason` is `ItemPress` for the group.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#toggle-group-cancel"
```
### Group controller

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#toggle-group-controller"
```

### In a Field

A `ToggleGroup` inside a [Field](/components/field) takes its label, description and disabled state; a standalone `Toggle` is named by the field and pressing the label toggles it. Toggles are not form values. Both controllers take a reason: `setPressed(true, ToggleReason.Press)`.

## Own elements

Every part takes `render`, which draws its element with your own composable: put the given `modifier` on exactly one element and call `content` inside it (`PartRender<S>`, where `S` is the state the part's `content` gets). That element is then this part of this instance: slot, role, state, keys, press and focus come with the `modifier`, so give it no click or focus of its own. The part's `modifier` parameter, and marks in it such as `agentSecret()`, stay on a node around your element. A part of your own is a composable on the part's scope, which has the controller API as `api`.

## Styling

| Slot (`uiSlot`) | Part | State |
|---|---|---|
| `toggle` | `Toggle` | `ToggleState` |
| `toggle-icon` | `ToggleIcon` | `ToggleIconState` |
| `toggle-group` | `ToggleGroup` root (a `Row`, or a `Column` when vertical) | `ToggleGroupState<T>` |

`ToggleState`: `pressed`, `mixed`, `disabled`, `interaction` (`InteractionState`: `hovered`, `pressed`, `focused`, `focusVisible`, `selected`, `disabled`, `dragging`, `pressOffset`), `orientation` (`null` outside a group), `hasIcon`. `ToggleGroupState`: `value`, `multiple`, `disabled`, `orientation`, `hasIcons`.

## API Reference

### `Toggle` (standalone)

| Parameter | Type | Default | Description |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | |
| `pressed` | `Boolean?` | `null` | Non-null makes it controlled. |
| `defaultPressed` | `Boolean` | `false` | |
| `mixed` | `Boolean` | `false` | Shows the indeterminate state; a press reports `true`. The caller clears it. |
| `onPressedChange` | `((Boolean, ChangeDetails<ToggleReason>) -> Unit)?` | `null` | Called first, cancelable; the Boolean is "pressed". |
| `disabled` | `Boolean` | `false` | |
| `focusableWhenDisabled` | `Boolean` | `false` | |
| `controller` | `Controller<ToggleApi>?` | `null` | |
| `content` | `@Composable ToggleScope.(ToggleState) -> Unit` | required | |

`ToggleScope.ToggleIcon(modifier = Modifier, mirror: Boolean = false, content: @Composable (ToggleIconState) -> Unit)`.

### `ToggleGroup<T : Any>` and `MultiToggleGroup<T : Any>`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | |
| `value` | `Controlled<T?>?`, `MultiToggleGroup`: `Set<T>?` | `null` | Non-null makes it controlled; `Controlled(null)` presses nothing. |
| `defaultValue` | `T?`, `MultiToggleGroup`: `Set<T>` | `null` / `emptySet()` | |
| `onValueChange` | `((T?, ChangeDetails<ToggleGroupReason>) -> Unit)?`, `MultiToggleGroup`: `((Set<T>, …) -> Unit)?` | `null` | |
| `deselectable` | `Boolean` | `true` | With `false` the pressed toggle cannot be unpressed (`ToggleGroup` only). |
| `disabled` | `Boolean` | `false` | |
| `orientation` | `Orientation` | `Horizontal` | |
| `loop` | `Boolean` | `true` | Arrows and Home/End wrap. |
| `controller` | `Controller<ToggleGroupApi<T>>?` | `null` | |
| `content` | `@Composable ToggleGroupScope<T>.(ToggleGroupState<T>) -> Unit` | required | |

`ToggleGroupScope<T>.Toggle(value: T, modifier = Modifier, disabled: Boolean = false, onPressedChange: ((Boolean, ChangeDetails<ToggleReason>) -> Unit)? = null, content: @Composable ToggleScope.(ToggleState) -> Unit)`.

### Reasons and enums

| Type | Values |
|---|---|
| `ToggleReason` | `Press`, `Imperative` |
| `ToggleGroupReason` | `ItemPress`, `Imperative` |
| `Orientation` | `Horizontal`, `Vertical` |

`ToggleIconState(mirror: Boolean)`.

### Controllers

| `ToggleApi` | Description |
|---|---|
| `isPressed: Boolean` | |
| `setPressed(pressed: Boolean): Boolean` | Like a user press, reason `Imperative`; disabled toggles return `false`. |
| `toggle(): Boolean` | Flips like a user press. |
| `focus()` | |

| `ToggleGroupApi<T>` | Description |
|---|---|
| `value: Set<T>` | Pressed values. |
| `setValue(value: Set<T>): Boolean` | Only the first counts in a single `ToggleGroup`; `false` when the group is disabled or the change canceled. |
| `isPressed(value: T): Boolean` | |
| `toggle(value: T): Boolean` | Presses/unpresses; disabled toggles and `deselectable = false` refuse. |
| `focus(value: T? = null)` | Focuses the toggle of `value`, or the tab stop. |

## Accessibility

Each toggle has role `Button` and a toggleable state (`On`, `Off`, `Indeterminate`), `disabled` is exposed. The group is **one tab stop**: Tab enters on the first enabled pressed toggle (otherwise the first enabled one) and re-enters on the last focused one.

### Keyboard

| Key | Effect |
|---|---|
| `Enter` / `Space` | Press the focused toggle. |
| `Right` / `Left` | Move focus in a horizontal group (swapped in RTL); only moves focus, never presses. |
| `Down` / `Up` | The same in a vertical group. |
| `Home` / `End` | Move focus to the first/last toggle; do not press. |
| `Tab` | Leaves the group. |

A standalone disabled toggle is skipped by Tab unless `focusableWhenDisabled`; in a group, disabled toggles stay reachable by arrows.

## Differences from ui-sdk React

- One implementation covers toggle and group: `ToggleGroup<T : Any>` is generic over the value type; the group's toggle is `ToggleGroupScope.Toggle(value, ...)`, not a top-level composable with a `value` prop.
- The mixed state is the separate `mixed` flag (not `pressed: "mixed"`); `pressed` and the callback are Boolean.
- `details.reason` of a standalone toggle is `Press`/`Imperative`; the group's reasons are `ItemPress`/`Imperative`.
- `onPressedChange` of a toggle inside a group is part of the group change chain (cancel cancels the group change).

ui-sdk React reference: https://ui-sdk.dev/docs/react/components/toggle
