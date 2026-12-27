---
title: Keyboard and focus
description: Roving focus and one tab stop, typeahead, focusVisible, and the key-handling rules every component follows.
section: guides
order: 5
---
ui-sdk components follow WAI-ARIA keyboard patterns. This page explains the mechanisms behind them so you can rely on them in your own components.

## One tab stop, arrows move focus (roving focus)

A group of related items (tabs, toolbar buttons, radios, options) is **one** Tab stop. Tab enters the group on the current item and the next Tab leaves it; arrow keys, Home and End move real Compose focus between the items. Only the tab stop is focusable, so tests and code reach the other items with keys, not by requesting focus on them.

```viz roving
Roving focus: the group is one Tab stop. Tab enters on the current item, the next Tab leaves; arrows, Home and End move focus inside.
```

`Toolbar` is the clearest example, a single tab stop for mixed controls:

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsGuidesTest.kt#toolbar-roving"
```

The test tabs into the toolbar from a preceding element and asserts: the first button gets focus, ArrowRight moves to the second, End to the last, ArrowRight wraps to the first (`loop` defaults to `true`), Enter presses the button, and the next Tab leaves the toolbar instead of visiting every button.

The binding you use for your own groups is `rememberRovingFocus(keys, orientation, loop, …)` with `Modifier.rovingFocusGroup` and `Modifier.rovingFocusItem`; see [Build your own component](/guides/build-your-own-component). Two-dimensional grids use `rememberGridFocus`, and arrows by on-screen position use `rememberSpatialBounds` with `spatialItem`.

### Lazy lists

:::: details Roving focus in a LazyColumn or LazyRow
Pass `reveal` when the items are in a `LazyColumn` or `LazyRow`: it is called with the item's index before focusing an item that is not composed. `LazyListVirtualizer.scrollToIndex` scrolls only as far as needed and does not animate; `listState.scrollToItem` would put the row at the start.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsGuidesTest.kt#lazy-roving"
```

Scrolling the tab stop away does not take the group out of the Tab order. An item on screen may then take focus in place of the stop (the preferred one, else the first fully visible one): with `reveal` it passes focus on to the stop, which scrolls back in; without, it becomes the stop. This happens only when focus arrives, never while you scroll, and a request for focus on an item never scrolls to another. The same holds for `rememberOptionList`, `rememberTree` and `rememberGridFocus`.

A part that leaves a lazy list leaves its component too: a `Tabs` list treats a selected tab that scrolled away as removed and asks for another selection, so keep tabs in a scrolling `Row` rather than a lazy one.
::::

## Highlight instead of focus (virtual focus)

Popup lists (Select, Combobox, Autocomplete, Command) keep real focus in the content or the input and move a *highlight* through the options (`rememberOptionList(focus = ListFocus.Virtual)`). The highlight is state (`OptionState.highlighted`) and an active-descendant semantics key, not Compose focus. A list you build with `rememberOptionList` can use `ListFocus.Real` to focus the option itself.

:::: details Popups keep focus and move a highlight: details
The highlight of `rememberOptionList` can be controlled: pass `highlighted` and `onHighlightedChange`. The callback runs before every change, once per user action, with a `ListHighlightReason`; uncontrolled `details.cancel()` refuses it, controlled the highlight stays until you pass the new key back. `highlighted` is `Controlled<K?>?`: pass `Controlled(null)` where "nothing highlighted" is a value of yours (a search with an empty query or new results), and the listbox never shows a highlight of its own.
::::

## Selection

```viz selection
Click: only this one. Ctrl/Cmd+click or touch tap: toggle. Shift+click or Shift+arrows: range from the anchor. Space: toggle. Ctrl/Cmd+A: all. Escape: clear.
```

Bind it with `rememberSelection`, `Modifier.selectableItem` and `rovingFocusGroup`; see [the walkthrough](/guides/behavior-to-screen#without-a-component-a-behavior-used-directly).

## Typeahead

Typing characters selects the next item whose label starts with them. Characters typed within a delay (500 ms by default) form one query; Space counts only while a query is active. Bind it with `rememberTypeahead()` and `Modifier.typeaheadTarget(...)`, which uses `onPreviewKeyEvent` on the Unicode code point the key produced and consumes the keys it accepts. Do not place it above an editable text field.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsGuidesTest.kt#typeahead-target"
```

The test presses `c` (reports `Cherry`), waits for the typeahead delay, then types `b`, `a` (one query "ba", reports `Banana`).

```viz typeahead
Characters typed within 500 ms form one query matched against label starts; one repeated letter cycles; Space counts only while a query is active.
```

## focusVisible: rings for the keyboard only

`InteractionState.focusVisible` is true when focus arrived from the keyboard (or a text input), like CSS `:focus-visible`. Track it with `rememberInteractionState()` and `Modifier.interactionTracking(state)`, below an `InputModalityProvider`:

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsGuidesTest.kt#focus-visible"
```

The tests capture the pixels: focusing the element with Tab (from another focused element) draws the ring at its edge, while a mouse click focuses it without drawing one.

> [!NOTE]
> In `runComposeUiTest`, a Tab pressed while **nothing** is focused moves focus but is not seen by an `InputModalityProvider` that sits below the root, so the first element focused that way is not `focusVisible`. The tests here focus a sentinel element first. Whether a real window behaves the same has not been verified.

## pressed: what a touch shows

:::: details pressed behaves like foundation clickable
`InteractionState.pressed` behaves like foundation's `clickable`. Inside a scrolling list a finger shows as pressed only after the tap timeout, so a scroll that starts on a row shows nothing, and a press ends as soon as the list (or a swipe around the element) takes the pointer. A quick tap still shows, and a mouse or pen shows at once.
::::

## Rules every component follows

:::: details The key-handling rules (8)
- Keys are handled with `onPreviewKeyEvent` on the key-down, matched by character (`utf16CodePoint`), never by physical key. The "primary" modifier is Meta on Apple platforms and Ctrl elsewhere, decided by `LocalIsApple` (set it with `ProvideIsApple`; it defaults to `false`).
- **Consume handled keys** (return `true`), or enclosing components also react: a popup's Escape, a toolbar's arrows. Inline editors consume Escape on purpose.
- Enter and Space: a Switch and a Checkbox toggle on Space only; Enter is left to the form. Buttons press with both. A remote's D-pad center counts as Enter wherever Enter activates, and toggles a Switch and a Checkbox; inside a text editor it stays with the text field.
- Do not put `clickable` or `focusable` on a part that is also a roving item or popup trigger; the library's press helper decides focusability, and a second focus target breaks the single-tab-stop contract. Use `pointerInput { detectTapGestures }` plus `onPreviewKeyEvent`.
- Disabled items usually stay reachable by arrows (focusable but inert); items flagged not focusable are skipped.
- Shortcuts: `Modifier.shortcut("mod+k") { … }` runs while focus is inside the element it is applied to; `mod` is Meta when `LocalIsApple` is true, else Ctrl. For shortcuts that work anywhere in the app see [Shortcuts and input hints](/guides/shortcuts). It runs ahead of the content; with `afterDescendants = true` it runs only for keys the focused content left unused, so a text field keeps its arrows, Enter and typing (bare-character shortcuts need a `ShortcutHost` above to know a desktop field has focus).
- IME composition is not handled by key-driven components (`TokenInput` states this). Text fields rely on `BasicTextField`.
- Announcements go through an `Announcer` (`rememberAnnouncer`, `AnnouncerHost`, `LocalAnnouncer`), the polite and assertive live regions.
::::
