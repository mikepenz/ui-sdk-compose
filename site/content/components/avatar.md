---
title: Avatar
description: Show an image with a fallback while it loads or if it fails.
section: components
group: Data display
order: 22
react: https://ui-sdk.dev/docs/react/components/avatar
---

# Avatar

Use an Avatar for a person or a team, like in a comment, a member list or an account menu. It shows initials or an icon until the image loads, and keeps
showing them if the image fails. The SDK does **not** decode images: `AvatarImage` hosts whatever your image loader draws and you report back with
`onLoad()` / `onError()`; the Avatar shares that loading status with its image and fallback parts.

## Installation

```kts
// build.gradle.kts, commonMain.dependencies
implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1")
```

```kotlin
import com.mikepenz.uisdk.components.avatar.Avatar
import com.mikepenz.uisdk.components.avatar.AvatarLoadingStatus
import com.mikepenz.uisdk.components.avatar.AvatarReason
```

`ChangeDetails` comes from `com.mikepenz.uisdk.core.change`.

## Composition

```text
Avatar                  Avatar(modifier, onLoadingStatusChange) { state -> ... }     slot avatar
├── AvatarImage         AvatarScope.AvatarImage(source) { state -> ... }              slot avatar-image
└── AvatarFallback      AvatarScope.AvatarFallback(delay) { state -> ... }          slot avatar-fallback
```

- `Avatar` owns the loading status (`Idle`, `Loading`, `Loaded`, `Error`) and reports changes.
- `AvatarImage(source)` takes any key that identifies the image (a URL string, a resource, ...). Its `content` is an `AvatarImageScope` extension: draw the image
  with your loader and call `onLoad()` or `onError()` (only meaningful while the status is `Loading`). With `source = null` the part is not composed and the
  status is `Error`.
- `AvatarFallback` is composed only while no image is displayed.

## Usage

The sample loader is a suspend function returning whether the load succeeded; replace it with Coil, Kamel or your own.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#avatar-basic"
```

The status moves `Idle -> Loading -> Loaded | Error`. A new `source` restarts at `Loading`; an already loaded image stays visible (and the fallback hidden) until its
replacement has loaded. A missing source or a failed load is `Error` and keeps the fallback. `onLoadingStatusChange` receives the new status and
`ChangeDetails` with the reason: `ImageLoad`, `ImageError` or `SrcChange` (a new source, or the image part leaving the composition returns to `Idle`).

### Fallback delay

`AvatarFallback(delay = ...)` waits before its first appearance, so initials do not flash when the image loads quickly. Without a delay it shows at once.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#avatar-delay"
```

### Interactive avatar

Avatar has no click handling of its own: put the click and semantics on its `modifier` (for example `Modifier.clickable(role = Role.Button, onClickLabel = "Open profile")`)
and give it a content description, so the name stays available while the image loads.

## Own elements

Every part takes `render`, which draws its element with your own composable: put the given `modifier` on exactly one element and call `content` inside it (`PartRender<S>`, where `S` is the state the part's `content` gets). That element is then this part of this instance: slot, role, state, keys, press and focus come with the `modifier`, so give it no click or focus of its own. The part's `modifier` parameter, and marks in it such as `agentSecret()`, stay on a node around your element.

## Styling

| Slot | Part | What to read |
|---|---|---|
| `avatar` | root | `AvatarState.loadingStatus` |
| `avatar-image` | `AvatarImage` | `AvatarImageState(loadingStatus, visible)`; drawn with alpha 0 until `visible` |
| `avatar-fallback` | `AvatarFallback` | `AvatarState.loadingStatus` |

### State classes

| Class | Fields |
|---|---|
| `AvatarState` | `loadingStatus: AvatarLoadingStatus` |
| `AvatarImageState` | `loadingStatus: AvatarLoadingStatus`, `visible: Boolean` (`Loaded`, or `Loading` after an earlier load) |

## API Reference

### Avatar

| Parameter | Type | Default | Description |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | Applied to the root (slot `avatar`); size it. |
| `onLoadingStatusChange` | `((AvatarLoadingStatus, ChangeDetails<AvatarReason>) -> Unit)?` | `null` | Called on every status change. The source in the details is always `Programmatic`. |
| `content` | `@Composable AvatarScope.(AvatarState) -> Unit` | required | The parts. |

### AvatarScope.AvatarImage

| Parameter | Type | Default | Description |
|---|---|---|---|
| `source` | `Any?` | required | Key identifying the image; `null` = no image (status `Error`, part not composed). |
| `modifier` | `Modifier` | `Modifier` | Applied to the part (slot `avatar-image`). |
| `content` | `@Composable AvatarImageScope.(AvatarImageState) -> Unit` | required | Draw the image; call `onLoad()` / `onError()`. |

### AvatarScope.AvatarFallback

| Parameter | Type | Default | Description |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | Applied to the part (slot `avatar-fallback`). |
| `delay` | `Duration?` | `null` | Time before the first appearance. |
| `content` | `@Composable (AvatarState) -> Unit` | required | The initials or icon. |

### AvatarImageScope

| Member | Description |
|---|---|
| `onLoad()` | The image finished loading (`Loading -> Loaded`, reason `ImageLoad`). |
| `onError()` | The image failed (`Loading -> Error`, reason `ImageError`). |

### Enums

| Enum | Values |
|---|---|
| `AvatarLoadingStatus` | `Idle`, `Loading`, `Loaded`, `Error` |
| `AvatarReason` | `ImageLoad` (an image loaded), `ImageError` (it failed or there is no source), `SrcChange` (a new source, or the image part left) |

## Accessibility

`AvatarImage` exposes its status as `stateDescription` (`"loading"`, `"loaded"`, ...). Neither the image nor the fallback carries a name for you: give the root a
content description or include the person's name in the fallback (for example a visually hidden `Text`). When a visible name beside the avatar already identifies the person,
mark the avatar decorative (`Modifier.clearAndSetSemantics { }`). The avatar is not focusable unless you make it so.

### Keyboard

None by default (Avatar is not interactive). An interactive avatar gets the keys of the modifier you attach.

## Differences from ui-sdk React

- The image is not an `<img\>`: `AvatarImage(source)` hosts your own image composable and loader callbacks. No `alt`, `srcSet`, `crossOrigin`, `referrerPolicy`, `loading`.
- `details.event` does not exist and the source is always `Programmatic`.
- No server markup/prefetch, no cached-image flash handling beyond "a loaded image stays until its replacement loaded".
- No `asChild`; a part's `render` draws its element (see Own elements). No `data-loading-status` attribute (read `state.loadingStatus`).

ui-sdk React reference: https://ui-sdk.dev/docs/react/components/avatar
