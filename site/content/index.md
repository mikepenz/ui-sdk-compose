---
title: ui-sdk-compose
description: Headless behaviors and unstyled components for Compose Multiplatform, a Kotlin port of ui-sdk.
---
::: hero
<span class="badge">Version 0.5.1 · published to mavenLocal only</span>

# Headless behaviors and unstyled components for Compose Multiplatform

ui-sdk-compose is a Kotlin port of [ui-sdk](https://ui-sdk.dev). It brings focus management, keyboard navigation, selection, popups and layers, typeahead, drag and the accessibility semantics of 52 components to Compose, and leaves every color, size, shape and animation to your design system.

<div class="cta-row"><a class="btn btn-primary" href="/start/getting-started">Get started</a><a class="btn" href="/demo/">Live demo</a><a class="btn" href="/components">Browse components</a><a class="btn" href="/agents">For agents</a></div>

```kotlin
// settings.gradle.kts: build a checkout with yours (or publish it to mavenLocal)
includeBuild("../ui-sdk-compose")

// build.gradle.kts (commonMain dependencies)
implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1")
```
:::

:::: section
## From behavior to your screen

```viz chain
behavior (core state machine) -> binding (rememberX + Modifier.x) -> component (state object + uiSlot, draws nothing)
  -> your design system (draws from the state) -> your app
```

The same public pieces are yours: draw a part with your own element or [build a component of your own](/guides/build-your-own-component), check it with `ui-sdk-testing`, and let [agents](/agents) use it.

::: cards
<div class="card"><span class="step">1 · behaviors</span><h3>Tested logic, no UI</h3><p><code>ui-sdk-core</code> is pure Kotlin: roving focus, option lists, selection, popup, layer stack, typeahead, drag, calendar and number math. <code>ui-sdk-compose</code> binds them with <code>remember…</code> functions and <code>Modifier</code> extensions.</p></div>
<div class="card"><span class="step">2 · parts</span><h3>Behaviors bound to nodes</h3><p>Every part takes a <code>Modifier</code>, tags itself with a stable <code>uiSlot</code> name, exposes Compose semantics and hands an immutable state object (<code>checked</code>, <code>focusVisible</code>, <code>highlighted</code>…) to its content lambda.</p></div>
<div class="card"><span class="step">3 · components</span><h3>52 unstyled components</h3><p>Select, Tabs, Dialog, Slider, Combobox, Command, Tree, Calendar and more, with the keys, roles, reasons and controlled/uncontrolled rules of the ui-sdk pages.</p></div>
:::
::::

::: section
## See it move

<div class="cards moves"><a class="card" href="/guides/behavior-to-screen"><h3>Behavior to screen</h3><p>How the pieces link, with the code</p></a><a class="card" href="/guides/keyboard-and-focus#selection"><h3>Focus, selection, typeahead</h3><p>Try the keys</p></a><a class="card" href="/guides/popups-and-layers"><h3>Popup stack</h3><p>What Escape and outside presses close</p></a><a class="card" href="/guides/controlled-and-uncontrolled"><h3>Controlled and cancel()</h3><p>Who writes the value</p></a><a class="card" href="/guides/forms"><h3>Form flow</h3><p>Submit, check, reset</p></a><a class="card" href="/agents/bridge"><h3>Agent bridge</h3><p>Agent → MCP → your app</p></a></div>
:::

::: statement
## No Material. No default look.

The library depends on Compose `runtime`, `foundation` and `ui` only. A Gradle task (`verifyNoMaterial`) fails the build if a Material artifact reaches any runtime classpath. Nothing in the SDK draws a color, a ripple or a shape: you style through `Modifier` and through the part state each part gives its content. The compiled example below is the whole styling story for a switch.
:::

::: section
## A part, styled by its state

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsGuidesTest.kt#first-switch"
```

Space toggles, Enter does not, the callback reports the reason and the input source, `disabled` and `readOnly` behave like ui-sdk. See [Controlled and uncontrolled](/guides/controlled-and-uncontrolled) and [Styling](/guides/styling).
:::

:::: section
## Targets and status

Group `com.mikepenz.uisdk`, version `0.5.1`. Be precise about what has been verified:

| Target | Verified |
|---|---|
| JVM (desktop) | All unit and UI tests run, driven by real key and pointer input. |
| Android | Library unit and UI tests run on an emulator, not a physical device. |
| iOS (arm64, simulator arm64) | Library tests run on the simulator; the device target is compile-checked only. |
| wasmJs | Library tests run in headless Chrome. The sample app is the live demo. |

::: details About the live demo and the screenshots
**[Try the live demo](/demo/)**: the proof app ("Quill Tasks"), built only on this library, compiled to WebAssembly. It needs a browser with WasmGC and is at its best with a keyboard. The same app runs on the desktop with `./gradlew :sample:run`. The screenshots below are rendered headlessly by the sample's `RenderTest` (Skia software surface through the Compose UI test harness), not captured from a window. The library is on no remote Maven repository: use `includeBuild` or publish it to `mavenLocal()` ([Installation](/start/installation)). Read [Known gaps](/guides/known-gaps) for what is not ported from ui-sdk.
:::

**[Try the live demo](/demo/)**
::::

::: section
## The sample app

"Quill Tasks" is a pseudo design system (tokens, a state-to-style function, a few wrapper components) layered on the SDK, with UI tests that drive it through real keyboard and pointer input. Every pixel below is drawn by the sample's own design code; the SDK contributes behavior and semantics.

<div class="showcase">
<figure class="shot"><img src="/assets/screens/tasks-light.png" alt="Quill Tasks, light theme: a task list with row menus and drag handles beside a details form."><figcaption><strong>Tasks, light.</strong> A list with drag handles, row menus and tags next to a form that uses Input, Textarea, Select, TokenInput, Switch, Checkbox, Slider, NumberInput and DateInput.</figcaption></figure>
<figure class="shot"><img src="/assets/screens/tasks-dark.png" alt="The same Quill Tasks screen in the dark theme."><figcaption><strong>Tasks, dark.</strong> Same components, a second set of design tokens; nothing in the SDK changed.</figcaption></figure>
<figure class="shot"><img src="/assets/screens/command-palette-dark.png" alt="A command palette dialog filtering to three Go to commands, over the dimmed task list."><figcaption><strong>Command palette.</strong> A <code>mod+k</code> shortcut opens a Command palette in a dialog; typing filters the options and the arrow keys move the highlight while focus stays in the input.</figcaption></figure>
<figure class="shot"><img src="/assets/screens/undo-toast-light.png" alt="Quill Tasks after deleting two tasks, with a toast offering Undo."><figcaption><strong>Undo toast.</strong> A Toast region announces the deletion and offers Undo; the model uses the core undo stack.</figcaption></figure>
<figure class="shot"><img src="/assets/screens/projects-tree-light.png" alt="A project tree with expandable rows and checkboxes."><figcaption><strong>Projects tree.</strong> Tree with checkable rows: arrow keys expand, collapse and move, Space checks.</figcaption></figure>
<figure class="shot"><img src="/assets/screens/settings-light.png" alt="A settings page with an accordion, a switch, a select and a slider."><figcaption><strong>Settings.</strong> Accordion, Switch, Select and Slider.</figcaption></figure>
</div>
:::

::: section
## Documentation for people and agents

Every page is available as Markdown (append `.md`), and the whole site is published as [llms.txt](/llms.txt) and [llms-full.txt](/llms-full.txt). Kotlin examples in the docs are compiled and exercised with real input by the sample module's tests, so they do not rot. Agents should start with [Agents](/agents); people with [Getting started](/start/getting-started).
:::

::: final-cta
## Start building

<div class="cta-row"><a class="btn btn-primary" href="/start/getting-started">Getting started</a><a class="btn" href="/components">Components</a><a class="btn" href="/guides/concepts">Concepts</a><a class="btn" href="/agents">Agents</a></div>
:::
