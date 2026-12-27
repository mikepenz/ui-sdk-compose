---
title: Popups and layers
description: PopupHost, the shared layer stack, positioning, initial and final focus, modality, Back, and CompositionLocals inside popups.
section: guides
order: 4
---
Select, Combobox, Autocomplete, Command, Menu, Popover, Dialog, AlertDialog, Drawer, Tooltip, HoverCard, DatePicker and TriggerMenu are all built on one popup behavior (`PopupState` in core, `rememberPopup` in compose). They share a **layer stack** so Escape, outside presses and focus-out close layers in the order they opened.

```viz popups
One LayerStack: Escape asks the top layer only (escape-key). A press outside the top layer asks it to close (outside-press); a modal top layer consumes the press. While any layer is modal the page is inert.
```

## PopupHost is required

`PopupHost` renders popups above your content and owns the stack. Place it once at the root (see [Getting started](/start/getting-started)) and compose every popup-based component **below** it. `rememberPopup`, `rememberLayer` and `rememberSwipeActions` bind to the host's stack when they are created, so create them below it too.

Without a host, `PopupContent` falls back to `androidx.compose.ui.window.Popup`: no modality, no shared layer stack and no window-blur dismissal. Popups stay open when the window loses focus; `PopupHost(closeOnWindowBlur = true)` closes them with `window-blur` (for an app lock, say).

## A popover

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsGuidesTest.kt#popover-basic"
```

What the test behind this snippet proves with real input: a click opens it with the reason `trigger-press`; Escape closes it with `escape-key` and focus returns to the trigger; a press outside closes it with `outside-press`; the `PopoverClose` part closes it with `close-press`. Every reason is a `PopupReason` and has an `.id`.

## Initial and final focus

:::: details Where focus goes on open and close
- **Initial focus** (`PopoverContent(initialFocus = …)`, `PopupInitialFocus`): `Auto` (default) focuses the first focusable element of the content and leaves focus alone if the content already focused something itself. With nothing focusable, a modal or touch-opened popup takes focus itself (so keys do not reach the opener, and a phone keeps focus somewhere); otherwise focus stays where it is; `Content` focuses the container; `None` does not move focus; `Element(requester)` focuses a specific element.
- **Final focus** (`finalFocus`, `PopupFinalFocus`): the default `Trigger` returns focus to the trigger that opened the popup, or to the element that had focus right before it opened when something else opened it (a global shortcut, code, the owner flipping `open`), falling back to the trigger. The same happens when the popup's owner leaves the composition while focus is inside. An element of your own that opens a popup from inside a focus group or scrolling container needs `Modifier.popupReturnTarget()` (library parts, `interactionTracking` and `press` apply it) to be returned to exactly. `PreviouslyFocused`, `None` and `Element(requester)` override it. After an outside press or focus-out focus is **left alone** on purpose, except after an outside press on a modal popup, where nothing outside could take it.

You do not need to restore focus by hand: set the state to closed and focus goes back.
::::

## Modality and dismissal

`Popover` and `Dialog` take `modal` (`OverlayModal`):

| Value | Effect |
|---|---|
| `False` | The page stays usable; focus loss closes the popover. |
| `TrapFocus` | Tab stays inside; the page still takes clicks and scrolls. |
| `True` | Focus is trapped, the page is inert and hidden from screen readers, as is a popup under this one, and an outside press only closes the popup. |

`dismissible = false` refuses Escape, outside presses and focus-out; `onDismissAttempt(details)` hears the refused attempts. Explicit Close parts and the controller still close it. Focus-out is judged with a grace period of 8 frames, so moving focus between two nodes across a recomposition does not dismiss.

## Back

On Android the Back button and gesture close the topmost popup or `rememberLayer` layer, innermost first, before the app's own navigation gets it; popups report the reason `back`. A popup that is not dismissible keeps Back from the app. Components that treat Escape specially (date range in progress, combobox and autocomplete text) treat Back the same way. There is no predictive-back animation.

## Hiding popups while the app is locked

`PopupHost(suppressed = true)` hides every popup, layer and persistent layer without closing any of them, for a lock screen or a privacy cover. `LayerHost.suppressed` reads it back.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsGuidesTest.kt#lock-screen"
```

The test opens a popover, locks, asserts its text is gone from the semantics tree, unlocks and finds it again. While suppressed, including for popups opened in the meantime:

:::: details What suppressed does, and its limits
- **Nothing shows.** Layers stay composed with their state but are not placed: they are not drawn and accessibility services, tests and the agent bridge see nothing of them. The page is not inert, so a lock screen inside it works.
- **Nothing reaches them.** No pointer, keys or focus, including initial focus and focus traps. A press held while locking never becomes a click. Shortcuts declared in a popup rest.
- **Nothing changes by itself.** Escape, outside presses, focus-out, window blur, Back, triggers and hover timers are refused without calling `onOpenChange`; code (`setOpen`, `close`) still works. A `ToastRegion` below the host hides its toasts, pauses their timers and holds back announcements. Text typed into a number, date or color field is not committed by the lock taking the focus.
- **Back goes to the app.** It is registered through `LocalNavigationEventDispatcherOwner` only, so disabling your owner also silences it.

When `suppressed` turns `false`, focus returns to the element that had it. That is exact for library parts and anything marked with `Modifier.popupReturnTarget()`; an unmarked element of your own is found again only when no other focus group sits between it and the popup's content (and among identical siblings from a loop, it may be the first). Page shortcuts stay paused behind a hidden modal popup, so give your lock screen's own shortcuts `persistent = true`.

Limits:

- **The page is yours.** Suppression hides layers, not the page under them: cover it, and keep it from keys, accessibility and agents as your lock requires. That includes an inline `NavigationMenu` panel.
- **Windows of their own are not hidden:** the platform's `Popup` and `Dialog`, and popups composed outside any `PopupHost`.
- Compose keeps unplaced nodes in the **unmerged** semantics tree, so a test reading it with `useUnmergedTree = true` still finds them, placed nowhere.
- Announcements you make yourself and Back handlers you register inside popup content are not held back.
::::

## Positioning

`PopoverContent` (and `PopupContent`) place the content beside its trigger with `side`, `align`, `sideOffset` (default 4.dp), `alignOffset` and `collisionPadding` (default 8.dp). The content flips to the opposite side when it would not fit and shifts to stay in view; the side it ended on is exposed in the state (`ListPopupState.side` / `align`, `OverlayArrowState`). `anchor` positions it against something other than its trigger. `Modifier.popupAvailableSize(handle)` limits the content to the room the placement left.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsGuidesTest.kt#popover-placement"
```

The test opens it and checks that the content sits right of the trigger, offset by 12dp, with its top edge aligned to the trigger's.

## CompositionLocals inside popups

:::: details Popup content sees the locals of its call site
The host renders popup content above the page, but the content sees the `CompositionLocal`s of the popup's call site, like any other child there, and follows them when they change. A theme above the host:

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsGuidesTest.kt#theme-above-host"
```

The test composes a popover under an extra `CompositionLocalProvider(LocalAccent provides Color.Blue)` placed between the host and the popover, and asserts the popup content reads `Color.Blue`. Library locals that describe the surrounding layout (`Toolbar`, `Menubar`, `InputGroup`) stop at a popup, so a toggle in a popover is not an item of the toolbar around its trigger. `Field` and `Form` do reach inside: a control in a popover within a `Field` binds to that field.
::::

## Building your own popup

When no component fits, bind the popup behavior directly: `rememberPopup(preset)` gives a `PopupHandle`, `Modifier.popupTrigger(handle)` makes an element the trigger (anchor, press, Enter and Space toggle, expanded semantics), and `PopupContent(handle)` renders the content in the host. Presets: `popoverPreset`, `dialogPreset`, `tooltipPreset`, `hoverCardPreset`, `menuPreset` (a `PopupPreset` data class; use `.copy(...)`). `PopupContent(providers = arrayOf(LocalX provides x))` sets locals for the content only:

:::: details Text-field triggers, code-opened popups, custom layers
A trigger that is a text field takes `popupTrigger(handle, openOnArrowKeys = true, observePress = true)`: ArrowDown and ArrowUp open the closed popup, a tap or click opens it without taking the gesture from the field, and the field gets no `Button` role. Give `PopupContent` `initialFocus = PopupInitialFocus.None` so typing goes on in the field.

A popup that code opens (`defaultOpen`, `open()`, a controlled `open`) before any trigger has, belongs to the first trigger composed: that one is expanded and a press on it closes the popup. A press on another trigger takes the popup over without `onOpenChange`, since it stays open. `payload` is unchanged until a trigger or your call provides one.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsGuidesTest.kt#custom-popup"
```

The test focuses the trigger with Tab, opens with Enter, asserts the content saw the re-provided `Color.Green`, and closes with Escape (`true:trigger-press`, `false:escape-key`).

Your own overlay that only needs the shared Escape/outside-press stack can use `rememberLayer(active, modal, closeOnBlur, contains, onDismiss)` with `Modifier.layer(layer)`.

A trigger outside the root takes `Modifier.overlayTrigger(controller)` with the root's controller (Popover, Dialog, AlertDialog, Drawer, HoverCard, Tooltip). An anchored popup whose open trigger leaves composition closes with `anchor-hidden`.
::::

## Animation

Open and close presence is exposed as flags (`startingStyle`, `endingStyle`). With `rememberPopup(animated = true)` the content stays mounted after `open` turns `false` until you call `completeTransition()`. The SDK never animates for you; see [Styling](/guides/styling).

## Testing popups

Wrap the scene in `PopupHost`, put an `outside` element away from the trigger for outside-press tests, and let frames run before asserting a `focus-out` dismissal. See [Testing](/guides/testing).
