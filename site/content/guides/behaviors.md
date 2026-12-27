---
title: Behaviors
description: Reference of the headless behaviors in ui-sdk-core and where each Compose binding lives, to choose before writing interaction logic yourself.
section: guides
order: 8
---
A behavior is tested, headless logic. This page maps a *need* to the core state class (`com.mikepenz.uisdk.core.<area>`) and the Compose binding (`com.mikepenz.uisdk.compose.<area>`). Reuse one before writing interaction logic. Each ui-sdk behavior is documented upstream at `https://ui-sdk.dev/docs/core/behaviors/<kebab-name>`; the exhaustive list of public names is the repository's [API index](github:docs/API-INDEX.md).

Core factories are `createX(...)` returning `XState` (mirroring ui-sdk's `createX`); the Compose binding is `rememberX(...)` plus `Modifier` extensions.

## Focus and navigation

| Need | Core | Compose binding |
|---|---|---|
| One Tab stop in a group, arrows, Home and End move focus | `createRovingFocus` → `RovingFocusState` (`core.focus`) | `rememberRovingFocus`, `Modifier.rovingFocusGroup`, `Modifier.rovingFocusItem` (`compose.focus`) |
| Two-dimensional grid focus (rows and columns) | `createGridFocus` → `GridFocusState` | `rememberGridFocus`, `gridFocusGroup`, `gridFocusItem` |
| Arrow navigation by on-screen position | `spatialMove`, `nearestInDirection` | `rememberSpatialBounds`, `Modifier.spatialItem` |
| Type-to-select | `createTypeahead` → `Typeahead` (`core.typeahead`) | `rememberTypeahead`, `Modifier.typeaheadTarget` (`compose.typeahead`) |
| Keyboard shortcuts inside an element | `parseShortcuts`, `matchesShortcut` (`core.platform`) | `Modifier.shortcut(spec)`, `Modifier.shortcuts(...)` (`compose.platform`) |
| [App-wide shortcuts](/guides/shortcuts) | `createShortcutRegistry` → `ShortcutRegistry` | `ShortcutHost`, `rememberShortcut`, `ShortcutLayer`, `shortcutScope`, `rememberShortcutHint` |
| Keep focus when a focused item is removed or moves | | `rememberFocusRecovery`, `focusRecoveryItem`, `keepFocus` (`compose.focus`) |

## Lists, selection and trees

| Need | Core | Compose binding |
|---|---|---|
| Highlighted option list with filter, typeahead, Page keys, virtual or real focus | `createOptionList` → `OptionListState` (`core.list`) | `rememberOptionList`, `optionListItems`, `Modifier.optionList`, `optionListKeyboard`, `optionListItem` (`compose.list`) |
| Selection rules (click, Ctrl, Shift, Ctrl+A) | `createSelection` → `SelectionState` (`core.selection`) | `rememberSelection`, `selectableItem`, `selectionKeys` |
| Drag-to-select | `createLasso` → `LassoState` | `rememberLasso`, `lassoItem`, `lassoSelect` |
| Cell ranges in a grid | `createCellRange` → `CellRangeState` | `rememberCellRange`, `cellRangeGroup`, `cellRangeItem` (`compose.selection`) |
| Tree rows with expand, select, check and the tree keys | `createTree` → `TreeState`, `createTreeCollection` (`core.tree`) | `rememberTree`, `Modifier.tree`, `treeItem`, `treeItemIndicator`, `treeItemCheckbox` (`compose.tree`) |
| Long lists, windowing | `createVirtualizer` → `VirtualizerState` | `rememberVirtualizer` (adapter for `LazyColumn` / `LazyRow`) |
| Chat logs that follow new content | `createStickToBottom` | `rememberStickToBottom`, `Modifier.stickToBottom` |
| Edit a value in place | `createInlineEdit` → `InlineEditState` | `rememberInlineEdit`, `inlineEditTrigger`, `inlineEditInput` |
| Wheel-style scroll picker | `bindScrollPicker` → `ScrollPickerState` | `rememberScrollPicker`, `Modifier.scrollPicker` (`compose.list`) |
| Earlier entries back with ArrowUp | `createInputHistory` → `InputHistory` (`core.text`) | `rememberInputHistory`, `Modifier.inputHistory` (`compose.focus`) |

## Popups and layers

| Need | Core | Compose binding |
|---|---|---|
| Popup state: open, hover delay, Escape, outside press, focus return | `createPopup` → `PopupState`, `popoverPreset` / `dialogPreset` / `tooltipPreset` / `hoverCardPreset` / `menuPreset`, `PopupReason` (`core.popup`) | `rememberPopup`, `Modifier.popupTrigger`, `PopupContent`, `PopupHost` (`compose.popup`, `compose.layer`) |
| Your own layer on the shared dismissal stack | `LayerStack`, `createLayer` (`core.layer`) | `rememberLayer`, `Modifier.layer`, `rememberLayerHost` |
| Place content beside an anchor, flip and shift | `computePosition` (`core.position`) | `AnchoredBox` (`compose.position`) |
| Open and close with an exit animation | `PanelState`, `EnterExitState` (`core.motion`) | `rememberPanel`, `Modifier.panelPresence`, `rememberEnterExit` (`compose.motion`) |

## Drag, move and gestures

| Need | Core | Compose binding |
|---|---|---|
| A drag source | `bindDrag`, `createAutoScroll` (`core.drag`) | `Modifier.dragSource` |
| A copy that follows the pointer (`bindDragPreview`) | | `DragPreviewHost`, `dragPreviewSource`; `preview = true` on reorder, tree reorder and transfer (`compose.drag`) |
| Reorder a list or grid by pointer or keyboard | `createReorder` → `ReorderState` | `rememberReorder`, `reorderContainer`, `reorderItem` (`compose.drag`) |
| Move items between lists (kanban) | `createTransfer` → `TransferState` | `rememberTransfer`, `transferContainer`, `transferList`, `transferItem`, `transferBoard` |
| Reorder and re-nest tree rows | `createTreeReorder` → `TreeReorderState` | `rememberTreeReorder`, `treeReorderContainer`, `treeReorderItem` |
| Free positions, resize boxes, spans on tracks | `createMove`, `createResize`, `createSpans` (`core.move`) | `rememberMove` / `movable`, `rememberResize` / `resizable` / `resizeHandle`, `rememberSpans` / `spanTrack` / `spanItem` (`compose.move`) |
| Two-dimensional value area (color picker, pad) | `createArea` → `AreaState` | `rememberArea`, `areaSurface`, `areaThumb` |
| Press and hold, repeat while held | `createHold`, `createRepeat` | `rememberHold`, `rememberRepeat`, `holdable`, `repeatable` |
| Swipe actions behind list rows | `createSwipeActions` → `SwipeActionsState` | `rememberSwipeActions`, `swipeRow`, `swipeContent`, `swipeActions`, `swipeActionButton` |
| Pan and zoom a surface | `createViewport` (`core.viewport`) | `rememberViewport`, `viewport`, `viewportItem`, `viewportTransform` |
| Connect ports with wires | `createConnect` → `ConnectState` | `rememberConnect`, `connectSurface`, `connectPort` (`compose.viewport`) |
| Try-before-you-choose preview | `createPreview` → `PreviewState` | `rememberPreview`, `previewGroup`, `previewOption` (`compose.move`) |
| Velocity, springs | `createVelocityTracker`, `solveSpring`, `projectDistance` (`core.gesture`) | |

## State, ownership and interaction

| Need | Core | Compose binding |
|---|---|---|
| Controlled or uncontrolled value | `Controllable`, `ChangeDetails`, `ChangeSource` (`core.change`) | `rememberControllable` → `ControllableState`, `rememberChange`, `rememberCommit` (`compose.change`) |
| Imperative handle for a component | `Controller`, `createController` | `rememberController`, `Controller.AttachEffect` |
| Hover, press, focus, `focusVisible` for styling | `InteractionState`, `InteractionTracker`, `InputModalityTracker` (`core.interaction`) | `rememberInteractionState`, `Modifier.interactionTracking`, `InputModalityProvider` (`compose.interaction`) |
| Polite and assertive live-region announcements | `AnnouncementQueue` (`core.platform`) | `rememberAnnouncer`, `AnnouncerHost`, `LocalAnnouncer` |
| ARIA-style roles | | `Modifier.uiRole(UiRole.X, ...)` (`compose.semantics`) |
| Undo and redo, history of changes | `UndoStack`, `History`, `HistoryRecorder`, `stageChanges` (`core.history`) | [`ObserveChanges`, `ChangeScope`, `rememberChangeReporter`](/guides/observing-changes) (`compose.change`) |
| Keyboard type and autofill for a field | `inputHints` (`core.text`) | [`InputHintKind.keyboardOptions`, `Modifier.inputHints`](/guides/shortcuts#input-hints) (`compose.text`) |
| Time in tests | `Scheduler`, `ManualScheduler`, `CoroutineScheduler` (`core.gesture`) | |

## Value models for specific controls

These have core state with their own Compose-facing components rather than general bindings:

| Control | Core |
|---|---|
| Slider, NumberInput, Progress, Meter | `SliderMachine`, `NumberInputMachine`, `ProgressState`, number parsing and formatting (`core.number`) |
| Calendar, DatePicker, DateInput, TimeInput | `IsoDate`, `CalendarState`, `DatePickerState`, `DateInputMachine` (`core.date`) |
| ColorPicker | color model, parse, format, convert, `ColorPickerMachine` (`core.color`) |
| OTP Input, Rating, Carousel, Token Input | `OtpInputMachine`, `RatingMachine`, `CarouselState`, `TokenInputMachine` |
| Fuzzy and substring matching, input undo history | `core.text` |

## Examples

### Connecting ports

A drag from a port pulls out a wire; with the keyboard Enter starts one, arrows choose the other end and Enter connects.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsP5Test.kt#p5-connect"
```

### Pan and zoom inside a scrolling page

`rememberViewport` takes every drag and wheel, which suits a canvas that fills the window. A graph or map inside a page that scrolls can leave the page what it needs, with a surface the size of its frame:

- `origin = ViewportOrigin.Center`: the pan is measured from the frame's center (`center + point * zoom + pan` on screen), so a resize keeps the same point in the middle while the pan is 0. `viewportTransform` then scales the content around its center, so fill the frame with it.
- `coverFrame = true`: the pan stops at `size / 2 * (zoom - 1)` to either side, so the surface keeps covering the frame. A resize moves it back in range at once, with the reason `resize`.
- `wheelPans = false`: the plain wheel is never taken. Ctrl or Command with the wheel zooms.
- `dragAtRest = false`: at `minZoom` a drag with one pointer, mouse, pen or finger, is not taken. Above it the drag pans once past the touch slop, so a tap still reaches the content.

Two fingers always pinch. The keys and the methods of the binding zoom around the frame's center, the wheel around the pointer and a pinch around the fingers.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsP5Test.kt#p5-viewport-page"
```

These options are not part of ui-sdk. All four are also on the core `ViewportOptions`. `Modifier.viewport(passAtRest = true)` is a narrower rule: at 100% zoom it leaves the plain wheel and a finger or pen drag to the page, and keeps a mouse drag.

### Cell ranges

Shift and the arrows, a mouse drag or a Shift-click select a block. `text(read)` and `paste(text, write)` move it through the clipboard as tab-separated text.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsP5Test.kt#p5-cell-range"
```

### Preview before choosing

Hovering, sliding a press across the options or arrowing to one shows it; release or Enter keeps it, leaving or Escape puts it back.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsP5Test.kt#p5-preview"
```

### Scroll picker

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsP5Test.kt#p5-scroll-picker"
```

### Focus after a removal

The focused name is removed and focus goes to the one that took its place. Pass `fallback` to choose another, and call `keepFocus(key)` after a change of your own that should take focus along.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsP5Test.kt#p5-focus-recovery"
```

### Drag preview

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsP5Test.kt#p5-drag-preview"
```

The ready-made components that assemble these are on [Components](/components). To combine behaviors into a new component, see [Build your own component](/guides/build-your-own-component).

## Your own list

The list is data, the highlight is scrolled into view through `listState`, Page keys move by what is visible, and a move recomposes only the options it concerns (read `list.isSelected(key)`, not the selection).

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsDataTest.kt#option-list"
```

Groups, separators and several selected options:

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsDataTest.kt#option-list-multiple"
```
