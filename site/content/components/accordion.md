---
title: Accordion
description: A stack of items whose panels open and close, one or several at a time, with an optional always-one-open rule.
section: components
group: Layout and feedback
order: 51
react: https://ui-sdk.dev/docs/react/components/accordion
---

# Accordion

Use an Accordion for a list of sections where each can be expanded (an FAQ, a settings list). In `Accordion`, opening an item closes the others; `MultiAccordion` lets several stay open.
The value is the list of open item values; items are generic over their value type `T`.

## Installation

```kts
// build.gradle.kts, commonMain.dependencies
implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1")
```

```kotlin
import com.mikepenz.uisdk.components.accordion.Accordion
import com.mikepenz.uisdk.components.accordion.MultiAccordion
import com.mikepenz.uisdk.components.accordion.AccordionReason
import com.mikepenz.uisdk.components.accordion.rememberAccordionController
```

## Composition

```text
Accordion                 Accordion<T>(value, onValueChange, collapsible, ...) { state -> }               slot accordion
                          MultiAccordion<T>(value: Set<T>?, onValueChange, ...) { state -> }
└── AccordionItem         AccordionScope.AccordionItem(value, disabled) { item -> }                        slot accordion-item
    ├── AccordionHeader   AccordionItemScope<T>.AccordionHeader { }                                           slot accordion-header
    │   └── AccordionTrigger  AccordionItemScope<T>.AccordionTrigger(disabled) { }                            slot accordion-trigger
    └── AccordionPanel    AccordionItemScope<T>.AccordionPanel(keepMounted) { }                               slot accordion-panel
```

The root and each item are `Column`s. The header only marks the trigger as a heading for accessibility (`heading()`); the trigger is a separate tab stop for each item.

## Usage

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#accordion-basic"
```

Tab visits every trigger (disabled ones too); Enter and Space toggle; arrows, Home and End do nothing. The trigger is `Role.Button` with expand/collapse actions and the state description `"expanded"` / `"collapsed"`. On Android there is no such state description: the expand and collapse actions have TalkBack say the state.
`onValueChange` receives the open values in document order with a reason (`TriggerPress`, `Imperative`).

### Multiple and disabled items

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#accordion-multiple"
```

`state.value` (the open values) is available to the root content. A disabled item (`AccordionItem(disabled = true)`) cannot be toggled by the user but its trigger stays focusable; `Accordion(disabled = true)` disables all items.

### Always one open

With `collapsible = false` (single mode) the open item cannot be closed: its trigger is exposed as disabled and pressing it does nothing.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#accordion-not-collapsible"
```

### Controlled and cancelable

`value` controls what is open: `Controlled(item)` in `Accordion` (`Controlled(null)` closes all), a `Set` in `MultiAccordion`; `null` is uncontrolled. Every item that would open or close hears `onOpenChange` first (a closing sibling too, and for controller writes), then the accordion's `onValueChange`; `cancel()` in either refuses the change.
`onOpenChangeComplete` of an item runs after the panel opened/closed (not for an item that starts open); for a close, only once an `animated` panel called `completeTransition()`.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#accordion-controlled"
```

### Keep mounted

`keepMounted` (accordion-wide, or per `AccordionPanel`) keeps closed panels composed: zero size, hidden from accessibility, and what their content
`remember`s survives closing and reopening.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#accordion-keep-mounted"
```

### Controller

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#accordion-controller"
```

`openAll` and `closeAll` are on `MultiAccordionApi`; `closeAll` leaves disabled items as they are. Each method returns `false` when nothing changed, when refused (disabled accordion/item, the one item that must stay open) or canceled.

## Own elements

Every part takes `render`, which draws its element with your own composable: put the given `modifier` on exactly one element and call `content` inside it (`PartRender<S>`, where `S` is the state the part's `content` gets). That element is then this part of this instance: slot, role, state, keys, press and focus come with the `modifier`, so give it no click or focus of its own. The part's `modifier` parameter, and marks in it such as `agentSecret()`, stay on a node around your element. A part of your own is a composable on the part's scope, which has the controller API as `api`.

## Styling

| Slot | Part | What to read |
|---|---|---|
| `accordion` | root | `AccordionState` |
| `accordion-item` | `AccordionItem` | `AccordionItemState` |
| `accordion-header` | `AccordionHeader` | `AccordionItemState` |
| `accordion-trigger` | `AccordionTrigger` | `AccordionItemState` (`disabled` includes "must stay open") |
| `accordion-panel` | `AccordionPanel` | `AccordionItemState` |

| State class | Fields |
|---|---|
| `AccordionState<T>` | `value: T?` (the open item), `disabled` |
| `MultiAccordionState<T>` | `value: Set<T>` (open items), `disabled` |
| `AccordionItemState` | `open`, `disabled`, `index` (`-1` until the item is placed), `interaction: InteractionState` |

## API Reference

### Accordion

| Parameter | Type | Default | Description |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | Root (slot `accordion`). |
| `value` | `Controlled<T?>?` | `null` | The open item; controls the accordion. |
| `defaultValue` | `T?` | `null` | Initially open item. |
| `onValueChange` | `((T?, ChangeDetails<AccordionReason>) -> Unit)?` | `null` | After the item's `onOpenChange`; `cancel()` refuses. |
| `collapsible` | `Boolean` | `true` | Whether the open item can be closed. |
| `disabled` | `Boolean` | `false` | Blocks all items (triggers stay focusable). |
| `keepMounted` | `Boolean` | `false` | Keep closed panels composed. |
| `controller` | `Controller<AccordionApi<T>>?` | `null` | From `rememberAccordionController<T>()`. |
| `content` | `@Composable AccordionScope<T>.(AccordionState<T>) -> Unit` | required | The items. |

### MultiAccordion

As `Accordion` without `collapsible`: `value: Set<T>?`, `defaultValue: Set<T> = emptySet()`, `onValueChange: ((Set<T>, ChangeDetails<AccordionReason>) -> Unit)?`, `controller: Controller<MultiAccordionApi<T>>?` (from `rememberMultiAccordionController<T>()`), `content` with a `MultiAccordionState<T>`.

### Parts

| Part | Parameters |
|---|---|
| `AccordionItem` | `value: T`, `modifier`, `disabled = false`, `onOpenChange: ((Boolean, ChangeDetails<AccordionReason>) -> Unit)? = null`, `onOpenChangeComplete: ((Boolean) -> Unit)? = null`, `content: @Composable AccordionItemScope<T>.(AccordionItemState) -> Unit` |
| `AccordionHeader` | `modifier`, `content: @Composable (AccordionItemState) -> Unit` |
| `AccordionTrigger` | `modifier`, `disabled = false`, `content: @Composable (AccordionItemState) -> Unit` |
| `AccordionPanel` | `modifier`, `keepMounted: Boolean? = null` (default: the accordion's), `content: @Composable (AccordionItemState) -> Unit` |

### Controllers, enums

| Member | Description |
|---|---|
| `AccordionApi.value: T?`, `setValue(T?, reason)` | The open item. |
| `MultiAccordionApi.value: Set<T>`, `setValue(Set<T>, reason)` | The open items. |
| `isOpen(value)`, `open(value, reason)`, `close(value, reason)`, `toggle(value, reason)` | Both, per item; in `Accordion`, opening closes the others. |
| `openAll(reason)`, `closeAll(reason)` | `MultiAccordionApi`: open every enabled item / close every item that may close. |
| `focus(value: T? = null)` | Focus the trigger of an item (default: the first). |
| `AccordionReason` | `TriggerPress`, `FindInPage` (never emitted), `Imperative` |

## Accessibility

The header is exposed as a heading; the trigger is `Role.Button` with `"expanded"` / `"collapsed"`, disabled when blocked, and offers expand/collapse semantics actions. A disabled or must-stay-open
trigger is exposed as disabled. Closing a panel that holds focus returns focus to its trigger. Kept-mounted closed panels are hidden from accessibility.

### Keyboard

| Key | Effect |
|---|---|
| `Tab` / `Shift+Tab` | Visit every trigger (including disabled ones), then panel content. |
| `Enter`, `Space` (both on key down; not with Ctrl, Cmd or Alt held) | Toggle the focused item. |

Arrow keys, Home and End do nothing (the WAI-ARIA accordion pattern leaves them optional).

## Differences from ui-sdk React

- `hiddenUntilFound` / find-in-page is not offered (`FindInPage` is never emitted); no `data-*` attributes, `--accordion-panel-height/width` or starting/ending-style flags (no animation hooks).
- No `h3` heading element: `AccordionHeader` sets the heading semantics only. The items are `Column`s.
- `Accordion<T>` is generic over any non-null `T` (React: strings); the controller is `Controller<AccordionApi<T>>`.
- `AccordionItem` has no explicit `keepMounted` (use `AccordionPanel(keepMounted = ...)`).

ui-sdk React reference: https://ui-sdk.dev/docs/react/components/accordion
