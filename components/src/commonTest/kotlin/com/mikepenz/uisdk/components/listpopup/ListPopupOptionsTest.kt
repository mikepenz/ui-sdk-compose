package com.mikepenz.uisdk.components.listpopup

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.hasFocus
import com.mikepenz.uisdk.components.controlsupport.mainRoot
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.overlay.OverlayModal
import com.mikepenz.uisdk.components.select.Select
import com.mikepenz.uisdk.components.select.SelectApi
import com.mikepenz.uisdk.components.select.SelectContentScope
import com.mikepenz.uisdk.components.select.SelectScope
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.popup.PopupInitialFocus
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.list.ListEntry
import com.mikepenz.uisdk.core.list.ListOption
import com.mikepenz.uisdk.core.popup.Presentation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class ListPopupOptionsTest {
    private val fruit: List<ListEntry<String>> = listOf(
        ListOption("apple", "Apple"),
        ListOption("banana", "Banana"),
        ListOption("cherry", "Cherry"),
    )

    private class Log {
        val opens = mutableListOf<String>()
        var behind = 0
        var sheet: Boolean? = null
    }

    @Composable
    private fun Trigger(scope: SelectScope<String>) = with(scope) {
        SelectTrigger(Modifier.testTag("trigger").size(120.dp, 30.dp)) { SelectValue(placeholder = "Pick") }
    }

    @Composable
    private fun Items(scope: SelectContentScope<String>) = with(scope) {
        SelectList { o ->
            SelectItem(o.value, Modifier.testTag(o.value).size(120.dp, 30.dp)) { SelectItemText() }
        }
    }

    @Composable
    private fun Scene(
        log: Log,
        presentation: Presentation = Presentation.Popover,
        modal: OverlayModal? = null,
        consume: Boolean = false,
        dismissible: Boolean = true,
        keepMounted: Boolean = false,
        controller: Controller<SelectApi<String>>? = null,
        width: Int? = null,
    ) {
        PopupHost(if (width == null) Modifier.fillMaxSize() else Modifier.width(width.dp).height(700.dp)) {
            Box(Modifier.offset(200.dp, 0.dp).size(60.dp).testTag("behind").clickable { log.behind++ })
            Box(Modifier.offset(0.dp, 100.dp)) {
                Select(
                    items = fruit,
                    presentation = presentation,
                    modal = modal,
                    consumeOutsidePress = consume,
                    dismissible = dismissible,
                    controller = controller,
                    onOpenChange = { o, d -> log.opens += "$o:${d.reason.id}" },
                ) {
                    Trigger(this)
                    SelectContent(keepMounted = keepMounted) { state ->
                        log.sheet = state.sheet
                        val opened = remember { mutableIntStateOf(0) }
                        Column(Modifier.testTag("content")) {
                            Items(this@SelectContent)
                            BasicText("kept ${opened.intValue}", Modifier.testTag("counter").clickable { opened.intValue++ })
                        }
                    }
                }
            }
        }
    }

    @Test
    fun keepMountedKeepsStateAndHidesTheContent() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log, keepMounted = true) }
        assertTrue(!hasTag("apple"), "hidden content is not in the semantics tree")
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("counter").performMouseInput { click() }
        waitForIdle()
        press(Key.Escape)
        assertTrue(!hasTag("apple"))
        assertTrue(onNodeWithTag("trigger").hasFocus())
        // Hidden content takes no part in focus traversal.
        repeat(3) {
            press(Key.Tab)
            assertTrue(!hasTag("counter"))
        }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        onNodeWithText("kept 1").assertExists()
    }

    @Test
    fun sheetIsAtTheBottomModalAndSwipesAway() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log, presentation = Presentation.Sheet) }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        assertEquals(true, log.sheet)
        val root = mainRoot().getBoundsInRoot()
        val content = onNodeWithTag("content").getBoundsInRoot()
        assertTrue(root.bottom - content.bottom < 1.dp, "$content in $root")
        // Modal by default: the press behind only dismisses.
        onNodeWithTag("behind", useUnmergedTree = true).assertExists()
        onNodeWithTag("content").performTouchInput { swipeDown(startY = top + 2f, endY = bottom + 200f) }
        waitForIdle()
        assertEquals("false:swipe", log.opens.last())
        assertTrue(!hasTag("apple"))
    }

    @Test
    fun nonDismissibleSheetIgnoresTheSwipe() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log, presentation = Presentation.Sheet, dismissible = false) }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("content").performTouchInput { swipeDown(startY = top + 2f, endY = bottom + 200f) }
        waitForIdle()
        assertTrue(hasTag("apple"))
    }

    @Test
    fun autoIsASheetForTouchOnASmallScreenOnly() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log, presentation = Presentation.Auto, width = 400) }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        assertEquals(false, log.sheet)
        press(Key.Escape)
        onNodeWithTag("trigger").performTouchInput { click() }
        waitForIdle()
        assertEquals(true, log.sheet)
    }

    @Test
    fun outsidePressReachesThePageByDefault() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log) }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("behind").performMouseInput { click() }
        waitForIdle()
        assertEquals(1, log.behind)
        assertTrue(!hasTag("apple"))
    }

    @Test
    fun consumeOutsidePressOnlyCloses() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log, consume = true) }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        mainRoot().performMouseInput { click(androidx.compose.ui.geometry.Offset(230f, 30f)) }
        waitForIdle()
        assertEquals(0, log.behind)
        assertEquals("false:outside-press", log.opens.last())
        // The trigger stays uncovered and toggles.
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        assertEquals("false:trigger-press", log.opens.last())
    }

    @Test
    fun modalMakesThePageInert() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log, modal = OverlayModal.True) }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        mainRoot().performMouseInput { click(androidx.compose.ui.geometry.Offset(230f, 30f)) }
        waitForIdle()
        assertEquals(0, log.behind)
        assertTrue(!hasTag("apple"))
    }

    @Test
    fun lazyListComposesOnlyWhatShowsAndFollowsTheHighlight() = runComposeUiTest {
        val many: List<ListEntry<Int>> = List(10_000) { ListOption(it, "Row $it") }
        var composed = 0
        val list = LazyListState()
        var filtered = 0
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                Select(items = many) {
                    SelectTrigger(Modifier.testTag("trigger").size(120.dp, 30.dp)) { SelectValue(placeholder = "Pick") }
                    SelectContent {
                        filtered = filteredItems.size
                        SelectList(Modifier.height(200.dp), list) { o ->
                            composed++
                            SelectItem(o.value, Modifier.testTag("row${o.value}").size(120.dp, 20.dp)) { SelectItemText() }
                        }
                    }
                }
            }
        }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        assertEquals(10_000, filtered)
        assertTrue(composed < 500, "composed $composed rows")
        press(Key.MoveEnd)
        onNodeWithTag("row9999").assertExists()
        assertTrue(onNodeWithTag("row9999").isHighlighted())
        press(Key.DirectionUp)
        press(Key.MoveHome)
        onNodeWithTag("row0").assertExists()
        press(Key.Enter)
        onNodeWithText("Row 0").assertExists()
    }

    @Test
    fun emptyItemsReplaceTheListWhileTheSearchIsEmpty() = runComposeUiTest {
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                Select(items = fruit, emptyItems = listOf(ListOption("fig", "Fig"))) {
                    SelectTrigger(Modifier.testTag("trigger").size(120.dp, 30.dp)) { SelectValue(placeholder = "Pick") }
                    SelectContent {
                        Column {
                            SelectInput(Modifier.testTag("search").size(120.dp, 30.dp))
                            Items(this@SelectContent)
                        }
                    }
                }
            }
        }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        assertTrue(hasTag("fig"))
        assertTrue(!hasTag("apple"))
        onNodeWithTag("search").performTextInput("an")
        waitForIdle()
        assertTrue(hasTag("banana"))
        mainClock.advanceTimeBy(600)
        onNode(hasContentDescription("1 result")).assertExists()
        press(Key.DirectionDown)
        press(Key.Enter)
        onNodeWithText("Banana").assertExists()
    }

    @Test
    fun arrowValueIconAndInitialFocus() = runComposeUiTest {
        var arrowOffset: Double? = null
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                Box(Modifier.offset(0.dp, 100.dp)) {
                    Select(items = fruit, defaultValue = "cherry") {
                        Column {
                            SelectTrigger(Modifier.testTag("trigger").size(120.dp, 30.dp)) { SelectValue() }
                            SelectValueIcon(Modifier.testTag("icon")) { BasicText("icon $it") }
                        }
                        SelectContent(arrowSize = androidx.compose.ui.unit.DpSize(10.dp, 5.dp), initialFocus = PopupInitialFocus.None) {
                            Column {
                                SelectArrow(Modifier.testTag("arrow")) { arrowOffset = it.offset }
                                Items(this@SelectContent)
                            }
                        }
                    }
                }
            }
        }
        onNodeWithText("icon cherry").assertExists()
        onNodeWithTag("trigger").requestFocus() // a tap does not focus by itself in touch input mode
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        slot("select-arrow").assertExists()
        assertNotNull(arrowOffset)
        assertTrue(onNodeWithTag("trigger").hasFocus())
    }

    @Test
    fun alignItemWithTriggerPutsTheSelectedOptionOverTheTrigger() = runComposeUiTest {
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                Box(Modifier.offset(0.dp, 200.dp)) {
                    Select(items = fruit, defaultValue = "banana") {
                        Trigger(this)
                        SelectContent(alignItemWithTrigger = true) { Items(this) }
                    }
                }
            }
        }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        val trigger = onNodeWithTag("trigger").getBoundsInRoot()
        val item = onNodeWithTag("banana").getBoundsInRoot()
        assertTrue(kotlin.math.abs((trigger.top - item.top).value) < 2f, "$trigger vs $item")
    }

    @Test
    fun scrollArrowsAppearWhileThereIsMoreAndScrollOnHover() = runComposeUiTest {
        val many: List<ListEntry<String>> = List(30) { ListOption("i$it", "Item $it") }
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                Select(items = many) {
                    SelectTrigger(Modifier.testTag("trigger").size(120.dp, 30.dp)) { SelectValue(placeholder = "Pick") }
                    SelectContent {
                        val scroll = rememberLazyListState()
                        Column {
                            SelectScrollUpArrow(scroll, Modifier.testTag("up").size(120.dp, 16.dp)) { BasicText("up") }
                            SelectList(Modifier.height(100.dp), state = scroll) { o ->
                                SelectItem(o.value, Modifier.testTag(o.value).fillMaxWidth().height(20.dp)) { SelectItemText() }
                            }
                            SelectScrollDownArrow(scroll, Modifier.testTag("down").size(120.dp, 16.dp)) { BasicText("down") }
                        }
                    }
                }
            }
        }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        assertTrue(!hasTag("up"))
        val before = onNodeWithTag("i0").getBoundsInRoot().top
        mainClock.autoAdvance = false
        onNodeWithTag("down").performMouseInput { moveTo(center) } // enter() fails if the click left the mouse hovering
        mainClock.advanceTimeBy(500)
        onNodeWithTag("down").performMouseInput { exit() }
        mainClock.autoAdvance = true
        waitForIdle()
        assertTrue(hasTag("up"))
        // The first row is scrolled away: moved up, or no longer composed at all.
        assertTrue(!hasTag("i0") || onNodeWithTag("i0").getBoundsInRoot().top < before)
    }
}
