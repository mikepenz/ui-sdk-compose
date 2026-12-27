package com.mikepenz.uisdk.components.collapsible

import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import com.mikepenz.uisdk.components.common.ReplacedParts
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.roving.press
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class CollapsiblePartsTest {
    private val parts = ReplacedParts()
    private val heard = mutableListOf<Pair<Boolean, CollapsibleReason>>()
    private var held: CollapsibleApi? = null

    @Test
    fun everyPartTakesAnElementOfTheApp() = runComposeUiTest {
        setContent { Own(defaultOpen = true) }
        with(parts) { assertReplaceable("collapsible", "collapsible-trigger", "collapsible-panel") }
    }

    @Test
    fun anOwnTriggerOpensTheSamePanel() = runComposeUiTest {
        parts.own = true
        setContent { Own(defaultOpen = false) }
        slot("collapsible-trigger").performMouseInput { click() }
        slot("collapsible-panel").assertExists()
        slot("collapsible-trigger").focus()
        press(Key.Enter)
        slot("collapsible-panel").assertDoesNotExist()
        assertEquals(listOf(true to CollapsibleReason.TriggerPress, false to CollapsibleReason.TriggerPress), heard)
        runOnIdle { val _ = held?.open() }
        assertEquals(true to CollapsibleReason.Imperative, heard.last())
    }

    @androidx.compose.runtime.Composable
    private fun Own(defaultOpen: Boolean) {
        Collapsible(
            modifier = parts.modifier("collapsible"),
            defaultOpen = defaultOpen,
            onOpenChange = { open, details -> heard += open to details.reason },
            render = parts.render("collapsible"),
        ) {
            held = api
            CollapsibleTrigger(parts.modifier("collapsible-trigger"), render = parts.render("collapsible-trigger")) { BasicText("T") }
            CollapsiblePanel(parts.modifier("collapsible-panel"), render = parts.render("collapsible-panel")) { BasicText("P") }
        }
    }
}
