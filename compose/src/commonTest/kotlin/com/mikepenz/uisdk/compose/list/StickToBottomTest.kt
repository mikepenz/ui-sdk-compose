package com.mikepenz.uisdk.compose.list

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.IgnoreWithoutWheelScroll
import com.mikepenz.uisdk.compose.nav.press
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class StickToBottomTest {
    private class Rig {
        lateinit var controller: StickToBottomHandle
        lateinit var state: LazyListState
        lateinit var scope: CoroutineScope
        var count by mutableIntStateOf(10)
    }

    private fun androidx.compose.ui.test.ComposeUiTest.log(rig: Rig, initial: Boolean = true) {
        setContent {
            rig.state = rememberLazyListState()
            rig.scope = rememberCoroutineScope()
            rig.controller = rememberStickToBottom(rig.state, initial = initial)
            LazyColumn(Modifier.testTag("log").height(100.dp).stickToBottom(rig.controller).focusable(), state = rig.state) {
                items((0 until rig.count).toList(), key = { it }) { i -> Box(Modifier.testTag("m$i").fillMaxWidth().height(20.dp)) }
            }
        }
    }

    private fun lastVisible(rig: Rig) = rig.state.layoutInfo.visibleItemsInfo.last().index

    @Test
    fun startsAtTheEndAndFollowsNewRows() = runComposeUiTest {
        val rig = Rig()
        log(rig)
        waitForIdle()
        runOnIdle {
            assertEquals(9, lastVisible(rig))
            assertTrue(rig.controller.following && rig.controller.atBottom && !rig.controller.showJumpButton)
        }
        rig.count = 14
        waitForIdle()
        runOnIdle {
            assertEquals(13, lastVisible(rig), "new rows scroll into view while following")
            assertTrue(rig.controller.following)
        }
    }

    @Test
    fun scrollingUpStopsFollowingAndNewRowsAreUnseen() = runComposeUiTest {
        val rig = Rig()
        log(rig)
        waitForIdle()
        runOnIdle { rig.scope.launch { rig.state.scrollBy(-80f) } }
        waitForIdle()
        runOnIdle {
            assertFalse(rig.controller.following)
            assertFalse(rig.controller.atBottom)
            assertTrue(rig.controller.showJumpButton)
            assertFalse(rig.controller.unseen)
        }
        val before = runOnIdle { rig.state.firstVisibleItemIndex to rig.state.firstVisibleItemScrollOffset }
        rig.count = 20
        waitForIdle()
        runOnIdle {
            assertEquals(before, rig.state.firstVisibleItemIndex to rig.state.firstVisibleItemScrollOffset, "the reader keeps their place")
            assertTrue(rig.controller.unseen, "content arrived below")
            assertTrue(rig.controller.showJumpButton)
        }
    }

    @Test
    fun jumpToBottomResumesFollowing() = runComposeUiTest {
        val rig = Rig()
        log(rig)
        waitForIdle()
        runOnIdle { rig.scope.launch { rig.state.scrollBy(-80f) } }
        waitForIdle()
        rig.count = 20
        waitForIdle()
        runOnIdle { rig.controller.jumpToBottom() }
        waitForIdle()
        runOnIdle {
            assertEquals(19, lastVisible(rig))
            assertTrue(rig.controller.following && rig.controller.atBottom && !rig.controller.unseen)
        }
        rig.count = 22
        waitForIdle()
        runOnIdle { assertEquals(21, lastVisible(rig)) }
    }

    @Test
    fun returningToTheEndByScrollingResumesFollowing() = runComposeUiTest {
        val rig = Rig()
        log(rig)
        waitForIdle()
        runOnIdle { rig.scope.launch { rig.state.scrollBy(-80f) } }
        waitForIdle()
        runOnIdle { assertFalse(rig.controller.following) }
        runOnIdle { rig.scope.launch { rig.state.scrollBy(500f) } }
        waitForIdle()
        runOnIdle { assertTrue(rig.controller.following) }
    }

    @Test
    fun homeAndArrowUpKeysReleaseBeforeTheScroll() = runComposeUiTest {
        val rig = Rig()
        log(rig)
        waitForIdle()
        onNodeWithTag("log").requestFocus()
        press(Key.DirectionDown)
        runOnIdle { assertTrue(rig.controller.following, "down keeps following") }
        press(Key.MoveHome)
        runOnIdle { assertFalse(rig.controller.following) }
    }

    @Test
    @IgnoreWithoutWheelScroll
    fun wheelScrollingUpReleases() = runComposeUiTest {
        val rig = Rig()
        log(rig)
        waitForIdle()
        onNodeWithTag("log").performMouseInput { scroll(-1f) }
        waitForIdle()
        runOnIdle { assertFalse(rig.controller.following) }
    }

    @Test
    fun notFollowingInitiallyKeepsTheTopUntilTheReaderReachesTheEnd() = runComposeUiTest {
        val rig = Rig()
        log(rig, initial = false)
        waitForIdle()
        runOnIdle {
            assertEquals(0, rig.state.firstVisibleItemIndex)
            assertFalse(rig.controller.following)
            assertTrue(rig.controller.showJumpButton)
        }
        runOnIdle { rig.scope.launch { rig.controller.scrollToBottom() } }
        waitForIdle()
        runOnIdle {
            assertEquals(9, lastVisible(rig))
            assertTrue(rig.controller.following)
            assertEquals(true, rig.controller.snapshot.atBottom)
        }
    }

    @Test
    fun releaseStopsFollowingProgrammatically() = runComposeUiTest {
        val rig = Rig()
        log(rig)
        waitForIdle()
        runOnIdle { rig.controller.release() }
        rig.count = 15
        waitForIdle()
        runOnIdle {
            assertFalse(rig.controller.following)
            assertEquals(9, lastVisible(rig), "no auto scroll after release")
        }
    }

    @Test
    fun startsEmptyAndFollowsOnceRowsArrive() = runComposeUiTest {
        val rig = Rig()
        rig.count = 0
        log(rig)
        waitForIdle()
        rig.count = 12
        waitForIdle()
        runOnIdle { assertEquals(11, lastVisible(rig)) }
    }

    @Test
    fun prependKeepsTheReadersPlaceForRowsWithoutKeys() = runComposeUiTest {
        var rows by mutableStateOf((0 until 20).map { "m$it" })
        lateinit var controller: StickToBottomHandle
        lateinit var state: LazyListState
        lateinit var scope: CoroutineScope
        setContent {
            state = rememberLazyListState()
            scope = rememberCoroutineScope()
            controller = rememberStickToBottom(state)
            LazyColumn(Modifier.height(100.dp).stickToBottom(controller), state = state) {
                items(rows.size) { i -> Box(Modifier.testTag(rows[i]).fillMaxWidth().height(20.dp)) }
            }
        }
        waitForIdle()
        runOnIdle { scope.launch { state.scrollBy(-100f) } }
        waitForIdle()
        val before = onNodeWithTag("m10").fetchSemanticsNode().boundsInRoot.top
        runOnIdle {
            controller.prepend()
            rows = (0 until 5).map { "old$it" } + rows
        }
        waitForIdle()
        assertEquals(before, onNodeWithTag("m10").fetchSemanticsNode().boundsInRoot.top, 1f)
        runOnIdle {
            assertFalse(controller.following)
            assertFalse(controller.unseen)
            controller.jumpToBottom(smooth = true)
        }
        waitForIdle()
        runOnIdle { assertTrue(controller.following && controller.atBottom) }
        onNodeWithTag("m19").assertExists()
    }
}
