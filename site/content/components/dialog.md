---
title: Dialog
description: A modal task that holds focus, makes the page inert and returns focus when it closes.
section: components
group: Overlays
order: 20
react: https://ui-sdk.dev/docs/react/components/dialog
---

A dialog interrupts the page for one task: editing a profile, confirming a change, filling in a form. It is centered in the `PopupHost`, makes the page inert, keeps Tab inside, closes on Escape and returns focus to the trigger. Close parts can run a suspending action first (a save) and report its progress. For a dialog that must be answered use [Alert Dialog](/components/alert-dialog); for a sheet that slides in from an edge use [Drawer](/components/drawer).

## Installation

```kotlin
commonMain.dependencies {
    implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1") // brings ui-sdk-compose and ui-sdk-core
}
```

The library is on no remote Maven repository: use `includeBuild` or publish it to `mavenLocal()` ([Installation](/start/installation)).

```kotlin
import com.mikepenz.uisdk.components.dialog.Dialog
import com.mikepenz.uisdk.components.overlay.OverlayModal
import com.mikepenz.uisdk.components.dialog.rememberDialogController
import com.mikepenz.uisdk.core.popup.Presentation
```

**Compose it below `UiSdkRoot`** (or a `PopupHost` of your own). The dialog content is rendered by the nearest `PopupHost` (above the page, with the shared layer stack, backdrop and inert page). Without a host it falls back to Compose's `Popup` without modality, a shared layer stack or window-blur dismissal.

## Composition

```text
Dialog
├─ DialogTrigger            dialog-trigger
├─ DialogBackdrop           dialog-backdrop    (the dim layer; an outside press)
└─ DialogViewport           dialog-viewport    (optional: lays out and scrolls the content)
   └─ DialogContent         dialog-content     (centered in the host)
      ├─ DialogTitle        dialog-title
      ├─ DialogDescription  dialog-description
      ├─ DialogShortcut     dialog-shortcut
      └─ DialogClose        dialog-close
```

## Usage

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#dialog-basic"
```

Enter or a click on the trigger opens it and focus lands on the first focusable element (`initialFocus` overrides). Tab and Shift+Tab wrap inside; the page behind is marked inert (`InertKey`) and screen readers find nothing of it. Escape or a press on the backdrop closes it with `escape-key` / `outside-press`; focus returns to the trigger (`finalFocus` overrides). `DialogTitle(text = ...)` becomes the pane title, `DialogDescription(text = ...)` the `uiDescription`.

### Guarding dismissal

`dismissible = false` refuses Escape and outside presses; `onDismissAttempt` hears each refused one (reason `escape-key` or `outside-press`). Close parts and the controller still close it.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#dialog-guard"
```

`closeOnOutsidePress = false` only turns off the outside press; Escape and Close parts keep working.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#dialog-outside"
```

### A Close action that runs asynchronously

`DialogClose(onAction = { ... })` keeps the dialog open and **pending** while the suspending action runs: `OverlayCloseState.pending` is true, the part reads `Busy` in its state description, and Escape, outside presses and a second press are refused. When the action returns the dialog closes with reason `action`; when it throws, it stays open and the exception is in `OverlayCloseState.error`. `pendingAnnouncement` is announced when the action runs longer than a second.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#dialog-async"
```

### Nested dialogs

A dialog inside a `DialogContent` is nested: Escape closes only the innermost one, `DialogContentState.nestedOpen` / `stack` describe what is open, and closing the parent closes its children with reason `parent-close`.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#dialog-nested"
```

### Opening from code and awaiting the result

`OverlayApi.open(payload)` opens the dialog and returns a `Deferred<PopupResult>` that resolves once, when it closes, with the reason and the `value` of the Close part that was pressed. On a dialog that is open already, a `payload` replaces the current one.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#dialog-promise"
```

### Sheet presentation

`presentation = Presentation.Sheet` places the content flush with the bottom edge of the host instead of centering it (`Auto` does so on narrow touch screens). A downward drag dismisses it with reason `swipe`; a short drag springs back, and with `dismissible = false` it always does and `onDismissAttempt` hears `swipe`. `DialogContentState.sheetProgress` / `dragging` and `OverlayBackdropState.dim` / `dragging` follow the drag. Scrollable children keep their own drags; for snap points use [Drawer](/components/drawer).

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#dialog-sheet"
```

A sheet with a dimmed backdrop that follows the drag:

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsP2Test.kt#p2-dialog-sheet"
```

### Viewport: dialogs taller than the window

`DialogViewport` fills the host around the `DialogContent` it wraps and takes over its placement (centered, or at the bottom edge as a sheet). Make it scroll and a long dialog stays reachable. A press on the empty viewport is still an outside press.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsP2Test.kt#p2-dialog-viewport"
```

### Keeping content alive

`DialogContent(keepMounted = true)` keeps the closed content composed but not placed, focusable or in the accessibility tree, so its state survives closing (see the [Popover](/components/popover) example). It needs a `PopupHost`.

### Exit animations

With `animated = true` closing keeps the content composed with `endingStyle` set until you call `completeTransition()`. The SDK does not run or detect animations: animate from `startingStyle` / `endingStyle` and `transformOrigin`, then complete.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsP2Test.kt#p2-dialog-animated"
```

### Elements that stay usable over a modal dialog

`PersistentLayer` draws its content above every popup and layer of the `PopupHost` and keeps it pressable and focusable while a dialog is modal; pressing it does not dismiss anything. `Modifier.persistentLayer()` only exempts an element already on screen from outside-press and focus-out dismissal.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsP2Test.kt#p2-persistent-layer"
```

## Own elements

Every part that has an element takes `render`, which draws that element with your own composable: put the given `modifier` on exactly one element and call `content` inside it (`PartRender<S>`, where `S` is the state the part's `content` gets). That element is then this part of this instance: slot, role, state, keys, press and focus come with the `modifier`, so give it no click or focus of its own. The part's `modifier` parameter, and marks in it such as `agentSecret()`, stay on a node around your element. `Dialog` itself has no element, so it has none. A part of your own is a composable on the part's scope, which has the controller API as `api`. See [Build your own component](/guides/build-your-own-component).

## Styling

`Dialog` itself is no element: it adds no layout node and has no slot, so your layout holds only the trigger and the other parts you place (the content is rendered by the `PopupHost`). Its `content` lambda receives `DialogState`: `open`, `modal`, `presentation`, `payload`, `pending`, `nested`, `nestedOpen`, `stack`.

| Slot | Part | What to read in `content` |
|---|---|---|
| `dialog-trigger` | `DialogTrigger` | `OverlayTriggerState`: `open`, `closed`, `disabled`, `interaction` |
| `dialog-backdrop` | `DialogBackdrop` | `OverlayBackdropState`: `open`, `nested`, `nestedOpen`, `interactive` (true when the dialog is not modal), `dim`, `dragging`, `startingStyle`, `endingStyle` |
| `dialog-content` | `DialogContent` | `OverlayContentState` (`DialogContentState`): `open`, `closed`, `modal`, `nested`, `nestedOpen`, `stack` (`--dialog-stack`), `payload`, `presentation`, `startingStyle`, `endingStyle`, `transformOrigin`, `sheetProgress`, `dragging`, `instant`, `pending`, `placement`, `side`, `align` |
| `dialog-title`, `dialog-description` | `DialogTitle`, `DialogDescription` | plain content |
| `dialog-shortcut` | `DialogShortcut` | `OverlayShortcutState.text` |
| `dialog-close` | `DialogClose` | `OverlayCloseState`: `pending`, `error`, `disabled`, `interaction` |

The backdrop and the content draw nothing: size, color and shape them with `Modifier` (the examples use `Modifier.background`). `startingStyle` / `endingStyle` flag the first and the leaving frame for your own animation.

## API Reference

### Dialog

| Parameter | Type | Default | Description |
|---|---|---|---|
| `open` | `Boolean?` | `null` | Controlled state. |
| `defaultOpen` | `Boolean` | `false` | Initial state when uncontrolled. |
| `onOpenChange` | `((Boolean, ChangeDetails<DialogReason>) -> Unit)?` | `null` | `(open, details)` before it applies; `details.cancel()` refuses, `details.returnValue` is what a closing part handed back. |
| `onOpenChangeComplete` | `((Boolean) -> Unit)?` | `null` | After the change finished. |
| `onPayloadChange` | `((Any?, ChangeDetails<PopupReason>) -> Unit)?` | `null` | A new payload, before it applies; `details.cancel()` keeps the previous one. |
| `modal` | `OverlayModal` | `True` | `True`: inert page and focus trap. `TrapFocus`: Tab trap only. `False`: neither. |
| `closeOnOutsidePress` | `Boolean` | `true` | Whether an outside press closes it. |
| `presentation` | `Presentation` | `Popover` | `Sheet` puts the content at the bottom edge; `Auto` does so on narrow touch screens. |
| `dismissible` | `Boolean` | `true` | `false` refuses Escape and outside presses. |
| `onDismissAttempt` | `((ChangeDetails<DialogReason>) -> Unit)?` | `null` | Hears refused dismissals. |
| `pendingAnnouncement` | `String?` | `null` | Announced when a Close action runs longer than 1 s. |
| `controller` | `Controller<OverlayApi>?` | `null` | See the [Popover](/components/popover) page for `OverlayApi`. |
| `animated` | `Boolean` | `false` | The content stays through an exit animation until `completeTransition()`. |
| `content` | `@Composable DialogScope.(DialogState) -> Unit` | required | The parts. |

`DialogReason` is a typealias of `PopupReason` (reasons used here: `trigger-press`, `close-press`, `outside-press`, `escape-key`, `parent-close`, `back`, `action`, `shortcut`, `swipe`, `imperative`; the full table is on the [Popover](/components/popover) page).

### Parts

| Part | Parameters |
|---|---|
| `DialogTrigger` | `modifier`, `id = "trigger"`, `disabled = false`, `focusableWhenDisabled = false`, `payload: Any? = null`, `shortcut: String? = null`, `content: (OverlayTriggerState) -> Unit` |
| `DialogBackdrop` | `modifier`, `content: (OverlayBackdropState) -> Unit = {}` |
| `DialogViewport` | `modifier`, `contentAlignment = Alignment.Center` (a sheet is at the bottom), `content: () -> Unit` |
| `DialogContent` | `modifier`, `initialFocus: PopupInitialFocus = Auto`, `finalFocus: PopupFinalFocus = Trigger`, `keepMounted = false`, `content: (DialogContentState) -> Unit` |
| `DialogTitle` | `modifier`, `text: String? = null`, `content: () -> Unit = {}` |
| `DialogDescription` | `modifier`, `text: String? = null`, `content: () -> Unit = {}` |
| `DialogClose` | `modifier`, `value: Any? = null`, `disabled = false`, `onAction: (suspend (ChangeSource) -> Unit)? = null`, `content: (OverlayCloseState) -> Unit` |
| `DialogShortcut` | `shortcut: String`, `modifier`, `content: (OverlayShortcutState) -> Unit` |

`OverlayModal` is `False`, `TrapFocus`, `True`. The controller type `OverlayApi` has `isOpen`, `payload`, `setOpen`, `open`, `close`, `toggle`, `focus`, `completeTransition` (table on the Popover page).

## Accessibility

Content: dialog role (`PopupSemantics.Role = "dialog"`), `paneTitle` from the title, `uiDescription` from the description, `PopupSemantics.Modal` and, while modal, `SemanticsProperties.IsDialog`; the rest of the tree, a dialog under this one included, carries `InertKey` and is hidden from screen readers. On iOS and web the semantics of what is hidden are cleared from the merged tree, so a test there finds it with `useUnmergedTree = true`. The trigger exposes `PopupSemantics.Expanded` / `HasPopup`. Close parts have role button and the state description `Busy` while an action runs.

### Keyboard

| Key | Effect |
|---|---|
| Enter / Space on the trigger | Opens it; focus moves to the first focusable element. |
| Tab / Shift+Tab | Stay inside the content (wrap), for `True` and `TrapFocus`. |
| Escape | Closes the topmost dialog (reason `escape-key`) and restores focus to the trigger; refused while pending or not dismissible. |
| `shortcut` on the trigger | Toggles it while the trigger has focus, and under a `ShortcutHost` from anywhere (see Popover). |

## Differences from ui-sdk React

- No `inline` or `container`; the host always renders the content. `persistentElements` is `Modifier.persistentLayer()` / `PersistentLayer`.
- `createDialogController<Payload, Result>()` is `rememberDialogController()` with an untyped `Any?` payload and return value.
- `form method="dialog"` return values do not exist; use `DialogClose(value = ...)`.
- Exit transitions are not detected: an `animated` dialog waits for `completeTransition()`.
- `OverlayHost` and `confirm(options)` are on the [Alert Dialog](/components/alert-dialog) page; `overlays.mount` shows a dialog of your own from code.
- No `--keyboard-inset` / `--visual-viewport-*` variables.

ui-sdk React reference: https://ui-sdk.dev/docs/react/components/dialog
