@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.mikepenz.uisdk.components.calendar.Calendar
import com.mikepenz.uisdk.compose.semantics.agentLabel
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.date.DateSelection
import com.mikepenz.uisdk.core.date.IsoDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private val ACTIONS = setOf("calendar.setValue")

abstract class CalendarActionsTest(private val via: Via) {
    private val changes = mutableListOf<Pair<DateSelection, ChangeSource>>()

    @Composable
    private fun Demo() {
        Calendar(
            Modifier.agentLabel("Departure"),
            today = IsoDate(2026, 3, 10),
            onValueChange = { next, details -> changes += next to details.source },
        ) {}
    }

    @Test
    fun theListedActionTakesADate() = agentTest(via, AgentPolicy(actions = ACTIONS), content = { Demo() }) {
        assertTrue("run=[setValue(date...)]" in snapshot(), snapshot())
        ok(runStep("Departure", "setValue", "2026-03-20"))
        assertEquals(listOf<Pair<DateSelection, ChangeSource>>(DateSelection.Single(IsoDate(2026, 3, 20)) to ChangeSource.Agent), changes)
    }
}

class SemanticsCalendarActionsTest : CalendarActionsTest(Via.Semantics)

class RegistryCalendarActionsTest : CalendarActionsTest(Via.Registry)
