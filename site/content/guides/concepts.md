---
title: Concepts
description: Behaviors, parts and components, and how the core, compose and components modules fit together.
section: guides
order: 1
---
ui-sdk-compose keeps ui-sdk's order of thinking: **behaviors first, then parts, then components**. If you remember one rule: never hand-roll focus, typeahead, popup dismissal or selection rules; reuse a behavior.

```viz chain
behavior (core) -> binding (compose) -> component (parts) -> your design system -> your app
```

[How the chain links up, step by step](/guides/behavior-to-screen).

## The three layers

1. A **behavior** is tested, headless logic: focus, selection, popups, typeahead, drag, calendar math. It does not know about pixels or Compose. In ui-sdk it is a `createX` function; here it is a plain Kotlin state class (`createRovingFocus` returns a `RovingFocusState`).
2. A **part** is a behavior bound to a node. A Compose binding wraps the core class in snapshot state (`rememberRovingFocus`) and gives you `Modifier` extensions (`rovingFocusGroup`, `rovingFocusItem`). A part is a composable that applies those modifiers, a stable slot name and Compose semantics.
3. A **component** is parts assembled behind a root composable. `Switch` is a root; `SwitchThumb` is a part reached through the root's content lambda, whose receiver is the part scope (`SwitchScope`, annotated `@UiPartScope`).

Parts **draw nothing**. They take a `Modifier`, apply `Modifier.uiSlot("switch-thumb")`, and hand an immutable *part state* object (`SwitchState(checked, disabled, readOnly, required, invalid, interaction)`) to their `content` lambda. You style by reading that state; see [Styling](/guides/styling).

## The three modules

| Module | Contents | Rules |
|---|---|---|
| `ui-sdk-core` (`core/`) | Pure Kotlin state machines and math: `createOptionList`, `createPopup`, `createRovingFocus`, `createSelection`, calendar, number and color models, undo stack, announcement queue. Depends on `kotlinx-coroutines-core` only. | Deterministic and unit-testable. No `androidx.*`. Time goes through an injected `Scheduler` (`ManualScheduler` in tests). |
| `ui-sdk-compose` (`compose/`) | `remember…` functions and `Modifier` bindings of the core behaviors, interaction tracking, `PopupHost`, popup and layer APIs, semantics (`uiRole`), shortcuts, announcer. `api`-depends on core. | Compose `runtime`, `foundation` and `ui` only. |
| `ui-sdk-components` (`components/`) | 52 ui-sdk components as unstyled parts. `api`-depends on both modules above. | Parts take `Modifier` and slots, expose state, contain no colors and no `dp` for looks. |

Packages: `com.mikepenz.uisdk.core.<area>`, `com.mikepenz.uisdk.compose.<area>`, `com.mikepenz.uisdk.components.<name>`.

## A behavior without Compose

Because core has no UI dependency, you can drive a behavior with plain key events, which is also how it is unit-tested. This is ui-sdk's roving focus (one tab stop, arrows move it):

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsGuidesTest.kt#core-roving"
```

The compose module turns the same state into `rememberRovingFocus(...)` plus `Modifier.rovingFocusGroup` / `rovingFocusItem`, which move real Compose focus. [Build your own component](/guides/build-your-own-component) uses exactly that binding. The list of all behaviors and where each binding lives is in [Behaviors](/guides/behaviors).

## Naming rules

:::: details Names in ui-sdk and here
Names mirror ui-sdk so you can move between its docs and these:

| ui-sdk | Here |
|---|---|
| `createSelection` | `createSelection` returns `SelectionState`; Compose: `rememberSelection` |
| `data-slot="select-trigger"` | `Modifier.uiSlot("select-trigger")` |
| `onValueChange(value, details)` | `onValueChange: (value, ChangeDetails<Reason>) -> Unit` |
| `createXController()` | `rememberXController()` returns `Controller<XApi>` |

The full table is in [Mapping from ui-sdk](/guides/mapping-from-ui-sdk).
::::

## Words a screen reader hears

:::: details All text is English until you provide ScreenReaderStrings
The SDK draws no text, but it says some to a screen reader: state text (`Expanded`, `Today`), names of parts that have none of yours (`Clear date`, `Resizable panels`, a calendar day's date) and the errors of the date fields. All of it is English until you provide your own `ScreenReaderStrings` through `LocalScreenReaderStrings`, once for the app. Parameters you leave out keep their English default, and a word that takes `DateNames` gets the `names` of the component that says it.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsDataTest.kt#calendar-words"
```

What a component already takes as a parameter is said by that parameter: a `label` or `title`, the `announcement` of a list or file input, the `message` of a drag or move behavior, `getValueLabel` of a rating, progress or meter, `getBarLabel` of a waterfall. Set those too. Agents read names like any other name, so they see your words; they do not read state text. What agents are told when an action is refused stays English.
::::

## Where to look things up

- [Components](/components): one page per component, with the part tree, slots, API tables and keys.
- [Behaviors](/guides/behaviors): choose a behavior for a need.
- The repository's [API index](github:docs/API-INDEX.md) lists every public type and function by package.
