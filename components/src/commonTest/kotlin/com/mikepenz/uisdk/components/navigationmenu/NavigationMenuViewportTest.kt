package com.mikepenz.uisdk.components.navigationmenu

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.mainRoot
import com.mikepenz.uisdk.components.listpopup.hasTag
import com.mikepenz.uisdk.components.roving.press
import com.mikepenz.uisdk.compose.layer.PopupHost
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class NavigationMenuViewportTest {
    private val reasons = mutableListOf<Pair<String?, NavigationMenuReason>>()
    private val completes = mutableListOf<Boolean>()
    private val motions = mutableListOf<NavigationMenuMotion?>()

    @androidx.compose.runtime.Composable
    private fun Demo() {
        PopupHost(Modifier.fillMaxSize()) {
            Box(Modifier.offset(400.dp, 300.dp).size(20.dp).testTag("outside"))
            Column {
                NavigationMenu(
                    openOnHover = false,
                    onValueChange = { v, d -> reasons += v to d.reason },
                    onOpenChangeComplete = { completes += it },
                ) {
                    NavigationMenuList {
                        Row {
                            for (name in listOf("products", "docs")) {
                                NavigationMenuItem(name) {
                                    NavigationMenuTrigger(Modifier.testTag("t-$name").size(100.dp, 20.dp)) {}
                                    NavigationMenuContent(Modifier.testTag("c-$name").size(80.dp, 60.dp)) { s ->
                                        motions += s.motion
                                        Column {
                                            NavigationMenuLink({}, Modifier.testTag("$name-1").size(40.dp, 10.dp)) {}
                                            NavigationMenuLink({}, Modifier.testTag("$name-2").size(40.dp, 10.dp)) {}
                                        }
                                    }
                                }
                            }
                        }
                    }
                    NavigationMenuViewport(Modifier.testTag("viewport"))
                }
                Box(Modifier.testTag("after").size(10.dp).focusable())
            }
        }
    }

    @Test
    fun panelsShowInOnePopupUnderTheOpenTrigger() = runComposeUiTest {
        setContent { Demo() }
        onNodeWithTag("t-products").performMouseInput { click() }
        waitForIdle()
        val first = onNodeWithTag("viewport").getBoundsInRoot()
        val trigger = onNodeWithTag("t-products").getBoundsInRoot()
        assertEquals(trigger.bottom + 4.dp, first.top)
        assertTrue(hasTag("c-products"))
        onNodeWithTag("t-docs").performMouseInput { click() }
        waitForIdle()
        assertTrue(hasTag("c-docs") && !hasTag("c-products"))
        assertTrue(onNodeWithTag("viewport").getBoundsInRoot().left > first.left, "moved with the trigger")
        assertEquals(NavigationMenuMotion.FromEnd, motions.last())
        onNodeWithTag("t-products").performMouseInput { click() }
        waitForIdle()
        assertEquals(NavigationMenuMotion.FromStart, motions.last())
        assertEquals(listOf(true), completes)
        mainRoot().performMouseInput { click(Offset(410f, 310f)) }
        waitForIdle()
        assertEquals(null to NavigationMenuReason.OutsidePress, reasons.last())
        assertTrue(!hasTag("viewport"))
        assertEquals(listOf(true, false), completes)
    }

    @Test
    fun keyboardMovesBetweenTriggerAndPanel() = runComposeUiTest {
        setContent { Demo() }
        onNodeWithTag("t-products").requestFocus()
        press(Key.Enter)
        waitForIdle()
        onNodeWithTag("t-products").assertIsFocused()
        press(Key.Tab)
        onNodeWithTag("products-1").assertIsFocused()
        press(Key.DirectionDown)
        onNodeWithTag("products-2").assertIsFocused()
        mainRoot().performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.Tab) } }
        onNodeWithTag("products-1").assertIsFocused()
        mainRoot().performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.Tab) } }
        onNodeWithTag("t-products").assertIsFocused()
        assertTrue(hasTag("c-products"), "moving between list and panel is not leaving")
        press(Key.Tab)
        press(Key.Tab)
        press(Key.Tab)
        onNodeWithTag("t-docs").assertIsFocused()
        press(Key.DirectionLeft)
        press(Key.DirectionDown)
        waitForIdle()
        onNodeWithTag("products-1").assertIsFocused()
        press(Key.Escape)
        waitForIdle()
        onNodeWithTag("t-products").assertIsFocused()
        assertEquals(null to NavigationMenuReason.EscapeKey, reasons.last())
        press(Key.Enter)
        onNodeWithTag("after").requestFocus()
        waitForIdle()
        assertEquals(null to NavigationMenuReason.FocusOut, reasons.last())
    }
}
