---
title: Mapping from ui-sdk
description: ui-sdk TypeScript and React concepts next to their Kotlin counterparts in ui-sdk-compose.
section: guides
order: 9
---
Use this table when you know ui-sdk (https://ui-sdk.dev) and want the Kotlin name, or when you port code. Where this port deliberately differs, [Known gaps](/guides/known-gaps) lists it.

## API mapping

| ui-sdk | Kotlin (ui-sdk-compose) |
|---|---|
| `createSelection(opts)`, `createRovingFocus`, `createOptionList`, `createPopup` | core: the same names returning `SelectionState`, `RovingFocusState`, `OptionListState`, `PopupState`. Compose: `rememberSelection`, `rememberRovingFocus`, `rememberOptionList`, `rememberPopup` |
| `createControllable`, `createChange`, `createCommit`, `createController` | `rememberControllable` → `ControllableState`, `rememberChange`, `rememberCommit`, `rememberController` (+ `AttachEffect`) |
| `createXController()` | `rememberXController()` returns `Controller<XApi>`; call with `controller.call { api -> … }` |
| `data-slot="x-part"` | `Modifier.uiSlot("x-part")`. The slot is the semantics key `UiSlotKey`; tests find parts with a `hasSlot` matcher |
| `data-selected`, `data-open`, `data-disabled`, `data-placeholder`, `data-starting-style` | Fields of the part state object: `OptionState.selected`, `SelectTriggerState.open`, `ListPopupState.startingStyle` |
| `:focus-visible` / `data-focus-visible` | `InteractionState.focusVisible` |
| `aria-*`, `role` | `Modifier.uiRole(UiRole.X, …)` or `semantics {}`; popup keys `popupExpanded`, `popupHasPopup`, `popupRole`, `popupModal`; `aria-activedescendant` → `PickerSemantics.ActiveDescendant`; `inert` → `InertKey` |
| `onXChange(value, details)` with `details.reason`, `details.cancel()` | `onXChange: (value, ChangeDetails<XReason>) -> Unit` with `details.reason`, `details.source`, `details.cancel()` |
| `onXCommit` | `onXCommit: (value, CommitDetails<R>) -> Unit` |
| `value` / `defaultValue` | `value: T?` (`null` means uncontrolled) / `defaultValue: T` |
| `render` prop, `asChild` | `render` on every part that emits an element: your element takes the `modifier` that makes it the part ([Build your own component](/guides/build-your-own-component#draw-a-part-with-your-own-element)). `ToolbarItem` and `FieldControl` hand their content a `Modifier` |
| `usePart` in a part of your own | An extension on the component's part scope, using its `api` |
| `definePrimitive`, `data-slot` | `PrimitiveBuilder`, `UiPrimitive`, `Modifier.uiPart` and `uiPartDeclared` |
| Actions an app declares for agents | `AgentActionSpec`, `AgentAction`, `uiPart(actions = …)` or `Modifier.agentActions`, listed in `AgentPolicy(actions = …)` |
| Popup presets | `popoverPreset`, `dialogPreset`, `tooltipPreset`, `hoverCardPreset`, `menuPreset` (data class `PopupPreset`, use `.copy(...)`) |
| `announce()` | `Announcer` (`rememberAnnouncer`, `AnnouncerHost`, `LocalAnnouncer`) |
| `mod+k` shortcuts | `Modifier.shortcut("mod+k") { … }`; `mod` is Meta when `LocalIsApple` is true, else Ctrl |
| DOM events, `KeyboardEvent.key` | `KeyEvent` converted with `toKeyChord()`; `typedCodePoint`; `NavEvent`. Use `onPreviewKeyEvent` and consume handled keys |
| `Promise` returned by `open()` | `Deferred<PopupResult>` |
| `Scheduler` and timers | `Scheduler` (`ManualScheduler` in tests, `CoroutineScheduler` in apps) |
| `data-*` CSS variables (`--anchor-width`) | State fields (`ListPopupState.anchorWidth`, `availableHeight`), `Modifier.popupAvailableSize` |
| `checkPattern`, `checkDirection` from the testing kit | `ui-sdk-testing`: `checkPattern(root, UiPattern)` or `checkPattern(root, definition)`, `checkDirection`, `announcements` ([Testing](/guides/testing#the-testing-kit)) |
| `<form>`, `name`, form reset and restore | [`Form`](/guides/forms), the `name` parameter and `FormHandle` |

## Structural mapping

| ui-sdk | Here |
|---|---|
| `@ui-sdk/core` behaviors | `ui-sdk-core` state classes |
| Framework bindings (`useX`, `bindX`, attribute spreading) | `ui-sdk-compose`: `rememberX` controllers and `Modifier.xItem(...)` |
| Components (`<Select>`, `<Tabs>`, `data-slot` hooks, `data-*` state) | `ui-sdk-components`: parts with `uiSlot` and immutable part-state objects |
| `<Component.Part>` composition | A root composable whose content lambda has the part scope as receiver: `Select { SelectTrigger { … } }` |

## Names that differ

- Part names follow the ui-sdk component page, with a few exceptions: OTP Input is `OtpInput…` (not `OTPInput…`); `TabsTab` is a part of `TabsListScope`; the group's `Toggle(value, …)` is a member of `ToggleGroupScope`, not a top-level composable; `Label(target = …)` replaces `htmlFor`.
- `Checkbox` takes `value`, `Button` takes `type` (default `Button`, not submit), form controls take `name`; there is no `form` id attribute.
- Items of list popups are data (`ListOption`, `ListGroup`, `ListSeparator`); a value is one `K?` (the `Multi*` variants take a `Set<K>`) and keys are the values (equality is `==`), so `itemToValue` and `isItemEqualToValue` do not exist.
- Locale-dependent components take explicit `symbols: NumberSymbols` or a `locale` parameter, and date components read today from the platform clock (`today`/`timeZone` override it).

Each [component page](/components) ends with a *Differences from ui-sdk React* section.
