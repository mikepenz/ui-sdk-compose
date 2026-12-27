---
title: From behavior to screen
description: How a behavior and its definitions link up with your design system and with real Compose elements.
section: guides
order: 0
---
There is no theme registry and nothing is looked up by name. **The link is a function call going down and a state object coming back up.**

```viz chain
behavior (core state machine) -> binding (rememberX + Modifier.x) -> component (state object + uiSlot, draws nothing)
  -> your design system (draws from the state) -> your app
The state object flows to your drawing code; keys and pointers flow back to the behavior.
```

| Hand-off | Down: what you pass | Up: what you get |
|---|---|---|
| Behavior → binding | current keys, value, options | a state holder kept in snapshot state |
| Binding → component | a `Modifier` on one element | semantics, keys, press and focus on that element |
| Component → design system | `modifier` (size, looks), `content` | an immutable state object (`SwitchState`) |
| Design system → app | your own parameters | your own component (`DsSwitch`) |

## Follow a shipped component: Switch

Choose a step; the marked lines are where it hands over to the next one.

:::: walkthrough
::: step Core
`Controllable` owns the value rules: ask the callback first, write only if it was not canceled and nobody else owns the value. No Compose.

```kotlin src="core/src/commonMain/kotlin/com/mikepenz/uisdk/core/change/Controllable.kt#link-switch-core" mark="onChange|canceled|isControlled"
```
:::

::: step Binding
`rememberControllable` keeps that state machine in snapshot state. Modifier bindings (`uiPress`, `uiRole`, `interactionTracking`) put behavior on a node.

```kotlin src="components/src/commonMain/kotlin/com/mikepenz/uisdk/components/switch/Switch.kt#link-switch-binding" mark="remember"
```
:::

::: step Component
The component builds an immutable state object, chains the wiring modifiers onto **one** element and hands the state to `content`.

```kotlin src="components/src/commonMain/kotlin/com/mikepenz/uisdk/components/switch/Switch.kt#link-switch-state"
```

```kotlin src="components/src/commonMain/kotlin/com/mikepenz/uisdk/components/switch/Switch.kt#link-switch-wiring" mark="uiSlot|uiPress|uiRole|content"
```
:::

::: step Design system
The sample's `DsSwitch` calls `Switch` and draws track and thumb from `state`. Size and looks are its own modifiers; keys and press are already there.

```kotlin src="sample/src/commonMain/kotlin/com/mikepenz/uisdk/sample/design/Controls.kt#link-switch-design" mark="state\.|SwitchThumb|Switch\("
```
:::

::: step App
The app sees only the design system's component.

```kotlin src="sample/src/commonMain/kotlin/com/mikepenz/uisdk/sample/SettingsScreen.kt#link-switch-app" mark="DsSwitch"
```
:::
::::

## What is on the element

```viz one-element
Without render: one element carries your modifier (size, looks, layout) then the wiring modifier (uiSlot, role, keys, press, focus); content(state) is inside it.
With render: your modifier stays on a box around; your element must apply the wiring modifier and call content inside.
```

`render` replaces the element, and the wiring must go with it:

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOwnComponentTest.kt#own-render" mark="render =|Frame\("
```

## Without a component: a behavior used directly

A list has no shipped part to go through: bind the behavior and draw.

:::: walkthrough
::: step Core
`createSelection` is the whole rule set, testable without UI.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsLinkTest.kt#link-selection-core" mark="press"
```
:::

::: step Binding and your drawing
`rememberSelection` wraps it; `selectableItem` puts click rules and `selected` semantics on your element, `rovingFocusGroup` the keys. You read `isSelected` and draw.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsLinkTest.kt#link-selection-binding" mark="remember|selectableItem|rovingFocus|isSelected"
```
:::

::: step App
```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsLinkTest.kt#link-selection-app" mark="TagList"
```
:::
::::

See the rules move in [Keyboard and focus](/guides/keyboard-and-focus#selection).

## Your own component: a definition

The second path is for components of your own. A `PrimitiveBuilder` definition *declares* the parts, and `Modifier.uiPart` turns a declaration into the wiring on your element.

```viz definition
PrimitiveBuilder definition (each part: role, focus, keys, press)
  -> Modifier.uiPart: the wiring on your element
  -> screen reader: role and state semantics
  -> agent bridge: parts and actions
  -> checkPattern: presses every declared part in your tests
Shipped components do not use a definition.
```

:::: walkthrough
::: step Declare the parts
```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/custom/ValueStepper.kt#link-stepper-definition" mark="role|focus|keys|press"
```
:::

::: step Wire and draw
`uiPart` adds slot, semantics, focus, press and the declared keys. It changes no state: your callbacks do.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/custom/ValueStepper.kt#link-stepper-wiring" mark="uiPart|onKey|onStep"
```
:::

::: step Check it
The same definition drives the test.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/custom/CustomComponentsTest.kt#link-stepper-check" mark="checkPattern"
```
:::
::::

Full rules: [Build your own component](/guides/build-your-own-component).
