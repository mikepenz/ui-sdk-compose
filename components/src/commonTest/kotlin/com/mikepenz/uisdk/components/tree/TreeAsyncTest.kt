package com.mikepenz.uisdk.components.tree

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.stateText
import com.mikepenz.uisdk.components.roving.press
import com.mikepenz.uisdk.compose.platform.AnnouncerHost
import com.mikepenz.uisdk.compose.platform.POLITE_REGION_TAG
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.tree.TreeExpandedReason
import com.mikepenz.uisdk.core.tree.TreeItemData
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class TreeAsyncTest {
    private val closed = listOf(TreeItemData("docs", "docs", children = emptyList()), TreeItemData("license", "LICENSE"))
    private val loadedItems =
        listOf(TreeItemData("docs", "docs", children = listOf(TreeItemData("guide", "guide.md"))), TreeItemData("license", "LICENSE"))

    private val states = mutableMapOf<String, TreeItemState>()

    private fun androidx.compose.ui.test.ComposeUiTest.announced(): String =
        onNodeWithTag(POLITE_REGION_TAG, useUnmergedTree = true).fetchSemanticsNode().config[SemanticsProperties.ContentDescription].first()

    @androidx.compose.runtime.Composable
    private fun TreeScope.Rows() {
        TreeItems { state ->
            states[state.value] = state
            TreeItemLabel(Modifier.testTag(state.value)) { Box(Modifier.size(100.dp, 10.dp)) }
        }
    }

    @Test
    fun aBranchLoadsBeforeItExpandsAndReportsOnlyThen() = runComposeUiTest {
        var gate = CompletableDeferred<Unit>()
        var calls = 0
        val expanded = mutableListOf<Pair<List<String>, TreeExpandedReason>>()
        setContent {
            var items by remember { mutableStateOf(closed) }
            AnnouncerHost {
                TestTree(
                    items = items,
                    onExpandedChange = { v, d -> expanded += v to d.reason },
                    loadChildren = {
                        calls++
                        gate.await()
                        items = loadedItems
                    },
                ) { Rows() }
            }
        }
        onNodeWithTag("docs").performMouseInput { click() }
        waitForIdle()
        assertTrue(states.getValue("docs").loading)
        // iOS says the position of the row after the state.
        assertEquals("loading", onNodeWithTag("docs").stateText()?.substringBefore(", "))
        assertEquals("Loading docs", announced())
        assertTrue(expanded.isEmpty())
        gate.complete(Unit)
        waitForIdle()
        assertEquals(false, states.getValue("docs").loading)
        assertTrue(states.getValue("docs").expanded)
        onNodeWithTag("guide").assertExists()
        assertEquals(listOf(listOf("docs") to TreeExpandedReason.ItemPress), expanded)
        assertEquals(1, calls)
    }

    @Test
    fun aFailedLoadIsMarkedAndTheNextExpandRetries() = runComposeUiTest {
        var calls = 0
        lateinit var controller: Controller<TreeApi>
        setContent {
            controller = rememberTreeController()
            var items by remember { mutableStateOf(closed) }
            AnnouncerHost {
                TestTree(
                    items = items,
                    controller = controller,
                    loadChildren = {
                        if (calls++ == 0) error("offline")
                        items = loadedItems
                    },
                ) { Rows() }
            }
        }
        waitForIdle()
        controller.target!!.expand("docs")
        waitForIdle()
        assertTrue(states.getValue("docs").failed)
        assertEquals("docs failed to load", announced())
        onNodeWithTag("docs").performMouseInput { click() }
        waitForIdle()
        assertEquals(false, states.getValue("docs").failed)
        assertTrue(states.getValue("docs").expanded)
        assertEquals(2, calls)
    }

    @Test
    fun expandingAgainCancelsTheRunningLoad() = runComposeUiTest {
        var started = 0
        var cancelled = 0
        lateinit var controller: Controller<TreeApi>
        setContent {
            controller = rememberTreeController()
            TestTree(
                items = closed,
                controller = controller,
                loadChildren = {
                    started++
                    try {
                        awaitCancellation()
                    } finally {
                        cancelled++
                    }
                },
            ) { Rows() }
        }
        waitForIdle()
        controller.target!!.expand("docs")
        waitForIdle()
        controller.target!!.expand("docs")
        waitForIdle()
        assertEquals(2, started)
        assertEquals(1, cancelled)
        assertTrue(states.getValue("docs").loading)
    }

    @Test
    fun aSlowActionIsPendingAndAnnouncedAfterASecond() = runComposeUiTest {
        val gate = CompletableDeferred<Unit>()
        val highlighted = mutableListOf<Pair<String, Int>>()
        setContent {
            AnnouncerHost {
                TestTree(items = closed, onAction = { gate.await() }, pendingAnnouncement = "Opening", onHighlight = { v, i -> highlighted += v to i }) { Rows() }
            }
        }
        onNodeWithTag("license").performMouseInput { click() }
        waitForIdle()
        assertTrue(states.getValue("license").pending)
        mainClock.advanceTimeBy(1_100)
        waitForIdle()
        assertEquals("Opening", announced())
        gate.complete(Unit)
        waitForIdle()
        assertEquals(false, states.getValue("license").pending)
        press(Key.DirectionUp)
        assertEquals("docs" to 0, highlighted.last())
    }

    @Test
    fun theControllerSetsExpandedValueAndChecked() = runComposeUiTest {
        lateinit var controller: Controller<TreeApi>
        val reasons = mutableListOf<Any>()
        setContent {
            controller = rememberTreeController()
            TestTree(
                items = loadedItems,
                controller = controller,
                checkable = true,
                onExpandedChange = { _, d -> reasons += d.reason },
                onValueChange = { _, d -> reasons += d.reason },
                onCheckedChange = { _, d -> reasons += d.reason },
            ) { Rows() }
        }
        waitForIdle()
        val api = controller.target!!
        assertTrue(api.setExpanded(listOf("docs")))
        assertTrue(api.setValue(setOf("license")))
        assertTrue(api.setChecked(listOf("guide")))
        waitForIdle()
        assertEquals(setOf("docs"), api.expanded)
        assertEquals(setOf("license"), api.value)
        assertEquals(setOf("guide"), api.checked)
        assertEquals(3, reasons.size)
    }
}
