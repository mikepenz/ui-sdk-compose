package com.mikepenz.uisdk.components.segmentedcontrol

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.actionRow
import com.mikepenz.uisdk.components.controlsupport.runAction
import com.mikepenz.uisdk.components.toggle.ToggleGroup
import com.mikepenz.uisdk.components.toolbar.Toolbar
import com.mikepenz.uisdk.core.change.ChangeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalTestApi::class)
class SegmentedControlActionTest {
    private val changes = mutableListOf<Triple<String?, SegmentedControlReason, ChangeSource>>()

    /** `c` is disabled. */
    @Composable
    private fun Demo(disabled: Boolean = false, readOnly: Boolean = false, cancel: Boolean = false) {
        SegmentedControl<String>(
            defaultValue = "a",
            onValueChange = { next, details ->
                changes += Triple(next, details.reason, details.source)
                if (cancel) details.cancel()
            },
            disabled = disabled,
            readOnly = readOnly,
        ) {
            Row {
                listOf("a", "b", "c").forEach { v -> SegmentedControlItem(v, Modifier.size(10.dp), disabled = v == "c") { BasicText(v) } }
            }
        }
    }

    @Test
    fun declaresItsRowOfTheTable() = runComposeUiTest {
        setContent { Demo() }
        assertEquals(listOf("setValue(item*)"), actionRow("segmented-control"))
    }

    @Test
    fun itChoosesAsTheAgent() = runComposeUiTest {
        setContent { Demo() }
        assertNull(runAction("segmented-control", "setValue", "b"))
        assertEquals(listOf(Triple<String?, _, _>("b", SegmentedControlReason.Imperative, ChangeSource.Agent)), changes)
        assertEquals("an option it names is disabled", runAction("segmented-control", "setValue", "c"))
    }

    private fun refused(why: String, content: @Composable SegmentedControlActionTest.() -> Unit) = runComposeUiTest {
        setContent { content() }
        assertEquals(why, runAction("segmented-control", "setValue", "b"))
    }

    @Test
    fun aDisabledOneRefuses() = refused("it is disabled") { Demo(disabled = true) }

    @Test
    fun aReadOnlyOneRefuses() = refused("it is read-only") { Demo(readOnly = true) }

    @Test
    fun aCancelRefuses() = refused("the change was refused") { Demo(cancel = true) }

    @Test
    fun inAToolbarItNamesOnlyItsOwnItems() = runComposeUiTest {
        setContent {
            Toolbar {
                Demo()
                ToggleGroup<String> { Toggle("left", Modifier.size(10.dp)) { BasicText("left") } }
            }
        }
        assertEquals("it has no such option", runAction("segmented-control", "setValue", "left"))
        assertNull(runAction("segmented-control", "setValue", "b"))
        assertEquals("b", changes.single().first)
    }
}
