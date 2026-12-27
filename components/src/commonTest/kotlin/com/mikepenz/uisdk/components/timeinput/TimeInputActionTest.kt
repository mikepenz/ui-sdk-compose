@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.components.timeinput

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.v2.runComposeUiTest
import com.mikepenz.uisdk.components.common.AgentRefusal
import com.mikepenz.uisdk.components.listpopup.act
import com.mikepenz.uisdk.components.listpopup.actions
import com.mikepenz.uisdk.core.change.ChangeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TimeInputActionTest {
    private val calls = mutableListOf<Triple<String?, TimeInputReason, ChangeSource>>()

    @Test
    fun itSetsAndClearsWithinItsBounds() = runComposeUiTest {
        var readOnly by mutableStateOf(false)
        setContent {
            TimeInput(min = "08:00", max = "18:00", readOnly = readOnly, onValueChange = { v, d -> calls += Triple(v, d.reason, d.source) }) {
                val _ = it
            }
        }
        assertEquals(listOf("setValue", "clear"), actions("time-input").map { it.spec.name })
        assertNull(act("time-input", "setValue", "09:30"))
        assertEquals(AgentRefusal.OUT_OF_RANGE, act("time-input", "setValue", "07:59"))
        assertEquals(AgentRefusal.OUT_OF_RANGE, act("time-input", "setValue", "18:01"))
        assertEquals(AgentRefusal.OFF_STEP, act("time-input", "setValue", "09:30:15"))
        assertEquals(AgentRefusal.ARGUMENTS, act("time-input", "setValue", "9"))
        assertEquals(AgentRefusal.ARGUMENTS, act("time-input", "setValue", "25:00"))
        assertNull(act("time-input", "clear"))
        assertNull(act("time-input", "clear"))
        assertEquals("09:30", calls.first().first)
        assertNull(calls.last().first)
        assertEquals(setOf(TimeInputReason.Imperative to ChangeSource.Agent), calls.map { it.second to it.third }.toSet())
        val before = calls.size
        readOnly = true
        waitForIdle()
        assertEquals(AgentRefusal.READ_ONLY, act("time-input", "setValue", "10:00"))
        assertEquals(AgentRefusal.READ_ONLY, act("time-input", "clear"))
        assertEquals(before, calls.size)
    }
}
