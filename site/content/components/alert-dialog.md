---
title: Alert Dialog
description: A modal dialog that interrupts and needs an answer; focus starts on Cancel and an outside press does nothing.
section: components
group: Overlays
order: 30
react: https://ui-sdk.dev/docs/react/components/alert-dialog
---

An alert dialog asks a question that must be answered, typically before something destructive. Compared with [Dialog](/components/dialog) it is always modal, never closes on an outside press, has no sheet presentation, has the `alertdialog` role and moves initial focus to the **first Close part** (put Cancel first). `confirm(options)` with an `OverlayHost` needs no dialog at the call site at all.

## Installation

```kotlin
commonMain.dependencies {
    implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1") // brings ui-sdk-compose and ui-sdk-core
}
```

The library is on no remote Maven repository: use `includeBuild` or publish it to `mavenLocal()` ([Installation](/start/installation)).

```kotlin
import com.mikepenz.uisdk.components.alertdialog.AlertDialog
import com.mikepenz.uisdk.components.alertdialog.CONFIRM_VALUE
import com.mikepenz.uisdk.components.alertdialog.rememberAlertDialogController
```

**Compose it below `UiSdkRoot`** (or a `PopupHost` of your own): the content is rendered by the host, which owns the layer stack and makes the page inert. Without a host it falls back to Compose's `Popup` without modality.

## Composition

```text
AlertDialog
├─ AlertDialogTrigger          alert-dialog-trigger
├─ AlertDialogBackdrop         alert-dialog-backdrop   (presses on it do nothing)
└─ AlertDialogContent          alert-dialog-content    (role alertdialog)
   ├─ AlertDialogTitle         alert-dialog-title
   ├─ AlertDialogDescription   alert-dialog-description
   ├─ AlertDialogShortcut      alert-dialog-shortcut
   └─ AlertDialogClose         alert-dialog-close      (one per answer)
```

## Usage

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#alert-dialog-basic"
```

Opening focuses the first `AlertDialogClose` (here Cancel); Tab stays inside, Escape closes it (reason `escape-key`) and focus returns to the trigger, a press outside does nothing. `value` is what a pending `open()` promise resolves with; `CONFIRM_VALUE` (`"confirm"`) marks the answer `confirm` reads as `true`.

A Close part can also run a suspending `onAction`, exactly as on [Dialog](/components/dialog): the dialog stays open and pending, then closes with `action`.

### `confirm(options)` and the `OverlayHost`

Compose one `OverlayHost` in the app, inside the `PopupHost` and your theme, and give it the parts of an alert dialog. After that, `confirm(ConfirmOptions(title, description, confirmLabel, cancelLabel, destructive))` asks from any coroutine and returns the answer. Give the confirm button `value = CONFIRM_VALUE` and put Cancel first, so that it is focused. To keep an [agent](/agents/bridge) from answering a question by itself, set `ConfirmOptions(agentConfirm = "...")`: the host composes the dialog, so a mark around the call does not reach it.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#overlay-host"
```

It answers `true` only through the confirm button. Escape, Cancel, an aborted `AbortSignal`, no host, and a host that leaves the composition all answer `false`. Questions are queued, and canceling the calling coroutine withdraws one. The host takes no room in your layout; with two hosts composed for the same overlays, the first one shows.

`confirm(options)` and `OverlayHost()` use the shared `overlays`. `Overlays()` makes a separate queue and host, for a second window or a test. `overlays.mount { unmount -> ... }` has the host compose UI of your own until `unmount()` (or `overlays.unmount(id)`), and returns its id.

### Keeping content alive and exit animations

`AlertDialogContent(keepMounted = true)` keeps the closed content composed (hidden from pointer, focus and accessibility). With `animated = true` closing keeps the content with `endingStyle` set until `completeTransition()`. Both work as on [Dialog](/components/dialog#exit-animations).

## Own elements

Every part that has an element takes `render`, which draws that element with your own composable: put the given `modifier` on exactly one element and call `content` inside it (`PartRender<S>`, where `S` is the state the part's `content` gets). That element is then this part of this instance: slot, role, state, keys, press and focus come with the `modifier`, so give it no click or focus of its own. The part's `modifier` parameter, and marks in it such as `agentSecret()`, stay on a node around your element. `AlertDialog` itself has no element, so it has none. A part of your own is a composable on the part's scope, which has the controller API as `api`. See [Build your own component](/guides/build-your-own-component).

## Styling

`AlertDialog` itself is no element: it adds no layout node and has no slot, so your layout holds only the trigger and the other parts you place (the content is rendered by the `PopupHost`). Its `content` lambda receives `AlertDialogState`: `open`, `payload`, `pending`, `nested`, `nestedOpen`, `stack`.

| Slot | Part | What to read in `content` |
|---|---|---|
| `alert-dialog-trigger` | `AlertDialogTrigger` | `OverlayTriggerState` (`open`, `closed`, `disabled`, `interaction`) |
| `alert-dialog-backdrop` | `AlertDialogBackdrop` | `OverlayBackdropState` (`open`, `nested`, `nestedOpen`, `interactive`) |
| `alert-dialog-content` | `AlertDialogContent` | `OverlayContentState` (`AlertDialogContentState`, fields as on the [Popover](/components/popover) page) |
| `alert-dialog-title`, `alert-dialog-description` | parts | plain content |
| `alert-dialog-shortcut` | `AlertDialogShortcut` | `OverlayShortcutState.text` |
| `alert-dialog-close` | `AlertDialogClose` | `OverlayCloseState`: `pending`, `error`, `disabled`, `interaction` |

## API Reference

### AlertDialog

| Parameter | Type | Default | Description |
|---|---|---|---|
| `open` | `Boolean?` | `null` | Controlled state. |
| `defaultOpen` | `Boolean` | `false` | Initial state. |
| `onOpenChange` | `((Boolean, ChangeDetails<AlertDialogReason>) -> Unit)?` | `null` | `(open, details)` before it applies; `details.returnValue` is the pressed Close part's `value`. |
| `onOpenChangeComplete` | `((Boolean) -> Unit)?` | `null` | After the change finished. |
| `onPayloadChange` | `((Any?, ChangeDetails<PopupReason>) -> Unit)?` | `null` | A new payload, before it applies; `details.cancel()` keeps the previous one. |
| `dismissible` | `Boolean` | `true` | `false` refuses Escape. |
| `onDismissAttempt` | `((ChangeDetails<AlertDialogReason>) -> Unit)?` | `null` | Hears refused dismissals. |
| `pendingAnnouncement` | `String?` | `null` | Announced when a Close action runs longer than 1 s. |
| `controller` | `Controller<OverlayApi>?` | `null` | Open and close from code (see [Popover](/components/popover)). |
| `animated` | `Boolean` | `false` | The content stays through an exit animation until `completeTransition()`. |
| `content` | `@Composable AlertDialogScope.(AlertDialogState) -> Unit` | required | The parts. |

`AlertDialogReason` is a typealias of `PopupReason` (an outside press never occurs). It is always modal: there is no `modal`, `closeOnOutsidePress` or `presentation` parameter.

### Parts

| Part | Parameters |
|---|---|
| `AlertDialogTrigger` | `modifier`, `id = "trigger"`, `disabled = false`, `focusableWhenDisabled = false`, `payload = null`, `shortcut: String? = null`, `content: (OverlayTriggerState) -> Unit` |
| `AlertDialogBackdrop` | `modifier`, `content: (OverlayBackdropState) -> Unit = {}` |
| `AlertDialogContent` | `modifier`, `initialFocus: PopupInitialFocus? = null` (null: the first Close part), `finalFocus: PopupFinalFocus = Trigger`, `keepMounted = false`, `content: (AlertDialogContentState) -> Unit` |
| `AlertDialogTitle` / `AlertDialogDescription` | `modifier`, `text: String? = null`, `content: () -> Unit = {}` |
| `AlertDialogClose` | `modifier`, `value: Any? = null`, `disabled = false`, `onAction: (suspend (ChangeSource) -> Unit)? = null`, `content: (OverlayCloseState) -> Unit` |
| `AlertDialogShortcut` | `shortcut: String`, `modifier`, `content: (OverlayShortcutState) -> Unit` |

### Overlays (`com.mikepenz.uisdk.components.overlay`)

| Member | Description |
|---|---|
| `suspend confirm(options: ConfirmOptions, signal: AbortSignal? = null): Boolean` | Asks through the shared `overlays`. |
| `ConfirmOptions(title, description = null, confirmLabel = null, cancelLabel = null, agentConfirm = null, destructive = false)` | What is asked; `destructive` is for the host to style the confirm button; `agentConfirm` is why an agent needs approval for this dialog. |
| `CONFIRM_VALUE: String` | `"confirm"`, the `value` of the confirming Close part. |
| `OverlayHost(overlays = overlays, confirm: AlertDialogScope.(ConfirmOptions) -> Unit)` | Shows the questions and what is mounted. |
| `Overlays()`, `overlays: Overlays` | A new instance, and the shared one. |
| `Overlays.confirm(options, signal)`, `mount(content: (unmount: () -> Unit) -> Unit): String`, `unmount(id): Boolean`, `hasHost` | |

## Accessibility

Role `alertdialog` (`PopupSemantics.Role = "alertdialog"`), `PopupSemantics.Modal = true`, title as `paneTitle`, description as `uiDescription`; the page behind is inert. Focus starts on the first Close part so the safe answer is one keypress away.

### Keyboard

| Key | Effect |
|---|---|
| Enter / Space on the trigger | Opens it, focus on the first Close part. |
| Tab / Shift+Tab | Stay inside the dialog. |
| Escape | Closes it (reason `escape-key`), focus returns to the trigger. |
| Outside press | Nothing. |

## Differences from ui-sdk React

- `createConfirm()` is `confirm(options)`, or `Overlays.confirm` on an instance of your own. The parts are given to `OverlayHost`, as nothing here draws a default dialog, and it answers `false` without a host.
- No `inline`, `container` or `AlertDialogViewport`; no sheet presentation (as in React) and no `modal` / `closeOnOutsidePress` parameters.
- `createAlertDialogController()` is `rememberAlertDialogController()`; payload and return value are `Any?`.

ui-sdk React reference: https://ui-sdk.dev/docs/react/components/alert-dialog
