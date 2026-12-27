package com.mikepenz.uisdk.sample.docs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.withKeysDown
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.alertdialog.AlertDialog
import com.mikepenz.uisdk.components.alertdialog.CONFIRM_VALUE
import com.mikepenz.uisdk.components.button.Button
import com.mikepenz.uisdk.components.common.UiPartScope
import com.mikepenz.uisdk.components.common.UiSlotKey
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.components.field.Field
import com.mikepenz.uisdk.components.input.Input
import com.mikepenz.uisdk.components.menu.Menu
import com.mikepenz.uisdk.components.root.UiSdkRoot
import com.mikepenz.uisdk.components.select.Select
import com.mikepenz.uisdk.components.switch.Switch
import com.mikepenz.uisdk.components.switch.SwitchReason
import com.mikepenz.uisdk.components.switch.rememberSwitchController
import com.mikepenz.uisdk.components.tabs.Tabs
import com.mikepenz.uisdk.components.toast.ToastRegion
import com.mikepenz.uisdk.components.toast.Toaster
import com.mikepenz.uisdk.compose.change.ControllableState
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.compose.change.rememberControllable
import com.mikepenz.uisdk.compose.focus.RovingFocusHandle
import com.mikepenz.uisdk.compose.focus.rememberRovingFocus
import com.mikepenz.uisdk.compose.focus.rovingFocusGroup
import com.mikepenz.uisdk.compose.focus.rovingFocusItem
import com.mikepenz.uisdk.compose.interaction.interactionTracking
import com.mikepenz.uisdk.compose.interaction.rememberInteractionState
import com.mikepenz.uisdk.compose.keys.isKeyDown
import com.mikepenz.uisdk.compose.list.optionList
import com.mikepenz.uisdk.compose.list.optionListItem
import com.mikepenz.uisdk.compose.list.optionListItems
import com.mikepenz.uisdk.compose.list.rememberOptionList
import com.mikepenz.uisdk.compose.popup.PopupContent
import com.mikepenz.uisdk.compose.popup.popupTrigger
import com.mikepenz.uisdk.compose.popup.rememberPopup
import com.mikepenz.uisdk.compose.selection.rememberSelection
import com.mikepenz.uisdk.compose.semantics.UiRole
import com.mikepenz.uisdk.compose.semantics.uiRole
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.focus.RovingOrientation
import com.mikepenz.uisdk.core.interaction.InteractionState
import com.mikepenz.uisdk.core.list.ListOption
import com.mikepenz.uisdk.core.popup.popoverPreset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// ---------------------------------------------------------------------------------------------------------------
// Every Kotlin snippet of AGENTS.md, skills/ui-sdk-compose/** and site/content/agents/** lives here as a real
// composable inside a `// region` block and is driven by real input in a test below. Edit the snippet here first, then
// copy it verbatim into the markdown (the region markers are not part of the snippet).
// ---------------------------------------------------------------------------------------------------------------

// region test-helpers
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
// endregion test-helpers

// region root-providers
@Composable
fun UiRoot(content: @Composable () -> Unit) {
    UiSdkRoot { content() }
}
// endregion root-providers

// region settings-form
@Composable
fun SettingsForm(onDeleteAccount: () -> Unit) {
    var density by remember { mutableStateOf("comfortable") }
    var notifications by remember { mutableStateOf(true) }
    val densities = listOf(ListOption("compact", "Compact"), ListOption("comfortable", "Comfortable"))
    Column(Modifier.width(240.dp)) {
        Field {
            Column {
                FieldLabel(text = "Density")
                Select(
                    items = densities,
                    value = Controlled(density),
                    onValueChange = { key, _ -> key?.let { density = it } },
                ) {
                    SelectTrigger(Modifier.size(160.dp, 32.dp)) { SelectValue() }
                    SelectContent {
                        SelectList { option ->
                            SelectItem(option.value, Modifier.size(160.dp, 28.dp)) { SelectItemText() }
                        }
                    }
                }
            }
        }
        Field {
            Row {
                FieldLabel(text = "Notifications")
                Switch(checked = notifications, onCheckedChange = { on, _ -> notifications = on }) {
                    SwitchThumb { state -> Box(Modifier.size(if (state.checked) 24.dp else 12.dp, 12.dp)) }
                }
            }
        }
        AlertDialog {
            AlertDialogTrigger { BasicText("Delete account") }
            AlertDialogBackdrop(Modifier.fillMaxSize())
            AlertDialogContent {
                Column {
                    AlertDialogTitle(text = "Delete account?")
                    AlertDialogDescription(text = "This cannot be undone.")
                    AlertDialogClose { BasicText("Cancel") }
                    AlertDialogClose(value = CONFIRM_VALUE, onAction = { onDeleteAccount() }) { BasicText("Delete") }
                }
            }
        }
    }
}
// endregion settings-form

// region row-menu
@Composable
fun RowMenu(actions: List<Pair<String, String>>, onAction: (String) -> Unit) {
    Menu(onAction = { value, _ -> onAction(value) }) {
        MenuTrigger { BasicText("Actions") }
        MenuContent {
            actions.forEach { (value, label) ->
                MenuItem(value, label = label) { BasicText(label) }
            }
        }
    }
}
// endregion row-menu

// region tabs
@Composable
fun AccountTabs() {
    Tabs(defaultValue = "profile") {
        TabsList {
            Row {
                TabsTab("profile") { BasicText("Profile") }
                TabsTab("billing") { BasicText("Billing") }
            }
        }
        TabsPanel("profile") { BasicText("Profile panel") }
        TabsPanel("billing") { BasicText("Billing panel") }
    }
}
// endregion tabs

// region option-list
@Composable
fun ProduceList(onChange: (List<String>) -> Unit) {
    val fruit = listOf(ListOption("apple", "Apple"), ListOption("banana", "Banana"), ListOption("cherry", "Cherry"))
    val selection = rememberSelection(
        fruit.map { it.value },
        multiple = true,
        toggleOnPress = true,
        onValueChange = { keys, _ -> onChange(keys) },
    )
    val list = rememberOptionList(fruit, selection = selection)
    LazyColumn(Modifier.heightIn(max = 240.dp).optionList(list), list.listState) {
        optionListItems(list) { option ->
            BasicText(
                if (list.isSelected(option.value)) "[x] ${option.label}" else "[ ] ${option.label}",
                Modifier.testTag(option.value).optionListItem(list, option.value),
            )
        }
    }
}
// endregion option-list

// region text-field
@Composable
fun DisplayNameField(name: String, onNameChange: (String) -> Unit) {
    Field(invalid = if (name.isBlank()) true else null) {
        Column {
            FieldLabel(text = "Display name")
            Input(Modifier.size(200.dp, 28.dp), value = name, onValueChange = { text, _ -> onNameChange(text) }, required = true)
            FieldError(message = "Name is required") { BasicText("Name is required") }
        }
    }
}
// endregion text-field

// region save-button
@Composable
fun SaveAction(save: suspend () -> Unit) {
    val toaster = remember { Toaster() }
    Button(onClick = {
        save()
        toaster.success("Saved")
    }) { state -> BasicText(if (state.pending) "Saving" else "Save") }
    ToastRegion(toaster) { item, _ ->
        Toast(item) {
            ToastTitle { BasicText(it.text) }
            ToastClose { BasicText("Dismiss") }
        }
    }
}
// endregion save-button

// region switch-controller
@Composable
fun ResettableSwitch() {
    val controller = rememberSwitchController()
    Switch(controller = controller) { Box(Modifier.size(24.dp)) }
    Button(onClick = { controller.call { api -> api.setChecked(false) } }) { BasicText("Reset") }
}
// endregion switch-controller

// region chip-picker
enum class ChipReason { Press, Imperative }

data class ChipState(val picked: Boolean, val disabled: Boolean, val interaction: InteractionState)

@UiPartScope
class ChipPickerScope internal constructor(
    private val roving: RovingFocusHandle<String>,
    private val picked: ControllableState<List<String>, ChipReason>,
) {
    @Composable
    fun Chip(key: String, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable (ChipState) -> Unit) {
        val isPicked = key in picked.value
        val interaction = rememberInteractionState(disabled = !enabled, selected = isPicked)
        val press = { source: ChangeSource ->
            if (enabled) picked.change(if (isPicked) picked.value - key else picked.value + key, ChipReason.Press, source)
        }
        Box(
            modifier
                .uiSlot("chip-picker-chip")
                .semantics { role = Role.Button; selected = isPicked; if (!enabled) disabled() }
                .interactionTracking(interaction, focusable = false) // the roving item below is the focus target
                .onPreviewKeyEvent { e ->
                    val hit = enabled && e.isKeyDown && (e.key == Key.Enter || e.key == Key.Spacebar)
                    if (hit) press(ChangeSource.Keyboard)
                    hit // consume the handled key
                }
                .pointerInput(enabled) { detectTapGestures { press(ChangeSource.Mouse) } }
                .rovingFocusItem(roving, key), // focusable only while it is the tab stop
        ) { content(ChipState(isPicked, !enabled, interaction.value)) }
    }
}

@Composable
fun ChipPicker(
    chips: List<String>,
    modifier: Modifier = Modifier,
    value: List<String>? = null,
    defaultValue: List<String> = emptyList(),
    onValueChange: ((List<String>, ChangeDetails<ChipReason>) -> Unit)? = null,
    content: @Composable ChipPickerScope.() -> Unit,
) {
    val picked = rememberControllable(value, defaultValue, onValueChange)
    val roving = rememberRovingFocus(chips, orientation = RovingOrientation.Horizontal, loop = false)
    val scope = remember(roving, picked) { ChipPickerScope(roving, picked) }
    Row(modifier.uiSlot("chip-picker").rovingFocusGroup(roving)) { scope.content() }
}
// endregion chip-picker

// region styled-switch
fun pillTrackColor(checked: Boolean, interaction: InteractionState): Color = when {
    interaction.disabled -> Color(0xFFDDDDDD)
    interaction.pressed -> if (checked) Color(0xFF1E40AF) else Color(0xFF6B7280)
    interaction.hovered -> if (checked) Color(0xFF2563EB) else Color(0xFF9CA3AF)
    else -> if (checked) Color(0xFF3B82F6) else Color(0xFFD1D5DB)
}

@Composable
fun PillSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    Switch(modifier, checked = checked, onCheckedChange = { value, _ -> onCheckedChange(value) }) { state ->
        val shape = RoundedCornerShape(11.dp)
        Box(
            Modifier
                .size(40.dp, 22.dp)
                .background(pillTrackColor(state.checked, state.interaction), shape)
                .then(if (state.interaction.focusVisible) Modifier.border(2.dp, Color(0xFF111827), shape) else Modifier),
        ) {
            SwitchThumb(Modifier.offset(x = if (state.checked) 20.dp else 2.dp, y = 2.dp)) {
                Box(Modifier.size(18.dp).background(Color.White, CircleShape))
            }
        }
    }
}
// endregion styled-switch

// region info-popover
@Composable
fun InfoBubble(log: (String) -> Unit) {
    val handle = rememberPopup(popoverPreset, onOpenChange = { open, details -> log("$open:${details.reason.id}") })
    BasicText("Info", Modifier.popupTrigger(handle, key = "info"))
    PopupContent(handle) { BasicText("Details") }
}
// endregion info-popover

// region star-score
enum class ScoreReason { ItemPress, ListNavigation }

data class StarState(val star: Int, val selected: Boolean, val disabled: Boolean, val interaction: InteractionState)

@Composable
fun StarScore(
    modifier: Modifier = Modifier,
    max: Int = 5,
    value: Int? = null,
    defaultValue: Int = 0,
    onValueChange: ((Int, ChangeDetails<ScoreReason>) -> Unit)? = null,
    disabled: Boolean = false,
    content: @Composable (StarState) -> Unit,
) {
    val score = rememberControllable(value, defaultValue, onValueChange)
    val stars = (1..max).toList()
    val off by rememberUpdatedState(disabled)
    val roving = rememberRovingFocus(
        stars,
        orientation = RovingOrientation.Horizontal,
        focusable = { !off }, // `disabled` would still let arrows reach the items
        remember = false,
        preferred = score.value.takeIf { it > 0 }, // Tab enters on the chosen star
        onMove = { move -> if (!off) score.change(move.key, ScoreReason.ListNavigation, ChangeSource.Keyboard) },
    )
    Row(modifier.uiSlot("star-score").uiRole(UiRole.RadioGroup, disabled = disabled).rovingFocusGroup(roving)) {
        stars.forEach { star ->
            val chosen = star == score.value
            val interaction = rememberInteractionState(disabled = disabled, selected = chosen)
            val press = { source: ChangeSource -> if (!off) score.change(star, ScoreReason.ItemPress, source) }
            Box(
                Modifier
                    .uiSlot("star-score-star")
                    .semantics { role = Role.RadioButton; selected = chosen; if (disabled) disabled() }
                    .interactionTracking(interaction, focusable = false)
                    .onPreviewKeyEvent { e ->
                        val hit = !off && e.isKeyDown && (e.key == Key.Enter || e.key == Key.Spacebar)
                        if (hit) press(ChangeSource.Keyboard)
                        hit
                    }
                    .pointerInput(star) { detectTapGestures { press(ChangeSource.Mouse) } }
                    .rovingFocusItem(roving, star),
            ) { content(StarState(star, chosen, disabled, interaction.value)) }
        }
    }
}
// endregion star-score

// region a11y-audit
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
// endregion a11y-audit

@OptIn(ExperimentalTestApi::class)
class SnippetsAgentsTest {
    private fun SemanticsNodeInteraction.toggle(): ToggleableState? = prop(SemanticsProperties.ToggleableState)

    @Test
    fun settingsFormSelectSwitchAndConfirmDialog() = runComposeUiTest {
        var deleted = 0
        setContent { UiRoot { SettingsForm { deleted++ } } }
        waitForIdle()
        // Select: focus the trigger, open with ArrowDown, choose the other option with the keyboard.
        slot("select-trigger").requestFocus()
        press(Key.DirectionDown)
        assertEquals(1, slotCount("select-content"))
        press(Key.DirectionUp)
        press(Key.Enter)
        assertEquals(0, slotCount("select-content"))
        onNodeWithText("Compact", useUnmergedTree = true).assertExists()
        // Switch: named by its label, Space toggles, Enter does not.
        slot("switch").requestFocus()
        assertEquals(listOf("Notifications"), slot("switch").fetchSemanticsNode().config.getOrNull(SemanticsProperties.ContentDescription))
        press(Key.Enter)
        assertEquals(ToggleableState.On, slot("switch").toggle())
        press(Key.Spacebar)
        assertEquals(ToggleableState.Off, slot("switch").toggle())
        // Confirm dialog: Cancel is focused first and changes nothing; the second Close runs the action and closes.
        slot("alert-dialog-trigger").requestFocus()
        press(Key.Enter)
        assertEquals(1, slotCount("alert-dialog-content"))
        press(Key.Escape)
        assertEquals(0, slotCount("alert-dialog-content"))
        assertEquals(0, deleted)
        press(Key.Enter)
        press(Key.Tab)
        press(Key.Enter)
        assertEquals(1, deleted)
        assertEquals(0, slotCount("alert-dialog-content"))
    }

    @Test
    fun rowMenuOpensWithEnterChoosesWithArrowsAndReturnsFocus() = runComposeUiTest {
        val chosen = mutableListOf<String>()
        setContent { UiRoot { RowMenu(listOf("open" to "Open", "rename" to "Rename", "delete" to "Delete")) { chosen += it } } }
        waitForIdle()
        slot("menu-trigger").requestFocus()
        press(Key.Enter)
        assertEquals(1, slotCount("menu-content"))
        press(Key.DirectionDown)
        press(Key.Enter)
        assertEquals(listOf("rename"), chosen)
        assertEquals(0, slotCount("menu-content"), "choosing an item closes the menu")
        assertEquals(true, slot("menu-trigger").prop(SemanticsProperties.Focused), "focus is back on the trigger")
    }

    @Test
    fun tabsArrowSelectsAndSwapsThePanel() = runComposeUiTest {
        setContent { UiRoot { AccountTabs() } }
        waitForIdle()
        onNodeWithText("Profile panel", useUnmergedTree = true).assertExists()
        slot("tabs-tab", 0).requestFocus()
        press(Key.DirectionRight)
        onNodeWithText("Billing panel", useUnmergedTree = true).assertExists()
        assertEquals(0, onAllNodesWithText("Profile panel", useUnmergedTree = true).fetchSemanticsNodes().size)
        assertEquals(true, slot("tabs-tab", 1).prop(SemanticsProperties.Selected))
    }

    @Test
    fun optionListTogglesWithSpaceAndMovesWithArrows() = runComposeUiTest {
        val changes = mutableListOf<List<String>>()
        setContent { UiRoot { ProduceList { changes += it } } }
        waitForIdle()
        onNodeWithTag("apple").requestFocus()
        press(Key.Spacebar)
        press(Key.DirectionDown)
        press(Key.DirectionDown)
        press(Key.Spacebar)
        assertEquals(listOf(listOf("apple"), listOf("apple", "cherry")), changes)
        onNodeWithText("[x] Cherry", useUnmergedTree = true).assertExists()
    }

    @Test
    fun textFieldShowsTheErrorOnlyWhileInvalid() = runComposeUiTest {
        var name by mutableStateOf("")
        setContent { UiRoot { DisplayNameField(name) { name = it } } }
        waitForIdle()
        onNodeWithText("Name is required", useUnmergedTree = true).assertExists()
        slot("input").requestFocus()
        slot("input").performTextInput("Ada")
        waitForIdle()
        assertEquals("Ada", name)
        assertEquals(0, onAllNodesWithText("Name is required", useUnmergedTree = true).fetchSemanticsNodes().size)
    }

    @Test
    fun saveButtonRunsTheSuspendActionAndShowsAToast() = runComposeUiTest {
        var saved = 0
        setContent { UiRoot { SaveAction { saved++ } } }
        waitForIdle()
        slot("button").requestFocus()
        press(Key.Enter)
        assertEquals(1, saved)
        assertEquals(1, slotCount("toast-title"))
    }

    @Test
    fun controllerTogglesTheSwitchFromOutside() = runComposeUiTest {
        setContent { UiRoot { ResettableSwitch() } }
        waitForIdle()
        slot("switch").requestFocus()
        press(Key.Spacebar)
        assertEquals(ToggleableState.On, slot("switch").toggle())
        slot("button").requestFocus()
        press(Key.Enter)
        assertEquals(ToggleableState.Off, slot("switch").toggle())
    }

    @Test
    fun chipPickerRovesPicksEchoesAndReportsReasonAndSource() = runComposeUiTest {
        val changes = mutableListOf<Triple<List<String>, ChipReason, ChangeSource>>()
        var controlled by mutableStateOf<List<String>?>(emptyList())
        setContent {
            UiRoot {
                ChipPicker(
                    listOf("kotlin", "compose", "wasm"),
                    value = controlled,
                    onValueChange = { v, d -> changes += Triple(v, d.reason, d.source) },
                ) {
                    listOf("kotlin", "compose", "wasm").forEach { c -> Chip(c, Modifier.testTag(c)) { s -> BasicText(if (s.picked) "$c!" else c) } }
                }
            }
        }
        waitForIdle()
        onNodeWithTag("kotlin", useUnmergedTree = true).requestFocus()
        press(Key.DirectionRight)
        assertEquals(true, onNodeWithTag("compose", useUnmergedTree = true).prop(SemanticsProperties.Focused))
        press(Key.Spacebar)
        assertEquals(listOf(Triple(listOf("compose"), ChipReason.Press, ChangeSource.Keyboard)), changes)
        assertEquals(false, onNodeWithTag("compose", useUnmergedTree = true).prop(SemanticsProperties.Selected), "controlled: no echo yet")
        controlled = listOf("compose")
        waitForIdle()
        assertEquals(true, onNodeWithTag("compose", useUnmergedTree = true).prop(SemanticsProperties.Selected))
        onNodeWithTag("wasm", useUnmergedTree = true).performMouseInput { click() }
        waitForIdle()
        assertEquals(ChangeSource.Mouse, changes.last().third)
    }

    // region test-paint
    @Test
    fun styledSwitchPaintsFromPartState() = runComposeUiTest {
        var checked by mutableStateOf(false)
        setContent { UiRoot { PillSwitch(checked, { checked = it }, Modifier.testTag("styled")) } }
        waitForIdle()
        fun pixel(x: Int, y: Int) = onNodeWithTag("styled", useUnmergedTree = true).captureToImage().toPixelMap()[x, y]
        assertEquals(pillTrackColor(false, InteractionState()), pixel(30, 11), "idle, unchecked")
        slot("switch").requestFocus()
        assertEquals(pillTrackColor(false, InteractionState()), pixel(1, 11), "programmatic focus is not focus-visible: no ring")
        press(Key.Spacebar)
        assertEquals(true, checked)
        assertEquals(Color(0xFF111827), pixel(1, 11), "after a key press the focus is visible: ring")
        assertEquals(pillTrackColor(true, InteractionState()), pixel(10, 11), "checked track")
    }

    // endregion test-paint

    // region test-popup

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
    // endregion test-popup

    @Test
    fun auditPassesTheSettingsForm() = runComposeUiTest {
        setContent { UiRoot { SettingsForm {} } }
        waitForIdle()
        assertEquals(emptyList(), auditSemantics())
    }

    @Test
    fun auditFlagsAnUnnamedControlWithoutARole() = runComposeUiTest {
        setContent { UiRoot { Box(Modifier.size(20.dp).semantics { onClick { true } }) } }
        waitForIdle()
        assertEquals(2, auditSemantics().size, "no role and no accessible name")
    }

    @Test
    fun starScoreSelectionFollowsFocusAndTabEntersOnTheChosenStar() = runComposeUiTest {
        val calls = mutableListOf<Triple<Int, ScoreReason, ChangeSource>>()
        setContent {
            UiRoot {
                Row {
                    Box(Modifier.size(10.dp).testTag("before").focusable())
                    StarScore(onValueChange = { v, d -> calls += Triple(v, d.reason, d.source) }) { Box(Modifier.size(20.dp)) }
                    Box(Modifier.size(10.dp).testTag("after").focusable())
                }
            }
        }
        waitForIdle()
        fun star(i: Int) = slot("star-score-star", i)
        onNodeWithTag("before", useUnmergedTree = true).requestFocus()
        press(Key.Tab)
        assertEquals(true, star(0).prop(SemanticsProperties.Focused), "Tab enters on the first star")
        press(Key.DirectionRight)
        press(Key.DirectionRight)
        assertEquals(
            listOf(Triple(2, ScoreReason.ListNavigation, ChangeSource.Keyboard), Triple(3, ScoreReason.ListNavigation, ChangeSource.Keyboard)),
            calls,
        )
        assertEquals(true, star(2).prop(SemanticsProperties.Selected))
        press(Key.Tab)
        assertEquals(true, onNodeWithTag("after", useUnmergedTree = true).prop(SemanticsProperties.Focused), "one tab stop")
        press(Key.Tab, shift = true)
        assertEquals(true, star(2).prop(SemanticsProperties.Focused), "Shift+Tab re-enters on the chosen star")
        press(Key.MoveEnd)
        assertEquals(Triple(5, ScoreReason.ListNavigation, ChangeSource.Keyboard), calls.last())
        star(0).performMouseInput { click() }
        waitForIdle()
        assertEquals(Triple(1, ScoreReason.ItemPress, ChangeSource.Mouse), calls.last())
    }

    @Test
    fun starScoreDisabledIgnoresArrowsAndClicks() = runComposeUiTest {
        val calls = mutableListOf<Int>()
        setContent {
            UiRoot {
                Row {
                    Box(Modifier.size(10.dp).testTag("before").focusable())
                    StarScore(disabled = true, onValueChange = { v, _ -> calls += v }) { Box(Modifier.size(20.dp)) }
                }
            }
        }
        waitForIdle()
        onNodeWithTag("before", useUnmergedTree = true).requestFocus()
        press(Key.Tab)
        assertEquals(false, (0 until 5).any { slot("star-score-star", it).prop(SemanticsProperties.Focused) == true }, "Tab skips a disabled group")
        press(Key.DirectionRight)
        slot("star-score-star", 1).performMouseInput { click() }
        waitForIdle()
        assertEquals(emptyList(), calls)
    }

    @Test
    fun starScoreControlledNeedsTheEcho() = runComposeUiTest {
        var value by mutableStateOf(0)
        setContent { UiRoot { StarScore(value = value, onValueChange = { _, _ -> }) { Box(Modifier.size(20.dp)) } } }
        waitForIdle()
        slot("star-score-star", 0).requestFocus()
        press(Key.DirectionRight)
        assertEquals(false, slot("star-score-star", 1).prop(SemanticsProperties.Selected))
        value = 2
        waitForIdle()
        assertEquals(true, slot("star-score-star", 1).prop(SemanticsProperties.Selected))
    }

    // region test-recipe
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
    // endregion test-recipe

    // region test-controlled-and-cancel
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
    // endregion test-controlled-and-cancel

    // region bug-repro
    @Test
    fun switchDisabledIgnoresSpace() = runComposeUiTest {
        // Docs (Switch): "disabled blocks". Expected: no focus, no callback, state stays off.
        var calls = 0
        setContent { UiRoot { Switch(disabled = true, onCheckedChange = { _, _ -> calls++ }) { Box(Modifier.size(24.dp)) } } }
        assertTrue(slot("switch").prop(SemanticsActions.RequestFocus) == null, "a disabled switch cannot take focus")
        slot("switch").performMouseInput { click() }
        waitForIdle()
        assertEquals(0, calls)
        assertEquals(ToggleableState.Off, slot("switch").prop(SemanticsProperties.ToggleableState))
    }
    // endregion bug-repro
}
