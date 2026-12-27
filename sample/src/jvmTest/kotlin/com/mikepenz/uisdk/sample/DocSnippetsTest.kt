package com.mikepenz.uisdk.sample

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.UiPartScope
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.components.root.UiSdkRoot
import com.mikepenz.uisdk.components.select.Select
import com.mikepenz.uisdk.components.switch.Switch
import com.mikepenz.uisdk.components.switch.SwitchReason
import com.mikepenz.uisdk.compose.change.ControllableState
import com.mikepenz.uisdk.compose.change.rememberControllable
import com.mikepenz.uisdk.compose.focus.RovingFocusHandle
import com.mikepenz.uisdk.compose.focus.rememberRovingFocus
import com.mikepenz.uisdk.compose.focus.rovingFocusGroup
import com.mikepenz.uisdk.compose.focus.rovingFocusItem
import com.mikepenz.uisdk.compose.interaction.interactionTracking
import com.mikepenz.uisdk.compose.interaction.press
import com.mikepenz.uisdk.compose.interaction.rememberInteractionState
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.platform.isApplePlatform
import com.mikepenz.uisdk.compose.platform.shortcut
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.focus.RovingOrientation
import com.mikepenz.uisdk.core.interaction.InteractionState
import com.mikepenz.uisdk.core.list.ListOption
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// ---------------------------------------------------------------------------------------------------------------
// Every Kotlin example of README.md and docs/AGENT-GUIDE.md lives here as a real composable, driven by real input in
// the tests below. When you change an example in the docs, change it here (and the other way round).
// ---------------------------------------------------------------------------------------------------------------

/** README "Quick start": the root. `ReadmeScreen` stands for the app's own content. */
@Composable
private fun App() {
    UiSdkRoot {
        ReadmeScreen()
    }
}

private var screenShortcutRuns = 0

/** The app content of the quick start: one `mod+k` shortcut host. */
@Composable
private fun ReadmeScreen() {
    Box(Modifier.testTag("screen").shortcut("mod+k") { screenShortcutRuns++ }.focusable().size(40.dp))
}

/** README "Switch (uncontrolled, then controlled)". */
@Composable
private fun SwitchSnippets() {
    // Uncontrolled (checked == null): the component owns the state, seeded from defaultChecked.
    Switch(
        Modifier.size(40.dp, 24.dp).testTag("uncontrolled"),
        defaultChecked = true,
        onCheckedChange = { checked, details -> println("$checked via ${details.reason} (${details.source})") },
    ) {
        SwitchThumb { state -> Box(Modifier.size(20.dp).background(if (state.checked) Color.Green else Color.Gray)) }
    }

    // Controlled (checked != null): you store the value; call details.cancel() to refuse a change.
    var on by remember { mutableStateOf(false) }
    Switch(Modifier.testTag("controlled"), checked = on, onCheckedChange = { c, _ -> on = c }) { Box(Modifier.size(24.dp)) }
}

/** README "Select (data-driven items, popup listbox)"; the list is allocated inline on purpose (no memoizing needed). */
@Composable
private fun SelectSnippet() {
    val fruit = listOf(ListOption("apple", "Apple"), ListOption("banana", "Banana", disabled = true), ListOption("cherry", "Cherry"))
    Select(
        items = fruit,
        onValueChange = { key, details -> println("$key ${details.reason}") }, // SelectReason.ItemPress, ListNavigation, ClearPress, ...
        onOpenChange = { open, details -> println("$open ${details.reason.id}") }, // PopupReason (e.g. trigger-press, escape-key)
    ) {
        SelectTrigger(Modifier.size(120.dp, 30.dp).testTag("select-trigger")) { SelectValue(placeholder = "Pick") }
        SelectContent {
            SelectList { option ->
                SelectItem(option.value, Modifier.size(100.dp, 24.dp).testTag("item-${option.value}")) { _ -> // receives OptionState(selected, highlighted, disabled)
                    SelectItemText()
                }
            }
            SelectEmpty { BasicText("none") }
        }
    }
}

/** AGENT-GUIDE 2d: the ReactionBar template (public APIs only). */
public enum class ReactionReason { Press, Imperative }

public data class ReactionState(val picked: Boolean, val disabled: Boolean, val interaction: InteractionState)

@UiPartScope // from com.mikepenz.uisdk.components.common
public class ReactionBarScope internal constructor(
    private val roving: RovingFocusHandle<String>,
    private val picked: ControllableState<List<String>, ReactionReason>,
) {
    @Composable
    public fun Reaction(key: String, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable (ReactionState) -> Unit) {
        val isPicked = key in picked.value
        val interaction = rememberInteractionState(disabled = !enabled, selected = isPicked)
        val press = { source: ChangeSource ->
            if (enabled) picked.change(if (isPicked) picked.value - key else picked.value + key, ReactionReason.Press, source)
        }
        Box(
            modifier
                .uiSlot("reaction-bar-item")
                .semantics { selected = isPicked }
                .interactionTracking(interaction, focusable = false) // the roving item below is the focus target
                // Tap, click, Enter, Space and the accessibility click, with role and disabled semantics.
                .press(disabled = !enabled, focusable = false) { press(it) }
                .rovingFocusItem(roving, key), // focusable only while it is the tab stop
        ) { content(ReactionState(isPicked, !enabled, interaction.value)) }
    }
}

@Composable
public fun ReactionBar(
    reactions: List<String>,
    modifier: Modifier = Modifier,
    value: List<String>? = null,
    defaultValue: List<String> = emptyList(),
    onValueChange: ((List<String>, ChangeDetails<ReactionReason>) -> Unit)? = null,
    content: @Composable ReactionBarScope.() -> Unit,
) {
    val picked = rememberControllable(value, defaultValue, onValueChange)
    val roving = rememberRovingFocus(reactions, orientation = RovingOrientation.Horizontal, loop = false)
    val scope = remember(roving, picked) { ReactionBarScope(roving, picked) }
    Row(modifier.uiSlot("reaction-bar").rovingFocusGroup(roving)) { scope.content() }
}

/** AGENT-GUIDE section 7 "Test recipe" is the test [spaceToggles] below; it uses the library's `Switch`. */
@OptIn(ExperimentalTestApi::class)
class DocSnippetsTest {
    private fun captured(block: () -> Unit): String {
        val original = System.out
        val buffer = ByteArrayOutputStream()
        System.setOut(PrintStream(buffer, true))
        try {
            block()
        } finally {
            System.setOut(original)
        }
        return buffer.toString()
    }

    private fun androidx.compose.ui.test.SemanticsNodeInteraction.toggle(): ToggleableState? =
        fetchSemanticsNode().config.getOrNull(SemanticsProperties.ToggleableState)

    @Test
    fun quickStartProvidersHostTheScreenAndModResolvesToThePlatformModifier() = runComposeUiTest {
        screenShortcutRuns = 0
        setContent { App() }
        waitForIdle()
        byTag("screen").requestFocus()
        waitForIdle()
        val apple = isApplePlatform(System.getProperty("os.name"))
        press(Key.K, ctrl = !apple, meta = apple)
        assertEquals(1, screenShortcutRuns, "mod+k is Meta on Apple platforms and Ctrl elsewhere, as UiSdkRoot detects")
        press(Key.K, ctrl = apple, meta = !apple)
        assertEquals(1, screenShortcutRuns, "the other modifier does not run it")
    }

    @Test
    fun readmeSwitchUncontrolledAndControlled() = runComposeUiTest {
        var out = ""
        setContent { SwitchSnippets() }
        waitForIdle()
        byTag("uncontrolled").requestFocus()
        assertEquals(ToggleableState.On, byTag("uncontrolled").toggle(), "defaultChecked = true")
        out += captured { press(Key.Enter) }
        assertEquals(ToggleableState.On, byTag("uncontrolled").toggle(), "Enter never toggles")
        out += captured { press(Key.Spacebar) }
        assertEquals(ToggleableState.Off, byTag("uncontrolled").toggle())
        assertTrue("false via Press (Keyboard)" in out, "the callback reported reason and source: '$out'")

        assertEquals(ToggleableState.Off, byTag("controlled").toggle())
        byTag("controlled").performClick()
        waitForIdle()
        assertEquals(ToggleableState.On, byTag("controlled").toggle(), "the controlled value echoes into the UI")
    }

    @Test
    fun readmeSelectOpensChoosesAndReports() = runComposeUiTest {
        setContent { PopupHost(Modifier.fillMaxSize()) { SelectSnippet() } }
        waitForIdle()
        val out = captured {
            byTag("select-trigger").requestFocus()
            waitForIdle()
            press(Key.DirectionDown) // opens
            assertTrue(byTag("item-apple").fetchSemanticsNode().config.contains(SemanticsProperties.Selected))
            press(Key.DirectionDown) // banana is disabled: the highlight skips it
            press(Key.Enter)
        }
        assertTrue("cherry ItemPress" in out, "choosing cherry reports ItemPress: '$out'")
        assertTrue(Regex("(?m)^true \\S+").containsMatchIn(out), "onOpenChange reported the opening with a reason id: '$out'")
        assertTrue(Regex("(?m)^false \\S+").containsMatchIn(out), "and the closing: '$out'")
    }

    @Test
    fun reactionBarTemplateRovesPicksAndEchoesControlledValue() = runComposeUiTest {
        val changes = mutableListOf<Triple<List<String>, ReactionReason, ChangeSource>>()
        var controlled by mutableStateOf<List<String>?>(emptyList())
        setContent {
            // The list is allocated inline on purpose: callers need not memoize it.
            ReactionBar(
                listOf("up", "heart", "laugh"),
                value = controlled,
                onValueChange = { v, d -> changes += Triple(v, d.reason, d.source) },
            ) {
                listOf("up", "heart", "laugh").forEach { r -> Reaction(r, Modifier.size(24.dp).testTag(r)) { s -> BasicText(if (s.picked) "$r!" else r) } }
            }
        }
        waitForIdle()
        byTag("up").requestFocus().assertIsFocused()
        byTag("up").performKeyInput { pressKey(Key.DirectionRight) }
        waitForIdle()
        byTag("heart").assertIsFocused()
        press(Key.Spacebar)
        assertEquals(listOf(Triple(listOf("heart"), ReactionReason.Press, ChangeSource.Keyboard)), changes)
        // Controlled without echo: nothing visible changed (no `picked` semantics).
        assertEquals(false, byTag("heart").fetchSemanticsNode().config.getOrNull(SemanticsProperties.Selected))
        controlled = listOf("heart")
        waitForIdle()
        assertEquals(true, byTag("heart").fetchSemanticsNode().config.getOrNull(SemanticsProperties.Selected))
        // Pointer works too and reports its own source.
        byTag("laugh").performClick()
        waitForIdle()
        assertEquals(ChangeSource.Mouse, changes.last().third)
        press(Key.DirectionRight)
        press(Key.DirectionRight)
        assertEquals(ReactionReason.Press, changes.last().second)
    }

    /** AGENT-GUIDE section 7: the recipe (the doc shows it as a test class `NameTest`; this is its body). */
    @Test
    fun spaceToggles() = runComposeUiTest { // androidx.compose.ui.test.v2.runComposeUiTest
        val calls = mutableListOf<Triple<Boolean, SwitchReason, ChangeSource>>()
        setContent {
            Switch(Modifier.testTag("switch"), onCheckedChange = { c, d -> calls += Triple(c, d.reason, d.source) }) { Box(Modifier.size(10.dp)) }
        }
        onNodeWithTag("switch", useUnmergedTree = true).requestFocus() // RequestFocus semantics action
        onNodeWithTag("switch", useUnmergedTree = true).performKeyInput { pressKey(Key.Spacebar) }
        assertEquals(listOf(Triple(true, SwitchReason.Press, ChangeSource.Keyboard)), calls)
    }
}
