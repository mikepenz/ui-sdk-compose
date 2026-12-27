---
title: Tooltip
description: A short plain-text label on hover or keyboard focus, with grouped opening.
section: components
group: Overlays
order: 50
react: https://ui-sdk.dev/docs/react/components/tooltip
---

A tooltip shows a short, non-interactive label for its trigger. Hovering opens it after a delay (600 ms), keyboard focus opens it at once, leaving or pressing the trigger closes it and Escape dismisses it while focus stays on the trigger. The text **names** a trigger that shows no text (`TooltipType.Label`) and **describes** any other (`Description`); `type` overrides that. Tooltips of one `PopupHost` open without their delay right after a sibling closed. Content that must be interactive belongs in a [Popover](/components/popover) or [Hover Card](/components/hover-card).

## Installation

```kotlin
commonMain.dependencies {
    implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1") // brings ui-sdk-compose and ui-sdk-core
}
```

The library is on no remote Maven repository: use `includeBuild` or publish it to `mavenLocal()` ([Installation](/start/installation)).

```kotlin
import com.mikepenz.uisdk.components.tooltip.Tooltip
import com.mikepenz.uisdk.components.tooltip.TooltipProvider
import com.mikepenz.uisdk.components.tooltip.TooltipType
```

**Compose it below `UiSdkRoot`** (or a `PopupHost` of your own). The tooltip content is rendered by the nearest `PopupHost`, and the host is also what makes tooltips group (they share a delay-skip window per host). Without a host the content falls back to Compose's `Popup`, and all hostless tooltips share one group.

## Composition

```text
Tooltip     (text, type, shortcut are root parameters)
├─ TooltipTrigger        tooltip-trigger
└─ TooltipContent        tooltip-content  (rendered by the host; role tooltip, never focused)
   ├─ TooltipArrow       tooltip-arrow
   └─ TooltipShortcut    tooltip-shortcut
```

## Usage

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#tooltip-basic"
```

Hover opens it after 600 ms (`trigger-hover`) and moving away closes it at once. Keyboard focus on the trigger opens it immediately (`trigger-focus`); focus leaving closes it (`focus-out`); Escape closes it (`escape-key`) and focus stays on the trigger; pressing the trigger (click, or Enter/Space on the focused trigger) closes it (`trigger-press`). `TooltipContent` defaults to the top side and flips when there is no room (same placement parameters as [Popover](/components/popover)).

`TooltipShortcut` renders the platform text of the root's `shortcut` hint, formatted for the platform (`Ctrl+S`, `⌘S`). It is only a hint: the SDK does not bind the key. The text is wrapped in Unicode direction marks; compare it after removing `U+200E` in tests.

### Naming or describing the trigger

`type` decides how assistive technology relates the text to the trigger. `Label` makes `text` the trigger's `contentDescription` (an icon-only button's accessible name); `Description` exposes it as `uiDescription` of the trigger (`aria-describedby`) and, as no platform reads that key, as an element of its own inside the trigger: the trigger keeps its name and a screen reader comes to the description after it. Left `null`, the trigger is looked at: one that shows text is described, one that shows none is named, as in ui-sdk. Text means composed text (a `BasicText` or a text field). Set the type yourself for an icon drawn as a text glyph (`Label`), and for an icon that carries its own `contentDescription` (`Description`), which is not seen.

With `focusable = false` the screen reader is on the control inside, not on the trigger, so a `Label` goes to that control: the first ui-sdk control in there (a button, toggle, switch, checkbox, or the trigger of a popover, dialog or menu) is named by it. A `contentDescription` you set on the control wins. Any other element (a plain `clickable`, a select or date picker trigger) is not named from outside: give it the `contentDescription` yourself.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#tooltip-label"
```

### Grouped opening

Tooltips below the same `PopupHost` open without their delay when another one closed within 400 ms (`DEFAULT_SKIP_DELAY`), so sweeping across a toolbar feels instant. `TooltipProvider(skipDelay)` gives the tooltips below it their own window.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#tooltip-group"
```

### Toggling with a press

`toggleable = true` lets a press open and close the tooltip, which is how it opens on touch (touch never opens it through hover). `openOnLongPress = true` opens it when a finger or pen is held on the trigger, without clicking what the trigger wraps. `closeOnPress = false` keeps it open when the trigger is pressed; `disabled` stops it opening on hover or focus.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#tooltip-toggleable"
```

## Own elements

Every part that has an element takes `render`, which draws that element with your own composable: put the given `modifier` on exactly one element and call `content` inside it (`PartRender<S>`, where `S` is the state the part's `content` gets). That element is then this part of this instance: slot, role, state, keys, press and focus come with the `modifier`, so give it no click or focus of its own. The part's `modifier` parameter, and marks in it such as `agentSecret()`, stay on a node around your element. `Tooltip` itself has no element, so it has none. Neither has `TooltipProvider`. A part of your own is a composable on the part's scope, which has the controller API as `api`. See [Build your own component](/guides/build-your-own-component).

## Styling

`Tooltip` itself is no element: it adds no layout node and has no slot, so your layout holds only the trigger and the other parts you place (the content is rendered by the `PopupHost`). Its `content` lambda receives `TooltipState`: `open`, `instant`, `payload`.

| Slot | Part | What to read in `content` |
|---|---|---|
| `tooltip-trigger` | `TooltipTrigger` | `OverlayTriggerState`: `open`, `closed`, `disabled`, `interaction` |
| `tooltip-content` | `TooltipContent` | `OverlayContentState` (`TooltipContentState`): `open`, `instant` (`data-instant`), `side`, `align`, `placement`, `startingStyle`, `endingStyle`, ... (fields as on the [Popover](/components/popover) page) |
| `tooltip-arrow` | `TooltipArrow` | `OverlayArrowState`: `side`, `align`, `offset`, `clamped` |
| `tooltip-shortcut` | `TooltipShortcut` | `OverlayShortcutState.text` |

## API Reference

### Tooltip

| Parameter | Type | Default | Description |
|---|---|---|---|
| `open` / `defaultOpen` | `Boolean?` / `Boolean` | `null` / `false` | Controlled / initial state. |
| `onOpenChange` | `((Boolean, ChangeDetails<TooltipReason>) -> Unit)?` | `null` | `(open, details)` before it applies. |
| `onOpenChangeComplete` | `((Boolean) -> Unit)?` | `null` | After the change finished. |
| `onPayloadChange` | `((Any?, ChangeDetails<PopupReason>) -> Unit)?` | `null` | A new payload, before it applies; cancelable. |
| `delay` | `Duration` | `600.milliseconds` | Hover delay. |
| `closeDelay` | `Duration` | `Duration.ZERO` | Delay before closing. |
| `disabled` | `Boolean` | `false` | Never opens. |
| `toggleable` | `Boolean` | `false` | A press opens and closes it. |
| `closeOnPress` | `Boolean` | `true` | A press of the trigger closes it. |
| `type` | `TooltipType?` | `null` | `Label` or `Description`; `null` picks `Label` for a trigger without text. |
| `text` | `String?` | `null` | The text that names or describes the trigger. |
| `shortcut` | `String?` | `null` | Hint rendered by `TooltipShortcut` (display only). |
| `controller` | `Controller<OverlayApi>?` | `null` | See [Popover](/components/popover). |
| `animated` | `Boolean` | `false` | The content stays through an exit animation until `completeTransition()`. |
| `content` | `@Composable TooltipScope.(TooltipState) -> Unit` | required | The parts. |

`TooltipReason` is a typealias of `PopupReason` (`trigger-hover`, `trigger-focus`, `trigger-press`, `focus-out`, `escape-key`, `outside-press`, `window-blur`, `imperative`, ...).

### Parts

| Part | Parameters |
|---|---|
| `TooltipTrigger` | `modifier`, `id = "trigger"`, `payload: Any? = null`, `focusable: Boolean = true` (set `false` when it wraps something already focusable), `content: (OverlayTriggerState) -> Unit` |
| `TooltipContent` | `modifier`, `side: Side? = null` (top), `align: Align? = null`, `sideOffset = 4.dp`, `alignOffset = 0.dp`, `collisionPadding = 8.dp`, `arrowSize: DpSize? = null`, `arrowPadding = 6.dp`, `anchor: PopupAnchor = Trigger`, `content: (TooltipContentState) -> Unit` |
| `TooltipArrow` | `modifier`, `content: (OverlayArrowState) -> Unit = {}` |
| `TooltipShortcut` | `modifier`, `shortcut: String? = null` (overrides the root's), `content: (OverlayShortcutState) -> Unit`; renders nothing without a shortcut |

### Other

| Symbol | Description |
|---|---|
| `TooltipType` | `Label`, `Description`. |
| `TooltipProvider(skipDelay = DEFAULT_SKIP_DELAY, content)` | Groups the tooltips below it with its own window. |
| `DEFAULT_SKIP_DELAY` | `400`. |

## Accessibility

Content role `tooltip` (`PopupSemantics.Role = "tooltip"`); the trigger carries the label as `contentDescription` (`Label`) or as `uiDescription` (`Description`, plus an element screen readers read, see above). The content is plain text and never receives focus.

### Keyboard

| Key | Effect |
|---|---|
| Tab / focus on the trigger | Opens it at once. |
| Focus leaves | Closes it. |
| Escape | Closes it; focus stays on the trigger. |
| Enter / Space on the focused trigger | Closes it (unless `closeOnPress = false`); with `toggleable`, toggles it. |

## Differences from ui-sdk React

- With `type = null` only text on the trigger is seen; React also counts `aria-label`, `title` and image `alt` text as a name.
- No `container`; `shortcut` is a display hint only (same as React).
- `createTooltipController()` is `rememberTooltipController()`. Grouping is per `PopupHost` (React: per provider or global); `TooltipProvider` exists for a custom window.
- Touch never opens it by hover; use `toggleable`, or `openOnLongPress` when the trigger already does something on tap.

ui-sdk React reference: https://ui-sdk.dev/docs/react/components/tooltip
