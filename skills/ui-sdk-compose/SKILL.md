---
name: ui-sdk-compose
description: Build or change Compose Multiplatform UI with ui-sdk-compose (Kotlin, com.mikepenz.uisdk), the headless, unstyled port of ui-sdk. Use when composing screens from its 52 components (Select, Switch, Tabs, Menu, Dialog, Field, Toast ...), when drawing a part with your own element (render), when building a component or behavior it lacks (PrimitiveBuilder, uiPart, remember*/Modifier bindings for roving focus, option lists, popup, selection, typeahead), when styling parts from part state and uiSlot, when adding forms, undo or app shortcuts, when making the app operable by agents (agent bridge, agentLabel, AgentPolicy), or when testing such UI with runComposeUiTest, real key input and ui-sdk-testing. Not for Material components, for the ui-sdk TypeScript packages, or for Compose UI that does not use com.mikepenz.uisdk, or for operating a running app (ui-sdk-compose-drive-apps skill).
---

# ui-sdk-compose

Headless behaviors (focus, keyboard, selection, popups, drag, a11y semantics) and 52 unstyled components for Compose Multiplatform.
Parts draw nothing: you style them from the immutable *part state* each part hands to its `content` lambda.
Modules: `ui-sdk-core` (pure Kotlin state), `ui-sdk-compose` (`remember*` + `Modifier` bindings, `PopupHost`), `ui-sdk-components`
(parts), and `ui-sdk-testing` (checks for tests). Packages: `com.mikepenz.uisdk.{core,compose,components}.<area>`, `com.mikepenz.uisdk.testing`.
Put `UiSdkRoot` once at the root. `Field`, `TabsList` (a `Row` when horizontal) and popup contents already stack their children in a
`Column`/`Row`; `CalendarMonth`, `DateInputSegments` and `TimeInputSegments` are ready blocks.

## Read first

1. Names: [references/api-index.md](references/api-index.md), or `docs/API-INDEX.md` of the checkout the project builds against (the
   `includeBuild` path), which wins if the versions differ. Look a symbol up there
   (one `### select`-style heading per component: root parameters, parts, slots, reasons, controller) before you write it. Never guess a name or parameter.
2. Gotchas: `docs/AGENT-GUIDE.md` section 6; what is not ported: `docs/GAPS.md`. If you cannot read them, the rules below are the essentials.
3. Read KDoc in sources and these docs, not build output. If docs and code disagree, the code wins; say so in your report.
4. No ui-sdk-compose dependency yet: [references/setup.md](references/setup.md).

## Pick your path

| Task | Read |
|---|---|
| Build an interface from existing components (forms, settings, lists, dialogs, menus) | [references/build-interface.md](references/build-interface.md) |
| Your design system's element for a part, one more part in a component, or a component or behavior the SDK lacks | [references/create-component.md](references/create-component.md) |
| Both: always | [references/testing.md](references/testing.md), [references/styling.md](references/styling.md) |
| Forms and submission, change history and undo, app-wide shortcuts, sheets, async options, lazy trees | [references/forms-and-app-wide.md](references/forms-and-app-wide.md) |
| Let agents operate the app (bridge wiring per platform, names, secrets, confirmations) | [references/agent-ready.md](references/agent-ready.md) |
| Anything that opens (popover, dialog, menu, tooltip, select) | [references/popups-and-layers.md](references/popups-and-layers.md) |
| Look up a signature fast | [references/api-cheatsheet.md](references/api-cheatsheet.md), then [references/api-index.md](references/api-index.md) |
| You think the SDK is wrong | [references/report-a-bug.md](references/report-a-bug.md) |

## Rules for every path

- **No Material.** No `androidx.compose.material*`, no `Button`/`Switch` from Material next to these parts. The SDK itself has no Material dependency.
- **`UiSdkRoot` once**, at the app root: it provides the platform, input modality, popup host and shortcuts.
- **Popups live below `PopupHost`.** Compose `Select`, `Menu`, `Popover`, `Dialog`, `AlertDialog`, `Drawer`, `Tooltip`, `HoverCard`, `Combobox`,
  `Autocomplete`, `DatePicker` and anything built on `rememberPopup`/`rememberLayer` inside it. Popup content sees the
  `CompositionLocal`s of its call site, so theme as usual.
- **Style from part state, never by editing the library.** Read the state object in `content` (`state.checked`, `state.interaction.focusVisible`),
  size and decorate through the `modifier` you pass. The SDK has no colors, `dp` looks, shapes or ripples; parts have no intrinsic size.
- **`uiSlot` is a hook, not a tag.** `Modifier.uiSlot("select-trigger")` names a part for design systems and tests; find it with `hasSlot`. Do not draw from it.
- **Value ownership.** `value == null` means uncontrolled (`defaultValue` seeds it). `onValueChange(value, ChangeDetails<Reason>)` runs *before* the write;
  `details.cancel()` refuses an uncontrolled change. Controlled state changes only when you pass the new value back. Where `null` is a real value
  (`Select`, `Tabs`, `RadioGroup`, `Rating`, ...) the parameter is `Controlled<T?>?`: `Controlled(null)` is controlled and empty.
- **Read `details.reason` and `details.source`** when behavior depends on why: each component has a `Reason` enum (`SelectReason.ItemPress`,
  `SwitchReason.Press`); popups share `PopupReason` (`details.reason.id` is e.g. `"escape-key"`). `source` is `ChangeSource` (`Mouse`, `Keyboard`, ...).
- **Keys for lists.** Item values are stable, unique, value-equal keys (strings, enums, data classes), never indexes. Items are *data*
  (`ListOption`, `ListGroup`, `ListSeparator`); allocate the list inline, no `remember` needed.
- **Roles and names come from the parts.** Use `Modifier.uiRole(UiRole.X, ...)` or `semantics {}`; never hand-roll a switch, listbox, tab or dialog
  that exists as a component. Name every control: `FieldLabel(text = ...)` inside `Field`, or `Modifier.semantics { contentDescription }`.
- **Never reimplement a behavior that exists.** Focus movement, typeahead, selection rules, popup dismissal, announcements: bind
  `rememberRovingFocus`, `rememberOptionList`, `rememberSelection`, `rememberPopup`, `rememberTypeahead`, `rememberAnnouncer`.
- **Do not put `clickable`/`focusable` on a part that is a roving item or popup trigger** (second focus target breaks the single tab stop);
  use `Modifier.press(focusable = false) { source -> }`, and return `true` for keys you handle yourself.
- **Own elements go through `render`.** Put the given `modifier` on exactly one element and call `content()`; no `Button(onClick)` there.
- **A component of your own gets a definition** (`PrimitiveBuilder`, `UiPrimitive`, `uiPart`), so that screen readers, agents and `checkPattern` read it.
- **No common locale data.** `Calendar`, `DatePicker`, `DateInput` default `today` to the platform clock (pass `today` in tests); there is no file picker, image decoder or eye-dropper
  (callbacks `onRequestFiles`, `imageSize`, `onRequestEyedropper`).
- **Do not hand-restore focus** after a popup closes: the SDK returns it to the trigger (or the previously focused element).
- Gotchas that bite agents most: controlled value never echoed (nothing changes); a part with `render` lays its children out itself;
  `AlertDialogClose` order matters (the first one gets initial focus: put Cancel first); in tests `requestFocus()` is programmatic, so
  `focusVisible` stays `false` until a key is pressed.

## When you're done

- [ ] Compiles for every target the project declares (its compile tasks for JVM, Android, iOS, wasmJs as applicable). If you only ran JVM, say so.
- [ ] Tests drive **real input** (`performKeyInput`, `performMouseInput`, `performTextInput`) and assert behavior: callbacks with `reason`/`source`,
  semantics, focus, controlled echo, `cancel()`, disabled. See [references/testing.md](references/testing.md).
- [ ] Break your own code once (skip a call, flip a condition) and confirm a test fails; restore it.
- [ ] `checkPattern` (`ui-sdk-testing`) passes on what you built: `UiPattern.X`, or your component's definition.
- [ ] Accessibility audit: every interactive node has a role and an accessible name (`auditSemantics` in testing.md); Tab reaches every control once.
- [ ] `grep -rn "material" <your sources>` shows no Material import. No colors/sizes were added to library code.
- [ ] Report: commands run with results, what is only compile-checked, SDK gaps you worked around (`docs/GAPS.md`), anything the docs got wrong.

## When the SDK has a bug

Work around it, keep a comment naming the symptom, and add a minimal failing test that uses only SDK parts and asserts what the docs promise.
Tell the user, and offer to report it; never file or comment on an issue without their approval. Steps and issue template:
[references/report-a-bug.md](references/report-a-bug.md).
