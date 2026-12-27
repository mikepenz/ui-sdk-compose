@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.dateinput.DateInput
import com.mikepenz.uisdk.compose.semantics.agentLabel
import com.mikepenz.uisdk.core.date.IsoDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The named actions of a date input, through the bridge. */
abstract class DateInputActionsTest(private val via: Via) {
    private var value: IsoDate? = null

    @Test
    fun theyAreOfferedAndRun() = agentTest(
        via,
        AgentPolicy(actions = setOf("date-input.setValue", "date-input.clear")),
        content = {
            DateInput(Modifier.agentLabel("Birthday"), onValueChange = { v, _ -> value = v }) { info ->
                Row {
                    info.segments.indices.forEach { i -> DateInputSegment(i) { Box(Modifier.size(24.dp, 20.dp)) } }
                }
            }
        },
    ) {
        assertTrue("run=[setValue(value)|clear]" in snapshot(), snapshot())
        ok(runStep("Birthday", "setValue", "2026-03-04"))
        assertEquals(IsoDate.parse("2026-03-04")!!, value)
        ok(runStep("Birthday", "clear"))
        assertEquals(null, value)
    }
}

class SemanticsDateInputActionsTest : DateInputActionsTest(Via.Semantics)

class RegistryDateInputActionsTest : DateInputActionsTest(Via.Registry)
