---
title: Toast
description: Queued notifications with timers, swipe and Escape dismissal, actions, promises and live-region announcements.
section: components
group: Overlays
order: 70
react: https://ui-sdk.dev/docs/react/components/toast
---

Toasts are short notifications that disappear on their own. Here the **queue** and the **region** are separate: a `Toaster` (the shared `toaster`, or a `Toaster()` of your own) owns which toasts exist, their timers, pausing, dismissal reasons, pending actions and announcements; `ToastRegion` renders the showing toasts, places the stack, pauses timers while the pointer or keyboard focus is inside and handles swipe and Escape. You call `toaster.show(...)` / `success(...)` / `promise(...)` from anywhere that holds the toaster.

## Installation

```kotlin
commonMain.dependencies {
    implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1") // brings ui-sdk-compose and ui-sdk-core
}
```

The library is on no remote Maven repository: use `includeBuild` or publish it to `mavenLocal()` ([Installation](/start/installation)).

```kotlin
import com.mikepenz.uisdk.components.toast.ToastRegion
import com.mikepenz.uisdk.components.toast.ToastOptions
import com.mikepenz.uisdk.components.toast.Toaster
```

**Composition root.** Unlike the other overlays, `ToastRegion` is not a popup: it is a `Box` that fills its parent and aligns the stack to a corner or edge, so place it as a sibling above your content inside a `Box`. The named region (slot `toast-region`, `label`) is the stack inside that box: a named element as large as the window would take everything behind it out of TalkBack and VoiceOver. It does not need a `PopupHost`; under `UiSdkRoot`, pass it as `toastRegion` to keep toasts above dialogs. The region announces new toasts through the nearest `Announcer` (it creates its own live regions when none is provided).

## Composition

```text
ToastRegion(toaster)         slot toast-region   (side, align, maxVisible, expanded, ...)
└─ content(item, state)      called once per showing toast
   └─ Toast(item)            toast             (focusable; named by title, described by description)
      ├─ ToastTitle          toast-title
      ├─ ToastDescription    toast-description
      ├─ ToastAction         toast-action
      ├─ ToastClose          toast-close
      └─ ToastProgress       toast-progress
```

`Toast` is a member of `ToastRegionScope`, the toast parts are members of `ToastScope`.

## Usage

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#toast-basic"
```

A toast lives 5 s by default (`Toaster(defaultDuration = ...)`, or `ToastOptions.duration`; `Duration.INFINITE` keeps it until dismissed) and is dismissed with a `ToastReason`, reported to `ToastOptions.onDismiss` before it applies (`details.cancel()` keeps it; a canceled `timeout` restarts the countdown):

| Reason | Meaning |
|---|---|
| `Timeout` (`timeout`) | Its duration elapsed. |
| `ClosePress` (`close-press`) | A Close part was pressed. |
| `Swipe` (`swipe`) | A swipe toward the region's side or aligned edge dismissed it. |
| `EscapeKey` (`escape-key`) | Escape dismissed the focused toast; focus moves to the next toast. |
| `Action` (`action`) | Its action finished (and `dismiss` was on). |
| `Imperative` (`imperative`) | Code called `toaster.dismiss(...)`. |

Timers pause while the pointer is over the region (`pauseOnHover`), keyboard focus is inside it (in both cases also in a popup opened from a toast), the window is not focused (`pauseOnWindowBlur`), a toast is being swiped or one of its buttons is pending. A toast that is not `dismissible` ignores swipe and Escape (Close parts, timers and `dismiss()` still work).

### Actions

`ToastActionSpec(label, onAction, href, dismiss)` is the action button: a suspending `onAction` keeps the toast open and the button pending (further presses are ignored, the part reads `Busy`); when it returns the toast is dismissed with `action` unless `dismiss = false`; if it throws, the error is in `ToastActionState.error`. `ToastCancelSpec(label, onAction)` is the close button's label and handler: `onAction` runs (pending) before the toast closes with `close-press`.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#toast-action"
```

A part can override what its press runs: `ToastAction(onAction = ..., dismiss = false)` and `ToastClose(onAction = ...)` replace the handler of the spec (pending and error state work the same).

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsP2Test.kt#p2-toast-parts"
```

### Promises

`toaster.promise(block, loading, success, error)` shows a loading toast (it stays until updated), runs `block` on the toaster's scope and turns the **same toast** into a success or error toast built from the result. A toast dismissed while loading stays closed. `toaster.update(id, ToastPatch(...))` and `show(ToastOptions(id = ...))` of an existing id change a toast in place and restart its timer.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#toast-promise"
```

### Placement and stacking

`side` is `ToastSide.Top` or `Bottom` (default), `align` is `Align.Start`, `Center` or `End` (default; `Start`/`End` follow the layout direction). `maxVisible` (default 3) toasts show at a time: the newest ones by arrival, older ones wait with their timers stopped and take a freed place. The swipe directions that dismiss follow the placement (toward the side, and toward an aligned edge).

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#toast-stack"
```

### Keyboard access

Inside the region, F6 (`shortcutKey`) moves focus to the newest toast and, pressed again, away; Tab walks the toasts and their buttons. Inside a `ShortcutHost` an F key does this from anywhere, except from a text field and behind a modal popup. Without a host, or to have it work from a text field, put `Modifier.toastShortcut(controller)` on a root element that holds focus (key events reach only the focused element), with the controller you hand to the region:

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#toast-keyboard"
```

The controller is read when the key is pressed, so it can be bound in composition. There is also `Modifier.toastShortcut(region: ToastRegionApi, key = Key.F6)` for code that already holds the API.

> Announcements: new toasts are announced through the live regions of the nearest `Announcer` (polite, errors assertive). Those live-region nodes contain the text of every toast, including queued ones, so a test that looks for a title anywhere in the tree will also find it there; look inside the `toast` slot instead.

### Your own region

`ToastRegion` is one region built on the public `Toaster`. To build another, lay out `toaster.visible` and report what happens to it. `ToastRegion` uses nothing more than this, so yours can do what it does:

- **Above popups:** pass it to `UiSdkRoot(toastRegion = ...)`, or wrap it in `TopLayer` inside your `PopupHost`, and mark the stack `persistentLayer()`.
- **F6:** move focus with `LocalLayerHost.current.focusPersistent { requester.requestFocus() }`, which also leaves a modal popup.
- **Popups opened from a toast:** wrap the toasts in `ObservePopups` and count the pointer or focus there as inside the region.
- **A locked app:** `toaster.setSuppressed(layers.suppressed)` holds the timers.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsToastTest.kt#toast-own-region"
```

## Own elements

Every part takes `render`, which draws its element with your own composable: put the given `modifier` on exactly one element and call `content` inside it (`PartRender<S>`, where `S` is the state the part's `content` gets). That element is then this part of this instance: slot, role, state, keys, press and focus come with the `modifier`, so give it no click or focus of its own. The part's `modifier` parameter, and marks in it such as `agentSecret()`, stay on a node around your element. A part of your own is a composable on the part's scope, which has the controller API as `api`. See [Build your own component](/guides/build-your-own-component).

## Styling

| Slot | Part | What to read in `content` |
|---|---|---|
| `toast-region` | `ToastRegion` | `ToastRegionState`: `side`, `align`, `expanded`, `count`, `frontHeight`, `stackHeight` |
| `toast` | `Toast` | `ToastState`: `item`, `type`, `index` (`--toast-index`), `front`, `expanded`, `paused`, `swiping`, `swipeDirection`, `swipeOffset`, `pending`, `startingStyle`, `endingStyle`, `height`, `offset` (`--toast-offset`), `interaction` |
| `toast-title`, `toast-description` | parts | `ToastTitleState.text`, `ToastDescriptionState.text`; render nothing when the toast has none |
| `toast-action` | `ToastAction` | `ToastActionState`: `label`, `href`, `pending`, `error`, `interaction`; renders nothing without an action |
| `toast-close` | `ToastClose` | `ToastCloseState`: `label` (the cancel label), `pending`, `error`, `interaction` |
| `toast-progress` | `ToastProgress` | `ToastProgressState`: `fraction` (share of the duration left when the timer last changed), `remaining`, `paused`, `duration`; renders nothing for persistent toasts |

Animate a progress bar from `fraction` to 0 over `remaining` while `paused` is false; `ToastProgress` re-reads the clock only when something changed (pause, resume, update), so it never keeps the composition busy. `ToastItem` has `id`, `title`, `description`, `type`, `duration`, `priority`, `action`, `cancel`, `dismissible`, `data` and `persistent`. Moving and fading toasts with the stack index and offset is the design layer's job.

Pressing a toast, or moving focus into it, dismisses no popup, and the F6 shortcut reaches the toasts from inside a modal dialog. With `UiSdkRoot(toastRegion = ...)` the toasts are drawn above everything, and popups opened inside a toast above the toasts.

## API Reference

### Toaster, toaster and toast()

`Toaster(defaultDuration: Duration = 5.seconds, exitDuration: Duration = Duration.ZERO, scheduler: Scheduler? = null, scope: CoroutineScope? = null)` is constructed anywhere, a ViewModel included, and called on the main thread. `toast(title, description)` and `toast(options)` show on the shared `toaster`, which `ToastRegion()` shows unless given another. Without a `scheduler` and `scope`, both come from the region: toasts wait, unexpired, and `promise` work starts once one is composed; started work is not canceled when it leaves. `exitDuration` keeps a dismissed toast as `leaving` for that long (an exit animation). Inject a manual `scheduler` for deterministic tests. A region of your own calls `toaster.attach(scope)` and the function it returns when it leaves.

| Member of `Toaster` | Description |
|---|---|
| `show(options: ToastOptions): String` | Shows a toast, returns its id; an existing `id` updates that toast. |
| `show(title, description = null)`, `success`, `info`, `warning`, `error`, `loading` | Convenience forms (`error` is assertive; `loading` stays until updated). |
| `update(id, patch: ToastPatch): Boolean` | Changes a showing toast and restarts its timer. |
| `promise(block, loading, success, error): String` | See above; `ToastMessage.Text(title, description)` or `ToastMessage.Options(options)`. |
| `dismiss(id = null, reason = Imperative, source = Programmatic): Boolean` | One toast, or all when `id` is null. |
| `toasts`, `visible`, `queued(id)` | All toasts newest first, the showing ones, whether one waits. Observable. |
| `expanded`, `paused`, `isPaused(id)`, `leaving(id)`, `swiping(id)`, `swipeDirection(id)` | Region state per toast. Observable. |
| `actionState(id)`, `closeState(id)`, `remaining(id)` | Button progress (`ToastButtonState(pending, error)`) and time left. |
| `maxVisible`, `pauseOnHover`, `pauseOnWindowBlur`, `keepExpanded` | Set by the region from its parameters. |
| `pressAction`, `pressClose`, `setPointerInside`, `setFocusInside`, `setWindowActive`, `setSwiping`, `swipeDismiss`, `drainAnnouncements`, `dispose` | Used by the region; public for custom regions. |

### ToastOptions

| Field | Type | Default |
|---|---|---|
| `title`, `description` | `String?` | `null` |
| `id` | `String?` | `null` (generated) |
| `type` | `ToastType` | `Default` (`Default, Success, Info, Warning, Error, Loading`) |
| `duration` | `Duration?` | `null` (the toaster's) |
| `priority` | `ToastPriority?` | `null` (`Assertive` for errors, else `Polite`) |
| `action` | `ToastActionSpec?` | `null` |
| `cancel` | `ToastCancelSpec?` | `null` |
| `dismissible` | `Boolean` | `true` |
| `data` | `Any?` | `null` |
| `onDismiss` | `((ChangeDetails<ToastReason>) -> Unit)?` | `null` |

`ToastPatch` has the same fields except `id` (all nullable; `null` leaves a field).

### ToastRegion

| Parameter | Type | Default | Description |
|---|---|---|---|
| `toaster` | `Toaster` | required | The queue. |
| `modifier` | `Modifier` | `Modifier` | The region always fills its parent. |
| `side` | `ToastSide` | `Bottom` | `Top` or `Bottom`. |
| `align` | `Align` | `End` | `Start`, `Center`, `End`. |
| `maxVisible` | `Int` | `3` | Toasts shown at once. |
| `expanded` | `Boolean` | `false` | Keep the stack expanded. |
| `shortcutKey` | `Key?` | `Key.F6` | Focus toggle; from anywhere under a `ShortcutHost` (F keys), else while focus is inside the region; `null` disables. |
| `pauseOnHover` | `Boolean` | `true` | Pause timers while the pointer is over the region. |
| `pauseOnWindowBlur` | `Boolean` | `true` | Pause timers while the window is unfocused. |
| `pendingAnnouncement` | `String?` | `null` | Spoken when a button stays pending for 1 s. |
| `label` | `String` | `ScreenReaderStrings.notifications` | Accessible name of the region. |
| `controller` | `Controller<ToastRegionApi>?` | `null` | `focusNewest()`, `toggleFocus()`, `hasFocus`. |
| `content` | `@Composable ToastRegionScope.(ToastItem, ToastRegionState) -> Unit` | required | Call `Toast(item)` for each item. |

`Toast(item, modifier, content: @Composable ToastScope.(ToastState) -> Unit)`; `ToastTitle(modifier, content: (ToastTitleState) -> Unit)`, `ToastDescription` likewise with `ToastDescriptionState`, `ToastAction(modifier, onAction: (suspend (ChangeSource) -> Unit)? = null, dismiss: Boolean? = null, content: (ToastActionState) -> Unit)`, `ToastClose(modifier, onAction: (suspend (ChangeSource) -> Unit)? = null, content: (ToastCloseState) -> Unit)`, `ToastProgress(modifier, content: (ToastProgressState) -> Unit)`. Specs: `ToastActionSpec(label, onAction: (suspend () -> Unit)? = null, href: String? = null, dismiss: Boolean = true)`, `ToastCancelSpec(label, onAction: (suspend () -> Unit)? = null)`.

Swipe helpers: `dismissingDirections(side, align, rtl)`, `resolveToastSwipe(dx, dy, vx, vy, width, height, side, align, rtl)`, constants `TOAST_SWIPE_MIN_DISTANCE` (40 px), `TOAST_SWIPE_FRACTION` (0.35 of the toast), `TOAST_SWIPE_FLICK_VELOCITY` (0.5 px/ms); `ToastSwipeDirection` is `Up, Down, Left, Right`.

## Accessibility

Each toast is focusable, named by its title (`contentDescription`), described by its description (`uiDescription`), has the toast type as state description and a polite or assertive live-region mode by priority. The region has the accessible name `label`. New toasts are announced through the `Announcer`'s polite and assertive live regions (errors assertive); the region itself is not a live region.

### Keyboard

| Key | Effect |
|---|---|
| F6 (`shortcutKey`) | Focuses the newest toast, then moves focus away. From anywhere under a `ShortcutHost`, see above. |
| Tab / Shift+Tab | Walk the toasts and their action and close buttons. |
| Escape on a focused toast | Dismisses it (`escape-key`) and focuses the next toast (or clears focus). |
| Enter / Space on a button | Presses it. |

Pointer and touch: drag toward the region's side to dismiss (a short drag, or a drag away from the side, snaps back).

## Differences from ui-sdk React

- `toast()` needs a `ToastRegion` you place yourself (the `OverlayHost` of [Alert Dialog](/components/alert-dialog) shows confirmations, not toasts).
- Parts are `ToastRegionScope.Toast` and `ToastScope` members; `ToastAction` / `ToastClose` take their label and default behavior from the toast's `ToastActionSpec` / `ToastCancelSpec`, and their `onAction` / `dismiss` / `action` parameters override it.
- `shortcutKey` is a `Key` (React `shortcut`); without a `ShortcutHost` the app-wide binding is a modifier you attach (see above).
- No CSS variables: stack index, offset, heights and swipe offset are `ToastState` / `ToastRegionState` fields.

ui-sdk React reference: https://ui-sdk.dev/docs/react/components/toast
