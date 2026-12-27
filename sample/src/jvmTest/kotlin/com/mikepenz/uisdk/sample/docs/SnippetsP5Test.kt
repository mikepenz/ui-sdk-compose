package com.mikepenz.uisdk.sample.docs

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.center
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.moveBy
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.switch.Switch
import com.mikepenz.uisdk.compose.change.ChangeScope
import com.mikepenz.uisdk.compose.change.ObserveChanges
import com.mikepenz.uisdk.compose.drag.DragPreviewHost
import com.mikepenz.uisdk.compose.drag.LocalDragPreview
import com.mikepenz.uisdk.compose.drag.rememberReorder
import com.mikepenz.uisdk.compose.drag.reorderItem
import com.mikepenz.uisdk.compose.focus.focusRecoveryItem
import com.mikepenz.uisdk.compose.focus.inputHistory
import com.mikepenz.uisdk.compose.focus.rememberFocusRecovery
import com.mikepenz.uisdk.compose.focus.rememberGridFocus
import com.mikepenz.uisdk.compose.focus.rememberInputHistory
import com.mikepenz.uisdk.compose.interaction.press
import com.mikepenz.uisdk.compose.keys.chordRecorder
import com.mikepenz.uisdk.compose.keys.earlyKeysTarget
import com.mikepenz.uisdk.compose.keys.rememberChordRecorder
import com.mikepenz.uisdk.compose.keys.rememberEarlyKeys
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.list.rememberScrollPicker
import com.mikepenz.uisdk.compose.list.scrollPicker
import com.mikepenz.uisdk.compose.move.previewGroup
import com.mikepenz.uisdk.compose.move.previewOption
import com.mikepenz.uisdk.compose.move.rememberPreview
import com.mikepenz.uisdk.compose.platform.ShortcutHost
import com.mikepenz.uisdk.compose.platform.rememberShortcut
import com.mikepenz.uisdk.compose.platform.rememberShortcutHint
import com.mikepenz.uisdk.compose.selection.cellRangeGroup
import com.mikepenz.uisdk.compose.selection.cellRangeItem
import com.mikepenz.uisdk.compose.selection.rememberCellRange
import com.mikepenz.uisdk.compose.text.inputHints
import com.mikepenz.uisdk.compose.text.keyboardOptions
import com.mikepenz.uisdk.compose.viewport.connectPort
import com.mikepenz.uisdk.compose.viewport.connectSurface
import com.mikepenz.uisdk.compose.viewport.rememberConnect
import com.mikepenz.uisdk.compose.viewport.rememberViewport
import com.mikepenz.uisdk.compose.viewport.viewport
import com.mikepenz.uisdk.compose.viewport.viewportTransform
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.withSource
import com.mikepenz.uisdk.core.focus.GridCell
import com.mikepenz.uisdk.core.history.HistoryRecorder
import com.mikepenz.uisdk.core.text.EnterKeyHint
import com.mikepenz.uisdk.core.text.InputHintKind
import com.mikepenz.uisdk.core.viewport.ViewportOrigin
import kotlinx.coroutines.launch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// The snippets of the pages about shortcuts, change observation and the newer behaviors. The regions between
// `// region <name>` and `// endregion <name>` are pasted into the site; each is driven by a test below.

// region p5-shortcuts
@Composable
fun P5Shortcuts(onSearch: () -> Unit) {
    // Around PopupHost, so keys pressed inside popups reach it too.
    ShortcutHost {
        PopupHost {
            rememberShortcut("mod+k", description = "Search", onTrigger = onSearch)
            val hint = rememberShortcutHint("mod+k")
            BasicText("Search ${hint.text}")
        }
    }
}
// endregion p5-shortcuts

// region p5-early-keys
@Composable
fun P5Search(onChoose: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val query = rememberTextFieldState()
    val keys = rememberEarlyKeys(query, onEnter = { onChoose(query.text.toString()) })
    // Keys reach the button until the field takes focus.
    Box(Modifier.onPreviewKeyEvent { keys.offer(it) }) {
        BasicText(
            "Search",
            Modifier.testTag("open-search").press {
                keys.arm()
                open = true
            },
        )
    }
    if (open) {
        val focus = remember { FocusRequester() }
        LaunchedEffect(Unit) { focus.requestFocus() }
        BasicTextField(query, Modifier.testTag("search-field").focusRequester(focus).earlyKeysTarget(keys))
    }
}
// endregion p5-early-keys

// region p5-chord-recorder
@Composable
fun P5ShortcutSetting(shortcut: String, onChange: (String) -> Unit) {
    val recorder = rememberChordRecorder(onRecord = { chord ->
        val modifiers = listOfNotNull("ctrl".takeIf { chord.ctrl }, "meta".takeIf { chord.meta }, "alt".takeIf { chord.alt }, "shift".takeIf { chord.shift })
        onChange((modifiers + chord.key.lowercase()).joinToString("+"))
    })
    BasicText(
        if (recorder.recording) "Press keys, Escape to cancel" else shortcut,
        // chordRecorder before press: press is what takes focus.
        Modifier.testTag("shortcut-setting").chordRecorder(recorder).press { recorder.start() },
    )
}
// endregion p5-chord-recorder

// region p5-observe
@Composable
fun P5Undo(recorder: HistoryRecorder) {
    val scope = rememberCoroutineScope()
    ObserveChanges(recorder) {
        Column {
            ChangeScope(ref = "wifi", label = "Wi-Fi", component = "switch") {
                Switch(Modifier.testTag("wifi").size(44.dp, 24.dp)) {}
            }
            BasicText("Undo", Modifier.clickable { scope.launch { recorder.undo() } })
        }
    }
}

/** An assistant's edits, told apart from the user's so they can be taken back on their own. */
fun p5AgentAction(change: () -> Unit) {
    withSource(ChangeSource.Agent) { change() }
}
// endregion p5-observe

// region p5-connect
@Composable
fun P5Wiring(connect: (String, String) -> Unit) {
    val wires = rememberConnect(connect = { from, to, _ ->
        connect(from, to)
        true
    })
    Box(Modifier.size(300.dp, 100.dp).connectSurface(wires)) {
        // Draw your wires from wires.portCenter(key) and wires.draft, under the ports.
        Box(Modifier.testTag("out").size(24.dp).background(Color.Gray).connectPort(wires, "out"))
        Box(Modifier.testTag("in").offset(200.dp).size(24.dp).background(Color.Gray).connectPort(wires, "in"))
    }
}
// endregion p5-connect

// region p5-viewport-page
@Composable
fun P5Map(places: List<Pair<String, DpOffset>>) {
    // 100% fits the frame. There the page keeps the wheel and the drags; zoomed in, a drag pans.
    val viewport = rememberViewport(
        minZoom = 1.0,
        origin = ViewportOrigin.Center,
        coverFrame = true,
        wheelPans = false,
        dragAtRest = false,
    )
    Box(Modifier.testTag("map").size(400.dp, 300.dp).clipToBounds().viewport(viewport)) {
        Box(Modifier.fillMaxSize().viewportTransform(viewport), contentAlignment = Alignment.Center) {
            places.forEach { (name, at) -> BasicText(name, Modifier.offset(at.x, at.y)) }
        }
    }
}
// endregion p5-viewport-page

// region p5-cell-range
@Composable
fun P5Grid(onSelected: (String) -> Unit) {
    val grid = rememberGridFocus(rows = 3, cols = 3)
    val range = rememberCellRange(grid, onValueChange = { next, _ -> onSelected(next.toString()) })
    Column(Modifier.cellRangeGroup(range)) {
        for (row in 0 until 3) {
            Row {
                for (col in 0 until 3) {
                    val cell = GridCell(row, col)
                    val color = if (range.contains(cell)) Color.LightGray else Color.White
                    Box(Modifier.testTag("p5-$row$col").size(40.dp).background(color).cellRangeItem(range, cell))
                }
            }
        }
    }
}
// endregion p5-cell-range

// region p5-preview
@Composable
fun P5Themes(onChosen: (String) -> Unit) {
    val preview = rememberPreview(defaultValue = "light", onValueChange = { key, _ -> onChosen(key) })
    Column {
        // The page follows what is being tried, then what was chosen.
        BasicText("Theme: ${preview.shown}")
        Row(Modifier.previewGroup(preview)) {
            for (theme in listOf("light", "dark")) {
                BasicText(theme, Modifier.testTag(theme).previewOption(preview, theme).focusable())
            }
        }
    }
}
// endregion p5-preview

// region p5-scroll-picker
@Composable
fun P5Hours(onHour: (Int) -> Unit) {
    var hour by remember { mutableStateOf(9) }
    val list = rememberLazyListState()
    val picker = rememberScrollPicker(list, count = 24, value = hour, onValueChange = { next, _ ->
        hour = next
        onHour(next)
    })
    // Half the viewport minus half a row of padding lets the first and last row reach the middle.
    LazyColumn(
        Modifier.testTag("hours").size(60.dp, 200.dp).scrollPicker(picker).focusable(),
        state = list,
        contentPadding = PaddingValues(vertical = 80.dp),
    ) {
        items(24) { BasicText("$it h", Modifier.size(60.dp, 40.dp)) }
    }
}
// endregion p5-scroll-picker

// region p5-input-history
@Composable
fun P5Composer(sent: List<String>) {
    val text = rememberTextFieldState()
    val history = rememberInputHistory(text, entries = sent)
    BasicTextField(
        text,
        Modifier.testTag("message").size(200.dp, 24.dp).inputHistory(history).inputHints(InputHintKind.Message),
        keyboardOptions = InputHintKind.Message.keyboardOptions(EnterKeyHint.Send),
    )
}
// endregion p5-input-history

// region p5-focus-recovery
@Composable
fun P5Recipients() {
    val people = remember { mutableStateListOf("ana", "ben", "cem") }
    val recovery = rememberFocusRecovery<String>()
    Row {
        people.forEachIndexed { index, name ->
            key(name) {
                BasicText(
                    name,
                    Modifier.testTag(name).focusRecoveryItem(recovery, name, index).clickable { people.remove(name) }.focusable(),
                )
            }
        }
    }
}
// endregion p5-focus-recovery

// region p5-drag-preview
@Composable
fun P5Cards() {
    DragPreviewHost {
        val cards = rememberReorder(defaultValue = listOf("one", "two", "three"), preview = true)
        val preview = LocalDragPreview.current
        Column {
            for (card in cards.order) {
                key(card) { BasicText(card, Modifier.testTag(card).size(120.dp, 40.dp).reorderItem(cards, card)) }
            }
            preview?.info?.let { BasicText("Carrying ${it.key}") }
        }
    }
}
// endregion p5-drag-preview

@OptIn(ExperimentalTestApi::class)
class SnippetsP5Test {
    @Test
    fun theShortcutRunsAndShowsItsHint() = runComposeUiTest {
        var searched = 0
        setContent { P5Shortcuts { searched++ } }
        mainClock.advanceTimeBy(200)
        waitForIdle()
        onNode(isRoot()).performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.K) } }
        onNodeWithText("Ctrl+K", substring = true).assertExists()
        runOnIdle { assertEquals(1, searched) }
    }

    @Test
    fun keysTypedBeforeTheSearchFieldHasFocusAreNotLost() = runComposeUiTest {
        var chosen = ""
        setContent { P5Search { chosen = it } }
        onNodeWithTag("open-search").requestFocus()
        onNodeWithTag("open-search").performKeyInput {
            // No time between the keys, so the field is not there yet while they are typed.
            for (key in listOf(Key.Enter, Key.O, Key.K, Key.Enter)) pressKey(key, pressDurationMillis = 0)
        }
        runOnIdle { assertEquals("ok", chosen) }
        onNodeWithTag("search-field").assertIsFocused()
    }

    @Test
    fun theRecorderTurnsTheNextChordIntoAShortcut() = runComposeUiTest {
        var shortcut by mutableStateOf("mod+k")
        setContent { P5ShortcutSetting(shortcut) { shortcut = it } }
        onNodeWithTag("shortcut-setting").performClick()
        onNodeWithText("Press keys, Escape to cancel").assertExists()
        onNode(isRoot()).performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.J) } }
        onNodeWithText("ctrl+j").assertExists()
    }

    @Test
    fun undoPutsTheSwitchBackAndAgentChangesAreTagged() = runComposeUiTest {
        val recorder = HistoryRecorder()
        setContent { P5Undo(recorder) }
        onNodeWithTag("wifi").performClick()
        runOnIdle { assertEquals(1, recorder.history.position()) }
        onNodeWithText("Undo").performClick()
        runOnIdle { assertEquals(0, recorder.history.position()) }
        var ran = false
        p5AgentAction { ran = true }
        assertTrue(ran)
    }

    @Test
    fun aWireIsDrawnBetweenPorts() = runComposeUiTest {
        val made = mutableListOf<String>()
        setContent { P5Wiring { from, to -> made += "$from>$to" } }
        onNodeWithTag("out").performMouseInput {
            moveTo(center)
            press()
            moveBy(Offset(100f, 0f))
            moveBy(Offset(100f, 0f))
            release()
        }
        runOnIdle { assertEquals(listOf("out>in"), made) }
    }

    @Test
    fun aMapPansOnlyOnceZoomedIn() = runComposeUiTest {
        setContent { P5Map(listOf("Home" to DpOffset.Zero)) }
        fun home() = onNodeWithText("Home").fetchSemanticsNode().boundsInRoot.center.x
        fun drag() {
            onNodeWithTag("map").performMouseInput {
                moveTo(center)
                press()
                moveBy(Offset(30f, 0f))
                moveBy(Offset(20f, 0f))
                release()
            }
        }
        val rest = home()
        drag()
        assertEquals(rest, home())
        onNodeWithTag("map").requestFocus()
        onNodeWithTag("map").performKeyInput { pressKey(Key.Equals) }
        drag()
        assertEquals(rest + 50f, home(), 1f)
    }

    @Test
    fun shiftArrowSelectsCells() = runComposeUiTest {
        val selected = mutableListOf<String>()
        setContent { P5Grid { selected += it } }
        onNodeWithTag("p5-00").requestFocus()
        onNodeWithTag("p5-00").performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.DirectionRight) } }
        runOnIdle { assertEquals(1, selected.size) }
    }

    @Test
    fun aFocusedThemeIsPreviewedAndEnterKeepsIt() = runComposeUiTest {
        val chosen = mutableListOf<String>()
        setContent { P5Themes { chosen += it } }
        onNodeWithTag("dark").requestFocus()
        onNodeWithText("Theme: dark").assertExists()
        onNodeWithTag("dark").performKeyInput { pressKey(Key.Enter) }
        runOnIdle { assertEquals(listOf("dark"), chosen) }
    }

    @Test
    fun pageDownPicksALaterHour() = runComposeUiTest {
        val picked = mutableListOf<Int>()
        setContent { P5Hours { picked += it } }
        onNodeWithTag("hours").requestFocus()
        onNodeWithTag("hours").performKeyInput { pressKey(Key.PageDown) }
        mainClock.advanceTimeBy(1_000)
        runOnIdle { assertTrue(picked.last() > 10, picked.toString()) }
    }

    @Test
    fun arrowUpBringsTheLastMessageBack() = runComposeUiTest {
        setContent { P5Composer(listOf("hello")) }
        onNodeWithTag("message").requestFocus()
        onNodeWithTag("message").performKeyInput { pressKey(Key.DirectionUp) }
        onNodeWithText("hello").assertExists()
    }

    @Test
    fun removingARecipientMovesFocusToTheNext() = runComposeUiTest {
        setContent { P5Recipients() }
        onNodeWithTag("ben").requestFocus()
        onNodeWithTag("ben").performKeyInput { pressKey(Key.Enter) }
        onNodeWithTag("cem").assertIsFocused()
    }

    @Test
    fun aDraggedCardIsCarried() = runComposeUiTest {
        setContent { P5Cards() }
        onNodeWithTag("one").performMouseInput {
            moveTo(center)
            press()
            moveBy(Offset(0f, 30f))
        }
        onNodeWithText("Carrying one").assertExists()
        onNodeWithTag("one").performMouseInput { release() }
    }
}
