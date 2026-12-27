@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.components.input

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.maxLengthReject
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.input.KeyboardType
import com.mikepenz.uisdk.components.common.AgentRefusal
import com.mikepenz.uisdk.components.common.UiSlotKey
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.listpopup.act
import com.mikepenz.uisdk.components.listpopup.actions
import com.mikepenz.uisdk.components.listpopup.declarations
import com.mikepenz.uisdk.components.listpopup.spec
import com.mikepenz.uisdk.compose.semantics.AgentActionsKey
import com.mikepenz.uisdk.compose.semantics.AgentArg
import com.mikepenz.uisdk.core.change.ChangeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class InputActionTest {
    private val calls = mutableListOf<Triple<String, InputReason, ChangeSource>>()
    private var disabled by mutableStateOf(false)
    private var readOnly by mutableStateOf(false)
    private var cancel = false

    private fun ComposeUiTest.show(transformation: InputTransformation? = null) {
        setContent {
            Input(
                onValueChange = { v, d ->
                    calls += Triple(v, d.reason, d.source)
                    if (cancel) d.cancel()
                },
                disabled = disabled,
                readOnly = readOnly,
                inputTransformation = transformation,
            )
        }
    }

    private fun ComposeUiTest.text(on: String = "input"): String = slot(on).prop(SemanticsProperties.EditableText)!!.text

    private fun ComposeUiTest.run(name: String, vararg args: String, on: String = "input"): String? = act(on, name, *args)

    private val expected = listOf(spec("setValue", AgentArg("text", maxLength = 2000)), spec("clear"))

    @Test
    fun itDeclaresItsRow() = runComposeUiTest {
        show()
        assertEquals(expected, actions("input").map { it.spec })
        assertEquals(mapOf("setValue" to 1, "clear" to 1), declarations())
    }

    @Test
    fun itWritesAndClearsAsTheAgent() = runComposeUiTest {
        show()
        assertNull(run("setValue", "Milk"))
        waitForIdle()
        assertEquals("Milk", text())
        assertNull(run("setValue", "Milk"))
        assertNull(run("clear"))
        waitForIdle()
        assertEquals("", text())
        assertEquals(listOf("Milk", "").map { Triple(it, InputReason.Imperative, ChangeSource.Agent) }, calls)
    }

    @Test
    fun aDisabledOrReadOnlyInputIsLeftAlone() = runComposeUiTest {
        show()
        val all = listOf("setValue" to listOf("Milk"), "clear" to emptyList())
        disabled = true
        waitForIdle()
        for ((name, args) in all) assertEquals(AgentRefusal.DISABLED, run(name, *args.toTypedArray()), name)
        disabled = false
        readOnly = true
        waitForIdle()
        for ((name, args) in all) assertEquals(AgentRefusal.READ_ONLY, run(name, *args.toTypedArray()), name)
        assertEquals(emptyList(), calls)
    }

    @Test
    fun aCanceledChangeFailsAndOnlyOneLineIsTaken() = runComposeUiTest {
        show()
        assertEquals(AgentRefusal.ARGUMENTS, run("setValue", "a\nb"))
        assertEquals(AgentRefusal.ARGUMENTS, run("setValue", "a\tb"))
        assertEquals(AgentRefusal.ARGUMENTS, run("setValue", "x".repeat(2001)))
        assertEquals(emptyList(), calls)
        cancel = true
        assertEquals(AgentRefusal.CANCELED, run("setValue", "Milk"))
        waitForIdle()
        assertEquals("", text())
    }

    @Test
    fun whatCouldNotBeTypedIsNotWritten() = runComposeUiTest {
        show(InputTransformation.maxLengthReject(4))
        assertEquals(AgentRefusal.UNAVAILABLE, run("setValue", "Bread"))
        assertEquals(emptyList(), calls)
        assertNull(run("setValue", "Milk"))
        waitForIdle()
        assertEquals("Milk", text())
    }

    @Test
    fun aPasswordKeyboardDeclaresNothing() = runComposeUiTest {
        setContent {
            Input(keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
            Input(multiline = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword))
        }
        val fields = onAllNodes(SemanticsMatcher.expectValue(UiSlotKey, "input")).fetchSemanticsNodes()
        assertEquals(2, fields.size)
        fields.forEach { assertEquals(null, it.config.getOrNull(AgentActionsKey)) }
    }
}
