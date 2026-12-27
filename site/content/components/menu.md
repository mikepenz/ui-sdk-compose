---
title: Menu
description: A list of actions beside a trigger, with checkbox and radio items, submenus, context menus and typeahead.
section: components
group: Selection
order: 50
react: https://ui-sdk.dev/docs/react/components/menu
---

A menu is a list of **actions** that opens beside a trigger (or at the pointer for a context menu). Items run an action, toggle a checkbox, or choose a radio value; submenus nest. Arrow keys move through the items, typeahead finds an item by its label, Enter or Space chooses, Escape closes and returns focus. Several menus in a row make a [Menubar](/components/menubar). To choose a value for a form field use [Select](/components/select).

## Installation

```kotlin
commonMain.dependencies {
    implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1") // brings ui-sdk-compose and ui-sdk-core
}
```

The library is on no remote Maven repository: use `includeBuild` or publish it to `mavenLocal()` ([Installation](/start/installation)).

```kotlin
import com.mikepenz.uisdk.components.menu.Menu
import com.mikepenz.uisdk.components.menu.MenuSub
import com.mikepenz.uisdk.components.menu.MenuItemIndicator
import com.mikepenz.uisdk.components.menu.MenuOpenFocus
import com.mikepenz.uisdk.components.menu.rememberMenuController
```

`MenuSub` is an extension of `MenuContentScope`, and `MenuItemIndicator`, `MenuItemIcon`, `MenuShortcut` and `MenuArrow` are top-level composables: import them. The other parts are scope members.

**Compose it below `UiSdkRoot`** (or a `PopupHost` of your own). `MenuContent` is rendered by the nearest `PopupHost`, which owns the shared layer stack (Escape closes one level, outside presses, focus-out) and places the popup. Without a host it falls back to Compose's `Popup` with no shared layer stack, modality or window-blur dismissal. `Menu` has no root `Box` and no `modifier`: its parts compose directly into your layout.

## Composition

```text
Menu
├─ MenuTrigger                     menu-trigger
├─ MenuContextTrigger              menu-context-trigger   (right-click, long press, Shift+F10)
└─ MenuContent                     menu-content           (popup, rendered by the host)
   ├─ MenuItem                     menu-item
   ├─ MenuCheckboxItem             menu-checkbox-item
   ├─ MenuRadioGroup               menu-radio-group
   │  └─ MenuRadioItem             menu-radio-item
   ├─ MenuGroup                    menu-group
   │  └─ MenuGroupLabel            menu-group-label
   ├─ MenuSeparator                menu-separator
   ├─ MenuSub { }                  (extension; opens a submenu)
   │  ├─ MenuSubTrigger            menu-sub-trigger
   │  └─ MenuSubContent            menu-sub-content
   ├─ MenuItemIndicator            menu-item-indicator    (top-level; inside an item)
   ├─ MenuItemIcon                 menu-item-icon
   ├─ MenuShortcut                 menu-shortcut          (display hint; the item's `shortcut` runs it)
   └─ MenuArrow                    menu-arrow
```

`MenuContent` stacks its items in a `Column` (with `render` you lay them out); the menu registers every item for focus order and typeahead.

## Usage

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#menu-basic"
```

- **Open:** press, Enter or Space on the trigger opens at the first item; ArrowDown opens at the first, ArrowUp at the last. A pointer press focuses the menu container (no item) instead.
- **Press, drag, release:** a mouse or pen opens the menu as the button goes down, like a native menu. Hold on (200 ms) and release over an item to choose it, submenus opening on the way, or release outside to close it (`trigger-release`). A quick release, or one on the trigger, leaves it open. A finger opens the menu on release.
- **Move:** ArrowDown / ArrowUp (wrapping unless `loop = false`), Home / End. **Disabled items are focus stops** that do nothing when chosen; separators and group labels are not.
- **Typeahead:** letters focus the next item whose `label` starts with them.
- **Choose:** Enter, Space or a press calls the item's `onSelect(event)` (its `event.preventDefault()` keeps the menu open and skips `onAction`), then the menu's `onAction(value, details)` and closes the menu (`closeOnSelect`), returning focus to the trigger. Both may [suspend](#pending-items).
- **Close:** Escape (focus returns to the trigger), Tab, an outside press (no action runs, and by default the press [does nothing else](#presentation-and-modality)), a press on the trigger. `onOpenChange` reports `PopupReason` values (`trigger-press`, `item-press`, `escape-key`, `outside-press`, `focus-out`, `submenu-switch`, ...); `details.cancel()` refuses.

### Checkbox and radio items

Checkbox items toggle independently and radio items choose one value of their group; both **stay open** by default (`closeOnSelect = false`). `MenuItemIndicator` renders only while its item is checked (or with `keepMounted`). Each item has its own callback first (`onCheckedChange(checked, details)` / the group's `onValueChange(value, details)`, both cancelable) and then the menu's `onCheckedChange(checked, MenuCheckedDetails(value, reason, source))` / `onValueChange(value, MenuRadioDetails(group, reason, source))`. `checked` / `defaultChecked` and the group's `value` / `defaultValue` select controlled or uncontrolled.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#menu-checkbox-radio"
```

### Submenus

`MenuSub { MenuSubTrigger(...); MenuSubContent { ... } }` nests a menu. It opens on hover after `delay` (default 100 ms; per submenu via `MenuSub(delay = ...)`), ArrowRight (ArrowLeft in right-to-left text), Enter, Space or a press. ArrowLeft or Escape closes only the submenu and focus returns to its trigger; choosing a submenu item closes every level and focuses the root trigger. Moving the pointer toward the open submenu across other items does not switch away (`isHeadingToward(from, to, target)` is the geometry test).

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#menu-submenu"
```

### Context menus

`MenuContextTrigger` is a focusable area. A right-click (or a long press on touch) opens the menu **at the pointer**; Shift+F10 or the context-menu key opens it at the area's center with focus on the first item; a left click does nothing. Closing with Escape or after choosing returns focus to the area (an outside press does not restore focus).

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#menu-context"
```

### Controller and payload

`rememberMenuController()` returns a `Controller<MenuApi>`. `open(focus, payload)` opens the menu with `MenuOpenFocus.First`, `Last`, `Popup` (the container) or `None` and returns a `Deferred<PopupResult>`; the payload reaches `MenuContentState.payload` (a `MenuTrigger(payload = ...)` hands over its own).

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOverlaysTest.kt#menu-controller"
```

Inside a [Menubar](/components/menubar) a `Menu` joins the bar automatically.

### Menus from data

`MenuData` describes a menu (items, checkboxes, radio groups, groups, separators, submenus). Give it to the menu as `Menu(items = data)` (or `MenuSub(items = ...)`): `MenuContent()` and `MenuSubContent()` then render it, and `MenuItems(item = ...)` does with your own drawing. The [agent bridge](/agents/bridge) can also search and act on such a menu while it is closed; `agentHidden` entries are never told to it and `agentConfirm` asks before they run. `MenuItems(data)` renders a list the menu was not given. Item shortcuts run while the menu is open. To run them while it is closed, attach `data.shortcutBindings(onAction)` to a focused ancestor with `Modifier.shortcuts`. A composed `MenuItem(shortcut = "mod+n")` behaves the same in an open menu.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsP1Test.kt#p1-menu-data"
```

### Pending items

`onSelect` and `onAction` may suspend, as they may return a promise in ui-sdk. Each starts at once, and `onAction` does not wait for `onSelect`, so call `preventDefault()` before the first suspension. While either runs the item is `pending` (`disabled` for semantics, not choosable again) and the menu stays open; it closes when both returned. An exception (a `withTimeout` included) keeps it open with `MenuItemState.error`, until the item is chosen again. Closing the menu does not stop them; a `Menu` leaving the composition cancels them. `pendingAnnouncement` is spoken after a second.

### Presentation and modality

`presentation = Presentation.Sheet` / `Auto` shows the menu as a bottom sheet that swipes away; it is modal unless `modal = OverlayModal.False`, and submenus open as sheets over it. Context menus and menubar menus are always popovers.

With `modal` unset, a press outside only closes the menu and does not reach what is behind it (ui-sdk's `"pointer"`); `modal = OverlayModal.False` lets it through and `OverlayModal.True` also makes the page inert. `consumeOutsidePress` overrides just the press. The triggers and the bar of a `Menubar` stay usable, and a right-click elsewhere in a context area moves the menu there. `onPayloadChange(payload, details)` hears a new payload and may `cancel()` it.

Each item says its position in its menu (`CollectionItemInfo`), in the order shown.

## Own elements

Every part that has an element takes `render`, which draws that element with your own composable: put the given `modifier` on exactly one element and call `content` inside it (`PartRender<S>`, where `S` is the state the part's `content` gets). That element is then this part of this instance: slot, role, state, keys, press and focus come with the `modifier`, so give it no click or focus of its own. The part's `modifier` parameter, and marks in it such as `agentSecret()`, stay on a node around your element. `Menu` itself has no element, so it has none. `MenuItems` only loops and `MenuSub` has no element of its own. A part of your own is a composable on the part's scope, which has the controller API as `api`. See [Build your own component](/guides/build-your-own-component).

## Styling

| Slot | Part | What to read in `content` |
|---|---|---|
| `menu-trigger` | `MenuTrigger` | `MenuTriggerState`: `open`, `disabled`, `interaction` |
| `menu-context-trigger` | `MenuContextTrigger` | `MenuContextTriggerState`: `open`, `disabled` |
| `menu-content`, `menu-sub-content` | `MenuContent`, `MenuSubContent` | `MenuContentState`: `open`, `nested`, `side`, `align`, `startingStyle`, `endingStyle`, `payload`, `sheet` |
| `menu-item`, `menu-checkbox-item`, `menu-radio-item`, `menu-sub-trigger` | items | `MenuItemState`: `highlighted`, `disabled`, `destructive`, `checked` (`null` for plain items), `interaction`, `pending`, `error` |
| `menu-item-indicator` | `MenuItemIndicator` | `MenuItemIndicatorState.checked` |
| `menu-item-icon` | `MenuItemIcon` | `MenuItemIconState.mirror`, the flag you passed (flip directional icons in right-to-left text) |
| `menu-arrow` | `MenuArrow` | `MenuArrowState`: `open`, `side`, `align`, `offset` (px along the edge) |
| `menu-group`, `menu-group-label`, `menu-radio-group`, `menu-separator`, `menu-shortcut` | structure | none |

`highlighted` is the item that holds focus. The state's `side` / `align` tell where the popup landed after flipping.

## API Reference

### Menu

| Parameter | Type | Default | Description |
|---|---|---|---|
| `open` / `defaultOpen` | `Boolean?` / `Boolean` | `null` / `false` | Controlled / initial state. |
| `onOpenChange` | `((Boolean, ChangeDetails<PopupReason>) -> Unit)?` | `null` | Open changes. |
| `onOpenChangeComplete` | `((Boolean) -> Unit)?` | `null` | After the change finished. |
| `modal` | `OverlayModal?` | `null` | `True` makes the page inert while open, `False` (and `TrapFocus`) lets outside presses through; `null` inherits from a `Menubar`, else consumes outside presses without being modal. |
| `dismissible` / `onDismissAttempt` | `Boolean` / `((ChangeDetails<PopupReason>) -> Unit)?` | `true` / `null` | Guard Escape, outside presses, focus-out. |
| `loop` | `Boolean` | `true` | Arrows wrap. |
| `delay` | `Duration` | `100.milliseconds` | Hover wait before submenus open. |
| `onAction` | `(suspend (String, MenuActionDetails) -> Unit)?` | `null` | A plain item (also of submenus) was chosen; pending while it runs. |
| `onCheckedChange` | `((Boolean, MenuCheckedDetails) -> Unit)?` | `null` | A checkbox item changed. |
| `onValueChange` | `((String?, MenuRadioDetails) -> Unit)?` | `null` | A radio group changed. |
| `controller` | `Controller<MenuApi>?` | `null` | See below. |
| `presentation` | `Presentation` | `Popover` | `Popover`, `Sheet`, `Auto`. |
| `consumeOutsidePress` | `Boolean?` | `null` | Whether an outside press only closes; `null` follows `modal` (only `False` and `TrapFocus` let it through). |
| `pendingAnnouncement` | `String?` | `null` (`ScreenReaderStrings.loading`) | Spoken after a second pending. |
| `onPayloadChange` | `((Any?, ChangeDetails<PopupReason>) -> Unit)?` | `null` | A new payload; cancelable. |
| `items` | `List<MenuData>?` | `null` | The entries as data. |
| `content` | `@Composable MenuScope.() -> Unit` | required | The parts. |

### Parts

| Part | Parameters |
|---|---|
| `MenuTrigger` | `modifier`, `disabled = false`, `focusableWhenDisabled = false`, `payload: Any? = null`, `label: String? = null` (typeahead name inside a menubar), `content: (MenuTriggerState) -> Unit` |
| `MenuContextTrigger` | `modifier`, `disabled = false`, `payload: Any? = null`, `content: (MenuContextTriggerState) -> Unit` |
| `MenuContent` | `modifier`, `side: Side? = null` (bottom), `align: Align? = null` (start), `sideOffset = 4.dp`, `alignOffset = 0.dp`, `collisionPadding = 8.dp`, `arrowSize: DpSize? = null`, `finalFocus: PopupFinalFocus = Trigger`, `arrowPadding = 6.dp`, `keepMounted = false`, `backdrop`, `content: MenuContentScope.(MenuContentState) -> Unit` (default: the menu's `items`) |
| `MenuItem` | `value: String`, `modifier`, `label = value`, `disabled = false`, `destructive = false`, `closeOnSelect = true`, `onSelect: (suspend (SelectEvent) -> Unit)? = null`, `shortcut: String? = null`, `content: (MenuItemState) -> Unit` |
| `MenuCheckboxItem` | `value`, `modifier`, `label = value`, `disabled`, `checked: Boolean? = null`, `defaultChecked = false`, `onCheckedChange: ((Boolean, ChangeDetails<MenuSelectionReason>) -> Unit)? = null`, `closeOnSelect = false`, `onSelect`, `content` |
| `MenuRadioGroup` | `modifier`, `value: Controlled<String?>? = null`, `defaultValue: String? = null`, `name: String? = null`, `onValueChange: ((String?, ChangeDetails<MenuSelectionReason>) -> Unit)? = null`, `content: () -> Unit` |
| `MenuRadioItem` | `value`, `modifier`, `label = value`, `disabled`, `closeOnSelect = false`, `onSelect`, `content` |
| `MenuGroup` | `modifier`, `content: () -> Unit` |
| `MenuGroupLabel` | `modifier`, `content: () -> Unit` |
| `MenuSeparator` | `modifier`, `content: () -> Unit = {}` |
| `MenuSub` (extension) | `open`, `defaultOpen`, `onOpenChange`, `onOpenChangeComplete`, `loop: Boolean? = null`, `delay: Duration? = null`, `items: List<MenuData>? = null`, `content: MenuSubScope.() -> Unit` |
| `MenuSubTrigger` | `modifier`, `label: String` (required), `disabled = false`, `content: (MenuItemState) -> Unit` |
| `MenuSubContent` | `modifier`, `side: Side = End`, `align: Align = Start`, `sideOffset = 0.dp`, `alignOffset = 0.dp`, `collisionPadding = 8.dp`, `arrowSize`, `arrowPadding`, `keepMounted`, `backdrop`, `content: MenuContentScope.(MenuContentState) -> Unit` |
| `MenuItemIndicator` | `modifier`, `keepMounted = false`, `content: (MenuItemIndicatorState) -> Unit` |
| `MenuItemIcon` | `modifier`, `mirror = false`, `content: (MenuItemIconState) -> Unit` |
| `MenuShortcut` | `modifier`, `content: () -> Unit` |
| `MenuArrow` | `modifier`, `content: (MenuArrowState) -> Unit` |
| `MenuItems` | `items: List<MenuData>` (default: the menu's), `itemModifier`, `subContentModifier`, `groupLabel`, `separator`, `item: (MenuData.Labeled, MenuItemState) -> Unit` |

### Types

| Type | Members |
|---|---|
| `SelectEvent` | `source: ChangeSource`, `defaultPrevented`, `preventDefault()` |
| `MenuActionDetails` | `source` |
| `MenuCheckedDetails` | `value`, `reason: MenuSelectionReason`, `source` |
| `MenuRadioDetails` | `group: String?`, `reason`, `source` |
| `MenuSelectionReason` | `ItemPress`, `Imperative` |
| `MenuOpenFocus` | `First`, `Last`, `Popup`, `None` |
| `MenuApi` | `isOpen`, `setOpen(open, reason = Imperative)`, `open(focus = First, payload = null): Deferred<PopupResult>`, `close(returnValue = null, reason = Imperative)`, `toggle(reason = Imperative)`, `payload`, `focus()` (the trigger) |

Open reasons are `PopupReason` (see [Popover](/components/popover)).

## Accessibility

The popup has the menu role (`PopupSemantics.Role = "menu"`, `CollectionInfo` with the item count); items have the menu-item role (`Role.Button`, with `checked` for checkbox and radio items and `disabled` for disabled ones); radio groups have a radio-group role. The trigger exposes `Expanded` and `HasPopup`; a context area exposes `Expanded` and the expand and collapse actions, which open the menu at its center. Focus is **real** here: each item takes focus as the user moves (unlike the virtual highlight of the list pickers).

### Keyboard

| Key | Effect |
|---|---|
| Enter / Space / click on the trigger | Opens at the first item. |
| ArrowDown / ArrowUp on the trigger | Opens at the first / last item. |
| ArrowDown / ArrowUp | Move (wraps with `loop`), including disabled items, skipping separators. |
| Home / End | First / last item. |
| Letters | Typeahead by `label`. |
| Enter / Space | Choose the focused item. |
| ArrowRight (ArrowLeft in RTL) on a submenu trigger | Opens the submenu at its first item. |
| ArrowLeft (ArrowRight in RTL) / Escape in a submenu | Close only the submenu. |
| Escape | Closes one level; focus returns to the trigger. |
| Tab | Closes the menu. |
| Shift+F10 / Menu key on a context area | Opens it at the area's center. |

## Differences from ui-sdk React

- `MenuData` has no string shorthand, and closed-menu shortcuts are attached by you (`shortcutBindings`; no `itemShortcuts`).
- `modal` is a `Boolean?` whose unset value is ui-sdk's `"pointer"`. That is done by covering the window while the menu is open, so hover and wheel outside do not reach the page either, and a long press on a context area only closes its open menu.
- Press-drag-release needs a `PopupHost`.
- An item shortcut runs while its own menu level has focus; `MenuTrigger(shortcut)` opens the menu from anywhere under a `ShortcutHost`. There is no `aria-keyshortcuts` semantics in Compose.
- Every trigger of one `Menu` shares it.
- `createMenuController<Payload>()` is `rememberMenuController()`; payload is `Any?`. `container` has no equivalent.

ui-sdk React reference: https://ui-sdk.dev/docs/react/components/menu
