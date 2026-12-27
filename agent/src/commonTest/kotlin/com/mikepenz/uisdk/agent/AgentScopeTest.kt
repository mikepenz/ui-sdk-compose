@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import com.mikepenz.uisdk.components.alertdialog.AlertDialog
import com.mikepenz.uisdk.components.alertdialog.CONFIRM_VALUE
import com.mikepenz.uisdk.components.button.Button
import com.mikepenz.uisdk.components.dialog.Dialog
import com.mikepenz.uisdk.components.drawer.Drawer
import com.mikepenz.uisdk.components.input.Input
import com.mikepenz.uisdk.components.menu.Menu
import com.mikepenz.uisdk.components.menu.MenuSub
import com.mikepenz.uisdk.components.overlay.ConfirmOptions
import com.mikepenz.uisdk.components.overlay.OverlayHost
import com.mikepenz.uisdk.components.overlay.Overlays
import com.mikepenz.uisdk.components.popover.Popover
import com.mikepenz.uisdk.components.select.Select
import com.mikepenz.uisdk.components.toast.ToastOptions
import com.mikepenz.uisdk.components.toast.ToastRegion
import com.mikepenz.uisdk.components.toast.Toaster
import com.mikepenz.uisdk.compose.layer.LocalLayerHost
import com.mikepenz.uisdk.compose.popup.PopupContent
import com.mikepenz.uisdk.compose.popup.rememberPopup
import com.mikepenz.uisdk.compose.semantics.AgentScope
import com.mikepenz.uisdk.compose.semantics.agentConfirm
import com.mikepenz.uisdk.compose.semantics.agentLabel
import com.mikepenz.uisdk.compose.semantics.agentSecret
import com.mikepenz.uisdk.core.list.ListOption
import com.mikepenz.uisdk.core.popup.popoverPreset
import kotlinx.coroutines.test.TestResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private val COLORS = listOf(ListOption("r", "Red"), ListOption("g", "Green"))

/** A popup declared inside an [AgentScope]; the ones up to [Bindings] have no trigger, input or anchor. */
private enum class Scoped {
    Dialog,
    AlertDialog,
    Drawer,
    Popover,
    Bindings,
    TriggeredDialog,
    TriggeredPopover,
    SubMenu,
    Select,
    WithoutHost,
}

/** The scope around one popup of [Scoped], whose content has a field and a button. */
private class Scope(val hidden: Boolean = false, val secret: Boolean = false, val confirm: String? = null)

@Composable
private fun Fields(via: Via, pressed: () -> Unit) {
    Column {
        Input(Modifier.width(200.dp).agentLabel("API key"), defaultValue = "hunter2")
        Button({ pressed() }, Modifier.agentLabel("Wipe")) { BasicText("Wipe") }
    }
}

@Composable
private fun ScopedPopup(via: Via, popup: Scoped, scope: Scope, pressed: () -> Unit) {
    AgentScope(hidden = scope.hidden, secret = scope.secret, confirm = scope.confirm) {
        when (popup) {
            Scoped.Dialog -> Dialog(open = true) { DialogContent { Fields(via, pressed) } }
            Scoped.AlertDialog -> AlertDialog(open = true) { AlertDialogContent { Fields(via, pressed) } }
            Scoped.Drawer -> Drawer(open = true) { DrawerContent { Fields(via, pressed) } }
            Scoped.Popover -> Popover(open = true) { PopoverContent { Fields(via, pressed) } }
            Scoped.Bindings -> {
                val handle = rememberPopup(popoverPreset)
                LaunchedEffect(handle) { handle.setOpen(true) }
                PopupContent(handle) { Fields(via, pressed) }
            }
            Scoped.TriggeredDialog -> Dialog(defaultOpen = true) {
                DialogTrigger(Modifier.named(via, "Open")) { BasicText("Open") }
                DialogContent { Fields(via, pressed) }
            }
            Scoped.TriggeredPopover -> Popover(defaultOpen = true) {
                PopoverTrigger(Modifier.named(via, "More")) { BasicText("More") }
                PopoverContent { Fields(via, pressed) }
            }
            Scoped.SubMenu -> Menu(defaultOpen = true, onAction = { _, _ -> pressed() }) {
                MenuTrigger(Modifier.named(via, "Actions")) { BasicText("Actions") }
                MenuContent {
                    Column {
                        MenuSub(defaultOpen = true) {
                            MenuSubTrigger(label = "Send to") { BasicText("Send to") }
                            MenuSubContent {
                                Column { MenuItem("wipe", Modifier.named(via, "Wipe"), label = "Wipe") { BasicText("Wipe") } }
                            }
                        }
                    }
                }
            }
            Scoped.Select -> Select(items = COLORS, defaultValue = "g", defaultOpen = true) {
                SelectTrigger(Modifier.agentLabel("Color")) { SelectValue(placeholder = "Choose") }
                SelectContent { SelectList { option -> SelectItem(option.value) { SelectItemText() } } }
            }
            // The platform's own window instead of the host.
            Scoped.WithoutHost -> CompositionLocalProvider(LocalLayerHost provides null) {
                Dialog(open = true) { DialogContent { Fields(via, pressed) } }
            }
        }
    }
}

private suspend fun AgentHarness.all(): String =
    listOf(snapshot(), query("{}"), query("{\"kind\":\"text\"}"), query("{\"kind\":\"option\"}"), query("{\"text\":\"e\"}"))
        .joinToString("\n")

/** `AgentScope`: marks that reach popups through composition, the ones without a trigger included. */
abstract class AgentScopeTest(private val via: Via) {
    private suspend fun AgentScenes.scoped(
        popup: Scoped,
        scope: Scope,
        policy: AgentPolicy = AgentPolicy(),
        check: suspend AgentHarness.(pressed: () -> Int) -> Unit,
    ) {
        var pressed = 0
        scene(via, policy, { ScopedPopup(via, popup, scope) { pressed++ } }) { check { pressed } }
    }

    @Test
    fun hiddenReachesEveryPopup() = agentScenes {
        for (popup in Scoped.entries) {
            scoped(popup, Scope(hidden = true)) { pressed ->
                val seen = all()
                for (word in listOf("Wipe", "API key", "hunter2", "Green", "Red")) assertFalse(word in seen, "$popup $word\n$seen")
                assertTrue(act(click("Wipe")).isError, "$popup")
                assertEquals(0, pressed(), "$popup")
            }
        }
    }

    @Test
    fun secretsStayMaskedInEveryPopup() = agentScenes {
        for (popup in Scoped.entries) {
            scoped(popup, Scope(secret = true)) { _ ->
                val seen = all()
                for (word in listOf("hunter2", "=Green", "*Green", "selected")) assertFalse(word in seen, "$popup $word\n$seen")
                if (popup != Scoped.SubMenu && popup != Scoped.Select) assertTrue("\"API key\" =[redacted]" in seen, "$popup\n$seen")
                if (popup == Scoped.Select) assertTrue("\"Color\" =[redacted]" in seen, "$popup\n$seen")
            }
        }
    }

    @Test
    fun confirmIsRequiredInEveryPopup() = agentScenes {
        for (popup in Scoped.entries - Scoped.Select) {
            scoped(popup, Scope(confirm = "Danger")) { pressed ->
                val reply = act(click("Wipe"))
                assertTrue(reply.isError && "needs a person: \"Danger\"" in reply.text, "$popup ${reply.text}")
                assertEquals(0, pressed(), "$popup")
            }
        }
    }

    @Test
    fun theSelectionOfAPopupInAScopeNeedsApproval() = agentScenes { scoped(Scoped.Select, Scope(confirm = "Danger")) {
        val reply = act(set("Color", str("Red")))
        assertTrue(reply.isError && "needs a person: \"Danger\"" in reply.text, reply.text)
    } }

    @Test
    fun aPolicyApprovesWhatAScopeGuards() = agentScenes {
        val asked = mutableListOf<String?>()
        val policy = AgentPolicy(allow = { asked += it.confirm; true })
        scoped(Scoped.AlertDialog, Scope(confirm = "Danger"), policy) { pressed ->
            ok(click("Wipe"))
            assertEquals(1, pressed())
            assertEquals(listOf<String?>("Danger"), asked)
        }
    }

    @Test
    fun aScopeAroundOnlyTheContentCoversIt() = agentTest(via, content = {
        Popover(defaultOpen = true) {
            PopoverTrigger(Modifier.named(via, "More")) { BasicText("More") }
            AgentScope(secret = true) { PopoverContent { Fields(via) {} } }
        }
    }) {
        val seen = all()
        assertFalse("hunter2" in seen, seen)
        assertTrue("button \"More\"" in seen, seen)
    }

    // Marks only accumulate.

    @Test
    fun anInnerScopeRemovesNothing(): TestResult {
        var pressed = 0
        return agentTest(via, content = {
            AgentScope(secret = true, confirm = "Outer") {
                AgentScope {
                    AgentScope(hidden = false, secret = false, confirm = null) {
                        AlertDialog(open = true) { AlertDialogContent { Fields(via) { pressed++ } } }
                    }
                }
            }
            AgentScope(hidden = true) {
                AgentScope(hidden = false) { Button({}, Modifier.named(via, "Debug")) { BasicText("Debug") } }
            }
        }) {
            val seen = all()
            assertFalse("hunter2" in seen, seen)
            assertFalse("Debug" in seen, seen)
            val reply = act(click("Wipe"))
            assertTrue(reply.isError && "needs a person: \"Outer\"" in reply.text, reply.text)
            assertEquals(0, pressed)
        }
    }

    @Test
    fun aScopeRemovesNothingFromAContainer() = agentTest(via, content = {
        Column(Modifier.agentSecret().agentConfirm("Container")) {
            AgentScope {
                Popover(defaultOpen = true) {
                    PopoverTrigger(Modifier.named(via, "More")) { BasicText("More") }
                    PopoverContent { Fields(via) {} }
                }
            }
        }
    }) {
        val seen = all()
        assertFalse("hunter2" in seen, seen)
        val reply = act(click("Wipe"))
        assertTrue(reply.isError && "needs a person: \"Container\"" in reply.text, reply.text)
    }

    @Test
    fun theNearestReasonIsTold() = agentTest(via, content = {
        AgentScope(confirm = "Outer") {
            AgentScope(confirm = "Inner") {
                Column {
                    Button({}, Modifier.named(via, "Send")) { BasicText("Send") }
                    // An element's own reason wins over a scope's, whichever side of the slot it is applied on.
                    Button({}, Modifier.named(via, "Pay").agentConfirm("Own")) { BasicText("Pay") }
                }
            }
        }
    }) {
        assertTrue("needs a person: \"Inner\"" in act(click("Send")).text)
        assertTrue("needs a person: \"Own\"" in act(click("Pay")).text)
    }

    @Test
    fun aScopeThatChangesIsFollowed(): TestResult {
        var secret by mutableStateOf(false)
        return agentTest(via, content = {
            AgentScope(secret = secret) { Dialog(open = true) { DialogContent { Fields(via) {} } } }
        }) {
            assertTrue("hunter2" in snapshot(), snapshot())
            secret = true
            test.waitForIdle()
            assertFalse("hunter2" in all(), all())
            secret = false
            test.waitForIdle()
            assertTrue("hunter2" in snapshot(), snapshot())
        }
    }

    @Test
    fun aScopeAroundTheToastRegionHidesItsToasts() = agentTest(via, content = {
        val toaster = remember { Toaster() }
        LaunchedEffect(toaster) { toaster.show(ToastOptions(title = "Code 4711")) }
        AgentScope(hidden = true) {
            ToastRegion(toaster) { item, _ ->
                Toast(item) { ToastTitle { BasicText(it.text, Modifier.named(via, "Code 4711")) } }
            }
        }
    }) {
        assertFalse("4711" in all(), all())
    }

    // What the OverlayHost composes: a mark around the call that asks for it does not reach it.

    @Composable
    private fun Host(overlays: Overlays) {
        OverlayHost(overlays) { options ->
            AlertDialogContent {
                Column {
                    AlertDialogTitle(text = options.title) { BasicText(options.title, Modifier.named(via, options.title)) }
                    Row {
                        AlertDialogClose(Modifier.agentLabel("Cancel")) { BasicText("Cancel") }
                        AlertDialogClose(Modifier.agentLabel("Delete"), value = CONFIRM_VALUE) { BasicText("Delete") }
                    }
                }
            }
        }
    }

    private fun question(options: ConfirmOptions, around: Boolean, check: suspend AgentHarness.(answer: () -> Boolean?) -> Unit): TestResult {
        val overlays = Overlays()
        var answer by mutableStateOf<Boolean?>(null)
        return agentTest(via, content = {
            if (around) AgentScope(confirm = "Host") { Host(overlays) } else Host(overlays)
            LaunchedEffect(overlays) { answer = overlays.confirm(options) }
        }) { check { answer } }
    }

    @Test
    fun aQuestionMarkedForAPersonNeedsApproval() = question(ConfirmOptions("Sure?", agentConfirm = "Deletes it"), around = false) { answer ->
        for (button in listOf("Delete", "Cancel")) {
            val reply = act(click(button))
            assertTrue(reply.isError && "needs a person: \"Deletes it\"" in reply.text, reply.text)
        }
        assertEquals(null, answer())
    }

    @Test
    fun aScopeAroundTheHostGuardsItsQuestions() = question(ConfirmOptions("Sure?"), around = true) { answer ->
        val reply = act(click("Delete"))
        assertTrue(reply.isError && "needs a person: \"Host\"" in reply.text, reply.text)
        assertEquals(null, answer())
    }

    @Test
    fun anUnmarkedQuestionCanBeAnswered() = question(ConfirmOptions("Sure?"), around = false) { answer ->
        ok(click("Delete"))
        assertEquals(true, answer())
    }

    @Test
    fun aMountedOverlayIsMarkedByTheHostsScopeOrItsOwn(): TestResult {
        val overlays = Overlays()
        val own = Overlays()
        return agentTest(via, content = {
            AgentScope(secret = true) { OverlayHost(overlays) {} }
            OverlayHost(own) {}
            remember {
                overlays.mount { Dialog(open = true) { DialogContent { Input(defaultValue = "first-secret") } } }
                own.mount {
                    AgentScope(secret = true) { Dialog(open = true) { DialogContent { Input(defaultValue = "second-secret") } } }
                }
            }
        }) {
            val seen = all()
            assertFalse("-secret" in seen, seen)
            assertTrue("[redacted]" in seen, seen)
        }
    }
}

class SemanticsAgentScopeTest : AgentScopeTest(Via.Semantics)

class RegistryAgentScopeTest : AgentScopeTest(Via.Registry)

/** The app's own elements, which carry nothing of the SDK: read where the semantics tree is (desktop, Android). */
class AgentScopePlainElementsTest {
    @Composable
    private fun Plain(pressed: () -> Unit) {
        Column {
            BasicText("Card 4111")
            BasicTextField(rememberTextFieldState("hunter2"), Modifier.width(200.dp))
            Box(Modifier.size(40.dp).clickable { pressed() }) { BasicText("Wipe") }
        }
    }

    private suspend fun AgentScenes.plain(
        hidden: Boolean = false,
        secret: Boolean = false,
        confirm: String? = null,
        inDialog: Boolean = false,
        check: suspend AgentHarness.(pressed: () -> Int) -> Unit,
    ) {
        var pressed = 0
        scene(Via.Semantics, content = {
            AgentScope(hidden, secret, confirm) {
                if (inDialog) Dialog(open = true) { DialogContent { Plain { pressed++ } } } else Plain { pressed++ }
            }
        }) { check { pressed } }
    }

    @Test
    fun hidden() = agentScenes {
        for (inDialog in listOf(false, true)) {
            plain(hidden = true, inDialog = inDialog) {
                val seen = all()
                for (word in listOf("4111", "hunter2", "Wipe", "input")) assertFalse(word in seen, "$inDialog $word\n$seen")
            }
        }
    }

    @Test
    fun secret() = agentScenes {
        for (inDialog in listOf(false, true)) {
            plain(secret = true, inDialog = inDialog) {
                val seen = all()
                for (word in listOf("4111", "hunter2")) assertFalse(word in seen, "$inDialog $word\n$seen")
                assertTrue("=[redacted]" in seen, seen)
            }
        }
    }

    @Test
    fun aWindowOfTheAppsOwnTakesTheMarksFromAScopeInside() = agentTest(Via.Semantics, content = {
        AgentScope(secret = true) { Popup { AgentScope { BasicText("Card 4111") } } }
    }) {
        assertFalse("4111" in all(), all())
    }

    @Test
    fun confirm() = agentScenes {
        for (inDialog in listOf(false, true)) {
            plain(confirm = "Danger", inDialog = inDialog) { pressed ->
                val reply = act(click("Wipe"))
                assertTrue(reply.isError && "needs a person: \"Danger\"" in reply.text, "$inDialog ${reply.text}")
                assertEquals(0, pressed())
            }
        }
    }
}
