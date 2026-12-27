package com.mikepenz.uisdk.components.pagination

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.hasFocus
import com.mikepenz.uisdk.components.controlsupport.hasSlot
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.controlsupport.slot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class PaginationRangeTest {
    private fun render(page: Int, count: Int, siblings: Int = 1, boundaries: Int = 1): List<String> =
        paginationRange(page, count, siblings, boundaries).map {
            when (it) {
                is PaginationEntry.Page -> it.number.toString()
                PaginationEntry.EllipsisStart -> "<"
                PaginationEntry.EllipsisEnd -> ">"
            }
        }

    @Test
    fun smallCountsShowEveryPage() {
        assertEquals(listOf("1", "2", "3", "4", "5"), render(3, 5))
        assertEquals(listOf("1"), render(1, 1))
        assertEquals(listOf("1"), render(5, 0))
    }

    @Test
    fun windowAtTheStartAndEndSlidesWithConstantLength() {
        assertEquals(listOf("1", "2", "3", "4", "5", ">", "10"), render(1, 10))
        assertEquals(listOf("1", "2", "3", "4", "5", ">", "10"), render(3, 10))
        assertEquals(listOf("1", "<", "6", "7", "8", "9", "10"), render(10, 10))
        assertEquals(listOf("1", "<", "6", "7", "8", "9", "10"), render(8, 10))
    }

    @Test
    fun middlePageHasBothEllipses() {
        assertEquals(listOf("1", "<", "5", "6", "7", ">", "10"), render(6, 10))
        assertEquals(listOf("1", "<", "9", "10", "11", ">", "20"), render(10, 20))
    }

    @Test
    fun aGapOfOneShowsThatPage() {
        assertEquals(listOf("1", "2", "3", "4", "5", ">", "10"), render(4, 10))
        assertEquals(listOf("1", "<", "6", "7", "8", "9", "10"), render(7, 10))
        assertEquals(listOf("1", "2", "3", "4", "5", "6", "7", ">", "10"), render(5, 10, siblings = 2))
    }

    @Test
    fun siblingsAndBoundariesWiden() {
        assertEquals(listOf("1", "<", "4", "5", "6", "7", "8", ">", "20"), render(6, 20, siblings = 2))
        assertEquals(listOf("1", "2", "<", "9", "10", "11", ">", "19", "20"), render(10, 20, boundaries = 2))
        assertEquals(listOf("1", "<", "6", ">", "10"), render(6, 10, siblings = 0))
    }

    @Test
    fun outOfRangePagesClamp() {
        assertEquals(render(10, 10), render(99, 10))
        assertEquals(render(1, 10), render(-4, 10))
    }
}

@OptIn(ExperimentalTestApi::class)
class PaginationTest {
    @androidx.compose.runtime.Composable
    private fun PaginationScope.All() {
        Row {
            PaginationFirst(Modifier.size(20.dp)) { Box(Modifier.size(20.dp)) }
            PaginationPrevious(Modifier.size(20.dp)) { Box(Modifier.size(20.dp)) }
            PaginationList { items ->
                Row {
                    items.forEach { item ->
                        PaginationItem {
                            when (item) {
                                is PaginationEntry.Page -> PaginationLink(item.number, Modifier.size(20.dp)) { Box(Modifier.size(20.dp)) }
                                else -> PaginationEllipsis { Box(Modifier.size(20.dp)) }
                            }
                        }
                    }
                }
            }
            PaginationNext(Modifier.size(20.dp)) { Box(Modifier.size(20.dp)) }
            PaginationLast(Modifier.size(20.dp)) { Box(Modifier.size(20.dp)) }
        }
    }

    private fun ComposeUiTest.link(page: Int): SemanticsNodeInteraction =
        onAllNodes(hasSlot("pagination-link"))[page]

    @Test
    fun clickingLinksAndStepsChangesPageWithReasons() = runComposeUiTest {
        val calls = mutableListOf<Pair<Int, PaginationReason>>()
        setContent { Pagination(pageCount = 10, onPageChange = { p, d -> calls += p to d.reason }) { All() } }
        slot("pagination-next").performMouseInput { click() }
        slot("pagination-next").performMouseInput { click() }
        slot("pagination-previous").performMouseInput { click() }
        slot("pagination-last").performMouseInput { click() }
        slot("pagination-first").performMouseInput { click() }
        assertEquals(
            listOf(
                2 to PaginationReason.NextPress,
                3 to PaginationReason.NextPress,
                2 to PaginationReason.PreviousPress,
                10 to PaginationReason.LastPress,
                1 to PaginationReason.FirstPress,
            ),
            calls,
        )
    }

    @Test
    fun linkPressUsesEnterAndSpaceAndMarksTheCurrentPage() = runComposeUiTest {
        val calls = mutableListOf<Pair<Int, PaginationReason>>()
        setContent { Pagination(pageCount = 10, onPageChange = { p, d -> calls += p to d.reason }) { All() } }
        assertEquals(true, link(0).prop(SemanticsProperties.Selected))
        link(1).focus()
        link(1).performKeyInput { pressKey(Key.Enter) }
        assertEquals(true, link(1).prop(SemanticsProperties.Selected))
        link(2).focus()
        link(2).performKeyInput { pressKey(Key.Spacebar) }
        assertEquals(listOf(2 to PaginationReason.ItemPress, 3 to PaginationReason.ItemPress), calls)
    }

    @Test
    fun stepsAtTheEndsAreDisabledButFocusable() = runComposeUiTest {
        var count = 0
        setContent { Pagination(pageCount = 3, onPageChange = { _, _ -> count++ }) { All() } }
        assertNotNull(slot("pagination-previous").prop(SemanticsProperties.Disabled))
        slot("pagination-previous").focus()
        assertTrue(slot("pagination-previous").hasFocus())
        slot("pagination-previous").performKeyInput { pressKey(Key.Enter) }
        assertEquals(0, count)
    }

    @Test
    fun totalAndPageSizeComputeThePageCount() = runComposeUiTest {
        val seen = mutableListOf<Int>()
        setContent { Pagination(total = 95, pageSize = 10) { state -> seen += state.pageCount } }
        assertEquals(10, seen.last())
    }

    @Test
    fun controlledPageAndCancel() = runComposeUiTest {
        var page by mutableStateOf(2)
        var accept = false
        setContent { Pagination(page = page, pageCount = 5, onPageChange = { p, _ -> if (accept) page = p }) { All() } }
        slot("pagination-next").performMouseInput { click() }
        waitForIdle()
        assertEquals(true, link(1).prop(SemanticsProperties.Selected))
        accept = true
        slot("pagination-next").performMouseInput { click() }
        waitForIdle()
        assertEquals(3, page)
        page = 5
        waitForIdle()
        assertNotNull(slot("pagination-next").prop(SemanticsProperties.Disabled))
    }

    @Test
    fun cancelKeepsThePage() = runComposeUiTest {
        setContent { Pagination(pageCount = 5, onPageChange = { _, d -> d.cancel() }) { All() } }
        slot("pagination-next").performMouseInput { click() }
        assertEquals(true, link(0).prop(SemanticsProperties.Selected))
    }

    @Test
    fun disabledBlocksEverything() = runComposeUiTest {
        var count = 0
        setContent { Pagination(pageCount = 5, disabled = true, onPageChange = { _, _ -> count++ }) { All() } }
        slot("pagination-next").performMouseInput { click() }
        link(2).performMouseInput { click() }
        assertEquals(0, count)
    }

    @Test
    fun ellipsisPartRendersForGaps() = runComposeUiTest {
        setContent { Pagination(defaultPage = 6, pageCount = 10) { All() } }
        onAllNodes(hasSlot("pagination-ellipsis")).assertCountEquals(2)
    }

    @Test
    fun getHrefIsExposedInLinkState() = runComposeUiTest {
        val hrefs = mutableListOf<String?>()
        setContent {
            Pagination(pageCount = 3, getHref = { "/p/$it" }) {
                PaginationLink(2) { hrefs += it.href }
            }
        }
        assertEquals(listOf<String?>("/p/2"), hrefs.distinct())
    }

    @Test
    fun controllerNavigates() = runComposeUiTest {
        val reasons = mutableListOf<PaginationReason>()
        val apis = mutableListOf<com.mikepenz.uisdk.core.change.Controller<PaginationApi>>()
        setContent {
            val c = rememberPaginationController()
            apis += c
            Pagination(pageCount = 5, controller = c, onPageChange = { _, d -> reasons += d.reason }) { All() }
        }
        waitForIdle()
        assertTrue(apis.last().call { it.next() } == true)
        assertTrue(apis.last().call { it.last() } == true)
        assertEquals(false, apis.last().call { it.next() })
        assertEquals(5, apis.last().call { it.page })
        assertEquals(5, apis.last().call { it.pageCount })
        assertTrue(apis.last().call { it.first() } == true)
        assertEquals(listOf(PaginationReason.Imperative, PaginationReason.Imperative, PaginationReason.Imperative), reasons)
    }

    @Test
    fun theControllerPagesADisabledPagination() = runComposeUiTest {
        val calls = mutableListOf<Pair<Int, PaginationReason>>()
        val apis = mutableListOf<com.mikepenz.uisdk.core.change.Controller<PaginationApi>>()
        setContent {
            val c = rememberPaginationController()
            apis += c
            Pagination(pageCount = 5, disabled = true, controller = c, onPageChange = { p, d -> calls += p to d.reason }) { All() }
        }
        waitForIdle()
        assertTrue(apis.last().call { it.next() } == true)
        assertTrue(apis.last().call { it.setPage(4) } == true)
        waitForIdle()
        assertEquals(true, link(3).prop(SemanticsProperties.Selected))
        assertEquals(listOf(2 to PaginationReason.Imperative, 4 to PaginationReason.Imperative), calls)
        // The parts stay blocked.
        slot("pagination-previous").performMouseInput { click() }
        link(1).performMouseInput { click() }
        assertEquals(2, calls.size)
    }
}
