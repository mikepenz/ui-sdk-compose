---
title: Collapsible
description: A trigger that shows or hides a panel.
section: components
group: Layout and feedback
order: 50
react: https://ui-sdk.dev/docs/react/components/collapsible
---

# Collapsible

Use a Collapsible for one section of content that can be expanded or collapsed ("Show details"). For several related sections that open and close together, use [Accordion](/components/accordion).
It owns the open state, the trigger semantics and the focus return when the panel closes.

## Installation

```kts
// build.gradle.kts, commonMain.dependencies
implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1")
```

```kotlin
import com.mikepenz.uisdk.components.collapsible.Collapsible
import com.mikepenz.uisdk.components.collapsible.CollapsibleReason
import com.mikepenz.uisdk.components.collapsible.rememberCollapsibleController
```

## Composition

```text
Collapsible             Collapsible(open, onOpenChange, ...) { state -> }                slot collapsible
├── CollapsibleTrigger  CollapsibleScope.CollapsibleTrigger(disabled) { state -> }        slot collapsible-trigger
└── CollapsiblePanel    CollapsibleScope.CollapsiblePanel(keepMounted) { state -> }       slot collapsible-panel
```

The root is a `Box`: put the trigger and the panel in a `Column`, otherwise they overlap. The panel is composed only while open.

## Usage

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#collapsible-basic"
```

Click, Enter or Space on the trigger toggles it. The trigger is `Role.Button` with the state description `"Expanded"` / `"Collapsed"`. `onOpenChange(open, details)` runs first (reason
`TriggerPress`) and may `cancel()`.

### Controlled

Pass `open` to control it. `onOpenChangeComplete(open)` fires after a change was applied (not on mount); for a close, only once an `animated` panel called `completeTransition()`.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#collapsible-controlled"
```

### Disabled

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#collapsible-disabled"
```

`CollapsibleTrigger(disabled = true)` disables a single trigger; `Collapsible(disabled = true)` disables the whole component. A disabled trigger stays in the tab order and reports disabled; `focusableWhenDisabled = false` takes it out.

### Focus return

Closing the panel while focus is inside it moves focus to the trigger.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#collapsible-focus"
```

### Keep mounted

With `keepMounted = true` the panel stays composed while closed, so its state survives; it does **not** hide itself or leave the layout: read `state.open` and draw nothing (as below), or size it to zero.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#collapsible-keep-mounted"
```

### Controller

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#collapsible-controller"
```

## Own elements

Every part takes `render`, which draws its element with your own composable: put the given `modifier` on exactly one element and call `content` inside it (`PartRender<S>`, where `S` is the state the part's `content` gets). That element is then this part of this instance: slot, role, state, keys, press and focus come with the `modifier`, so give it no click or focus of its own. The part's `modifier` parameter, and marks in it such as `agentSecret()`, stay on a node around your element. A part of your own is a composable on the part's scope, which has the controller API as `api`.

## Styling

| Slot | Part | What to read |
|---|---|---|
| `collapsible` | root | `CollapsibleState` |
| `collapsible-trigger` | `CollapsibleTrigger` | `CollapsibleState` incl. `interaction` |
| `collapsible-panel` | `CollapsiblePanel` | `CollapsibleState` |

| `CollapsibleState` field | Type | Meaning |
|---|---|---|
| `open` | `Boolean` | The panel is open. |
| `closed` | `Boolean` | Computed: `!open`. |
| `disabled` | `Boolean` | The component or the trigger is disabled. |
| `interaction` | `InteractionState?` | Set on the trigger only. |

There is no animation state: animate size/alpha yourself from `state.open` (the panel leaves the composition when closed unless `keepMounted`).

## API Reference

### Collapsible

| Parameter | Type | Default | Description |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | Root (slot `collapsible`). |
| `open` | `Boolean?` | `null` | Controls the state. |
| `defaultOpen` | `Boolean` | `false` | Initial state when uncontrolled. |
| `onOpenChange` | `((Boolean, ChangeDetails<CollapsibleReason>) -> Unit)?` | `null` | Called first; `cancel()` refuses. |
| `onOpenChangeComplete` | `((Boolean) -> Unit)?` | `null` | After a change was applied. |
| `disabled` | `Boolean` | `false` | Disables the trigger. |
| `controller` | `Controller<CollapsibleApi>?` | `null` | From `rememberCollapsibleController()`. |
| `content` | `@Composable CollapsibleScope.(CollapsibleState) -> Unit` | required | The parts. |

### Parts

| Part | Parameters |
|---|---|
| `CollapsibleTrigger` | `modifier`, `disabled: Boolean = false`, `focusableWhenDisabled: Boolean = true`, `content: @Composable (CollapsibleState) -> Unit` |
| `CollapsiblePanel` | `modifier`, `keepMounted: Boolean = false`, `content: @Composable (CollapsibleState) -> Unit` |

### CollapsibleApi, reasons

| Member | Description |
|---|---|
| `isOpen: Boolean` | Whether the panel is open. |
| `setOpen(open): Boolean`, `open()`, `close()`, `toggle()` | Change it (reason `Imperative` unless one is passed); `false` when canceled or unchanged. |
| `focus()` | Focus the trigger. |
| `CollapsibleReason` | `TriggerPress`, `FindInPage` (never emitted), `Imperative` |

## Accessibility

The trigger is `Role.Button` with the state description `"Expanded"` or `"Collapsed"` and is exposed as disabled when disabled. The panel adds no semantics.

### Keyboard

| Key | Effect |
|---|---|
| `Tab` | Reaches the trigger, then the focusable content of an open panel. |
| `Enter` (key down), `Space` (key up) | Toggle the panel. |

Closing the panel while focus is inside returns focus to the trigger.

## Differences from ui-sdk React

- `hiddenUntilFound` is not offered; `keepMounted` keeps the panel composed but does not hide it (React hides it): hide it from `state.open`.
- No `data-open`/`data-closed`, `data-starting-style`/`data-ending-style` or `--collapsible-panel-height` (no animation hooks).
- The controller is `Controller<CollapsibleApi>`; the root is a `Box` (no element), so stack the parts yourself.

ui-sdk React reference: https://ui-sdk.dev/docs/react/components/collapsible
