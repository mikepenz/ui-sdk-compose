@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.colorpicker.ColorPicker
import com.mikepenz.uisdk.compose.semantics.agentLabel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The named action of a color picker, through the bridge. */
abstract class ColorPickerActionsTest(private val via: Via) {
    private var value = ""

    @Test
    fun itIsOfferedAndRuns() = agentTest(
        via,
        AgentPolicy(actions = setOf("color-picker.setValue")),
        content = { ColorPicker(Modifier.size(100.dp).agentLabel("Accent"), onValueChange = { v, _ -> value = v }) {} },
    ) {
        assertTrue("run=[setValue(color)]" in snapshot(), snapshot())
        ok(runStep("Accent", "setValue", "#336699"))
        assertEquals("#336699", value)
    }
}

class SemanticsColorPickerActionsTest : ColorPickerActionsTest(Via.Semantics)

class RegistryColorPickerActionsTest : ColorPickerActionsTest(Via.Registry)
