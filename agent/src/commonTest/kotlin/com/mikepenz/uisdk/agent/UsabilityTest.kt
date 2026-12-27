package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.button.Button
import com.mikepenz.uisdk.components.command.Command
import com.mikepenz.uisdk.components.command.CommandAction
import com.mikepenz.uisdk.components.dialog.Dialog
import com.mikepenz.uisdk.components.menu.Menu
import com.mikepenz.uisdk.components.switch.Switch
import com.mikepenz.uisdk.components.tabs.Tabs
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.compose.list.optionList
import com.mikepenz.uisdk.compose.list.optionListItem
import com.mikepenz.uisdk.compose.list.optionListItems
import com.mikepenz.uisdk.compose.list.rememberOptionList
import com.mikepenz.uisdk.compose.semantics.AgentItem
import com.mikepenz.uisdk.compose.semantics.agentLabel
import com.mikepenz.uisdk.compose.semantics.agentPart
import com.mikepenz.uisdk.core.list.ListOption
import kotlinx.coroutines.test.TestResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private class App {
    var tab by mutableStateOf("settings")
    var confirming by mutableStateOf(false)
    var palette by mutableStateOf(true)
    var attempts = 0
    var removed = "-"
}

@Composable
private fun Pages(app: App, via: Via) {
    Column {
        Tabs(value = Controlled(app.tab), onValueChange = { next, _ -> if (next != null) app.tab = next }) {
            TabsList {
                Row {
                    TabsTab("tasks", Modifier.named(via, "Tasks")) { BasicText("Tasks") }
                    TabsTab("settings", Modifier.named(via, "Settings")) { BasicText("Settings") }
                }
            }
            TabsPanel("tasks") {
                Column {
                    Button({}, Modifier.named(via, "New task")) { BasicText("New task") }
                    Button({ app.confirming = true }, Modifier.named(via, "Remove task")) { BasicText("Remove task") }
                }
            }
            TabsPanel("settings") { Switch(Modifier.size(20.dp).agentLabel("Dark theme")) {} }
        }
        Dialog(open = app.confirming, onOpenChange = { open, _ -> app.confirming = open }) {
            DialogContent { DialogClose(Modifier.named(via, "Keep it")) { BasicText("Keep it") } }
        }
    }
}

private val COMMANDS = listOf(CommandAction("new", "New task"), CommandAction("theme", "Toggle theme"))

@Composable
private fun Palette(app: App, via: Via, dismissible: Boolean = true, veto: Boolean = false) {
    Dialog(
        open = app.palette,
        onOpenChange = { open, details -> if (veto) details.cancel() else app.palette = open },
        dismissible = dismissible,
        onDismissAttempt = { app.attempts++ },
    ) {
        DialogContent {
            Column {
                DialogTitle(text = "Command palette") { BasicText("Command palette") }
                Command(items = COMMANDS) {
                    Column {
                        CommandInput(Modifier.width(200.dp).agentLabel("Search commands"))
                        CommandList { action -> CommandItem(action.value) { CommandItemText() } }
                    }
                }
            }
        }
    }
}

/** Rows with a menu each, which says what it offers while closed. */
@Composable
private fun Rows(app: App) {
    val list = rememberOptionList(listOf(ListOption("a", "Alpha"), ListOption("b", "Beta")))
    LazyColumn(Modifier.height(300.dp).optionList(list), list.listState) {
        optionListItems(list) { option ->
            Row(Modifier.optionListItem(list, option.value)) {
                BasicText(option.label)
                Menu(onAction = { action, _ -> app.removed = "${option.value} $action" }) {
                    MenuTrigger(
                        Modifier.semantics { contentDescription = "Actions for ${option.label}" }
                            .agentPart(items = { listOf(AgentItem("edit", "Edit"), AgentItem("delete", "Delete…")) }),
                    ) { BasicText("...") }
                    MenuContent {
                        Column {
                            MenuItem("edit", label = "Edit") { BasicText("Edit") }
                            MenuItem("delete", label = "Delete…") { BasicText("Delete…") }
                        }
                    }
                }
            }
        }
    }
}

/** An agent with nothing but the replies can still do its task. */
abstract class UsabilityTest(private val via: Via) {
    @Test
    fun controlsRevealedByAClosedModalAreListedWhenTheyWereNeverTold(): TestResult {
        val app = App()
        return agentTest(via, content = { Pages(app, via) }) {
            snapshot()
            val opened = ok(click("Tasks"), click("Remove task"))
            // The tab changed, though it is behind the dialog by now.
            assertTrue(Regex("changed: e1 .*Tasks").containsMatchIn(opened), opened)
            assertFalse("New task" in opened, opened)
            val closed = ok(click("Keep it"))
            assertTrue(Regex("appeared: e\\d+ button \"New task\"").containsMatchIn(closed), closed)
            assertTrue("button \"Remove task\"" in closed, closed)
            // Told once: opening and closing again says nothing about the page.
            ok(click("Remove task"))
            val again = ok(click("Keep it"))
            assertFalse("New task" in again, again)
            assertTrue("gone: " in again, again)
        }
    }

    @Test
    fun closeDismissesALayerAndWhatFillsIt() = agentScenes {
        for (on in listOf("Command palette", "command")) {
            val app = App()
            scene(via, content = { Palette(app, via) }) {
                val reply = ok(step(on, "close"))
                assertFalse(app.palette, "$on $reply")
                assertTrue("gone: " in reply, reply)
            }
        }
    }

    @Test
    fun aLayerThatRefusesStaysOpen() = agentScenes {
        val kept = App()
        scene(via, content = { Palette(kept, via, dismissible = false) }) {
            val reply = act(step("Command palette", "close"))
            assertTrue(reply.isError && "did not close" in reply.text, reply.text)
            assertTrue(kept.palette)
            assertEquals(1, kept.attempts)
        }
        val vetoed = App()
        scene(via, content = { Palette(vetoed, via, veto = true) }) {
            val reply = act(step("command", "close"))
            assertTrue(reply.isError && "did not close" in reply.text, reply.text)
            assertTrue(vetoed.palette)
        }
    }

    @Test
    fun aButtonDoesNotCloseTheDialogItIsIn(): TestResult {
        val app = App().apply { confirming = true }
        return agentTest(via, content = { Pages(app, via) }) {
            val reply = act(step("Keep it", "close"))
            assertTrue(reply.isError && "does not close" in reply.text, reply.text)
            assertTrue(app.confirming)
        }
    }

    @Test
    fun aMenuClosedAgainIsNotGone(): TestResult {
        val app = App()
        return agentTest(via, content = { Rows(app) }) {
            ok(step("Actions for Beta", "open"))
            val reply = ok(step("Actions for Beta", "close"))
            assertFalse("gone:" in reply, reply)
            assertTrue(Regex("changed: e\\d+ \"Actions for Beta\" open -> closed").containsMatchIn(reply), reply)
        }
    }

    @Test
    fun declaredItemsOfAClosedMenuAreFoundAndPressed(): TestResult {
        val app = App()
        return agentTest(via, content = { Rows(app) }) {
            assertFalse("Delete" in snapshot(), snapshot())
            val found = query("{\"text\":\"delete\"}")
            assertTrue("menu \"Actions for Beta > Delete…\"" in found, found)
            // A query opens nothing.
            assertFalse(" open" in query("{\"kind\":\"menu\"}"), found)
            ok(click("Actions for Beta > Delete…"))
            assertEquals("b delete", app.removed)
        }
    }

    @Test
    fun aQueryForAKindShowsItsOptions(): TestResult {
        val app = App()
        return agentTest(via, content = { Pages(app, via) }) {
            val found = query("{\"kind\":\"tabs\"}")
            assertTrue("[Tasks|*Settings]" in found, found)
        }
    }

    @Test
    fun aControlThatBecomesUsableSaysSo(): TestResult {
        var ready by mutableStateOf(false)
        return agentTest(via, content = {
            Column {
                Button({ ready = true }, Modifier.named(via, "Load")) { BasicText("Load") }
                Button({}, Modifier.named(via, "Send"), disabled = !ready) { BasicText("Send") }
            }
        }) {
            val reply = ok(click("Load"))
            assertTrue("\"Send\" disabled -> enabled" in reply, reply)
        }
    }

    @Test
    fun aChangeNamesWhatChanged(): TestResult {
        val app = App()
        return agentTest(via, content = { Pages(app, via) }) {
            val reply = ok(step("Dark theme", "toggle"))
            assertTrue("\"Dark theme\" off -> on" in reply, reply)
        }
    }
}

class SemanticsUsabilityTest : UsabilityTest(Via.Semantics)

class RegistryUsabilityTest : UsabilityTest(Via.Registry)
