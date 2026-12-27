---
title: Rules
description: The hard rules every agent follows when building with ui-sdk-compose, and why.
section: agents
order: 5
---

These are the rules in the `ui-sdk-compose` skill. They exist because each one is a mistake agents make without them.

## No Material, no looks in the library

The library depends on Compose `runtime`, `foundation` and `ui` only and draws nothing: no color, shape, ripple or decorative size. Do not mix Material parts into these components
and do not add styling to library code. A design layer reads part state instead (see [Styling](/guides/styling)). Containers are the one layout exception: `Field`, `TabsList` (a row when horizontal) and popup contents (`DialogContent`, `MenuContent`, ...) stack their children in a `Column`/`Row`; `render`, or your own single layout inside, replaces it.

## Root providers once

`UiSdkRoot` at the root (or `ProvideIsApple` > `InputModalityProvider` > `PopupHost`). `LocalIsApple` defaults to `false`, so without one of them `mod+k` means Ctrl on macOS and iOS. Without
`InputModalityProvider`, `focusVisible` is decided only from input the element itself saw. Without `PopupHost`, popups fall back to a plain Compose `Popup` with no modality, no shared Escape/outside-press stack and no window-blur dismissal.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsAgentsTest.kt#root-providers"
```

## Popups below the host, themes above it

Create every popup-based component (and `rememberPopup`, `rememberLayer`) below `PopupHost`: they bind to its stack when created. Popup content sees the
`CompositionLocal`s of its call site; `PopupContent(providers = ...)` sets more for the content only.

## Style from part state

Every part hands an immutable state object to `content` and carries a `uiSlot` name. Style from that state and the `modifier` you pass; never edit the library to change a look.
Draw focus rings from `InteractionState.focusVisible`, not `focused`.

## Controlled and uncontrolled

`null` is uncontrolled; `defaultValue` seeds it. `onValueChange(value, details)` runs before the write and `details.cancel()` refuses an uncontrolled change. A controlled
value changes only when you echo it back. Read `details.reason` (each component has a `Reason` enum; popups share `PopupReason`) and `details.source` when behavior depends on it.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsAgentsTest.kt#test-controlled-and-cancel"
```

## Keys for lists, items as data

Item values are stable, unique and value-equal. Pass items as `ListOption`/`ListGroup`/`ListSeparator`; allocate the list inline, no memoizing needed.

## Use the roles the parts provide

Do not hand-roll a switch, listbox, tab list or dialog that exists. Name every control (`FieldLabel(text = ...)` or `contentDescription`). When you build your own part, apply
`Modifier.uiRole(...)` or `semantics {}` and consume the keys you handle.

## Never reimplement a behavior that exists

Focus movement, typeahead, selection rules, popup dismissal and announcements are bindings (`rememberRovingFocus`, `rememberOptionList`, `rememberSelection`, `rememberPopup`,
`rememberTypeahead`, `rememberAnnouncer`). If one is missing, say so instead of copying logic.

## Names come from the index

Look every component, part, parameter and reason up in `docs/API-INDEX.md`. Never invent API. When docs and code disagree, the code wins and the disagreement is reported.

## Finish with the checklist

Compiles for every target the project declares; tests drive real input and assert behavior; one deliberate break fails a test; the accessibility audit is clean; no Material imports;
a report of commands and results, with what is only compile-checked.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsAgentsTest.kt#test-recipe"
```
