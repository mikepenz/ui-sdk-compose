package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import com.mikepenz.uisdk.components.button.Button
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What a screen costs an agent in characters, as a guard against output creeping up. */
abstract class SizeTest(private val via: Via) {
    @Test
    fun aFormWithTwelveComponentsFitsInAboutAHundredTokens() = agentTest(via, content = { FormScreen(FormHandle(), via) }) {
        val screen = snapshot()
        assertEquals(14, screen.lines().size, screen)
        // Grouped checkboxes show their key, which `checkbox-group.setValue` names them by.
        assertTrue(screen.length <= 460, "${screen.length}\n$screen")
        val reply = ok(set("Title", str("Milk")), set("Priority", str("High")), set("Country", str("Chile")), step("Wi-Fi", "toggle"))
        assertTrue(reply.length <= 140, "${reply.length}\n$reply")
    }

    @Test
    fun aScreenOfControlsStaysSmall() = agentTest(via, content = { ControlsScreen(Values()) }) {
        val screen = snapshot()
        assertEquals(12, screen.lines().size, screen)
        assertTrue(screen.length <= 290, "${screen.length}\n$screen")
    }

    @Test
    fun theToolDefinitionsStaySmall() = agentTest(via, content = {}) {
        val size = agent.tools().sumOf { it.name.length + it.description.length + it.inputSchema.toString().length }
        assertTrue(size <= 1400, "$size")
    }

    @Test
    fun aLongScreenIsCutAndQueriedInstead() = agentTest(
        via,
        content = { Column { for (i in 1..150) Button({}, Modifier.named(via, "Row $i")) { BasicText("Row $i") } } },
    ) {
        val lines = snapshot().lines()
        assertEquals(101, lines.size)
        assertEquals("+50 more: use ui_query", lines.last())
        assertEquals("e150 button \"Row 150\"", query("{\"text\":\"Row 150\"}"))
        val capped = query("{\"kind\":\"button\",\"limit\":3}").lines()
        assertEquals(4, capped.size, capped.toString())
        assertTrue("147" in capped.last(), capped.last())
    }

    @Test
    fun badCallsSayWhatIsWrong() = agentTest(via, content = {}) {
        suspend fun refused(tool: String, arguments: String, message: String) {
            val reply = call(tool, arguments)
            assertTrue(reply.isError && message in reply.text, "$tool $arguments: ${reply.text}")
        }
        refused("ui_paint", "{}", "unknown tool")
        refused("ui_snapshot", "[1]", "JSON object")
        refused("ui_snapshot", "{\"depth\":1}", "unknown field \"depth\"")
        refused("ui_act", "{}", "\"steps\" must be a list")
        refused("ui_act", "{\"steps\":[]}", "empty")
        refused("ui_act", "{\"steps\":[{\"do\":\"click\"}]}", "no \"on\"")
        refused("ui_act", "{\"steps\":[{\"on\":\"e1\"}]}", "no \"do\"")
        refused("ui_query", "{\"within\":\"nowhere\"}", "nowhere")
        assertEquals("nothing on screen", snapshot(""))
    }
}

class SemanticsSizeTest : SizeTest(Via.Semantics)

class RegistrySizeTest : SizeTest(Via.Registry)
