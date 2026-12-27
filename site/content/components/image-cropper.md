---
title: Image Cropper
description: A crop selection over an image with handles, zoom, rotate, flip, an aspect-ratio lock and a pan-and-zoom frame mode.
section: components
group: Utilities
react: https://ui-sdk.dev/docs/react/components/image-cropper
---

# Image Cropper

Use Image Cropper to let people choose the part of an image to keep (an avatar, a banner). It owns the crop geometry (a rectangle in image pixels, the rotation and the flips), the interaction (drag, handles, zoom, keys, pinch) and the semantics. **It does not decode or draw images and does not crop pixels**: your app decodes the image, passes its natural `ImageSize`, draws the pixels inside `ImageCropperImage`, and applies the reported `ImageCrop` to the pixels yourself.

## Installation

```kts
// build.gradle.kts, commonMain.dependencies
implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1")
```

```kotlin
import com.mikepenz.uisdk.components.imagecropper.FlipDirection
import com.mikepenz.uisdk.components.imagecropper.HandlePosition
import com.mikepenz.uisdk.components.imagecropper.ImageCrop
import com.mikepenz.uisdk.components.imagecropper.ImageCropper
import com.mikepenz.uisdk.components.imagecropper.ImageCropperMode
import com.mikepenz.uisdk.components.imagecropper.ImageCropperReason
import com.mikepenz.uisdk.components.imagecropper.ImageCropperShape
import com.mikepenz.uisdk.components.imagecropper.ImageSize
import com.mikepenz.uisdk.components.imagecropper.rememberImageCropperController
```

## Composition

```text
ImageCropper                     ImageCropper(imageSize, crop, onCropChange, mode, aspectRatio, ...) { state -> }   slot image-cropper
├── ImageCropperViewport         ImageCropperScope.ImageCropperViewport { state -> }                                slot image-cropper-viewport
│   ├── ImageCropperImage        ImageCropperScope.ImageCropperImage { state -> }                                   slot image-cropper-image
│   └── ImageCropperSelection    ImageCropperScope.ImageCropperSelection(label) { selection -> }                    slot image-cropper-selection
│       ├── ImageCropperGrid     ImageCropperScope.ImageCropperGrid { state -> }                                    slot image-cropper-grid
│       └── ImageCropperHandle   ImageCropperScope.ImageCropperHandle(position) { handle -> }                       slot image-cropper-handle
├── ImageCropperZoom             ImageCropperScope.ImageCropperZoom(label) { zoom -> }                              slot image-cropper-zoom
├── ImageCropperRotate           ImageCropperScope.ImageCropperRotate(label) { button -> }                          slot image-cropper-rotate
└── ImageCropperFlip             ImageCropperScope.ImageCropperFlip(direction, label) { button -> }                 slot image-cropper-flip
```

The root is a `Box`: lay the controls out in a `Column`. Give `ImageCropperViewport` a size (in `Box` mode, `ImageCropperState.imageAspect` is the aspect ratio to give it). `ImageCropperImage` is a box sized and turned like the displayed image: draw the *upright, unrotated* decoded image inside it, it applies rotation and flips. Everything shows only once `imageSize` is known (`state.loading` until then, `state.error` when you pass `error = true`).

## Usage

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsDataTest.kt#image-cropper-basic"
```

The first crop (reason `ImageLoad`) is four fifths of the largest crop that fits, centred. `ImageCrop(x, y, width, height, rotation, flipX, flipY)` is in image pixels, measured from the top left of the image *as displayed* (after rotation and flips); `rotation` is a multiple of 90 clockwise. Dragging the selection moves it, the handles resize it, the zoom slider scales it. `onCropChange` reports every step (it may `details.cancel()`), `onCropCommit` once when an interaction ends: a pointer lifted, a key pressed, a wheel pause.

### Frame mode, circle shape, zoom

`mode = ImageCropperMode.Frame` fixes the selection at the largest size that fits and lets people pan the image by dragging and zoom it with the wheel (towards the pointer), pinch or `+`/`-`. There are no handles in this mode. `shape = Circle` is a hint for drawing: the crop stays a rectangle. `maxZoom` (default 4) caps the magnification; `zoom` is 1 when the crop is as large as allowed at its ratio.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsDataTest.kt#image-cropper-frame"
```

### Aspect ratio

`aspectRatio` (width over height) locks the ratio; `null` is free. Changing it refits the crop about its middle and reports `AspectRatioChange`; Shift while dragging a corner of a *free* crop keeps the current ratio. `minWidth`/`minHeight` are in image pixels.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsDataTest.kt#image-cropper-ratio"
```

### Controlled crop and controller

`crop` makes the crop yours (store what `onCropChange` reports); `defaultCrop` seeds an uncontrolled one. The controller sets the crop (fitted to the image, minimum size and ratio), rotates, flips and zooms.
When `aspectRatio` changes under a controlled `crop` that does not have the new ratio, the refitted crop is shown and reported (`AspectRatioChange`) for you to store. If you change both at once to values that match, nothing is reported.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsDataTest.kt#image-cropper-controlled"
```

### Cutting the image

`cropImage` cuts the crop out of your decoded `ImageBitmap` (turned, mirrored, scaled, round if asked) and `encodeImage` turns it into PNG, JPEG or WebP bytes. `EncodedImage.type` says what was written: a type the platform can't write gives PNG.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsDataTest.kt#image-cropper-crop"
```

## Own elements

Every part takes `render`, which draws its element with your own composable: put the given `modifier` on exactly one element and call `content` inside it (`PartRender<S>`, where `S` is the state the part's `content` gets). That element is then this part of this instance: slot, role, state, keys, press and focus come with the `modifier`, so give it no click or focus of its own. The part's `modifier` parameter, and marks in it such as `agentSecret()`, stay on a node around your element. A part of your own is a composable on the part's scope, which has the controller API as `api`.

## Styling

| Slot | Part | What to read in `content` |
|---|---|---|
| `image-cropper` | root | `ImageCropperState` |
| `image-cropper-viewport`, `image-cropper-image` | viewport, image | `ImageCropperState` |
| `image-cropper-selection` | `ImageCropperSelection` | `ImageCropperSelectionState` |
| `image-cropper-grid` | `ImageCropperGrid` | `ImageCropperState` (draws nothing; show it while `dragging`) |
| `image-cropper-handle` | `ImageCropperHandle` | `ImageCropperHandleState` |
| `image-cropper-zoom` | `ImageCropperZoom` | `ImageCropperZoomState` |
| `image-cropper-rotate`, `image-cropper-flip` | buttons | `ImageCropperButtonState` |

| State class | Fields |
|---|---|
| `ImageCropperState` | `crop: ImageCrop?` (`null` until the image is known), `zoom`, `loading`, `error`, `dragging`, `mode`, `shape`, `disabled`, `imageAspect: Double?` (displayed width over height) |
| `ImageCropperSelectionState` | `cropper`, `interaction` |
| `ImageCropperHandleState` | `position: HandlePosition`, `cropper`, `interaction` |
| `ImageCropperZoomState` | `zoom`, `min` (1), `max`, `disabled`, `select: (Double) -> Boolean`, `interaction` |
| `ImageCropperButtonState` | `disabled`, `interaction` |

## API Reference

### ImageCropper

| Parameter | Type | Default | Description |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | Root (slot `image-cropper`). |
| `imageSize` | `ImageSize?` | required | Natural pixel size, `null` while loading. |
| `error` | `Boolean` | `false` | The image failed to load. |
| `crop` | `ImageCrop?` | `null` | Controlled crop. |
| `defaultCrop` | `ImageCrop?` | `null` | Initial crop. |
| `onCropChange` | `((ImageCrop, ChangeDetails<ImageCropperReason>) -> Unit)?` | `null` | Every step; `cancel()` refuses. |
| `onCropCommit` | `((ImageCrop, ChangeDetails<ImageCropperReason>) -> Unit)?` | `null` | Once an interaction ends. |
| `mode` | `ImageCropperMode` | `Box` | `Box` (selection moves and resizes) or `Frame` (fixed selection, pan/zoom the image). |
| `aspectRatio` | `Double?` | `null` | Locked width over height. |
| `shape` | `ImageCropperShape` | `Rectangle` | `Rectangle` or `Circle` (outline hint). |
| `minWidth`, `minHeight` | `Double` | `1.0` | Minimum crop in image pixels. |
| `maxZoom` | `Double` | `4.0` | Maximum magnification. |
| `disabled` | `Boolean` | `false` | Everything inert. |
| `label` | `String?` | `null` | Accessible name of the root ("Loading" is its state description while loading). |
| `controller` | `Controller<ImageCropperApi>?` | `null` | From `rememberImageCropperController()`. |
| `content` | `@Composable ImageCropperScope.(ImageCropperState) -> Unit` | required | The parts. |

### Parts

| Part | Parameters |
|---|---|
| `ImageCropperViewport` | `modifier`, `content: @Composable (ImageCropperState) -> Unit` |
| `ImageCropperImage` | `modifier`, `content: @Composable (ImageCropperState) -> Unit` |
| `ImageCropperSelection` | `modifier`, `label: String = "Crop selection"`, `content: @Composable ImageCropperScope.(ImageCropperSelectionState) -> Unit = {}` |
| `ImageCropperGrid` | `modifier`, `content: @Composable (ImageCropperState) -> Unit = {}` |
| `ImageCropperHandle` | `position: HandlePosition`, `modifier`, `content: @Composable (ImageCropperHandleState) -> Unit = {}` (box mode only) |
| `ImageCropperZoom` | `modifier`, `label: String = "Zoom"`, `content: @Composable (ImageCropperZoomState) -> Unit = {}` |
| `ImageCropperRotate` | `modifier`, `label: String = "Rotate"`, `content: @Composable (ImageCropperButtonState) -> Unit` |
| `ImageCropperFlip` | `direction: FlipDirection = Horizontal`, `modifier`, `label`, `content: @Composable (ImageCropperButtonState) -> Unit` |

### ImageCropperApi, data and reasons

| Member | Description |
|---|---|
| `crop` | The crop, `null` until the image is known. |
| `setCrop(ImageCrop)` | Set (reason `Imperative` unless one is passed), fitted to the image, minimum size and ratio. |
| `rotate(direction = 1)`, `flip(direction = Horizontal)` | Quarter turn (1 clockwise, -1 counterclockwise); mirror. |
| `zoom`, `setZoom(Double)` | Zoom 1..`maxZoom` about the crop's middle. |
| `focus()` | Focus the selection. |
| `ImageSize(width, height)` | Natural size (both positive). |
| `ImageCrop(x, y, width, height, rotation = 0, flipX = false, flipY = false)` | The crop. |
| `HandlePosition` | `N`, `E`, `S`, `W`, `NE`, `NW`, `SE`, `SW` |
| `FlipDirection`, `ImageCropperMode`, `ImageCropperShape` | `Horizontal/Vertical`, `Box/Frame`, `Rectangle/Circle` |
| `ImageCropperReason` | `ImageLoad`, `Drag`, `Pinch`, `Wheel`, `StepKey`, `ZoomKey`, `ZoomInput`, `RotateKey`, `RotatePress`, `FlipPress`, `AspectRatioChange`, `Imperative` |

## Accessibility

### Keyboard (on the focused selection or a handle)

| Key | Effect |
|---|---|
| Arrows on the selection | Move it by one image pixel (`Shift`: ten); reason `StepKey`, committed. |
| Arrows on a handle | Resize along the handle's axes by one pixel (`Shift`: ten). |
| `+` / `-` | Zoom (x1.1) on the selection (`ZoomKey`). |
| `R` / `Shift`+`R` | Rotate clockwise / counterclockwise (`RotateKey`). |
| `Escape` | During a drag: restore the crop without a commit. |
| Zoom slider: arrows, `Home` / `End` | Step by a tenth; minimum / maximum zoom. |
| `Enter` / `Space` on Rotate/Flip | Press the button. |

Semantics: the selection is a slider (value: the zoom, range 1..`maxZoom`) named by `label` with the state description `Crop 320 by 160 at 40, 20`, and a set-progress action; each handle is a slider named "Resize <position>"; the zoom input is a slider described as a percentage; rotate and flip are buttons named by their `label`. The state description of the selection and the names of the handles come from `ScreenReaderStrings.cropArea` and `cropHandle` ([words a screen reader hears](/guides/concepts#words-a-screen-reader-hears)).

## Differences from ui-sdk React

- **No `src`/image loading**: you decode the image, pass `ImageSize` and draw it inside `ImageCropperImage`. (`docs/GAPS.md`)
- `cropImage` takes a decoded `ImageBitmap` and returns one; `encodeImage` makes the file bytes (React's `cropImage` takes a source and returns a `File`).
- `shape = Circle` only changes the semantics/state you read; there is no clipping.
- The CSS variable `--image-cropper-aspect-ratio` is `ImageCropperState.imageAspect`.

ui-sdk React reference: https://ui-sdk.dev/docs/react/components/image-cropper
