---
title: Hover Card
description: A preview of a link's target that opens on hover or keyboard focus and can be moved into.
section: components
group: Overlays
order: 60
react: https://ui-sdk.dev/docs/react/components/hover-card
---

A hover card previews what a link points to (a profile, a repository). The trigger is a **link**: a press follows it. Resting the pointer on it opens the card after 600 ms, keyboard focus opens it too, the pointer may cross the gap into the card without closing it, and the card closes 300 ms after the pointer left both. Touch never opens it. For a short label use [Tooltip](/components/tooltip); for content opened on purpose use [Popover](/components/popover).

## Installation

```kotlin
commonMain.dependencies {
    implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1") // brings ui-sdk-compose and ui-sdk-core
}
```

The library is on no remote Maven repository: use `includeBuild` or publish it to `mavenLocal()` ([Installation](/start/installation)).

```kotlin
import com.mikepenz.uisdk.components.hovercard.HoverCard
```

**Compose it below `UiSdkRoot`** or a `PopupHost` of your own (the card is rendered by the host; without one it falls back to Compose's `Popup` with no shared layer stack or window-blur dismissal).

## Composition

```text
HoverCard
├─ HoverCardTrigger        hover-card-trigger   (role button; a press follows the link)
└─ HoverCardContent        hover-card-content
   └─ HoverCardArrow       hover-card-arrow
```

## Usage

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#hover-card-basic"
```

- **Pointer:** open after `delay` (600 ms) of resting on the trigger, stay open while the pointer is on the trigger or the card, close `closeDelay` (300 ms) after it left both (`trigger-hover`).
- **Keyboard:** focus on the link opens it after the delay (`trigger-focus`) without moving focus; Tab moves into the card (it stays open) and Shift+Tab from the card's first element returns to the link; Escape closes it (`escape-key`) and focus stays on (or returns to) the link.
- **Following the link:** a press, or Enter on the focused link, runs `onClick` (else opens `href` through the `UriHandler`). A click that merely focuses the link does not open the card.
- **Touch:** never opens it.

`disabled = true` leaves a plain link. The card's own initial focus is `None` (focus stays on the link); the card is placed below the trigger by default with the same placement parameters as [Popover](/components/popover).

### Keeping content alive

`HoverCardContent(keepMounted = true)` keeps the card's content composed while it is closed, so it can load before it first shows and keeps its state. Closed content is not placed, focusable or in the accessibility tree.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsP2Test.kt#p2-hover-card-keep-mounted"
```

With `animated = true` closing keeps the card with `endingStyle` set until `completeTransition()`; `transformOrigin` points at the edge facing the link.

## Own elements

Every part that has an element takes `render`, which draws that element with your own composable: put the given `modifier` on exactly one element and call `content` inside it (`PartRender<S>`, where `S` is the state the part's `content` gets). That element is then this part of this instance: slot, role, state, keys, press and focus come with the `modifier`, so give it no click or focus of its own. The part's `modifier` parameter, and marks in it such as `agentSecret()`, stay on a node around your element. `HoverCard` itself has no element, so it has none. A part of your own is a composable on the part's scope, which has the controller API as `api`. See [Build your own component](/guides/build-your-own-component).

## Styling

`HoverCard` itself is no element: it adds no layout node and has no slot, so your layout holds only the trigger and the other parts you place (the content is rendered by the `PopupHost`). Its `content` lambda receives `HoverCardState`: `open`, `payload`.

| Slot | Part | What to read in `content` |
|---|---|---|
| `hover-card-trigger` | `HoverCardTrigger` | `OverlayTriggerState`: `open`, `closed`, `disabled`, `interaction` |
| `hover-card-content` | `HoverCardContent` | `OverlayContentState` (`HoverCardContentState`): `open`, `side`, `align`, `placement`, `startingStyle`, `endingStyle`, `transformOrigin`, `payload`, ... |
| `hover-card-arrow` | `HoverCardArrow` | `OverlayArrowState`: `side`, `align`, `offset`, `clamped` |

## API Reference

### HoverCard

| Parameter | Type | Default | Description |
|---|---|---|---|
| `open` / `defaultOpen` | `Boolean?` / `Boolean` | `null` / `false` | Controlled / initial state. |
| `onOpenChange` | `((Boolean, ChangeDetails<HoverCardReason>) -> Unit)?` | `null` | `(open, details)` before it applies. |
| `onOpenChangeComplete` | `((Boolean) -> Unit)?` | `null` | After the change finished. |
| `onPayloadChange` | `((Any?, ChangeDetails<PopupReason>) -> Unit)?` | `null` | A new payload, before it applies; `details.cancel()` keeps the previous one. |
| `delay` | `Duration` | `600.milliseconds` | Hover/focus delay. |
| `closeDelay` | `Duration` | `300.milliseconds` | Delay after the pointer left. |
| `disabled` | `Boolean` | `false` | Leaves a plain link. |
| `controller` | `Controller<OverlayApi>?` | `null` | See [Popover](/components/popover). |
| `animated` | `Boolean` | `false` | The content stays through an exit animation until `completeTransition()`. |
| `content` | `@Composable HoverCardScope.(HoverCardState) -> Unit` | required | The parts. |

`HoverCardReason` is a typealias of `PopupReason` (`trigger-hover`, `trigger-focus`, `trigger-press`, `focus-out`, `escape-key`, `outside-press`, `window-blur`, `imperative`, ...).

### Parts

| Part | Parameters |
|---|---|
| `HoverCardTrigger` | `modifier`, `id = "trigger"`, `href: String? = null`, `payload: Any? = null`, `onClick: (() -> Unit)? = null`, `content: (OverlayTriggerState) -> Unit` |
| `HoverCardContent` | `modifier`, `side: Side? = null` (bottom), `align: Align? = null`, `sideOffset = 4.dp`, `alignOffset = 0.dp`, `collisionPadding = 8.dp`, `arrowSize: DpSize? = null`, `arrowPadding = 6.dp`, `anchor = Trigger`, `initialFocus = None`, `finalFocus = Trigger`, `keepMounted = false`, `content: (HoverCardContentState) -> Unit` |
| `HoverCardArrow` | `modifier`, `content: (OverlayArrowState) -> Unit = {}` |

## Accessibility

The trigger has role button (it is a link-like control); the card has no dialog role. Keyboard users reach the card by Tab from the link, so its content stays operable.

### Keyboard

| Key | Effect |
|---|---|
| Focus on the link | Opens the card after the delay; focus does not move. |
| Tab (card open) | Moves into the card. |
| Shift+Tab from the card's first element | Back to the link. |
| Escape | Closes it, focus on the link. |
| Enter on the link | Follows it (`onClick` / `href`). |

## Differences from ui-sdk React

- The trigger does not render an `a`: pass `href` (opened with the platform `UriHandler`) or `onClick`; its role is `Button`.
- No `container`; `side`, `align`, the offsets and `anchor` (a `PopupAnchor` value) are `HoverCardContent` parameters.
- `createHoverCardController()` is `rememberHoverCardController()`.

ui-sdk React reference: https://ui-sdk.dev/docs/react/components/hover-card
