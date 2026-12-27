package com.mikepenz.uisdk.compose.list

import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.core.list.ScrollAlign
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class VirtualizerTest {
    private class Rig {
        lateinit var virtualizer: LazyListVirtualizer
        lateinit var state: LazyListState
        lateinit var scope: CoroutineScope
    }

    private fun androidx.compose.ui.test.ComposeUiTest.column(rig: Rig, count: Int = 100, onEnd: (() -> Unit)? = null) {
        setContent {
            rig.state = rememberLazyListState()
            rig.scope = rememberCoroutineScope()
            rig.virtualizer = rememberVirtualizer(rig.state, onEnd = onEnd, endThreshold = 3)
            LazyColumn(Modifier.height(100.dp), state = rig.state) {
                items((0 until count).toList(), key = { it }) { i -> Box(Modifier.testTag("r$i").fillMaxWidth().height(20.dp)) }
            }
        }
    }

    private fun androidx.compose.ui.test.ComposeUiTest.scrollTo(rig: Rig, index: Int, align: ScrollAlign) {
        runOnIdle { rig.scope.launch { rig.virtualizer.scrollToIndex(index, align) } }
        waitForIdle()
    }

    @Test
    fun reportsCountViewportAndVisibleRange() = runComposeUiTest {
        val rig = Rig()
        column(rig)
        runOnIdle {
            val v = rig.virtualizer
            assertEquals(100, v.count)
            assertEquals(0, v.visibleRange!!.first)
            assertTrue(v.isVisible(0) && v.isVisible(4))
            assertFalse(v.isVisible(50))
            assertEquals(100, v.viewportSize)
            assertFalse(v.isHorizontal)
            assertTrue(v.renderedRange!!.last >= v.visibleRange!!.last)
        }
    }

    @Test
    fun emptyListHasNoRange() = runComposeUiTest {
        val rig = Rig()
        column(rig, count = 0)
        runOnIdle {
            assertNull(rig.virtualizer.visibleRange)
            assertEquals(0, rig.virtualizer.count)
        }
        scrollTo(rig, 3, ScrollAlign.Start)
    }

    @Test
    fun startAlignPlacesTheRowAtTheTop() = runComposeUiTest {
        val rig = Rig()
        column(rig)
        scrollTo(rig, 50, ScrollAlign.Start)
        runOnIdle { assertEquals(50, rig.virtualizer.visibleRange!!.first) }
        onNodeWithTag("r50").assertIsDisplayed()
    }

    @Test
    fun endAlignPlacesTheRowAtTheBottom() = runComposeUiTest {
        val rig = Rig()
        column(rig)
        scrollTo(rig, 50, ScrollAlign.End)
        runOnIdle {
            assertEquals(50, rig.virtualizer.visibleRange!!.last)
            assertEquals(46, rig.virtualizer.visibleRange!!.first)
        }
    }

    @Test
    fun centerAlignPlacesTheRowInTheMiddle() = runComposeUiTest {
        val rig = Rig()
        column(rig)
        scrollTo(rig, 50, ScrollAlign.Center)
        runOnIdle {
            val range = rig.virtualizer.visibleRange!!
            assertEquals(48, range.first)
            assertEquals(52, range.last)
        }
    }

    @Test
    fun autoDoesNothingWhenTheRowIsFullyVisibleAndScrollsMinimallyOtherwise() = runComposeUiTest {
        val rig = Rig()
        column(rig)
        scrollTo(rig, 2, ScrollAlign.Auto)
        runOnIdle { assertEquals(0, rig.state.firstVisibleItemIndex) }
        scrollTo(rig, 30, ScrollAlign.Auto)
        runOnIdle { assertEquals(30, rig.virtualizer.visibleRange!!.last, "a row below the viewport lands on the end edge") }
        scrollTo(rig, 10, ScrollAlign.Auto)
        runOnIdle { assertEquals(10, rig.virtualizer.visibleRange!!.first, "a row above the viewport lands on the start edge") }
        scrollTo(rig, 12, ScrollAlign.Auto)
        runOnIdle { assertEquals(10, rig.virtualizer.visibleRange!!.first, "visible rows do not move the list") }
    }

    @Test
    fun partiallyVisibleRowIsBroughtFullyIntoView() = runComposeUiTest {
        val rig = Rig()
        column(rig)
        runOnIdle { rig.scope.launch { rig.state.scrollBy(10f) } }
        waitForIdle()
        scrollTo(rig, 0, ScrollAlign.Auto)
        runOnIdle { assertEquals(0, rig.state.firstVisibleItemScrollOffset) }
    }

    @Test
    fun indexIsClampedToTheList() = runComposeUiTest {
        val rig = Rig()
        column(rig, count = 10)
        scrollTo(rig, 500, ScrollAlign.End)
        runOnIdle { assertEquals(9, rig.virtualizer.visibleRange!!.last) }
        scrollTo(rig, -4, ScrollAlign.Start)
        runOnIdle { assertEquals(0, rig.virtualizer.visibleRange!!.first) }
    }

    @Test
    fun onEndFiresOncePerCountNearTheEnd() = runComposeUiTest {
        val rig = Rig()
        var ended = 0
        column(rig, count = 100, onEnd = { ended++ })
        runOnIdle { assertEquals(0, ended) }
        scrollTo(rig, 99, ScrollAlign.End)
        runOnIdle { assertEquals(1, ended) }
        scrollTo(rig, 0, ScrollAlign.Start)
        scrollTo(rig, 99, ScrollAlign.End)
        runOnIdle { assertEquals(1, ended, "once per item count") }
    }

    @Test
    fun worksForARow() = runComposeUiTest {
        lateinit var v: LazyListVirtualizer
        lateinit var scope: CoroutineScope
        setContent {
            val state = rememberLazyListState()
            scope = rememberCoroutineScope()
            v = rememberVirtualizer(state)
            LazyRow(Modifier.width(100.dp), state = state) {
                items((0 until 50).toList(), key = { it }) { i -> Box(Modifier.testTag("c$i").width(20.dp).height(20.dp)) }
            }
        }
        runOnIdle {
            assertTrue(v.isHorizontal)
            assertEquals(100, v.viewportSize)
            scope.launch { v.scrollToIndex(25, ScrollAlign.Start) }
        }
        waitForIdle()
        runOnIdle { assertEquals(25, v.visibleRange!!.first) }
        assertNotNull(v.listState)
    }
}
