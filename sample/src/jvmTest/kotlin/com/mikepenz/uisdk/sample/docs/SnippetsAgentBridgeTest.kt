@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.sample.docs

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.agent.AgentPolicy
import com.mikepenz.uisdk.agent.UiAgent
import com.mikepenz.uisdk.agent.UiAgentConnection
import com.mikepenz.uisdk.agent.UiAgentRoot
import com.mikepenz.uisdk.agent.UiSource
import com.mikepenz.uisdk.agent.protocol.AgentEndpoint
import com.mikepenz.uisdk.agent.protocol.AgentReply
import com.mikepenz.uisdk.agent.rememberUiAgent
import com.mikepenz.uisdk.agent.toAgentTreeNode
import com.mikepenz.uisdk.components.alertdialog.AlertDialog
import com.mikepenz.uisdk.components.alertdialog.CONFIRM_VALUE
import com.mikepenz.uisdk.components.button.Button
import com.mikepenz.uisdk.components.input.Input
import com.mikepenz.uisdk.components.overlay.ConfirmOptions
import com.mikepenz.uisdk.components.overlay.OverlayHost
import com.mikepenz.uisdk.components.overlay.Overlays
import com.mikepenz.uisdk.components.passwordinput.PasswordInput
import com.mikepenz.uisdk.components.switch.Switch
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.semantics.AgentScope
import com.mikepenz.uisdk.compose.semantics.AgentTreeNode
import com.mikepenz.uisdk.compose.semantics.agentConfirm
import com.mikepenz.uisdk.compose.semantics.agentHidden
import com.mikepenz.uisdk.compose.semantics.agentLabel
import com.mikepenz.uisdk.compose.semantics.agentPart
import com.mikepenz.uisdk.compose.semantics.agentSecret
import com.mikepenz.uisdk.core.change.ChangeSource
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import java.net.ServerSocket
import java.util.concurrent.CompletableFuture
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// The Kotlin examples about the agent bridge (skills, site, docs). Each region is included verbatim, and the replies
// the documentation quotes for them are asserted here.

// region agent-wiring
/**
 * Call this around the app in debug builds. Without an [endpoint], which needs the host's token, it is just the app.
 * `AgentEndpoint(token)` is for a token the app was started with; `AgentEndpoint { ... }` reads it for every connection,
 * which follows a restarted host and its new token.
 */
@Composable
fun AgentBridge(
    endpoint: AgentEndpoint?,
    appName: String,
    policy: AgentPolicy = AgentPolicy(),
    content: @Composable () -> Unit,
) {
    if (endpoint == null) {
        content()
        return
    }
    val agent = rememberUiAgent(policy)
    UiAgentRoot(agent) { content() } // around the PopupHost, not inside it
    UiAgentConnection(agent, endpoint, appName) // dials the host and reconnects
}
// endregion agent-wiring

// region agent-annotations
@Composable
fun AccountSettings(onDelete: () -> Unit) {
    var apiKey by remember { mutableStateOf("") }
    Column {
        // Refused unless the app's AgentPolicy approves it.
        Button(onClick = { onDelete() }, modifier = Modifier.agentConfirm("Deletes the account")) { BasicText("Delete account") }
        // agentLabel names a control, agentSecret keeps its value out of every reply.
        Input(Modifier.width(200.dp).agentLabel("API key").agentSecret(), value = apiKey, onValueChange = { text, _ -> apiKey = text })
        // Password and one-time-code fields are secret without it.
        PasswordInput { PasswordInputControl(Modifier.width(200.dp).agentLabel("Password")) }
        // Not part of what an agent sees.
        Column(Modifier.agentHidden()) { Button(onClick = {}) { BasicText("Debug menu") } }
    }
}
// endregion agent-annotations

// region agent-scope
/**
 * A dialog opened by state has no trigger, so a modifier on a container around it does not reach it; [AgentScope] does,
 * and adds no layout node. Everything in this one needs approval, Cancel too.
 */
@Composable
fun DeleteAccountDialog(open: Boolean, onOpenChange: (Boolean) -> Unit, onDelete: () -> Unit) {
    AgentScope(confirm = "Deletes the account") {
        AlertDialog(open = open, onOpenChange = { next, _ -> onOpenChange(next) }) {
            AlertDialogContent {
                Column {
                    AlertDialogTitle(text = "Delete account?")
                    AlertDialogClose { BasicText("Cancel") }
                    AlertDialogClose(onAction = { onDelete() }) { BasicText("Delete") }
                }
            }
        }
    }
}
// endregion agent-scope

// region agent-approval
/** The approval questions keep a queue of their own, apart from the app's `confirm()`. */
val approvals = Overlays()

/** Confirm-marked controls ask the person at the screen; every other step runs. */
val askingPolicy = AgentPolicy(
    allow = { step ->
        val why = step.confirm
        why == null || approvals.confirm(ConfirmOptions("Allow the assistant?", why, confirmLabel = "Allow", cancelLabel = "Refuse"))
    },
)

/** Compose it below the app's PopupHost. The agent's call waits for the answer, so it cannot press these itself. */
@Composable
fun AgentApprovalDialog() {
    OverlayHost(approvals) { options ->
        AlertDialogContent {
            Column {
                AlertDialogTitle(text = options.title)
                options.description?.let { AlertDialogDescription(text = it) }
                AlertDialogClose { BasicText(options.cancelLabel.orEmpty()) }
                AlertDialogClose(value = CONFIRM_VALUE) { BasicText(options.confirmLabel.orEmpty()) }
            }
        }
    }
}
// endregion agent-approval

// region agent-own-control
/** A control that is not a ui-sdk part: give it an action, a name, its value and a way to set it. */
@Composable
fun MoodPicker(mood: String, onMoodChange: (String) -> Unit) {
    val moods = listOf("calm", "busy")
    BasicText(
        mood,
        Modifier
            .clickable { onMoodChange(moods[(moods.indexOf(mood) + 1) % moods.size]) }
            .agentLabel("Mood")
            .agentPart(
                value = mood,
                set = { values ->
                    val wanted = values.singleOrNull()
                    if (wanted in moods) {
                        onMoodChange(wanted!!)
                        null // accepted
                    } else {
                        "it takes ${moods.joinToString()}"
                    }
                },
            ),
    )
}
// endregion agent-own-control

// region agent-source
/** A change an agent asked for reports `ChangeSource.Agent`: refuse what only a person may do. */
@Composable
fun AcceptTerms(accepted: Boolean, onAcceptedChange: (Boolean) -> Unit) {
    Row {
        BasicText("Accept terms")
        Switch(
            Modifier.size(40.dp, 24.dp),
            checked = accepted,
            onCheckedChange = { on, details -> if (details.source == ChangeSource.Agent) details.cancel() else onAcceptedChange(on) },
        ) {}
    }
}
// endregion agent-source

// region agent-in-app
/** An assistant inside the app: hand `agent.tools()` to the model, and run its tool calls here. */
suspend fun runToolCall(agent: UiAgent, name: String, argumentsJson: String): AgentReply =
    agent.handle(name, argumentsJson) // reply.text goes back to the model; reply.isError marks a failed call
// endregion agent-in-app

// region agent-test
/** A `UiAgent` on the content of a Compose UI test: no host, no socket. */
private fun ComposeUiTest.agentOn(policy: AgentPolicy = AgentPolicy(), content: @Composable (UiAgent) -> Unit): UiAgent {
    var semantics: List<SemanticsNode> = emptyList()
    val agent = UiAgent(
        policy,
        source = object : UiSource {
            override suspend fun <T> onUi(block: () -> T): T = runOnUiThread(block)

            override fun roots(): List<AgentTreeNode> = semantics.map { it.toAgentTreeNode() }

            override suspend fun awaitFrame() {
                mainClock.advanceTimeByFrame()
                waitForIdle()
                semantics = onAllNodes(isRoot(), useUnmergedTree = true).fetchSemanticsNodes()
            }
        },
    )
    setContent { UiAgentRoot(agent) { PopupHost(Modifier.fillMaxSize()) { content(agent) } } }
    waitForIdle()
    semantics = onAllNodes(isRoot(), useUnmergedTree = true).fetchSemanticsNodes()
    return agent
}

private suspend fun UiAgent.act(on: String, verb: String, value: String? = null): AgentReply =
    handle("ui_act", "{\"steps\":[{\"on\":\"$on\",\"do\":\"$verb\"${value?.let { ",\"value\":\"$it\"" }.orEmpty()}}]}")

private suspend fun UiAgent.snapshot(): String = handle("ui_snapshot", "{}").text
// endregion agent-test

class SnippetsAgentBridgeTest {
    @Test
    fun theBridgeDialsTheHostOnlyWithAToken() = runComposeUiTest {
        ServerSocket(0).use { host ->
            host.soTimeout = 10_000
            var token by mutableStateOf<String?>(null)
            setContent { AgentBridge(token?.let { AgentEndpoint(it, port = host.localPort) }, "my-app") { BasicText("app") } }
            waitForIdle()
            token = "a-test-token"
            waitForIdle()
            // Read on another thread: the connection runs on the test's own thread, which has to stay free.
            val hello = CompletableFuture.supplyAsync {
                host.accept().use { socket ->
                    socket.soTimeout = 10_000
                    socket.getInputStream().bufferedReader().readLine()
                }
            }
            waitUntil(timeoutMillis = 20_000) { hello.isDone }
            val line = hello.get()
            assertTrue("\"type\":\"hello\"" in line && "\"app\":\"my-app\"" in line, line)
            assertTrue("a-test-token" !in line, "the token is never sent")
            token = null
            waitForIdle()
        }
    }

    // region agent-test-case
    @Test
    fun annotationsShapeWhatTheAgentSeesAndDoes() = runComposeUiTest {
        var deleted = 0
        val agent = agentOn { AccountSettings(onDelete = { deleted++ }) }
        runBlocking {
            assertEquals(
                """
                e1 button "Delete account" confirm
                e2 input "API key" =""
                e3 password "Password"
                """.trimIndent(),
                agent.snapshot(),
            )
            assertEquals(
                """
                failed at step 1/1: needs a person: "Deletes the account". Ask them to do e1 button "Delete account" themselves
                no visible change
                """.trimIndent(),
                agent.act("Delete account", "click").text,
            )
            assertEquals(0, deleted)
            assertEquals("ok 1/1\nchanged: e2 \"API key\" \"\" -> [redacted]", agent.act("API key", "set", "sk-123").text)
        }
    }

    // endregion agent-test-case

    // region agent-named-action
    @Test
    fun aNamedActionRunsOnceThePolicyListsIt() = runComposeUiTest {
        var opens by mutableStateOf(9)
        // Off by default: only what `actions` lists is offered, as `component.name`.
        val agent = agentOn(AgentPolicy(actions = setOf("hour-stepper.shift"))) { OpeningTime(opens) { opens = it } }
        runBlocking {
            assertEquals("e1 hour-stepper \"Opens\" =9:00 run=[shift(hours)]", agent.snapshot())
            val reply = agent.handle("ui_act", """{"steps":[{"on":"Opens","do":"run","action":"shift","value":["3"]}]}""")
            assertTrue(reply.text.startsWith("ok 1/1"), reply.text)
            assertEquals(12, opens)
        }
    }
    // endregion agent-named-action

    @Test
    fun anActionThePolicyDoesNotListIsNotOffered() = runComposeUiTest {
        val agent = agentOn { OpeningTime(opens = 9) {} }
        runBlocking {
            assertTrue("run=[" !in agent.snapshot(), agent.snapshot())
            val reply = agent.handle("ui_act", """{"steps":[{"on":"Opens","do":"run","action":"shift","value":["3"]}]}""")
            assertTrue(reply.isError, reply.text)
        }
    }

    @Test
    fun aScopeGuardsADialogWithoutATrigger() = runComposeUiTest {
        var deleted = 0
        val agent = agentOn { DeleteAccountDialog(open = true, onOpenChange = {}, onDelete = { deleted++ }) }
        runBlocking {
            assertEquals(
                "failed at step 1/1: needs a person: \"Deletes the account\". Ask them to do e3 button \"Delete\" themselves\nno visible change",
                agent.act("Delete", "click").text,
            )
            assertEquals(0, deleted)
        }
    }

    @Test
    fun theAskingPolicyWaitsForThePersonAndThenRunsTheStep() = runComposeUiTest {
        var deleted = 0
        val agent = agentOn { agent ->
            agent.policy = askingPolicy
            AccountSettings(onDelete = { deleted++ })
            AgentApprovalDialog()
        }
        // One thread: the call suspends while the dialog is open, then the person answers.
        runBlocking {
            for (answer in listOf("Refuse", "Allow")) {
                val call = async(start = CoroutineStart.UNDISPATCHED) { agent.act("Delete account", "click") }
                waitForIdle()
                assertTrue(call.isActive, "the call waits for the person")
                onNode(hasText(answer), useUnmergedTree = true).performClick()
                waitForIdle()
                val text = call.await().text
                if (answer == "Refuse") {
                    assertEquals("failed at step 1/1: not approved: \"Deletes the account\"\nno visible change", text)
                    assertEquals(0, deleted)
                } else {
                    assertTrue(text.startsWith("ok 1/1"), text)
                    assertEquals(1, deleted)
                }
            }
        }
    }

    @Test
    fun anOwnControlIsNamedReadAndSet() = runComposeUiTest {
        var mood by mutableStateOf("calm")
        val agent = agentOn { MoodPicker(mood) { mood = it } }
        runBlocking {
            assertEquals("e1 button \"Mood\" =calm", agent.snapshot())
            assertEquals("ok 1/1\nchanged: e1 \"Mood\" calm -> busy", agent.act("Mood", "set", "busy").text)
            assertEquals(
                "failed at step 1/1: set on e1 button \"Mood\": it takes calm, busy\nno visible change",
                agent.act("Mood", "set", "asleep").text,
            )
        }
    }

    @Test
    fun anAgentsChangeCanBeRefusedBySource() = runComposeUiTest {
        var accepted by mutableStateOf(false)
        val agent = agentOn { AcceptTerms(accepted) { accepted = it } }
        runBlocking {
            val reply = agent.act("Accept terms", "toggle")
            assertEquals("failed at step 1/1: toggle on e1 switch \"Accept terms\" didn't take: it is still off\nno visible change", reply.text)
            assertTrue(reply.isError)
        }
        assertEquals(false, accepted)
    }
}
