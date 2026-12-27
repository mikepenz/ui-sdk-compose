package com.mikepenz.uisdk.components.switch

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.AgentRefusal
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.field.Field
import com.mikepenz.uisdk.compose.semantics.AgentAction
import com.mikepenz.uisdk.compose.semantics.AgentActionSpec
import com.mikepenz.uisdk.compose.semantics.AgentActionsKey
import com.mikepenz.uisdk.compose.semantics.AgentArg
import com.mikepenz.uisdk.core.change.ChangeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalTestApi::class)
class SwitchActionTest {
    private val calls = mutableListOf<Triple<Boolean, SwitchReason, ChangeSource>>()

    private fun ComposeUiTest.checked(): ToggleableState? = slot("switch").prop(SemanticsProperties.ToggleableState)

    private fun ComposeUiTest.action(): AgentAction = slot("switch").prop(AgentActionsKey)!!.single()

    private fun ComposeUiTest.run(value: String): String? {
        val action = action()
        return runOnIdle { action.run(listOf(value)) }
    }

    @Test
    fun theSwitchDeclaresSetCheckedWithoutALabel() = runComposeUiTest {
        setContent { Switch { Box(Modifier.size(10.dp)) } }
        assertEquals(AgentActionSpec("setChecked", listOf(AgentArg("checked"))), action().spec)
        assertNull(action().label)
    }

    @Test
    fun itChecksAndUnchecksAsTheAgent() = runComposeUiTest {
        setContent {
            Switch(onCheckedChange = { checked, d -> calls += Triple(checked, d.reason, d.source) }) { Box(Modifier.size(10.dp)) }
        }
        assertNull(run("true"))
        assertEquals(ToggleableState.On, checked())
        // Already there: done, and nobody is told of a change.
        assertNull(run("true"))
        assertNull(run("false"))
        assertEquals(ToggleableState.Off, checked())
        assertEquals(
            listOf(true, false).map { Triple(it, SwitchReason.Imperative, ChangeSource.Agent) },
            calls,
        )
        assertEquals(AgentRefusal.ARGUMENTS, run("yes"))
        assertEquals(2, calls.size)
    }

    @Test
    fun aDisabledOrReadOnlySwitchIsLeftAlone() = runComposeUiTest {
        var disabled by mutableStateOf(true)
        var readOnly by mutableStateOf(false)
        setContent {
            Switch(disabled = disabled, readOnly = readOnly, onCheckedChange = { c, d -> calls += Triple(c, d.reason, d.source) }) {
                Box(Modifier.size(10.dp))
            }
        }
        assertEquals(AgentRefusal.DISABLED, run("true"))
        disabled = false
        readOnly = true
        assertEquals(AgentRefusal.READ_ONLY, run("true"))
        assertEquals(ToggleableState.Off, checked())
        assertEquals(emptyList(), calls)
        readOnly = false
        assertNull(run("true"))
        assertEquals(ToggleableState.On, checked())
    }

    @Test
    fun aDisabledFieldDisablesIt() = runComposeUiTest {
        setContent { Field(disabled = true) { Switch { Box(Modifier.size(10.dp)) } } }
        assertEquals(AgentRefusal.DISABLED, run("true"))
        assertEquals(ToggleableState.Off, checked())
    }

    @Test
    fun aCanceledChangeIsToldControlledOrNot() = runComposeUiTest {
        var controlled by mutableStateOf<Boolean?>(null)
        setContent { Switch(checked = controlled, onCheckedChange = { _, d -> d.cancel() }) { Box(Modifier.size(10.dp)) } }
        assertEquals(AgentRefusal.CANCELED, run("true"))
        assertEquals(ToggleableState.Off, checked())
        controlled = false
        assertEquals(AgentRefusal.CANCELED, run("true"))
        assertEquals(ToggleableState.Off, checked())
    }
}
