---
title: Popover
description: Interactive content in a panel beside a trigger, with a focus trap or a modal page when you want one.
section: components
group: Overlays
order: 10
react: https://ui-sdk.dev/docs/react/components/popover
---

A popover shows interactive content (a form, a list of settings) in a panel anchored to its trigger. It opens on press, optionally on hover, moves focus into the panel, closes on Escape or an outside press and hands focus back to the trigger. `modal` decides how much of the page it takes over: nothing, Tab only, or the whole page. For a plain text label use [Tooltip](/components/tooltip); for a task that interrupts the page use [Dialog](/components/dialog).

## Installation

Add the components module (it brings `ui-sdk-compose` and `ui-sdk-core` transitively). The library is on no remote Maven repository: use `includeBuild` or publish it to `mavenLocal()` ([Installation](/start/installation)).

```kotlin
commonMain.dependencies {
    implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1")
}
```

```kotlin
import com.mikepenz.uisdk.components.popover.Popover
import com.mikepenz.uisdk.components.overlay.OverlayModal
import com.mikepenz.uisdk.components.overlay.rememberOverlayController
```

The parts (`PopoverTrigger`, `PopoverContent`, ...) are members of the `PopoverScope` the content lambda receives, so they need no import.

**Compose it below `UiSdkRoot`** (or a `PopupHost` of your own). The content of a popover is rendered by the nearest `PopupHost`, which also owns the shared layer stack (Escape closes the topmost popup, outside presses, modality). Without a host the content falls back to Compose's own `Popup`: no modality, no shared layer stack and no window-blur dismissal.

## Composition

```text
Popover
├─ PopoverTrigger           popover-trigger
└─ PopoverContent           popover-content   (drawn by the PopupHost)
   ├─ PopoverArrow          popover-arrow
   ├─ PopoverTitle          popover-title
   ├─ PopoverDescription    popover-description
   ├─ PopoverShortcut       popover-shortcut
   └─ PopoverClose          popover-close
```

`Popover { state -> ... }` receives a `PopoverState`. Several `PopoverTrigger`s may share one popover (give each its own `id` and `payload`).

## Usage

The minimal popover: a trigger and a content with a field and a close button. Opening moves focus to the first focusable element of the content; Escape closes it and focus returns to the trigger.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#popover-basic"
```

`PopoverTitle(text = ...)` becomes the pane title of the content and `PopoverDescription(text = ...)` is exposed as `uiDescription` (the `aria-describedby` equivalent); the lambda renders whatever you want for them.

### Controlled open state

Pass `open` and store what `onOpenChange` reports. Every change reports a `PopupReason` and its source before it applies; not storing the value (or calling `details.cancel()` when uncontrolled) refuses it. The owner can also flip `open` itself, which does not call `onOpenChange`.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#popover-controlled"
```

### Modal modes

`modal` takes an `OverlayModal`:

| Value | Page | Tab | Outside press |
|---|---|---|---|
| `False` (default) | usable | leaves the panel | closes it; the press also reaches the page |
| `TrapFocus` | usable | stays inside the panel | closes it; the press also reaches the page |
| `True` | inert (`InertKey`) | stays inside the panel | only closes it; the page never sees the press |

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#popover-modal"
```

With `TrapFocus` and `True` losing focus does not close the popover (the preset's focus-out dismissal is switched off), since focus cannot leave.

### Open on hover

`openOnHover` adds hover opening after `delay` ms and closing `closeDelay` ms after the pointer left. `delay` and `closeDelay` default to the preset (300 ms and 0).

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#popover-hover"
```

### Positioning

`PopoverContent` takes `side` (default bottom), `align` (default center), `sideOffset` (4 dp), `alignOffset`, `collisionPadding` (8 dp), `arrowSize` and `arrowPadding`. The content state and `PopoverArrow` report where it actually landed.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#popover-position"
```

When the requested side has no room the content flips to the opposite one and shifts to stay inside the window:

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#popover-flip"
```

`anchor` positions the content against something other than its trigger: `PopupAnchor.Trigger` (default), `PopupAnchor.Element` (an element marked with `Modifier.popupAnchor(handle)`), `PopupAnchor.Bounds(rect)` or `PopupAnchor.At(point)` (root pixels).

### Focus: where it goes in and back

`initialFocus` is `Auto` (first focusable element, the default), `Content` (the container itself), `None` or `Element(focusRequester)`. `finalFocus` is `Trigger` (the default: the trigger that opened it, otherwise the element focused right before it opened), `PreviouslyFocused`, `None` or `Element(focusRequester)`. After an outside press or focus-out focus is left where the user put it.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#popover-focus"
```

### Several triggers and a payload

Give each trigger an `id` and a `payload`. Pressing another trigger moves the popover there; `PopoverState.payload` and `onPayloadChange` tell the content which one opened it. `onPayloadChange(payload, details)` runs before the new payload applies, with the reason and source of what brought it; `details.cancel()` keeps the previous one.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#popover-payload"
```

### Controller

`rememberPopoverController()` (the same as `rememberOverlayController()`) returns a `Controller<OverlayApi>`; attach it with `controller =` and call it from anywhere. Closing through it always succeeds, even while the popover is not dismissible.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#popover-controller"
```

`PopoverTrigger(shortcut = "mod+i")` toggles the popover while focus is on the trigger; `PopoverShortcut(shortcut)` renders the platform text of a shortcut (`Ctrl+I`, `⌘I`). `PopoverClose(onAction = { ... })` keeps the popover open and pending while a suspending action runs, then closes it with reason `action`. `dismissible = false` refuses Escape, outside presses and focus loss (`onDismissAttempt` hears them) while Close parts and the controller still close it.

### Keeping content alive

`PopoverContent(keepMounted = true)` keeps the content composed while the popover is closed (and before it ever opened), so typed text, scroll position and `remember`ed state survive. The closed content is not placed, focusable or in the accessibility tree. It needs a `PopupHost`.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsP2Test.kt#p2-popover-keep-mounted"
```

### Sheet presentation

`presentation = Presentation.Sheet` puts the content at the bottom edge of the host (`Auto` does so on narrow touch screens) and a downward drag dismisses it with reason `swipe`. A short drag springs back; with `dismissible = false` it always does and `onDismissAttempt` hears `swipe`. `sheetProgress` (1 resting, 0 dragged away) and `dragging` of the content and backdrop state drive the dim and your own styling. Scrollable children keep their own drags. A popover sheet is only modal when you set `modal`. See [Dialog](/components/dialog) for an example.

### Exit animations

With `animated = true` closing keeps the content composed with `endingStyle` set until you call `completeTransition()` (on the scope or the controller). Animate from `transformOrigin`, which points at the edge facing the trigger. See [Dialog](/components/dialog#exit-animations) for an example.

### Your own parts on a popup handle

When you build on `rememberPopup` and `PopupContent`, `Modifier.popupTitle(popup, text)`, `Modifier.popupDescription(popup, text)` and `Modifier.popupClose(popup, returnValue)` give your elements the behavior of the Title, Description and Close parts. `PopupContent` also takes `keepMounted` and a `viewport`.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsP2Test.kt#p2-popup-parts"
```

## Styling

Parts draw nothing; style them with `Modifier` and the state objects their `content` lambdas receive. Every part carries `Modifier.uiSlot(name)`; read it in tests or a design layer through `SemanticsPropertyReceiver.uiSlot`. See [Styling](/guides/styling) for the general approach.

`Popover` itself is no element: it adds no layout node and has no slot, so your layout holds only the trigger and the other parts you place (the content is rendered by the `PopupHost`). Its `content` lambda receives `PopoverState`: `open`, `modal` (`OverlayModal`), `presentation`, `payload`.

| Slot | Part | What to read in `content` |
|---|---|---|
| `popover-trigger` | `PopoverTrigger` | `OverlayTriggerState`: `open`, `closed`, `disabled`, `interaction` (hover, pressed, focused, focus-visible) |
| `popover-content` | `PopoverContent` | `OverlayContentState` (below) |
| `popover-arrow` | `PopoverArrow` | `OverlayArrowState`: `side`, `align`, `offset` (px along the edge), `clamped` |
| `popover-title`, `popover-description` | `PopoverTitle`, `PopoverDescription` | nothing (plain content) |
| `popover-shortcut` | `PopoverShortcut` | `OverlayShortcutState.text` |
| `popover-close` | `PopoverClose` | `OverlayCloseState`: `pending`, `error`, `disabled`, `interaction` |

`OverlayContentState` fields: `open` (and `closed`), `modal`, `nested`, `nestedOpen`, `stack`, `payload`, `presentation` (`Popover` or `Sheet`), `startingStyle`, `endingStyle`, `transformOrigin`, `sheetProgress`, `dragging`, `instant`, `pending`, `placement` (a `PositionResult` or `null` before the first placement) and the derived `side` / `align` (where it landed, `data-side` / `data-align`). `PositionResult` carries `availableWidth`, `availableHeight`, `anchorWidth`, `anchorHeight`, `arrowOffset`, `arrowClamped` for the CSS-variable equivalents. Constrain a tall content with `Modifier.popupAvailableSize(handle)` when you build on `PopupContent` directly.

## API Reference

### Popover

| Parameter | Type | Default | Description |
|---|---|---|---|
| `open` | `Boolean?` | `null` | Controlled open state; `null` = uncontrolled. |
| `defaultOpen` | `Boolean` | `false` | Initial state when uncontrolled. |
| `onOpenChange` | `((Boolean, ChangeDetails<PopoverReason>) -> Unit)?` | `null` | Reports `(open, details)` before the change applies; `details.cancel()` refuses it, `details.returnValue` is what a Close part or `close(returnValue)` handed back. |
| `onOpenChangeComplete` | `((Boolean) -> Unit)?` | `null` | Called after the change (and any transition) finished. |
| `onPayloadChange` | `((Any?, ChangeDetails<PopupReason>) -> Unit)?` | `null` | The payload of the trigger that opens it, before it applies; cancelable. |
| `modal` | `OverlayModal` | `False` | `False`, `TrapFocus` or `True`. |
| `openOnHover` | `Boolean` | `false` | Also open when the pointer rests on the trigger. |
| `delay` | `Long?` | `null` (preset: 300) | Milliseconds of hover before opening. |
| `closeDelay` | `Long?` | `null` (preset: 0) | Milliseconds after the pointer left before closing. |
| `presentation` | `Presentation` | `Popover` | `Popover`, `Sheet` (bottom edge) or `Auto` (sheet on narrow touch screens). |
| `dismissible` | `Boolean` | `true` | `false` refuses Escape, outside presses and focus-out. |
| `onDismissAttempt` | `((ChangeDetails<PopoverReason>) -> Unit)?` | `null` | Hears refused dismissals. |
| `controller` | `Controller<OverlayApi>?` | `null` | See below. |
| `animated` | `Boolean` | `false` | The content stays through an exit animation until `completeTransition()`. |
| `content` | `@Composable PopoverScope.(PopoverState) -> Unit` | required | The parts. |

`PopoverReason` is a typealias of `PopupReason`.

### PopoverTrigger

`modifier`, `id: String = "trigger"`, `disabled: Boolean = false`, `focusableWhenDisabled: Boolean = false`, `payload: Any? = null`, `shortcut: String? = null`, `content: @Composable (OverlayTriggerState) -> Unit`. Press, Enter and Space toggle it; Tab moves from an open popover's trigger into its content.

### PopoverContent

| Parameter | Type | Default |
|---|---|---|
| `modifier` | `Modifier` | `Modifier` |
| `side` | `Side?` | `null` (bottom) |
| `align` | `Align?` | `null` (center) |
| `sideOffset` | `Dp` | `4.dp` |
| `alignOffset` | `Dp` | `0.dp` |
| `collisionPadding` | `Dp` | `8.dp` |
| `arrowSize` | `DpSize?` | `null` |
| `arrowPadding` | `Dp` | `6.dp` |
| `anchor` | `PopupAnchor` | `PopupAnchor.Trigger` |
| `initialFocus` | `PopupInitialFocus` | `Auto` |
| `finalFocus` | `PopupFinalFocus` | `Trigger` |
| `keepMounted` | `Boolean` | `false` |
| `content` | `@Composable (PopoverContentState) -> Unit` | required |

`Side` is `Top, Bottom, Left, Right, Start, End`; `Align` is `Start, Center, End`.

### Other parts

| Part | Parameters |
|---|---|
| `PopoverArrow` | `modifier`, `content: (OverlayArrowState) -> Unit = {}` |
| `PopoverTitle` | `modifier`, `text: String? = null` (accessible title), `content: () -> Unit = {}` |
| `PopoverDescription` | `modifier`, `text: String? = null`, `content: () -> Unit = {}` |
| `PopoverClose` | `modifier`, `value: Any? = null` (return value of a pending `open()` promise), `disabled = false`, `onAction: (suspend (ChangeSource) -> Unit)? = null`, `content: (OverlayCloseState) -> Unit` |
| `PopoverShortcut` | `shortcut: String`, `modifier`, `content: (OverlayShortcutState) -> Unit` |

### Controller: `OverlayApi`

| Member | Description |
|---|---|
| `isOpen: Boolean` | Whether it is open (observable). |
| `payload: Any?` | The payload it opened with (observable). |
| `setOpen(open, reason = Imperative, payload = null, trigger = null): Boolean` | Open or close; `false` when canceled or unchanged. |
| `open(payload = null, trigger = null, anchor: Rect? = null, signal: AbortSignal? = null): Deferred<PopupResult>` | Opens it and resolves once with the close reason and return value. On an open popover a `payload` replaces the current one (without one it stays) and another `trigger` takes it over. |
| `close(returnValue = null): Boolean` | Closes it, handing `returnValue` to the promise. |
| `toggle(): Boolean` | Opens or closes. |
| `focus(): Boolean` | Moves focus to the trigger that opened it. |
| `completeTransition()` | Ends the transition of an `animated` popup: after a close the content is removed. |

### Reasons: `PopupReason`

Shared by every popup based component. `id` is the string ui-sdk uses.

| Entry | `id` | Meaning |
|---|---|---|
| `TriggerPress` | `trigger-press` | The trigger was pressed (click, Enter or Space). |
| `TriggerHover` | `trigger-hover` | The pointer rested on, or left, the trigger. |
| `TriggerFocus` | `trigger-focus` | Keyboard focus reached the trigger. |
| `EscapeKey` | `escape-key` | Escape closed the topmost popup. |
| `OutsidePress` | `outside-press` | A press landed outside the popup. |
| `FocusOut` | `focus-out` | Focus left the popup. |
| `WindowBlur` | `window-blur` | The window lost focus. |
| `ClosePress` | `close-press` | A Close part was pressed. |
| `Imperative` | `imperative` | Code opened or closed it. |
| `Back` | `back` | The system back gesture closed it. |
| `Swipe` | `swipe` | A swipe dismissed a sheet. |
| `AnchorHidden` | `anchor-hidden` | The anchor stopped rendering. |
| `Shortcut` | `shortcut` | A trigger shortcut toggled it. |
| `ParentClose` | `parent-close` | The popup it was nested in closed. |
| `Action` | `action` | A Close action finished. |
| `ItemPress` | `item-press` | A menu item was chosen. |
| `SubmenuSwitch` | `submenu-switch` | A menu moved to another submenu. |
| `Unmount` | `unmount` | The component left composition while an `open()` promise was pending. |

`ChangeSource` (the second field of `details`) is `Mouse, Touch, Pen, Keyboard, Virtual, Programmatic, Agent`. Escape is reported by the shared layer host with source `Programmatic`; branch on `reason`, not on `source`.

## Accessibility

The content exposes a dialog role (`PopupSemantics.Role = "dialog"`), the title as `paneTitle`, the description as `uiDescription`, `PopupSemantics.Modal` and, on the trigger, `PopupSemantics.Expanded` and `HasPopup = "dialog"` plus the state description `Expanded` (none on Android, where the expand/collapse actions say it). While modal the content is also a dialog of the platform (`SemanticsProperties.IsDialog`) and screen readers find nothing of the page behind. Compose has no `aria-*` attributes, so these are custom semantics keys; an accessibility bridge must read them. The ARIA approximation is described in the repository's `docs/GAPS.md`.

### Keyboard

| Key | Effect |
|---|---|
| Enter / Space on the trigger | Toggles the popover. |
| Tab on the trigger (open) | Moves into the content (non-modal). |
| Tab / Shift+Tab inside | Moves through the content; with `TrapFocus` or `True` it wraps inside. Shift+Tab from the first element of a non-modal popover returns to the trigger. |
| Escape | Closes the topmost popup (reason `escape-key`) and, by default, returns focus to the trigger. |
| `shortcut` on the trigger | Toggles it (reason `shortcut`): while the trigger has focus, and under a `ShortcutHost` from anywhere, except behind a modal popup, or from a text field without Ctrl, Meta or Alt. |

Focus moves in on open (`initialFocus`) and back on close (`finalFocus`). All behavior above is exercised by the snippet tests with real key and pointer input.

## Differences from ui-sdk React

- Parts are Kotlin scope members and take `modifier` and a `content` lambda that receives a state object; there are no `data-*` attributes, `className` or `asChild`. A part takes `render` to draw its element yourself (the content's `render` draws the surface inside it). Styling variables (`--anchor-width`, ...) are fields of `OverlayContentState.placement`.
- Not ported: `container` and `inline`. Elements that stay usable over popups use `Modifier.persistentLayer()` or `PersistentLayer` (see [Dialog](/components/dialog)) instead of a `persistentElements` list. `anchor` is a `PopupAnchor` value instead of an element ref.
- A popover sheet keeps the root's `modal` (default `False`); ui-sdk's sheets are modal by default, so pass `modal = OverlayModal.True` for that.
- Exit transitions are not detected: an `animated` popup waits for `completeTransition()`.
- `PopoverTrigger` focus: a disabled trigger is only focusable with `focusableWhenDisabled`.
- Without a `PopupHost` the fallback is `androidx.compose.ui.window.Popup` (see Installation).

ui-sdk React reference: https://ui-sdk.dev/docs/react/components/popover
