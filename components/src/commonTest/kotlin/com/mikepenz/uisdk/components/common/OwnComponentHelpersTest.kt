package com.mikepenz.uisdk.components.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.editableText
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.hasFocus
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.overlay.OverlayPage
import com.mikepenz.uisdk.components.roving.press
import com.mikepenz.uisdk.components.toggle.Toggle
import com.mikepenz.uisdk.components.toolbar.Toolbar
import com.mikepenz.uisdk.components.tooltip.Tooltip
import com.mikepenz.uisdk.compose.interaction.press
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A text field of an app's own whose owner may answer late: typed text stays, the owner's own changes win. */
@Composable
private fun OwnField(value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val state = rememberTextFieldState(value)
    val echo = remember { ControlledEcho<String>() }
    val latest by rememberUpdatedState(onValueChange)
    val report = remember {
        InputTransformation {
            val next = asCharSequence().toString()
            if (next != originalText.toString()) {
                latest(next)
                echo.report(next)
            }
        }
    }
    SideEffect {
        if (echo.takes(value, state.text.toString(), restore = false)) state.setTextAndPlaceCursorAtEnd(value)
    }
    echo.Settle { owner -> if (state.text.toString() != owner) state.setTextAndPlaceCursorAtEnd(owner) }
    BasicTextField(state, modifier, inputTransformation = report)
}

@OptIn(ExperimentalTestApi::class)
class OwnComponentHelpersTest {
    @Test
    fun anOwnControlTakesTheNameOfTheTooltipAroundIt() = runComposeUiTest {
        setContent {
            OverlayPage {
                Column {
                    Tooltip(text = "Close") {
                        TooltipTrigger(focusable = false) {
                            Box(Modifier.testTag("own").takesOfferedName().press {}.size(20.dp))
                        }
                    }
                    Tooltip(text = "Delete") {
                        TooltipTrigger(focusable = false) {
                            val named = Modifier.testTag("named").semantics { contentDescription = "Remove row" }
                            Box(named.takesOfferedName().press {}.size(20.dp))
                        }
                    }
                    Box(Modifier.testTag("alone").takesOfferedName().press {}.size(20.dp))
                }
            }
        }
        waitForIdle()
        assertEquals(listOf("Close"), onNodeWithTag("own").prop(SemanticsProperties.ContentDescription))
        assertEquals(listOf("Remove row"), onNodeWithTag("named").prop(SemanticsProperties.ContentDescription))
        assertNull(onNodeWithTag("alone").prop(SemanticsProperties.ContentDescription))
    }

    @Test
    fun looseParts() = runComposeUiTest {
        val group = UiGroup("select", owner = Any(), value = "Blue")
        setContent {
            Column {
                Box(Modifier.testTag("trigger").uiGroup(group).size(20.dp))
                Box(Modifier.testTag("value").uiGroup(group).size(20.dp))
                Box(Modifier.testTag("none").uiGroup(null).size(20.dp))
            }
        }
        assertTrue(onNodeWithTag("trigger").prop(UiGroupKey) === group)
        assertTrue(onNodeWithTag("value").prop(UiGroupKey) === group)
        assertNull(onNodeWithTag("none").prop(UiGroupKey))
    }

    @Test
    fun detachedContentIsNoPartOfTheToolbarAroundIt() = runComposeUiTest {
        setContent {
            Toolbar {
                Row {
                    ToolbarButton({}, Modifier.testTag("first").size(20.dp)) {}
                    ToolbarButton({}, Modifier.testTag("last").size(20.dp)) {}
                    // What a popup of the app's own passes to `PopupContent`.
                    CompositionLocalProvider(*detachedLocals()) { Toggle(Modifier.testTag("detached").size(20.dp)) {} }
                }
            }
        }
        onNodeWithTag("first").focus()
        press(Key.MoveEnd)
        assertTrue(onNodeWithTag("last").hasFocus())
    }

    @Test
    fun handedOverContentFollowsItsData() = runComposeUiTest {
        var text by mutableStateOf("first")
        setContent { HandedOver { BasicText(text, Modifier.testTag("text")) } }
        waitForIdle()
        text = "second"
        waitForIdle()
        assertEquals("second", onNodeWithTag("text").prop(SemanticsProperties.Text)?.single()?.text)
    }

    @Test
    fun anOwnFieldKeepsWhatIsTypedWhileItsOwnerAnswersLate() = runComposeUiTest {
        var value by mutableStateOf("")
        val asked = mutableListOf<String>()
        mainClock.autoAdvance = false
        setContent { OwnField(value, { asked += it }, Modifier.testTag("field").size(100.dp, 20.dp)) }
        mainClock.advanceTimeByFrame()
        onNodeWithTag("field").focus()
        listOf("a", "b", "c").forEach { onNodeWithTag("field").performTextInput(it) }
        assertEquals(listOf("a", "ab", "abc"), asked)
        // The first two answers arrive after the third key: they are old news.
        for (answer in asked) {
            value = answer
            mainClock.advanceTimeByFrame()
            assertEquals("abc", onNodeWithTag("field").editableText())
        }
        value = "owner"
        mainClock.advanceTimeByFrame()
        assertEquals("owner", onNodeWithTag("field").editableText())
        // Never answered: the owner refused it.
        onNodeWithTag("field").performTextInput("!")
        assertEquals("owner!", onNodeWithTag("field").editableText())
        mainClock.advanceTimeBy(400)
        assertEquals("owner!", onNodeWithTag("field").editableText())
        mainClock.advanceTimeBy(200)
        assertEquals("owner", onNodeWithTag("field").editableText())
    }
}
