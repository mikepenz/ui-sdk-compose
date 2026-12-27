---
title: Timeline
description: A list or feed of events with one tab stop and arrow-key navigation, with an optional current step.
section: components
group: Data display
order: 24
react: https://ui-sdk.dev/docs/react/components/timeline
---

# Timeline

Use a Timeline for events in order: an order's history, a deployment pipeline, an activity feed. The events share **one tab stop** (roving focus): Tab enters on
the `Current` event (or the first), arrows move between events, and Tab then moves into the controls inside an event. With `feed = true` it behaves like a feed
of articles with PageDown/PageUp navigation. Markers, connectors and times are plain parts you style.

## Installation

```kts
// build.gradle.kts, commonMain.dependencies
implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1")
```

```kotlin
import com.mikepenz.uisdk.components.timeline.Timeline
import com.mikepenz.uisdk.components.timeline.Orientation
import com.mikepenz.uisdk.components.common.StepStatus
import com.mikepenz.uisdk.components.timeline.rememberTimelineController
```

## Composition

```text
Timeline                    Timeline(modifier, orientation, loop, feed, busy, controller) { state -> ... }   slot timeline
└── TimelineItem            TimelineScope.TimelineItem(modifier, value, status) { state -> ... }              slot timeline-item
    ├── TimelineMarker      TimelineItemScope.TimelineMarker { }                                              slot timeline-marker
    ├── TimelineConnector   TimelineItemScope.TimelineConnector { }                                           slot timeline-connector
    ├── TimelineTime        TimelineItemScope.TimelineTime(dateTime) { }                                      slot timeline-time
    ├── TimelineTitle       TimelineItemScope.TimelineTitle { }                                               slot timeline-title
    └── TimelineDescription TimelineItemScope.TimelineDescription { }                                         slot timeline-description
```

The root is a `Column` (vertical) or `Row` (horizontal). Each `TimelineItem` is the focus target; its content is a `TimelineItemScope` lambda that receives the
[`TimelineItemState`](#timelineitemstate), and every part inside also receives it. The parts are plain boxes: arrange them yourself (a `Row` of marker and text, ...).

## Usage

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#timeline-basic"
```

`status` marks where an event stands: `Complete`, `Current` or `Upcoming` (or `null`). The `Current` event is announced as the current step and takes the tab stop first.
`state.first`, `state.last`, `state.index` and `state.count` let you omit the last connector or number events (`index` is `-1` for the very first composition pass).

### Horizontal

`orientation = Orientation.Horizontal` moves with Left/Right (swapped in a right-to-left layout). `loop = false` stops at the first and last event.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#timeline-horizontal"
```

### Feed

`feed = true` treats the events as articles that load as the user scrolls: PageDown/PageUp move to the next/previous article, also from a control inside one, and
never wrap. `busy` announces a loading feed (it only has an effect on a feed).

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#timeline-feed"
```

### Controller

`rememberTimelineController()` returns a `Controller<TimelineApi>`; `controller.call { it.focus("deploy") }` focuses the event with that `value` (or the event that holds
the tab stop when called with no value). It does nothing until the timeline is composed.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#timeline-controller"
```

## Own elements

Every part takes `render`, which draws its element with your own composable: put the given `modifier` on exactly one element and call `content` inside it (`PartRender<S>`, where `S` is the state the part's `content` gets). That element is then this part of this instance: slot, role, state, keys, press and focus come with the `modifier`, so give it no click or focus of its own. The part's `modifier` parameter, and marks in it such as `agentSecret()`, stay on a node around your element. A part of your own is a composable on the part's scope, which has the controller API as `api`.

## Styling

| Slot | Part | What to read |
|---|---|---|
| `timeline` | root | `TimelineState(orientation, feed, busy)` |
| `timeline-item` | `TimelineItem` | `TimelineItemState` |
| `timeline-marker` | `TimelineMarker` | `TimelineItemState` (status colors the dot) |
| `timeline-connector` | `TimelineConnector` | `TimelineItemState` (`last` to omit it) |
| `timeline-time` | `TimelineTime` | `TimelineItemState` |
| `timeline-title` | `TimelineTitle` | `TimelineItemState` |
| `timeline-description` | `TimelineDescription` | `TimelineItemState` |

### TimelineItemState

| Field | Type | Meaning |
|---|---|---|
| `status` | `StepStatus?` | `Complete`, `Current`, `Upcoming`, or `null`. |
| `orientation` | `Orientation` | The timeline's orientation. |
| `index` | `Int` | Position among the registered events; `-1` until the item is registered. |
| `count` | `Int` | Number of events. |
| `first` | `Boolean` | `index == 0`. |
| `last` | `Boolean` | The last event. |
| `interaction` | `InteractionState` | Hover/focus/focus-visible of the event (for a focus ring). |

## API Reference

### Timeline

| Parameter | Type | Default | Description |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | Applied to the root (slot `timeline`). |
| `orientation` | `Orientation` | `Vertical` | Which arrow keys move between events. |
| `loop` | `Boolean` | `true` | Whether arrows wrap at the ends. |
| `feed` | `Boolean` | `false` | Feed behavior: PageDown/PageUp between articles. |
| `busy` | `Boolean` | `false` | A feed is loading: state description `"busy"` (feed only). |
| `controller` | `Controller<TimelineApi>?` | `null` | From `rememberTimelineController()`. |
| `content` | `@Composable TimelineScope.(TimelineState) -> Unit` | required | The events. |

### TimelineScope.TimelineItem

| Parameter | Type | Default | Description |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | Applied to the event (the focus target); size it. |
| `value` | `String?` | `null` | Names the event for `TimelineApi.focus`. |
| `status` | `StepStatus?` | `null` | Position in a process. |
| `content` | `@Composable TimelineItemScope.(TimelineItemState) -> Unit` | required | The parts. |

### TimelineItemScope parts

| Part | Parameters |
|---|---|
| `TimelineMarker` | `modifier`, `content: @Composable (TimelineItemState) -> Unit = {}` |
| `TimelineConnector` | `modifier`, `content: @Composable (TimelineItemState) -> Unit = {}` |
| `TimelineTime` | `modifier`, `dateTime: String? = null` (accepted, currently not used), `content: @Composable (TimelineItemState) -> Unit` |
| `TimelineTitle` | `modifier`, `content: @Composable (TimelineItemState) -> Unit` |
| `TimelineDescription` | `modifier`, `content: @Composable (TimelineItemState) -> Unit` |

### State classes, enums, controller

| Type | Members |
|---|---|
| `TimelineState` | `orientation: Orientation`, `feed: Boolean`, `busy: Boolean` |
| `Orientation` | `Vertical`, `Horizontal` |
| `StepStatus` | `Complete`, `Current`, `Upcoming` |
| `TimelineApi` | `focus(value: String? = null)` |
| `rememberTimelineController()` | `@Composable fun rememberTimelineController(): Controller<TimelineApi>` |

Timeline has no change callback and no `Reason` enum.

## Accessibility

The root exposes `collectionInfo` (row count, 1 column); each event exposes `collectionItemInfo` with its row index, and the `Current` event adds `stateDescription = "current step"`.
A busy feed sets the root's `stateDescription = "busy"`. Marker and connector parts add no semantics. Events are focusable (they are the roving tab stop) and show
`interaction` state; they have no `Role` and no automatic name: put your title text in the event (it is merged text in the unmerged tree), or give the event a
content description.

### Keyboard

| Key | Effect |
|---|---|
| `Tab` | Enters on the `Current` event, else the first (returns to the last focused one); from an event moves into the controls inside it, then out. |
| `ArrowDown` / `ArrowUp` | Vertical timeline: next/previous event (wraps with `loop`). |
| `ArrowRight` / `ArrowLeft` | Horizontal timeline: next/previous event; Left and Right swap in RTL. |
| `Home` / `End` | First / last event. |
| `PageDown` / `PageUp` | Feed only: next / previous article, also from a control inside one; no wrap. Ignored with Ctrl/Meta, Alt or Shift held, and in a list. |

Arrow, Home and End keys only act while the event itself has focus; controls inside an event keep their own keys. The wrong axis does nothing.

## Differences from ui-sdk React

- No `aria-posinset`/`aria-setsize`, feed/article roles, `aria-labelledby`/`aria-describedby` wiring or `aria-current="step"`: the closest Compose equivalents are `collectionInfo`,
  `collectionItemInfo` and the `"current step"` state description. Marker and connector are not explicitly hidden from assistive technology (they have no semantics).
- `TimelineTime(dateTime)` is accepted but not used; `value` is not generated when omitted (`controller.focus` needs an explicit `value`).
- No `data-*` attributes or `--timeline-count`/`--timeline-index` variables: read `TimelineItemState`. No `debug`, no `asChild`.
- The controller is `Controller<TimelineApi>` (`rememberTimelineController()`, `controller.call { }`), not `createTimelineController()`.

ui-sdk React reference: https://ui-sdk.dev/docs/react/components/timeline
