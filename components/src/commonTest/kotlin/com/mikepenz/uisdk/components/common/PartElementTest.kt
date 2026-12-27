package com.mikepenz.uisdk.components.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.editableText
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.hasFocus
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.roving.press
import com.mikepenz.uisdk.compose.interaction.press
import com.mikepenz.uisdk.compose.semantics.AgentSecretKey
import com.mikepenz.uisdk.compose.semantics.agentSecret
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

private val secret = hasAnyAncestor(SemanticsMatcher.keyIsDefined(AgentSecretKey))

@OptIn(ExperimentalTestApi::class)
class PartElementTest {
    @Test
    fun withoutRenderThePartIsOneElement() = runComposeUiTest {
        var presses = 0
        setContent {
            PartElement(
                render = null,
                state = Unit,
                library = Modifier.testTag("caller").agentSecret(),
                wiring = Modifier.uiSlot("own-trigger").press { presses++ },
                content = { BasicText("Go") },
            )
        }
        val part = onNodeWithTag("caller")
        assertEquals("own-trigger", part.prop(UiSlotKey))
        assertEquals(Unit, part.prop(AgentSecretKey))
        part.performMouseInput { click() }
        assertEquals(1, presses)
    }

    @Test
    fun theElementOfTheAppIsThePartAndStaysInsideTheMarks() = runComposeUiTest {
        var presses = 0
        val focus = FocusRequester()
        setContent {
            PartElement(
                render = { wiring, state: String, content ->
                    Box(wiring.testTag("app")) {
                        BasicText(state)
                        content()
                    }
                },
                state = "open",
                library = Modifier.testTag("caller").focusRequester(focus).agentSecret(),
                wiring = Modifier.uiSlot("own-trigger").press { presses++ },
                content = { BasicText("Go") },
            )
        }
        val app = onNodeWithTag("app", useUnmergedTree = true)
        assertEquals("own-trigger", app.prop(UiSlotKey))
        assertNull(app.prop(AgentSecretKey))
        app.assert(secret)
        onNodeWithTag("app").performMouseInput { click() }
        assertEquals(1, presses)
        runOnIdle { val _ = focus.requestFocus() }
        assertTrue(onNodeWithTag("app").hasFocus())
        press(Key.Enter)
        assertEquals(2, presses)
        assertEquals(listOf("open", "Go"), onNodeWithTag("app").prop(SemanticsProperties.Text)?.map { it.text })
    }

    @Test
    fun anElementThatDropsTheWiringCannotLeaveTheMarks() = runComposeUiTest {
        setContent {
            PartElement(
                render = { _, _: Unit, _ -> Box(Modifier.testTag("rogue").press {}.size(20.dp)) },
                state = Unit,
                library = Modifier.agentSecret(),
                wiring = Modifier.uiSlot("own-trigger"),
                content = {},
            )
        }
        onNode(hasTestTag("rogue") and secret).assertExists()
    }

    @Test
    fun aSizeAskedOfThePartIsTheSizeOfTheElement() = runComposeUiTest {
        setContent {
            Column(Modifier.width(120.dp)) {
                PartElement(
                    render = { wiring, _: Unit, content -> Box(wiring.testTag("sized")) { content() } },
                    state = Unit,
                    library = Modifier.size(40.dp, 30.dp),
                    wiring = Modifier,
                    content = {},
                )
                PartElement(
                    render = { wiring, _: Unit, content -> Box(wiring.testTag("wide")) { content() } },
                    state = Unit,
                    library = Modifier.fillMaxWidth(),
                    wiring = Modifier,
                    content = { Box(Modifier.size(10.dp)) },
                )
            }
        }
        onNodeWithTag("sized").assertWidthIsEqualTo(40.dp).assertHeightIsEqualTo(30.dp)
        onNodeWithTag("wide").assertWidthIsEqualTo(120.dp).assertHeightIsEqualTo(10.dp)
    }

    @Test
    fun aTextElementTakesTheFieldOfThePart() = runComposeUiTest {
        val heard = mutableListOf<String>()
        setContent {
            val state = rememberTextFieldState()
            val field = UiTextBinding(
                state = state,
                disabled = false,
                readOnly = false,
                inputTransformation = InputTransformation { heard += asCharSequence().toString() },
                outputTransformation = null,
                keyboardOptions = KeyboardOptions.Default,
                onKeyboardAction = null,
                lineLimits = TextFieldLineLimits.SingleLine,
            )
            TextPartElement(
                render = { wiring, binding ->
                    BasicTextField(
                        state = binding.state,
                        modifier = wiring.testTag("field").size(100.dp, 20.dp),
                        enabled = !binding.disabled,
                        readOnly = binding.readOnly,
                        inputTransformation = binding.inputTransformation,
                        keyboardOptions = binding.keyboardOptions,
                        onKeyboardAction = binding.onKeyboardAction,
                        lineLimits = binding.lineLimits,
                        outputTransformation = binding.outputTransformation,
                    )
                },
                field = field,
                library = Modifier.agentSecret(),
                wiring = Modifier.uiSlot("own-input"),
                element = { error("not drawn with a render") },
            )
        }
        onNodeWithTag("field").focus()
        onNodeWithTag("field").performTextInput("hi")
        assertEquals("hi", onNodeWithTag("field").editableText())
        assertEquals(listOf("hi"), heard)
        assertEquals("own-input", onNodeWithTag("field").prop(UiSlotKey))
        onNode(hasTestTag("field") and secret).assertExists()
    }
}
