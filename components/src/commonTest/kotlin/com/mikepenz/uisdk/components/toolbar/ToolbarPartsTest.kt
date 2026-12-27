package com.mikepenz.uisdk.components.toolbar

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import com.mikepenz.uisdk.components.common.ReplacedParts
import com.mikepenz.uisdk.components.common.TextPartRender
import com.mikepenz.uisdk.components.controlsupport.editableText
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.hasFocus
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.roving.press
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class ToolbarPartsTest {
    private val parts = ReplacedParts()
    private val pressed = mutableListOf<String>()
    private var held: ToolbarApi? = null

    @Test
    fun everyPartTakesAnElementOfTheApp() = runComposeUiTest {
        setContent { Own() }
        with(parts) { assertReplaceable("toolbar", "toolbar-button", "toolbar-link", "toolbar-group", "toolbar-separator") }
    }

    @Test
    fun ownItemsJoinTheFocusOrder() = runComposeUiTest {
        parts.own = true
        setContent { Own() }
        slot("toolbar-button").performMouseInput { click() }
        runOnIdle { held?.focus() }
        waitForIdle()
        assertTrue(slot("toolbar-button").hasFocus())
        press(Key.DirectionRight)
        assertTrue(slot("toolbar-link").hasFocus())
        press(Key.Enter)
        assertEquals(listOf("button", "link"), pressed)
    }

    @Test
    fun anOwnTextFieldIsTheToolbarInput() = runComposeUiTest {
        val field: TextPartRender = { modifier, binding ->
            BasicTextField(
                state = binding.state,
                modifier = modifier.testTag("own"),
                enabled = !binding.disabled,
                readOnly = binding.readOnly,
                lineLimits = binding.lineLimits,
            )
        }
        setContent {
            Toolbar {
                ToolbarButton({}) { BasicText("B") }
                ToolbarInput(rememberTextFieldState(), render = field)
            }
        }
        slot("toolbar-button").focus()
        press(Key.DirectionRight)
        assertTrue(onNodeWithTag("own").hasFocus())
        assertTrue(slot("toolbar-input").hasFocus())
        onNodeWithTag("own").performTextInput("hi")
        assertEquals("hi", onNodeWithTag("own").editableText())
    }

    @androidx.compose.runtime.Composable
    private fun Own() {
        Toolbar(
            parts.modifier("toolbar"),
            render = parts.render("toolbar") { modifier, _, content -> Row(modifier) { content() } },
        ) {
            held = api
            ToolbarButton({ pressed += "button" }, parts.modifier("toolbar-button"), render = parts.render("toolbar-button")) {
                BasicText("B")
            }
            ToolbarSeparator(parts.modifier("toolbar-separator"), render = parts.render("toolbar-separator")) { BasicText("|") }
            ToolbarGroup(
                parts.modifier("toolbar-group"),
                render = parts.render("toolbar-group") { modifier, _, content -> Row(modifier) { content() } },
            ) {
                ToolbarLink({ pressed += "link" }, parts.modifier("toolbar-link"), render = parts.render("toolbar-link")) { BasicText("L") }
            }
        }
    }
}
