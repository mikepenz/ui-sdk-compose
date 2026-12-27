---
title: Button
description: An unstyled button whose press handler may suspend, keeping the button pending until it returns.
section: components
group: Forms
order: 10
react: https://ui-sdk.dev/docs/react/components/button
---

# Button

`Button` is a single unstyled part. It draws nothing: you give it content and style it from the `ButtonState` it passes to that content. Its `onClick` is a `suspend` function, so the button knows when an action is running: while the handler is suspended the button is *pending* (presses are ignored, focus stays, semantics say "Busy"), and an exception thrown by the handler becomes `ButtonState.error`.

## Installation

```kts
// build.gradle.kts of your Kotlin Multiplatform module
implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1")
```

```kotlin
import com.mikepenz.uisdk.components.button.Button
import com.mikepenz.uisdk.components.button.ButtonPress
import com.mikepenz.uisdk.components.button.ButtonState
import com.mikepenz.uisdk.compose.platform.AnnouncerHost
import com.mikepenz.uisdk.core.change.ChangeSource
```

## Composition

```text
Button                      slot "button"   content(ButtonState)
```

There is one composable and no part scope: `Button(onClick, modifier, ..., content)`.

## Usage

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#button-basic"
```
Enter (on key down), Space (on key up) and a pointer click all press the button.

### Where the press came from

`onClick` receives a `ButtonPress` whose `source` is a `ChangeSource`: `Keyboard` for Enter/Space, `Mouse` (`Touch`, `Pen`) for pointers and `Virtual` for the semantics click action an accessibility service performs.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#button-source"
```
### Pending

The handler is a `suspend` lambda. The button stays pending until it returns; presses during that time are ignored and `state.pending` is `true`, so the content can show a progress state.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#button-pending"
```
### Errors

An exception thrown by the handler (except `CancellationException`, which is rethrown) is kept in `state.error` until the next press clears it.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#button-error"
```
### Disabled

`disabled` blocks presses and focus. With `focusableWhenDisabled` the button stays in the focus order (so a screen-reader user can find it) but presses still do nothing.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#button-disabled"
```
### Announcing a long wait

If the button is pending for longer than `pendingAnnouncementDelay` (default 1 second), `pendingAnnouncement` (default `ScreenReaderStrings.loading`) is announced politely through the nearest `Announcer`. Provide one with `AnnouncerHost` (an empty text silences the announcement; without an `AnnouncerHost` nothing is announced).

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#button-announce"
```

### Submit and reset

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsP3Test.kt#p3-form-basic"
```

## Own elements

Every part takes `render`, which draws its element with your own composable: put the given `modifier` on exactly one element and call `content` inside it (`PartRender<S>`, where `S` is the state the part's `content` gets). That element is then this part of this instance: slot, role, state, keys, press and focus come with the `modifier`, so give it no click or focus of its own. The part's `modifier` parameter, and marks in it such as `agentSecret()`, stay on a node around your element.

## Styling

| Slot (`uiSlot`) | Part | State passed to `content` |
|---|---|---|
| `button` | the button | `ButtonState` |

`ButtonState` fields to style against: `disabled`, `pending`, `error` and `interaction` (`InteractionState`: `hovered`, `pressed`, `focused`, `focusVisible`, `selected`, `disabled`, `dragging`, `pressOffset`). Size, background, border, ripple and the focus ring are yours: pass them with the `modifier` (it is applied to the root `Box`, before the press handling) or draw them inside `content`.

## API Reference

### `Button`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `onClick` | `(suspend (ButtonPress) -> Unit)?` | required | Press handler. `null` makes a button that does nothing. The button is pending until it returns. |
| `modifier` | `Modifier` | `Modifier` | Applied to the root. |
| `disabled` | `Boolean` | `false` | Blocks presses and focus. |
| `focusableWhenDisabled` | `Boolean` | `false` | Keeps a disabled button focusable; presses still do nothing. |
| `pendingAnnouncement` | `String?` | `null` (`ScreenReaderStrings.loading`) | Announced (polite) after `pendingAnnouncementDelay` of pending. Empty text silences it. |
| `pendingAnnouncementDelay` | `Duration` | `1.seconds` | Delay before the announcement. |
| `type` | `ButtonType` | `Button` | `Submit` or `Reset` acts on the surrounding [Form](/guides/forms) after `onClick` (which may then be `null`). |
| `content` | `@Composable (ButtonState) -> Unit` | required | The button's look. |

### `ButtonPress`

| Field | Type | Description |
|---|---|---|
| `source` | `ChangeSource` | `Mouse`, `Touch`, `Pen`, `Keyboard`, `Virtual`, `Programmatic`, `Agent`. |

### `ButtonState`

| Field | Type | Description |
|---|---|---|
| `disabled` | `Boolean` | The `disabled` flag. |
| `pending` | `Boolean` | The last press's handler is still running. |
| `error` | `Throwable?` | What the last handler threw; cleared by the next press. |
| `interaction` | `InteractionState` | Hover, press, focus, focus-visible state. |

## Accessibility

Role `Button`. `disabled` is exposed as the semantics `disabled` flag; while pending the `stateDescription` is `"Busy"`.

### Keyboard

| Key | Effect |
|---|---|
| `Enter` | Presses (on key down). |
| `Space` | Presses (on key up). |
| `Tab` | Moves focus; a disabled button is skipped unless `focusableWhenDisabled`. |

A pending button keeps focus (it is only blocked from pressing).

## Differences from ui-sdk React

- `type` acts on a [Form](/guides/forms), and defaults to `Button` (ui-sdk, like the DOM, submits by default).
- `onClick` receives a `ButtonPress(source)`, not a DOM event; the handler is `suspend` instead of "returns a Promise".
- No `data-*` attributes, `data-show="idle|pending"` or `aria-busy`: read `ButtonState` in `content`; the semantics expose `stateDescription = "Busy"`.
- No `debug` prop, no link variant.
- The pending announcement needs an `AnnouncerHost` ancestor (`LocalAnnouncer`); ui-sdk announces through a global live region.

ui-sdk React reference: https://ui-sdk.dev/docs/react/components/button
