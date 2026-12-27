@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.accordion.Accordion
import com.mikepenz.uisdk.components.button.Button
import com.mikepenz.uisdk.components.dialog.Dialog
import com.mikepenz.uisdk.components.otpinput.OtpInput
import com.mikepenz.uisdk.components.overlay.OverlayModal
import com.mikepenz.uisdk.components.passwordinput.PasswordInput
import com.mikepenz.uisdk.components.popover.Popover
import com.mikepenz.uisdk.components.radio.RadioGroup
import com.mikepenz.uisdk.components.select.Select
import com.mikepenz.uisdk.compose.semantics.AgentArg
import com.mikepenz.uisdk.compose.semantics.AgentItem
import com.mikepenz.uisdk.compose.semantics.AgentPartRole
import com.mikepenz.uisdk.compose.semantics.AgentScope
import com.mikepenz.uisdk.compose.semantics.agentActions
import com.mikepenz.uisdk.compose.semantics.agentConfirm
import com.mikepenz.uisdk.compose.semantics.agentHidden
import com.mikepenz.uisdk.compose.semantics.agentLabel
import com.mikepenz.uisdk.compose.semantics.agentPart
import com.mikepenz.uisdk.compose.semantics.agentSecret
import com.mikepenz.uisdk.core.list.ListOption
import kotlinx.coroutines.test.TestResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private val ENABLED = setOf(
    "board.moveCard",
    "board.clear",
    "board.wipe",
    "popover.clear",
    "dialog.clear",
    "accordion.clear",
    "select.choose",
    "select.clear",
)

private val FRUIT = listOf(ListOption("a", "Apple"), ListOption("b", "Banana"), ListOption("c", "Cherry"))

/** Where a secret can sit around or inside a component. */
private enum class Secret {
    None,
    Itself,
    Around,
    Scope,
    Part,
    Option,
    HiddenPart,
    PasswordField,
    PopoverContent,
    DialogContent,
}

@Composable
private fun Secretive(board: Board, secret: Secret) {
    fun mark(at: Secret): Modifier = if (secret == at) Modifier.agentSecret() else Modifier

    @Composable
    fun Root() {
        BoardRoot(listOf(board.action("clear")), mark(Secret.Itself)) {
            Card("c1", "Fix login", mark(Secret.Option))
            if (secret == Secret.Part) Box(Modifier.size(20.dp).agentSecret())
            if (secret == Secret.HiddenPart) Box(Modifier.size(20.dp).agentHidden().agentSecret())
            if (secret == Secret.PasswordField) {
                PasswordInput { PasswordInputControl(Modifier.width(100.dp)) }
            }
        }
    }

    Column(mark(Secret.Around)) {
        when (secret) {
            Secret.Scope -> AgentScope(secret = true) { Root() }
            // The trigger's actions belong to a component whose other half is drawn elsewhere.
            Secret.PopoverContent -> Popover(defaultOpen = true) {
                PopoverTrigger(Modifier.agentLabel("Board").agentActions(listOf(board.action("clear")))) { BasicText("Board") }
                PopoverContent { Box(Modifier.size(20.dp).agentSecret()) }
            }
            Secret.DialogContent -> Dialog(defaultOpen = true) {
                DialogContent(Modifier.agentLabel("Board").agentActions(listOf(board.action("clear")))) {
                    PasswordInput { PasswordInputControl(Modifier.width(100.dp)) }
                }
            }
            else -> Root()
        }
    }
}

/** What an approval can be overtaken by. */
private class Changing {
    var board by mutableStateOf("Board")
    var card by mutableStateOf("Fix login")
    var actionLabel by mutableStateOf("Move card")
    var alwaysAsks by mutableStateOf(false)
    var declared by mutableStateOf(true)
    var secret by mutableStateOf(false)
    var confirm by mutableStateOf(false)
    var disabled by mutableStateOf(false)
    var value by mutableStateOf("1")
    var selected by mutableStateOf(false)
    var noArguments by mutableStateOf(false)
    var refusing by mutableStateOf(false)
    var modal by mutableStateOf(false)
}

/** Secrets, confirmation and what happens while the person is asked. */
abstract class ActionSafetyTest(private val via: Via) {
    @Test
    fun nothingRunsOnOrAroundASecret() = agentScenes {
        for (secret in Secret.entries) {
            val board = Board()
            val asked = mutableListOf<AgentStep>()
            val policy = AgentPolicy(allow = { asked += it; true }, actions = ENABLED)
            scene(via, policy, content = { Secretive(board, secret) }) {
                val screen = snapshot()
                val reply = act(runStep("Board", "clear"))
                if (secret == Secret.None) {
                    assertTrue("run=[clear]" in screen, screen)
                    assertFalse(reply.isError, reply.text)
                    assertEquals(listOf("clear[]"), board.ran)
                } else {
                    assertFalse("run=" in screen, "$secret\n$screen")
                    assertTrue(reply.isError && "has no action" in reply.text, "$secret: ${reply.text}")
                    assertEquals(emptyList(), board.ran, "$secret")
                    assertEquals(emptyList(), asked, "$secret")
                }
            }
        }
    }

    /** Runs `clear`, or `moveCard` of [card], on [content], first without a policy to ask and then with one. */
    private suspend fun AgentScenes.guarded(
        board: Board,
        reason: String?,
        content: @Composable () -> Unit,
        step: String = runStep("Board", "clear"),
    ) {
        scene(via, AgentPolicy(actions = ENABLED), content = content) {
            val reply = act(step)
            if (reason == null) {
                assertFalse(reply.isError, reply.text)
            } else {
                assertTrue(reply.isError && "needs a person" in reply.text && reason in reply.text, reply.text)
                assertEquals(emptyList(), board.ran)
            }
        }
        if (reason == null) return
        board.ran.clear()
        val asked = mutableListOf<String?>()
        var answer = false
        scene(via, AgentPolicy(allow = { asked += it.confirm; answer }, actions = ENABLED), content = content) {
            val refused = act(step)
            assertTrue(refused.isError && "not approved" in refused.text, refused.text)
            assertEquals(emptyList(), board.ran)
            answer = true
            ok(step)
            assertEquals(1, board.ran.size)
            assertEquals(listOf<String?>(reason, reason), asked)
        }
    }

    @Test
    fun anActionThatAlwaysAsksSaysItsLabel() = agentScenes {
        val named = Board()
        guarded(named, "Delete everything", { BoardRoot(listOf(named.action("clear", label = "Delete everything", confirm = true))) })
        val unnamed = Board()
        guarded(unnamed, "clear", { BoardRoot(listOf(unnamed.action("clear", label = null, confirm = true))) })
    }

    @Test
    fun aMarkInsideAroundOrHiddenInTheComponentAsks() = agentScenes {
        val nested = Board()
        guarded(nested, "Deletes", {
            BoardRoot(listOf(nested.action("clear"))) {
                Button({}, Modifier.agentConfirm("Deletes").agentLabel("Delete")) { BasicText("Delete") }
            }
        })
        val around = Board()
        guarded(around, "Shared board", {
            Column(Modifier.agentConfirm("Shared board")) { BoardRoot(listOf(around.action("clear"))) }
        })
        val hidden = Board()
        guarded(hidden, "a hidden part needs approval", {
            BoardRoot(listOf(hidden.action("clear"))) { Box(Modifier.size(20.dp).agentHidden().agentConfirm("Deletes")) }
        })
        val several = Board()
        guarded(several, "Shared board; Deletes", {
            Column(Modifier.agentConfirm("Shared board")) {
                BoardRoot(listOf(several.action("clear"))) { Box(Modifier.size(20.dp).agentConfirm("Deletes").agentLabel("Delete")) }
            }
        })
    }

    @Test
    fun whatASectionsPanelHoldsCountsForItsTrigger() = agentScenes {
        fun section(board: Board, mark: Modifier): @Composable () -> Unit = {
            Accordion(defaultValue = "a") {
                AccordionItem("a") {
                    AccordionHeader {
                        AccordionTrigger(Modifier.agentLabel("Board").agentActions(listOf(board.action("clear")))) { BasicText("Board") }
                    }
                    // No line of its own, only a mark.
                    AccordionPanel { Box(mark.size(20.dp)) }
                }
            }
        }
        val marked = Board()
        guarded(marked, "Deletes", section(marked, Modifier.agentConfirm("Deletes")))
        val secret = Board()
        scene(via, AgentPolicy(actions = ENABLED), content = section(secret, Modifier.agentSecret())) {
            assertFalse("run=" in snapshot(), snapshot())
            assertTrue(act(runStep("Board", "clear")).isError)
            assertEquals(emptyList(), secret.ran)
        }
    }

    @Test
    fun aMarkedOptionAsksWhenTheActionNamesOrChangesIt() = agentScenes {
        val pick = AgentArg("card", item = true)
        fun board(mark: Modifier, inside: @Composable () -> Unit = {}): Pair<Board, @Composable () -> Unit> {
            val board = Board()
            return board to {
                BoardRoot(listOf(board.action("clear"), board.action("moveCard", pick))) {
                    Card("c1", "Fix login")
                    Card("c2", "Write docs", mark.agentConfirm("Keeps the docs"), content = inside)
                }
            }
        }
        // Neither named nor anything the action would change.
        board(Modifier).let { (board, content) -> guarded(board, null, content) }
        board(Modifier).let { (board, content) -> guarded(board, null, content, runStep("Board", "moveCard", "Fix login")) }
        board(Modifier).let { (board, content) -> guarded(board, "Keeps the docs", content, runStep("Board", "moveCard", "Write docs")) }
        board(Modifier.semantics { selected = true }).let { (board, content) -> guarded(board, "Keeps the docs", content) }
        board(Modifier.semantics { toggleableState = ToggleableState.On }).let { (board, content) ->
            guarded(board, "Keeps the docs", content)
        }
        board(Modifier.semantics { toggleableState = ToggleableState.Indeterminate }).let { (board, content) ->
            guarded(board, "Keeps the docs", content)
        }
        board(Modifier.semantics { stateDescription = "Expanded" }).let { (board, content) ->
            guarded(board, "Keeps the docs", content)
        }
        board(Modifier) { Box(Modifier.size(10.dp).agentLabel("Done").semantics { toggleableState = ToggleableState.On }) }.let { (board, content) ->
            guarded(board, "Keeps the docs", content)
        }
    }

    @Test
    fun aControlInsideAnOptionAsksWithItsOwnReason() = agentScenes {
        val board = Board()
        guarded(board, "Deletes the card", {
            BoardRoot(listOf(board.action("clear"))) {
                Card("c1", "Fix login") {
                    Button({}, Modifier.agentConfirm("Deletes the card").agentLabel("Delete")) { BasicText("Delete") }
                }
            }
        })
    }

    @Test
    fun aMarkInsideAnOptionIsNotTakenForTheOptionsOwn() = agentScenes {
        val board = Board()
        guarded(board, "Deletes", {
            BoardRoot(listOf(board.action("clear"))) {
                Card("c1", "Fix login", Modifier.agentConfirm("Deletes")) {
                    Button({}, Modifier.agentConfirm("Deletes").agentLabel("Delete")) { BasicText("Delete") }
                }
            }
        })
    }

    @Test
    fun marksOfDataItemsAskTheSameWay() = agentScenes {
        fun items(selected: Boolean) = listOf(AgentItem("a", "Alpha"), AgentItem("b", "Beta", selected = selected, confirm = "Bills you"))

        fun content(board: Board, selected: Boolean, allItems: Boolean): @Composable () -> Unit = {
            Box(
                Modifier.size(20.dp).customPart(AgentPartRole.Region, "board").agentLabel("Board")
                    .agentPart(items = { items(selected) })
                    .agentActions(listOf(board.action("wipe", allItems = allItems))),
            )
        }
        val wipe = runStep("Board", "wipe")
        val untouched = Board()
        guarded(untouched, null, content(untouched, selected = false, allItems = false), wipe)
        val selected = Board()
        guarded(selected, "Bills you", content(selected, selected = true, allItems = false), wipe)
        val all = Board()
        guarded(all, "Bills you", content(all, selected = false, allItems = true), wipe)
    }

    @Test
    fun aChosenDataItemInAPopupInsideAsks() = agentScenes {
        fun content(board: Board, selected: Boolean): @Composable () -> Unit = {
            BoardRoot(listOf(board.action("clear"))) {
                Popover(defaultOpen = true) {
                    PopoverTrigger { BasicText("Plans") }
                    PopoverContent {
                        Box(
                            Modifier.size(20.dp).customPart(AgentPartRole.Group, "plans").agentLabel("Plans")
                                .agentPart(items = { listOf(AgentItem("b", "Beta", selected = selected, confirm = "Bills you")) }),
                        )
                    }
                }
            }
        }
        val chosen = Board()
        guarded(chosen, "Bills you", content(chosen, selected = true))
        val left = Board()
        guarded(left, null, content(left, selected = false))
    }

    @Test
    fun anOptionShownAsSelectedAsksEvenWhenItsDataDoesNotSaySo() = agentScenes {
        val board = Board()
        guarded(board, "Bills you", {
            Column(
                Modifier.customPart(AgentPartRole.Region, "board").agentLabel("Board")
                    .agentPart(items = { listOf(AgentItem("b", "Beta", confirm = "Bills you")) })
                    .agentActions(listOf(board.action("wipe"))),
            ) {
                Card("b", "Beta", Modifier.semantics { selected = true })
            }
        }, runStep("Board", "wipe"))
    }

    @Test
    fun anActionOnEveryItemIsRefusedWhenTheyCannotAllBeListed(): TestResult {
        val board = Board()
        val asked = mutableListOf<AgentStep>()
        return agentTest(
            via,
            AgentPolicy(allow = { asked += it; true }, actions = ENABLED),
            content = { BoardRoot(listOf(board.action("wipe", allItems = true))) { Card("c1", "Fix login") } },
        ) {
            val reply = act(runStep("Board", "wipe"))
            assertTrue(reply.isError && "not all of them can be listed" in reply.text, reply.text)
            assertEquals(emptyList(), board.ran)
            assertEquals(emptyList(), asked)
        }
    }

    @Test
    fun aDataItemThatIsNotComposedCannotBeNamed(): TestResult {
        val board = Board()
        return agentTest(
            via,
            AgentPolicy(actions = ENABLED),
            content = {
                Box(
                    Modifier.size(20.dp).customPart(AgentPartRole.Region, "board").agentLabel("Board")
                        .agentPart(items = { listOf(AgentItem("far", "Far down")) })
                        .agentActions(listOf(board.action("moveCard", AgentArg("card", item = true)))),
                )
            },
        ) {
            val reply = act(runStep("Board", "moveCard", "Far down"))
            assertTrue(reply.isError && "not shown" in reply.text, reply.text)
            assertEquals(emptyList(), board.ran)
        }
    }

    /** A board whose root has no line: its button declares for it, and [beside] is another of its parts. */
    @Composable
    private fun Rootless(board: Board, beside: Modifier) {
        Column(Modifier.customPart(AgentPartRole.Part, "board")) {
            Button(
                {},
                Modifier.customPart(AgentPartRole.Control, "board", "button").agentLabel("Board")
                    .agentActions(listOf(board.action("clear"))),
            ) { BasicText("Board") }
            Box(beside.size(20.dp).customPart(AgentPartRole.Part, "board"))
        }
    }

    /** A popover whose content declares the actions, opened by a trigger that holds [inTrigger]. */
    @Composable
    private fun FromTrigger(board: Board, inTrigger: Modifier) {
        Popover(defaultOpen = true) {
            PopoverTrigger(Modifier.agentLabel("Open")) { Box(inTrigger.size(20.dp)) }
            PopoverContent(Modifier.agentLabel("Board").agentActions(listOf(board.action("clear")))) { BasicText("x") }
        }
    }

    @Test
    fun theOtherPartsOfTheComponentCountToo() = agentScenes {
        val rootless = Board()
        guarded(rootless, "Deletes", { Rootless(rootless, Modifier.agentConfirm("Deletes")) })
        val open = Board()
        guarded(open, null, { Rootless(open, Modifier) })
        val trigger = Board()
        guarded(trigger, null, { FromTrigger(trigger, Modifier) })

        val beside = Board()
        notOffered(beside) { Rootless(beside, Modifier.agentSecret()) }
        val inTrigger = Board()
        notOffered(inTrigger) { FromTrigger(inTrigger, Modifier.agentSecret()) }
    }

    @Test
    fun nothingRunsInsideAPasswordOrCodeComponent() = agentScenes {
        @Composable
        fun Inside(board: Board) {
            Button({}, Modifier.agentLabel("Board").agentActions(listOf(board.action("clear")))) { BasicText("Board") }
        }
        val password = Board()
        notOffered(password) {
            PasswordInput {
                PasswordInputControl(Modifier.width(100.dp))
                Inside(password)
            }
        }
        val code = Board()
        notOffered(code) { OtpInput(maxLength = 4) { Inside(code) } }
        val own = Board()
        notOffered(own) {
            Column(Modifier.customPart(AgentPartRole.Region, "vault", "password").agentLabel("Vault")) {
                BoardRoot(listOf(own.action("clear")))
            }
        }
        val opened = Board()
        notOffered(opened) {
            Column(Modifier.customPart(AgentPartRole.Region, "vault", "otp").agentLabel("Vault")) {
                Popover(defaultOpen = true) {
                    PopoverTrigger { BasicText("Open") }
                    PopoverContent { BoardRoot(listOf(opened.action("clear"))) }
                }
            }
        }
    }

    /** With `clear` enabled for every component of [content], it is neither listed nor runs. */
    private suspend fun AgentScenes.notOffered(board: Board, content: @Composable () -> Unit) {
        val asked = mutableListOf<AgentStep>()
        val actions = ENABLED + setOf("button.clear", "vault.clear")
        scene(via, AgentPolicy(allow = { asked += it; true }, actions = actions), content = content) {
            val screen = snapshot()
            assertFalse("run=" in screen, screen)
            val reply = act(runStep("Board", "clear"))
            assertTrue(reply.isError && "has no action" in reply.text, reply.text)
            assertEquals(emptyList(), board.ran)
            assertEquals(emptyList(), asked)
        }
    }

    /** Runs `moveCard` with a policy that, while asked, does [overtake]. */
    private suspend fun AgentScenes.overtaken(overtake: (Changing) -> Unit, message: String) {
        val board = Board()
        val c = Changing()
        val policy = AgentPolicy(allow = { overtake(c); true }, actions = ENABLED)
        scene(
            via,
            policy,
            content = {
                val refusing = c.refusing
                val args = listOf(AgentArg("card", item = true, accepts = { !refusing })).filterNot { c.noArguments }
                val actions = listOf(
                    board.action("moveCard", *args.toTypedArray(), label = c.actionLabel, confirm = c.alwaysAsks),
                )
                val secret = if (c.secret) Modifier.agentSecret() else Modifier
                val off = if (c.disabled) Modifier.semantics { disabled() } else Modifier
                BoardRoot(if (c.declared) actions else emptyList(), off, label = c.board, value = c.value) {
                    Card("c1", c.card, Modifier.semantics { selected = c.selected })
                    if (c.secret) Box(Modifier.size(20.dp).then(secret))
                    if (c.confirm) Box(Modifier.size(20.dp).agentConfirm("Now it deletes").agentLabel("Delete"))
                }
                Dialog(open = c.modal) { DialogContent { BasicText("Modal") } }
            },
        ) {
            val reply = act(runStep("Board", "moveCard", "c1"))
            if (message.isEmpty()) {
                assertFalse(reply.isError, reply.text)
                assertEquals(listOf("moveCard[c1]"), board.ran)
            } else {
                assertTrue(reply.isError && message in reply.text, "$message: ${reply.text}")
                assertEquals(emptyList(), board.ran, reply.text)
            }
        }
    }

    @Test
    fun whatWasApprovedIsWhatRuns() = agentScenes {
        overtaken({}, "")
        overtaken({ it.value = "2" }, "changed while waiting")
        overtaken({ it.board = "Other board" }, "changed while waiting")
        overtaken({ it.card = "Delete login" }, "changed while waiting")
        overtaken({ it.selected = true }, "changed while waiting")
        overtaken({ it.actionLabel = "Delete card" }, "changed while waiting")
        overtaken({ it.alwaysAsks = true }, "changed while waiting")
        overtaken({ it.confirm = true }, "changed while waiting")
        overtaken({ it.declared = false }, "has no action")
        overtaken({ it.secret = true }, "has no action")
        overtaken({ it.disabled = true }, "is disabled")
        overtaken({ it.noArguments = true }, "changed while waiting")
        overtaken({ it.refusing = true }, "is not a value it takes")
        overtaken({ it.modal = true }, "behind a modal")
    }

    @Test
    fun aModalThatOpensWhileAskingStopsTheAction(): TestResult {
        val board = Board()
        var modal by mutableStateOf(false)
        val policy = AgentPolicy(
            allow = {
                modal = true
                true
            },
            actions = ENABLED,
        )
        return agentTest(via, policy, content = {
            Column {
                BoardRoot(listOf(board.action("clear")))
                Dialog(open = modal) { DialogContent { BasicText("Modal") } }
            }
        }) {
            val reply = act(runStep("Board", "clear"))
            assertTrue(reply.isError && "is behind a modal" in reply.text, reply.text)
            assertEquals(emptyList(), board.ran)
        }
    }

    @Test
    fun aPolicyThatDropsTheActionWhileAskingStopsIt(): TestResult {
        val board = Board()
        var agent: UiAgent? = null
        val policy = AgentPolicy(
            allow = {
                checkNotNull(agent).policy = AgentPolicy()
                true
            },
            actions = ENABLED,
        )
        return agentTest(via, policy, content = { BoardRoot(listOf(board.action("clear"))) }) {
            agent = this.agent
            val reply = act(runStep("Board", "clear"))
            assertTrue(reply.isError && "has no action" in reply.text, reply.text)
            assertEquals(emptyList(), board.ran)
        }
    }

    @Test
    fun aHiddenOptionIsNotToldFromTheDataEither(): TestResult {
        val picker = Picker()
        val asked = mutableListOf<AgentStep>()
        return agentTest(
            via,
            AgentPolicy(allow = { asked += it; true }, actions = ENABLED),
            content = {
                Column {
                    Picking(picker, banana = { copy(agentHidden = true) })
                }
            },
        ) {
            picker.open = true
            test.waitForIdle()
            val reply = act(runStep("Fruit", "choose", "Banana"))
            assertTrue(reply.isError && "names no option" in reply.text && "Banana\"" !in reply.text, reply.text)
            val open = snapshot()
            assertFalse("Banana" in open, open)
            assertTrue("Cherry" in open, open)
            assertFalse("Banana" in query("{\"text\":\"an\"}"))
            assertEquals(emptyList(), picker.board.ran)
            assertEquals(emptyList(), asked)
        }
    }

    @Test
    fun thePersonIsAskedWithTheLabelsOfWhatAValueStandsFor(): TestResult {
        val board = Board()
        val asked = mutableListOf<AgentStep>()
        val move = board.action("moveCard", AgentArg("card", item = true), AgentArg("column", rest = true))
        return agentTest(
            via,
            AgentPolicy(allow = { asked += it; true }, actions = ENABLED),
            content = { BoardRoot(listOf(move)) { Card("c1", "Fix login") } },
        ) {
            ok(runStep("Board", "moveCard", "c1", "done"))
            assertEquals(listOf("c1", "done"), asked.single().values)
            assertEquals(listOf("Fix login", "done"), asked.single().labels)
        }
    }

    @Test
    fun aSetIsAskedWithLabelsAndNeverForSecrets() = agentScenes {
        val asked = mutableListOf<AgentStep>()
        var chosen = ""

        @Composable
        fun Sizes(label: String, modifier: Modifier) {
            RadioGroup<String>(onValueChange = { next, _ -> chosen = next.orEmpty() }) {
                Column {
                    Radio("s-1", modifier.named(via, "Small")) { BasicText("Small") }
                    Radio("s-2", Modifier.named(via, "Large")) { BasicText("Large") }
                }
            }
        }
        for ((modifier, labels) in listOf(Modifier to listOf("Small"), Modifier.agentSecret() to listOf("[redacted]"))) {
            asked.clear()
            chosen = ""
            scene(via, AgentPolicy(allow = { asked += it; true }), content = { Sizes("Size", modifier) }) {
                ok(set("radio-group", str("s-1")))
                assertEquals(listOf("s-1"), asked.first().values)
                assertEquals(labels, asked.first().labels)
                assertEquals("s-1", chosen)
            }
        }
        asked.clear()
        scene(
            via,
            AgentPolicy(allow = { asked += it; true }),
            content = { Box(Modifier.agentSecret()) { Sizes("Size", Modifier) } },
        ) {
            ok(set("radio-group", str("s-1")))
            assertEquals(listOf("[redacted]"), asked.first().values)
            assertEquals(listOf("[redacted]"), asked.first().labels)
        }
    }

    @Test
    fun aValueThatStandsForSomethingElseAfterApprovalIsNotPressed(): TestResult {
        var label by mutableStateOf("Free plan")
        var chosen = ""
        val policy = AgentPolicy(
            allow = {
                label = "Paid plan"
                true
            },
        )
        return agentTest(via, policy, content = {
            RadioGroup<String>(onValueChange = { next, _ -> chosen = next.orEmpty() }) {
                Radio("plan", Modifier.named(via, label)) { BasicText(label) }
            }
        }) {
            val reply = act(set("radio-group", str("plan")))
            assertTrue(reply.isError && "changed while waiting" in reply.text, reply.text)
            assertEquals("", chosen)
        }
    }

    // Options in a closed popup.

    private class Picker {
        val board = Board()
        var open by mutableStateOf(false)
        val opened = mutableListOf<Boolean>()
    }

    @Composable
    private fun Picking(picker: Picker, trigger: Modifier = Modifier, banana: ListOption<String>.() -> ListOption<String> = { this }, modal: OverlayModal? = null) {
        val choose = picker.board.action("choose", AgentArg("fruit", item = true))
        Select(
            items = FRUIT.map { if (it.value == "b") it.banana() else it },
            modal = modal,
            open = picker.open,
            onOpenChange = { next, _ ->
                picker.open = next
                picker.opened += next
            },
        ) {
            SelectTrigger(trigger.agentLabel("Fruit").agentActions(listOf(choose))) { BasicText("Fruit") }
            SelectContent {
                SelectList { option ->
                    SelectItem(option.value) { SelectItemText() }
                }
            }
        }
    }

    private val chooseBanana = runStep("Fruit", "choose", "Banana")

    @Test
    fun aClosedPopupIsOpenedForTheOptionAndClosedAgain(): TestResult {
        val picker = Picker()
        val asked = mutableListOf<String>()
        return agentTest(via, AgentPolicy(allow = { asked += it.action; true }, actions = ENABLED), content = { Picking(picker) }) {
            assertTrue("run=[choose(fruit)]" in snapshot(), snapshot())
            ok(chooseBanana)
            assertEquals(listOf("choose[b]"), picker.board.ran)
            // Opening is asked about as a step of its own.
            assertEquals(listOf("open", "run"), asked)
            assertEquals(listOf(true, false), picker.opened)
        }
    }

    @Test
    fun aPopupThatCoversItsOwnTriggerStillTakesTheAction(): TestResult {
        val picker = Picker()
        return agentTest(via, AgentPolicy(actions = ENABLED), content = { Picking(picker, modal = OverlayModal.True) }) {
            ok(chooseBanana)
            assertEquals(listOf("choose[b]"), picker.board.ran)
            assertFalse(picker.open)
        }
    }

    @Test
    fun aRefusalOpensNothingOrClosesWhatWasOpened(): TestResult {
        val picker = Picker()
        var refused = "open"
        return agentTest(via, AgentPolicy(allow = { it.action != refused }, actions = ENABLED), content = { Picking(picker) }) {
            assertTrue(act(chooseBanana).isError)
            assertEquals(emptyList(), picker.opened)
            refused = "run"
            assertTrue(act(chooseBanana).isError)
            assertEquals(listOf(true, false), picker.opened)
            assertEquals(emptyList(), picker.board.ran)
        }
    }

    @Test
    fun aDisabledComponentIsNeitherOpenedNorAskedAbout(): TestResult {
        val picker = Picker()
        val asked = mutableListOf<AgentStep>()
        val policy = AgentPolicy(allow = { asked += it; true }, actions = ENABLED)
        return agentTest(via, policy, content = { Picking(picker, Modifier.semantics { disabled() }) }) {
            val reply = act(chooseBanana)
            assertTrue(reply.isError && "is disabled" in reply.text, reply.text)
            assertEquals(emptyList(), picker.opened)
            assertEquals(emptyList(), asked)
        }
    }

    @Test
    fun aMarkedTriggerIsNotOpenedWithoutAPerson(): TestResult {
        val picker = Picker()
        return agentTest(via, AgentPolicy(actions = ENABLED), content = { Picking(picker, Modifier.agentConfirm("Spends money")) }) {
            val reply = act(chooseBanana)
            assertTrue(reply.isError && "needs a person" in reply.text, reply.text)
            assertEquals(emptyList(), picker.opened)
            assertEquals(emptyList(), picker.board.ran)
        }
    }

    @Test
    fun aMarkOnAnOptionInThePopupAsksWhenItIsNamed(): TestResult {
        val picker = Picker()
        val content = @Composable { Picking(picker, banana = { copy(agentConfirm = "Bananas cost extra") }) }
        return agentTest(via, AgentPolicy(actions = ENABLED), content = content) {
            val reply = act(chooseBanana)
            assertTrue(reply.isError && "Bananas cost extra" in reply.text, reply.text)
            assertEquals(emptyList(), picker.board.ran)
            assertFalse(picker.open)
            // Another option of the same list asks nothing.
            ok(runStep("Fruit", "choose", "Cherry"))
            assertEquals(listOf("choose[c]"), picker.board.ran)
        }
    }

    @Test
    fun aTriggerThatChangedWhileAskingIsNotPressedAgain(): TestResult {
        val picker = Picker()
        var marked by mutableStateOf(false)
        val policy = AgentPolicy(
            allow = {
                if (it.action == "run") {
                    marked = true
                    picker.open = false
                }
                true
            },
            actions = ENABLED,
        )
        return agentTest(via, policy, content = { Picking(picker, if (marked) Modifier.agentConfirm("Spends money") else Modifier) }) {
            assertTrue(act(chooseBanana).isError)
            assertEquals(listOf(true), picker.opened)
            assertEquals(emptyList(), picker.board.ran)
        }
    }

    @Test
    fun aDialogThatClosedThePopupWhileAskingDoesNotStopTheAction(): TestResult {
        val picker = Picker()
        val policy = AgentPolicy(
            allow = {
                if (it.action == "run") picker.open = false
                true
            },
            actions = ENABLED,
        )
        return agentTest(via, policy, content = { Picking(picker) }) {
            ok(chooseBanana)
            assertEquals(listOf("choose[b]"), picker.board.ran)
            assertFalse(picker.open)
        }
    }
}

class SemanticsActionSafetyTest : ActionSafetyTest(Via.Semantics)

class RegistryActionSafetyTest : ActionSafetyTest(Via.Registry)
