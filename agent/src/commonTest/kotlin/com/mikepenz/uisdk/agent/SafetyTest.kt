package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.button.Button
import com.mikepenz.uisdk.components.dialog.Dialog
import com.mikepenz.uisdk.components.field.FieldSet
import com.mikepenz.uisdk.components.input.Input
import com.mikepenz.uisdk.components.passwordinput.PasswordInput
import com.mikepenz.uisdk.components.progress.Progress
import com.mikepenz.uisdk.components.radio.RadioGroup
import com.mikepenz.uisdk.components.switch.Switch
import com.mikepenz.uisdk.components.toast.ToastOptions
import com.mikepenz.uisdk.components.toast.ToastRegion
import com.mikepenz.uisdk.components.toast.Toaster
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.compose.semantics.agentConfirm
import com.mikepenz.uisdk.compose.semantics.agentHidden
import com.mikepenz.uisdk.compose.semantics.agentLabel
import com.mikepenz.uisdk.compose.semantics.agentSecret
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.TestResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

private class Safety {
    var deleted = 0
    var key by mutableStateOf("")
    var password by mutableStateOf("")
    var rows by mutableStateOf(listOf("a", "b"))
    var saving by mutableStateOf(false)
    var accept by mutableStateOf(false)
    var tier by mutableStateOf("basic")
}

@Composable
private fun SafetyScreen(s: Safety, via: Via) {
    val toaster = remember { Toaster() }
    Column {
        Button({ s.deleted++ }, Modifier.agentLabel("Delete account").agentConfirm("Deletes the account")) { BasicText("Delete account") }
        Column(Modifier.agentHidden()) {
            Button({ s.deleted++ }, Modifier.agentLabel("Debug wipe")) { BasicText("Debug wipe") }
        }
        Input(Modifier.width(200.dp).agentLabel("API key").agentSecret(), value = s.key, onValueChange = { text, _ -> s.key = text })
        PasswordInput(value = s.password, onValueChange = { text, _ -> s.password = text }) {
            Row { PasswordInputControl(Modifier.width(200.dp).agentLabel("Password")) }
        }
        Column(Modifier.agentSecret()) {
            RadioGroup(value = Controlled(s.tier), onValueChange = { next, _ -> if (next != null) s.tier = next }) {
                Row {
                    Radio("basic") { BasicText("Basic") }
                    Radio("gold") { BasicText("Gold") }
                }
            }
            BasicText("token-abc123")
        }
        Button({}, Modifier.named(via, "Publish"), disabled = true) { BasicText("Publish") }
        // A callback that refuses: the switch never turns on.
        Switch(Modifier.size(20.dp).agentLabel("Terms"), checked = s.accept, onCheckedChange = { _, details -> details.cancel() }) {
            SwitchThumb()
        }
        for (row in s.rows) {
            FieldSet {
                FieldLegend { BasicText("Card $row", Modifier.named(via, "Card $row")) }
                Button({ s.rows = s.rows - row }, Modifier.named(via, "Remove")) { BasicText("Remove") }
            }
        }
        Button({ toaster.show(ToastOptions(title = "Saved", description = "All changes are stored")) }, Modifier.named(via, "Save")) {
            BasicText("Save")
        }
        Button({ s.saving = true }, Modifier.named(via, "Upload")) { BasicText("Upload") }
        if (s.saving) Progress(null) { ProgressLabel { BasicText("Uploading", Modifier.named(via, "Uploading")) } }
        Dialog {
            DialogTrigger(Modifier.named(via, "Help")) { BasicText("Help") }
            DialogContent {
                Column {
                    DialogTitle(text = "Help") { BasicText("Help") }
                    DialogClose(Modifier.named(via, "Close")) { BasicText("Close") }
                }
            }
        }
    }
    ToastRegion(toaster) { item, _ ->
        Toast(item) {
            Column {
                ToastTitle { BasicText(it.text) }
                ToastDescription { BasicText(it.text) }
            }
        }
    }
}

/** What an agent may not do, and what it may not see. */
abstract class SafetyTest(private val via: Via) {
    private val s = Safety()

    private fun safety(policy: AgentPolicy = AgentPolicy(), block: suspend AgentHarness.() -> Unit) =
        agentTest(via, policy, { SafetyScreen(s, via) }, block)

    @Test
    fun confirmNeedsAPersonWithoutAPolicy() = safety {
        assertTrue("button \"Delete account\" confirm" in snapshot(), snapshot())
        val reply = act(click("Delete account"))
        assertTrue(reply.isError && "needs a person: \"Deletes the account\"" in reply.text, reply.text)
        assertEquals(0, s.deleted)
    }

    @Test
    fun confirmRunsOnlyWhenThePolicyApproves(): TestResult {
        val asked = mutableListOf<AgentStep>()
        var answer = false
        return safety(AgentPolicy(allow = { asked += it; answer })) {
            val refused = act(click("Delete account"))
            assertTrue(refused.isError && "not approved" in refused.text, refused.text)
            assertEquals(0, s.deleted)
            answer = true
            ok(click("Delete account"))
            assertEquals(1, s.deleted)
            assertEquals("Deletes the account", asked.last().confirm)
            assertEquals("click", asked.last().action)
            assertEquals("Delete account", asked.last().label)
            assertEquals("button", asked.last().kind)
        }
    }

    @Test
    fun anApprovalThatComesTooLateRunsNothing(): TestResult {
        val answer = CompletableDeferred<Boolean>()
        return safety(AgentPolicy(allow = { answer.await() }, approvalTimeout = 2_000.milliseconds)) {
            val reply = act(click("Delete account"))
            assertTrue(reply.isError && "no approval in time" in reply.text, reply.text)
            answer.complete(true)
            snapshot()
            assertEquals(0, s.deleted)
        }
    }

    @Test
    fun thePolicyCanRefuseAnyStepAndSeesNoSecrets(): TestResult {
        val asked = mutableListOf<AgentStep>()
        return safety(AgentPolicy(allow = { asked += it; false })) {
            val reply = act(set("API key", str("sk-123")))
            assertTrue(reply.isError && "does not allow" in reply.text, reply.text)
            assertEquals("", s.key)
            assertEquals(listOf("[redacted]"), asked.single().values)
        }
    }

    @Test
    fun secretsAreWrittenButNeverRead() = safety {
        val reply = ok(set("API key", str("sk-123")), set("Password", str("hunter2")))
        assertEquals("sk-123", s.key)
        assertEquals("hunter2", s.password)
        val all = listOf(reply, snapshot(), query("{\"kind\":\"text\"}"), query("{}"), query("{\"text\":\"sk-\"}"), query("{\"text\":\"hunter\"}"))
        for (text in all) {
            assertFalse("sk-123" in text, text)
            assertFalse("hunter2" in text, text)
        }
        assertTrue("\"API key\" =[redacted]" in snapshot(), snapshot())
        assertTrue("password \"Password\" =[redacted]" in snapshot(), snapshot())
    }

    @Test
    fun aSecretChoiceIsNotShown() = safety {
        val group = snapshot().lines().first { " radio-group" in it }.trim()
        assertTrue(group.endsWith("radio-group =[redacted]"), group)
        val reply = ok(set(group.substringBefore(' '), str("Gold")))
        assertEquals("gold", s.tier)
        assertTrue("value changed [redacted]" in reply, reply)
        val all = listOf(reply, query("{\"kind\":\"text\"}"), query("{}"), query("{\"kind\":\"option\"}"))
        for (text in all) {
            assertFalse("selected" in text, text)
            assertFalse("*" in text, text)
            assertFalse("=Gold" in text || "=gold" in text, text)
            assertFalse("token-abc123" in text, text)
        }
    }

    @Test
    fun hiddenElementsDoNotExist() = safety {
        assertFalse("Debug wipe" in snapshot(), snapshot())
        assertEquals("no match", query("{\"text\":\"Debug\"}"))
        assertTrue(act(click("Debug wipe")).isError)
        assertEquals(0, s.deleted)
    }

    @Test
    fun disabledIsRefused() = safety {
        val reply = act(click("Publish"))
        assertTrue(reply.isError && "is disabled" in reply.text, reply.text)
    }

    @Test
    fun coveredByAModalIsRefused() = safety {
        val saveRef = ref("button", "\"Save\"")
        ok(click("Help"))
        val screen = snapshot()
        assertTrue(screen.startsWith("behind dialog \"Help\": "), screen)
        assertFalse("\"Save\"" in screen, screen)
        for (on in listOf("Save", saveRef)) {
            val reply = act(click(on))
            assertTrue(reply.isError && "behind the dialog \"Help\"" in reply.text, reply.text)
        }
    }

    @Test
    fun aRefusedChangeIsReported() = safety {
        val reply = act(step("Terms", "toggle"))
        assertTrue(reply.isError && "didn't take" in reply.text, reply.text)
        assertFalse(s.accept)
    }

    @Test
    fun ambiguousNamesListCandidatesAndScopesResolve() = safety {
        val reply = act(click("Remove"))
        assertTrue(reply.isError && "matches 2" in reply.text && "Card a" in reply.text && "Card b" in reply.text, reply.text)
        assertEquals(listOf("a", "b"), s.rows)
        ok(click("Card b > Remove"))
        assertEquals(listOf("a"), s.rows)
    }

    @Test
    fun refsStayAndAreNeverReused() = safety {
        val first = snapshot()
        val save = ref("button", "\"Save\"")
        val removeB = first.lines().last { "\"Remove\"" in it }.trim().substringBefore(' ')
        ok(click(removeB))
        assertEquals(save, ref("button", "\"Save\""))
        val gone = act(click(removeB))
        assertTrue(gone.isError && "not on screen any more" in gone.text, gone.text)
        ok(click("Upload"))
        val refs = snapshot().lines().map { it.trim().substringBefore(' ') }
        assertFalse(removeB in refs, snapshot())
    }

    @Test
    fun toastsAreReportedAsAppeared() = safety {
        val reply = ok(click("Save"))
        assertTrue("appeared: " in reply && "toast \"Saved\"" in reply, reply)
        assertTrue("All changes are stored" in reply, reply)
    }

    @Test
    fun aSpinnerIsReportedAsPending() = safety(AgentPolicy(settleTimeout = 200.milliseconds)) {
        val reply = ok(click("Upload"))
        assertTrue("pending" in reply && "progress \"Uploading\" busy" in reply, reply)
    }
}

class SemanticsSafetyTest : SafetyTest(Via.Semantics)

class RegistrySafetyTest : SafetyTest(Via.Registry)
