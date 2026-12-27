---
title: Styling
description: Slots, part state and InteractionState: how to style unstyled components and build a small design-system layer on top.
section: guides
order: 2
---
The SDK has no colors, no `dp` sizes for looks, no shapes and no ripples. You style in three places: the `Modifier` you pass to each part, the part state its `content` lambda receives, and your own wrapper components.

## Slots

Every part applies `Modifier.uiSlot("<component>[-<part>]")`: the root uses the bare name, parts add the part name (`switch`, `switch-thumb`, `tabs-tab`, `select-trigger`). Overlay and popup roots (`Dialog`, `Popover`, `Select` and the like) are no elements: they add no layout node and have no bare-name slot. A slot is a **semantics property** (`UiSlotKey`), not a test tag and not a drawing hook. It exists so design systems, tests and tooling can find a part; each component page lists its slots under *Styling*.

## Part state

Where ui-sdk exposes `data-*` attributes, a part here hands its content lambda an immutable state object. Read it and switch on it:

| Part | State object | Fields you style from |
|---|---|---|
| `SwitchThumb` and the `Switch` content | `SwitchState` | `checked`, `disabled`, `readOnly`, `required`, `invalid`, `interaction` |
| `TabsTab` | `TabsTabState` | `selected`, `disabled`, `orientation`, `direction`, `interaction` |
| `SelectItem` (list popups) | `OptionState` | `selected`, `highlighted`, `disabled` |
| `SelectTrigger` | `SelectTriggerState` | `open`, `disabled`, `readOnly`, `required`, `placeholder`, `interaction` |
| popup content of list popups | `ListPopupState` | `open`, `side`, `align`, `anchorWidth`, `anchorHeight`, `availableWidth`, …, `startingStyle`, `endingStyle` |

CSS variables such as `--anchor-width` become fields of these objects (`anchorWidth`). A highlighted option (keyboard highlight while focus stays in an input) is `OptionState.highlighted`, not Compose focus.

## InteractionState

Interactive parts carry an `InteractionState` (package `com.mikepenz.uisdk.core.interaction`): `hovered`, `pressed`, `focused`, `focusVisible`, `selected`, `disabled`, `dragging`, plus `pressOffset` (where a pointer press happened, for ripples) and the derived `isActive`.

- Draw focus rings from **`focusVisible`** (keyboard-originated), never from `focused`. After a mouse click `focused` is true and `focusVisible` is false.
- `focusVisible` is only accurate below an `InputModalityProvider` (see [Getting started](/start/getting-started)).
- Touch never sets `hovered`.

## A design-system layer

Keep tokens in one object, keep styles as plain data derived from the part state, and wrap the SDK component with the same parameters so behavior stays identical. This is the shape the sample app's design layer uses (tokens, a function from `InteractionState` to colors, wrappers that supply visuals in `content`):

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsGuidesTest.kt#styling-design-layer"
```

What the tests behind this snippet verify with real input: the track pixel is the "off" color, Tab from another element draws the focus ring (`focusVisible`), Space toggles and moves the thumb, and a mouse click toggles without drawing the ring. `switchStyle` is a pure function, so the style rules are unit-testable without Compose.

Notes on the snippet:

- The root gets its size from `modifier.size(...)`; everything visual lives in an inner `Box` inside `content`, because the state is only available there.
- `SwitchThumb` is a member of `SwitchScope`, so it is reachable inside the content lambda.
- Disabled styling reads `state.disabled`, which already folds in an enclosing `Field`'s disabled state.

## Layout and defaults

The SDK has only structural defaults, for example `PopupContent(sideOffset = 4.dp, collisionPadding = 8.dp)`. Parts have no intrinsic size: give every part a `Modifier.size(...)` or intrinsic content size, or pointer interaction will miss it.

## Animation

The SDK does not animate. Open and close presence is exposed as flags (`ListPopupState.startingStyle` / `endingStyle`, `PopupHandle.startingStyle` / `endingStyle`, `PanelHandle`, `EnterExitHandle`). Components stay mounted while an exit runs when you opt in (`rememberPopup(animated = true)`) and finish it by calling `completeTransition()`. Drive your own `animate*AsState` from those flags.

## Wrapping a whole component

Write `AppSwitch`, `AppSelect`, … once. Keep the SDK's parameters (`checked`, `defaultChecked`, `onCheckedChange`, `disabled`, …) so the rest of the app never touches the SDK directly, and supply visuals in `content` and `modifier`. Provide your theme (`CompositionLocal`s) above `PopupHost`; see [Popups and layers](/guides/popups-and-layers).
