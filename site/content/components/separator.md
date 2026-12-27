---
title: Separator
description: Divide groups of content with a horizontal or vertical line.
section: components
group: Data display
order: 23
react: https://ui-sdk.dev/docs/react/components/separator
---

# Separator

Use a Separator between groups of content that a reader should take as separate, like a profile's header and its bio. It is a plain box that carries the
divider semantics; you give it a size and a color. It is never focusable.

## Installation

```kts
// build.gradle.kts, commonMain.dependencies
implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1")
```

```kotlin
import androidx.compose.foundation.gestures.Orientation
import com.mikepenz.uisdk.components.separator.Separator
import com.mikepenz.uisdk.components.separator.SeparatorState
```

## Composition

```text
Separator      Separator(modifier, orientation, decorative) { state -> ... }      slot separator
```

A single part, no scope. The optional `content` receives a [`SeparatorState`](#separatorstate) (default: empty).

## Usage

The line itself is whatever you draw: size it with the modifier (here a 1dp-high, full-width line).

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#separator-basic"
```

### Vertical

`orientation = Orientation.Vertical` divides items in a row. The separator does not stretch by itself: give it `fillMaxHeight()` (it then takes the row's height) and a width.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#separator-vertical"
```

### Decorative

A `decorative` separator is hidden from assistive technology (the ARIA `role="none"` case): its semantics are cleared, so no orientation is announced. Use it
only when the surrounding content already conveys the division.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#separator-decorative"
```

### Drawing in content

`content` receives the state, so you can draw the line inside the box instead of painting the modifier.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#separator-state"
```

## Own elements

Every part takes `render`, which draws its element with your own composable: put the given `modifier` on exactly one element and call `content` inside it (`PartRender<S>`, where `S` is the state the part's `content` gets). That element is then this part of this instance: slot, role, state, keys, press and focus come with the `modifier`, so give it no click or focus of its own. The part's `modifier` parameter, and marks in it such as `agentSecret()`, stay on a node around your element.

## Styling

| Slot | Part | What to read |
|---|---|---|
| `separator` | root | `SeparatorState` in `content`; size and color via `modifier` |

### SeparatorState

| Field | Type | Meaning |
|---|---|---|
| `orientation` | `Orientation` | `Horizontal` or `Vertical` (`androidx.compose.foundation.gestures.Orientation`). |
| `decorative` | `Boolean` | Whether the separator is hidden from assistive technology. |

## API Reference

### Separator

| Parameter | Type | Default | Description |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | Size, background, padding. Applied to the box. |
| `orientation` | `Orientation` | `Orientation.Horizontal` | Which way the line runs; exposed as the state description. |
| `decorative` | `Boolean` | `false` | Hide from assistive technology. |
| `content` | `@Composable (SeparatorState) -> Unit` | `{}` | Optional drawing inside the box. |

There is no change callback, controller or `Reason` enum.

## Accessibility

Compose has no `separator` role. A non-decorative separator exposes `stateDescription` `"horizontal"` or `"vertical"`; a decorative one calls
`clearAndSetSemantics`, which drops all semantics of the box (only the ui-sdk slot marker stays). A separator never takes focus, so Tab moves past it.

### Keyboard

None: a separator is not focusable.

## Differences from ui-sdk React

- No `role="separator"`/`aria-orientation`: the orientation is a state description string, and a decorative separator clears the semantics instead of setting `role="none"`.
- No default line: the box has no intrinsic size or thickness (React relies on CSS); size it with the modifier.
- No `debug`, `data-orientation` or `asChild`.

ui-sdk React reference: https://ui-sdk.dev/docs/react/components/separator
