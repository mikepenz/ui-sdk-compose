@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.accordion.Accordion
import com.mikepenz.uisdk.components.button.Button
import com.mikepenz.uisdk.components.dialog.Dialog
import com.mikepenz.uisdk.compose.change.rememberControllable
import com.mikepenz.uisdk.compose.layer.InertKey
import com.mikepenz.uisdk.compose.semantics.AgentAction
import com.mikepenz.uisdk.compose.semantics.AgentActionSpec
import com.mikepenz.uisdk.compose.semantics.AgentArg
import com.mikepenz.uisdk.compose.semantics.AgentPartRole
import com.mikepenz.uisdk.compose.semantics.agentActions
import com.mikepenz.uisdk.compose.semantics.agentHidden
import com.mikepenz.uisdk.compose.semantics.agentLabel
import com.mikepenz.uisdk.core.change.ChangeSource
import kotlinx.coroutines.test.TestResult
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private val ALL = setOf("board.moveCard", "board.run", "board.note", "board.clear", "board.open")

private fun allowing(actions: Set<String> = ALL, asked: MutableList<AgentStep>? = null) = AgentPolicy(
    allow = asked?.let {
        { step ->
            asked += step
            true
        }
    },
    actions = actions,
)

/** Named actions: what is listed and runs, and what is taken as an argument. */
abstract class ActionsTest(private val via: Via) {
    private fun Board.screen(): @androidx.compose.runtime.Composable () -> Unit = {
        BoardRoot(listOf(move(), action("clear", label = null)), label = "Sprint board", value = value) {
            Card("c1", "Fix login")
            Card("c2", "Write docs")
        }
    }

    @Test
    fun aListedActionIsOnTheLineAndRuns(): TestResult {
        val board = Board()
        val asked = mutableListOf<AgentStep>()
        return agentTest(via, allowing(asked = asked), content = board.screen()) {
            assertEquals("e1 board \"Sprint board\" [Fix login|Write docs] run=[moveCard(card,column)|clear]", snapshot())
            ok(runStep("Sprint board", "moveCard", "Fix login", "done"))
            // An item argument reaches the action as the value of the option it named.
            assertEquals(listOf("moveCard[c1, done]"), board.ran)
            val step = asked.single()
            assertEquals("run", step.action)
            assertEquals("moveCard", step.name)
            assertEquals("Move card", step.actionLabel)
            assertEquals("board", step.component)
            assertEquals("Sprint board", step.label)
            assertEquals(listOf("c1", "done"), step.values)
            assertEquals(null, step.confirm)
        }
    }

    @Test
    fun anActionIsOffUntilThePolicyListsIt() = agentScenes {
        val board = Board()
        for (enabled in listOf(emptySet(), setOf("other.moveCard", "moveCard", "board"))) {
            scene(via, AgentPolicy(actions = enabled), content = board.screen()) {
                assertEquals("e1 board \"Sprint board\" [Fix login|Write docs]", snapshot())
                val reply = act(runStep("Sprint board", "moveCard", "Fix login", "done"))
                assertTrue(reply.isError && "has no action \"moveCard\"" in reply.text, reply.text)
                assertEquals(emptyList(), board.ran)
            }
        }
    }

    @Test
    fun runNeedsAnActionAndActionNeedsRunBeforeAnyStepRuns(): TestResult {
        var clicks = 0
        val board = Board()
        return agentTest(
            via,
            allowing(),
            content = {
                Column {
                    Button({ clicks++ }, Modifier.agentLabel("Go")) { BasicText("Go") }
                    BoardRoot(listOf(board.action("note", AgentArg("text"))), label = "Board")
                }
            },
        ) {
            val bad = listOf(
                "{\"on\":\"Board\",\"do\":\"run\"}" to "needs an \"action\"",
                "{\"on\":\"Board\",\"do\":\"run\",\"action\":\"\"}" to "needs an \"action\"",
                "{\"on\":\"Board\",\"do\":\"click\",\"action\":\"note\"}" to "goes with \"do\": \"run\"",
                "{\"on\":\"Board\",\"do\":\"run\",\"action\":\"note\",\"value\":[null]}" to "plain values",
            )
            for ((step, message) in bad) {
                val reply = act(click("Go"), step)
                assertTrue(reply.isError && message in reply.text, reply.text)
            }
            assertEquals(0, clicks)
            assertEquals(emptyList(), board.ran)
        }
    }

    @Test
    fun argumentsAreCheckedBeforeAnyoneIsAskedAndNeverRepeated(): TestResult {
        val board = Board()
        val asked = mutableListOf<AgentStep>()
        val note = board.action(
            "note",
            AgentArg("title", maxLength = 20, accepts = { !it.startsWith("no") }),
            AgentArg("body", maxLength = 300),
            AgentArg("tags", rest = true, accepts = { error("boom: $it") }),
        )
        return agentTest(via, allowing(asked = asked), content = { BoardRoot(listOf(note)) }) {
            suspend fun refused(message: String, vararg values: String) {
                val reply = act(runStep("Board", "note", *values))
                assertTrue(reply.isError && message in reply.text, reply.text)
                assertFalse("XYZZY" in reply.text, reply.text)
            }
            refused("takes the arguments of note(title,body,tags...), not 1", "XYZZY")
            refused("title is longer than 20 characters", "XYZZY".repeat(5), "b")
            refused("title has control characters", "XYZZY\\n", "b")
            refused("body has control characters", "t", "XYZZY\\u0007")
            refused("body has control characters", "t", "XYZZY\\u202e")
            refused("title is not a value it takes", "noXYZZY", "b")
            // A check that throws refuses too, without what it threw.
            refused("tags is not a value it takes", "t", "b", "XYZZY")
            refused("takes at most 200 values", "t", "b", *Array(201) { "XYZZY" })
            assertEquals(emptyList(), board.ran)
            assertEquals(emptyList(), asked)

            // Lines and tabs belong to a value that was made room for.
            ok(runStep("Board", "note", "t", "one\\n\\ttwo"))
            assertEquals(listOf("note[t, one\n\ttwo]"), board.ran)
        }
    }

    @Test
    fun anItemArgumentNamesExactlyOneReachableOption(): TestResult {
        val board = Board()
        val pick = board.action("moveCard", AgentArg("card", item = true, accepts = { it != "c6" }))
        return agentTest(
            via,
            allowing(),
            content = {
                BoardRoot(listOf(pick)) {
                    Card("c1", "Fix login")
                    Card("c2", "Fix logout")
                    Card("c3", "Same")
                    Card("c4", "Same")
                    Card("c5", "Ship it", Modifier.agentHidden())
                    Card("c6", "Not this")
                    Card(null, "Draft")
                    Card("c7", "Locked", Modifier.semantics { disabled() })
                    Card("c8", "Frozen", Modifier.semantics { this[InertKey] = true })
                }
            },
        ) {
            suspend fun refused(value: String, message: String) {
                val reply = act(runStep("Board", "moveCard", value))
                assertTrue(reply.isError && message in reply.text, reply.text)
            }
            refused("Nothing like it", "names no option")
            refused("Fix", "matches 2 options")
            refused("Same", "matches 2 options")
            refused("Ship it", "names no option")
            refused("c5", "names no option")
            refused("Not this", "is not a value it takes")
            refused("Draft", "without a value")
            refused("Locked", "names a disabled option")
            refused("Frozen", "names an option behind a modal")
            assertFalse("Nothing like it" in act(runStep("Board", "moveCard", "Nothing like it")).text)
            assertEquals(emptyList(), board.ran)
            ok(runStep("Board", "moveCard", "fix login"))
            ok(runStep("Board", "moveCard", "c2"))
            assertEquals(listOf("moveCard[c1]", "moveCard[c2]"), board.ran)
        }
    }

    @Test
    fun itTargetsAComponentThatIsEnabledAndInReach(): TestResult {
        val board = Board()
        var disabled by mutableStateOf(true)
        var modal by mutableStateOf(false)
        return agentTest(
            via,
            allowing(),
            content = {
                Column {
                    BoardRoot(
                        listOf(board.action("clear")),
                        if (disabled) Modifier.semantics { disabled() } else Modifier,
                    ) { Card("c1", "Fix login") }
                    Dialog(open = modal) { DialogContent { BasicText("Modal") } }
                }
            },
        ) {
            val option = act(runStep("Fix login", "clear"))
            assertTrue(option.isError && "run takes a component" in option.text, option.text)
            val off = act(runStep("Board", "clear"))
            assertTrue(off.isError && "is disabled" in off.text, off.text)
            disabled = false
            modal = true
            test.waitForIdle()
            val behind = act(runStep("Board", "clear"))
            assertTrue(behind.isError && "behind" in behind.text, behind.text)
            assertEquals(emptyList(), board.ran)
            modal = false
            test.waitForIdle()
            ok(runStep("Board", "clear"))
            assertEquals(listOf("clear[]"), board.ran)
        }
    }

    @Test
    fun aHiddenComponentIsNotFound(): TestResult {
        val board = Board()
        return agentTest(via, allowing(), content = { BoardRoot(listOf(board.action("clear")), Modifier.agentHidden()) }) {
            assertEquals("nothing on screen", snapshot())
            assertTrue(act(runStep("Board", "clear")).isError)
            assertEquals(emptyList(), board.ran)
        }
    }

    @Test
    fun aNameDeclaredTwiceIsNotOffered(): TestResult {
        val board = Board()
        return agentTest(
            via,
            allowing(),
            content = {
                Column {
                    BoardRoot(listOf(board.action("clear"))) {
                        Box(Modifier.size(20.dp).customPart(AgentPartRole.Part, "board").agentActions(listOf(board.action("clear"))))
                    }
                    BoardRoot(listOf(board.action("open"), board.action("open")), label = "Other")
                }
            },
        ) {
            assertFalse("run=" in snapshot(), snapshot())
            for (step in listOf(runStep("Board", "clear"), runStep("Other", "open"))) {
                val reply = act(step)
                assertTrue(reply.isError && "has no action" in reply.text, reply.text)
            }
            assertEquals(emptyList(), board.ran)
        }
    }

    @Test
    fun partsDeclareForTheirComponentAndOptionsDoNot(): TestResult {
        val board = Board()
        return agentTest(
            via,
            allowing(),
            content = {
                BoardRoot(emptyList()) {
                    Box(Modifier.size(20.dp).customPart(AgentPartRole.Part, "board").agentActions(listOf(board.action("clear"))))
                    Card("c1", "Fix login", Modifier.agentActions(listOf(board.action("open"))))
                }
            },
        ) {
            assertTrue("run=[clear]" in snapshot(), snapshot())
            assertTrue(act(runStep("Board", "open")).isError)
            ok(runStep("Board", "clear"))
            assertEquals(listOf("clear[]"), board.ran)
        }
    }

    @Test
    fun aComponentThatCannotBeToldApartTakesNoPermission(): TestResult {
        val board = Board()
        val everything = setOf("button.clear", "board.clear", "toast.clear", "dialog.clear")
        return agentTest(
            via,
            allowing(everything),
            content = {
                Column {
                    // Neither a spec nor a slot: nothing to name a permission after.
                    Box(Modifier.size(20.dp).agentLabel("Plain").agentActions(listOf(board.action("clear"))))
                    // A part of the app's own that calls itself after a shipped component inherits nothing from it.
                    Box(
                        Modifier.size(20.dp).customPart(AgentPartRole.Control, "button").agentLabel("Posing")
                            .agentActions(listOf(board.action("clear"))),
                    )
                }
            },
        ) {
            assertFalse("run=" in snapshot(), snapshot())
            assertTrue(act(runStep("Posing", "clear")).isError)
            assertTrue(act(runStep("Plain", "clear")).isError)
            assertEquals(emptyList(), board.ran)
        }
    }

    @Test
    fun aShippedSlotNamesItsFamily(): TestResult {
        val board = Board()
        val asked = mutableListOf<AgentStep>()
        return agentTest(
            via,
            allowing(setOf("button.clear"), asked),
            content = { Button({}, Modifier.agentLabel("Go").agentActions(listOf(board.action("clear")))) { BasicText("Go") } },
        ) {
            assertEquals("e1 button \"Go\" run=[clear]", snapshot())
            ok(runStep("Go", "clear"))
            assertEquals("button", asked.single().component)
            assertEquals(listOf("clear[]"), board.ran)
        }
    }

    @Test
    fun aStructuralRootBecomesALineOnlyWithAnActionToOffer() = agentScenes {
        val board = Board()
        fun screen(declare: Boolean): @androidx.compose.runtime.Composable () -> Unit = {
            val actions = if (declare) Modifier.agentActions(listOf(board.action("clear"))) else Modifier
            Accordion(actions.agentLabel("Settings")) {
                AccordionItem("a") {
                    AccordionHeader { AccordionTrigger(Modifier.agentLabel("Account")) { BasicText("Account") } }
                    AccordionPanel { BasicText("Panel") }
                }
            }
        }
        scene(via, content = screen(declare = true)) { assertEquals("e1 section \"Account\" =a closed", snapshot()) }
        scene(via, allowing(setOf("accordion.clear")), content = screen(declare = true)) {
            assertEquals("e1 accordion \"Settings\" run=[clear]\n  e2 section \"Account\" =a closed", snapshot())
            ok(runStep("Settings", "clear"))
            assertEquals(listOf("clear[]"), board.ran)
        }
    }

    @Test
    fun whatTheActionAnswersFailsTheStep(): TestResult {
        val board = Board()
        var thrown: Throwable? = null
        val boom = AgentAction(AgentActionSpec("open"), "Open") { throw checkNotNull(thrown) }
        return agentTest(via, allowing(), content = { BoardRoot(listOf(board.action("clear"), boom)) }) {
            board.answer = "the column is full\ne9 button"
            val refused = act(runStep("Board", "clear"))
            assertTrue(refused.isError && ": the column is full e9 button" in refused.text, refused.text)
            thrown = IllegalStateException("no such column\n${"x".repeat(400)}")
            val failed = act(runStep("Board", "open"))
            assertTrue(failed.isError && "IllegalStateException: no such column x" in failed.text, failed.text)
            assertTrue(failed.text.lines().first().length < 300, failed.text)
            thrown = CancellationException("stop")
            assertFailsWith<CancellationException> { act(runStep("Board", "open")) }
        }
    }

    @Test
    fun whatItChangesSaysAgent(): TestResult {
        var seen: ChangeSource? = null
        return agentTest(
            via,
            allowing(),
            content = {
                val count = rememberControllable<Int, Unit>(null, 0, onChange = { _, details -> seen = details.source })
                val add = AgentAction(AgentActionSpec("clear"), "Add") {
                    if (count.change(count.value + 1, Unit)) null else "refused"
                }
                BoardRoot(listOf(add), value = count.value.toString())
            },
        ) {
            val reply = ok(runStep("Board", "clear"))
            assertEquals(ChangeSource.Agent, seen)
            assertTrue("0 -> 1" in reply, reply)
        }
    }
}

class SemanticsActionsTest : ActionsTest(Via.Semantics)

class RegistryActionsTest : ActionsTest(Via.Registry)
