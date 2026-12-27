@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.components.numberinput

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.v2.runComposeUiTest
import com.mikepenz.uisdk.components.common.AgentRefusal
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.listpopup.act
import com.mikepenz.uisdk.components.listpopup.actions
import com.mikepenz.uisdk.components.listpopup.declarations
import com.mikepenz.uisdk.components.listpopup.spec
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.number.NumberInputReason
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class NumberInputActionTest {
    private val calls = mutableListOf<Triple<Double?, NumberInputReason, ChangeSource>>()
    private val commits = mutableListOf<Pair<Double?, ChangeSource>>()
    private var disabled by mutableStateOf(false)
    private var readOnly by mutableStateOf(false)
    private var cancel = false

    private fun ComposeUiTest.show() {
        setContent {
            NumberInput(
                defaultValue = 4.0,
                min = 0.0,
                max = 5.0,
                disabled = disabled,
                readOnly = readOnly,
                onValueChange = { v, d ->
                    calls += Triple(v, d.reason, d.source)
                    if (cancel) d.cancel()
                },
                onValueCommit = { v, d -> commits += v to d.source },
            ) {
                NumberInputControl()
            }
        }
    }

    private fun ComposeUiTest.text(): String = slot("number-input-control").prop(SemanticsProperties.EditableText)!!.text

    private fun ComposeUiTest.run(name: String, vararg args: String): String? = act("number-input", name, *args)

    @Test
    fun theRootDeclaresItsRow() = runComposeUiTest {
        show()
        assertEquals(listOf("setValue", "increment", "decrement"), actions("number-input").map { it.spec.name })
        assertEquals(spec("increment"), actions("number-input")[1].spec)
        assertEquals("number", actions("number-input")[0].spec.args.single().name)
        assertEquals(mapOf("setValue" to 1, "increment" to 1, "decrement" to 1), declarations())
    }

    @Test
    fun itSetsAndStepsAsTheAgentAndCommits() = runComposeUiTest {
        show()
        assertNull(run("increment"))
        assertEquals(AgentRefusal.OUT_OF_RANGE, run("increment"))
        assertNull(run("decrement"))
        assertNull(run("setValue", "2"))
        assertNull(run("setValue", "2"))
        waitForIdle()
        assertEquals("2", text())
        assertEquals(listOf(5.0, 4.0, 2.0).map { Triple<Double?, _, _>(it, NumberInputReason.Imperative, ChangeSource.Agent) }, calls)
        assertEquals(listOf(5.0, 4.0, 2.0).map { Pair<Double?, _>(it, ChangeSource.Agent) }, commits)
    }

    @Test
    fun aNumberOutsideTheRangeOrBetweenStepsIsNotTaken() = runComposeUiTest {
        show()
        assertEquals(AgentRefusal.OFF_STEP, run("setValue", "2.5"))
        assertEquals(AgentRefusal.OUT_OF_RANGE, run("setValue", "6"))
        assertEquals(AgentRefusal.OUT_OF_RANGE, run("setValue", "-1"))
        for (text in listOf("NaN", "1e3", "Infinity", "0x1", "")) assertEquals(AgentRefusal.ARGUMENTS, run("setValue", text), text)
        assertNull(run("setValue", "0"))
        assertEquals(AgentRefusal.OUT_OF_RANGE, run("decrement"))
        assertEquals(1, calls.size)
    }

    @Test
    fun aDisabledOrReadOnlyInputIsLeftAlone() = runComposeUiTest {
        show()
        val all = listOf("setValue" to listOf("1"), "increment" to emptyList(), "decrement" to emptyList())
        disabled = true
        waitForIdle()
        for ((name, args) in all) assertEquals(AgentRefusal.DISABLED, run(name, *args.toTypedArray()), name)
        disabled = false
        readOnly = true
        waitForIdle()
        for ((name, args) in all) assertEquals(AgentRefusal.READ_ONLY, run(name, *args.toTypedArray()), name)
        assertEquals(emptyList(), calls)
        assertEquals(emptyList(), commits)
    }

    @Test
    fun aCanceledChangeFailsAndCommitsNothing() = runComposeUiTest {
        show()
        cancel = true
        assertEquals(AgentRefusal.CANCELED, run("setValue", "1"))
        assertEquals(AgentRefusal.CANCELED, run("increment"))
        waitForIdle()
        assertEquals("4", text())
        assertEquals(emptyList(), commits)
    }
}
