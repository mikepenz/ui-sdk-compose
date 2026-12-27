package com.mikepenz.uisdk.components.common

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import com.mikepenz.uisdk.compose.change.ControllableState
import com.mikepenz.uisdk.compose.change.rememberControllable
import com.mikepenz.uisdk.compose.semantics.AgentAction
import com.mikepenz.uisdk.compose.semantics.AgentArg
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

private enum class Fruit { Apple, Pear, Plum }

/** Two options that are written the same. */
private data class Twin(val id: Int) {
    override fun toString(): String = "twin"
}

@OptIn(ExperimentalTestApi::class)
class AgentActionGateTest {
    private var disabled = false
    private var readOnly = false
    private val gate = AgentActionGate({ disabled }, { readOnly })
    private val ran = mutableListOf<List<String>>()

    private fun record(vararg args: AgentArg, changesValue: Boolean = true): AgentAction =
        gate.action("act", *args, changesValue = changesValue) {
            ran += it
            null
        }

    @Test
    fun aDisabledComponentRunsNothing() {
        val writing = record()
        val reading = record(changesValue = false)
        disabled = true
        assertEquals(AgentRefusal.DISABLED, writing.run(emptyList()))
        assertEquals(AgentRefusal.DISABLED, reading.run(emptyList()))
        assertEquals(emptyList(), ran)
    }

    @Test
    fun aReadOnlyComponentRunsOnlyWhatLeavesTheValue() {
        val writing = record()
        val reading = record(changesValue = false)
        readOnly = true
        assertEquals(AgentRefusal.READ_ONLY, writing.run(emptyList()))
        assertNull(reading.run(emptyList()))
        assertEquals(1, ran.size)
    }

    @Test
    fun anActionSaysItChangesTheValueUnlessItSaysOtherwise() {
        readOnly = true
        assertEquals(AgentRefusal.READ_ONLY, gate.action("act") { null }.run(emptyList()))
        assertEquals(AgentRefusal.READ_ONLY, gate.booleanAction("setOn", "on") { null }.run(listOf("true")))
    }

    @Test
    fun theSpecIsTheOneAskedForAndCarriesNoLabel() {
        val action = gate.action("wipeAll", AgentArg("item", item = true, rest = true), confirm = true, allItems = true) { null }
        assertEquals("wipeAll", action.spec.name)
        assertEquals(listOf(AgentArg("item", item = true, rest = true)), action.spec.args)
        assertEquals(true, action.spec.confirm)
        assertEquals(true, action.spec.allItems)
        assertNull(action.label)
    }

    @Test
    fun argumentsOfAnotherCountOrFormRunNothing() {
        val two = record(AgentArg("a", maxLength = 3), AgentArg("b", accepts = { it == "x" }))
        for (values in listOf(listOf(), listOf("a"), listOf("a", "x", "x"), listOf("long", "x"), listOf("a", "y"))) {
            assertEquals(AgentRefusal.ARGUMENTS, two.run(values), "$values")
        }
        assertEquals(emptyList(), ran)
        assertNull(two.run(listOf("abc", "x")))
    }

    @Test
    fun theRestIsZeroOrMoreAndEachOneIsChecked() {
        val some = record(agentNumberArg("number", rest = true))
        assertNull(some.run(emptyList()))
        assertNull(some.run(listOf("1", "-2.5")))
        assertEquals(AgentRefusal.ARGUMENTS, some.run(listOf("1", "two")))
        assertEquals(2, ran.size)
    }

    @Test
    fun anItemArgumentMayBeLongerThanWhatNamedIt() {
        val item = record(AgentArg("item", item = true, maxLength = 3))
        assertNull(item.run(listOf("a-long-key")))
    }

    @Test
    fun aBooleanIsTrueOrFalseOnly() {
        val set = mutableListOf<Boolean>()
        val action = gate.booleanAction("setOn", "on") {
            set += it
            null
        }
        for (value in listOf("TRUE", "1", "yes", "", " true")) assertEquals(AgentRefusal.ARGUMENTS, action.run(listOf(value)), value)
        assertNull(action.run(listOf("true")))
        assertNull(action.run(listOf("false")))
        assertEquals(listOf(true, false), set)
    }

    @Test
    fun aNumberIsPlainAndFinite() {
        assertEquals(12.0, agentNumberOrNull("12"))
        assertEquals(-0.5, agentNumberOrNull("-0.5"))
        for (value in listOf("NaN", "Infinity", "-Infinity", "1e9", "0x10", "1d", "1f", " 1", "1.", ".5", "+1", "", "9".repeat(400))) {
            assertNull(agentNumberOrNull(value), value)
        }
    }

    @Test
    fun whatRunsIsTheAgentsDoing() {
        var source: ChangeSource? = null
        val action = gate.action("act") {
            // As a controller method does, which names its own source.
            source = ChangeDetails(Unit, ChangeSource.Programmatic).source
            null
        }
        assertNull(action.run(emptyList()))
        assertEquals(ChangeSource.Agent, source)
    }

    // ---- options ---------------------------------------------------------------------------------------------------------------

    private fun choose(
        vararg values: String,
        keys: List<Any> = Fruit.entries,
        disabled: Set<Any> = emptySet(),
        multiple: Boolean = true,
        chosen: (List<Any>) -> Unit = {},
    ): String? = withAgentItems(values.toList(), keys, { it in disabled }, multiple) {
        chosen(it)
        null
    }

    @Test
    fun aValueBecomesTheKeyItIsWrittenAs() {
        var got: List<Any>? = null
        assertNull(choose("Plum", "Apple", "Plum") { got = it })
        assertEquals(listOf<Any>(Fruit.Plum, Fruit.Apple), got)
        assertNull(choose("7", keys = listOf(7, 8)) { got = it })
        assertEquals(listOf<Any>(7), got)
        assertNull(choose { got = it })
        assertEquals(emptyList(), got)
    }

    @Test
    fun anOptionThatIsNotThereIsRefusedWithoutSayingWhichWasAsked() {
        var runs = 0
        val answer = choose("Apple", "Mango") { runs++ }
        assertEquals(AgentRefusal.NO_OPTION, answer)
        assertFalse("Mango" in answer.orEmpty())
        // The written form only, exactly.
        assertEquals(AgentRefusal.NO_OPTION, choose("apple") { runs++ })
        assertEquals(0, runs)
    }

    @Test
    fun aValueTwoKeysAreWrittenAsIsRefused() {
        assertEquals(AgentRefusal.AMBIGUOUS_OPTION, choose("twin", keys = listOf(Twin(1), Twin(2))))
        assertEquals(AgentRefusal.AMBIGUOUS_OPTION, choose("1", keys = listOf<Any>(1, "1")))
        // One key listed twice is one option.
        assertNull(choose("twin", keys = listOf(Twin(1), Twin(1))))
    }

    @Test
    fun aDisabledOptionIsRefusedAndSoIsASecondOneForASingleChoice() {
        var runs = 0
        assertEquals(AgentRefusal.DISABLED_OPTION, choose("Apple", "Pear", disabled = setOf(Fruit.Pear)) { runs++ })
        assertEquals(AgentRefusal.ONE_OPTION, choose("Apple", "Pear", multiple = false) { runs++ })
        assertEquals(0, runs)
        assertNull(choose("Apple", "Apple", multiple = false) { runs++ })
        assertEquals(1, runs)
    }

    @Test
    fun oneOptionIsOneKey() {
        var got: Fruit? = null
        val run = { value: String ->
            withAgentItem(value, Fruit.entries, { it == Fruit.Pear }) {
                got = it
                "done by the component"
            }
        }
        assertEquals("done by the component", run("Plum"))
        assertEquals(Fruit.Plum, got)
        assertEquals(AgentRefusal.DISABLED_OPTION, run("Pear"))
        assertEquals(AgentRefusal.NO_OPTION, run("Fig"))
    }

    @Test
    fun replacingAChoiceKeepsTheDisabledOptionsInIt() {
        val off = { fruit: Fruit -> fruit == Fruit.Pear }
        assertEquals(listOf(Fruit.Plum, Fruit.Pear), agentReplacement(listOf(Fruit.Apple, Fruit.Pear), listOf(Fruit.Plum), off))
        assertEquals(listOf(Fruit.Pear), agentReplacement(listOf(Fruit.Apple, Fruit.Pear), emptyList(), off))
        assertEquals(emptyList(), agentReplacement(listOf(Fruit.Apple), emptyList(), off))
    }

    // ---- outcome ---------------------------------------------------------------------------------------------------------------

    @Test
    fun aCanceledChangeIsARefusalControlledOrNot() = runComposeUiTest {
        var owned: ControllableState<Int, String>? = null
        var held: ControllableState<Int, String>? = null
        var cancel = true
        val calls = mutableListOf<Triple<Int, String, ChangeSource>>()
        val onChange = { value: Int, details: ChangeDetails<String> ->
            calls += Triple(value, details.reason, details.source)
            if (cancel) details.cancel()
        }
        setContent {
            owned = rememberControllable(1, 0, onChange)
            held = rememberControllable(null, 1, onChange)
        }
        runOnIdle {
            for (state in listOf(owned!!, held!!)) {
                assertEquals(AgentRefusal.CANCELED, state.agentRequest(2, "Imperative"))
                assertEquals(1, state.value)
                // Nothing to change is done, and asks nobody.
                assertNull(state.agentRequest(1, "Imperative"))
            }
            assertEquals(List(2) { Triple(2, "Imperative", ChangeSource.Agent) }, calls)
            cancel = false
            assertNull(owned.agentRequest(2, "Imperative"))
            assertNull(held.agentRequest(2, "Imperative"))
            assertEquals(2, held.value)
        }
    }

    @Test
    fun aYesOrNoMethodIsOnlyAskedWhenThereIsSomethingToChange() {
        var calls = 0
        assertNull(agentChange(isThere = true) { (calls++).let { false } })
        assertEquals(0, calls)
        assertNull(agentChange(isThere = false) { true })
        assertEquals(AgentRefusal.CANCELED, agentChange(isThere = false) { false })
    }

    @Test
    fun aRememberedActionReadsTheFlagsOfTheLatestComposition() = runComposeUiTest {
        var disabled by mutableStateOf(false)
        var readOnly by mutableStateOf(false)
        var action: AgentAction? = null
        setContent {
            val gate = rememberAgentActionGate(disabled, readOnly)
            val first = remember { gate.action("act") { null } }
            action = first
        }
        assertNull(runOnIdle { action!!.run(emptyList()) })
        disabled = true
        assertEquals(AgentRefusal.DISABLED, runOnIdle { action!!.run(emptyList()) })
        disabled = false
        readOnly = true
        assertEquals(AgentRefusal.READ_ONLY, runOnIdle { action!!.run(emptyList()) })
        readOnly = false
        assertNull(runOnIdle { action!!.run(emptyList()) })
    }
}
