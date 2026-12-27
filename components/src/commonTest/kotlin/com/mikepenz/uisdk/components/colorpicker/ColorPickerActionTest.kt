@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.components.colorpicker

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.AgentRefusal
import com.mikepenz.uisdk.components.listpopup.act
import com.mikepenz.uisdk.components.listpopup.actions
import com.mikepenz.uisdk.components.listpopup.declarations
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.color.ColorPickerReason
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ColorPickerActionTest {
    @Test
    fun itSetsAColorAsTheAgentAndCommitsIt() = runComposeUiTest {
        val calls = mutableListOf<Triple<String, ColorPickerReason, ChangeSource>>()
        val commits = mutableListOf<Pair<String, ChangeSource>>()
        var disabled by mutableStateOf(false)
        var readOnly by mutableStateOf(false)
        var cancel = false
        setContent {
            ColorPicker(
                Modifier.size(100.dp),
                disabled = disabled,
                readOnly = readOnly,
                onValueChange = { v, d ->
                    calls += Triple(v, d.reason, d.source)
                    if (cancel) d.cancel()
                },
                onValueCommit = { v, d -> commits += v to d.source },
            ) {}
        }
        assertEquals(listOf("setValue"), actions("color-picker").map { it.spec.name })
        assertEquals("color", actions("color-picker")[0].spec.args.single().name)
        assertEquals(mapOf("setValue" to 1), declarations())
        assertNull(act("color-picker", "setValue", "#FF0000"))
        assertNull(act("color-picker", "setValue", "red"))
        assertEquals(listOf(Triple("#ff0000", ColorPickerReason.Imperative, ChangeSource.Agent)), calls)
        assertEquals(listOf("#ff0000" to ChangeSource.Agent), commits)
        assertEquals(AgentRefusal.ARGUMENTS, act("color-picker", "setValue", "reddish"))
        cancel = true
        assertEquals(AgentRefusal.CANCELED, act("color-picker", "setValue", "#00ff00"))
        disabled = true
        waitForIdle()
        assertEquals(AgentRefusal.DISABLED, act("color-picker", "setValue", "#00ff00"))
        disabled = false
        readOnly = true
        waitForIdle()
        assertEquals(AgentRefusal.READ_ONLY, act("color-picker", "setValue", "#00ff00"))
        assertEquals(2, calls.size)
        assertEquals(1, commits.size)
    }
}
