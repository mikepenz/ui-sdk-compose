package com.mikepenz.uisdk.components.waterfall

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.roving.hasSlot
import com.mikepenz.uisdk.components.roving.press
import com.mikepenz.uisdk.components.roving.typeText
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.focus.NavEvent
import com.mikepenz.uisdk.core.focus.NavKey
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private val DATA = listOf(
    WaterfallItem(
        "req", "request", 0.0, 1000.0,
        children = listOf(
            WaterfallItem("dns", "dns lookup", 0.0, 100.0),
            WaterfallItem("conn", "connect", 100.0, 200.0, children = listOf(WaterfallItem("tls", "tls", 150.0, 100.0))),
            WaterfallItem("resp", "response", 300.0, 600.0),
        ),
    ),
    WaterfallItem("late", "late work", 950.0, 250.0),
)

class WaterfallModelTest {
    @Test
    fun visibleRowsFollowExpansion() {
        assertEquals(listOf("req", "late"), visibleWaterfallRows(DATA, emptyList()).map { it.item.value })
        val rows = visibleWaterfallRows(DATA, listOf("req", "conn"))
        assertEquals(listOf("req", "dns", "conn", "tls", "resp", "late"), rows.map { it.item.value })
        assertEquals(listOf(1, 2, 2, 3, 2, 1), rows.map { it.level })
        assertEquals(listOf(0, 1, 2, 3, 4, 5), rows.map { it.index })
        assertEquals("conn", rows[3].parent)
        assertEquals(null, rows[0].parent)
        // a collapsed parent hides an expanded child
        assertEquals(listOf("req", "late"), visibleWaterfallRows(DATA, listOf("conn")).map { it.item.value })
    }

    @Test
    fun extentSpansEarliestStartToLatestEnd() {
        assertEquals(WaterfallRange(0.0, 1200.0), waterfallExtent(DATA))
        assertEquals(WaterfallRange(0.0, 0.0), waterfallExtent(emptyList()))
        assertEquals(WaterfallRange(150.0, 250.0), waterfallExtent(listOf(WaterfallItem("t", "t", 150.0, 100.0))))
    }

    @Test
    fun barsAreClampedToTheWindow() {
        val range = WaterfallRange(0.0, 1000.0)
        val dns = waterfallBar(DATA[0].children!![0], range)
        assertEquals(WaterfallBarMetrics(0.0, 10.0, false), dns)
        val late = waterfallBar(DATA[1], range) // 950..1200 -> clipped at the end
        assertEquals(95.0, late.start)
        assertEquals(5.0, late.size)
        val outside = waterfallBar(WaterfallItem("x", "x", 2000.0, 10.0), range)
        assertEquals(0.0, outside.size)
        assertTrue(outside.outside)
        val before = waterfallBar(WaterfallItem("y", "y", -50.0, 100.0), range) // starts before the window
        assertEquals(0.0, before.start)
        assertEquals(5.0, before.size)
        assertEquals(WaterfallBarMetrics(0.0, 0.0, true), waterfallBar(DATA[0], WaterfallRange(5.0, 5.0)))
    }

    @Test
    fun ticksAreRoundAndLimited() {
        val ticks = waterfallTicks(WaterfallRange(0.0, 1000.0), 6)
        assertEquals(listOf(0.0, 200.0, 400.0, 600.0, 800.0, 1000.0), ticks.map { it.time })
        assertEquals(listOf("0 ms", "200 ms", "400 ms", "600 ms", "800 ms", "1 s"), ticks.map { it.label })
        assertEquals(listOf(0.0, 20.0, 40.0, 60.0, 80.0, 100.0), ticks.map { it.position })
        assertTrue(waterfallTicks(WaterfallRange(0.0, 1234.0), 4).size <= 4)
        assertEquals(listOf(100.0, 150.0, 200.0, 250.0), waterfallTicks(WaterfallRange(100.0, 250.0), 6).map { it.time })
        assertEquals(1, waterfallTicks(WaterfallRange(5.0, 5.0)).size)
        assertEquals(1, waterfallTicks(WaterfallRange(0.0, 1000.0), 1).size.coerceAtMost(1))
    }

    @Test
    fun formatsTimes() {
        assertEquals("120 ms", defaultWaterfallFormat(120.0))
        assertEquals("1.5 s", defaultWaterfallFormat(1500.0))
        assertEquals("2 s", defaultWaterfallFormat(2000.0))
        assertEquals("12.35 ms", defaultWaterfallFormat(12.3456))
        assertEquals("Starts at 100 ms, lasts 200 ms", defaultWaterfallBarLabel(DATA[0].children!![1]))
    }

    private fun key(k: NavKey, ctrl: Boolean = false) = NavEvent(k, ctrl = ctrl)

    private val rows = visibleWaterfallRows(DATA, listOf("req", "conn"))
    private val expanded = listOf("req", "conn")

    private fun nav(k: NavEvent, from: WaterfallPosition, cells: Int = 2, rtl: Boolean = false, page: Int = 10) =
        waterfallKey(k, from, rows, expanded, cells, rtl, page)

    @Test
    fun upDownKeepTheCellAndStopAtTheEnds() {
        assertEquals(WaterfallPosition("dns", 1), nav(key(NavKey.ArrowDown), WaterfallPosition("req", 1)).focus)
        assertEquals(WaterfallPosition("late", -1), nav(key(NavKey.ArrowDown), WaterfallPosition("late", -1)).focus)
        assertEquals(WaterfallPosition("req", 0), nav(key(NavKey.ArrowUp), WaterfallPosition("req", 0)).focus)
        assertEquals(WaterfallPosition("tls", -1), nav(key(NavKey.ArrowUp), WaterfallPosition("resp", -1)).focus)
    }

    @Test
    fun rightExpandsThenEntersCellsThenMovesAcrossThem() {
        val collapsed = waterfallKey(key(NavKey.ArrowRight), WaterfallPosition("req", -1), visibleWaterfallRows(DATA, emptyList()), emptyList(), 2)
        assertEquals("req", collapsed.expand)
        assertEquals(WaterfallPosition("req", 0), nav(key(NavKey.ArrowRight), WaterfallPosition("req", -1)).focus) // open span: first cell
        assertEquals(WaterfallPosition("dns", 0), nav(key(NavKey.ArrowRight), WaterfallPosition("dns", -1)).focus) // leaf: first cell
        assertEquals(WaterfallPosition("dns", 1), nav(key(NavKey.ArrowRight), WaterfallPosition("dns", 0)).focus)
        assertEquals(null, nav(key(NavKey.ArrowRight), WaterfallPosition("dns", 1)).focus)
        assertTrue(nav(key(NavKey.ArrowRight), WaterfallPosition("dns", 1)).handled)
    }

    @Test
    fun leftMovesBackThenCollapsesThenGoesToTheParent() {
        assertEquals(WaterfallPosition("dns", 0), nav(key(NavKey.ArrowLeft), WaterfallPosition("dns", 1)).focus)
        assertEquals(WaterfallPosition("dns", -1), nav(key(NavKey.ArrowLeft), WaterfallPosition("dns", 0)).focus)
        assertEquals("conn", nav(key(NavKey.ArrowLeft), WaterfallPosition("conn", -1)).collapse)
        assertEquals(WaterfallPosition("req", -1), nav(key(NavKey.ArrowLeft), WaterfallPosition("dns", -1)).focus)
        assertEquals(WaterfallPosition("conn", -1), nav(key(NavKey.ArrowLeft), WaterfallPosition("tls", -1)).focus)
        val top = nav(key(NavKey.ArrowLeft), WaterfallPosition("late", -1))
        assertTrue(top.handled && top.focus == null && top.collapse == null)
    }

    @Test
    fun rtlSwapsLeftAndRight() {
        assertEquals(WaterfallPosition("dns", 0), nav(key(NavKey.ArrowLeft), WaterfallPosition("dns", -1), rtl = true).focus)
        assertEquals(WaterfallPosition("req", -1), nav(key(NavKey.ArrowRight), WaterfallPosition("dns", -1), rtl = true).focus)
    }

    @Test
    fun homeEndAndControlHomeEnd() {
        assertEquals(WaterfallPosition("req", -1), nav(key(NavKey.Home), WaterfallPosition("resp", -1)).focus)
        assertEquals(WaterfallPosition("late", -1), nav(key(NavKey.End), WaterfallPosition("resp", -1)).focus)
        assertEquals(WaterfallPosition("resp", 0), nav(key(NavKey.Home), WaterfallPosition("resp", 1)).focus)
        assertEquals(WaterfallPosition("resp", 1), nav(key(NavKey.End), WaterfallPosition("resp", 0)).focus)
        assertEquals(WaterfallPosition("req", 1), nav(key(NavKey.Home, ctrl = true), WaterfallPosition("resp", 1)).focus)
        assertEquals(WaterfallPosition("late", 0), nav(key(NavKey.End, ctrl = true), WaterfallPosition("resp", 0)).focus)
    }

    @Test
    fun pageKeysMoveAPageOfRows() {
        assertEquals(WaterfallPosition("tls", -1), nav(key(NavKey.PageDown), WaterfallPosition("req", -1), page = 3).focus)
        assertEquals(WaterfallPosition("late", -1), nav(key(NavKey.PageDown), WaterfallPosition("resp", -1)).focus)
        assertEquals(WaterfallPosition("req", -1), nav(key(NavKey.PageUp), WaterfallPosition("tls", -1)).focus)
    }

    @Test
    fun enterAndSpaceSelectAndOtherKeysAreIgnored() {
        assertEquals("tls", nav(key(NavKey.Enter), WaterfallPosition("tls", -1)).select)
        assertEquals("tls", nav(key(NavKey.Space), WaterfallPosition("tls", 0)).select)
        assertEquals(false, nav(key(NavKey.Escape), WaterfallPosition("tls", -1)).handled)
        assertEquals(false, nav(NavEvent(NavKey.ArrowDown, alt = true), WaterfallPosition("tls", -1)).handled)
        assertEquals(false, nav(key(NavKey.ArrowDown), WaterfallPosition("missing", -1)).handled)
    }
}

@OptIn(ExperimentalTestApi::class)
class WaterfallUiTest {
    private var state: WaterfallState? = null
    private val bars = mutableMapOf<String, WaterfallBarMetrics>()

    @Composable
    private fun Demo(
        value: String? = null,
        onValue: ((String?, ChangeDetails<WaterfallValueReason>) -> Unit)? = null,
        expanded: List<String>? = null,
        onExpanded: ((List<String>, ChangeDetails<WaterfallExpandedReason>) -> Unit)? = null,
        highlighted: MutableList<Pair<String, Int>> = mutableListOf(),
        cells: Int = 2,
        controller: com.mikepenz.uisdk.core.change.Controller<WaterfallApi>? = null,
    ) {
        Waterfall(
            items = DATA,
            value = value?.let { Controlled(it) },
            onValueChange = onValue,
            expanded = expanded?.toSet(),
            onExpandedChange = onExpanded?.let { cb -> { next, details -> cb(next.toList(), details) } },
            onHighlight = { v, i -> highlighted += v to i },
            cells = cells,
            controller = controller,
            modifier = Modifier.testTag("waterfall"),
        ) { s ->
            SideEffect { state = s }
            WaterfallHeaderRow {
                WaterfallColumnHeader(Modifier.size(50.dp, 10.dp)) {}
                WaterfallAxis(Modifier.size(100.dp, 10.dp)) { ticks -> Box(Modifier.testTag("ticks-${ticks.size}")) }
                WaterfallMark(time = 500.0) {}
            }
            WaterfallRows(rowModifier = { Modifier.testTag("row-${it.item.value}") }) { row ->
                SideEffect { bars[row.value] = row.bar }
                WaterfallRowHeader(Modifier.testTag("rh-${row.value}").size(50.dp, 10.dp)) {}
                WaterfallIndicator(Modifier.testTag("ind-${row.value}").size(10.dp)) {}
                if (cells > 1) WaterfallCell(Modifier.testTag("cell-${row.value}").size(20.dp, 10.dp), index = 0) {}
                WaterfallBar(Modifier.testTag("bar-${row.value}").size(100.dp, 10.dp)) { s2 ->
                    Box(Modifier.waterfallSpan(s2.bar.start, s2.bar.size).height(4.dp))
                }
            }
        }
    }

    @Test
    fun startsCollapsedAndShowsTopLevelRowsWithBarsInTheWindow() = runComposeUiTest {
        setContent { Demo() }
        waitForIdle()
        onNodeWithTag("rh-req").assertExists()
        onNodeWithTag("rh-late").assertExists()
        onNodeWithTag("rh-dns").assertDoesNotExist()
        assertEquals(WaterfallRange(0.0, 1200.0), state!!.range)
        assertEquals(WaterfallBarMetrics(0.0, 1000.0 / 1200.0 * 100.0, false), bars["req"])
        onNodeWithTag("ticks-3", useUnmergedTree = true).assertExists() // 0, 500, 1000 ms of the 1200 ms window
    }

    @Test
    fun tabEntersOnTheFirstRowAndRightExpandsThenEntersCells() = runComposeUiTest {
        val log = mutableListOf<Pair<List<String>, WaterfallExpandedReason>>()
        setContent { Demo(onExpanded = { v, d -> log += v to d.reason }) }
        press(Key.Tab)
        onNodeWithTag("row-req").assertIsFocused()
        press(Key.DirectionRight) // expands
        onNodeWithTag("rh-dns").assertExists()
        assertEquals(listOf(listOf("req") to WaterfallExpandedReason.ListNavigation), log)
        press(Key.DirectionRight) // first cell
        onNodeWithTag("cell-req").assertIsFocused()
        press(Key.DirectionRight)
        onNodeWithTag("bar-req").assertIsFocused()
        press(Key.DirectionDown) // keeps the column
        onNodeWithTag("bar-dns").assertIsFocused()
        press(Key.DirectionLeft)
        onNodeWithTag("cell-dns").assertIsFocused()
        press(Key.DirectionLeft)
        onNodeWithTag("row-dns").assertIsFocused()
        press(Key.DirectionLeft) // a leaf row: back to the parent
        onNodeWithTag("row-req").assertIsFocused()
    }

    @Test
    fun leftCollapsesAnOpenRowAndGoesToTheParentOtherwise() = runComposeUiTest {
        setContent { Demo(expanded = null) }
        press(Key.Tab)
        press(Key.DirectionRight)
        onNodeWithTag("rh-dns").assertExists()
        press(Key.DirectionLeft)
        onNodeWithTag("rh-dns").assertDoesNotExist()
    }

    @Test
    fun enterAndSpaceSelectTheFocusedRow() = runComposeUiTest {
        val log = mutableListOf<Pair<String?, WaterfallValueReason>>()
        setContent { Demo(onValue = { v, d -> log += v to d.reason }) }
        press(Key.Tab)
        press(Key.Enter)
        assertEquals("req", state!!.value)
        press(Key.DirectionDown)
        press(Key.Spacebar)
        assertEquals("late", state!!.value)
        assertEquals(listOf<Pair<String?, WaterfallValueReason>>("req" to WaterfallValueReason.ItemPress, "late" to WaterfallValueReason.ItemPress), log)
    }

    @Test
    fun clickingARowSelectsItAndTheIndicatorOnlyToggles() = runComposeUiTest {
        val log = mutableListOf<String?>()
        setContent { Demo(onValue = { v, _ -> log += v }) }
        onNodeWithTag("ind-req").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("rh-dns").assertExists()
        assertTrue(log.isEmpty()) // expanding does not select
        onNodeWithTag("rh-late").performMouseInput { click() }
        assertEquals(listOf<String?>("late"), log)
        onNodeWithTag("ind-req").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("rh-dns").assertDoesNotExist()
    }

    @Test
    fun typeaheadFocusesTheNextRowWithTheLabelPrefix() = runComposeUiTest {
        val highlighted = mutableListOf<Pair<String, Int>>()
        setContent { Demo(highlighted = highlighted) }
        press(Key.Tab)
        typeText("l")
        assertEquals("late" to 1, highlighted.last())
        onNodeWithTag("row-late").assertIsFocused()
    }

    @Test
    fun onHighlightReportsKeyboardRowMoves() = runComposeUiTest {
        val highlighted = mutableListOf<Pair<String, Int>>()
        setContent { Demo(highlighted = highlighted) }
        press(Key.Tab)
        press(Key.DirectionDown)
        press(Key.MoveHome)
        assertEquals(listOf("late" to 1, "req" to 0), highlighted)
    }

    @Test
    fun controlledExpandedAndCancel() = runComposeUiTest {
        var expanded by mutableStateOf(listOf<String>())
        val requested = mutableListOf<List<String>>()
        setContent { Demo(expanded = expanded, onExpanded = { v, _ -> requested += v }) }
        onNodeWithTag("ind-req").performMouseInput { click() }
        assertEquals(listOf(listOf("req")), requested)
        onNodeWithTag("rh-dns").assertDoesNotExist()
        expanded = listOf("req")
        waitForIdle()
        onNodeWithTag("rh-dns").assertExists()
    }

    @Test
    fun cancelKeepsTheStateAndRtlSwapsArrows() = runComposeUiTest {
        setContent { CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) { Demo(onExpanded = { _, d -> d.cancel() }) } }
        press(Key.Tab)
        press(Key.DirectionLeft) // expands in RTL, but canceled
        onNodeWithTag("rh-dns").assertDoesNotExist()
    }

    @Test
    fun semanticsAndSlots() = runComposeUiTest {
        setContent { Demo(value = "late", onValue = { _, _ -> }) }
        waitForIdle()
        onNodeWithTag("row-late").assertExists()
        onNodeWithTag("bar-late").assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("Starts at 950 ms, lasts 250 ms")))
        listOf("waterfall", "waterfall-header-row", "waterfall-column-header", "waterfall-axis", "waterfall-mark", "waterfall-row", "waterfall-row-header", "waterfall-indicator", "waterfall-cell", "waterfall-bar").forEach {
            assertTrue(onAllNodes(hasSlot(it)).fetchSemanticsNodes().isNotEmpty(), it)
        }
        onAllNodes(hasSlot("waterfall-row")).fetchSemanticsNodes().let { rows ->
            assertTrue(rows.any { n -> n.config.getOrNull(SemanticsProperties.Selected) == true })
        }
    }

    @Test
    fun controllerApi() = runComposeUiTest {
        lateinit var api: WaterfallApi
        setContent {
            val c = rememberWaterfallController()
            Demo(controller = c)
            SideEffect { c.target?.let { api = it } }
        }
        waitForIdle()
        assertTrue(api.expand("req"))
        assertTrue(api.expand("conn"))
        waitForIdle()
        onNodeWithTag("rh-tls").assertExists()
        assertEquals(setOf("req", "conn"), api.expanded)
        assertTrue(api.isExpanded("req"))
        assertTrue(api.collapse("conn"))
        assertTrue(api.toggle("conn"))
        assertTrue(api.collapseAll())
        assertTrue(api.expandAll())
        assertEquals(setOf("req", "conn"), api.expanded)
        assertTrue(api.setValue("resp"))
        waitForIdle()
        assertEquals("resp", api.value)
        assertTrue(api.collapseAll())
        waitForIdle()
        api.reveal("tls")
        waitForIdle()
        onNodeWithTag("rh-tls").assertExists()
        runOnIdle { api.focus("late") } // focus moves on the UI thread only
        waitForIdle()
        onNodeWithTag("row-late").assertIsFocused().assertIsNotSelected()
    }
}
