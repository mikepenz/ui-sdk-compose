package com.mikepenz.uisdk.sample.docs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.LocalOwnerAnswerTimeout
import com.mikepenz.uisdk.components.common.UiSlotKey
import com.mikepenz.uisdk.components.input.Input
import com.mikepenz.uisdk.components.popover.Popover
import com.mikepenz.uisdk.components.root.UiSdkRoot
import com.mikepenz.uisdk.components.select.Select
import com.mikepenz.uisdk.components.switch.Switch
import com.mikepenz.uisdk.components.switch.SwitchReason
import com.mikepenz.uisdk.components.switch.SwitchState
import com.mikepenz.uisdk.components.switch.rememberSwitchController
import com.mikepenz.uisdk.components.toolbar.Toolbar
import com.mikepenz.uisdk.compose.focus.rememberRovingFocus
import com.mikepenz.uisdk.compose.focus.rovingFocusGroup
import com.mikepenz.uisdk.compose.focus.rovingFocusItem
import com.mikepenz.uisdk.compose.interaction.interactionTracking
import com.mikepenz.uisdk.compose.interaction.rememberInteractionState
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.list.rememberVirtualizer
import com.mikepenz.uisdk.compose.popup.PopupContent
import com.mikepenz.uisdk.compose.popup.popupTrigger
import com.mikepenz.uisdk.compose.popup.rememberPopup
import com.mikepenz.uisdk.compose.typeahead.rememberTypeahead
import com.mikepenz.uisdk.compose.typeahead.typeaheadTarget
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.focus.NavEvent
import com.mikepenz.uisdk.core.focus.NavKey
import com.mikepenz.uisdk.core.focus.RovingOrientation
import com.mikepenz.uisdk.core.focus.createRovingFocus
import com.mikepenz.uisdk.core.interaction.InteractionState
import com.mikepenz.uisdk.core.list.ListOption
import com.mikepenz.uisdk.core.popup.popoverPreset
import com.mikepenz.uisdk.core.position.Align
import com.mikepenz.uisdk.core.position.Side
import com.mikepenz.uisdk.sample.allTexts
import com.mikepenz.uisdk.sample.focusedNode
import com.mikepenz.uisdk.sample.press
import com.mikepenz.uisdk.sample.slotName
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.time.Duration

// ---------------------------------------------------------------------------------------------------------------
// Every Kotlin example of the guides under site/content/start and site/content/guides lives here between
// `// region <name>` and `// endregion <name>` markers; scripts/build-site.py pastes those lines into the pages.
// Each snippet has a test below that drives it with real input and asserts what the page claims.
// ---------------------------------------------------------------------------------------------------------------

// region root-providers
@Composable
fun AppRoot(content: @Composable () -> Unit) {
    UiSdkRoot {
        content()
    }
}
// endregion root-providers

// region first-switch
@Composable
fun NotificationsSwitch(onChange: (Boolean, SwitchReason) -> Unit = { _, _ -> }) {
    Switch(
        Modifier.size(44.dp, 24.dp),
        defaultChecked = true,
        onCheckedChange = { checked, details -> onChange(checked, details.reason) },
    ) {
        // The library draws nothing: give the root a size and draw the thumb yourself.
        SwitchThumb { state ->
            Box(Modifier.size(20.dp).background(if (state.checked) Color(0xFF2E7D32) else Color.Gray))
        }
    }
}
// endregion first-switch

// region first-select
@Composable
fun FruitSelect(onValueChange: (String?) -> Unit = {}) {
    val fruit = listOf(ListOption("apple", "Apple"), ListOption("banana", "Banana", disabled = true), ListOption("cherry", "Cherry"))
    Select(items = fruit, onValueChange = { key, _ -> onValueChange(key) }) {
        SelectTrigger(Modifier.size(140.dp, 32.dp)) { SelectValue(placeholder = "Pick a fruit") }
        SelectContent {
            SelectList { option ->
                SelectItem(option.value, Modifier.size(140.dp, 28.dp)) { SelectItemText() }
            }
            SelectEmpty { BasicText("No fruit") }
        }
    }
}
// endregion first-select

// region core-roving
/** Pure Kotlin, no Compose: the roving-focus rules of ui-sdk, driven by plain key events. */
fun rovingInCore(): List<String?> {
    val state = createRovingFocus(items = { listOf("a", "b", "c") }, orientation = RovingOrientation.Horizontal, loop = true)
    val visited = mutableListOf(state.tabStop())
    for (key in listOf(NavKey.ArrowRight, NavKey.ArrowRight, NavKey.ArrowRight, NavKey.End)) {
        state.keydown(NavEvent(key))
        visited += state.tabStop()
    }
    return visited
}
// endregion core-roving

// region styling-design-layer
/** Design tokens: the only place where colors and sizes live. */
object Tokens {
    val trackOff = Color(0xFFD4D4D4)
    val trackOn = Color(0xFF1B5E20)
    val thumb = Color.White
    val focusRing = Color(0xFF1565C0)
    val trackSize = DpSize(44.dp, 24.dp)
}

/** A style is plain data derived from the part state the SDK hands to `content`. */
data class SwitchStyle(val track: Color, val ring: Color?, val alpha: Float)

fun switchStyle(state: SwitchState): SwitchStyle = SwitchStyle(
    track = if (state.checked) Tokens.trackOn else Tokens.trackOff,
    ring = if (state.interaction.focusVisible) Tokens.focusRing else null, // keyboard focus only, never `focused`
    alpha = if (state.disabled) 0.4f else 1f,
)

/** The design system's switch: same parameters as the SDK's, all visuals added in `content`. */
@Composable
fun AppSwitch(
    modifier: Modifier = Modifier,
    checked: Boolean? = null,
    defaultChecked: Boolean = false,
    onCheckedChange: ((Boolean, ChangeDetails<SwitchReason>) -> Unit)? = null,
    disabled: Boolean = false,
) {
    Switch(
        modifier.size(Tokens.trackSize),
        checked = checked,
        defaultChecked = defaultChecked,
        onCheckedChange = onCheckedChange,
        disabled = disabled,
    ) { state ->
        val style = switchStyle(state)
        val shape = RoundedCornerShape(50)
        Box(
            Modifier
                .fillMaxSize()
                .alpha(style.alpha)
                .background(style.track, shape)
                .then(if (style.ring != null) Modifier.border(2.dp, style.ring, shape) else Modifier)
                .padding(2.dp),
        ) {
            SwitchThumb(Modifier.align(if (state.checked) Alignment.CenterEnd else Alignment.CenterStart)) {
                Box(Modifier.size(20.dp).background(Tokens.thumb, CircleShape))
            }
        }
    }
}
// endregion styling-design-layer

// region uncontrolled-switch
@Composable
fun UncontrolledSwitch(onChange: (Boolean, SwitchReason, ChangeSource) -> Unit) {
    Switch(
        Modifier.size(44.dp, 24.dp),
        defaultChecked = false, // seeds the state once; the component owns it afterwards
        onCheckedChange = { checked, details -> onChange(checked, details.reason, details.source) },
    ) { Box(Modifier.size(20.dp)) }
}
// endregion uncontrolled-switch

// region controlled-switch
@Composable
fun ControlledSwitch(allowed: Boolean) {
    var on by remember { mutableStateOf(false) }
    Switch(
        Modifier.size(44.dp, 24.dp),
        checked = on,
        onCheckedChange = { checked, _ ->
            // A controlled switch changes only when you pass the new value back: not applying it refuses it.
            if (allowed) on = checked
        },
    ) { Box(Modifier.size(20.dp)) }
}
// endregion controlled-switch

// region late-owner
@Composable
fun NameField(name: StateFlow<String>, onName: (String) -> Unit) {
    val value by name.collectAsState()
    // However long the flow takes, what is typed stays. To refuse, call details.cancel() or publish another value.
    CompositionLocalProvider(LocalOwnerAnswerTimeout provides Duration.INFINITE) {
        Input(Modifier.testTag("name").size(120.dp, 24.dp), value = value, onValueChange = { text, _ -> onName(text) })
    }
}
// endregion late-owner

// region cancel-uncontrolled
@Composable
fun ConfirmedSwitch(confirm: (Boolean) -> Boolean) {
    Switch(
        Modifier.size(44.dp, 24.dp),
        onCheckedChange = { checked, details ->
            if (!confirm(checked)) details.cancel() // the callback runs first; cancel() skips the write
        },
    ) { Box(Modifier.size(20.dp)) }
}
// endregion cancel-uncontrolled

// region switch-controller
@Composable
fun SwitchWithRemote(onChange: (Boolean, SwitchReason) -> Unit) {
    val controller = rememberSwitchController()
    Column {
        Switch(
            Modifier.size(44.dp, 24.dp),
            controller = controller,
            onCheckedChange = { checked, details -> onChange(checked, details.reason) },
        ) { Box(Modifier.size(20.dp)) }
        // Any code can drive the component through the controller; call() returns null until the Switch is composed.
        Box(Modifier.testTag("remote").size(60.dp, 24.dp).clickable { controller.call { api -> api.toggle() } })
    }
}
// endregion switch-controller

// region popover-basic
@Composable
fun SettingsPopover(log: (String) -> Unit = {}) {
    Popover(onOpenChange = { open, details -> log("$open:${details.reason.id}") }) {
        PopoverTrigger { Box(Modifier.size(90.dp, 32.dp)) }
        PopoverContent(Modifier.size(200.dp, 100.dp)) {
            Column {
                PopoverTitle(text = "Settings")
                Box(Modifier.size(40.dp, 24.dp).focusable())
                PopoverClose { Box(Modifier.size(60.dp, 28.dp)) }
            }
        }
    }
}
// endregion popover-basic

// region popover-placement
@Composable
fun SidePopover() {
    Popover {
        PopoverTrigger { Box(Modifier.size(90.dp, 32.dp)) }
        PopoverContent(Modifier.size(160.dp, 80.dp), side = Side.Right, align = Align.Start, sideOffset = 12.dp) {
            Box(Modifier.size(40.dp, 24.dp).focusable())
        }
    }
}
// endregion popover-placement

// region theme-above-host
val LocalAccent = compositionLocalOf { Color.Black }

/** Theme the app as usual; popup content also sees what you provide further down, around the popup itself. */
@Composable
fun ThemedRoot(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalAccent provides Color.Red) {
        AppRoot(content)
    }
}
// endregion theme-above-host

// region custom-popup
@Composable
fun HelpBubble(accent: Color, log: (String) -> Unit = {}, seen: (Color) -> Unit = {}) {
    val handle = rememberPopup(popoverPreset, onOpenChange = { open, details -> log("$open:${details.reason.id}") })
    Box(Modifier.size(90.dp, 32.dp).popupTrigger(handle)) // press, Enter and Space toggle it; carries the expanded semantics
    PopupContent(
        handle,
        Modifier.size(160.dp, 60.dp),
        side = Side.Bottom,
        // Content sees the locals of this call site; `providers` sets more on top, for the content only.
        providers = arrayOf(LocalAccent provides accent),
    ) {
        seen(LocalAccent.current)
        Box(Modifier.size(40.dp, 24.dp).focusable())
    }
}
// endregion custom-popup

// region lock-screen
@Composable
fun LockableApp(locked: Boolean, lockScreen: @Composable () -> Unit, app: @Composable () -> Unit) {
    PopupHost(Modifier.fillMaxSize(), suppressed = locked) {
        app()
        // Drawn in the page, above the app. The popups are out of its way; covering the page itself is up to you.
        if (locked) lockScreen()
    }
}
// endregion lock-screen

// region toolbar-roving
@Composable
fun EditorToolbar(onClick: (String) -> Unit) {
    Toolbar {
        listOf("Bold", "Italic", "Link").forEach { name ->
            ToolbarButton(onClick = { onClick(name) }, Modifier.size(60.dp, 28.dp)) { BasicText(name) }
        }
    }
}
// endregion toolbar-roving

// region lazy-roving
@Composable
fun FileList(files: List<String>) {
    val list = rememberLazyListState()
    val virtualizer = rememberVirtualizer(list)
    // Scrolls only as far as needed to show the row, without animation.
    val roving = rememberRovingFocus(files, reveal = { virtualizer.scrollToIndex(it) })
    LazyColumn(Modifier.size(160.dp, 100.dp).rovingFocusGroup(roving), state = list) {
        items(files, key = { it }) { file ->
            BasicText(file, Modifier.testTag(file).size(160.dp, 20.dp).rovingFocusItem(roving, file))
        }
    }
}
// endregion lazy-roving

// region typeahead-target
@Composable
fun FruitTypeahead(onMatch: (String) -> Unit) {
    val fruit = listOf("Apple", "Banana", "Cherry")
    val typeahead = rememberTypeahead()
    var current by remember { mutableIntStateOf(-1) }
    Box(
        Modifier
            .size(120.dp, 32.dp)
            .typeaheadTarget(typeahead, labels = fruit, currentIndex = current) { index ->
                current = index
                onMatch(fruit[index])
            }
            .focusable(),
    )
}
// endregion typeahead-target

// region focus-visible
@Composable
fun FocusRingButton(onPress: () -> Unit = {}) {
    val interaction = rememberInteractionState()
    Box(
        Modifier
            .size(80.dp, 32.dp)
            .interactionTracking(interaction) // also makes it focusable; needs an InputModalityProvider above for accuracy
            .then(if (interaction.focusVisible) Modifier.border(2.dp, Color(0xFF1565C0)) else Modifier)
            .pointerInput(Unit) { detectTapGestures { onPress() } },
    )
}
// endregion focus-visible

@OptIn(ExperimentalTestApi::class)
class SnippetsGuidesTest {
    // region test-helpers
    private fun hasSlot(name: String) = SemanticsMatcher.expectValue(UiSlotKey, name)

    private fun ComposeUiTest.slot(name: String): SemanticsNodeInteraction = onNode(hasSlot(name), useUnmergedTree = true)
    // endregion test-helpers

    private fun SemanticsNodeInteraction.toggle(): ToggleableState? =
        fetchSemanticsNode().config.getOrNull(SemanticsProperties.ToggleableState)

    private fun ComposeUiTest.slotCount(name: String): Int =
        onAllNodes(hasSlot(name), useUnmergedTree = true).fetchSemanticsNodes().size

    private fun assertNear(expected: Color, actual: Color, message: String = "") {
        val close = listOf(expected.red - actual.red, expected.green - actual.green, expected.blue - actual.blue).all { kotlin.math.abs(it) < 0.05f }
        assertTrue(close, "$message expected $expected but was $actual")
    }

    private fun ComposeUiTest.pixel(tag: String, fx: Float, fy: Float): Color {
        val image = onNodeWithTag(tag, useUnmergedTree = true).captureToImage().toPixelMap()
        return image[(image.width * fx).toInt().coerceIn(0, image.width - 1), (image.height * fy).toInt().coerceIn(0, image.height - 1)]
    }

    // region test-recipe-switch
    @Test
    fun spaceTogglesTheSwitchAndEnterDoesNot() = runComposeUiTest { // androidx.compose.ui.test.v2.runComposeUiTest
        val calls = mutableListOf<Triple<Boolean, SwitchReason, ChangeSource>>()
        setContent {
            AppRoot { UncontrolledSwitch { checked, reason, source -> calls += Triple(checked, reason, source) } }
        }
        slot("switch").requestFocus() // the RequestFocus semantics action: focus without a click
        press(Key.Enter)
        assertTrue(calls.isEmpty(), "Enter never toggles a switch")
        press(Key.Spacebar)
        assertEquals(listOf(Triple(true, SwitchReason.Press, ChangeSource.Keyboard)), calls)
        assertEquals(ToggleableState.On, slot("switch").toggle())
    }
    // endregion test-recipe-switch

    @Test
    fun rootProvidersHostPopupsAndTheFirstSwitchToggles() = runComposeUiTest {
        val calls = mutableListOf<Pair<Boolean, SwitchReason>>()
        setContent { AppRoot { NotificationsSwitch { c, r -> calls += c to r } } }
        waitForIdle()
        assertEquals(ToggleableState.On, slot("switch").toggle(), "defaultChecked = true")
        slot("switch").requestFocus()
        press(Key.Spacebar)
        assertEquals(ToggleableState.Off, slot("switch").toggle())
        assertEquals(listOf(false to SwitchReason.Press), calls)
        slot("switch").performClick()
        waitForIdle()
        assertEquals(ToggleableState.On, slot("switch").toggle())
    }

    @Test
    fun firstSelectOpensSkipsTheDisabledOptionAndReportsTheKey() = runComposeUiTest {
        val values = mutableListOf<String?>()
        setContent { AppRoot { FruitSelect { values += it } } }
        waitForIdle()
        assertEquals(0, slotCount("select-item"), "closed: no items composed")
        slot("select-trigger").requestFocus()
        press(Key.DirectionDown) // opens, highlights Apple
        assertEquals(3, slotCount("select-item"))
        press(Key.DirectionDown) // Banana is disabled: skipped
        press(Key.Enter)
        assertEquals(listOf<String?>("cherry"), values)
        assertEquals(0, slotCount("select-item"), "choosing closes a single select")
    }

    @Test
    fun coreRovingFocusMovesWithPlainKeyEvents() {
        assertEquals(listOf("a", "b", "c", "a", "c"), rovingInCore())
    }

    @Test
    fun designLayerStyleFollowsThePartState() {
        val off = switchStyle(SwitchState(false, false, false, false, false, InteractionState()))
        assertEquals(Tokens.trackOff, off.track)
        assertEquals(null, off.ring)
        val on = switchStyle(SwitchState(true, false, false, false, false, InteractionState(focused = true)))
        assertEquals(Tokens.trackOn, on.track)
        assertEquals(null, on.ring, "focused without focusVisible (pointer focus) draws no ring")
        val keyboard = switchStyle(SwitchState(true, true, false, false, false, InteractionState(focused = true, focusVisible = true)))
        assertEquals(Tokens.focusRing, keyboard.ring)
        assertEquals(0.4f, keyboard.alpha)
    }

    @Test
    fun designLayerSwitchPaintsTrackAndKeyboardFocusRing() = runComposeUiTest {
        setContent { AppRoot { Row { Box(Modifier.testTag("before").size(10.dp).focusable()); AppSwitch(Modifier.testTag("sw")) } } }
        waitForIdle()
        // Off: the thumb sits at the start, so the end of the track shows the "off" color.
        assertNear(Tokens.trackOff, pixel("sw", 0.85f, 0.5f), "track off")
        assertNotEquals(Tokens.focusRing, pixel("sw", 0.02f, 0.5f), "no ring before focus")
        onNodeWithTag("before").requestFocus()
        press(Key.Tab) // keyboard focus: focusVisible is true, so the ring is drawn on the edge
        assertNear(Tokens.focusRing, pixel("sw", 0.03f, 0.5f), "ring")
        press(Key.Spacebar)
        assertNear(Tokens.trackOn, pixel("sw", 0.12f, 0.5f), "on: the thumb moved to the end, the start shows the on color")
        assertEquals(ToggleableState.On, slot("switch").toggle())
    }

    @Test
    fun designLayerSwitchDrawsNoRingAfterAMouseClick() = runComposeUiTest {
        setContent { AppRoot { AppSwitch(Modifier.testTag("sw")) } }
        waitForIdle()
        onNodeWithTag("sw", useUnmergedTree = true).performMouseInput { click() }
        waitForIdle()
        assertEquals(ToggleableState.On, slot("switch").toggle())
        assertNotEquals(Tokens.focusRing, pixel("sw", 0.01f, 0.5f), "pointer focus is not focus-visible")
    }

    @Test
    fun uncontrolledReportsReasonAndSource() = runComposeUiTest {
        val calls = mutableListOf<Triple<Boolean, SwitchReason, ChangeSource>>()
        setContent { AppRoot { UncontrolledSwitch { c, r, s -> calls += Triple(c, r, s) } } }
        slot("switch").performClick()
        waitForIdle()
        assertEquals(listOf(Triple(true, SwitchReason.Press, ChangeSource.Mouse)), calls)
    }

    @Test
    fun aFieldOverAFlowKeepsWhatIsTypedWhileTheFlowLags() = runComposeUiTest {
        val name = MutableStateFlow("")
        val asked = mutableListOf<String>()
        setContent { AppRoot { NameField(name) { asked += it } } }
        onNodeWithTag("name").performTextInput("Ad")
        mainClock.advanceTimeBy(5_000)
        onNodeWithTag("name").performTextInput("a")
        waitForIdle()
        assertEquals("Ada", onNodeWithTag("name").fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
        name.value = asked.last()
        waitForIdle()
        assertEquals("Ada", onNodeWithTag("name").fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
    }

    @Test
    fun controlledSwitchOnlyChangesWhenTheOwnerAppliesTheValue() = runComposeUiTest {
        var allowed by mutableStateOf(false)
        setContent { AppRoot { ControlledSwitch(allowed) } }
        slot("switch").performClick()
        waitForIdle()
        assertEquals(ToggleableState.Off, slot("switch").toggle(), "the owner did not apply the value, so nothing changed")
        allowed = true
        waitForIdle()
        slot("switch").performClick()
        waitForIdle()
        assertEquals(ToggleableState.On, slot("switch").toggle(), "the owner applied it")
    }

    @Test
    fun cancelRefusesAnUncontrolledChange() = runComposeUiTest {
        var accept = false
        val asked = mutableListOf<Boolean>()
        setContent { AppRoot { ConfirmedSwitch { v -> asked += v; accept } } }
        slot("switch").performClick()
        waitForIdle()
        assertEquals(ToggleableState.Off, slot("switch").toggle(), "cancel() skipped the write")
        accept = true
        slot("switch").performClick()
        waitForIdle()
        assertEquals(ToggleableState.On, slot("switch").toggle())
        assertEquals(listOf(true, true), asked, "the callback ran before each write attempt")
    }

    @Test
    fun controllerDrivesTheSwitchWithTheImperativeReason() = runComposeUiTest {
        val calls = mutableListOf<Pair<Boolean, SwitchReason>>()
        setContent { AppRoot { SwitchWithRemote { c, r -> calls += c to r } } }
        waitForIdle()
        onNodeWithTag("remote", useUnmergedTree = true).performClick()
        waitForIdle()
        assertEquals(ToggleableState.On, slot("switch").toggle())
        assertEquals(listOf(true to SwitchReason.Imperative), calls)
    }

    private fun ComposeUiTest.popoverScene(log: MutableList<String>) {
        setContent {
            AppRoot {
                Row {
                    SettingsPopover { log += it }
                    Box(Modifier.testTag("outside").padding(start = 400.dp).size(60.dp))
                }
            }
        }
        waitForIdle()
    }

    // region test-recipe-popup
    @Test
    fun aLockedAppHidesItsPopupsAndShowsThemAgain() = runComposeUiTest {
        var locked by mutableStateOf(false)
        setContent {
            LockableApp(locked, lockScreen = { Box(Modifier.testTag("lock").size(20.dp)) }) {
                Popover {
                    PopoverTrigger { Box(Modifier.size(90.dp, 32.dp)) }
                    PopoverContent(Modifier.size(200.dp, 100.dp)) { BasicText("Account 1234") }
                }
            }
        }
        slot("popover-trigger").performClick()
        waitForIdle()
        assertEquals(1, slotCount("popover-content"))

        locked = true
        waitForIdle()
        onAllNodes(hasText("Account 1234")).assertCountEquals(0)
        onNodeWithTag("lock").assertExists()

        locked = false
        waitForIdle()
        onNode(hasText("Account 1234")).assertExists()
    }

    @Test
    fun popoverOpensEscapeClosesAndFocusReturnsToTheTrigger() = runComposeUiTest {
        val log = mutableListOf<String>()
        popoverScene(log)
        assertEquals(0, slotCount("popover-content"))
        slot("popover-trigger").performClick()
        waitForIdle()
        assertEquals(1, slotCount("popover-content"))
        press(Key.Escape)
        assertEquals(0, slotCount("popover-content"))
        assertEquals(listOf("true:trigger-press", "false:escape-key"), log)
        assertEquals("popover-trigger", focusedNode()?.slotName(), "focus is back on the trigger")
    }
    // endregion test-recipe-popup

    @Test
    fun popoverClosesOnOutsidePressAndOnClosePart() = runComposeUiTest {
        val log = mutableListOf<String>()
        popoverScene(log)
        slot("popover-trigger").performClick()
        waitForIdle()
        onNodeWithTag("outside", useUnmergedTree = true).performMouseInput { click() }
        waitForIdle()
        assertEquals(0, slotCount("popover-content"))
        slot("popover-trigger").performClick()
        waitForIdle()
        slot("popover-close").performClick()
        waitForIdle()
        assertEquals(listOf("true:trigger-press", "false:outside-press", "true:trigger-press", "false:close-press"), log)
    }

    @Test
    fun popoverContentIsPlacedOnTheRequestedSide() = runComposeUiTest {
        setContent { AppRoot { Box(Modifier.padding(40.dp)) { SidePopover() } } }
        waitForIdle()
        slot("popover-trigger").performClick()
        waitForIdle()
        val trigger = slot("popover-trigger").fetchSemanticsNode().boundsInRoot
        val content = slot("popover-content").fetchSemanticsNode().boundsInRoot
        assertTrue(content.left >= trigger.right + 11f, "right side, offset 12dp (density 1): $trigger vs $content")
        assertEquals(trigger.top, content.top, 1f, "Align.Start lines the top edges up")
    }

    @Test
    fun popupContentSeesTheLocalsOfItsCallSite() = runComposeUiTest {
        val seen = mutableListOf<Color>()
        setContent {
            ThemedRoot {
                CompositionLocalProvider(LocalAccent provides Color.Blue) { // between the host and the popup
                    Popover {
                        PopoverTrigger { Box(Modifier.size(90.dp, 32.dp)) }
                        PopoverContent(Modifier.size(100.dp, 50.dp)) {
                            seen += LocalAccent.current
                            Box(Modifier.size(20.dp).focusable())
                        }
                    }
                }
            }
        }
        waitForIdle()
        slot("popover-trigger").performClick()
        waitForIdle()
        assertTrue(seen.isNotEmpty())
        assertTrue(seen.all { it == Color.Blue }, "the popup sees the locals around it, not only the host's: $seen")
    }

    @Test
    fun customPopupReprovidesLocalsAndClosesWithEscape() = runComposeUiTest {
        val log = mutableListOf<String>()
        val seen = mutableListOf<Color>()
        setContent { AppRoot { HelpBubble(Color.Green, { log += it }, { seen += it }) } }
        waitForIdle()
        assertTrue(seen.isEmpty(), "closed: content is not composed")
        press(Key.Tab) // keyboard focus on the trigger
        press(Key.Enter) // Enter toggles it, like a click
        assertTrue(seen.isNotEmpty() && seen.all { it == Color.Green }, "providers = ... set the local for the content: $seen")
        press(Key.Escape)
        assertEquals(listOf("true:trigger-press", "false:escape-key"), log)
    }

    @Test
    fun toolbarIsOneTabStopAndArrowsMoveFocus() = runComposeUiTest {
        val clicks = mutableListOf<String>()
        setContent { AppRoot { Row { Box(Modifier.testTag("before").size(20.dp).focusable()); EditorToolbar { clicks += it } } } }
        waitForIdle()
        onNodeWithTag("before").requestFocus()
        press(Key.Tab) // enters the toolbar on its single tab stop: the first button
        assertEquals(listOf("Bold"), focusedNode()?.allTexts())
        press(Key.DirectionRight)
        assertEquals(listOf("Italic"), focusedNode()?.allTexts())
        press(Key.MoveEnd)
        assertEquals(listOf("Link"), focusedNode()?.allTexts())
        press(Key.DirectionRight) // loop = true by default
        assertEquals(listOf("Bold"), focusedNode()?.allTexts())
        press(Key.Enter)
        assertEquals(listOf("Bold"), clicks)
        press(Key.Tab) // one Tab stop: Tab leaves the toolbar instead of visiting every button
        assertTrue(focusedNode()?.slotName() != "toolbar-button", "Tab left the toolbar")
    }

    @Test
    fun tabEntersALazyListWhoseStopScrolledAway() = runComposeUiTest {
        val files = List(50) { "file $it" }
        setContent { AppRoot { Column { FileList(files); Box(Modifier.testTag("after").size(20.dp).focusable()) } } }
        onNodeWithTag("file 0").requestFocus()
        press(Key.Tab)
        onNodeWithTag("after").assertIsFocused()
        onNode(hasScrollToIndexAction()).performScrollToIndex(30)
        onNodeWithTag("file 0").assertDoesNotExist()
        press(Key.Tab, shift = true)
        onNodeWithTag("file 0").assertIsFocused()
    }

    @Test
    fun typeaheadSelectsTheNextMatchingLabel() = runComposeUiTest {
        val matches = mutableListOf<String>()
        setContent { AppRoot { FruitTypeahead { matches += it } } }
        waitForIdle()
        press(Key.Tab)
        press(Key.C)
        assertEquals(listOf("Cherry"), matches)
        // Letters typed within the delay build one query ("ba"); wait so the buffer from "c" is gone.
        Thread.sleep(700)
        press(Key.B)
        press(Key.A)
        assertEquals("Banana", matches.last())
    }

    @Test
    fun focusVisibleIsTrueForKeyboardFocusAndFalseForPointerFocus() = runComposeUiTest {
        setContent { AppRoot { Row { Box(Modifier.testTag("before").size(10.dp).focusable()); Box(Modifier.testTag("host")) { FocusRingButton() } } } }
        waitForIdle()
        val ring = Color(0xFF1565C0)
        onNodeWithTag("before").requestFocus()
        press(Key.Tab)
        assertEquals(ring, pixel("host", 0.01f, 0.5f), "keyboard focus draws the ring")
    }

    @Test
    fun focusVisibleIsFalseForPointerFocus() = runComposeUiTest {
        var presses = 0
        setContent { AppRoot { Box(Modifier.testTag("host")) { FocusRingButton { presses++ } } } }
        waitForIdle()
        onNodeWithTag("host", useUnmergedTree = true).performMouseInput { click() }
        waitForIdle()
        assertEquals(1, presses)
        assertNotEquals(Color(0xFF1565C0), pixel("host", 0.01f, 0.5f), "a click focuses it but is not focus-visible")
    }
}
