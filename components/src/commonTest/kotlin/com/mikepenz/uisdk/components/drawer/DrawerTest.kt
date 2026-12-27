package com.mikepenz.uisdk.components.drawer

import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.UiSize
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.overlay.ChangeLog
import com.mikepenz.uisdk.components.overlay.OverlayPage
import com.mikepenz.uisdk.components.overlay.exists
import com.mikepenz.uisdk.compose.layer.InertKey
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.core.popup.PopupReason
import com.mikepenz.uisdk.core.position.Side
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private class Seen {
    var state: DrawerContentState? = null
}

@OptIn(ExperimentalTestApi::class)
class DrawerTest {
    private val points = listOf(UiSize.Dp(100.dp), UiSize.Dp(200.dp), UiSize.Dp(300.dp))

    @Composable
    private fun Sample(
        log: ChangeLog = ChangeLog(),
        snaps: MutableList<String> = mutableListOf(),
        side: Side = Side.Bottom,
        dismissible: Boolean = true,
        attempts: MutableList<String>? = null,
        snapPoints: List<UiSize> = points,
        snapPoint: UiSize? = null,
        defaultSnapPoint: UiSize? = null,
        modalAbove: UiSize? = null,
        defaultOpen: Boolean = false,
        onState: (DrawerContentState) -> Unit = {},
    ) {
        OverlayPage {
            Drawer(
                defaultOpen = defaultOpen, onOpenChange = log::record, side = side, snapPoints = snapPoints, snapPoint = snapPoint,
                defaultSnapPoint = defaultSnapPoint, modalAbove = modalAbove, dismissible = dismissible,
                onDismissAttempt = { attempts?.add(it.reason.id) },
                onSnapPointChange = { p, d -> snaps += "${(p as UiSize.Dp).value.value.toInt()}:${d.reason.id}" },
            ) {
                DrawerTrigger(Modifier.testTag("trigger")) { Box(Modifier.size(80.dp, 30.dp)) }
                DrawerBackdrop(Modifier.testTag("backdrop")) { }
                DrawerContent(Modifier.size(300.dp).testTag("sheet")) { state ->
                    onState(state)
                    Column {
                        DrawerHandle(Modifier.testTag("handle")) { Box(Modifier.size(60.dp, 20.dp)) }
                        DrawerTitle(text = "Filters") { Box(Modifier.size(10.dp)) }
                        Box(Modifier.testTag("input").size(30.dp).focusable())
                        DrawerClose(Modifier.testTag("close")) { Box(Modifier.size(30.dp)) }
                    }
                }
            }
        }
    }

    private fun androidx.compose.ui.test.ComposeUiTest.open() {
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
    }

    private fun androidx.compose.ui.test.ComposeUiTest.swipeSheet(dy: Float, durationMillis: Long) {
        onNodeWithTag("sheet").performTouchInput { swipe(center, center + Offset(0f, dy), durationMillis) }
        waitForIdle()
    }

    @Test
    fun controllerMethodsReportTheReasonTheyAreGiven() = runComposeUiTest {
        val log = ChangeLog()
        val snaps = mutableListOf<String>()
        lateinit var api: DrawerApi
        setContent {
            val c = rememberDrawerController()
            OverlayPage {
                Drawer(
                    onOpenChange = log::record,
                    snapPoints = points,
                    onSnapPointChange = { _, d -> snaps += d.reason.id },
                    controller = c,
                ) { DrawerContent(Modifier.size(300.dp)) { Box(Modifier.size(10.dp)) } }
            }
            SideEffect { c.target?.let { api = it } }
        }
        runOnIdle { assertTrue(api.setOpen(true)) }
        waitForIdle()
        runOnIdle { assertTrue(api.setSnapPoint(points.last(), DrawerSnapReason.Swipe)) }
        waitForIdle()
        assertEquals("swipe", snaps.last())
        runOnIdle { assertTrue(api.toggle(PopupReason.Shortcut)) }
        waitForIdle()
        runOnIdle { assertTrue(api.setOpen(true)) }
        waitForIdle()
        runOnIdle { assertTrue(api.close(reason = PopupReason.EscapeKey)) }
        assertEquals(listOf("true:imperative", "false:shortcut", "true:imperative", "false:escape-key"), log.entries)
    }

    @Test
    fun opensWithFocusInsideAndEscapeRestoresFocus() = runComposeUiTest {
        val log = ChangeLog()
        setContent { Sample(log) }
        open()
        assertTrue(exists("sheet"))
        assertEquals("Filters", slot("drawer-content").prop(SemanticsProperties.PaneTitle))
        onNodeWithTag("handle").performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        assertFalse(exists("sheet"))
        onNodeWithTag("trigger").assertIsFocused()
        assertEquals(listOf("true:trigger-press", "false:escape-key"), log.entries)
        listOf("drawer-trigger").forEach { slot(it).assertExists() }
    }

    @Test
    fun partsExposeSlots() = runComposeUiTest {
        setContent { Sample() }
        open()
        listOf("drawer-content", "drawer-handle", "drawer-title", "drawer-close", "drawer-backdrop").forEach { slot(it).assertExists() }
    }

    @Test
    fun aFastSwipeTowardTheEdgeDismissesWithReasonSwipe() = runComposeUiTest {
        val log = ChangeLog()
        setContent { Sample(log, snapPoints = listOf(UiSize.Dp(300.dp))) }
        open()
        swipeSheet(dy = 150f, durationMillis = 80)
        assertFalse(exists("sheet"))
        assertEquals("false:swipe", log.entries.last())
    }

    @Test
    fun aNotDismissibleDrawerSpringsBackAndReportsTheAttempt() = runComposeUiTest {
        val log = ChangeLog()
        val attempts = mutableListOf<String>()
        setContent { Sample(log, dismissible = false, attempts = attempts, snapPoints = listOf(UiSize.Dp(300.dp))) }
        open()
        swipeSheet(dy = 150f, durationMillis = 80)
        assertTrue(exists("sheet"))
        assertEquals(listOf("swipe"), attempts)
        assertEquals(listOf("true:trigger-press"), log.entries)
    }

    @Test
    fun aSlowDragSettlesOnTheNearestSnapPoint() = runComposeUiTest {
        val snaps = mutableListOf<String>()
        setContent { Sample(snaps = snaps, defaultSnapPoint = UiSize.Dp(300.dp)) }
        open()
        swipeSheet(dy = 90f, durationMillis = 1500)
        assertTrue(exists("sheet"))
        assertEquals(listOf("200:swipe"), snaps)
    }

    @Test
    fun handleKeysFollowTheDocumentedSnapSteps() = runComposeUiTest {
        val snaps = mutableListOf<String>()
        setContent { Sample(snaps = snaps) }
        open()
        slot("drawer-handle").focus()
        onNodeWithTag("handle").performKeyInput { pressKey(Key.Enter) }
        onNodeWithTag("handle").performKeyInput { pressKey(Key.Spacebar) }
        onNodeWithTag("handle").performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertEquals(listOf("200:handle-press", "300:handle-press", "100:handle-press"), snaps, "Enter/Space step up and wrap")
        snaps.clear()
        onNodeWithTag("handle").performKeyInput { pressKey(Key.DirectionDown) }
        waitForIdle()
        assertTrue(snaps.isEmpty(), "arrows do not wrap below the smallest")
        onNodeWithTag("handle").performKeyInput { pressKey(Key.DirectionUp) }
        onNodeWithTag("handle").performKeyInput { pressKey(Key.MoveEnd) }
        onNodeWithTag("handle").performKeyInput { pressKey(Key.DirectionUp) }
        onNodeWithTag("handle").performKeyInput { pressKey(Key.MoveHome) }
        waitForIdle()
        assertEquals(listOf("200:handle-key", "300:handle-key", "100:handle-key"), snaps)
    }

    @Test
    fun clickingTheHandleStepsToTheNextSnapPoint() = runComposeUiTest {
        val snaps = mutableListOf<String>()
        setContent { Sample(snaps = snaps) }
        open()
        onNodeWithTag("handle").performMouseInput { click() }
        waitForIdle()
        assertEquals(listOf("200:handle-press"), snaps)
    }

    @Test
    fun controlledSnapPointFollowsTheOwner() = runComposeUiTest {
        var point by mutableStateOf<UiSize>(UiSize.Dp(200.dp))
        val seen = Seen()
        setContent { Sample(snapPoint = point, onState = { seen.state = it }) }
        open()
        assertEquals(UiSize.Dp(200.dp), seen.state?.snapPoint)
        point = UiSize.Dp(300.dp)
        waitForIdle()
        assertEquals(UiSize.Dp(300.dp), seen.state?.snapPoint)
        assertTrue(seen.state?.expanded == true, "the largest point is expanded")
        onNodeWithTag("handle").performMouseInput { click() }
        waitForIdle()
        assertEquals(UiSize.Dp(300.dp), seen.state?.snapPoint, "controlled: only the owner moves it")
    }

    @Test
    fun theDefaultSnapPointIsReusedEachTimeItOpens() = runComposeUiTest {
        val seen = Seen()
        setContent { Sample(defaultSnapPoint = UiSize.Dp(200.dp), onState = { seen.state = it }) }
        open()
        assertEquals(UiSize.Dp(200.dp), seen.state?.snapPoint)
        onNodeWithTag("handle").performMouseInput { click() }
        waitForIdle()
        assertEquals(UiSize.Dp(300.dp), seen.state?.snapPoint)
        onNodeWithTag("close").performMouseInput { click() }
        waitForIdle()
        assertFalse(exists("sheet"))
        open()
        assertEquals(UiSize.Dp(200.dp), seen.state?.snapPoint)
    }

    @Test
    fun backdropPressDismissesAModalDrawer() = runComposeUiTest {
        val log = ChangeLog()
        setContent { Sample(log) }
        open()
        onNode(SemanticsMatcher.keyIsDefined(InertKey)).assertExists()
        onNodeWithTag("outside", useUnmergedTree = true).performMouseInput { click() }
        waitForIdle()
        assertFalse(exists("sheet"))
        assertEquals("false:outside-press", log.entries.last())
    }

    @Test
    fun atOrBelowModalAboveThePageStaysUsable() = runComposeUiTest {
        val seen = Seen()
        setContent { Sample(modalAbove = UiSize.Dp(150.dp), onState = { seen.state = it }) }
        open()
        assertTrue(seen.state?.interactive == true)
        onNode(SemanticsMatcher.keyIsDefined(InertKey)).assertDoesNotExist()
        onNodeWithTag("outside").performMouseInput { click() }
        waitForIdle()
        assertTrue(exists("sheet"), "no dismissal while interactive")
        onNodeWithTag("handle").performMouseInput { click() }
        waitForIdle()
        assertFalse(seen.state?.interactive == true)
        onNode(SemanticsMatcher.keyIsDefined(InertKey)).assertExists()
    }

    @Composable
    private fun ModalAbovePage(defaultSnap: UiSize, onPagePress: () -> Unit) {
        PopupHost(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.testTag("page-button").offset(600.dp, 20.dp).size(60.dp).clickable(onClick = onPagePress))
                Drawer(snapPoints = points, defaultSnapPoint = defaultSnap, modalAbove = UiSize.Dp(150.dp)) {
                    DrawerTrigger(Modifier.testTag("trigger")) { Box(Modifier.size(80.dp, 30.dp)) }
                    DrawerContent(Modifier.size(300.dp).testTag("sheet")) {
                        DrawerHandle(Modifier.testTag("handle")) { Box(Modifier.size(60.dp, 20.dp)) }
                    }
                }
            }
        }
    }

    @Test
    fun aDrawerThatGrewPastModalAboveSwallowsTheOutsidePress() = runComposeUiTest {
        var pagePresses = 0
        setContent { ModalAbovePage(UiSize.Dp(100.dp)) { pagePresses++ } }
        open()
        onNodeWithTag("handle").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("page-button", useUnmergedTree = true).performMouseInput { click() }
        waitForIdle()
        assertFalse(exists("sheet"))
        assertEquals(0, pagePresses)
    }

    @Test
    fun aDrawerOpenedAboveModalAboveSwallowsTheOutsidePress() = runComposeUiTest {
        var pagePresses = 0
        setContent { ModalAbovePage(UiSize.Dp(300.dp)) { pagePresses++ } }
        open()
        onNodeWithTag("page-button", useUnmergedTree = true).performMouseInput { click() }
        waitForIdle()
        assertFalse(exists("sheet"))
        assertEquals(0, pagePresses)
    }

    @Test
    fun aDrawerThatShrankToModalAboveLetsThePageBePressed() = runComposeUiTest {
        var pagePresses = 0
        setContent { ModalAbovePage(UiSize.Dp(300.dp)) { pagePresses++ } }
        open()
        onNodeWithTag("handle").performMouseInput { click() } // wraps to the smallest point
        waitForIdle()
        onNodeWithTag("page-button").performMouseInput { click() }
        waitForIdle()
        assertTrue(exists("sheet"))
        assertEquals(1, pagePresses)
    }

    @Test
    fun aSideDrawerDismissesBySwipingTowardItsEdge() = runComposeUiTest {
        val log = ChangeLog()
        setContent { Sample(log, side = Side.Right, snapPoints = listOf(UiSize.Dp(300.dp))) }
        open()
        onNodeWithTag("sheet").performTouchInput { swipe(center, center + Offset(150f, 0f), 80) }
        waitForIdle()
        assertFalse(exists("sheet"))
        assertEquals(PopupReason.Swipe.id, log.entries.last().substringAfter(":"))
    }

    @Test
    fun startAndEndFollowTheLayoutDirection() {
        assertEquals(DrawerEdge.Left, Side.Start.resolve(rtl = false))
        assertEquals(DrawerEdge.Right, Side.Start.resolve(rtl = true))
        assertEquals(DrawerEdge.Right, Side.End.resolve(rtl = false))
        assertEquals(DrawerEdge.Left, Side.End.resolve(rtl = true))
        assertEquals(DrawerEdge.Top, Side.Top.resolve(rtl = true))
    }

    @Test
    fun closePartClosesAndTitleUsesTheHeading() = runComposeUiTest {
        val log = ChangeLog()
        setContent { Sample(log) }
        open()
        onNodeWithTag("close").performMouseInput { click() }
        waitForIdle()
        assertEquals("false:close-press", log.entries.last())
    }
}
