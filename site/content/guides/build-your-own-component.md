---
title: Build your own component
description: Draw a shipped part with your own element, or define a component of your own with named parts, check it with ui-sdk-testing and give it named agent actions. Public API only.
section: guides
order: 7
---
The shipped components are built from public pieces, so a component of yours can be their equal. There are three steps of depth; take the first that does the job.

| You want | Use |
|---|---|
| A shipped component, with your design system's element for one part | the part's `render` parameter |
| One more part inside a shipped component | an extension on its part scope, using the scope's `api` |
| A component ui-sdk does not have | behaviors, plus a definition with `PrimitiveBuilder` and `uiPart` |

How these pieces reach the screen: [From behavior to screen](/guides/behavior-to-screen).

Never reimplement focus, typeahead, popup dismissal or selection: bind the [behaviors](/guides/behaviors). Every example on this page is compiled and driven with real keyboard and pointer input by the sample module's tests.

## Draw a part with your own element

Every part that emits an element takes `render`. It hands you the `modifier` that makes an element that part (slot, role, state, keys, press, focus), the part's state and its content:

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOwnComponentTest.kt#own-render"
```

- Put `modifier` on **exactly one** element and call `content()` inside it. An element without it is not the part.
- Give that element no click or focus of its own. A design system `Button(onClick)` makes a second Tab stop: use its surface.
- The part's `modifier` parameter, and the marks in it (`agentSecret`, `agentConfirm`, `agentHidden`), stay on a node around your element, which `render` can neither see nor drop. Parent data such as `weight` or `align` belongs there. A name or test tag belongs on your element.
- The content of an overlay draws the surface inside the content box, and gets an empty modifier.

A part that is a text field takes a `TextPartRender`. Draw a `BasicTextField`, or a design system field built on one, and pass it everything in `field`. Without `inputTransformation` the component hears nothing, and without `outputTransformation` a masked value shows as plain text.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOwnComponentTest.kt#own-render-text"
```

Roots that emit no element (`Select`, `Dialog`, `Menu`, `Tooltip`) are wrapped rather than rendered. The loops over entries, the lazy lists, `OverlayHost` and `TooltipProvider` cannot be replaced.

## Add a part to a shipped component

Part scopes have `api`, the same object a controller gives you, so a part of your own needs no controller:

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOwnComponentTest.kt#own-scope-part"
```

`Modifier.press` is the button behavior without looks: tap, primary click, Enter and Space, and the accessibility click, with the `ChangeSource`.

## Define a component

A component of your own is a state you own, behaviors, and a **definition** that says what each part is. The definition names the parts, gives them semantics, tells the agent bridge what they are and tells the tests what to check.

The example is an hour stepper that wraps from 23:00 to 0:00: one Tab stop, two buttons that repeat while held, and one [named action](#named-agent-actions) for agents.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOwnComponentTest.kt#own-definition"
```

:::: details Names, slots, roles and declaration values
Names are kebab-case and cannot be that of a shipped component. A part's slot is the component's name (the root) or `name-part`, here `hour-stepper` and `hour-stepper-later`. `build()` throws one `IllegalArgumentException` listing every mistake.

A role asks for what the widget needs. Say `None(why)` where a part has none on purpose:

| Role | The part declares |
|---|---|
| `Button`, `Option`, `Tab`, `MenuItem`, `Radio`, `Checkbox`, `Switch` | `focus`, `press` |
| `TreeItem`, `Combobox` | `focus` |
| `Slider`, `Spinner` | `focus`, `keys`, `reads` |
| `Listbox`, `TabList`, `Menu`, `Menubar`, `Tree`, `RadioGroup`, `Toolbar` | `keys` |

| Declaration | Values |
|---|---|
| `PartFocus` | `TabStop` (one per component), `TabStopEach` (each use is a Tab stop), `Roving`, `ActiveDescendant`, `Native` (a text field), `Owner(part)` (that part's keys do its job), `None(why)` |
| `PartPress` | `Press`, `Toggle`, `Repeat(delay, interval)`, `Hold(delay)`, `None(why)` |
| `PartKeys` | `Handled(setOf(NavKey...))`, `None(why)`; `NavKey.Character` is typeahead |
| `PartReading` | `Range`, `Text` |

`repeated = true` is for a part used more than once, and `labelRequired = true` for one whose every use has a name. `PrimitiveBuilder(name, secret = true)` redacts everything inside for agents and observers.

Then the component. `UiPrimitive(definition)` wraps one instance, state and behaviors included, and `Modifier.uiPart` makes an element a part:

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOwnComponentTest.kt#own-component"
```

What `uiPart` does, and what stays yours:

- It adds the slot, the semantics of the role, focus, the press and the keys you handle. It **changes no state**: your `onKey`, `onPress`, `onStep` and `PartValue` callbacks do that, through `state.change`.
- A part with a press takes `onPress`; a `Repeat` part takes `onStep` instead and returns `false` to stop repeating. A `Repeat` or `Hold` is reachable for screen readers too.
- `onKey` receives only the declared keys, in the preview phase, and returns whether it consumed one. `keys` narrows them at run time.
- `value` publishes a range or a text to screen readers and agents; `onSet` lets them set it.
- `disabled`, `label`, `selected`, `checked`, `expanded` and `highlighted` are the state of this use. A repeated part passes a `key`.
- `interaction` takes your own `rememberInteractionState`, to style hover, press and focus.
- A part used outside `UiPrimitive` of its definition, or given something it did not declare, fails with a message naming it.

It takes part in a `Field`, a `Label`, a `FieldSet` and a `Form` through the same helpers the shipped controls use:

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOwnComponentTest.kt#own-usage"
```
::::

## Check it

`checkPattern(root, definition)` from [`ui-sdk-testing`](/guides/testing#the-testing-kit) presses every declared part with real keys and clicks and reports what does not do what it says:

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOwnComponentTest.kt#own-check"
```

It finds missing names and roles, keys that do nothing, Home and End that miss the last reachable value, wrong Tab stops, disabled parts that still fire and presses that never arrive. It opens and closes what an expandable part shows, so a dialog of your own is checked too. It does not judge what Enter, Space, Escape or typeahead should do: test those yourself, and your value ownership (controlled, uncontrolled, canceled).

## Parts a behavior drives

Where a behavior modifier already gives an element its focus, keys and semantics (`sliderThumb`, `optionListItem`, `popupTrigger`, `selectableItem`, `movable`, `gridFocusItem`), use `uiPartDeclared`. It adds the slot, the name, agent marks and actions, and never a second behavior. The definition still declares what the element does, and `checkPattern` holds it to that. It adds no role: where the behavior sets none, add `uiRole`.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOwnComponentTest.kt#own-declared"
```

A press on such a part has no effect a check can see unless you pass `pressCount`; without it the check reports `press NOT VERIFIED`.

## Items that rove

For a group with one Tab stop, pass `partRoving(...)` to a `PartFocus.Roving` part. With all keys known up front use `rememberRovingFocus` and `partRoving(handle, key)`. For items declared in a content lambda, as in `Tabs`, use `rememberRovingRegistry` and `partRoving(registry, value)`; `onMove` is where selection follows focus.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOwnComponentTest.kt#own-roving"
```

## Popups

A popup of your own is `rememberPopup(preset)`, a trigger and `PopupContent`, below a `PopupHost` ([popups and layers](/guides/popups-and-layers)). Pass `providers = detachedLocals()` to the content, so that a toggle in it does not join the toolbar around the trigger. A trigger is either `Modifier.popupTrigger` (with `uiPartDeclared`) or `uiPart` with `expanded = handle.open` and an `onPress` that opens it.

## Helpers the shipped components use

:::: details Helper functions
| Helper | For |
|---|---|
| `fieldDisabled(disabled)`, `fieldInvalid(invalid)`, `Modifier.fieldControl()` | a control inside a `Field` or `FieldSet`: state, name, description, error |
| `Modifier.fieldGroupControl(...)`, `ClaimField { }`, `fieldLabelText()` | a group control and its items; the name as a string |
| `FormControlEffect(values, ...)` | a value of a `Form`: reset, submit, validation |
| `Modifier.press`, `holdable`, `repeatable` | presses without looks |
| `rememberRovingRegistry`, `rovingRegistry`, `rovingRegistryItem` | a roving group whose items register themselves |
| `Modifier.takesOfferedName()` | a wrapping label tooltip names the control (`uiPart` does this) |
| `Modifier.uiGroup(UiGroup(...))` | loose parts of one component, for the agent bridge |
| `detachedLocals()`, `HandedOver { }` | composables you compose somewhere else |
| `ControlledEcho<T>` | a text value with an owner that answers late; it waits `LocalOwnerAnswerTimeout` |

[API-INDEX.md](github:docs/API-INDEX.md) has the signatures.
::::

## Named agent actions

:::: details Rules for named actions
An [agent](/agents/bridge) already presses, types and sets what your parts declare. A named action is for what takes many steps or none of those reach. Declare its `AgentActionSpec` on a part and bind it in `uiPart(actions = ...)`, as `shift` above: every declared action is bound, with a label for people.

- **Nothing runs until the app lists it**: `AgentPolicy(actions = setOf("hour-stepper.shift"))`, as `component.name`. A listed one is still asked about through `allow`.
- The action returns `null` when done, else why it refused. Refuse what a person could not do now (disabled, read-only, out of range).
- Report `ChangeSource.Agent` for the changes it makes, so your app can tell.
- An action or `onSet` that changes options it does not name (a "clear all") marks each with `Modifier.agentOption(key)`, leaves those in `hiddenAgentOptions()` as they are, and sets `unnamedItems = true` so their `agentConfirm` is asked.
- A value whose text is made of options is published with `Modifier.agentValue { }`, which leaves those in `hiddenAgentOptions()` out of it.
- `AgentArg(name, item, rest, maxLength, accepts)` bounds each argument (at most four); `confirm = true` on the spec makes it need approval.
- A secret component has none.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsAgentBridgeTest.kt#agent-named-action"
```

A component without a definition can do the same with `Modifier.agentActions(actions)` and an `AgentPartSpec`; see [named actions](github:docs/AGENT-BRIDGE.md#named-actions).
::::

## If you contribute a component to the library

Library modules add rules on top: `explicitApi()`, KDoc on every public symbol, warnings as errors, ktlint, no colors or `dp` for looks, a UI test driven by real input and a `components/<name>` package following [the conventions](github:docs/COMPONENTS.md). If a binding is missing from `ui-sdk-compose`, implement it `internal` inside your package and say so rather than widening the public API.

Next: [Testing](/guides/testing), and [Styling](/guides/styling) for the style hooks.
