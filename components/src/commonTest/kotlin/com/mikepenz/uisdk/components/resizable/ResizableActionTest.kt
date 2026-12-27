package com.mikepenz.uisdk.components.resizable

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.UiSize
import com.mikepenz.uisdk.components.controlsupport.actionRow
import com.mikepenz.uisdk.components.controlsupport.runAction
import com.mikepenz.uisdk.core.change.ChangeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalTestApi::class)
class ResizableActionTest {
    private var layout = emptyList<Double>()
    private val changes = mutableListOf<Pair<ResizableReason, ChangeSource>>()
    private val commits = mutableListOf<Pair<ResizableReason, ChangeSource>>()

    @Composable
    private fun Demo(disabled: Boolean = false, handleDisabled: Boolean = false, cancel: Boolean = false) {
        Resizable(
            Modifier.size(200.dp, 100.dp),
            disabled = disabled,
            onLayoutChange = { next, details ->
                changes += details.reason to details.source
                if (cancel) details.cancel() else layout = next
            },
            onLayoutCommit = { _, details -> commits += details.reason to details.source },
        ) {
            ResizablePanel(id = "left", defaultSize = UiSize.Fraction(0.5), minSize = UiSize.Fraction(0.2), collapsible = true) {}
            ResizableHandle(Modifier.width(4.dp).fillMaxHeight(), disabled = handleDisabled)
            ResizablePanel(id = "right", minSize = UiSize.Fraction(0.2)) {}
        }
    }

    @Test
    fun declaresItsRowOfTheTable() = runComposeUiTest {
        setContent { Demo() }
        assertEquals(listOf("setLayout(size...)", "collapse(panel)", "expand(panel)"), actionRow("resizable"))
    }

    @Test
    fun itResizesAndCommitsAsTheAgent() = runComposeUiTest {
        setContent { Demo() }
        waitForIdle()
        assertNull(runAction("resizable", "setLayout", "30", "70"))
        assertNull(runAction("resizable", "setLayout", "30", "70"), "already there")
        assertEquals(listOf(30.0, 70.0), layout)
        assertNull(runAction("resizable", "collapse", "left"))
        assertEquals(listOf(0.0, 100.0), layout)
        assertNull(runAction("resizable", "expand", "left"))
        assertEquals(listOf(30.0, 70.0), layout, "as large as before it was collapsed")
        val expected = List(3) { ResizableReason.Imperative to ChangeSource.Agent }
        assertEquals(expected, changes)
        assertEquals(expected, commits)
    }

    @Test
    fun itTakesOnlyWhatThePanelsAllow() = runComposeUiTest {
        setContent { Demo() }
        waitForIdle()
        assertEquals("it does not take these arguments", runAction("resizable", "setLayout", "100"))
        assertEquals("the value is out of range", runAction("resizable", "setLayout", "90", "10"))
        assertEquals("the value is out of range", runAction("resizable", "setLayout", "30", "30"))
        assertEquals("it has no such option", runAction("resizable", "collapse", "middle"))
        assertEquals("that is not possible now", runAction("resizable", "collapse", "right"))
        assertEquals(emptyList(), changes)
    }

    private fun refused(why: String, content: @Composable ResizableActionTest.() -> Unit) = runComposeUiTest {
        setContent { content() }
        waitForIdle()
        assertEquals(why, runAction("resizable", "setLayout", "30", "70"))
        assertEquals(why, runAction("resizable", "collapse", "left"))
        assertEquals(emptyList(), commits)
        assertEquals(emptyList(), layout)
    }

    @Test
    fun aDisabledOneRefuses() = refused("it is disabled") { Demo(disabled = true) }

    @Test
    fun aDisabledHandleDoesNotMove() = refused("that is not possible now") { Demo(handleDisabled = true) }

    @Test
    fun aCancelRefuses() = refused("the change was refused") { Demo(cancel = true) }
}
