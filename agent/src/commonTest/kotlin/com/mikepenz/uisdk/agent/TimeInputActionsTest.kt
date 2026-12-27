@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.timeinput.TimeInput
import com.mikepenz.uisdk.compose.semantics.agentLabel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The named actions of a time input, through the bridge. */
abstract class TimeInputActionsTest(private val via: Via) {
    private var value: String? = null

    @Test
    fun theyAreOfferedAndRun() = agentTest(
        via,
        AgentPolicy(actions = setOf("time-input.setValue", "time-input.clear")),
        content = {
            TimeInput(Modifier.agentLabel("Alarm"), onValueChange = { v, _ -> value = v }) { info ->
                Row {
                    info.segments.indices.forEach { i -> TimeInputSegment(i) { Box(Modifier.size(24.dp, 20.dp)) } }
                }
            }
        },
    ) {
        assertTrue("run=[setValue(value)|clear]" in snapshot(), snapshot())
        ok(runStep("Alarm", "setValue", "07:15"))
        assertEquals("07:15", value)
        ok(runStep("Alarm", "clear"))
        assertEquals(null, value)
    }
}

class SemanticsTimeInputActionsTest : TimeInputActionsTest(Via.Semantics)

class RegistryTimeInputActionsTest : TimeInputActionsTest(Via.Registry)
