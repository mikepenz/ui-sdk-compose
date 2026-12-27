package com.mikepenz.uisdk.components.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.accordion.Accordion
import com.mikepenz.uisdk.components.checkbox.Checkbox
import com.mikepenz.uisdk.components.collapsible.Collapsible
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.navigationmenu.NavigationMenu
import com.mikepenz.uisdk.components.radio.RadioGroup
import com.mikepenz.uisdk.components.tabs.Tabs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class PartTransitionTest {
    private class Seen {
        var ending = false
        var starting = false
        var complete: () -> Unit = {}

        fun see(starting: Boolean, ending: Boolean, complete: () -> Unit) {
            this.starting = this.starting || starting
            this.ending = ending
            this.complete = complete
        }
    }

    @Test
    fun collapsiblePanelStaysUntilCompleted() = runComposeUiTest {
        val seen = Seen()
        setContent {
            Collapsible {
                CollapsibleTrigger { Box(Modifier.size(20.dp)) }
                CollapsiblePanel(animated = true) {
                    seen.see(it.startingStyle, it.endingStyle, it.completeTransition)
                    Box(Modifier.size(10.dp).testTag("panel"))
                }
            }
        }
        slot("collapsible-trigger").performMouseInput { click() }
        waitForIdle()
        assertTrue(seen.starting)
        assertFalse(seen.ending)
        slot("collapsible-trigger").performMouseInput { click() }
        waitForIdle()
        assertTrue(seen.ending)
        runOnIdle { seen.complete() }
        waitForIdle()
        onNodeWithTag("panel", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun accordionPanelStaysUntilCompleted() = runComposeUiTest {
        val seen = Seen()
        setContent {
            Accordion<String>(defaultValue = "a") {
                AccordionItem("a") {
                    AccordionHeader { AccordionTrigger { Box(Modifier.size(20.dp)) } }
                    AccordionPanel(animated = true) {
                        seen.see(it.startingStyle, it.endingStyle, it.completeTransition)
                        Box(Modifier.size(10.dp).testTag("panel"))
                    }
                }
            }
        }
        waitForIdle()
        assertFalse(seen.starting)
        slot("accordion-trigger").performMouseInput { click() }
        waitForIdle()
        assertTrue(seen.ending)
        runOnIdle { seen.complete() }
        waitForIdle()
        onNodeWithTag("panel", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun leavingTabsPanelStaysBesideTheNewOne() = runComposeUiTest {
        val seen = Seen()
        setContent {
            Tabs<String>(defaultValue = "a") {
                TabsList {
                    TabsTab("a") { Box(Modifier.size(20.dp).testTag("tab-a")) }
                    TabsTab("b") { Box(Modifier.size(20.dp).testTag("tab-b")) }
                }
                TabsPanel("a", animated = true) {
                    seen.see(it.startingStyle, it.endingStyle, it.completeTransition)
                    Box(Modifier.size(10.dp).testTag("a"))
                }
                TabsPanel("b", animated = true) { Box(Modifier.size(10.dp).testTag("b")) }
            }
        }
        onNodeWithTag("tab-b", useUnmergedTree = true).performMouseInput { click() }
        waitForIdle()
        assertTrue(seen.ending)
        onNodeWithTag("b").assertExists()
        runOnIdle { seen.complete() }
        waitForIdle()
        onNodeWithTag("a", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun indicatorsStayUntilCompleted() = runComposeUiTest {
        val check = Seen()
        val radio = Seen()
        setContent {
            Column {
                Checkbox {
                    CheckboxIndicator(animated = true) {
                        check.see(it.startingStyle, it.endingStyle, it.completeTransition)
                        Box(Modifier.size(10.dp).testTag("check"))
                    }
                    Box(Modifier.size(20.dp))
                }
                RadioGroup<String>(defaultValue = "a") {
                    Radio("a") {
                        RadioIndicator(animated = true) {
                            radio.see(it.startingStyle, it.endingStyle, it.completeTransition)
                            Box(Modifier.size(10.dp).testTag("radio"))
                        }
                    }
                    Radio("b") { Box(Modifier.size(20.dp).testTag("other")) }
                }
            }
        }
        slot("checkbox").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("check", useUnmergedTree = true).assertExists()
        slot("checkbox").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("other", useUnmergedTree = true).performMouseInput { click() }
        waitForIdle()
        assertEquals(listOf(true, true), listOf(check.ending, radio.ending))
        runOnIdle {
            check.complete()
            radio.complete()
        }
        waitForIdle()
        onNodeWithTag("check", useUnmergedTree = true).assertDoesNotExist()
        onNodeWithTag("radio", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun navigationMenuPanelInlineStaysUntilCompleted() = navigationMenu(viewport = false)

    @Test
    fun navigationMenuPanelInViewportStaysUntilCompleted() = navigationMenu(viewport = true)

    private fun navigationMenu(viewport: Boolean) = runComposeUiTest {
        val seen = Seen()
        setContent {
            NavigationMenu {
                NavigationMenuList {
                    NavigationMenuItem("a") {
                        NavigationMenuTrigger { Box(Modifier.size(20.dp).testTag("open")) }
                        NavigationMenuContent(animated = true) {
                            seen.see(it.startingStyle, it.endingStyle, it.completeTransition)
                            Box(Modifier.size(10.dp).testTag("panel"))
                        }
                    }
                }
                if (viewport) NavigationMenuViewport()
            }
        }
        onNodeWithTag("open", useUnmergedTree = true).performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("panel").assertExists()
        onNodeWithTag("open", useUnmergedTree = true).performMouseInput { click() }
        waitForIdle()
        assertTrue(seen.ending)
        onNodeWithTag("panel", useUnmergedTree = true).assertExists()
        runOnIdle { seen.complete() }
        waitForIdle()
        onNodeWithTag("panel", useUnmergedTree = true).assertDoesNotExist()
    }
}
