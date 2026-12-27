package com.mikepenz.uisdk.components.slider

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import com.mikepenz.uisdk.components.controlsupport.actionRow
import com.mikepenz.uisdk.components.controlsupport.runAction
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.number.SliderReason
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalTestApi::class)
class SliderActionTest {
    private val changes = mutableListOf<Triple<List<Double>, SliderReason, ChangeSource>>()
    private val commits = mutableListOf<Triple<List<Double>, SliderReason, ChangeSource>>()

    @Composable
    private fun Demo(disabled: Boolean = false, readOnly: Boolean = false, controlled: Boolean = false, cancel: Boolean = false) {
        RangeSlider(
            value = if (controlled) listOf(20.0, 60.0) else null,
            defaultValue = listOf(20.0, 60.0),
            onValueChange = { next, details ->
                changes += Triple(next, details.reason, details.source)
                if (cancel) details.cancel()
            },
            onValueCommit = { next, details -> commits += Triple(next, details.reason, details.source) },
            step = 5.0,
            minStepsBetweenThumbs = 2,
            disabled = disabled,
            readOnly = readOnly,
        ) {}
    }

    @Test
    fun declaresItsRowOfTheTable() = runComposeUiTest {
        setContent { Demo() }
        assertEquals(listOf("setValue(number...)"), actionRow("slider"))
    }

    @Test
    fun itSetsEveryThumbAndCommitsAsTheAgent() = runComposeUiTest {
        setContent { Demo() }
        assertNull(runAction("slider", "setValue", "20", "60"), "already there")
        assertNull(runAction("slider", "setValue", "10", "90"))
        val expected = listOf(Triple(listOf(10.0, 90.0), SliderReason.Imperative, ChangeSource.Agent))
        assertEquals(expected, changes)
        assertEquals(expected, commits)
    }

    @Test
    fun itTakesOnlyWhatTheThumbsCanReach() = runComposeUiTest {
        setContent { Demo() }
        assertEquals("it does not take these arguments", runAction("slider", "setValue", "10"))
        assertEquals("the value is out of range", runAction("slider", "setValue", "10", "105"))
        assertEquals("the value is out of range", runAction("slider", "setValue", "-5", "50"))
        assertEquals("the value is not on a step", runAction("slider", "setValue", "12", "50"))
        assertEquals("that is not possible now", runAction("slider", "setValue", "50", "55"))
        assertEquals("that is not possible now", runAction("slider", "setValue", "60", "20"))
        assertEquals(emptyList(), changes)
        assertEquals(emptyList(), commits)
    }

    private fun refused(why: String, content: @Composable SliderActionTest.() -> Unit) = runComposeUiTest {
        setContent { content() }
        assertEquals(why, runAction("slider", "setValue", "10", "90"))
        assertEquals(emptyList(), commits)
    }

    @Test
    fun aDisabledOneRefuses() = refused("it is disabled") { Demo(disabled = true) }

    @Test
    fun aReadOnlyOneRefuses() = refused("it is read-only") { Demo(readOnly = true) }

    @Test
    fun aCancelRefuses() = refused("the change was refused") { Demo(cancel = true) }

    @Test
    fun aControlledCancelRefuses() = refused("the change was refused") { Demo(cancel = true, controlled = true) }
}
