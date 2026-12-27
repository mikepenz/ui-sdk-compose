package com.mikepenz.uisdk.components.toggle

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.IgnoreWithArrowFocusTraversal
import com.mikepenz.uisdk.components.roving.assertNotFocused
import com.mikepenz.uisdk.components.roving.hasSlot
import com.mikepenz.uisdk.components.roving.press
import com.mikepenz.uisdk.components.toggle.MultiToggleGroup
import com.mikepenz.uisdk.components.toggle.ToggleGroupScope
import com.mikepenz.uisdk.components.toggle.ToggleGroupState
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class ToggleGroupTest {
    @Composable
    private fun Group(
        value: Set<String>? = null,
        defaultValue: Set<String> = emptySet(),
        onChange: ((Set<String>, ChangeDetails<ToggleGroupReason>) -> Unit)? = null,
        multiple: Boolean = false,
        deselectable: Boolean = true,
        disabled: Boolean = false,
        orientation: Orientation = Orientation.Horizontal,
        loop: Boolean = true,
        controller: com.mikepenz.uisdk.core.change.Controller<ToggleGroupApi<String>>? = null,
        onPressed: ((Boolean, ChangeDetails<ToggleReason>) -> Unit)? = null,
    ) {
        Column {
            val items: @Composable ToggleGroupScope<String>.(ToggleGroupState<String>) -> Unit = {
                listOf("bold", "italic", "underline", "strike").forEach { v ->
                    Toggle(v, Modifier.testTag(v).size(20.dp), disabled = v == "underline", onPressedChange = onPressed) {}
                }
            }
            if (multiple) {
                MultiToggleGroup(value = value, defaultValue = defaultValue, onValueChange = onChange, disabled = disabled, orientation = orientation, loop = loop, controller = controller, content = items)
            } else {
                ToggleGroup(value = value?.let { Controlled(it.firstOrNull()) },
                    defaultValue = defaultValue.firstOrNull(),
                    onValueChange = onChange?.let { change -> { v: String?, d -> change(setOfNotNull(v), d) } },
                    deselectable = deselectable,
                    disabled = disabled,
                    orientation = orientation,
                    loop = loop,
                    controller = controller, content = items)
            }

            Box(Modifier.testTag("after").size(10.dp).focusable())
        }
    }

    @Test
    fun groupIsOneTabStopEnteringOnTheFirstPressedEnabledToggle() = runComposeUiTest {
        setContent { Group(defaultValue = setOf("underline", "italic"), multiple = true) }
        press(Key.Tab)
        onNodeWithTag("italic").assertIsFocused()
        press(Key.Tab)
        onNodeWithTag("after").assertIsFocused()
    }

    @Test
    fun tabEntersOnFirstEnabledWhenNothingIsPressedAndRemembersLastFocus() = runComposeUiTest {
        setContent { Group() }
        press(Key.Tab)
        onNodeWithTag("bold").assertIsFocused()
        press(Key.DirectionRight)
        onNodeWithTag("italic").assertIsFocused()
        press(Key.Tab)
        onNodeWithTag("after").assertIsFocused()
        press(Key.Tab, shift = true)
        onNodeWithTag("italic").assertIsFocused()
    }

    @Test
    fun arrowsOnlyMoveFocusAndNeverPress() = runComposeUiTest {
        val log = mutableListOf<Set<String>>()
        setContent { Group(onChange = { v, _ -> log += v }) }
        onNodeWithTag("bold").requestFocus()
        press(Key.DirectionRight)
        onNodeWithTag("italic").assertIsFocused().assertIsOff()
        press(Key.DirectionRight)
        onNodeWithTag("underline").assertIsFocused() // disabled stays reachable
        press(Key.MoveEnd)
        onNodeWithTag("strike").assertIsFocused()
        press(Key.DirectionRight)
        onNodeWithTag("bold").assertIsFocused() // wraps
        press(Key.DirectionLeft)
        onNodeWithTag("strike").assertIsFocused()
        press(Key.MoveHome)
        onNodeWithTag("bold").assertIsFocused()
        assertTrue(log.isEmpty())
    }

    @Test
    @IgnoreWithArrowFocusTraversal
    fun theCrossAxisArrowIsLeftAlone() = runComposeUiTest {
        setContent { Group() }
        onNodeWithTag("bold").requestFocus()
        press(Key.DirectionDown)
        onNodeWithTag("bold").assertIsFocused()
    }

    @Test
    fun loopFalseAndVerticalOrientation() = runComposeUiTest {
        setContent { Group(orientation = Orientation.Vertical, loop = false) }
        onNodeWithTag("bold").requestFocus()
        press(Key.DirectionRight)
        onNodeWithTag("bold").assertIsFocused()
        press(Key.DirectionUp)
        onNodeWithTag("bold").assertIsFocused()
        press(Key.DirectionDown)
        onNodeWithTag("italic").assertIsFocused()
    }

    @Test
    fun rtlSwapsArrows() = runComposeUiTest {
        setContent { CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) { Group() } }
        onNodeWithTag("bold").requestFocus()
        press(Key.DirectionLeft)
        onNodeWithTag("italic").assertIsFocused()
    }

    @Test
    fun singleModePressReplacesAndDeselects() = runComposeUiTest {
        val log = mutableListOf<Triple<Set<String>, ToggleGroupReason, ChangeSource>>()
        setContent { Group(onChange = { v, d -> log += Triple(v, d.reason, d.source) }) }
        onNodeWithTag("bold").performMouseInput { click() }
        onNodeWithTag("bold").assertIsOn()
        onNodeWithTag("italic").performMouseInput { click() }
        onNodeWithTag("bold").assertIsOff()
        onNodeWithTag("italic").assertIsOn()
        onNodeWithTag("italic").performMouseInput { click() }
        onNodeWithTag("italic").assertIsOff()
        assertEquals(listOf(setOf("bold"), setOf("italic"), emptySet()), log.map { it.first })
        assertTrue(log.all { it.second == ToggleGroupReason.ItemPress && it.third == ChangeSource.Mouse })
    }

    @Test
    fun deselectableFalseKeepsOneToggleOn() = runComposeUiTest {
        setContent { Group(defaultValue = setOf("bold"), deselectable = false) }
        onNodeWithTag("bold").requestFocus()
        press(Key.Spacebar)
        onNodeWithTag("bold").assertIsOn()
        onNodeWithTag("italic").performMouseInput { click() }
        onNodeWithTag("italic").assertIsOn()
        onNodeWithTag("bold").assertIsOff()
    }

    @Test
    fun multipleKeepsDocumentOrderAndEnterAndSpacePress() = runComposeUiTest {
        val log = mutableListOf<Set<String>>()
        setContent { Group(multiple = true, onChange = { v, _ -> log += v }) }
        onNodeWithTag("bold").requestFocus()
        press(Key.MoveEnd)
        press(Key.Enter)
        press(Key.MoveHome)
        press(Key.Spacebar)
        assertEquals(listOf(setOf("strike"), setOf("bold", "strike")), log)
        onNodeWithTag("strike").performMouseInput { click() }
        onNodeWithTag("strike").assertIsOff()
        onNodeWithTag("bold").assertIsOn()
    }

    @Test
    fun disabledToggleIgnoresPresses() = runComposeUiTest {
        val log = mutableListOf<Set<String>>()
        setContent { Group(onChange = { v, _ -> log += v }) }
        onNodeWithTag("underline").requestFocus()
        press(Key.Spacebar)
        onNodeWithTag("underline").performMouseInput { click() }
        assertTrue(log.isEmpty())
        onNodeWithTag("underline").assertIsOff()
    }

    @Test
    fun disabledGroupKeepsTabStopButIgnoresPresses() = runComposeUiTest {
        val log = mutableListOf<Set<String>>()
        setContent { Group(disabled = true, onChange = { v, _ -> log += v }) }
        press(Key.Tab)
        onNodeWithTag("bold").assertIsFocused()
        press(Key.Spacebar)
        assertTrue(log.isEmpty())
    }

    @Test
    fun itemCallbackRunsFirstAndCancelCancelsGroupChange() = runComposeUiTest {
        val order = mutableListOf<String>()
        setContent {
            Group(
                onChange = { _, _ -> order += "group" },
                onPressed = { pressed, d ->
                    order += "item:$pressed"
                    d.cancel()
                },
            )
        }
        onNodeWithTag("bold").performMouseInput { click() }
        assertEquals(listOf("item:true"), order)
        onNodeWithTag("bold").assertIsOff()
    }

    @Test
    fun itemCallbackThenGroupCallback() = runComposeUiTest {
        val order = mutableListOf<String>()
        setContent { Group(onChange = { _, _ -> order += "group" }, onPressed = { p, _ -> order += "item:$p" }) }
        onNodeWithTag("bold").performMouseInput { click() }
        assertEquals(listOf("item:true", "group"), order)
        onNodeWithTag("bold").assertIsOn()
    }

    @Test
    fun controlledValueFollowsTheCaller() = runComposeUiTest {
        var value by mutableStateOf(setOf("bold"))
        setContent { Group(value = value, onChange = { _, _ -> }) }
        onNodeWithTag("italic").performMouseInput { click() }
        onNodeWithTag("bold").assertIsOn()
        onNodeWithTag("italic").assertIsOff()
        value = setOf("italic")
        waitForIdle()
        onNodeWithTag("italic").assertIsOn()
    }

    @Test
    fun exposesSlots() = runComposeUiTest {
        setContent { Group() }
        onNode(hasSlot("toggle-group")).assertExists()
        onNode(hasSlot("toggle") and androidx.compose.ui.test.hasTestTag("bold")).assertExists()
    }

    @Test
    fun controllerApi() = runComposeUiTest {
        lateinit var api: ToggleGroupApi<String>
        setContent {
            val c = rememberToggleGroupController<String>()
            Group(multiple = true, controller = c)
            SideEffect { c.target?.let { api = it } }
        }
        waitForIdle()
        assertTrue(api.toggle("strike"))
        assertTrue(api.toggle("bold"))
        waitForIdle()
        assertEquals(setOf("bold", "strike"), api.value)
        assertTrue(api.isPressed("bold"))
        assertFalse(api.toggle("underline"))
        assertTrue(api.setValue(setOf("italic")))
        waitForIdle()
        assertEquals(setOf("italic"), api.value)
        runOnIdle { api.focus("strike") } // focus moves on the UI thread only
        waitForIdle()
        onNodeWithTag("strike").assertIsFocused()
    }

    // ---- standalone Toggle -----------------------------------------------------------------------------------------

    @Test
    fun standaloneToggleEnterAndSpacePressWithPressReason() = runComposeUiTest {
        val log = mutableListOf<Pair<Boolean, ToggleReason>>()
        setContent {
            Toggle(Modifier.testTag("t").size(20.dp), onPressedChange = { p, d -> log += p to d.reason }) {}
        }
        press(Key.Tab)
        onNodeWithTag("t").assertIsFocused()
        press(Key.Enter)
        onNodeWithTag("t").assertIsOn()
        press(Key.Spacebar)
        onNodeWithTag("t").assertIsOff()
        assertEquals(listOf(true to ToggleReason.Press, false to ToggleReason.Press), log)
    }

    @Test
    fun mixedBecomesPressedOnUserPress() = runComposeUiTest {
        var mixed by mutableStateOf(true)
        setContent {
            Toggle(Modifier.testTag("t").size(20.dp), mixed = mixed, onPressedChange = { _, _ -> mixed = false }) { state ->
                assertTrue(state.mixed || state.pressed)
            }
        }
        onNodeWithTag("t").performMouseInput { click() }
        onNodeWithTag("t").assertIsOn()
    }

    @Test
    fun standaloneControlledAndCancel() = runComposeUiTest {
        var pressed by mutableStateOf(false)
        setContent { Toggle(Modifier.testTag("t").size(20.dp), pressed = pressed, onPressedChange = { _, _ -> }) {} }
        onNodeWithTag("t").performMouseInput { click() }
        onNodeWithTag("t").assertIsOff()
        pressed = true
        waitForIdle()
        onNodeWithTag("t").assertIsOn()
    }

    @Test
    fun disabledStandaloneToggleIsNotFocusableUnlessAsked() = runComposeUiTest {
        setContent {
            Column {
                Toggle(Modifier.testTag("t").size(20.dp), disabled = true) {}
                Toggle(Modifier.testTag("f").size(20.dp), disabled = true, focusableWhenDisabled = true) {}
            }
        }
        press(Key.Tab)
        onNodeWithTag("t").assertNotFocused()
        onNodeWithTag("f").assertIsFocused()
        press(Key.Spacebar)
        onNodeWithTag("f").assertIsOff()
    }

    @Test
    fun standaloneControllerApi() = runComposeUiTest {
        lateinit var api: ToggleApi
        setContent {
            val c = rememberToggleController()
            Toggle(Modifier.testTag("t").size(20.dp), controller = c) {}
            SideEffect { c.target?.let { api = it } }
        }
        waitForIdle()
        assertTrue(api.toggle())
        assertTrue(api.isPressed)
        assertTrue(api.setPressed(false))
        assertFalse(api.isPressed)
        runOnIdle { api.focus() } // focus moves on the UI thread only
        waitForIdle()
        onNodeWithTag("t").assertIsFocused()
    }

    @Test
    fun toggleExposesButtonRoleAndToggleableState() = runComposeUiTest {
        setContent {
            Toggle(Modifier.testTag("t").size(20.dp), mixed = true) {}
        }
        val config = onNodeWithTag("t").fetchSemanticsNode().config
        assertEquals(Role.Button, config[SemanticsProperties.Role])
        assertEquals(ToggleableState.Indeterminate, config[SemanticsProperties.ToggleableState])
    }

    @Test
    fun disabledFocusableToggleIgnoresEnterAndClicks() = runComposeUiTest {
        var count = 0
        setContent {
            Toggle(
                Modifier.testTag("t").size(20.dp),
                disabled = true,
                focusableWhenDisabled = true,
                onPressedChange = { _, _ -> count++ },
            ) {}
        }
        press(Key.Tab)
        onNodeWithTag("t").assertIsFocused()
        press(Key.Enter)
        onNodeWithTag("t").performMouseInput { click() }
        assertEquals(0, count)
        onNodeWithTag("t").assertIsOff()
    }

    @Test
    fun iconMirrorsOnlyWhenAskedInRtl() = runComposeUiTest {
        var states = emptyList<ToggleIconState>()
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Toggle(Modifier.testTag("t").size(20.dp)) {
                    ToggleIcon(mirror = true) { s -> states = states + s }
                    ToggleIcon { s -> states = states + s }
                }
            }
        }
        assertEquals(listOf(true, false), states.map { it.mirror }.distinct())
        onAllNodes(hasSlot("toggle-icon")).assertCountEquals(2)
    }
}
