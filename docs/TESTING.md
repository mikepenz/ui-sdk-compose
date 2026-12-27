# Testing

Rule from ARCHITECTURE/COMPONENTS: every behavior has tests, and every component has a `commonTest` UI test driven by **real input**
(keyboard / mouse / touch) asserting the ui-sdk behaviors: keys, ARIA-equivalent semantics, callbacks with reasons, controlled and
uncontrolled use, `cancel()`, disabled.

## 1. Layout

| Module | Source set | What | Framework |
|---|---|---|---|
| `core/` | `src/commonTest/kotlin/com/mikepenz/uisdk/core/<area>/` | Pure unit tests of every state machine / math helper (mirrors `commonMain` areas 1:1). Deterministic: time goes through `ManualScheduler`. | `kotlin.test`, `kotlinx-coroutines-test` |
| `compose/` | `src/commonTest/kotlin/com/mikepenz/uisdk/compose/<area>/` | `runComposeUiTest` tests of each binding (`RovingFocusTest`, `OptionListTest`, `PopupTest`, `PopupDismissalTest`, `ReorderTest`, ...). | `kotlin.test`, `compose.uiTest` (`compose.desktop.currentOs` in `jvmTest`) |
| `components/` | `src/commonTest/kotlin/com/mikepenz/uisdk/components/<name>/<Name>Test.kt` | One UI test class per component package (plus the support packages `controlsupport`, `listpopup`, `overlay`, `roving` helpers), plus pure-logic tests that need no UI (`DrawerSnapTest`, `CropGeometryTest`, `ToasterTest`, ...). | same |
| `agent/`, `agent-protocol/` | `src/commonTest` | The agent bridge: tools driven against real screens; the wire protocol. | `kotlin.test`, `compose.uiTest` |
| `compose/`, `components/`, `agent/`, `agent-protocol/` | `src/jvmTest` | Only what needs the JVM: `FilePlatformTest` (the AWT clipboard), the agent tests that drive an AWT window or an `ImageComposeScene` or read source files, the JVM socket transport. | `kotlin.test` |
| `compose/`, `components/` | `src/skikoTest`, `src/androidDeviceTest` | Per-platform test helpers (`testKeyDown`, which builds a `KeyEvent`). `skikoTest` is shared by the JVM, iOS and wasmJs test compilations. | |
| `testing/` | `src/commonTest/kotlin/com/mikepenz/uisdk/testing/` | The testing kit: every pattern against the shipped component, and broken widgets that must be reported. | `kotlin.test`, `compose.uiTest` |
| `sample/` | `src/jvmTest` | Functional flows of the sample app, render and semantics audits, and the compiled documentation snippets (`docs/`). | `compose.uiTest` |

There is **no golden-image test**. `sample/src/jvmTest/.../A11yAuditTest.kt` audits the sample app's semantics (a role and an accessible name on
every interactive node of every screen); in the library the per-component semantics assertions (`Role`, `ToggleableState`, `Selected`,
`StateDescription`, `UiSlotKey`) do that job.

## 2. Running

All from the repository root with the wrapper. Every `commonTest` of the library and agent modules runs on four platforms. Never use npm; no test needs an install.
Do not run two Gradle builds on the same checkout at once (build dir and daemon contention).

### JVM (desktop), the fast loop

`-Pdev` = JVM target only; drop it to configure iOS/wasm too.

```sh
./gradlew jvmTest ktlintCheck verifyNoMaterial          # everything, plus style and the no-Material gate
./gradlew -Pdev :ui-sdk-components:jvmTest

# one class / one method (Gradle test filter)
./gradlew -Pdev :ui-sdk-components:jvmTest --tests 'com.mikepenz.uisdk.components.select.SelectTest'
./gradlew -Pdev :ui-sdk-components:jvmTest --tests 'com.mikepenz.uisdk.components.switch.SwitchTest.clickToggles'
```

Reports: `<module>/build/reports/tests/jvmTest/index.html`. `:sample` tests (flows, semantics audit, documentation snippets) run on the JVM only.

### iOS simulator

Needs Xcode and a simulator runtime; Gradle starts a simulator by itself.

```sh
./gradlew :ui-sdk-core:iosSimulatorArm64Test :ui-sdk-compose:iosSimulatorArm64Test :ui-sdk-components:iosSimulatorArm64Test \
  :ui-sdk-agent:iosSimulatorArm64Test :ui-sdk-agent-protocol:iosSimulatorArm64Test --continue
```

Reports: `<module>/build/reports/tests/iosSimulatorArm64Test/index.html`. `iosArm64` (a physical device) is compile-checked only.

### Android device or emulator

Routine and release checks use [`apksim`](#android-without-an-emulator-android-apksim), a Mac-only preview.
Contributors can run this emulator suite instead (it takes hours) or rely on the JVM tests.

```sh
scripts/android-tests.sh emulator-5554                  # all modules
scripts/android-tests.sh emulator-5554 compose          # core, compose, components, agent and/or agent-protocol
FILTER=com.mikepenz.uisdk.compose.keys.KeysTest scripts/android-tests.sh emulator-5554 compose   # a class or class#method
```

The script builds the `androidDeviceTest` APKs and runs them with `am instrument`, every `adb` call pinned to the serial you pass.
minSdk is 37. `NO_BUILD=1` runs the APKs as built. Logs: `<module>/build/reports/androidDeviceTest/instrument.txt`.

The tests are written for the desktop viewport (1024x768, one pixel per dp). In `compose`, `components` and `agent` the test runner
(`android-device-test/`, shared by the three) gives every test activity that window on any device. Use an emulator all the same: for
the run the script also overrides the display to 1024x768 at density 160 (popup windows and the screen around the test window;
`NATIVE_DISPLAY=1` keeps the device's own) and hides "not responding" dialogs, then resets both.

`.github/workflows/android-tests.yml` runs the script on demand only, one module per job, on an x86_64 API 37.0 emulator.

### Android without an emulator (`android apksim`)

```sh
scripts/apksim-tests.sh                        # all modules, 4 shards in parallel
scripts/apksim-tests.sh compose agent          # one or more modules
SHARDS=2 NO_BUILD=1 scripts/apksim-tests.sh    # fewer shards (~550 MB each), APKs as built
FILTER=com.mikepenz.uisdk.compose.keys.KeysTest scripts/apksim-tests.sh compose   # a class or class#method
```

`apksim` is Mac only. It is a hidden preview of the Android CLI (tried with 1.1.17205650): it runs an APK as a headless Mac process, without an
emulator or `adb`, and is several times faster than the emulator for these suites. Its first use downloads its pack. The script makes
its own instances (`uisdk-<pid>-<shard>`), deletes them when it ends, fails on a failed or unfinished shard, and prints the failed
tests. Logs: `<module>/build/reports/androidDeviceTest/apksim-<shard>.txt`.

apksim cannot change its display (1080x2400 at 420 dpi), so the shared test runner is what gives the tests their viewport there.
It is no replacement for the emulator: there is no system UI, and its window manager and services are stand-ins.

### wasmJs in a browser

```sh
scripts/wasm-tests.sh                                   # all modules
FILTER='SwitchTest > ' scripts/wasm-tests.sh components # tests whose "package > Class > method" name contains FILTER
```

Gradle only compiles the test executables; `scripts/wasm-tests.py` serves them to headless Chrome (`CHROME` selects the browser) and
provides the `describe`/`it` that kotlin-test expects, so no karma, mocha, npm or yarn. Results:
`<module>/build/reports/wasmJsChromeTest/results.json`. Gradle's own `wasmJsTest` task is not used: it installs npm packages.

On wasmJs `runComposeUiTest` only returns a promise. **A UI test must return it** (`fun x() = runComposeUiTest { ... }`): in a
block body, a loop or a helper that drops it, the test passes without having run its assertions. For several screens in one test,
swap the content inside one run: `agentScenes { scene(...) }` in `:agent`, `runScenes` in `PopupFocusRestoreTest`.

### Platform differences

Tests that cannot run somewhere are skipped there by an annotation whose only `actual` is `kotlin.test.Ignore`:

| Annotation | Skipped on | Why |
|---|---|---|
| `IgnoreWithoutCaretKeys` | iOS (2 toolbar tests; 2 tests of a field inside a movable or a shortcut scope) | hardware arrow keys move the caret through UIKit's native text input, which the headless test binary has none of |
| `IgnoreWithoutWheelScroll` | wasmJs (7 tests) | Compose's test host never settles after a mouse-wheel scroll, for a plain `verticalScroll` too |
| `IgnoreWithArrowFocusTraversal` | Android (8 tests about arrow or page keys a component leaves unused) | the system moves focus to the neighbor itself (d-pad navigation) |

Also write for these:

- **Touch slop** is 8 px on the Android test viewport and 18 on desktop: a move meant to stay a tap has to be under 8.
- **iOS state text** ends in the position of an item ("1 of 2"), a tree row's too: compare state words up to the first comma.
- **Touch input mode** (iOS after any pointer press, Android): a `clickable` cannot take focus and a tap does not focus it. Popup
  triggers and close buttons opt back in; in a test, `requestFocus()` explicitly instead of relying on a click. Your own
  `clickable` takes no focus at all in that mode: a keyboard scenario asks `LocalInputModeManager` for `InputMode.Keyboard`
  (injected keys do not leave touch mode, as a hardware keyboard does).
- **Android windows** wrap their content: give the scene a size, or nothing can be focused and no key arrives.
- **Android modifier keys** belong to the process, not to the test: Compose records them from key events only while focus is inside
  the composition. A modifier released after focus was lost stays held in every later test, so `requestFocus()` before the `keyUp`.
- **Android mouse presses** outside the focused element clear focus (Compose's `AutoClearFocusBehavior`; touch presses do not).
  Popups the press leaves open, combobox-like inputs, sliders, color pickers and collapsible triggers take or keep it back.
- **Android UI thread:** call `focus()` on a controller inside `runOnIdle`, and `setContent` only once per test.
- **Android text selection** shows its handles in popup windows, so `onRoot()` is ambiguous then: send keys to the input node.
- **Primary modifier** follows `LocalIsApple`, which nothing provides by default, so `mod` is Ctrl on every test host.
- **Suspend calls from test lambdas:** `runBlocking` does not exist on wasmJs; use `runSynchronously` (in the `commonTest` of `compose` and `components`).

## 3. Anatomy of a component UI test

```kotlin
@OptIn(ExperimentalTestApi::class)
class SwitchTest {
    @Test
    fun uncontrolledSpaceToggles() = runComposeUiTest {        // import androidx.compose.ui.test.v2.runComposeUiTest
        val calls = mutableListOf<Triple<Boolean, SwitchReason, ChangeSource>>()
        setContent {
            Switch(onCheckedChange = { c, d -> calls += Triple(c, d.reason, d.source) }) { Box(Modifier.size(10.dp)) }
        }
        slot("switch").focus()
        slot("switch").performKeyInput { pressKey(Key.Spacebar) }
        assertEquals(ToggleableState.On, slot("switch").prop(SemanticsProperties.ToggleableState))
        assertEquals(listOf(Triple(true, SwitchReason.Press, ChangeSource.Keyboard)), calls)
    }
}
```

Conventions seen across the suites:

- **`runComposeUiTest` from `androidx.compose.ui.test.v2`** (the v2 API) and `@OptIn(ExperimentalTestApi::class)`.
- **Find parts by slot, not by text:** `slot("switch")` / `hasSlot("tabs-tab")` (matches `UiSlotKey`), or give your own `testTag` to repeated parts (`SelectItem(option.value, Modifier.testTag(option.value).size(100.dp, 24.dp))`).
  Parts draw nothing and have no intrinsic size: **give every part a size** (`Modifier.size(...)`) or pointer tests will miss it.
- **Popup components need `PopupHost`:** wrap the scene in `PopupHost(Modifier.fillMaxSize()) { ... }`; add an `outside` tagged box far from the trigger for outside-press tests
  (`OverlayPage { }` in `overlay/OverlayTestSupport.kt` builds exactly this, with an `other` focusable). Popup content appears in the same semantics tree (find it by tag).
- **Drive real input:** `performKeyInput { pressKey(Key.X) }` on the focused node, `onRoot().performKeyInput { withKeysDown(mods) { pressKey(key) } }` through the `press(...)` helper,
  `performMouseInput { click() / moveTo(center) }`, `performTextInput`, touch via `performTouchInput` (used by the Drawer, ImageCropper and Toast tests).
- **Always assert reasons and sources:** `calls += Triple(value, details.reason, details.source)`; for popups record `"$open:${details.reason.id}"` (`ChangeLog`, `MenuLog`).
- **Cover the matrix:** uncontrolled, controlled (parent applies or refuses; `checked` reset from outside + `waitForIdle()`), `d.cancel()` in an uncontrolled callback, `disabled`, `readOnly`, controller calls
  (`controller.call { it.toggle() }` returns `null` until attached, so `waitForIdle()` first), Field integration (label press, `contentDescription`).
- **Time:** `mainClock.autoAdvance = false; mainClock.advanceTimeBy(ms); mainClock.autoAdvance = true; waitForIdle()` for hover delays, switch-on-rest timers, toast timeouts, autoplay.
  Behaviors in `:core` take a `Scheduler`; tests inject `ManualScheduler` and call `advanceBy(ms)`.
- **Focus traps in tests:** non-tab-stop roving items are not focusable: put focus on the group's tab stop (`slot(...).focus()` = `RequestFocus` action) and reach the others with keys.
  `assertNotFocused()` is true for nodes that cannot take focus at all.
- **Space:** press `Key.Spacebar`; typeahead code in the library normalizes Space to code point 32 (`KeyEvent.typedCodePoint`), so typeahead tests with spaces work on platforms reporting no code point.
- **Focus-out dismissal** is delayed by a grace period of 8 frames (`FOCUS_OUT_GRACE_FRAMES`): call `waitForIdle()` (or advance the clock) before asserting a `focus-out` close.

## 4. Helpers that exist today

There is **no shared test-fixtures module**; each test package carries its own `internal` helpers, some of them duplicated. Copy from the nearest sibling:

| Helper | File (commonTest) | Purpose |
|---|---|---|
| `hasSlot(name)`, `SemanticsNodeInteractionsProvider.slot(name)`, `SemanticsNodeInteraction.focus()`, `.prop(key)`, `.stateText()`, `.hasFocus()`, `Focused`, `.editableText()` | `components/.../controlsupport/TestUtil.kt` (public, package `com.mikepenz.uisdk.components.controlsupport`) | slot lookup, RequestFocus action, semantics property reads |
| `ComposeUiTest.press(key, shift, ctrl, meta, alt)` | `roving/TestInput.kt`, `listpopup/PickerTestUtil.kt`, `menu/MenuTestSupport.kt` (with `shift`), `compose/.../nav/NavTestUtil.kt` (+ `pressAll(keys)`) | press a key on the focused element with modifier keys held, then `waitForIdle()` |
| `ComposeUiTest.typeText(text)` | `roving/TestInput.kt` | key-by-key typing (`a-z`, `0-9` only; upper case = Shift) |
| `hasSlot`, `SemanticsNode.stateDescription()`, `.node()`, `SemanticsNodeInteraction.assertNotFocused()` | `roving/TestInput.kt` | slot matcher, state text, negative focus assertion |
| `hasTag(tag)`, `hasPart(slot)`, `option(tag)`, `isHighlighted()` (`OptionListSemantics.Highlighted`), `isSelectedNode()` | `listpopup/PickerTestUtil.kt` | list-popup components (Select, Combobox, Autocomplete, Command) |
| `ChangeLog`, `OverlayPage { }`, `count(tag)`, `exists(tag)` | `overlay/OverlayTestSupport.kt` | popup/dialog tests: logs `"true:trigger-press"`, standard page with `outside` and `other` |
| `MenuLog`, `StandardMenu(...)`, `Modifier.row(tag)`, `exists(tag)` | `menu/MenuTestSupport.kt` | menu scenes (also used by Menubar) |
| `TestParts()`, `hasDate(iso)`, `day(iso)`, `dayCount()`, `date(y, m, d)` | `calendar/CalendarTestSupport.kt` | calendar grids (`CalendarDateKey` semantics) |
| `ChangeLog` (own copy), a scene with one trigger, content with two focusables (`input`, `input2`), `outside` and `other`, optional host (`withHost = false` for the fallback popup) | `compose/.../popup/PopupTestSupport.kt` | scenes for the `rememberPopup` binding tests |
| `ManualScheduler` (`advanceBy(ms)`, `pendingCount`) | `core/gesture/Scheduler.kt` (`commonMain`, public) | deterministic timers for core and compose behaviors |
| `key(...)`, `ptr(...)` | `core/src/commonTest/.../drag/TestHelpers.kt` (and `focus/TestKeys.kt` for nav keys) | build `KeyInput` / pointer samples for core drag/move/focus tests |

Two things differ by platform. Behind a modal layer the page (and a popup under a second modal one) has no semantics in the merged tree on iOS and web, so find it with `useUnmergedTree = true`;
the content of closed swipe actions and of a panel that is animating out is missing from it on Android too.
On Android, iOS and web the content a component keeps composed but hidden is only in the unmerged tree as well: kept-mounted accordion and tabs panels, a collapsed resizable panel, slides out of view,
hidden calendar days, a scroll area's scrollbar, `MeterValue`, `ProgressValue`, and the waterfall axis.
Popup triggers, accordion triggers and tree rows have no `Expanded`/`Collapsed` state description on Android: match them with `hasExpandedState(text, expanded)`
(`ExpandedText.kt`). What screen readers are actually given is read in `components/src/androidDeviceTest/.../a11y/AccessibilityTreeTest.kt` (the
`AccessibilityNodeInfo` tree) and `components/src/wasmJsTest/.../a11y/AccessibilityDomTest.kt` (the accessibility DOM).

When you add a component test, reuse the `controlsupport` helpers (`slot`, `focus`, `prop`) and add a package-local `*TestSupport.kt` for scene builders; do not
add them to `commonMain`.

## 5. Core (`commonTest`) recipe

```kotlin
class HoldTest {
    private val sched = ManualScheduler()
    @Test
    fun heldPressRunsOnHoldOnceAfterTheDelay() {
        val h = HoldState(HoldOptions(delay = 1500, /* ... */), sched)
        assertTrue(h.pointerDown(ptr(0.0, 0.0)))
        sched.advanceBy(1499); /* nothing yet */
        sched.advanceBy(1);    /* held now */
    }
}
```

State machines are tested by calling their methods (`keydown`, `press`, `highlight`, `change`) and asserting state, callbacks and returned booleans. Keys are DOM-style (`"ArrowUp"`, `" "`)
through `KeyInput`/`NavEvent`. `kotlinx-coroutines-test` is available for `Deferred`-returning APIs (`PopupState.open(...)`).

## 6. Checklist for a new behavior or component

1. Core logic -> `core/src/commonTest/.../<area>/<Thing>Test.kt` (no Compose, `ManualScheduler` for time).
2. Binding -> `compose/src/commonTest/.../<area>/<Thing>Test.kt` with `runComposeUiTest`, real keys, `waitForIdle()`.
3. Component -> `components/src/commonTest/.../<name>/<Name>Test.kt`: keys per the ui-sdk page, roles/state semantics, slot presence, callbacks + reasons + sources, controlled/uncontrolled/cancel, disabled/readOnly, controller, Field wiring, popups under `PopupHost` (outside press, Escape, focus return).
4. `./gradlew -Pdev :ui-sdk-<module>:jvmTest ktlintCheck`; when behavior can depend on the platform (focus, keys, pointers, scrolling), run the other platforms of section 2.

## 7. The testing kit (`:ui-sdk-testing`)

Consumers' tests call `checkPattern(root, UiPattern)`, `checkPattern(root, PrimitiveDefinition)` for a component of their own, `checkDirection`,
`announcements`, `onSlot` and `hasSlot`; usage, the pattern table and what a pass does not tell are on the
[testing guide](../site/content/guides/testing.md#the-testing-kit).

```sh
./gradlew -Pdev :ui-sdk-testing:jvmTest
```

Changing a check:

- A check reads semantics only and acts with real keys, a mouse and semantics actions, so it treats a hand-written widget and a shipped one alike. No check reaches into a component. The check of a definition also reads what `uiPart` writes (`UiPartKey`), press counts included.
- What a check cannot see it must not pass: report it (`PatternCheck.notVerified`, `countPresses`).
- Every rule needs both directions: the shipped component passes (`ShippedComponentsTest`) and a broken widget is reported with the element and the rule (`BrokenWidgetsTest`).
- Its tests run on the JVM only so far. `scripts/android-tests.sh` and `scripts/wasm-tests.sh` do not list the module, and it has no Android device test builder.

