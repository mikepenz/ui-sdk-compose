---
title: Navigation Menu
description: A navigation bar of triggers that open inline panels of links, and plain links, with hover, keyboard and a moving indicator.
section: components
group: Navigation
react: https://ui-sdk.dev/docs/react/components/navigation-menu
---

# Navigation Menu

Use Navigation Menu for a site or app navigation bar where some entries are links and others open a panel of related links. It follows the disclosure-navigation pattern: every trigger and link is reachable with Tab, arrows move between top-level items, Down opens a panel and moves into it, Escape closes it.


## Installation

```kts
// build.gradle.kts, commonMain.dependencies
implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1")
```

```kotlin
import com.mikepenz.uisdk.components.navigationmenu.NavigationMenu
import com.mikepenz.uisdk.components.navigationmenu.Orientation
import com.mikepenz.uisdk.components.navigationmenu.NavigationMenuReason
import com.mikepenz.uisdk.components.navigationmenu.rememberNavigationMenuController
```

## Composition

```text
NavigationMenu                    NavigationMenu(value, onValueChange, orientation, delay, ...) { state -> }   slot navigation-menu
└── NavigationMenuList            NavigationMenuScope.NavigationMenuList { state -> }                          slot navigation-menu-list
    ├── NavigationMenuItem        NavigationMenuScope.NavigationMenuItem(value) { item -> }                    slot navigation-menu-item
    │   ├── NavigationMenuTrigger NavigationMenuScope.NavigationMenuTrigger(disabled) { item -> }              slot navigation-menu-trigger
    │   ├── NavigationMenuContent NavigationMenuScope.NavigationMenuContent { item -> }                        slot navigation-menu-content
    │   │   └── NavigationMenuLink    NavigationMenuScope.NavigationMenuLink(onClick, current) { link -> }     slot navigation-menu-link
    │   │       └── NavigationMenuLinkIcon  NavigationMenuScope.NavigationMenuLinkIcon(mirror) { }              slot navigation-menu-link-icon
    │   └── NavigationMenuLink    (a plain top-level link, no trigger)
    └── NavigationMenuIndicator   NavigationMenuScope.NavigationMenuIndicator(followHover) { indicator -> }    slot navigation-menu-indicator
```

An item is either a trigger with a content panel or a single link. The root and the list are `Box`es: lay the items out in a `Row` (or `Column`) yourself, and put a trigger and its panel in a `Column` so the panel appears below it. The indicator takes no layout space; place it beside the items inside the list.

## Usage

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsDataTest.kt#navigation-menu-basic"
```

The open item is `state.value` (`null` when closed). Pressing a link runs its `onClick` and closes the menu (`closeOnSelect`). `current = true` marks the current page (state description `current page`).
Enter/Space on a trigger toggles its panel and keeps focus on the trigger; Down opens it and moves into the first link; Escape closes it and returns focus; focus leaving the menu closes it with reason `FocusOut`.

### Hover

Hovering a trigger opens it after `delay` ms (immediately while another item is open); leaving closes it after `closeDelay` ms unless the pointer is over the panel. `openOnHover = false` turns hover off. A click on a trigger the pointer opened keeps it open; after Escape or a closing click it stays closed until the pointer leaves.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsDataTest.kt#navigation-menu-hover"
```

### Controlled, vertical and the controller

`value` (`Controlled(open)`, also while closed) makes the open item yours: store what `onValueChange` reports; it runs first and may `details.cancel()`. A vertical menu moves with Up/Down and opens a panel with Right. A `disabled` trigger is skipped by Tab and never opens. `closeOnSelect = false` (or per link) keeps the panel open after a link press.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsDataTest.kt#navigation-menu-controlled"
```

### Viewport

Add `NavigationMenuViewport()` beside the list and the panels show in one popup that moves under the open trigger (beside it when vertical) instead of inline. A press outside then closes the menu (`OutsidePress`), Tab goes from the open trigger into its panel, and `NavigationMenuItemState.motion` says from which side an incoming panel arrives. It needs a `PopupHost`.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsP1Test.kt#p1-navigation-viewport"
```

## Own elements

Every part takes `render`, which draws its element with your own composable: put the given `modifier` on exactly one element and call `content` inside it (`PartRender<S>`, where `S` is the state the part's `content` gets). That element is then this part of this instance: slot, role, state, keys, press and focus come with the `modifier`, so give it no click or focus of its own. The part's `modifier` parameter, and marks in it such as `agentSecret()`, stay on a node around your element. A part of your own is a composable on the part's scope, which has the controller API as `api`. See [Build your own component](/guides/build-your-own-component).

## Styling

| Slot | Part | What to read in `content` |
|---|---|---|
| `navigation-menu` | root | `NavigationMenuState` |
| `navigation-menu-list` | `NavigationMenuList` | `NavigationMenuState` |
| `navigation-menu-item` | `NavigationMenuItem` | `NavigationMenuItemState` |
| `navigation-menu-trigger` | `NavigationMenuTrigger` | `NavigationMenuItemState` (`open`, `disabled`, `interaction`) |
| `navigation-menu-content` | `NavigationMenuContent` | `NavigationMenuItemState` |
| `navigation-menu-link` | `NavigationMenuLink` | `NavigationMenuLinkState` (`current`, `interaction`) |
| `navigation-menu-link-icon` | `NavigationMenuLinkIcon` | `NavigationMenuLinkIconState.mirror` |
| `navigation-menu-indicator` | `NavigationMenuIndicator` | `NavigationMenuIndicatorState` |

| State class | Fields |
|---|---|
| `NavigationMenuState` | `value: String?`, `open`, `orientation` |
| `NavigationMenuItemState` | `open` (this item is the open one), `disabled`, `interaction` |
| `NavigationMenuLinkState` | `current`, `interaction` |
| `NavigationMenuLinkIconState` | `mirror` |
| `NavigationMenuIndicatorState` | `open`, `orientation`, `visible`, `bounds: IndicatorBounds?` (`left`, `top`, `right`, `bottom`, `width`, `height` inside the list) |

The indicator sits under the open trigger, else under the current link (or under the hovered top-level item with `followHover`).

## API Reference

### NavigationMenu

| Parameter | Type | Default | Description |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | Root (slot `navigation-menu`). |
| `value` | `Controlled<String?>?` | `null` | Open item. |
| `defaultValue` | `String?` | `null` | Initially open item. |
| `onValueChange` | `((String?, ChangeDetails<NavigationMenuReason>) -> Unit)?` | `null` | Called first; `cancel()` refuses. |
| `orientation` | `Orientation` | `Horizontal` | Left/Right (swapped in RTL) when horizontal, Up/Down when vertical. |
| `delay` | `Duration` | `50.milliseconds` | Hover open delay. |
| `closeDelay` | `Duration` | `50.milliseconds` | Hover close delay. |
| `openOnHover` | `Boolean` | `true` | Open triggers on hover. |
| `closeOnSelect` | `Boolean` | `true` | Close after a link press. |
| `controller` | `Controller<NavigationMenuApi>?` | `null` | From `rememberNavigationMenuController()`. |
| `content` | `@Composable NavigationMenuScope.(NavigationMenuState) -> Unit` | required | The parts. |

### Parts

| Part | Parameters |
|---|---|
| `NavigationMenuList` | `modifier`, `content: @Composable (NavigationMenuState) -> Unit` |
| `NavigationMenuItem` | `value: String`, `modifier`, `content: @Composable (NavigationMenuItemState) -> Unit` |
| `NavigationMenuTrigger` | `modifier`, `disabled: Boolean = false`, `content: @Composable (NavigationMenuItemState) -> Unit` (inside an item) |
| `NavigationMenuContent` | `modifier`, `content: @Composable (NavigationMenuItemState) -> Unit` (inside an item; composed while open) |
| `NavigationMenuLink` | `onClick: () -> Unit`, `modifier`, `current: Boolean = false`, `closeOnSelect: Boolean? = null` (`null` = the root setting), `content: @Composable (NavigationMenuLinkState) -> Unit` |
| `NavigationMenuLinkIcon` | `modifier`, `mirror: Boolean = false`, `content: @Composable (NavigationMenuLinkIconState) -> Unit` |
| `NavigationMenuIndicator` | `modifier`, `followHover: Boolean = false`, `content: @Composable (NavigationMenuIndicatorState) -> Unit = {}` |

### NavigationMenuApi and reasons

| Member | Description |
|---|---|
| `value`, `isOpen` | The open item, or `null`; whether one is open. |
| `setValue(String?)` | Open an item or close with `null` (reason `Imperative`); `false` when canceled. |
| `close()` | Close the open item; `false` when canceled or already closed. |
| `focus(value = null)` | Focus the trigger/link of `value`, else the open item, else the first item. |
| `Orientation` | `Horizontal`, `Vertical` |
| `NavigationMenuReason` | `TriggerHover`, `TriggerPress`, `EscapeKey`, `ClosePress`, `OutsidePress`, `FocusOut`, `LinkPress`, `FindInPage`, `ParentClose`, `Imperative`. Emitted: `TriggerHover`, `TriggerPress` (including the Down key), `EscapeKey`, `FocusOut`, `LinkPress`, `Imperative`. |

Viewport: `NavigationMenuViewport(modifier, side, align, sideOffset = 4.dp, alignOffset, collisionPadding = 8.dp, anchor, content: (NavigationMenuViewportState, panel: () -> Unit))`, slot `navigation-menu-viewport`. `NavigationMenu` also takes `onOpenChangeComplete`.

## Accessibility

### Keyboard

| Key | Effect |
|---|---|
| `Tab` | Visits every enabled trigger and link in order (disabled triggers are skipped). |
| `ArrowRight` / `ArrowLeft` (`ArrowDown` / `ArrowUp` when vertical; swapped in RTL) | Move between top-level items; no wrap. |
| `Home` / `End` | First / last top-level item. |
| `Enter` / `Space` on a trigger | Toggle the panel; focus stays on the trigger. |
| `ArrowDown` on a trigger (`ArrowRight` when vertical) | Open the panel and move into its first link. |
| `ArrowDown` / `ArrowUp` in a panel (`ArrowRight` / `ArrowLeft` when vertical), `Home` / `End` | Move between the panel's links. |
| `Enter` on a link | Activate it (Space does not) and close the menu unless `closeOnSelect` is `false`. |
| `Escape` | Close the open panel and return focus to its trigger. |

Semantics: a trigger is a button with the state description `expanded`/`collapsed` (and disabled); a current link has the state description `current page`.

## Differences from ui-sdk React

- Panels are inline unless a `NavigationMenuViewport` is composed; placement props live on the viewport only. Not ported: per-`Content` popups and placement, `container`, `keepMounted`, `hiddenUntilFound`, arrow parts and nested menus. `ClosePress`, `FindInPage` and `ParentClose` are never emitted.
- `motion` has only the incoming values (`FromStart` / `FromEnd`): a leaving panel is not kept.
- `NavigationMenuLink` takes `onClick` and has no `href`: navigate in `onClick`.
- No `nested` state; the indicator exposes pixel `bounds` instead of `--active-item-*` variables.
- No per-item `disabled`: only triggers can be `disabled`.

ui-sdk React reference: https://ui-sdk.dev/docs/react/components/navigation-menu
