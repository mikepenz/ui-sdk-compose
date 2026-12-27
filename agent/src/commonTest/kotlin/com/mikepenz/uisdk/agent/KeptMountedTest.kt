package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.mikepenz.uisdk.components.accordion.Accordion
import com.mikepenz.uisdk.components.button.Button
import com.mikepenz.uisdk.components.popover.Popover
import com.mikepenz.uisdk.components.tabs.Tabs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Content that stays composed while it is closed is not on screen for an agent either. */
abstract class KeptMountedTest(private val via: Via) {
    private var pressed = 0

    @Composable
    private fun Inside(name: String) {
        Button({ pressed++ }, Modifier.named(via, name)) { BasicText(name) }
    }

    @Composable
    private fun Screen() {
        Column {
            Popover {
                PopoverTrigger(Modifier.named(via, "Draft")) { BasicText("Draft") }
                PopoverContent(keepMounted = true) { Inside("In popover") }
            }
            Tabs(defaultValue = "a") {
                TabsList {
                    TabsTab("a", Modifier.named(via, "First")) { BasicText("First") }
                    TabsTab("b", Modifier.named(via, "Second")) { BasicText("Second") }
                }
                TabsPanel("a") { Inside("In first") }
                TabsPanel("b", keepMounted = true) { Inside("In second") }
            }
            Accordion(keepMounted = true) {
                AccordionItem("more") {
                    AccordionHeader { AccordionTrigger(Modifier.named(via, "More")) { BasicText("More") } }
                    AccordionPanel { Inside("In accordion") }
                }
            }
        }
    }

    @Test
    fun closedContentIsNeitherListedNorFoundNorOperated() = agentTest(via, content = { Screen() }) {
        val screen = snapshot()
        assertTrue("\"In first\"" in screen, screen)
        for (name in listOf("In popover", "In second", "In accordion")) {
            assertFalse(name in screen, screen)
            assertEquals("no match", query("{\"text\":\"$name\"}"))
        }
        assertTrue(act(click("In popover")).isError)
        assertFalse(" popover" in screen, screen)
        assertEquals(0, pressed)
    }

    @Test
    fun aStepReachesKeptContentByOpeningItsPlace() = agentTest(via, content = { Screen() }) {
        ok(click("In second"), click("In accordion"))
        assertEquals(2, pressed)
    }

    @Test
    fun openedContentIsListed() = agentTest(via, content = { Screen() }) {
        ok(click("Draft"))
        assertTrue("\"In popover\"" in snapshot(), snapshot())
    }
}

class SemanticsKeptMountedTest : KeptMountedTest(Via.Semantics)

class RegistryKeptMountedTest : KeptMountedTest(Via.Registry)
