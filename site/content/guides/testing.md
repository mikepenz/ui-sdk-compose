---
title: Testing
description: How to test components and your own parts with runComposeUiTest and real keyboard and pointer input; helpers, conventions and what is verified.
section: guides
order: 6
---
Every behavior has unit tests and every component has a `commonTest` UI test driven by **real input** (keyboard, mouse, touch) that asserts the ui-sdk behavior: keys, semantics, callbacks with reasons, controlled and uncontrolled use, `cancel()` and disabled. The same recipe works for your own components.

## Layout

| Module | Source set | What |
|---|---|---|
| `core/` | `src/commonTest/kotlin/com/mikepenz/uisdk/core/<area>/` | Pure unit tests of every state machine and math helper, with `kotlin.test` and `kotlinx-coroutines-test`. Time goes through `ManualScheduler`. |
| `compose/` | `src/commonTest/kotlin/com/mikepenz/uisdk/compose/<area>/` | `runComposeUiTest` tests of each binding. |
| `components/` | `src/commonTest/kotlin/com/mikepenz/uisdk/components/<name>/<Name>Test.kt` | One UI test class per component package. |
| `testing/` | `src/commonTest` | The testing kit's own tests: the shipped components pass, broken widgets are reported. |
| `sample/` | `src/jvmTest` | Flow tests of the sample app (real input through the whole app), a semantics audit that requires a role and an accessible name on every interactive node of every screen, a slot walk, a design-contract test and the tests that run every documentation snippet. |

## The recipe

Use `androidx.compose.ui.test.v2.runComposeUiTest` (the v2 API) with `@OptIn(ExperimentalTestApi::class)`. A part is a semantics node carrying its slot name, so find parts by **slot**, not by text:

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsGuidesTest.kt#test-helpers"
```

The test below composes a snippet inside the standard root providers, focuses the node with the `RequestFocus` semantics action, and presses real keys. `press(key, shift, ctrl, meta, alt)` is the sample's helper: it dispatches the key through the focus owner while holding the modifiers, then calls `waitForIdle()`.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsGuidesTest.kt#test-recipe-switch"
```

The imports that test needs, besides the `kotlin.test` and Compose runtime ones:

```kotlin
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.state.ToggleableState
import com.mikepenz.uisdk.components.common.UiSlotKey
```

## Popups

Wrap the scene in `PopupHost`, add an element away from the trigger for outside-press tests, and assert the reasons through the `onOpenChange` log. Popup content appears in the same semantics tree.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsGuidesTest.kt#test-recipe-popup"
```

## The testing kit

`ui-sdk-testing` (new in 0.3.0) checks a widget against the accessibility pattern it claims to be, the way a keyboard user and a screen reader meet it: its semantics, then real keys and clicks. It works on the shipped components as you styled them and on widgets you built yourself. Add it as a test dependency:

```kotlin
commonTest.dependencies {
    implementation("com.mikepenz.uisdk:ui-sdk-testing:0.5.1") // brings the components and Compose's ui-test
}
```

It needs what any Compose UI test needs: `compose.desktop.currentOs` for JVM tests, `androidx.compose.ui:ui-test-manifest` for Android ones.

`checkPattern(root, pattern)` takes the widget's element or one around it. It throws one `AssertionError` that lists every problem, each naming its element:

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsTestingKitTest.kt#testing-kit-pattern"
```

Open a menu, dialog or popup list before you check it, with a `PopupHost` around the content. `onSlot(name)` finds a part by its slot, `hasSlot(name)` is the matcher:

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsTestingKitTest.kt#testing-kit-popup"
```

| `UiPattern` | Root | What is checked |
|---|---|---|
| `Checkbox`, `Switch` | around the controls | `Role`, toggle state, Space and a click toggle, Enter does not |
| `Slider` | around the sliders | range, text reading, arrows, Page keys, Home, End, `SetProgress` |
| `RadioGroup` | the group | one selected at most, one Tab stop, arrows move and select |
| `Tabs` | around the list | `Role.Tab`, a named list, one selected, one Tab stop, arrows, Home, End, Enter, Space, click |
| `Toolbar` | the toolbar | one Tab stop, arrows, Home, End (skipped when it holds a text field) |
| `Listbox` (your option list) | the list | selected state, a focused or highlighted option, arrows, Home and End where options take focus, Space and click |
| `Tree` | the tree | one Tab stop, arrows, Home, End, expanding and collapsing, entering a branch |
| `Menu` | the open menu | focus inside, arrows, Home, End, Escape and focus back to the trigger, Enter activates |
| `Menubar` | the bar | one Tab stop, arrows, Home, End, Enter opens a menu, Escape closes it |
| `Disclosure`, `Accordion` | around the triggers | expanded state, Enter, Space, click, the panel appears and goes; accordion triggers sit in headings |
| `Combobox` | the text field | `PopupSemantics.Expanded`, ArrowDown opens, the highlight moves and is announced, Escape |
| `Dialog`, `AlertDialog` | the open dialog | title, modal, focus inside, Tab wraps, Escape, focus back; an alert dialog also its role and description |

The checks also ask for names, that disabled widgets do not react, and for the Tab stops the pattern has. Home and End must land on the last value the widget can reach, which a step grid or a second thumb may put short of the bound.

Keep in mind:

- **It really presses things.** Use callbacks that are harmless to run. Values, selection and open popups are put back where the widget's own keys can do it.
- **Widgets are found by their semantics:** platform roles, `selected`, ranges, expanded state and what `uiRole` and the popup modifiers write. A hand-written widget without them is reported as missing.
- **Give every part a size**, and check an enabled, editable instance: semantics cannot tell a read-only control from a broken one. A disabled one may leave the Tab order; it only must not react.
- A checkbox or switch built on foundation's `toggleable` is reported, since that also toggles on Enter.
- The `Dialog` pattern is the modal one, so a non-modal popover does not pass it.
- Run the checks as desktop (JVM) tests. On iOS and Android, touch input mode keeps a `clickable` from taking focus, which a check reports as a problem.

`checkDirection` checks that the horizontal arrows follow the reading direction: it mounts the content left to right and right to left and compares what ArrowRight does in one with what ArrowLeft does in the other. It calls `setContent` itself:

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsTestingKitTest.kt#testing-kit-direction"
```

`announcements()` returns the text of the live regions on screen, which is what the app asks to have spoken:

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsTestingKitTest.kt#testing-kit-announcements"
```

### Your own components

For a component defined with `PrimitiveBuilder` ([build your own component](/guides/build-your-own-component)), pass its definition instead of a pattern. Every instance under `root` is checked part by part against what the parts declare:

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOwnComponentTest.kt#own-check"
```

- Every declared interactive part appears, with its role, reading, name (`labelRequired`), secret marks and published actions (never run).
- Focus matches `PartFocus`: one `TabStop`, Tab reaches every `TabStopEach`, a `Roving` group has a Tab stop, `Owner` and `None` take no focus.
- Each declared pair of keys (arrows, Page keys, Home and End) changes something, and Home and End reach the last reachable value. Enter, Space, Escape, editing keys and typeahead are yours to test.
- Each press is counted; a `uiPartDeclared` part without `pressCount` is reported `press NOT VERIFIED`. A disabled part must not fire.
- Parts that say whether they are expanded are used to open and close what they show, popups included, so a dialog of your own is checked whether it starts open or closed.
- A controlled component needs an owner that takes its changes, or the check sees keys that do nothing.

**A pass is not a screen reader test.** The kit cannot see what TalkBack, VoiceOver or NVDA say, the reading order, relations between elements (controls, labelled by, described by), the focus ring, contrast, target size, input methods or input the operating system handles. Keys only ui-sdk knows (`PopupSemantics`, `PickerSemantics.ActiveDescendant`, `OptionListSemantics`) show what a widget declares, not what a platform does with it.

## Conventions

- **Give every part a size** (`Modifier.size(...)`): parts draw nothing and have no intrinsic size, so pointer tests miss them otherwise.
- **Drive real input:** `performKeyInput { pressKey(Key.X) }`, `performMouseInput { click() }`, `performTextInput` (plain key events do not insert text on desktop), `performTouchInput` for swipes.
- **Always assert reasons and sources:** record `Triple(value, details.reason, details.source)`; for popups record `"$open:${details.reason.id}"`.
- **Cover the matrix:** uncontrolled; controlled (the parent applies or refuses, then `waitForIdle()`); `details.cancel()` in an uncontrolled callback; `disabled`; `readOnly`; controller calls (`controller.call { it.toggle() }` returns `null` until attached); Field wiring.
- **Semantics:** assert `Role`, `ToggleableState`, `Selected`, `StateDescription`, `Focused` and the slot name (`UiSlotKey`) on the node. A highlighted option has `OptionListSemantics.Highlighted`. Behind a modal layer the page is in the unmerged tree only on iOS and web (`useUnmergedTree = true`), as is the content of closed swipe actions and of a panel animating out, there and on Android, and popup, accordion and tree triggers have no expanded state description on Android.
- **Time:** `mainClock.autoAdvance = false; mainClock.advanceTimeBy(ms); mainClock.autoAdvance = true; waitForIdle()` for hover delays, toast timeouts and autoplay. Core behaviors take a `Scheduler`; tests inject `ManualScheduler` and call `advanceBy(ms)`.
- **Focus:** non-tab-stop roving items cannot be focused directly; focus the group's tab stop and reach the others with keys. Put focus on a sentinel element before pressing Tab if you assert `focusVisible` (see [Keyboard and focus](/guides/keyboard-and-focus)).
- **Pixels:** `captureToImage().toPixelMap()` works on the JVM target and is how the styling guide's tests assert colors.
- **Focus-out dismissal** is delayed by a grace period of 8 frames: call `waitForIdle()` (or advance the clock) before asserting a `focus-out` close.
- **Space:** press `Key.Spacebar`; typeahead normalizes Space to code point 32, so typeahead tests with spaces work.

## Core tests

State machines are tested by calling their methods and asserting state, callbacks and returned booleans. Keys are DOM-style (`"ArrowUp"`, `" "`) through `KeyInput` and `NavEvent`. Use `ManualScheduler` for timers:

```kotlin
val sched = ManualScheduler()
// ... create a behavior with `sched`, drive it, then:
sched.advanceBy(1500) // fires hold/hover/typeahead timers deterministically
```

## Running tests

From the repository root with the Gradle wrapper; `-Pdev` limits the build to the JVM target.

```bash
./gradlew -Pdev :ui-sdk-core:jvmTest
./gradlew -Pdev :ui-sdk-components:jvmTest --tests 'com.mikepenz.uisdk.components.switch.SwitchTest'
./gradlew -Pdev :sample:jvmTest --tests '*docs.*' ktlintCheck   # the documentation snippets
./gradlew -Pdev ktlintCheck
```

Reports land in `<module>/build/reports/tests/jvmTest/index.html`. Do not run two Gradle builds against the same build directory at once.

## Other platforms

The `commonTest` suites of the three library modules also run on the iOS simulator, an Android emulator and wasmJs:

```bash
./gradlew :ui-sdk-components:iosSimulatorArm64Test
scripts/android-tests.sh emulator-5554 components   # builds the test APK, runs it on that device only
scripts/wasm-tests.sh components                    # headless Chrome, no npm
```

On wasmJs `runComposeUiTest` returns a promise, so write UI tests as `fun x() = runComposeUiTest { ... }`: a block body or a helper that drops the result passes without running its assertions. [TESTING.md](github:docs/TESTING.md) lists what is skipped where and why. The sample's and the testing kit's tests run on the JVM only. Screen readers were checked only in a few cases, with TalkBack on an emulator.

## Checklist for a new behavior or component

1. Core logic: `core/src/commonTest/.../<area>/<Thing>Test.kt`, no Compose, `ManualScheduler` for time.
2. Binding: `compose/src/commonTest/.../<area>/<Thing>Test.kt` with `runComposeUiTest`, real keys, `waitForIdle()`.
3. Component: keys per the ui-sdk page, roles and state semantics, slot presence, callbacks with reasons and sources, controlled, uncontrolled and cancel, disabled and readOnly, controller, Field wiring, popups under `PopupHost` (outside press, Escape, focus return).
4. `./gradlew -Pdev :ui-sdk-<module>:jvmTest ktlintCheck`; when behavior can depend on the platform (focus, keys, pointers, scrolling), run the other platforms too.
