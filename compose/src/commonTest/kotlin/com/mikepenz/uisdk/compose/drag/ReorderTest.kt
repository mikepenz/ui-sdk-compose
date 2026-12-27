package com.mikepenz.uisdk.compose.drag

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.center
import androidx.compose.ui.test.moveBy
import androidx.compose.ui.test.moveTo
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.drag.ReorderOrientation
import com.mikepenz.uisdk.core.drag.ReorderReason
import com.mikepenz.uisdk.core.geometry.Insets
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class ReorderTest {
    private class Scene {
        lateinit var handle: ReorderHandle
        val changes = mutableListOf<String>()
        val announcements = mutableListOf<String>()
    }

    @Composable
    private fun List(
        scene: Scene,
        keys: List<String> = listOf("a", "b", "c", "d"),
        controlled: Boolean = false,
        disabled: Set<String> = emptySet(),
        group: (String) -> kotlin.collections.List<String> = { listOf(it) },
    ) {
        var current by remember { mutableStateOf(keys) }
        val handle = rememberReorder(
            value = if (controlled) current else null,
            defaultValue = keys,
            onValueChange = { order, details: ChangeDetails<ReorderReason> ->
                scene.changes += "${details.reason.id}:${order.joinToString("")}"
                if (controlled) current = order
            },
            disabled = { it in disabled },
            group = group,
            announce = { scene.announcements += it },
        )
        scene.handle = handle
        PopupHost(Modifier.fillMaxSize()) {
            Column {
                for (k in handle.order) key(k) { Box(Modifier.testTag(k).size(100.dp, 50.dp).reorderItem(handle, k)) }
            }
        }
    }

    private fun androidx.compose.ui.test.ComposeUiTest.positionOf(tag: String): Float =
        onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot.top

    @Test
    fun pointerDragMovesTheItemPastTheOthersAndCommitsOnceOnDrop() = runComposeUiTest {
        val scene = Scene()
        setContent { List(scene) }
        onNodeWithTag("a").performMouseInput {
            moveTo(center); press()
            moveBy(Offset(0f, 30f))
            moveBy(Offset(0f, 40f))
            moveBy(Offset(0f, 50f))
        }
        waitForIdle()
        assertEquals(listOf("b", "c", "a", "d"), scene.handle.order, "the draft shows the new order while dragging")
        assertEquals(emptyList(), scene.changes, "nothing committed before the drop")
        assertTrue(scene.handle.dragging("a"))
        onNodeWithTag("a").performMouseInput { release() }
        waitForIdle()
        assertEquals(listOf("drag:bcad"), scene.changes)
        assertEquals(listOf("b", "c", "a", "d"), scene.handle.value)
        assertTrue(positionOf("a") > positionOf("c"))
        assertTrue(scene.announcements.first().startsWith("Picked up a"))
    }

    @Test
    fun aPressThatBarelyMovesStaysAClick() = runComposeUiTest {
        val scene = Scene()
        setContent { List(scene) }
        onNodeWithTag("a").performMouseInput { moveTo(center); press(); moveBy(Offset(0f, 2f)); release() }
        waitForIdle()
        assertEquals(emptyList(), scene.changes)
        assertEquals(listOf("a", "b", "c", "d"), scene.handle.order)
    }

    @Test
    fun escapeDuringADragPutsEverythingBack() = runComposeUiTest {
        val scene = Scene()
        setContent { List(scene) }
        onNodeWithTag("a").performMouseInput { moveTo(center); press(); moveBy(Offset(0f, 60f)); moveBy(Offset(0f, 60f)) }
        waitForIdle()
        assertEquals(listOf("b", "c", "a", "d"), scene.handle.order)
        onNodeWithTag("a").performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        assertEquals(listOf("a", "b", "c", "d"), scene.handle.order)
        onNodeWithTag("a").performMouseInput { release() }
        waitForIdle()
        assertEquals(emptyList(), scene.changes)
    }

    @Test
    fun keyboardPicksUpMovesAndDropsWithAnnouncements() = runComposeUiTest {
        val scene = Scene()
        setContent { List(scene) }
        onNodeWithTag("b").requestFocus()
        onNodeWithTag("b").performKeyInput { pressKey(Key.Spacebar) }
        waitForIdle()
        assertTrue(scene.handle.moving("b"))
        onNodeWithTag("b").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Picked up"))
        onNodeWithTag("b").performKeyInput { pressKey(Key.DirectionDown) }
        waitForIdle()
        assertEquals(listOf("a", "c", "b", "d"), scene.handle.order)
        onNodeWithTag("b").assertIsFocused()
        onNodeWithTag("b").performKeyInput { pressKey(Key.MoveEnd) }
        waitForIdle()
        assertEquals(listOf("a", "c", "d", "b"), scene.handle.order)
        onNodeWithTag("b").performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertEquals(listOf("move-key:acdb"), scene.changes)
        assertEquals(
            listOf("Picked up b, position 2 of 4.", "b, position 3 of 4.", "b, position 4 of 4.", "Dropped b, position 4 of 4."),
            scene.announcements,
        )
    }

    @Test
    fun escapeAndTabPutAPickedUpItemBack() = runComposeUiTest {
        val scene = Scene()
        setContent { List(scene) }
        onNodeWithTag("c").requestFocus()
        onNodeWithTag("c").performKeyInput { pressKey(Key.Spacebar) }
        onNodeWithTag("c").performKeyInput { pressKey(Key.DirectionUp) }
        waitForIdle()
        assertEquals(listOf("a", "c", "b", "d"), scene.handle.order)
        onNodeWithTag("c").performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        assertEquals(listOf("a", "b", "c", "d"), scene.handle.order)
        assertEquals(emptyList(), scene.changes)
        onNodeWithTag("c").performKeyInput { pressKey(Key.Spacebar) }
        onNodeWithTag("c").performKeyInput { pressKey(Key.DirectionUp) }
        onNodeWithTag("c").performKeyInput { pressKey(Key.Tab) }
        waitForIdle()
        assertEquals(listOf("a", "b", "c", "d"), scene.handle.order)
        assertTrue(!scene.handle.isMoving)
    }

    @Test
    fun disabledItemsCantBePickedUpButStillMoveAside() = runComposeUiTest {
        val scene = Scene()
        setContent { List(scene, disabled = setOf("a")) }
        onNodeWithTag("a").requestFocus()
        onNodeWithTag("a").performKeyInput { pressKey(Key.Spacebar) }
        waitForIdle()
        assertTrue(!scene.handle.isMoving)
        onNodeWithTag("a").performMouseInput { moveTo(center); press(); moveBy(Offset(0f, 100f)); release() }
        waitForIdle()
        assertEquals(emptyList(), scene.changes)
        onNodeWithTag("d").performMouseInput { moveTo(center); press(); moveBy(Offset(0f, -80f)); moveBy(Offset(0f, -80f)); moveBy(Offset(0f, -80f)); release() }
        waitForIdle()
        assertEquals(listOf("drag:dabc"), scene.changes, "a disabled item still moves aside for others")
    }

    @Test
    fun groupMembersMoveTogetherWithThePickedUpItem() = runComposeUiTest {
        val scene = Scene()
        setContent { List(scene, group = { if (it == "a") listOf("a", "b") else listOf(it) }) }
        onNodeWithTag("a").requestFocus()
        onNodeWithTag("a").performKeyInput { pressKey(Key.Spacebar) }
        onNodeWithTag("a").performKeyInput { pressKey(Key.DirectionDown) }
        waitForIdle()
        assertEquals(listOf("c", "a", "b", "d"), scene.handle.order)
        onNodeWithTag("a").performKeyInput { pressKey(Key.Spacebar) }
        waitForIdle()
        assertEquals(listOf("move-key:cabd"), scene.changes)
    }

    @Test
    fun controlledReorderKeepsTheDroppedDraftUntilTheOwnerPassesTheOrderBack() = runComposeUiTest {
        val scene = Scene()
        setContent { List(scene, controlled = true) }
        onNodeWithTag("a").performMouseInput { moveTo(center); press(); moveBy(Offset(0f, 60f)); moveBy(Offset(0f, 60f)); release() }
        waitForIdle()
        assertEquals(listOf("drag:bcad"), scene.changes)
        assertEquals(listOf("b", "c", "a", "d"), scene.handle.value)
        assertEquals(listOf("b", "c", "a", "d"), scene.handle.order)
    }

    @Test
    fun anOwnerCanRefuseTheNewOrder() = runComposeUiTest {
        lateinit var handle: ReorderHandle
        setContent {
            val h = rememberReorder(defaultValue = listOf("a", "b", "c"), onValueChange = { _, d -> d.cancel() })
            handle = h
            PopupHost(Modifier.fillMaxSize()) {
                Column { for (k in h.order) key(k) { Box(Modifier.testTag(k).size(100.dp, 50.dp).reorderItem(h, k)) } }
            }
        }
        onNodeWithTag("a").performMouseInput { moveTo(center); press(); moveBy(Offset(0f, 60f)); moveBy(Offset(0f, 60f)); release() }
        waitForIdle()
        assertEquals(listOf("a", "b", "c"), handle.order)
        assertEquals(listOf("a", "b", "c"), handle.value)
    }

    @Test
    fun horizontalListUsesLeftAndRight() = runComposeUiTest {
        lateinit var handle: ReorderHandle
        setContent {
            val h = rememberReorder(defaultValue = listOf("a", "b", "c"), orientation = ReorderOrientation.Horizontal)
            handle = h
            PopupHost(Modifier.fillMaxSize()) {
                androidx.compose.foundation.layout.Row { for (k in h.order) key(k) { Box(Modifier.testTag(k).size(50.dp, 50.dp).reorderItem(h, k)) } }
            }
        }
        onNodeWithTag("a").requestFocus()
        onNodeWithTag("a").performKeyInput { pressKey(Key.Spacebar) }
        onNodeWithTag("a").performKeyInput { pressKey(Key.DirectionDown) }
        assertEquals(listOf("a", "b", "c"), handle.order, "vertical arrows are ignored in a row")
        onNodeWithTag("a").performKeyInput { pressKey(Key.DirectionRight) }
        waitForIdle()
        assertEquals(listOf("b", "a", "c"), handle.order)
    }

    @Test
    fun draggingNearTheEdgeAutoScrollsTheContainerAndKeepsReordering() = runComposeUiTest {
        lateinit var handle: ReorderHandle
        lateinit var scroll: androidx.compose.foundation.lazy.LazyListState
        val keys = (0 until 30).map { "i$it" }
        setContent {
            val h = rememberReorder(defaultValue = keys)
            val state = rememberLazyListState()
            handle = h
            scroll = state
            PopupHost(Modifier.fillMaxSize()) {
                LazyColumn(Modifier.height(300.dp).testTag("list").reorderContainer(h, state), state = state) {
                    items(h.order.size, key = { h.order[it] }) { index ->
                        val k = h.order[index]
                        Box(Modifier.testTag(k).size(100.dp, 50.dp).reorderItem(h, k))
                    }
                }
            }
        }
        mainClock.autoAdvance = false
        onNodeWithTag("i0").performMouseInput { moveTo(center); press(); moveBy(Offset(0f, 100f)); moveBy(Offset(0f, 155f)) }
        mainClock.advanceTimeByFrame()
        assertTrue(scroll.firstVisibleItemIndex > 0 || scroll.firstVisibleItemScrollOffset > 0, "auto-scrolled near the bottom edge")
        assertEquals("i0", handle.draft?.key, "the drag keeps following the pointer while the list scrolls")
        assertTrue(handle.order.indexOf("i0") > 3, "and the item has moved down with the pointer: ${handle.order.take(8)}")
        // Release before the clock runs free: a live auto-scroll makes frames off the Android main thread, which races its layout.
        onNodeWithTag("list").performMouseInput { release() }
        mainClock.autoAdvance = true
        waitForIdle()
        assertTrue(!handle.isMoving)
    }

    @Test
    fun anInsetMovesTheAutoScrollEdgeInward() = runComposeUiTest {
        lateinit var handle: ReorderHandle
        lateinit var scroll: androidx.compose.foundation.ScrollState
        val keys = (0 until 30).map { "i$it" }
        setContent {
            val h = rememberReorder(defaultValue = keys, autoScroll = ReorderAutoScroll(inset = { Insets(bottom = 100.0) }))
            val state = androidx.compose.foundation.rememberScrollState()
            handle = h
            scroll = state
            PopupHost(Modifier.fillMaxSize()) {
                androidx.compose.foundation.layout.Column(
                    Modifier.height(300.dp).reorderContainer(h, state).verticalScroll(state),
                ) {
                    for (k in h.order) androidx.compose.runtime.key(k) { Box(Modifier.testTag(k).size(100.dp, 50.dp).reorderItem(h, k)) }
                }
            }
        }
        mainClock.autoAdvance = false
        // 180 of 300: clear of the plain 48 edge, inside it once the inset takes 100 off the bottom.
        onNodeWithTag("i0").performMouseInput { moveTo(center); press(); moveBy(Offset(0f, 100f)); moveBy(Offset(0f, 55f)) }
        mainClock.advanceTimeByFrame()
        assertTrue(scroll.value > 0)
        // Ends the drag: a live auto-scroll is drained after the test body, off the Android main thread, and races its layout.
        onNodeWithTag("i0").performMouseInput { release() }
        mainClock.autoAdvance = true
        waitForIdle()
    }
}
