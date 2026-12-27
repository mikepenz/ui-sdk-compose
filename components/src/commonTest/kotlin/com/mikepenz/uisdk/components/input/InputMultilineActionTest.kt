@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.components.input

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.v2.runComposeUiTest
import com.mikepenz.uisdk.components.common.AgentRefusal
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.listpopup.act
import com.mikepenz.uisdk.components.listpopup.actions
import com.mikepenz.uisdk.components.listpopup.spec
import com.mikepenz.uisdk.compose.semantics.AgentArg
import com.mikepenz.uisdk.core.change.ChangeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class InputMultilineActionTest {
    private val calls = mutableListOf<Triple<String, InputReason, ChangeSource>>()

    @Test
    fun itWritesLinesAndClearsAsTheAgent() = runComposeUiTest {
        var readOnly by mutableStateOf(false)
        setContent { Input(multiline = true, onValueChange = { v, d -> calls += Triple(v, d.reason, d.source) }, readOnly = readOnly) }
        assertEquals(
            listOf(spec("setValue", AgentArg("text", maxLength = 10_000)), spec("clear")),
            actions("input").map { it.spec },
        )
        assertNull(act("input", "setValue", "one\n\ttwo"))
        waitForIdle()
        assertEquals("one\n\ttwo", slot("input").prop(SemanticsProperties.EditableText)!!.text)
        assertEquals(AgentRefusal.ARGUMENTS, act("input", "setValue", "a\u0007b"))
        assertNull(act("input", "clear"))
        assertEquals(listOf("one\n\ttwo", "").map { Triple(it, InputReason.Imperative, ChangeSource.Agent) }, calls)
        readOnly = true
        waitForIdle()
        assertEquals(AgentRefusal.READ_ONLY, act("input", "setValue", "three"))
        assertEquals(AgentRefusal.READ_ONLY, act("input", "clear"))
        assertEquals(2, calls.size)
    }
}
