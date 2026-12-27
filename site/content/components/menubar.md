---
title: Menubar
description: A bar of menus that is one tab stop, with arrow-key movement between triggers and menus.
section: components
group: Selection
order: 60
react: https://ui-sdk.dev/docs/react/components/menubar
---

A menubar groups several [Menu](/components/menu)s (File, Edit, View) into one composite control. The bar is a single tab stop (the trigger used last), Left / Right (Up / Down when vertical) move between triggers, an open menu switches to its neighbour with the same keys, and pointing at another trigger while a menu is open switches after a short rest. `Menubar` has no parts of its own: you put ordinary `Menu`s inside it and they join the bar automatically.

## Installation

```kotlin
commonMain.dependencies {
    implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1") // brings ui-sdk-compose and ui-sdk-core
}
```

The library is on no remote Maven repository: use `includeBuild` or publish it to `mavenLocal()` ([Installation](/start/installation)).

```kotlin
import com.mikepenz.uisdk.components.menubar.Menubar
import com.mikepenz.uisdk.components.menubar.Orientation
import com.mikepenz.uisdk.components.menu.Menu
```

**Compose it below `UiSdkRoot`** (or a `PopupHost` of your own). Each menu's content is rendered by the nearest `PopupHost` (shared layer stack for Escape, outside presses and focus-out). Without a host it falls back to Compose's `Popup` with no shared layer stack or window-blur dismissal. Inside a bar menus always open as popovers.

## Composition

```text
Menubar                      slot menubar   (a Row, or a Column when vertical)
└─ Menu (one per entry)      see the Menu page for its parts
   ├─ MenuTrigger(label)     menu-trigger
   └─ MenuContent            menu-content
```

`Menubar { state -> ... }` receives a `MenubarState`.

## Usage

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#menubar-basic"
```

- **Tab stop:** the bar is entered once, on the trigger used last (the first at the start). Give each `MenuTrigger` a `label`: typing a letter on a trigger moves focus to the trigger whose label starts with it.
- **On a trigger:** Left / Right move between triggers (wrapping unless `loop = false`), Home / End jump to the first / last, Down, Enter or Space open the menu at the first item, Up opens at the last. Disabled triggers stay focusable but never open.
- **In an open menu:** Left / Right switch to the previous / next **enabled** menu (entering or leaving submenus first) and open it at the first item; Escape closes the menu and returns focus to its trigger; Tab closes it.
- **Pointer:** pointing at another trigger while a menu is open switches to it after the pointer rests 100 ms (crossing triggers on the way does not); hovering with nothing open does nothing; pointing at a disabled trigger closes the open menu.

`disabled = true` stops every menu from opening while the triggers stay focusable; `modal` is handed to every menu that does not set its own.

### Vertical bars

With `orientation = Orientation.Vertical` Up / Down move between triggers and the forward arrow (Right, Left in right-to-left text) opens the menu; Left returns from the menu to its trigger.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#menubar-vertical"
```

### Controller

`rememberMenubarController()` returns a `Controller<MenubarApi>`: `focus()` moves focus to the tab-stop trigger, `isOpen` tells whether a menu is open and `close()` closes the open menu (and its submenus; `false` when none was open).

## Own elements

Every part takes `render`, which draws its element with your own composable: put the given `modifier` on exactly one element and call `content` inside it (`PartRender<S>`, where `S` is the state the part's `content` gets). That element is then this part of this instance: slot, role, state, keys, press and focus come with the `modifier`, so give it no click or focus of its own. The part's `modifier` parameter, and marks in it such as `agentSecret()`, stay on a node around your element. See [Build your own component](/guides/build-your-own-component).

## Styling

| Slot | Part | What to read in `content` |
|---|---|---|
| `menubar` | `Menubar` | `MenubarState`: `orientation`, `disabled`, `open` (a menu is open), `modal` (`Boolean?`) |
| `menu-trigger`, `menu-content`, ... | the menus inside | as on the [Menu](/components/menu) page |

The bar draws nothing; style the triggers through your `MenuTrigger` content (`MenuTriggerState.open` marks the active one).

## API Reference

### Menubar

| Parameter | Type | Default | Description |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | Applied to the `Row` / `Column`. |
| `orientation` | `Orientation` | `Horizontal` | `Horizontal` or `Vertical`: which arrows move between triggers. |
| `loop` | `Boolean` | `true` | Wrap between triggers and menus; also combined with each menu's own `loop`. |
| `disabled` | `Boolean` | `false` | Nothing opens; triggers stay focusable. |
| `modal` | `OverlayModal?` | `null` | Inherited by menus that do not set `modal`. |
| `controller` | `Controller<MenubarApi>?` | `null` | See below. |
| `content` | `@Composable (MenubarState) -> Unit` | required | The menus. |

`MenubarApi`: `focus()`, `isOpen: Boolean`, `close(reason = Imperative): Boolean`. `Orientation`: `Horizontal`, `Vertical`.

Reasons of the menus inside are `PopupReason` values; a menu opened by switching reports `trigger-press` (keyboard / click) or `trigger-hover` (pointer), and the menu it replaces closes with `submenu-switch`.

## Accessibility

A single tab stop for the whole bar; triggers expose `Expanded` and `HasPopup`; open menus have the menu role (see [Menu](/components/menu)). Compose has no `menubar` role, so the bar itself carries only its slot. See `docs/GAPS.md`.

### Keyboard

| Key | Effect |
|---|---|
| Tab | Enters on the last-used trigger, leaves the bar; closes an open menu. |
| Left / Right (Up / Down vertical) on a trigger | Previous / next trigger. |
| Home / End on a trigger | First / last trigger. |
| Letter on a trigger | Trigger whose `label` starts with it. |
| Down / Enter / Space on a trigger | Open at the first item. |
| Up on a trigger | Open at the last item. |
| Left / Right inside an open menu | Switch to the previous / next enabled menu (enter or leave submenus first). |
| Escape | Close and return focus to the trigger. |

## Differences from ui-sdk React

- None in the bar's API (`orientation`, `loop`, `disabled`, `modal`, `controller`); there is no separate `Menubar*` part set, exactly as in React.
- The differences of [Menu](/components/menu) apply. Its menus are always popovers; data-driven menus use `MenuItems` per menu (there is no `items` prop).
- The bar carries no `menubar` ARIA role (Compose has none).

ui-sdk React reference: https://ui-sdk.dev/docs/react/components/menubar
