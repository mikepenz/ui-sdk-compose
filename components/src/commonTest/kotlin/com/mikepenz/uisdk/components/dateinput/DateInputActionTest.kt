@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.components.dateinput

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.v2.runComposeUiTest
import com.mikepenz.uisdk.components.common.AgentRefusal
import com.mikepenz.uisdk.components.listpopup.act
import com.mikepenz.uisdk.components.listpopup.actions
import com.mikepenz.uisdk.components.listpopup.declarations
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.date.DateInputReason
import com.mikepenz.uisdk.core.date.DateMatcher
import com.mikepenz.uisdk.core.date.IsoDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DateInputActionTest {
    private val calls = mutableListOf<Triple<IsoDate?, DateInputReason, ChangeSource>>()
    private var disabled by mutableStateOf(false)
    private var readOnly by mutableStateOf(false)
    private var cancel = false

    private fun ComposeUiTest.show() {
        setContent {
            DateInput(
                min = IsoDate.parse("2026-01-01")!!,
                max = IsoDate.parse("2026-12-31")!!,
                unavailable = DateMatcher.Dates(setOf(IsoDate(2026, 5, 1))),
                disabled = disabled,
                readOnly = readOnly,
                onValueChange = { v, d ->
                    calls += Triple(v, d.reason, d.source)
                    if (cancel) d.cancel()
                },
            ) {
                val _ = it
            }
        }
    }

    private fun ComposeUiTest.run(name: String, vararg args: String): String? = act("date-input", name, *args)

    @Test
    fun theRootDeclaresItsRow() = runComposeUiTest {
        show()
        assertEquals(listOf("setValue", "clear"), actions("date-input").map { it.spec.name })
        assertEquals("value", actions("date-input")[0].spec.args.single().name)
        assertEquals(mapOf("setValue" to 1, "clear" to 1), declarations())
    }

    @Test
    fun itSetsAndClearsAsTheAgent() = runComposeUiTest {
        show()
        assertNull(run("setValue", "2026-03-04"))
        assertNull(run("setValue", "2026-03-04"))
        assertNull(run("clear"))
        assertNull(run("clear"))
        assertEquals(listOf(IsoDate.parse("2026-03-04")!!, null).map { Triple(it, DateInputReason.Imperative, ChangeSource.Agent) }, calls)
    }

    @Test
    fun whatIsOutOfBoundsUnavailableOrMalformedIsRefused() = runComposeUiTest {
        show()
        assertEquals(AgentRefusal.OUT_OF_RANGE, run("setValue", "2025-12-31"))
        assertEquals(AgentRefusal.OUT_OF_RANGE, run("setValue", "2027-01-01"))
        assertEquals(AgentRefusal.UNAVAILABLE, run("setValue", "2026-05-01"))
        assertEquals(AgentRefusal.OFF_STEP, run("setValue", "2026-03-04T10:00"))
        for (text in listOf("", "2026-02-30", "03/04/2026", "tomorrow")) {
            assertEquals(AgentRefusal.ARGUMENTS, run("setValue", text), text)
        }
        assertEquals(emptyList(), calls)
    }

    @Test
    fun aDisabledReadOnlyOrCanceledFieldIsLeftAlone() = runComposeUiTest {
        show()
        disabled = true
        waitForIdle()
        assertEquals(AgentRefusal.DISABLED, run("setValue", "2026-03-04"))
        assertEquals(AgentRefusal.DISABLED, run("clear"))
        disabled = false
        readOnly = true
        waitForIdle()
        assertEquals(AgentRefusal.READ_ONLY, run("setValue", "2026-03-04"))
        assertEquals(AgentRefusal.READ_ONLY, run("clear"))
        assertEquals(emptyList(), calls)
        readOnly = false
        cancel = true
        waitForIdle()
        assertEquals(AgentRefusal.CANCELED, run("setValue", "2026-03-04"))
    }
}
