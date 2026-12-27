---
title: Carousel
description: Slides in a clipped viewport with pages, previous/next buttons, indicators, swiping and autoplay.
section: components
group: Data display
react: https://ui-sdk.dev/docs/react/components/carousel
---

# Carousel

Use Carousel to show a row (or column) of slides one page at a time: image galleries, onboarding steps, featured items. The core model measures the viewport and the slides, computes the pages, and drives previous/next, indicators, keyboard, swipe and autoplay. You draw the slides and controls.

## Installation

```kts
// build.gradle.kts, commonMain.dependencies
implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1")
```

```kotlin
import com.mikepenz.uisdk.components.carousel.Carousel
import com.mikepenz.uisdk.components.carousel.rememberCarouselController
import com.mikepenz.uisdk.core.position.Align
import androidx.compose.foundation.gestures.Orientation
import com.mikepenz.uisdk.core.carousel.CarouselPageReason
import com.mikepenz.uisdk.core.carousel.CarouselPlayReason
```

## Composition

```text
Carousel                            Carousel(page, onPageChange, playing, slidesPerPage, loop, ...) { state -> }   slot carousel
├── CarouselViewport                CarouselScope.CarouselViewport { viewport -> }                                 slot carousel-viewport
│   └── CarouselContent             CarouselScope.CarouselContent { }                                              slot carousel-content
│       └── CarouselItem            CarouselScope.CarouselItem { slide -> }                                        slot carousel-item
├── CarouselPrevious / CarouselNext CarouselScope.CarouselPrevious { button -> }                                   slot carousel-previous / carousel-next
├── CarouselIndicatorGroup          CarouselScope.CarouselIndicatorGroup { group -> }                              slot carousel-indicator-group
│   └── CarouselIndicator           CarouselScope.CarouselIndicator(page) { indicator -> }                         slot carousel-indicator
└── CarouselPlayToggle              CarouselScope.CarouselPlayToggle { toggle -> }                                 slot carousel-play-toggle
```

The root is a `Box`, so wrap the parts in a `Column`/`Row` yourself. Give the `CarouselViewport` a size: the pages are computed from the measured viewport and slide size (`pageCount` is `null` until then). Pages are 1-based.

## Usage

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsDataTest.kt#carousel-basic"
```

Previous/Next stay focusable and inert at the ends (unless `loop`); the indicators are a tab list with one tab stop on the current page; clicking an indicator shows its page. In the viewport the arrows along the orientation and Home/End change the page. Swiping the viewport pages with reason `Swipe` (`drag = false` turns it off).

### Controlled page and loop

`page` controls the carousel: store what `onPageChange` reports (it runs first and may `details.cancel()`). A value you set yourself is not reported back. With `loop = true` Previous on page 1 wraps to the last page.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsDataTest.kt#carousel-controlled"
```

### Slides per page

`slidesPerPage` (default `1`) groups slides into pages; `null` shows as many as fit. Slides size themselves: give each `CarouselItem` `Modifier.fillMaxWidth()` for one to a view, or `fillMaxWidth(1f / 3)` for three. `align` (`Start`, `Center`, `End`) and `skipSnaps` shape the snap points. Indicators beyond the page count are not composed.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsDataTest.kt#carousel-slides-per-page"
```

### Autoplay

`defaultPlaying`/`playing` start rotation, `interval` is the milliseconds per page (rotation wraps regardless of `loop`). It pauses while the pointer is over the viewport or pressed, and **stops** when focus enters, when the user pages manually, or on swipe; `onPlayingChange` reports why with a `CarouselPlayReason`. With `reducedMotion = true` it never starts by itself, but `CarouselPlayToggle` can start it.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsDataTest.kt#carousel-autoplay"
```

### Controller and settle callback

`onPageChangeComplete` runs after the scroll animation settled. `rememberCarouselController()` offers `setPage`, `next`, `previous`, `play`, `pause`, `getProgress` (scroll position, 0..1), `getAutoplayProgress` (0..1 through the autoplay interval) and more.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsDataTest.kt#carousel-controller"
```

### Controls outside, progress

`CarouselPrevious`, `CarouselNext`, `CarouselPlayToggle` and `CarouselIndicatorGroup` also take a controller and then work anywhere. `controller.state` is snapshot state; `controller.subscribe { }` is for code outside composition.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsP4Test.kt#p4-carousel-outside"
```

## Own elements

Every part takes `render`, which draws its element with your own composable: put the given `modifier` on exactly one element and call `content` inside it (`PartRender<S>`, where `S` is the state the part's `content` gets). That element is then this part of this instance: slot, role, state, keys, press and focus come with the `modifier`, so give it no click or focus of its own. The part's `modifier` parameter, and marks in it such as `agentSecret()`, stay on a node around your element. A part of your own is a composable on the part's scope, which has the controller API as `api`.

## Styling

| Slot | Part | What to read in `content` |
|---|---|---|
| `carousel` | root | `CarouselRootState` |
| `carousel-viewport` | `CarouselViewport` | `CarouselViewportState` (`orientation`, `dragging`) |
| `carousel-content` | `CarouselContent` | — (positions slides and scrolls with the page) |
| `carousel-item` | `CarouselItem` | `CarouselSlideState`; named "N of M" for accessibility |
| `carousel-previous`, `carousel-next` | buttons | `CarouselButtonState` |
| `carousel-indicator-group`, `carousel-indicator` | indicators | `CarouselIndicatorGroupState`, `CarouselIndicatorState` |
| `carousel-play-toggle` | toggle | `CarouselPlayToggleState` |

| State class | Fields |
|---|---|
| `CarouselRootState` | `page`, `pageCount: Int?`, `playing`, `paused`, `orientation`, `canPrevious`, `canNext` |
| `CarouselViewportState` | `orientation`, `dragging` |
| `CarouselSlideState` | `index` (`-1` until measured), `active` (on the current page), `inView` (at least half visible), `orientation` |
| `CarouselButtonState` | `disabled`, `interaction` |
| `CarouselIndicatorGroupState` | `page`, `pageCount` |
| `CarouselIndicatorState` | `page` (1-based, `0` until known), `selected`, `interaction` |
| `CarouselPlayToggleState` | `playing`, `paused`, `interaction` |

## API Reference

### Carousel

| Parameter | Type | Default | Description |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | Root (slot `carousel`). |
| `page` | `Int?` | `null` | Current page (1-based); non-null controls it. |
| `defaultPage` | `Int` | `1` | Initial page. |
| `onPageChange` | `((Int, ChangeDetails<CarouselPageReason>) -> Unit)?` | `null` | Called first; `cancel()` keeps the page. |
| `onPageChangeComplete` | `((Int) -> Unit)?` | `null` | After the scroll animation settled. |
| `playing` | `Boolean?` | `null` | Controls rotation. |
| `defaultPlaying` | `Boolean` | `false` | Initial rotation state. |
| `onPlayingChange` | `((Boolean, ChangeDetails<CarouselPlayReason>) -> Unit)?` | `null` | Rotation started/stopped. |
| `interval` | `Duration` | `5.seconds` | Time per page while playing. |
| `orientation` | `Orientation` | `Horizontal` | Scroll axis. |
| `align` | `Align` | `Start` | Snap alignment. |
| `slidesPerPage` | `Int?` | `1` | Slides per page; `null` = as many as fit. |
| `loop` | `Boolean` | `false` | Wrap pages. |
| `skipSnaps` | `Boolean` | `false` | Let a swipe skip pages. |
| `drag` | `Boolean` | `true` | Swiping the viewport. |
| `disabled` | `Boolean` | `false` | Turns the carousel off: every slide shows in wrapping rows and the controls are not composed. |
| `reducedMotion` | `Boolean` | `false` | No animation; never auto-starts. |
| `controller` | `Controller<CarouselApi>?` | `null` | From `rememberCarouselController()`. |
| `dragFree` | `Boolean` | `false` | Flings coast and stop where they are instead of snapping to a page. |
| `content` | `@Composable CarouselScope.(CarouselRootState) -> Unit` | required | The parts. |

### Parts

| Part | Parameters |
|---|---|
| `CarouselViewport` | `modifier`, `content: @Composable (CarouselViewportState) -> Unit` |
| `CarouselContent` | `modifier`, `content: @Composable () -> Unit` |
| `CarouselItem` | `modifier`, `content: @Composable (CarouselSlideState) -> Unit` (pressing a visible slide of another page shows that page, reason `ItemPress`) |
| `CarouselPrevious`, `CarouselNext` | `modifier`, `content: @Composable (CarouselButtonState) -> Unit` |
| `CarouselIndicatorGroup` | `modifier`, `content: @Composable (CarouselIndicatorGroupState) -> Unit` |
| `CarouselIndicator` | `modifier`, `page: Int? = null` (default: its position), `content: @Composable (CarouselIndicatorState) -> Unit` (must be inside the group) |
| `CarouselPlayToggle` | `modifier`, `content: @Composable (CarouselPlayToggleState) -> Unit` |

### CarouselApi and reasons

| Member | Description |
|---|---|
| `page`, `pageCount` | Current page; page count or `null` until measured. |
| `setPage(page)`, `next()`, `previous()` | Move (reason `Imperative` unless one is passed; `next`/`previous` wrap with `loop`). |
| `canNext`, `canPrevious` | Whether a move is possible. |
| `progress` | Scroll progress, 0 on the first page to 1 on the last. |
| `autoplayProgress` | 0..1 through the current autoplay interval. |
| `isPlaying`, `setPlaying(Boolean)`, `play()`, `pause()` | Rotation. |
| `Orientation` | `Horizontal`, `Vertical` |
| `Align` | `Start`, `Center`, `End` |
| `CarouselPageReason` | `PreviousPress`, `NextPress`, `ItemPress`, `ListNavigation`, `Swipe`, `Scroll`, `Timeout`, `ContentResize`, `Imperative` (`Scroll` is a wheel or trackpad) |
| `CarouselPlayReason` | `PreviousPress`, `NextPress`, `ItemPress`, `ListNavigation`, `Swipe`, `Scroll`, `TogglePress`, `FocusIn`, `Imperative` |

## Accessibility

### Keyboard

| Key | Effect |
|---|---|
| `ArrowRight` / `ArrowLeft` in the viewport (`ArrowDown` / `ArrowUp` when vertical; swapped in RTL) | Next / previous page; other axis keys are ignored. |
| `Home` / `End` in the viewport | First / last page. |
| `Tab` on the indicators | One tab stop, on the current page's indicator. |
| Any arrow on an indicator, `Home` / `End` | Move to another indicator and show its page; wraps. |
| `Enter` / `Space` | Press the focused Previous/Next/indicator/play toggle. |

Semantics: the viewport takes focus; slides are named "N of M" (`ScreenReaderStrings.position`, see [words a screen reader hears](/guides/concepts#words-a-screen-reader-hears)) and slides less than half in view are hidden from accessibility; Previous/Next are buttons (disabled at the ends); the indicators are a tab list of tabs with `selected`; the play toggle is a button.

## Differences from ui-sdk React

- No grid layout of the app's own or live region. Autoplay does not pause when the window or app is hidden. The `--carousel-*` variables are `scrollProgress()` and `itemProgress(index)`; `CarouselApi.getProgress()` is the position, `getAutoplayProgress()` the autoplay timer.
- `slidesPerPage = "auto"` is `null`.

ui-sdk React reference: https://ui-sdk.dev/docs/react/components/carousel
