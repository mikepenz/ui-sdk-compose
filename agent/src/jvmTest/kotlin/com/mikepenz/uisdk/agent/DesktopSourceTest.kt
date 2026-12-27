@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class, androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposeWindow
import com.mikepenz.uisdk.agent.protocol.AgentReply
import com.mikepenz.uisdk.components.button.Button
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.semantics.AgentTreeNode
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import java.awt.GraphicsEnvironment
import java.awt.Window
import javax.swing.SwingUtilities
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private class Count {
    var value by mutableStateOf(0)
}

/** The app of these tests: a button named only by its content, which only the semantics tree can read. */
@Composable
private fun CountApp(agent: UiAgent, count: Count) {
    UiAgentRoot(agent) {
        PopupHost(Modifier.fillMaxSize()) {
            Column {
                Button({ count.value++ }) { BasicText("Add one") }
                BasicText("Count ${count.value}")
            }
        }
    }
}

private const val CLICK = "{\"steps\":[{\"on\":\"Add one\",\"do\":\"click\"}]}"

/** Reading a real desktop UI, without the test framework's semantics access. */
class DesktopSourceTest {
    /** How a host of an offscreen scene wires its own [UiSource]. */
    @Test
    fun anImageComposeSceneThroughAnExplicitSource() = runBlocking {
        var scene: ImageComposeScene? = null
        var time = 0L
        fun frame() {
            time += 16_000_000
            scene!!.render(time).close()
        }
        val agent = UiAgent(
            source = object : UiSource {
                override suspend fun <T> onUi(block: () -> T): T = block()
                override fun roots(): List<AgentTreeNode> =
                    scene!!.semanticsOwners.map { it.unmergedRootSemanticsNode.toAgentTreeNode() }
                override suspend fun awaitFrame() = frame()
            },
        )
        val count = Count()
        scene = ImageComposeScene(400, 300) { CountApp(agent, count) }
        try {
            frame()
            assertEquals("e1 button \"Add one\"", agent.handle("ui_snapshot", "{}").text)
            val reply = agent.handle("ui_act", CLICK)
            assertEquals(1, count.value, reply.text)
            assertTrue("Count 1" in reply.text, reply.text)
        } finally {
            scene.close()
        }
    }

    /** The default source on desktop: the semantics owners of the windows on screen. Skipped without a display. */
    @Test
    fun aComposeWindowThroughThePlatformSource() {
        if (GraphicsEnvironment.isHeadless()) return
        val agent = UiAgent()
        val count = Count()
        var window: ComposeWindow? = null
        SwingUtilities.invokeAndWait {
            window = ComposeWindow().apply {
                type = Window.Type.UTILITY
                focusableWindowState = false
                setSize(400, 300)
                setLocation(-4000, -4000)
                setContent { CountApp(agent, count) }
                isVisible = true
            }
        }
        try {
            runBlocking {
                var screen: AgentReply = agent.handle("ui_snapshot", "{}")
                var tries = 0
                while ("button" !in screen.text && tries++ < 200) {
                    delay(25)
                    screen = agent.handle("ui_snapshot", "{}")
                }
                assertTrue("button \"Add one\"" in screen.text, screen.text)
                val reply = agent.handle("ui_act", CLICK)
                assertEquals(1, count.value, reply.text)
                assertTrue("Count 1" in reply.text, reply.text)
            }
        } finally {
            SwingUtilities.invokeAndWait { window?.dispose() }
        }
    }
}
