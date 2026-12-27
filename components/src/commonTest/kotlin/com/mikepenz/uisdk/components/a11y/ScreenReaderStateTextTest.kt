package com.mikepenz.uisdk.components.a11y

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsConfiguration
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.accordion.Accordion
import com.mikepenz.uisdk.components.button.Button
import com.mikepenz.uisdk.components.collapsible.Collapsible
import com.mikepenz.uisdk.components.common.StepStatus
import com.mikepenz.uisdk.components.controlsupport.expandedText
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.navigationmenu.NavigationMenu
import com.mikepenz.uisdk.components.pagination.Pagination
import com.mikepenz.uisdk.components.separator.Separator
import com.mikepenz.uisdk.components.stepper.Stepper
import com.mikepenz.uisdk.components.timeline.Timeline
import com.mikepenz.uisdk.components.tree.Tree
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.popup.PopupSemantics
import com.mikepenz.uisdk.compose.semantics.AgentBusyKey
import com.mikepenz.uisdk.compose.semantics.LocalScreenReaderStrings
import com.mikepenz.uisdk.compose.semantics.ScreenReaderStrings
import com.mikepenz.uisdk.core.tree.TreeItemData
import kotlinx.coroutines.awaitCancellation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The state text the components write comes from [LocalScreenReaderStrings]. */
@OptIn(ExperimentalTestApi::class)
class ScreenReaderStateTextTest {
    private val german = ScreenReaderStrings(
        expanded = "Offen",
        collapsed = "Zu",
        busy = "Beschäftigt",
        currentPage = "aktuelle Seite",
        currentStep = "aktueller Schritt",
        upcoming = "steht an",
        completed = "erledigt",
        horizontal = "waagrecht",
        vertical = "senkrecht",
    )

    private fun ComposeUiTest.show(content: @Composable () -> Unit) {
        setContent {
            CompositionLocalProvider(LocalScreenReaderStrings provides german) {
                PopupHost(Modifier.fillMaxSize()) { Column { content() } }
            }
        }
    }

    private fun ComposeUiTest.config(slot: String, index: Int = 0): SemanticsConfiguration =
        onAllNodes(com.mikepenz.uisdk.components.controlsupport.hasSlot(slot))[index].fetchSemanticsNode().config

    private fun ComposeUiTest.state(slot: String, index: Int = 0): String? =
        config(slot, index).getOrNull(SemanticsProperties.StateDescription)

    private fun ComposeUiTest.expandedKey(slot: String): Boolean? = config(slot).getOrNull(PopupSemantics.Expanded)

    @Test
    fun aPendingButtonSaysSoInTheAppsWordsAndMarksItselfBusy() = runComposeUiTest {
        show { Button(onClick = { awaitCancellation() }, modifier = Modifier.testTag("save").size(80.dp, 30.dp)) { BasicText("Save") } }
        assertNull(config("button").getOrNull(AgentBusyKey))
        onNodeWithTag("save").performClick()
        waitForIdle()
        assertEquals("Beschäftigt", state("button"))
        assertEquals(Unit, config("button").getOrNull(AgentBusyKey))
    }

    @Test
    fun sectionsAndTreesSayExpandedAndCollapsed() = runComposeUiTest {
        val data = listOf(TreeItemData("src", "src", children = listOf(TreeItemData("main", "main"))))
        show {
            Collapsible {
                CollapsibleTrigger(Modifier.size(80.dp, 30.dp)) { BasicText("More") }
            }
            Accordion<String> {
                AccordionItem("a") {
                    AccordionHeader { AccordionTrigger(Modifier.size(80.dp, 30.dp)) { BasicText("A") } }
                }
            }
            NavigationMenu {
                NavigationMenuList {
                    NavigationMenuItem("products") {
                        NavigationMenuTrigger(Modifier.size(80.dp, 30.dp)) { BasicText("Products") }
                    }
                }
            }
            Tree(items = data) {
                TreeItems { row -> TreeItemLabel { TreeItemIndicator(Modifier.size(10.dp)) {} } }
            }
        }
        assertEquals("Zu", state("collapsible-trigger"))
        assertEquals(false, expandedKey("collapsible-trigger"))
        assertEquals(expandedText("zu"), state("accordion-trigger"))
        assertEquals("zu", state("navigation-menu-trigger"))
        assertEquals(false, expandedKey("navigation-menu-trigger"))
        assertEquals("Zu", state("tree-item-indicator"))
        assertEquals(false, expandedKey("tree-item-indicator"))

        onAllNodes(com.mikepenz.uisdk.components.controlsupport.hasSlot("collapsible-trigger"))[0].performClick()
        waitForIdle()
        assertEquals("Offen", state("collapsible-trigger"))
        assertEquals(true, expandedKey("collapsible-trigger"))
    }

    @Test
    fun currentItemsAndStepsAndTheOrientationOfASeparator() = runComposeUiTest {
        show {
            Pagination(pageCount = 3) {
                PaginationLink(1, Modifier.size(20.dp)) { BasicText("1") }
            }
            Stepper(defaultValue = "b") {
                StepperList {
                    StepperItem("a", completed = true) { StepperTrigger(Modifier.size(20.dp)) { BasicText("A") } }
                    StepperItem("b") { StepperTrigger(Modifier.size(20.dp)) { BasicText("B") } }
                    StepperItem("c") { StepperTrigger(Modifier.size(20.dp)) { BasicText("C") } }
                }
            }
            Timeline(busy = true, feed = true) {
                TimelineItem(Modifier.size(20.dp), status = StepStatus.Current) { BasicText("Now") }
            }
            Separator(Modifier.size(20.dp, 1.dp))
        }
        assertEquals("aktuelle Seite", state("pagination-link"))
        assertEquals("erledigt", state("stepper-trigger", 0))
        assertEquals("aktueller Schritt", state("stepper-trigger", 1))
        assertEquals("steht an", state("stepper-trigger", 2))
        assertEquals("beschäftigt", state("timeline"))
        assertEquals("aktueller Schritt", state("timeline-item"))
        assertEquals("waagrecht", slot("separator").fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription))
    }
}
