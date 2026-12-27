package com.mikepenz.uisdk.components.navigationmenu

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsFocused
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
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.core.change.ChangeDetails
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalTestApi::class)
class NavigationMenuTest {
    private var root: NavigationMenuState? = null
    private var indicator: NavigationMenuIndicatorState? = null
    private val clicks = mutableListOf<String>()

    @Composable
    private fun Demo(
        value: String? = null,
        controlled: Boolean = value != null,
        defaultValue: String? = null,
        onValue: ((String?, ChangeDetails<NavigationMenuReason>) -> Unit)? = null,
        orientation: Orientation = Orientation.Horizontal,
        openOnHover: Boolean = true,
        closeOnSelect: Boolean = true,
        controller: com.mikepenz.uisdk.core.change.Controller<NavigationMenuApi>? = null,
    ) {
        Column {
            NavigationMenu(
                value = if (controlled) Controlled(value) else null,
                defaultValue = defaultValue,
                onValueChange = onValue,
                orientation = orientation,
                delay = 50.milliseconds,
                closeDelay = 50.milliseconds,
                openOnHover = openOnHover,
                closeOnSelect = closeOnSelect,
                controller = controller,
                modifier = Modifier.testTag("menu"),
            ) { s ->
                SideEffect { root = s }
                NavigationMenuList {
                    val body: @Composable () -> Unit = {
                        NavigationMenuItem("products") {
                            NavigationMenuTrigger(Modifier.testTag("t-products").size(40.dp, 20.dp)) {}
                            NavigationMenuContent(Modifier.testTag("c-products").size(60.dp, 60.dp)) {
                                Column {
                                    NavigationMenuLink({ clicks += "a" }, Modifier.testTag("l-a").size(40.dp, 10.dp)) {}
                                    NavigationMenuLink({ clicks += "b" }, Modifier.testTag("l-b").size(40.dp, 10.dp)) {}
                                    NavigationMenuLink({ clicks += "c" }, Modifier.testTag("l-c").size(40.dp, 10.dp)) {}
                                }
                            }
                        }
                        NavigationMenuItem("docs") {
                            NavigationMenuTrigger(Modifier.testTag("t-docs").size(40.dp, 20.dp)) {}
                            NavigationMenuContent(Modifier.testTag("c-docs").size(60.dp, 30.dp)) {
                                NavigationMenuLink({ clicks += "d" }, Modifier.testTag("l-d").size(40.dp, 10.dp)) {}
                            }
                        }
                        NavigationMenuItem("blog") {
                            NavigationMenuLink({ clicks += "blog" }, Modifier.testTag("link-blog").size(40.dp, 20.dp), current = true) {}
                        }
                        NavigationMenuItem("off") {
                            NavigationMenuTrigger(Modifier.testTag("t-off").size(40.dp, 20.dp), disabled = true) {}
                        }
                        NavigationMenuItem("about") {
                            NavigationMenuLink({ clicks += "about" }, Modifier.testTag("link-about").size(40.dp, 20.dp)) {}
                        }
                    }
                    if (orientation == Orientation.Horizontal) Row { body() } else Column { body() }
                    NavigationMenuIndicator(Modifier.testTag("indicator")) { indicator = it }
                }
            }
            Box(Modifier.testTag("after").size(10.dp).focusable())
        }
    }

    @Test
    fun tabVisitsTriggersAndLinksInOrderSkippingDisabledTriggers() = runComposeUiTest {
        setContent { Demo() }
        press(Key.Tab)
        onNodeWithTag("t-products").assertIsFocused()
        press(Key.Tab)
        onNodeWithTag("t-docs").assertIsFocused()
        press(Key.Tab)
        onNodeWithTag("link-blog").assertIsFocused()
        press(Key.Tab)
        onNodeWithTag("link-about").assertIsFocused() // the disabled trigger is skipped
    }

    @Test
    fun arrowsMoveBetweenTopLevelItemsWithoutWrappingAndHomeEndJump() = runComposeUiTest {
        setContent { Demo() }
        onNodeWithTag("t-products").requestFocus()
        press(Key.DirectionLeft)
        onNodeWithTag("t-products").assertIsFocused() // no wrap
        press(Key.DirectionRight)
        onNodeWithTag("t-docs").assertIsFocused()
        press(Key.DirectionRight)
        onNodeWithTag("link-blog").assertIsFocused()
        press(Key.DirectionRight)
        onNodeWithTag("link-about").assertIsFocused() // the disabled trigger has no focus target
        press(Key.DirectionRight)
        onNodeWithTag("link-about").assertIsFocused()
        press(Key.MoveHome)
        onNodeWithTag("t-products").assertIsFocused()
        press(Key.MoveEnd)
        onNodeWithTag("link-about").assertIsFocused()
    }

    @Test
    @IgnoreWithArrowFocusTraversal
    fun theCrossAxisArrowDoesNothingWithoutAnOpenPanel() = runComposeUiTest {
        setContent { Demo() }
        onNodeWithTag("t-products").requestFocus()
        press(Key.MoveEnd)
        press(Key.DirectionDown)
        onNodeWithTag("link-about").assertIsFocused()
    }

    @Test
    fun verticalMenuUsesUpAndDown() = runComposeUiTest {
        setContent { Demo(orientation = Orientation.Vertical) }
        onNodeWithTag("t-products").requestFocus()
        press(Key.DirectionDown)
        onNodeWithTag("t-docs").assertIsFocused()
        press(Key.DirectionUp)
        onNodeWithTag("t-products").assertIsFocused()
    }

    @Test
    fun rtlSwapsLeftAndRight() = runComposeUiTest {
        setContent { CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) { Demo() } }
        onNodeWithTag("t-products").requestFocus()
        press(Key.DirectionLeft)
        onNodeWithTag("t-docs").assertIsFocused()
        press(Key.DirectionRight)
        onNodeWithTag("t-products").assertIsFocused()
    }

    @Test
    fun enterAndSpaceToggleThePanelAndKeepFocusOnTheTrigger() = runComposeUiTest {
        val log = mutableListOf<Pair<String?, NavigationMenuReason>>()
        setContent { Demo(onValue = { v, d -> log += v to d.reason }) }
        onNodeWithTag("t-products").requestFocus()
        press(Key.Enter)
        onNodeWithTag("c-products").assertExists()
        onNodeWithTag("t-products").assertIsFocused()
        press(Key.Spacebar)
        onNodeWithTag("c-products").assertDoesNotExist()
        assertEquals(
            listOf<Pair<String?, NavigationMenuReason>>(
                "products" to NavigationMenuReason.TriggerPress,
                null to NavigationMenuReason.TriggerPress,
            ),
            log,
        )
    }

    @Test
    fun downOpensAndMovesIntoThePanelThenArrowsMoveBetweenItsLinks() = runComposeUiTest {
        setContent { Demo() }
        onNodeWithTag("t-products").requestFocus()
        press(Key.DirectionDown)
        waitForIdle()
        onNodeWithTag("l-a").assertIsFocused()
        press(Key.DirectionDown)
        onNodeWithTag("l-b").assertIsFocused()
        press(Key.DirectionDown)
        onNodeWithTag("l-c").assertIsFocused()
        press(Key.DirectionDown)
        onNodeWithTag("l-c").assertIsFocused()
        press(Key.MoveHome)
        onNodeWithTag("l-a").assertIsFocused()
        press(Key.MoveEnd)
        onNodeWithTag("l-c").assertIsFocused()
        press(Key.DirectionUp)
        onNodeWithTag("l-b").assertIsFocused()
    }

    @Test
    fun escapeClosesAndReturnsFocusToTheTrigger() = runComposeUiTest {
        val log = mutableListOf<NavigationMenuReason>()
        setContent { Demo(onValue = { _, d -> log += d.reason }) }
        onNodeWithTag("t-products").requestFocus()
        press(Key.DirectionDown)
        waitForIdle()
        onNodeWithTag("l-b").requestFocus()
        press(Key.Escape)
        waitForIdle()
        onNodeWithTag("c-products").assertDoesNotExist()
        onNodeWithTag("t-products").assertIsFocused()
        assertEquals(NavigationMenuReason.EscapeKey, log.last())
    }

    @Test
    fun escapeWithNothingOpenIsNotHandled() = runComposeUiTest {
        setContent { Demo() }
        onNodeWithTag("t-products").requestFocus()
        press(Key.Escape)
        assertNull(root!!.value)
    }

    @Test
    fun focusLeavingTheMenuClosesThePanel() = runComposeUiTest {
        val log = mutableListOf<NavigationMenuReason>()
        setContent { Demo(defaultValue = "docs", onValue = { _, d -> log += d.reason }) }
        onNodeWithTag("t-docs").requestFocus()
        onNodeWithTag("c-docs").assertExists()
        onNodeWithTag("after").requestFocus()
        waitForIdle()
        onNodeWithTag("c-docs").assertDoesNotExist()
        assertEquals(listOf(NavigationMenuReason.FocusOut), log)
    }

    @Test
    fun linkEnterActivatesAndClosesButSpaceDoesNot() = runComposeUiTest {
        val log = mutableListOf<NavigationMenuReason>()
        setContent { Demo(onValue = { _, d -> log += d.reason }) }
        onNodeWithTag("t-products").requestFocus()
        press(Key.DirectionDown)
        waitForIdle()
        onNodeWithTag("l-a").assertIsFocused()
        press(Key.Spacebar)
        assertTrue("a" !in clicks)
        press(Key.Enter)
        assertEquals(listOf("a"), clicks)
        onNodeWithTag("c-products").assertDoesNotExist()
        assertEquals(NavigationMenuReason.LinkPress, log.last())
    }

    @Test
    fun closeOnSelectFalseKeepsThePanelOpen() = runComposeUiTest {
        setContent { Demo(defaultValue = "products", closeOnSelect = false) }
        onNodeWithTag("l-b").performMouseInput { click() }
        assertEquals(listOf("b"), clicks)
        onNodeWithTag("c-products").assertExists()
    }

    @Test
    fun currentLinkIsExposedAndTheIndicatorSitsUnderIt() = runComposeUiTest {
        setContent { Demo() }
        waitForIdle()
        onNodeWithTag("link-blog").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "current page"))
        assertEquals(80, indicator?.bounds?.left) // products + docs before it
        assertTrue(indicator!!.visible)
        assertTrue(!indicator!!.open)
    }

    @Test
    fun indicatorMovesUnderTheOpenTrigger() = runComposeUiTest {
        setContent { Demo() }
        onNodeWithTag("t-docs").performMouseInput { click() }
        waitForIdle()
        assertEquals(40, indicator?.bounds?.left)
        assertTrue(indicator!!.open)
    }

    @Test
    fun hoverOpensAfterTheDelayAndLeavingClosesAfterTheCloseDelay() = runComposeUiTest {
        val log = mutableListOf<Pair<String?, NavigationMenuReason>>()
        setContent { Demo(onValue = { v, d -> log += v to d.reason }) }
        waitForIdle()
        onNodeWithTag("t-docs").performMouseInput { moveTo(center) }
        waitForIdle()
        assertNull(root!!.value) // not before the delay
        mainClock.advanceTimeBy(200)
        waitForIdle()
        assertEquals("docs", root!!.value)
        onNodeWithTag("t-docs").performMouseInput { moveTo(Offset(-500f, -500f)) }
        waitForIdle()
        mainClock.advanceTimeBy(200)
        waitForIdle()
        assertNull(root!!.value)
        assertEquals(
            listOf<Pair<String?, NavigationMenuReason>>("docs" to NavigationMenuReason.TriggerHover, null to NavigationMenuReason.TriggerHover),
            log,
        )
    }

    @Test
    fun movingToAnotherTriggerWhileOpenSwitchesImmediately() = runComposeUiTest {
        setContent { Demo(defaultValue = "products") }
        waitForIdle()
        onNodeWithTag("t-docs").performMouseInput { moveTo(center) }
        waitForIdle()
        assertEquals("docs", root!!.value)
    }

    @Test
    fun pointerOverThePanelKeepsItOpen() = runComposeUiTest {
        setContent { Demo(defaultValue = "docs") }
        waitForIdle()
        onNodeWithTag("t-docs").performMouseInput { moveTo(center) }
        waitForIdle()
        onNodeWithTag("c-docs").performMouseInput { moveTo(center) }
        waitForIdle()
        mainClock.advanceTimeBy(500)
        waitForIdle()
        assertEquals("docs", root!!.value)
    }

    @Test
    fun openOnHoverFalseIgnoresHoverButClicksToggle() = runComposeUiTest {
        setContent { Demo(openOnHover = false) }
        onNodeWithTag("t-docs").performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(500)
        waitForIdle()
        assertNull(root!!.value)
        onNodeWithTag("t-docs").performMouseInput { click() }
        waitForIdle()
        assertEquals("docs", root!!.value)
    }

    @Test
    fun controlledValueAndCancel() = runComposeUiTest {
        var value by mutableStateOf<String?>(null)
        val requested = mutableListOf<String?>()
        setContent { Demo(value = value, controlled = true, onValue = { v, _ -> requested += v }) }
        onNodeWithTag("t-docs").performMouseInput { click() }
        assertEquals(listOf<String?>("docs"), requested)
        assertNull(root!!.value)
        value = "docs"
        waitForIdle()
        assertEquals("docs", root!!.value)
        onNodeWithTag("c-docs").assertExists()
    }

    @Test
    fun cancelKeepsTheUncontrolledValue() = runComposeUiTest {
        setContent { Demo(onValue = { _, d -> d.cancel() }) }
        onNodeWithTag("t-docs").performMouseInput { click() }
        assertNull(root!!.value)
    }

    @Test
    fun disabledTriggerCannotBeOpenedOrFocused() = runComposeUiTest {
        setContent { Demo() }
        onNodeWithTag("t-off").performMouseInput { click() }
        assertNull(root!!.value)
        onNodeWithTag("t-off").assertNotFocused()
        onNodeWithTag("t-off").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Disabled))
    }

    @Test
    fun exposesExpandedStateAndSlots() = runComposeUiTest {
        setContent { Demo(defaultValue = "products") }
        waitForIdle()
        onNodeWithTag("t-products").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "expanded"))
        onNodeWithTag("t-docs").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "collapsed"))
        listOf("navigation-menu", "navigation-menu-list", "navigation-menu-item", "navigation-menu-trigger", "navigation-menu-content", "navigation-menu-link", "navigation-menu-indicator").forEach {
            assertTrue(onAllNodes(hasSlot(it)).fetchSemanticsNodes().isNotEmpty(), it)
        }
    }

    @Test
    fun controllerMethodsReportTheReasonTheyAreGiven() = runComposeUiTest {
        val reasons = mutableListOf<NavigationMenuReason>()
        lateinit var api: NavigationMenuApi
        setContent {
            val c = rememberNavigationMenuController()
            Demo(controller = c, onValue = { _, d -> reasons += d.reason })
            SideEffect { c.target?.let { api = it } }
        }
        waitForIdle()
        runOnIdle { assertTrue(api.setValue("docs", NavigationMenuReason.TriggerPress)) }
        waitForIdle()
        runOnIdle { assertTrue(api.close(NavigationMenuReason.EscapeKey)) }
        assertEquals(listOf(NavigationMenuReason.TriggerPress, NavigationMenuReason.EscapeKey), reasons)
    }

    @Test
    fun controllerApi() = runComposeUiTest {
        lateinit var api: NavigationMenuApi
        setContent {
            val c = rememberNavigationMenuController()
            Demo(controller = c)
            SideEffect { c.target?.let { api = it } }
        }
        waitForIdle()
        assertTrue(!api.isOpen)
        assertTrue(api.setValue("docs"))
        waitForIdle()
        assertEquals("docs", api.value)
        assertTrue(api.isOpen)
        onNodeWithTag("c-docs").assertExists()
        assertTrue(api.close())
        assertTrue(!api.close())
        runOnIdle { api.focus("docs") } // focus moves on the UI thread only
        waitForIdle()
        onNodeWithTag("t-docs").assertIsFocused()
        runOnIdle { api.focus() } // focus moves on the UI thread only
        waitForIdle()
        onNodeWithTag("t-products").assertIsFocused()
    }

    @Test
    fun clickAndEscapeOnAHoveredTriggerDoNotFlap() = runComposeUiTest {
        setContent {
            NavigationMenu {
                NavigationMenuList {
                    NavigationMenuItem("docs") {
                        NavigationMenuTrigger(Modifier.testTag("t-docs").size(40.dp, 20.dp)) {}
                        // Below the trigger, so that presses still reach it.
                        NavigationMenuContent(Modifier.testTag("c-docs").offset(y = 40.dp).size(60.dp, 30.dp)) {}
                    }
                }
            }
        }
        fun hoverOpens() {
            onNodeWithTag("t-docs").performMouseInput { moveTo(center) }
            mainClock.advanceTimeBy(200)
            waitForIdle()
            onNodeWithTag("c-docs").assertExists()
        }
        hoverOpens()
        onNodeWithTag("t-docs").performMouseInput { click() }
        mainClock.advanceTimeBy(200)
        onNodeWithTag("c-docs").assertExists()
        onNodeWithTag("t-docs").performMouseInput { click() }
        mainClock.advanceTimeBy(500)
        waitForIdle()
        onNodeWithTag("c-docs").assertDoesNotExist()
        onNodeWithTag("t-docs").performMouseInput { moveTo(Offset(-500f, -500f)) }
        waitForIdle()
        hoverOpens()
        onNodeWithTag("t-docs").requestFocus()
        press(Key.Escape)
        mainClock.advanceTimeBy(500)
        waitForIdle()
        onNodeWithTag("c-docs").assertDoesNotExist()
    }
}
