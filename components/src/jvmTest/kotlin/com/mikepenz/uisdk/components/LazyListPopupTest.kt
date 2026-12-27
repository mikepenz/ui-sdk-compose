package com.mikepenz.uisdk.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composer
import androidx.compose.runtime.CompositionTracer
import androidx.compose.runtime.InternalComposeTracingApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import com.mikepenz.uisdk.components.roving.press
import com.mikepenz.uisdk.components.select.MultiSelect
import com.mikepenz.uisdk.components.tree.Tree
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.core.list.ListOption
import com.mikepenz.uisdk.core.tree.TreeItemData
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A lazy list in a popup is as large as its options, and a choice recomposes the option it concerns. */
@OptIn(ExperimentalTestApi::class, InternalComposeTracingApi::class)
class LazyListPopupTest {
    private class Counter : CompositionTracer {
        var runs = 0

        override fun isTraceInProgress(): Boolean = true

        override fun traceEventStart(key: Int, dirty1: Int, dirty2: Int, info: String) {
            if (info.substringBefore(" (").endsWith(".Option")) runs++
        }

        override fun traceEventEnd() = Unit
    }

    @Test
    fun popupWrapsItsOptionsAndAChoiceRecomposesOne() = runComposeUiTest {
        val values = List(20) { "v$it" }
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                MultiSelect(items = values.map { ListOption(it) }, defaultOpen = true) {
                    SelectTrigger(Modifier.size(40.dp)) { }
                    SelectContent(Modifier.testTag("content")) {
                        SelectList {
                            SelectItem(it.value, Modifier.testTag(it.value).size(if (it.value == "v2") 150.dp else 80.dp, 20.dp)) { }
                        }
                    }
                }
            }
        }
        waitForIdle()
        val bounds = onNodeWithTag("content").getBoundsInRoot()
        assertEquals(150.dp, bounds.width)
        assertEquals(400.dp, bounds.height)
        // The pointer arrives first, so the press below only chooses.
        onNodeWithTag("v1").performMouseInput { moveTo(center) }
        waitForIdle()
        val counter = Counter()
        Composer.setTracer(counter)
        try {
            onNodeWithTag("v1").performMouseInput { click() }
            waitForIdle()
        } finally {
            Composer.setTracer(null)
        }
        println("choice: ${counter.runs} option runs")
        assertTrue(counter.runs in 1..4, "${counter.runs} options ran for one choice")
    }

    @Test
    fun longPopupListStopsAtTheRoomThereIs() = runComposeUiTest {
        setContent {
            PopupHost(Modifier.size(300.dp).testTag("host")) {
                MultiSelect(items = List(500) { ListOption("v$it") }, defaultOpen = true) {
                    SelectTrigger(Modifier.size(40.dp)) { }
                    SelectContent(Modifier.testTag("content")) {
                        SelectList { Box(Modifier.size(80.dp, 20.dp)) }
                    }
                }
            }
        }
        waitForIdle()
        assertTrue(onNodeWithTag("content").getBoundsInRoot().height <= 300.dp)
    }

    @Test
    fun treeComposesVisibleRowsAndKeysReachTheRest() = runComposeUiTest {
        val items = List(500) { TreeItemData("v$it", "v$it") }
        setContent {
            Box(Modifier.size(200.dp, 100.dp)) {
                Tree(items) { TreeItems { TreeItemLabel(Modifier.testTag(it.value).size(100.dp, 20.dp)) {} } }
            }
        }
        onNodeWithTag("v499").assertDoesNotExist()
        onNodeWithTag("v0").requestFocus()
        press(Key.MoveEnd)
        onNodeWithTag("v499").assertIsFocused()
        press(Key.MoveHome)
        onNodeWithTag("v0").assertIsFocused()
    }
}
