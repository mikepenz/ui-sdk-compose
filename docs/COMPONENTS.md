# Component conventions (binding for everything in :components)

Each component lives in `com.mikepenz.uisdk.components.<name>` and mirrors the ui-sdk React component page
(https://ui-sdk.dev/docs/react/components/<slug>): same parts, props, events, keys.

1. **Root + parts as a scope.** `Tabs(value, onValueChange, ..., content = { TabsList { TabsTab("a") { ... } }; TabsPanel("a") { ... } })`.
   The root content lambda has a `@UiPartScope` receiver (`TabsScope`) whose members are the parts. Parts are unstyled: they take
   `modifier: Modifier` (+ ui-sdk props) and a `content: @Composable (XState) -> Unit` receiving that part's immutable state
   object (e.g. `SwitchState(checked, disabled, interaction)`); they draw NOTHING (no color/dp/shape). A design system styles
   through `modifier` and the state passed to `content`.
   One layout exception: a container's default element is a `Column` (`TabsList`: a `Row` when horizontal), so `Field`, `TabsList` and
   popup contents never stack their children on top of each other. With `render` the app's element lays them out; blocks
   (`CalendarMonth`, `DateInputSegments`, `TimeInputSegments`) are compositions of public parts.
2. **Slots.** Every part applies `Modifier.uiSlot("<component>[-<part>]")` (components/common/Slot.kt) like `data-slot`.
   **A root that opens a popup emits no layout node** (so no `modifier` and no slot): a `Column(spacedBy)` around it must not
   shift (`overlay/RootLayoutTest`). What its loose parts have to say about the component goes on them with `Modifier.uiGroup`
   (components/common/Group.kt), which the agent bridge reads.
3. **State.** Controlled/uncontrolled exactly as ui-sdk: `value` + `onValueChange(value, ChangeDetails<Reason>)`, `defaultValue`; A nullable value is `value: Controlled<T?>? = null`; single and multiple choice are two functions (`X` takes `K?`, `MultiX` takes `List<K>`) over one private implementation.
   `open/defaultOpen/onOpenChange`; use `rememberControllable` from :compose. Each component defines its `Reason` enum from the page.
4. **Controller.** Components with a `createXController()` in ui-sdk expose `rememberXController()`.
5. **Behaviors, not reimplementation.** Compose :compose bindings (rememberSelection, rovingFocus*, typeaheadTarget, interactionTracking,
   uiRole, popup/layer) and :core state machines; do not duplicate logic that exists there. If a binding is missing, add it
   inside your component package (internal) and say so in the pull request.
6. **Semantics/a11y.** Use `Modifier.uiRole(...)`; disabled/selected/expanded/checked state in semantics; labels via Label/Field parts.
7. **Interaction.** Expose `InteractionState` (hovered/pressed/focused/focusVisible) in part state via `rememberInteractionState`.
8. **Tests.** For every component a commonTest UI test (`androidx.compose.ui.test.v2.runComposeUiTest`) with real input (keyboard/mouse/touch)
   asserting the ui-sdk behaviors (keys, ARIA-equivalent semantics, callbacks + reasons, controlled & uncontrolled, disabled).
9. **Own elements.** A part that emits an element takes `render: PartRender<XState>? = null` (a text field `TextPartRender?`), the last
   parameter before `content`, and builds the element with `PartElement` / `TextPartElement` (components/common/Render.kt): the caller's
   `modifier` with its marks in `library`, everything that makes it the part in `wiring`. Part scopes expose `val api`, so that a consumer's
   extension on the scope can do what a shipped part does.
10. **Named agent actions.** What a person can do with a component and an agent cannot reach by pressing or setting is an `AgentAction`
   on the element with the component's `uiSlot`, built with `rememberAgentActionGate` (components/common/AgentActionGate.kt): refused where a
   person could not act, `ChangeSource.Agent`, the `Imperative` reason, none for a secret component. Say in the KDoc when it refuses, and add it
   to the table in AGENT-BRIDGE.md.
