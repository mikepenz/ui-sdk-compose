---
title: Stepper
description: A sequence of steps with one current step, a roving tab stop, linear or free navigation and optional panels.
section: components
group: Navigation
order: 40
react: https://ui-sdk.dev/docs/react/components/stepper
---

# Stepper

Use a Stepper for multi-step flows: checkout, onboarding, a wizard. It tracks the current step, which steps can be reached (in order, or freely), and renders previous/next buttons and a panel per step.
All parts are unstyled boxes: you draw indicators, separators and titles from the per-step state.

## Installation

```kts
// build.gradle.kts, commonMain.dependencies
implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1")
```

```kotlin
import androidx.compose.foundation.gestures.Orientation
import com.mikepenz.uisdk.components.stepper.Stepper
import com.mikepenz.uisdk.components.stepper.StepperReason
import com.mikepenz.uisdk.components.common.StepStatus
import com.mikepenz.uisdk.components.stepper.rememberStepperController
```

## Composition

```text
Stepper                          Stepper(value, onValueChange, orientation, linear, loop) { state -> }    slot stepper
├── StepperList                  StepperScope.StepperList { }                                               slot stepper-list
│   └── StepperItem              StepperScope.StepperItem(value, completed, disabled) { item -> }           slot stepper-item
│       ├── StepperTrigger       StepperItemScope.StepperTrigger { }                                        slot stepper-trigger
│       │   ├── StepperIndicator StepperItemScope.StepperIndicator { }                                      slot stepper-indicator
│       │   ├── StepperTitle     StepperItemScope.StepperTitle { }                                          slot stepper-title
│       │   └── StepperDescription StepperItemScope.StepperDescription { }                                  slot stepper-description
│       └── StepperSeparator     StepperItemScope.StepperSeparator { }                                      slot stepper-separator
├── StepperPanel                 StepperScope.StepperPanel(value, keepMounted) { }                          slot stepper-panel
├── StepperPrevious              StepperScope.StepperPrevious { }                                           slot stepper-previous
└── StepperNext                  StepperScope.StepperNext { }                                               slot stepper-next
```

Steps are identified by a `String` `value` (the order of composition is their order). **The root and `StepperList` are `Box`es**: wrap the parts in a `Column`/`Row` yourself,
otherwise they overlap. A step is current when it is the stored value; with no valid value the first enabled step is current (and `onValueChange` is not called for that default).

## Usage

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#stepper-basic"
```

The trigger is the focus target (one tab stop for the whole stepper, on the current step). `item.status` is `Complete` for steps before the current one (and for later steps marked `completed`),
`Current`, or `Upcoming`. `StepperNext`/`StepperPrevious` move to the next/previous *reachable* step and are disabled when there is none (`state.hasNext` / `state.hasPrevious`). Press a trigger
with the mouse, Enter or Space to make it current.

### Linear navigation

With `linear = true` (the default) only the previous steps and the next step are reachable; later steps are exposed as disabled. Mark a step `completed` and the steps up to it become reachable.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#stepper-linear"
```

### Free navigation and disabled steps

`linear = false` makes every enabled step reachable. A `disabled` step is never reachable (pointer, keyboard, next/previous or controller); next/previous skip it.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#stepper-free"
```

### Controlled value

`value`/`defaultValue` hold the current step's value (`value = Controlled(step)`; `Controlled(null)` shows the first step). `onValueChange(value, details)` runs first with a `StepperReason`; `details.cancel()` refuses the change.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#stepper-controlled"
```

### Vertical

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#stepper-vertical"
```

### Controller

`setValue`, `next`, `previous` return `false` when the move is refused (unreachable, disabled, unknown value, no next/previous). Reason is `Imperative`.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#stepper-controller"
```

### Panels

A panel is composed only while its step is current. With `keepMounted = true` it stays composed while another step is current, but takes no space and is hidden from assistive technology.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#stepper-keep-mounted"
```

> A removed current step moves to its neighbour with reason `ItemRemoved`.

## Own elements

Every part takes `render`, which draws its element with your own composable: put the given `modifier` on exactly one element and call `content` inside it (`PartRender<S>`, where `S` is the state the part's `content` gets). That element is then this part of this instance: slot, role, state, keys, press and focus come with the `modifier`, so give it no click or focus of its own. The part's `modifier` parameter, and marks in it such as `agentSecret()`, stay on a node around your element. A part of your own is a composable on the part's scope, which has the controller API as `api`.

## Styling

| Slot | Part | What to read |
|---|---|---|
| `stepper` | root | `StepperState` |
| `stepper-list` | `StepperList` | — |
| `stepper-item` | `StepperItem` | `StepperItemState` |
| `stepper-trigger` | `StepperTrigger` | `StepperItemState` incl. `interaction` (focus ring, hover) |
| `stepper-indicator`, `stepper-title`, `stepper-description` | parts | `StepperItemState` |
| `stepper-separator` | `StepperSeparator` | `StepperItemState`; hidden from assistive technology |
| `stepper-panel` | `StepperPanel` | `StepperState` |
| `stepper-previous`, `stepper-next` | navigation | `StepperState` |

### StepperState / StepperItemState

| Class | Fields |
|---|---|
| `StepperState` | `value: String?` (the current step), `orientation: Orientation`, `hasNext: Boolean`, `hasPrevious: Boolean` |
| `StepperItemState` | `value: String`, `status: StepStatus`, `disabled: Boolean`, `reachable: Boolean` (pressing would make it current), `orientation: Orientation`, `interaction: InteractionState?` (set on the trigger only) |

## API Reference

### Stepper

| Parameter | Type | Default | Description |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | Root (slot `stepper`). |
| `value` | `Controlled<String?>?` | `null` | Current step; `null` = uncontrolled. |
| `defaultValue` | `String?` | `null` | Initial step; default is the first enabled step. |
| `onValueChange` | `((String?, ChangeDetails<StepperReason>) -> Unit)?` | `null` | Called first; `cancel()` refuses. |
| `orientation` | `Orientation` | `Horizontal` | Which arrow keys move focus. |
| `linear` | `Boolean` | `true` | Only neighbours (and completed runs) are reachable. |
| `loop` | `Boolean` | `true` | Arrow focus wraps. |
| `controller` | `Controller<StepperApi>?` | `null` | From `rememberStepperController()`. |
| `content` | `@Composable StepperScope.(StepperState) -> Unit` | required | The parts. |

### Parts

| Part | Parameters |
|---|---|
| `StepperList` | `modifier`, `content: @Composable StepperScope.() -> Unit` |
| `StepperItem` | `value: String`, `modifier`, `completed: Boolean = false`, `disabled: Boolean = false`, `content: @Composable StepperItemScope.(StepperItemState) -> Unit` |
| `StepperTrigger` | `modifier`, `content: @Composable (StepperItemState) -> Unit` (button, `selected`, state description `"current step"` / `"completed"` / `"upcoming"`, disabled when unreachable) |
| `StepperIndicator`, `StepperTitle`, `StepperDescription` | `modifier`, `content: @Composable (StepperItemState) -> Unit` |
| `StepperSeparator` | `modifier`, `content: @Composable (StepperItemState) -> Unit = {}` |
| `StepperPanel` | `value: String`, `modifier`, `keepMounted: Boolean = false`, `content: @Composable (StepperState) -> Unit` |
| `StepperPrevious`, `StepperNext` | `modifier`, `focusableWhenDisabled: Boolean = true`, `content: @Composable (StepperState) -> Unit` (button; disabled when there is no target, and still in the tab order) |

### StepperApi, enums

| Member | Description |
|---|---|
| `value: String?` | Current step. |
| `setValue(value): Boolean`, `next(): Boolean`, `previous(): Boolean` | Moves (reason `Imperative` unless one is passed); `false` when refused. |
| `focus()` | Focuses the tab-stop step. |
| `StepperReason` | `ItemPress`, `NextPress`, `PreviousPress`, `ItemRemoved`, `Imperative` |
| `StepStatus` | `Complete`, `Current`, `Upcoming` |

## Accessibility

Triggers are buttons with `selected` for the current step and a state description (`"current step"`, `"completed"`, `"upcoming"`); an unreachable step is exposed as disabled but stays focusable
unless it is `disabled`. Previous/Next are buttons; when unavailable they report disabled and stay focusable. The separator and (hidden) kept panels are removed from the accessibility tree. There is no list/`aria-current` role: the structure is expressed through the
button states above.

### Keyboard

| Key | Effect |
|---|---|
| `Tab` | One tab stop: enters on the current step. |
| `ArrowRight` / `ArrowLeft` | Horizontal stepper: next/previous trigger (focus only). |
| `ArrowDown` / `ArrowUp` | Vertical stepper. |
| `Home` / `End` | First / last step. |
| `Enter` (on key down), `Space` (on key up) | Make the focused step current if reachable. |

`loop` wraps arrow focus; the wrong axis does nothing; Left and Right swap in a right-to-left layout.

## Differences from ui-sdk React

- Steps are `String` values; no generic `T`. `StepperItemState.disabled` is only the step's own flag (React's includes "out of reach"): use `reachable`.
- No list/listitem structure, `aria-labelledby`/`describedby` wiring or `aria-current="step"`; no `data-*` attributes; no `debug`.
- The root, list and parts are plain `Box`es (no `ol`/`li`): you choose the layout.
- Controller is `Controller<StepperApi>` (`controller.call { it.next() }`).
- A compose trigger is named by the `text` of `StepperTitle` and `StepperDescription`.

ui-sdk React reference: https://ui-sdk.dev/docs/react/components/stepper
