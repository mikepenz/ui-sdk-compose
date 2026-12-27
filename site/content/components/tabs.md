---
title: Tabs
description: A tab list with one panel per tab, automatic or manual activation, a roving tab stop and a selection indicator.
section: components
group: Navigation
order: 42
react: https://ui-sdk.dev/docs/react/components/tabs
---

# Tabs

Use Tabs to switch between related panels in the same place. `Tabs<T>` is generic over the tab value (a `String`, an enum, a data class). The tab list is one tab stop that enters on the selected tab;
arrows move (and, with automatic activation, select). You draw the tabs, the panels and the optional selection indicator.

## Installation

```kts
// build.gradle.kts, commonMain.dependencies
implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1")
```

```kotlin
import com.mikepenz.uisdk.components.tabs.Tabs
import com.mikepenz.uisdk.components.tabs.TabsActivation
import com.mikepenz.uisdk.components.tabs.Orientation
import com.mikepenz.uisdk.components.tabs.TabsReason
import com.mikepenz.uisdk.components.tabs.rememberTabsController
```

## Composition

```text
Tabs                       Tabs<T>(value, onValueChange, orientation, activation, loop) { state -> }   slot tabs
├── TabsList               TabsScope.TabsList { }                                                       slot tabs-list
│   ├── Tab                TabsListScope.TabsTab(value, disabled) { tab -> }                                 slot tabs-tab
│   │   └── TabsTabIcon    TabsTabScope<T>.TabsTabIcon(mirror) { }                                              slot tabs-tab-icon
│   └── TabsIndicator      TabsListScope.TabsIndicator(followHover) { indicator -> }                     slot tabs-indicator
└── TabsPanel              TabsScope.TabsPanel(value, keepMounted) { }                                   slot tabs-panel
```

`TabsTab` is a part of `TabsListScope`. The root is a `Column` (horizontal) or a `Row` (vertical); `TabsList` stacks the tabs in a `Row` (horizontal) or a `Column` (vertical). With no `value`, the first enabled tab is selected
(without calling `onValueChange`).

## Usage

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#tabs-basic"
```

Tab enters the list on the selected tab and leaves on the next Tab. With the default automatic activation, arrows select the tab they reach (reason `ListNavigation`); a disabled tab (`disabled = true`) takes focus but is never selected.
The selected tab is `Role.Tab` with `selected`. `TabsIndicator` is an overlay at the selected tab's bounds (it takes no layout space); with `followHover = true` it follows the hovered tab.

### Manual activation

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#tabs-manual"
```

### Vertical

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#tabs-vertical"
```

### Controlled, any value type

`value` controls the selection (`Controlled(selected)`, also for `null`). `onValueChange` is not called on mount; reasons are `ItemPress`, `ListNavigation`, `ItemRemoved`
(the selected tab left the composition: the next enabled tab is selected) and `Imperative`. `details.cancel()` refuses.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#tabs-controlled"
```

### Keep a panel mounted

Panels are composed only while selected. With `keepMounted = true` a panel stays composed while hidden: zero size, hidden from accessibility, and what its
content `remember`s survives.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#tabs-keep-mounted"
```

### Controller

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#tabs-controller"
```

`setValue` returns `false` for an unknown or disabled tab; `setValue(null)` clears the selection; `focus()` focuses the selected tab (or the current tab stop).

## Own elements

Every part takes `render`, which draws its element with your own composable: put the given `modifier` on exactly one element and call `content` inside it (`PartRender<S>`, where `S` is the state the part's `content` gets). That element is then this part of this instance: slot, role, state, keys, press and focus come with the `modifier`, so give it no click or focus of its own. The part's `modifier` parameter, and marks in it such as `agentSecret()`, stay on a node around your element. A part of your own is a composable on the part's scope, which has the controller API as `api`.

## Styling

| Slot | Part | What to read |
|---|---|---|
| `tabs` | root | `TabsState` |
| `tabs-list` | `TabsList` | `TabsListState(orientation)` |
| `tabs-tab` | `TabsTab` | `TabsTabState` |
| `tabs-tab-icon` | `TabsTabIcon` | `TabsTabIconState(mirror)` |
| `tabs-indicator` | `TabsIndicator` | `TabsIndicatorState` |
| `tabs-panel` | `TabsPanel` | `TabsPanelState` |

| State class | Fields |
|---|---|
| `TabsState<T>` | `value: T?`, `orientation: Orientation`, `direction: ActivationDirection` |
| `TabsTabState` | `selected`, `disabled`, `orientation`, `direction`, `interaction: InteractionState` |
| `TabsPanelState` | `selected` (false while a kept-mounted panel is hidden), `orientation`, `direction` |
| `TabsIndicatorState` | `orientation`, `direction`, `visible: Boolean`, `bounds: IndicatorBounds?` (`left`, `top`, `right`, `bottom`, `width`, `height` in pixels inside the list) |
| `ActivationDirection` | `None`, `Left`, `Right`, `Up`, `Down`: where the last selection change went on screen (for slide animations) |

## API Reference

### Tabs

| Parameter | Type | Default | Description |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | Root (slot `tabs`). |
| `value` | `Controlled<T?>?` | `null` | Selected tab value. |
| `defaultValue` | `T?` | `null` | Initial selection; default is the first enabled tab. |
| `onValueChange` | `((T?, ChangeDetails<TabsReason>) -> Unit)?` | `null` | Called first; not on mount. |
| `orientation` | `Orientation` | `Horizontal` | Which arrow keys move; also the root layout. |
| `activation` | `TabsActivation` | `Automatic` | `Automatic`: arrows select; `Manual`: Enter/Space select. |
| `loop` | `Boolean` | `true` | Arrows wrap. |
| `controller` | `Controller<TabsApi<T>>?` | `null` | From `rememberTabsController<T>()`. |
| `content` | `@Composable TabsScope<T>.(TabsState<T>) -> Unit` | required | The parts. |

### Parts

| Part | Parameters |
|---|---|
| `TabsList` | `modifier`, `content: @Composable TabsListScope<T>.(TabsListState) -> Unit` (`selectableGroup`) |
| `TabsTab` | `value: T`, `modifier`, `disabled: Boolean = false`, `content: @Composable TabsTabScope<T>.(TabsTabState) -> Unit` |
| `TabsTabIcon` | `modifier`, `mirror: Boolean = false`, `content: @Composable (TabsTabIconState) -> Unit` (flips in RTL when `mirror`) |
| `TabsIndicator` | `modifier`, `followHover: Boolean = false`, `content: @Composable (TabsIndicatorState) -> Unit = {}` |
| `TabsPanel` | `value: T`, `modifier`, `keepMounted: Boolean = false`, `content: @Composable (TabsPanelState) -> Unit` |

### TabsApi, enums

| Member | Description |
|---|---|
| `value: T?` | Selected value. |
| `setValue(value: T?, reason = Imperative): Boolean` | Select; disabled/unknown tabs return `false`. |
| `focus()` | Focus the selected tab or tab stop. |
| `TabsReason` | `ItemPress`, `ListNavigation`, `FindInPage` (never emitted), `ItemRemoved`, `Imperative` |
| `Orientation` | `Horizontal`, `Vertical` |
| `TabsActivation` | `Automatic`, `Manual` |

## Accessibility

`TabsList` is a selectable group, each `TabsTab` is `Role.Tab` with `selected` (and disabled when disabled), panels carry no extra semantics; a kept-mounted hidden panel is hidden from accessibility. Tabs are not linked to
their panels (no `aria-controls`/`aria-labelledby` equivalent).

### Keyboard

| Key | Effect |
|---|---|
| `Tab` | Enters the list on the selected tab, then leaves (one tab stop). |
| `ArrowRight` / `ArrowLeft` | Horizontal: next/previous tab; selects with automatic activation. Swapped in RTL. |
| `ArrowDown` / `ArrowUp` | Vertical: next/previous tab. |
| `Home` / `End` | First / last tab (selects with automatic activation). |
| `Enter`, `Space` | Select the focused tab (manual activation; also works when automatic). |

Disabled tabs take focus by arrow keys but cannot be selected; `loop = false` stops at the ends; the wrong axis does nothing.

## Differences from ui-sdk React

- `hiddenUntilFound` / find-in-page is not offered (`FindInPage` is never emitted); no `data-*` attributes or `--active-tab-*` variables (read `TabsIndicatorState.bounds`).
- `TabsIndicator` content is optional; the controller is `Controller<TabsApi<T>>`.
- `value` is `Controlled<T?>?`, so that a controlled `null` differs from uncontrolled (React: `value: T | null`).
- No `aria-controls`/`aria-labelledby` between tabs and panels.

ui-sdk React reference: https://ui-sdk.dev/docs/react/components/tabs
