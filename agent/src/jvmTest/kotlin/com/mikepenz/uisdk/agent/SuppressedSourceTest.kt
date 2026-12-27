@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class, androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import com.mikepenz.uisdk.components.button.Button
import com.mikepenz.uisdk.compose.layer.PersistentLayer
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.popup.PopupContent
import com.mikepenz.uisdk.compose.popup.rememberPopup
import com.mikepenz.uisdk.compose.semantics.AgentRegistry
import com.mikepenz.uisdk.compose.semantics.AgentTreeNode
import com.mikepenz.uisdk.compose.semantics.LocalAgentRegistry
import com.mikepenz.uisdk.compose.semantics.agentLabel
import com.mikepenz.uisdk.core.popup.dialogPreset
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What a suppressed `PopupHost` hides, an agent neither reads nor drives: neither from the semantics tree nor the registry. */
class SuppressedSourceTest {
    @Test
    fun theSemanticsTreeSourceSeesNothingOfHiddenLayers() = check(registry = null)

    @Test
    fun theRegistrySourceSeesNothingOfHiddenLayers() = check(registry = AgentRegistry())

    private fun check(registry: AgentRegistry?) = runBlocking {
        var locked by mutableStateOf(false)
        var deleted = 0
        var scene: ImageComposeScene? = null
        var time = 0L
        fun frame() {
            repeat(3) {
                time += 16_000_000
                checkNotNull(scene).render(time).close()
            }
        }
        val agent = UiAgent(
            source = object : UiSource {
                override suspend fun <T> onUi(block: () -> T): T = block()
                override fun roots(): List<AgentTreeNode> =
                    registry?.roots() ?: checkNotNull(scene).semanticsOwners.map { it.unmergedRootSemanticsNode.toAgentTreeNode() }
                override suspend fun awaitFrame() = frame()
            },
        )
        scene = ImageComposeScene(400, 300) {
            CompositionLocalProvider(LocalAgentRegistry provides registry) {
                PopupHost(Modifier.fillMaxSize(), suppressed = locked) {
                    Column {
                        // The registry reads no plain text, so the buttons say their names.
                        Button({}, Modifier.agentLabel("Unlock")) { BasicText("Unlock") }
                        val popup = rememberPopup(dialogPreset, defaultOpen = true)
                        PopupContent(popup) {
                            Column {
                                BasicText("Balance 1000")
                                Button({ deleted++ }, Modifier.agentLabel("Delete account")) { BasicText("Delete account") }
                            }
                        }
                        PersistentLayer { Button({}, Modifier.agentLabel("Pay now")) { BasicText("Pay now") } }
                    }
                }
            }
        }
        try {
            frame()
            val before = agent.handle("ui_snapshot", "{}").text
            assertTrue("Delete account" in before, before)

            locked = true
            frame()
            val hidden = agent.handle("ui_snapshot", "{}").text
            for (text in listOf("Delete account", "Balance", "Pay now")) assertFalse(text in hidden, hidden)
            // The page is usable again, not reported as covered by a dialog.
            assertTrue("button \"Unlock\"" in hidden, hidden)
            assertFalse("covered" in hidden, hidden)
            val reply = agent.handle("ui_act", "{\"steps\":[{\"on\":\"Delete account\",\"do\":\"click\"}]}")
            frame()
            assertEquals(0, deleted, reply.text)
        } finally {
            scene.close()
        }
    }
}
