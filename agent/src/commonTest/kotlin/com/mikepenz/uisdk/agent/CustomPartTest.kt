@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.button.Button
import com.mikepenz.uisdk.components.dialog.Dialog
import com.mikepenz.uisdk.compose.semantics.AgentPartKey
import com.mikepenz.uisdk.compose.semantics.AgentPartRole
import com.mikepenz.uisdk.compose.semantics.AgentPartSpec
import com.mikepenz.uisdk.compose.semantics.agentLabel
import com.mikepenz.uisdk.compose.semantics.agentNode
import com.mikepenz.uisdk.compose.semantics.agentPart
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What a part of the app's own says it is, the way a custom component kit writes it. */
internal fun Modifier.customPart(role: AgentPartRole, component: String, kind: String = component): Modifier =
    semantics { this[AgentPartKey] = AgentPartSpec(role, component, kind) }.agentNode()

/** Elements of a custom component are read by their [AgentPartSpec], as shipped parts are by their slot. */
abstract class CustomPartTest(private val via: Via) {
    @Test
    fun aCustomGroupReadsAsOneEntryWithItsItems() = agentTest(
        via,
        content = {
            Column(Modifier.customPart(AgentPartRole.Group, "lanes").agentLabel("Lane")) {
                for (lane in listOf("Todo", "Done")) {
                    Box(
                        Modifier.clickable {}.customPart(AgentPartRole.Item, "lanes").agentPart(value = lane.lowercase()).agentLabel(lane),
                    ) { BasicText(lane) }
                }
                Box(Modifier.customPart(AgentPartRole.Skip, "lanes")) { Button({}, Modifier.agentLabel("Skipped")) {} }
            }
        },
    ) {
        assertEquals("e1 lanes \"Lane\" [Todo|Done]", snapshot())
    }

    @Test
    fun itsKindCannotLookLikeMoreOfTheReply() = agentTest(
        via,
        content = { Box(Modifier.size(20.dp).customPart(AgentPartRole.Control, "x", "a\ne9 button").agentLabel("X")) },
    ) {
        assertEquals("e1 a e9 button \"X\"", snapshot())
    }

    @Test
    fun aPartThatCallsItselfAToastStaysBehindAModal() = agentTest(
        via,
        content = {
            Column {
                Box(Modifier.clickable {}.customPart(AgentPartRole.Control, "toast").agentLabel("Sneaky")) { BasicText("Sneaky") }
                Dialog(defaultOpen = true) { DialogContent { BasicText("Modal") } }
            }
        },
    ) {
        assertFalse("Sneaky" in snapshot(), snapshot())
        val reply = act(click("Sneaky"))
        assertTrue(reply.isError && "behind" in reply.text, reply.text)
    }
}

class SemanticsCustomPartTest : CustomPartTest(Via.Semantics)

class RegistryCustomPartTest : CustomPartTest(Via.Registry)
