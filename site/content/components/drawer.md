---
title: Drawer
description: A sheet from a screen edge with snap points, drag to resize or dismiss, and a keyboard-operable handle.
section: components
group: Overlays
order: 40
react: https://ui-sdk.dev/docs/react/components/drawer
---

A drawer is a [Dialog](/components/dialog) that slides in from a screen edge. It shares the dialog's focus handling and dismissal, adds **snap points** (the sizes it can rest at), a pointer drag that settles on a snap point or dismisses it (reason `swipe`), a `DrawerHandle` that resizes it from the keyboard, and `modalAbove` to keep the page usable while the sheet is small. The sheet moves itself on a spring; what it looks like is yours, with the progress exposed as state.

## Installation

```kotlin
commonMain.dependencies {
    implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1") // brings ui-sdk-compose and ui-sdk-core
}
```

The library is on no remote Maven repository: use `includeBuild` or publish it to `mavenLocal()` ([Installation](/start/installation)).

```kotlin
import com.mikepenz.uisdk.components.drawer.Drawer
import com.mikepenz.uisdk.core.position.Side
import com.mikepenz.uisdk.components.common.UiSize
import com.mikepenz.uisdk.components.drawer.rememberDrawerController
```

**Compose it below `UiSdkRoot`** (or a `PopupHost` of your own). The sheet is rendered by the nearest `PopupHost`, anchored to a zero-thickness line on the drawer's edge of the host, and the host measures its size to place it, so the host must cover the area the drawer slides over (normally the whole window). Without a host the content falls back to Compose's `Popup` (no modality, layer stack or window-blur dismissal).

## Composition

```text
Drawer
├─ DrawerTrigger           drawer-trigger
├─ DrawerBackdrop          drawer-backdrop
├─ DrawerOutlet            drawer-outlet    (exposes progress to elements outside the sheet)
└─ DrawerViewport          drawer-viewport  (optional: the box the sheet is laid out in)
   └─ DrawerContent        drawer-content   (the sheet; drag along its axis)
      ├─ DrawerHandle      drawer-handle    (a button that steps through the snap points)
      ├─ DrawerTitle       drawer-title
      ├─ DrawerDescription drawer-description
      ├─ DrawerShortcut    drawer-shortcut
      └─ DrawerClose       drawer-close
```

## Usage

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#drawer-basic"
```

Open it with Enter or a click; focus moves into the sheet, the page becomes inert, Escape closes it (`escape-key`), a press on the backdrop or elsewhere outside closes it (`outside-press`), a Close part `close-press`, and a quick drag toward the edge `swipe`. Focus returns to the trigger. With the default `snapPoints = listOf(UiSize.Content)` the sheet rests at its own size; size and style it with the modifier of `DrawerContent`.

### Snap points and the handle

`snapPoints` lists where the sheet can rest. A `UiSize` is `Content` (the sheet's own size), `Fraction(0..1)` of the viewport or `Dp`. Every point is clamped to the sheet's own size. `defaultSnapPoint` (applied each time it opens, default: the first) and `snapPoint` (controlled) choose the current one; `onSnapPointChange` reports `(point, details)` with a `DrawerSnapReason`.

`DrawerHandle`: Enter, Space or a press moves to the next larger point and wraps to the smallest; the arrow keys along the drawer's axis step one point without wrapping (the key pointing away from the edge goes larger: Up for a bottom drawer, Down for a top drawer, Left for a right drawer, Right for a left drawer; the opposite key goes smaller); Home and End jump to the smallest and largest. A slow drag settles on the nearest point; a flick toward the edge past the smallest dismisses it.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#drawer-snap"
```

### Side drawers and the outlet

`side` is `Top`, `Right`, `Bottom` (default), `Left`, `Start` or `End` (the last two follow the layout direction; `Side.resolve(rtl)` gives the physical `DrawerEdge`). A drag toward the drawer's edge dismisses it. `DrawerOutlet` reports `progress` (0 closed, 1 fully shown), `dim` and `expand`, so an element outside the sheet (the page behind it) can animate with it.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#drawer-side"
```

### Keeping the page usable: `modalAbove`

At or below the `modalAbove` snap point the drawer is not modal: no inert page, no dim (`dim` is 0), and an outside press does not dismiss it (`DrawerState.interactive` is true). Growing it past that point makes it modal again: an outside press then dismisses it and does not reach the page.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#drawer-modal-above"
```

### Controller

`rememberDrawerController()` returns a `Controller<DrawerApi>`: `overlayApi` is the usual [`OverlayApi`](/components/popover) (open, close, toggle, ...), `snapPoint` / `setSnapPoint(point)` move the sheet (reason `imperative`; `false` when the point is not one of `snapPoints` or the change was canceled).

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#drawer-controller"
```

### An outlet outside the drawer

The top-level `DrawerOutlet(controller)` can be anywhere (the app shell, a page declared in another file) and follows the drawer that controller is handed to; it reports a closed drawer until there is one.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsP2Test.kt#p2-drawer-outlet"
```

### Motion

The sheet slides in when it opens and out when it closes, travels between snap points and settles after a drag, on a spring from `physics` (`SheetPhysics()`, ui-sdk's `sheetPhysics.ios`). Leave its offset to the drawer; `progress`, `dim` and `expand` follow it, so fade a backdrop or move the page with them. A drawer that is open from the start does not slide in, and with the system's animations off it jumps.

| `SheetPhysics` | Default | What it sets |
|---|---|---|
| `response` | `0.34` | Seconds one swing of the spring would take without damping. |
| `dampingRatio` / `momentumDampingRatio` | `1.0` / `0.88` | Damping for programmatic moves and slow releases / for releases that carry momentum. |
| `projectionRate` | `0.99` | How far a throw carries. |
| `minFlingVelocity` | `0.5` | dp per ms under which a release has no momentum and settles on the nearest rest position. |
| `skipSnapPoints` | `true` | Whether a fast fling may pass snap points. |
| `rubberBand` / `rubberBandDimension` | `1.9` / `24.0` | How a pull past the largest point stiffens, and the dp it never reaches (`null`: the sheet's size). |
| `velocityHorizon` | `70.0` | How many ms of samples count toward the release speed. |

### Drivers and scrollable content

`driver` chooses what moves the sheet; `DrawerContentState.driver` says which one does.

- `DrawerDriver.Pointer`: a drag with any pointer, on any edge.
- `DrawerDriver.ScrollSnap` (bottom drawers only): the sheet moves like a scrollable that snaps: finger and pen drags with the platform's fling, the wheel and the trackpad. As with any scrollable, dragging with the mouse does not move it.
- `DrawerDriver.Auto` (default): `ScrollSnap` for a bottom drawer opened by touch, unless `modalAbove` is set or `expandOnScroll` is false; otherwise `Pointer`.

Scrollable content in the sheet works with both. With `expandOnScroll` (default) a drag toward a larger snap point grows the sheet first and scrolls the content once it is fully grown; with `false` the content scrolls at once. Dragging on past the start of the content moves the sheet toward closing.

### Viewport

`DrawerViewport` is a full size box in the host that the sheet is laid out in, on its edge. Its `modifier` shapes the box (`imePadding()` keeps the sheet above the keyboard), and `Fraction` and `Percent` snap points then measure what is left.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#drawer-viewport"
```

### Keeping content alive and exit effects

`DrawerContent(keepMounted = true)` keeps the closed sheet's content composed (hidden from pointer, focus and accessibility). The content of a closing sheet stays until it has slid out; with `animated = true` it then stays, with `endingStyle` set, until `completeTransition()`, so an effect of your own can finish.

## Own elements

Every part that has an element takes `render`, which draws that element with your own composable: put the given `modifier` on exactly one element and call `content` inside it (`PartRender<S>`, where `S` is the state the part's `content` gets). That element is then this part of this instance: slot, role, state, keys, press and focus come with the `modifier`, so give it no click or focus of its own. The part's `modifier` parameter, and marks in it such as `agentSecret()`, stay on a node around your element. `Drawer` itself has no element, so it has none. A part of your own is a composable on the part's scope, which has the controller API as `api`. See [Build your own component](/guides/build-your-own-component).

## Styling

`Drawer` itself is no element: it adds no layout node and has no slot, so your layout holds only the trigger and the other parts you place (the content is rendered by the `PopupHost`). Its `content` lambda receives `DrawerState`: `open`, `side` (`DrawerEdge`), `snapPoint`, `expanded`, `dragging`, `interactive`, `stack`, `payload`.

| Slot | Part | What to read in `content` |
|---|---|---|
| `drawer-trigger` | `DrawerTrigger` | `OverlayTriggerState` |
| `drawer-backdrop` | `DrawerBackdrop` | `OverlayBackdropState` (`open`, `nested`, `nestedOpen`, `interactive`, `dim`, `dragging`, `startingStyle`, `endingStyle`) |
| `drawer-content` | `DrawerContent` | `DrawerContentState`: `open`, `side`, `snapPoint`, `expanded`, `interactive`, `dragging`, `progress` (`--drawer-progress`), `dim` (`--drawer-dim`), `expand` (`--drawer-expand`), `stack`, `nested`, `nestedOpen`, `startingStyle`, `endingStyle`, `pending`, `payload`, `driver` (`data-driver`) |
| `drawer-viewport` | `DrawerViewport` | plain content |
| `drawer-handle` | `DrawerHandle` | `DrawerHandleState`: `snapPoint`, `expanded`, `interaction` |
| `drawer-outlet` | `DrawerOutlet` | `DrawerOutletState`: `open`, `progress`, `dim`, `expand` |
| `drawer-title`, `drawer-description` | parts | plain content |
| `drawer-shortcut` | `DrawerShortcut` | `OverlayShortcutState.text` |
| `drawer-close` | `DrawerClose` | `OverlayCloseState` |

The sheet is laid out at its full size and clipped to what the snap point shows (`DrawerContentState.progress` is `visible / full`). `expand` is 0 at the second largest snap point and below and 1 at the largest.

## API Reference

### Drawer

| Parameter | Type | Default | Description |
|---|---|---|---|
| `open` / `defaultOpen` | `Boolean?` / `Boolean` | `null` / `false` | Controlled / initial open state. |
| `onOpenChange` | `((Boolean, ChangeDetails<DrawerReason>) -> Unit)?` | `null` | `(open, details)`, with `details.returnValue` of a Close part; an outside press while `interactive` is canceled before this is called. |
| `onOpenChangeComplete` | `((Boolean) -> Unit)?` | `null` | After the change finished. |
| `onPayloadChange` | `((Any?, ChangeDetails<PopupReason>) -> Unit)?` | `null` | A new payload, before it applies; `details.cancel()` keeps the previous one. |
| `side` | `Side` | `Bottom` | Edge it slides in from. |
| `snapPoints` | `List<UiSize>` | `listOf(Content)` | Must not be empty (`require`). |
| `snapPoint` | `UiSize?` | `null` | Controlled current point. |
| `defaultSnapPoint` | `UiSize?` | `null` (the first) | Applied each time it opens when uncontrolled. |
| `onSnapPointChange` | `((UiSize, ChangeDetails<DrawerSnapReason>) -> Unit)?` | `null` | A snap point change. |
| `modalAbove` | `UiSize?` | `null` | At or below this point the page stays usable. |
| `modal` | `OverlayModal` | `True` | `True`: inert page while modal (and above `modalAbove`) plus a focus trap; `TrapFocus`; `False`. |
| `closeOnOutsidePress` | `Boolean` | `true` | Whether an outside press (the backdrop) dismisses it. |
| `dismissible` | `Boolean` | `true` | `false` refuses Escape, outside presses and swipes (the sheet springs back; `onDismissAttempt` hears `swipe`). |
| `onDismissAttempt` | `((ChangeDetails<DrawerReason>) -> Unit)?` | `null` | Hears refused dismissals. |
| `pendingAnnouncement` | `String?` | `null` | Announced when a Close action runs longer than 1 s. |
| `controller` | `Controller<DrawerApi>?` | `null` | See below. |
| `animated` | `Boolean` | `false` | After the sheet slid out, the content stays until `completeTransition()`. |
| `driver` | `DrawerDriver` | `Auto` | What moves the sheet. |
| `expandOnScroll` | `Boolean` | `true` | Drags on scrollable content grow the sheet before the content scrolls. |
| `physics` | `SheetPhysics` | `SheetPhysics()` | The spring and release rules. |
| `content` | `@Composable DrawerScope.(DrawerState) -> Unit` | required | The parts. |

`DrawerReason` is a typealias of `PopupReason` (see [Popover](/components/popover) for the table; `swipe` is emitted here).

### Parts

| Part | Parameters |
|---|---|
| `DrawerTrigger` | `modifier`, `id = "trigger"`, `disabled = false`, `focusableWhenDisabled = false`, `payload = null`, `shortcut: String? = null`, `content: (OverlayTriggerState) -> Unit` |
| `DrawerBackdrop` | `modifier`, `content: (OverlayBackdropState) -> Unit = {}` |
| `DrawerViewport` | `modifier`, `content: () -> Unit` (holds the `DrawerContent`) |
| `DrawerContent` | `modifier` (sizes and styles the sheet), `initialFocus = Auto`, `finalFocus = Trigger`, `keepMounted = false`, `content: (DrawerContentState) -> Unit` |
| `DrawerHandle` | `modifier`, `content: (DrawerHandleState) -> Unit` |
| `DrawerOutlet` | `modifier`, `content: (DrawerOutletState) -> Unit`; also top-level `DrawerOutlet(controller, modifier, content)` |
| `DrawerTitle` / `DrawerDescription` | `modifier`, `text: String? = null`, `content: () -> Unit = {}` |
| `DrawerClose` | `modifier`, `value = null`, `disabled = false`, `onAction: (suspend (ChangeSource) -> Unit)? = null`, `content: (OverlayCloseState) -> Unit` |
| `DrawerShortcut` | `shortcut: String`, `modifier`, `content: (OverlayShortcutState) -> Unit` |

### Types

| Type | Members |
|---|---|
| `Side` | `Top, Right, Bottom, Left, Start, End`; `Side.resolve(rtl: Boolean): DrawerEdge` |
| `DrawerEdge` | `Top, Right, Bottom, Left` |
| `UiSize` | `Content`, `Fraction(value)`, `Dp(value)` |
| `DrawerDriver` | `Pointer`, `ScrollSnap`, `Auto` |
| `DrawerSnapReason` | `HandlePress` (`handle-press`), `HandleKey` (`handle-key`), `Swipe` (`swipe`), `Back` (`back`), `Imperative` (`imperative`), `ContentResize` (`content-resize`) |
| `DrawerApi` | `overlayApi: OverlayApi` and its members directly (`isOpen`, `payload`, `setOpen`, `open`, `close`, `toggle`, `focus`, `completeTransition`), `snapPoint`, `setSnapPoint(point): Boolean`, `getOutletState()` |
| helpers | `resolveSnapPoint(point, viewport, content)`, `resolveSnapPoints(points, viewport, content)`, `resolveRelease(sizes, visible, openVelocity, physics): DrawerRelease` (`Dismiss` or `Snap(index)`), `DrawerSnapSteps.{next, step, smallest, largest, nearest}`, constant `DRAWER_REM_PX` (16.0); `SheetPhysics` is in `com.mikepenz.uisdk.core.gesture` |

Of the snap reasons, `back` and `content-resize` are declared to match ui-sdk but nothing in this module emits them yet; the gestures here emit `handle-press`, `handle-key`, `swipe` and `imperative`.

## Accessibility

The sheet has the dialog role (`PopupSemantics.Role = "dialog"`), `paneTitle`, `uiDescription` and the modal flag; the handle is a button whose state description is `Expanded` (at the largest point of several) or `Collapsed`.

### Keyboard

| Key | Effect |
|---|---|
| Enter / Space on the trigger | Opens it. |
| Escape | Closes the topmost drawer (`escape-key`); focus returns to the trigger. |
| Tab / Shift+Tab | Wrap inside while modal. |
| Enter / Space on the handle | Next larger snap point, wrapping to the smallest. |
| Arrows along the axis on the handle | One snap point larger or smaller, without wrapping. |
| Home / End on the handle | Smallest / largest snap point. |

Pointer: drag along the sheet's axis (or, with the scroll-snap driver, scroll it); release settles on a snap point or dismisses.

## Differences from ui-sdk React

- Not ported: `inline`, `container`, the outlet's `keyframes`, `preventEdgeSwipe`, `themeColor`, and `physics.touchSlop` / `mouseSlop` (the platform's slop applies, so that scrollable content keeps working) and `physics.dim` (it only tints the browser bar).
- `scroll-snap` is a Compose scrollable with a snapping settle, not the browser's scrolling: the wheel settles once it has been quiet for 150 ms.
- `physics` is a whole `SheetPhysics` (copy the default and change fields); lengths are dp.
- `createDrawerController()` is `rememberDrawerController()` returning `DrawerApi`.
- `persistentElements` is `Modifier.persistentLayer()` / `PersistentLayer`.
- `UiSize` is a sealed type instead of numbers and CSS strings.

ui-sdk React reference: https://ui-sdk.dev/docs/react/components/drawer
