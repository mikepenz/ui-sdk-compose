# Testing

Test what you built, not what the SDK already tests. Every component and interface gets a JVM UI test driven by **real input** that asserts behavior.
A test that still passes after you break the code tests nothing.

## Setup

Dependencies: [setup.md](setup.md#test-dependencies-jvm). Use `androidx.compose.ui.test.v2.runComposeUiTest` with `@OptIn(ExperimentalTestApi::class)`.
Put `kotlin.test`, no JUnit annotations. Run: `./gradlew :<module>:jvmTest` (add `--tests 'pkg.Class.method'` for one test).

Copy into your test source set: `UiRoot` (the root-providers snippet in [setup.md](setup.md)), the helpers below, and these imports (more are needed by the component you test):

```text
androidx.compose.ui.input.key.Key
androidx.compose.ui.semantics.SemanticsActions
androidx.compose.ui.semantics.SemanticsNode
androidx.compose.ui.semantics.SemanticsProperties
androidx.compose.ui.semantics.SemanticsPropertyKey
androidx.compose.ui.semantics.getOrNull
androidx.compose.ui.state.ToggleableState
androidx.compose.ui.test.ComposeUiTest
androidx.compose.ui.test.ExperimentalTestApi
androidx.compose.ui.test.SemanticsMatcher
androidx.compose.ui.test.SemanticsNodeInteraction
androidx.compose.ui.test.click
androidx.compose.ui.test.onRoot
androidx.compose.ui.test.performKeyInput
androidx.compose.ui.test.performMouseInput
androidx.compose.ui.test.performTextInput
androidx.compose.ui.test.pressKey
androidx.compose.ui.test.requestFocus
androidx.compose.ui.test.v2.runComposeUiTest
androidx.compose.ui.test.withKeysDown
com.mikepenz.uisdk.components.common.UiSlotKey
kotlin.test.Test
kotlin.test.assertEquals
```

```kotlin
@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.press(key: Key, shift: Boolean = false, ctrl: Boolean = false, meta: Boolean = false, alt: Boolean = false) {
    val mods = buildList {
        if (shift) add(Key.ShiftLeft)
        if (ctrl) add(Key.CtrlLeft)
        if (meta) add(Key.MetaLeft)
        if (alt) add(Key.AltLeft)
    }
    onRoot().performKeyInput { withKeysDown(mods) { pressKey(key) } }
    waitForIdle()
}

private fun hasSlot(name: String) = SemanticsMatcher.expectValue(UiSlotKey, name)

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.slot(name: String, index: Int = 0): SemanticsNodeInteraction =
    onAllNodes(hasSlot(name), useUnmergedTree = true)[index]

private fun <T> SemanticsNodeInteraction.prop(key: SemanticsPropertyKey<T>): T? = fetchSemanticsNode().config.getOrNull(key)

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.slotCount(name: String): Int =
    onAllNodes(hasSlot(name), useUnmergedTree = true).fetchSemanticsNodes().size
```

- Find parts by slot (`hasSlot("switch")`), a `Modifier.testTag`, or text, always with `useUnmergedTree = true` (SDK parts are separate nodes).
- Wrap popup-based scenes in `PopupHost` (your `UiRoot`). Popup content appears in the same semantics tree.
- Text: `performTextInput` on the focused `Input` (plain key events never insert characters on desktop). Everything else: `press(key)`.

## The recipe

```kotlin
@Test
fun spaceTogglesAndReportsReasonAndSource() = runComposeUiTest {
    val calls = mutableListOf<Triple<Boolean, SwitchReason, ChangeSource>>()
    setContent {
        UiRoot {
            Switch(onCheckedChange = { on, details -> calls += Triple(on, details.reason, details.source) }) { Box(Modifier.size(24.dp)) }
        }
    }
    slot("switch").requestFocus()
    press(Key.Enter)
    assertEquals(emptyList(), calls, "Enter never toggles a switch")
    press(Key.Spacebar)
    assertEquals(listOf(Triple(true, SwitchReason.Press, ChangeSource.Keyboard)), calls)
    assertEquals(ToggleableState.On, slot("switch").prop(SemanticsProperties.ToggleableState))
}
```

## What to assert

| Area | Assert |
|---|---|
| Keys | every key of the pattern: Space/Enter/arrows/Home/End/Escape/Tab; Enter must not toggle a switch or checkbox |
| Semantics | `SemanticsProperties.Role`, `ToggleableState`, `Selected`, `StateDescription`, `Focused`, `Disabled`; `OptionListSemantics.Highlighted` for a highlighted option; slot present (`hasSlot`). Behind a modal layer the page is in the unmerged tree only on iOS and web (`useUnmergedTree = true`), and popup, accordion and tree triggers have no expanded state description on Android |
| Callbacks | value **and** `details.reason` **and** `details.source` |
| State ownership | uncontrolled, controlled with echo, controlled without echo, `cancel()`, `disabled`, `readOnly` |
| Focus | one tab stop per group, focus after open and after close (back on the trigger) |
| Overlays | open, Escape, outside press, close returns focus, `reason.id` such as `"escape-key"` |

```kotlin
@Test
fun controlledValueChangesOnlyWhenTheOwnerEchoes() = runComposeUiTest {
    var checked by mutableStateOf(false)
    setContent { UiRoot { Switch(checked = checked, onCheckedChange = { _, _ -> }) { Box(Modifier.size(24.dp)) } } }
    slot("switch").requestFocus()
    press(Key.Spacebar)
    assertEquals(ToggleableState.Off, slot("switch").prop(SemanticsProperties.ToggleableState), "not echoed yet")
    checked = true
    waitForIdle()
    assertEquals(ToggleableState.On, slot("switch").prop(SemanticsProperties.ToggleableState))
}

@Test
fun cancelRefusesAnUncontrolledChange() = runComposeUiTest {
    setContent { UiRoot { Switch(onCheckedChange = { _, details -> details.cancel() }) { Box(Modifier.size(24.dp)) } } }
    slot("switch").requestFocus()
    press(Key.Spacebar)
    assertEquals(ToggleableState.Off, slot("switch").prop(SemanticsProperties.ToggleableState))
}
```

```kotlin

@Test
fun popupTriggerOpensEscapesAndReportsReasonIds() = runComposeUiTest {
    val log = mutableListOf<String>()
    setContent { UiRoot { InfoBubble { log += it } } }
    waitForIdle()
    onNodeWithText("Info", useUnmergedTree = true).requestFocus()
    press(Key.Enter)
    onNodeWithText("Details", useUnmergedTree = true).assertExists()
    press(Key.Escape)
    assertEquals(0, onAllNodesWithText("Details", useUnmergedTree = true).fetchSemanticsNodes().size)
    assertEquals(listOf("true:trigger-press", "false:escape-key"), log)
    assertEquals(true, onNodeWithText("Info", useUnmergedTree = true).prop(SemanticsProperties.Focused), "focus returned to the trigger")
}
```

## Pattern checks (`ui-sdk-testing`)

`testImplementation("com.mikepenz.uisdk:ui-sdk-testing:0.5.1")` (new in 0.3.0). For a component you defined with `PrimitiveBuilder`, call
`checkPattern(root, definition)`: every declared part is checked against its declaration (names, roles, focus, keys, presses, disabled), popups it
opens included ([create-component.md](create-component.md) section 5). `checkPattern(root, UiPattern.X)` checks a widget you built or styled: semantics, then real keys and clicks, one `AssertionError` with every problem. Patterns: `Listbox`, `Menu`, `Menubar`, `Tabs`, `RadioGroup`, `Toolbar`, `Tree`, `Dialog`, `AlertDialog`, `Disclosure`, `Accordion`, `Combobox`, `Slider`, `Switch`, `Checkbox`. Also `checkDirection { }` (arrows mirror right to left), `announcements()`, `onSlot`, `hasSlot`.

- Open menus, dialogs and popup lists first, under a `PopupHost`. It really presses things: harmless callbacks only.
- Widgets are found by semantics (`uiRole`, platform roles), so give parts a size and names, and check an enabled, editable instance.
- A pass says nothing about what a screen reader speaks, the reading order, the focus ring, contrast or target size.

<!-- snippet: sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsTestingKitTest.kt#testing-kit-pattern -->
```kotlin
@Test
fun settingsTabsFollowTheTabsPattern() = runComposeUiTest {
    setContent {
        AppRoot {
            Tabs<String>(Modifier.testTag("settings"), defaultValue = "account") {
                TabsList(Modifier.semantics { contentDescription = "Settings" }) {
                    Row {
                        TabsTab("account") { BasicText("Account") }
                        TabsTab("team") { BasicText("Team") }
                    }
                }
                TabsPanel("account") { BasicText("Account settings") }
                TabsPanel("team") { BasicText("Team settings") }
            }
        }
    }
    checkPattern(onNodeWithTag("settings"), UiPattern.Tabs)
}
```

## Gotchas

- `requestFocus()` is the semantics `RequestFocus` action: programmatic, so `focusVisible` stays `false` until a key press. A **disabled** node has no `RequestFocus` action; assert that instead of calling it.
- Non-tab-stop roving items are not focusable: focus the group's tab stop, then reach the others with arrows/Home/End. `assertNotFocused()` is true for nodes that cannot take focus at all.
- Space is `Key.Spacebar`. Type text with `performTextInput`, not key by key.
- Delayed dismissal: a `focus-out` close waits 8 frames; call `waitForIdle()` before asserting it. For hover delays and toast timers use `mainClock.autoAdvance = false`, `mainClock.advanceTimeBy(ms)`, then `autoAdvance = true`.
- `Button` and `AlertDialogClose.onAction` run suspend code: `waitForIdle()` after the press, then assert.
- Controller calls return `null` until the component attached: `waitForIdle()` before `controller.call { }`.
- Pure logic from `:ui-sdk-core` needs no Compose; inject `ManualScheduler` and `advanceBy(ms)` for timers.

## Accessibility audit

Run it on every screen you build: each interactive node needs a role and an accessible name.

```kotlin
@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.auditSemantics(): List<String> {
    val problems = mutableListOf<String>()
    fun texts(node: SemanticsNode): List<String> =
        node.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } + node.children.flatMap { texts(it) }
    fun walk(node: SemanticsNode) {
        val config = node.config
        val interactive = config.contains(SemanticsActions.OnClick) ||
            config.contains(SemanticsActions.SetText) ||
            config.contains(SemanticsProperties.ToggleableState)
        if (interactive) {
            val where = config.getOrNull(UiSlotKey) ?: "node ${node.id}"
            val named = config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() + texts(node)
            val hasRole = config.contains(SemanticsProperties.Role) || config.contains(SemanticsActions.SetText)
            if (!hasRole) problems += "$where: no role"
            if (named.all { it.isBlank() }) problems += "$where: no accessible name"
        }
        node.children.forEach { walk(it) }
    }
    walk(onRoot(useUnmergedTree = true).fetchSemanticsNode())
    return problems
}
```

Call `assertEquals(emptyList(), auditSemantics())` after composing the screen. It checks semantics, not contrast; Tab through the real UI once and confirm every control is reachable once and named.

## Break it on purpose

For each key behavior: comment out a call or flip a condition, run the tests, confirm one fails, restore the code, and report how many breaks your tests caught.
When adding tests to existing code, confirm they fail against a broken version.
