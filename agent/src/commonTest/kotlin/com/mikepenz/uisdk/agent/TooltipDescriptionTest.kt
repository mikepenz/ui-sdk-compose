package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.button.Button
import com.mikepenz.uisdk.components.tooltip.Tooltip
import com.mikepenz.uisdk.components.tooltip.TooltipType
import kotlinx.coroutines.test.TestResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What the agent reads of a tooltip: a description is no name and no line of the screen, a label names its control. */
abstract class TooltipDescriptionTest(private val via: Via) {
    @Test
    fun aDescriptionNamesNothing(): TestResult {
        var pressed = 0
        return agentTest(via, content = {
            Column {
                Button({ pressed++ }) {
                    Tooltip(text = "Removes it for good", type = TooltipType.Description) {
                        TooltipTrigger(focusable = false) { BasicText("Delete", Modifier.named(via, "Delete")) }
                    }
                }
                Tooltip(text = "Writes to disk", type = TooltipType.Description) {
                    TooltipTrigger(Modifier.size(80.dp, 30.dp), focusable = false) {
                        Button({}) { BasicText("Save", Modifier.named(via, "Save")) }
                    }
                }
            }
        }) {
            val seen = snapshot()
            assertFalse("Removes it" in seen || "Writes to disk" in seen, seen)
            assertTrue("button \"Delete\"" in seen && "button \"Save\"" in seen, seen)
            ok(click("Delete"))
            assertEquals(1, pressed)
        }
    }

    @Test
    fun aLabelNamesTheButtonItWraps(): TestResult {
        var pressed = 0
        return agentTest(via, content = {
            Tooltip(text = "Close") {
                TooltipTrigger(focusable = false) { Button({ pressed++ }) { Box(Modifier.size(20.dp)) } }
            }
        }) {
            val seen = snapshot()
            assertEquals(listOf("button \"Close\""), seen.lines().filter { "Close" in it }.map { it.trim().substringAfter(' ') }, seen)
            ok(click("Close"))
            assertEquals(1, pressed)
        }
    }
}

class SemanticsTooltipDescriptionTest : TooltipDescriptionTest(Via.Semantics)

class RegistryTooltipDescriptionTest : TooltipDescriptionTest(Via.Registry)
