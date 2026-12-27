@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.agent.protocol.AgentReply
import com.mikepenz.uisdk.components.alertdialog.CONFIRM_VALUE
import com.mikepenz.uisdk.components.button.Button
import com.mikepenz.uisdk.components.checkbox.Checkbox
import com.mikepenz.uisdk.components.checkbox.CheckboxGroup
import com.mikepenz.uisdk.components.menu.Menu
import com.mikepenz.uisdk.components.overlay.ConfirmOptions
import com.mikepenz.uisdk.components.overlay.OverlayHost
import com.mikepenz.uisdk.components.overlay.Overlays
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.semantics.AgentRegistry
import com.mikepenz.uisdk.compose.semantics.AgentTreeNode
import com.mikepenz.uisdk.compose.semantics.agentConfirm
import com.mikepenz.uisdk.compose.semantics.agentLabel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private class Asked {
    var deleted = 0
    var wiped = 0
    var chosen by mutableStateOf(emptySet<String>())
}

@Composable
private fun AskedScreen(s: Asked) {
    Column {
        Button({ s.deleted++ }, Modifier.agentConfirm("Deletes the account").agentLabel("Delete account")) {}
        CheckboxGroup(value = s.chosen, onValueChange = { next, _ -> s.chosen = next }) {
            Row {
                Checkbox(Modifier.size(20.dp).agentConfirm("Shares your data").agentLabel("Share"), value = "share") {}
            }
        }
        Menu(onAction = { value, _ -> if (value == "wipe") s.wiped++ }) {
            MenuTrigger(Modifier.agentLabel("Actions")) { BasicText("Actions") }
            MenuContent {
                Column {
                    MenuItem("wipe", Modifier.agentConfirm("Wipes everything").agentLabel("Wipe"), label = "Wipe") { BasicText("Wipe") }
                }
            }
        }
    }
}

/**
 * A policy that asks the person in the app's own dialog. The agent runs where it does in an app, on the composition's
 * dispatcher and frame clock, so it resumes as soon as the answer is given and not when a test gets round to it.
 */
class AskingPolicyTest {
    private fun ComposeUiTest.approve(s: Asked, steps: String): AgentReply {
        val registry = AgentRegistry()
        val agent = UiAgent(
            registry = registry,
            source = object : UiSource {
                override suspend fun <T> onUi(block: () -> T): T = block()

                override fun roots(): List<AgentTreeNode> = registry.roots()

                override suspend fun awaitFrame() {
                    withFrameNanos {}
                }
            },
        )
        lateinit var scope: CoroutineScope
        setContent {
            scope = rememberCoroutineScope()
            UiAgentRoot(agent) {
                PopupHost(Modifier.fillMaxSize()) {
                    val approvals = remember { Overlays() }
                    agent.policy = AgentPolicy(allow = { step -> step.confirm == null || approvals.confirm(ConfirmOptions(step.confirm)) })
                    AskedScreen(s)
                    OverlayHost(approvals) {
                        AlertDialogContent { AlertDialogClose(value = CONFIRM_VALUE) { BasicText("Allow") } }
                    }
                }
            }
        }
        waitForIdle()
        var reply: AgentReply? = null
        runOnUiThread { scope.launch { reply = agent.handle("ui_act", "{\"steps\":$steps}") } }
        waitUntil(timeoutMillis = 10_000) { onAllNodes(hasText("Allow"), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        onNode(hasText("Allow"), useUnmergedTree = true).performClick()
        waitUntil(timeoutMillis = 10_000) { reply != null }
        return reply!!
    }

    @Test
    fun anApprovedClickRunsAfterTheDialogClosed() = runComposeUiTest {
        val s = Asked()
        val reply = approve(s, """[{"on":"Delete account","do":"click"}]""")
        assertTrue(!reply.isError, reply.text)
        assertEquals(1, s.deleted)
    }

    @Test
    fun anApprovedCheckboxOfAGroupIsTicked() = runComposeUiTest {
        val s = Asked()
        val reply = approve(s, """[{"on":"Share","do":"toggle"}]""")
        assertTrue(!reply.isError, reply.text)
        assertEquals(setOf("share"), s.chosen)
    }

    @Test
    fun anApprovedMenuItemRuns() = runComposeUiTest {
        val s = Asked()
        val reply = approve(s, """[{"on":"Actions","do":"set","value":"Wipe"}]""")
        assertTrue(!reply.isError, reply.text)
        assertEquals(1, s.wiped)
    }
}
