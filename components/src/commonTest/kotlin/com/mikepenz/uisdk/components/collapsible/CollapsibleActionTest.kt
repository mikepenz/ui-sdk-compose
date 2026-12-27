package com.mikepenz.uisdk.components.collapsible

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.actionRow
import com.mikepenz.uisdk.components.controlsupport.runAction
import com.mikepenz.uisdk.core.change.ChangeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalTestApi::class)
class CollapsibleActionTest {
    private var open = false
    private val changes = mutableListOf<Triple<Boolean, CollapsibleReason, ChangeSource>>()

    @Composable
    private fun Demo(
        disabled: Boolean = false,
        triggerDisabled: Boolean = false,
        trigger: Boolean = true,
        controlled: Boolean = false,
        cancel: Boolean = false,
    ) {
        var value by remember { mutableStateOf(false) }
        Collapsible(
            open = if (controlled) value else null,
            onOpenChange = { next, details ->
                changes += Triple(next, details.reason, details.source)
                if (cancel) {
                    details.cancel()
                } else {
                    open = next
                    value = next
                }
            },
            disabled = disabled,
        ) {
            if (trigger) CollapsibleTrigger(Modifier.size(40.dp, 20.dp), disabled = triggerDisabled) { BasicText("More") }
            CollapsiblePanel { BasicText("Panel") }
        }
    }

    @Test
    fun declaresItsRowOfTheTable() = runComposeUiTest {
        setContent { Demo() }
        assertEquals(listOf("setOpen(open)"), actionRow("collapsible"))
    }

    @Test
    fun itOpensAndClosesAsTheAgent() = runComposeUiTest {
        setContent { Demo() }
        assertNull(runAction("collapsible", "setOpen", "true"))
        assertEquals(true, open)
        assertNull(runAction("collapsible", "setOpen", "true"), "already open")
        assertNull(runAction("collapsible", "setOpen", "false"))
        assertEquals(List(2) { CollapsibleReason.Imperative to ChangeSource.Agent }, changes.map { it.second to it.third })
    }

    private fun refused(why: String, content: @Composable CollapsibleActionTest.() -> Unit) = runComposeUiTest {
        setContent { content() }
        assertEquals(why, runAction("collapsible", "setOpen", "true"))
        assertEquals(false, open)
    }

    @Test
    fun aDisabledOneRefuses() = refused("it is disabled") { Demo(disabled = true) }

    @Test
    fun aDisabledTriggerRefuses() = refused("it is disabled") { Demo(triggerDisabled = true) }

    @Test
    fun withoutATriggerThereIsNothingToDo() = refused("that is not possible now") { Demo(trigger = false) }

    @Test
    fun aCancelRefuses() = refused("the change was refused") { Demo(cancel = true) }

    @Test
    fun aControlledCancelRefuses() = refused("the change was refused") { Demo(cancel = true, controlled = true) }
}
