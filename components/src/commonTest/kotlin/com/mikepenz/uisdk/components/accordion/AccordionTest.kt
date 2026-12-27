package com.mikepenz.uisdk.components.accordion

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.accordion.AccordionScope
import com.mikepenz.uisdk.components.accordion.MultiAccordion
import com.mikepenz.uisdk.components.accordion.MultiAccordionApi
import com.mikepenz.uisdk.components.accordion.rememberMultiAccordionController
import com.mikepenz.uisdk.components.controlsupport.IgnoreWithArrowFocusTraversal
import com.mikepenz.uisdk.components.controlsupport.hasExpandedState
import com.mikepenz.uisdk.components.roving.hasSlot
import com.mikepenz.uisdk.components.roving.press
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class AccordionTest {
    @Composable
    private fun Demo(
        value: List<String>? = null,
        defaultValue: List<String> = emptyList(),
        onChange: ((List<String>, ChangeDetails<AccordionReason>) -> Unit)? = null,
        multiple: Boolean = false,
        collapsible: Boolean = true,
        disabled: Boolean = false,
        keepMounted: Boolean = false,
        controller: com.mikepenz.uisdk.core.change.Controller<AccordionApi<String>>? = null,
        multiController: com.mikepenz.uisdk.core.change.Controller<MultiAccordionApi<String>>? = null,
        onItemChange: ((String, Boolean, ChangeDetails<AccordionReason>) -> Unit)? = null,
        onComplete: ((String, Boolean) -> Unit)? = null,
    ) {
        val items: @Composable AccordionScope<String>.() -> Unit = {
            listOf("a", "b", "c").forEach { v ->
                AccordionItem(
                    v,
                    disabled = v == "b",
                    onOpenChange = { open, d -> onItemChange?.invoke(v, open, d) },
                    onOpenChangeComplete = { open -> onComplete?.invoke(v, open) },
                ) {
                    AccordionHeader(Modifier.testTag("h-$v")) {
                        AccordionTrigger(Modifier.testTag("t-$v").size(40.dp, 20.dp)) {}
                    }
                    AccordionPanel(Modifier.testTag("p-$v")) {
                        Box(Modifier.testTag("pc-$v").size(10.dp).focusable())
                    }
                }
            }
        }
        if (multiple) {
            MultiAccordion(
                value = value?.toSet(),
                defaultValue = defaultValue.toSet(),
                onValueChange = { v, d -> onChange?.invoke(v.toList(), d) },
                disabled = disabled,
                keepMounted = keepMounted,
                controller = multiController,
            ) { items() }
        } else {
            Accordion(
                value = value?.let { Controlled(it.firstOrNull()) },
                defaultValue = defaultValue.firstOrNull(),
                onValueChange = { v, d -> onChange?.invoke(listOfNotNull(v), d) },
                collapsible = collapsible,
                disabled = disabled,
                keepMounted = keepMounted,
                controller = controller,
            ) { items() }
        }
    }

    @Test
    fun tabVisitsEveryTriggerIncludingDisabledOnes() = runComposeUiTest {
        setContent { Demo() }
        press(Key.Tab)
        onNodeWithTag("t-a").assertIsFocused()
        press(Key.Tab)
        onNodeWithTag("t-b").assertIsFocused()
        press(Key.Tab)
        onNodeWithTag("t-c").assertIsFocused()
    }

    @Test
    @IgnoreWithArrowFocusTraversal
    fun arrowsHomeEndDoNothing() = runComposeUiTest {
        setContent { Demo() }
        press(Key.Tab)
        listOf(Key.DirectionDown, Key.DirectionRight, Key.MoveEnd, Key.DirectionUp, Key.MoveHome).forEach {
            press(it)
            onNodeWithTag("t-a").assertIsFocused()
        }
    }

    @Test
    fun enterAndSpaceToggleWithTriggerPressReason() = runComposeUiTest {
        val log = mutableListOf<Triple<List<String>, AccordionReason, ChangeSource>>()
        setContent { Demo(onChange = { v, d -> log += Triple(v, d.reason, d.source) }) }
        press(Key.Tab)
        press(Key.Enter)
        onNodeWithTag("p-a").assertExists()
        press(Key.Spacebar)
        onNodeWithTag("p-a").assertDoesNotExist()
        assertEquals(listOf(listOf("a"), emptyList()), log.map { it.first })
        assertTrue(log.all { it.second == AccordionReason.TriggerPress && it.third == ChangeSource.Keyboard })
    }

    @Test
    fun singleModeOpeningClosesTheOthers() = runComposeUiTest {
        setContent { Demo() }
        onNodeWithTag("t-a").performMouseInput { click() }
        onNodeWithTag("p-a").assertExists()
        onNodeWithTag("t-c").performMouseInput { click() }
        onNodeWithTag("p-c").assertExists()
        onNodeWithTag("p-a").assertDoesNotExist()
    }

    @Test
    fun multipleKeepsSeveralOpenInDocumentOrder() = runComposeUiTest {
        val log = mutableListOf<List<String>>()
        setContent { Demo(multiple = true, onChange = { v, _ -> log += v }) }
        onNodeWithTag("t-c").performMouseInput { click() }
        onNodeWithTag("t-a").performMouseInput { click() }
        onNodeWithTag("p-a").assertExists()
        onNodeWithTag("p-c").assertExists()
        assertEquals(listOf(listOf("c"), listOf("a", "c")), log)
    }

    @Test
    fun nonCollapsibleKeepsTheOpenItemOpen() = runComposeUiTest {
        val log = mutableListOf<List<String>>()
        setContent { Demo(defaultValue = listOf("a"), collapsible = false, onChange = { v, _ -> log += v }) }
        onNodeWithTag("t-a").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Disabled))
        onNodeWithTag("t-a").performMouseInput { click() }
        onNodeWithTag("p-a").assertExists()
        assertTrue(log.isEmpty())
        onNodeWithTag("t-c").performMouseInput { click() }
        onNodeWithTag("p-c").assertExists()
        onNodeWithTag("p-a").assertDoesNotExist()
    }

    @Test
    fun disabledItemIgnoresPressesButItsTriggerStaysFocusable() = runComposeUiTest {
        val log = mutableListOf<List<String>>()
        setContent { Demo(onChange = { v, _ -> log += v }) }
        press(Key.Tab)
        press(Key.Tab)
        onNodeWithTag("t-b").assertIsFocused()
        press(Key.Enter)
        press(Key.Spacebar)
        onNodeWithTag("t-b").performMouseInput { click() }
        assertTrue(log.isEmpty())
        onNodeWithTag("p-b").assertDoesNotExist()
    }

    @Test
    fun disabledAccordionBlocksEverything() = runComposeUiTest {
        val log = mutableListOf<List<String>>()
        setContent { Demo(disabled = true, onChange = { v, _ -> log += v }) }
        press(Key.Tab)
        onNodeWithTag("t-a").assertIsFocused()
        press(Key.Enter)
        assertTrue(log.isEmpty())
    }

    @Test
    fun itemCallbackRunsBeforeAccordionAndCancelCancelsTheChange() = runComposeUiTest {
        val order = mutableListOf<String>()
        var cancel = true
        setContent {
            Demo(
                onChange = { _, _ -> order += "accordion" },
                onItemChange = { v, open, d ->
                    order += "item:$v:$open"
                    if (cancel) d.cancel()
                },
            )
        }
        onNodeWithTag("t-a").performMouseInput { click() }
        assertEquals(listOf("item:a:true"), order)
        onNodeWithTag("p-a").assertDoesNotExist()
        cancel = false
        onNodeWithTag("t-a").performMouseInput { click() }
        assertEquals(listOf("item:a:true", "item:a:true", "accordion"), order)
        onNodeWithTag("p-a").assertExists()
    }

    @Test
    fun controlledValueFollowsTheCaller() = runComposeUiTest {
        var value by mutableStateOf(listOf<String>())
        val requested = mutableListOf<List<String>>()
        setContent { Demo(value = value, onChange = { v, _ -> requested += v }) }
        onNodeWithTag("t-a").performMouseInput { click() }
        assertEquals(listOf(listOf("a")), requested)
        onNodeWithTag("p-a").assertDoesNotExist()
        value = listOf("c")
        waitForIdle()
        onNodeWithTag("p-c").assertExists()
    }

    @Test
    fun keepMountedPanelsStayComposedAndHidden() = runComposeUiTest {
        setContent { Demo(keepMounted = true) }
        onNodeWithTag("p-c").assertExists().assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.HideFromAccessibility))
        assertEquals(androidx.compose.ui.unit.IntSize.Zero, onNodeWithTag("p-c").fetchSemanticsNode().size)
        onNodeWithTag("t-c").performMouseInput { click() }
        assertTrue(onNodeWithTag("p-c").fetchSemanticsNode().size != androidx.compose.ui.unit.IntSize.Zero)
    }

    @Test
    fun tabFromAnOpenTriggerEntersItsPanel() = runComposeUiTest {
        setContent { Demo(defaultValue = listOf("a")) }
        press(Key.Tab)
        press(Key.Tab)
        onNodeWithTag("pc-a").assertIsFocused()
        press(Key.Tab)
        onNodeWithTag("t-b").assertIsFocused()
    }

    @Test
    fun closingAPanelThatHoldsFocusMovesFocusToItsTrigger() = runComposeUiTest {
        lateinit var api: AccordionApi<String>
        setContent {
            val c = rememberAccordionController<String>()
            Demo(defaultValue = listOf("a"), controller = c)
            SideEffect { c.target?.let { api = it } }
        }
        press(Key.Tab)
        press(Key.Tab)
        onNodeWithTag("pc-a").assertIsFocused()
        assertTrue(api.close("a"))
        waitForIdle()
        onNodeWithTag("p-a").assertDoesNotExist()
        onNodeWithTag("t-a").assertIsFocused()
    }

    @Test
    fun onOpenChangeCompleteRunsAfterChangesButNotForInitiallyOpenItems() = runComposeUiTest {
        val done = mutableListOf<Pair<String, Boolean>>()
        setContent { Demo(defaultValue = listOf("a"), onComplete = { v, o -> done += v to o }) }
        waitForIdle()
        assertTrue(done.isEmpty())
        onNodeWithTag("t-c").performMouseInput { click() }
        waitForIdle()
        assertEquals(setOf("a" to false, "c" to true), done.toSet())
    }

    @Test
    fun exposesIndexHeadingSlotsAndExpandedState() = runComposeUiTest {
        setContent { Demo(defaultValue = listOf("a")) }
        waitForIdle()
        onNodeWithTag("h-a").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        onNodeWithTag("t-a").assert(hasExpandedState("expanded", true))
        onNodeWithTag("t-c").assert(hasExpandedState("collapsed", false))
        listOf("accordion", "accordion-item", "accordion-header", "accordion-trigger", "accordion-panel").forEach {
            assertTrue(onAllNodes(hasSlot(it)).fetchSemanticsNodes().isNotEmpty(), it)
        }
    }

    @Test
    fun controllerApi() = runComposeUiTest {
        lateinit var api: MultiAccordionApi<String>
        setContent {
            val c = rememberMultiAccordionController<String>()
            Demo(multiple = true, multiController = c)
            SideEffect { c.target?.let { api = it } }
        }
        waitForIdle()
        assertTrue(api.openAll())
        waitForIdle()
        assertEquals(setOf("a", "c"), api.value) // "b" is disabled
        assertTrue(api.isOpen("c"))
        assertTrue(api.close("a"))
        assertFalse(api.close("a"))
        assertTrue(api.toggle("a"))
        assertTrue(api.closeAll())
        waitForIdle()
        assertEquals(emptySet(), api.value)
        assertFalse(api.open("b"))
        runOnIdle { api.focus("c") } // focus is moved on the UI thread only
        waitForIdle()
        onNodeWithTag("t-c").assertIsFocused()
    }

    @Test
    fun keepMountedPanelsKeepRememberedStateAcrossOpenAndClose() = runComposeUiTest {
        var open by mutableStateOf(emptyList<String>())
        val seen = mutableSetOf<Any>()
        setContent {
            MultiAccordion(value = open.toSet(), keepMounted = true) {
                AccordionItem("a") {
                    AccordionPanel {
                        val token = remember { Any() }
                        SideEffect { seen.add(token) }
                        Box(Modifier.size(10.dp))
                    }
                }
            }
        }
        waitForIdle()
        listOf(listOf("a"), emptyList(), listOf("a")).forEach {
            open = it
            waitForIdle()
        }
        assertEquals(1, seen.size)
    }

    @Test
    fun closingAKeptMountedPanelThatHoldsFocusMovesFocusToItsTrigger() = runComposeUiTest {
        lateinit var api: AccordionApi<String>
        setContent {
            val c = rememberAccordionController<String>()
            Demo(defaultValue = listOf("a"), keepMounted = true, controller = c)
            SideEffect { c.target?.let { api = it } }
        }
        press(Key.Tab)
        press(Key.Tab)
        onNodeWithTag("pc-a").assertIsFocused()
        api.close("a")
        waitForIdle()
        onNodeWithTag("t-a").assertIsFocused()
        val hidden = onNodeWithTag("pc-a", useUnmergedTree = true).fetchSemanticsNode()
        assertFalse(hidden.layoutInfo.isPlaced)
        assertEquals(androidx.compose.ui.unit.IntSize.Zero, hidden.size)
        press(Key.Tab)
        onNodeWithTag("t-b").assertIsFocused()
    }

    @Test
    fun anItemCanVetoBeingClosedByASiblingOrTheController() = runComposeUiTest {
        lateinit var api: com.mikepenz.uisdk.core.change.Controller<AccordionApi<String>>
        val changes = mutableListOf<List<String>>()
        setContent {
            api = rememberAccordionController()
            Demo(
                defaultValue = listOf("a"),
                controller = api,
                onChange = { v, _ -> changes += v },
                onItemChange = { v, open, d -> if (v == "a" && !open) d.cancel() },
            )
        }
        onNodeWithTag("t-c").performClick()
        waitForIdle()
        onNodeWithTag("p-c").assertDoesNotExist()
        runOnIdle {
            api.call { it.setValue("c") }
            api.call { it.open("c") }
            api.call { it.setValue(null) }
        }
        waitForIdle()
        onNodeWithTag("p-a").assertExists()
        assertEquals(emptyList(), changes)
    }

    @Test
    fun onOpenChangeCompleteWaitsForAnAnimatedExit() = runComposeUiTest {
        val done = mutableListOf<Boolean>()
        var finish: () -> Unit = {}
        setContent {
            Accordion<String>(defaultValue = "a", collapsible = true) {
                AccordionItem("a", onOpenChangeComplete = { done += it }) {
                    AccordionHeader { AccordionTrigger(Modifier.testTag("t").size(40.dp, 20.dp)) {} }
                    AccordionPanel(animated = true) { finish = it.completeTransition }
                }
            }
        }
        onNodeWithTag("t").performMouseInput { click() }
        waitForIdle()
        assertTrue(done.isEmpty())
        runOnIdle { finish() }
        waitForIdle()
        assertEquals(listOf(false), done)
    }
}
