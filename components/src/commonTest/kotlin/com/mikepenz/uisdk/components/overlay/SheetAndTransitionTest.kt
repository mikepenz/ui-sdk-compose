package com.mikepenz.uisdk.components.overlay

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.UiSize
import com.mikepenz.uisdk.components.controlsupport.mainRoot
import com.mikepenz.uisdk.components.dialog.Dialog
import com.mikepenz.uisdk.components.dialog.rememberDialogController
import com.mikepenz.uisdk.components.drawer.Drawer
import com.mikepenz.uisdk.components.drawer.DrawerApi
import com.mikepenz.uisdk.components.drawer.DrawerContentState
import com.mikepenz.uisdk.components.drawer.DrawerOutlet
import com.mikepenz.uisdk.components.drawer.DrawerOutletState
import com.mikepenz.uisdk.components.drawer.rememberDrawerController
import com.mikepenz.uisdk.components.popover.Popover
import com.mikepenz.uisdk.compose.layer.PersistentLayer
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.popup.Presentation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private class SheetSeen {
    var content: OverlayContentState? = null
    var backdrop: OverlayBackdropState? = null
    var drawer: DrawerContentState? = null
    var outlet: DrawerOutletState? = null
    val completed = mutableListOf<Boolean>()
    val attempts = mutableListOf<String>()
}

@OptIn(ExperimentalTestApi::class)
class SheetAndTransitionTest {
    private fun ComposeUiTest.click(tag: String) {
        onNodeWithTag(tag).performMouseInput { click() }
        waitForIdle()
    }

    private fun ComposeUiTest.swipeDown(tag: String, dy: Float, durationMillis: Long) {
        onNodeWithTag(tag).performTouchInput { swipe(center, center + Offset(0f, dy), durationMillis) }
        waitForIdle()
    }

    @Composable
    private fun SheetDialog(
        seen: SheetSeen,
        log: ChangeLog,
        presentation: Presentation = Presentation.Sheet,
        dismissible: Boolean = true,
        animated: Boolean = false,
        keep: Boolean = false,
    ) {
        OverlayPage {
            Dialog(
                onOpenChange = log::record,
                presentation = presentation,
                dismissible = dismissible,
                onDismissAttempt = { seen.attempts += it.reason.id },
                onOpenChangeComplete = { seen.completed += it },
                animated = animated,
            ) {
                DialogTrigger(Modifier.testTag("trigger")) { Box(Modifier.size(80.dp, 30.dp)) }
                DialogBackdrop { seen.backdrop = it }
                DialogContent(Modifier.testTag("sheet").size(300.dp, 200.dp), keepMounted = keep) { state ->
                    seen.content = state
                    Box(Modifier.testTag("done").size(40.dp).clickable { completeTransition() })
                }
            }
        }
    }

    @Test
    fun swipingASheetDownClosesItWithSwipe() = runComposeUiTest {
        val seen = SheetSeen()
        val log = ChangeLog()
        setContent { SheetDialog(seen, log) }
        click("trigger")
        assertEquals(Presentation.Sheet, seen.content?.presentation)
        swipeDown("sheet", 150f, 80)
        assertFalse(exists("sheet"))
        assertEquals(listOf("true:trigger-press", "false:swipe"), log.entries)
    }

    @Test
    fun autoPresentationReportsSheetForATouchOnANarrowHost() = runComposeUiTest {
        var state: OverlayContentState? = null
        setContent {
            PopupHost(Modifier.size(400.dp, 700.dp)) {
                Dialog(presentation = Presentation.Auto) {
                    DialogTrigger(Modifier.testTag("trigger")) { Box(Modifier.size(80.dp, 30.dp)) }
                    DialogContent(Modifier.size(300.dp, 200.dp)) { s ->
                        state = s
                        Box(Modifier.testTag("body").size(40.dp))
                    }
                }
            }
        }
        onNodeWithTag("trigger").performTouchInput { click() }
        waitForIdle()
        assertEquals(Presentation.Sheet, state?.presentation)
        swipeDown("body", 180f, 80)
        assertFalse(exists("body"))
    }

    @Test
    fun aShortSlowDragSpringsBack() = runComposeUiTest {
        val seen = SheetSeen()
        val log = ChangeLog()
        setContent { SheetDialog(seen, log) }
        click("trigger")
        val top = onNodeWithTag("sheet").getBoundsInRoot().top
        swipeDown("sheet", 40f, 1500)
        assertEquals(top, onNodeWithTag("sheet").getBoundsInRoot().top)
        assertEquals(1f, seen.content?.sheetProgress)
        assertEquals(listOf("true:trigger-press"), log.entries)
    }

    @Test
    fun aDragFollowsThePointerAndDimsTheBackdropLess() = runComposeUiTest {
        val seen = SheetSeen()
        setContent { SheetDialog(seen, ChangeLog()) }
        click("trigger")
        val top = onNodeWithTag("sheet").getBoundsInRoot().top
        onNodeWithTag("sheet").performTouchInput {
            down(center)
            moveBy(Offset(0f, 30f))
            moveBy(Offset(0f, 30f))
        }
        waitForIdle()
        assertTrue(onNodeWithTag("sheet").getBoundsInRoot().top > top)
        assertEquals(true, seen.content?.dragging)
        assertTrue(seen.content!!.sheetProgress < 1f)
        assertEquals(seen.content?.sheetProgress, seen.backdrop?.dim)
        onNodeWithTag("sheet").performTouchInput { up() }
        waitForIdle()
    }

    @Test
    fun aNotDismissibleSheetSpringsBackAndReportsTheSwipe() = runComposeUiTest {
        val seen = SheetSeen()
        val log = ChangeLog()
        setContent { SheetDialog(seen, log, dismissible = false) }
        click("trigger")
        val top = onNodeWithTag("sheet").getBoundsInRoot().top
        swipeDown("sheet", 150f, 80)
        assertTrue(exists("sheet"))
        assertEquals(listOf("swipe"), seen.attempts)
        assertEquals(top, onNodeWithTag("sheet").getBoundsInRoot().top)
    }

    @Test
    fun aCenteredDialogDoesNotSwipe() = runComposeUiTest {
        val seen = SheetSeen()
        val log = ChangeLog()
        setContent { SheetDialog(seen, log, presentation = Presentation.Popover) }
        click("trigger")
        swipeDown("sheet", 150f, 80)
        assertTrue(exists("sheet"))
        assertEquals(listOf("true:trigger-press"), log.entries)
    }

    @Test
    fun aSwipedKeptSheetOpensAtRestAgain() = runComposeUiTest {
        val seen = SheetSeen()
        setContent { SheetDialog(seen, ChangeLog(), keep = true) }
        click("trigger")
        val top = onNodeWithTag("sheet").getBoundsInRoot().top
        swipeDown("sheet", 150f, 80)
        assertFalse(exists("sheet"))
        click("trigger")
        assertEquals(top, onNodeWithTag("sheet").getBoundsInRoot().top)
    }

    @Test
    fun anAnimatedDialogStaysForTheExitUntilCompleted() = runComposeUiTest {
        val seen = SheetSeen()
        val log = ChangeLog()
        var api: Controller<OverlayApi>? = null
        setContent {
            val controller = rememberDialogController()
            api = controller
            OverlayPage {
                Dialog(controller = controller, onOpenChangeComplete = { seen.completed += it }, animated = true) {
                    DialogBackdrop { seen.backdrop = it }
                    DialogContent(Modifier.testTag("content").size(100.dp)) { state ->
                        seen.content = state
                        Box(Modifier.testTag("done").size(40.dp).clickable { completeTransition() })
                    }
                }
            }
        }
        runOnIdle { api?.call { it.open() } }
        waitForIdle()
        assertTrue(seen.completed.isEmpty())
        click("done")
        assertEquals(listOf(true), seen.completed)
        runOnIdle { api?.call { it.close() } }
        waitForIdle()
        assertTrue(exists("content"), "stays for the exit animation")
        assertEquals(true, seen.content?.endingStyle)
        assertEquals(true, seen.backdrop?.endingStyle)
        assertEquals(0f, seen.backdrop?.dim)
        runOnIdle { api?.call { it.completeTransition() } }
        waitForIdle()
        assertFalse(exists("content"))
        assertEquals(listOf(true, false), seen.completed)
    }

    @Test
    fun contentStateCarriesTheTransformOrigin() = runComposeUiTest {
        var state: OverlayContentState? = null
        setContent {
            OverlayPage {
                Popover(defaultOpen = true) {
                    PopoverTrigger { Box(Modifier.size(80.dp, 30.dp)) }
                    PopoverContent { s ->
                        state = s
                        Box(Modifier.size(200.dp, 100.dp))
                    }
                }
            }
        }
        waitForIdle()
        // Below the trigger, centered on it where the collision padding allows: the origin is on the top edge.
        assertEquals(0f, state!!.transformOrigin.pivotFractionY)
        assertTrue(state.transformOrigin != TransformOrigin.Center)
    }

    @Composable
    private fun DrawerPage(seen: SheetSeen, controller: Controller<DrawerApi>, animated: Boolean) {
        OverlayPage {
            DrawerOutlet(controller, Modifier.testTag("shell")) { seen.outlet = it }
            Drawer(controller = controller, snapPoints = listOf(UiSize.Dp(300.dp)), animated = animated) {
                DrawerBackdrop { seen.backdrop = it }
                DrawerContent(Modifier.size(300.dp).testTag("sheet")) { seen.drawer = it }
            }
        }
    }

    @Test
    fun anOutletOutsideTheDrawerFollowsIt() = runComposeUiTest {
        val seen = SheetSeen()
        var api: Controller<DrawerApi>? = null
        setContent {
            val controller = rememberDrawerController()
            api = controller
            DrawerPage(seen, controller, animated = false)
        }
        waitForIdle()
        assertEquals(DrawerOutletState(false, 0f, 0f, 0f), seen.outlet)
        runOnIdle { api?.call { it.open() } }
        waitForIdle()
        assertEquals(DrawerOutletState(true, 1f, 1f, 1f), seen.outlet)
        assertEquals(true, api?.call { it.isOpen })
        assertEquals(1f, seen.backdrop?.dim)
        runOnIdle { api?.call { it.close() } }
        waitForIdle()
        assertEquals(DrawerOutletState(false, 0f, 0f, 0f), seen.outlet)
        assertFalse(exists("sheet"))
    }

    @Test
    fun anAnimatedDrawerSwipedAwaySlidesOutAndStaysComposed() = runComposeUiTest {
        val seen = SheetSeen()
        var api: Controller<DrawerApi>? = null
        setContent {
            val controller = rememberDrawerController()
            api = controller
            DrawerPage(seen, controller, animated = true)
        }
        runOnIdle { api?.call { it.open() } }
        waitForIdle()
        val top = onNodeWithTag("sheet").getBoundsInRoot().top
        swipeDown("sheet", 150f, 80)
        assertEquals(false, seen.drawer?.open)
        assertEquals(true, seen.drawer?.endingStyle)
        assertEquals(0f, seen.drawer?.progress, "the drawer slides the sheet out itself")
        assertTrue(exists("sheet"), "and keeps it until completeTransition")
        runOnIdle { api?.call { it.completeTransition() } }
        waitForIdle()
        assertFalse(exists("sheet"))
        runOnIdle { api?.call { it.open() } }
        waitForIdle()
        assertEquals(top, onNodeWithTag("sheet").getBoundsInRoot().top)
    }

    @Composable
    private fun ViewportPage(log: ChangeLog, height: Int, pressed: () -> Unit) {
        OverlayPage {
            Dialog(onOpenChange = log::record) {
                DialogTrigger(Modifier.testTag("trigger")) { Box(Modifier.size(80.dp, 30.dp)) }
                DialogViewport(Modifier.testTag("viewport").verticalScroll(rememberScrollState())) {
                    DialogContent(Modifier.testTag("content").size(200.dp, height.dp)) {
                        Box(Modifier.fillMaxSize()) {
                            Box(Modifier.offset(y = (height - 40).dp).testTag("last").fillMaxWidth().height(40.dp).clickable { pressed() })
                        }
                    }
                }
            }
        }
    }

    @Test
    fun aViewportCentersASmallDialogAndKeepsOutsidePresses() = runComposeUiTest {
        val log = ChangeLog()
        setContent { ViewportPage(log, 100) {} }
        click("trigger")
        val root = mainRoot().getBoundsInRoot()
        val content = onNodeWithTag("content").getBoundsInRoot()
        assertEquals((root.right - root.left) / 2, (content.left + content.right) / 2)
        assertEquals((root.bottom - root.top) / 2, (content.top + content.bottom) / 2)
        mainRoot().performMouseInput { click(Offset(10f, 10f)) }
        waitForIdle()
        assertEquals("false:outside-press", log.entries.last())
    }

    @Test
    fun aViewportScrollsATallDialog() = runComposeUiTest {
        var pressed = 0
        setContent { ViewportPage(ChangeLog(), 1500) { pressed++ } }
        click("trigger")
        onNodeWithTag("last").performScrollTo()
        waitForIdle()
        click("last")
        assertEquals(1, pressed)
    }

    @Test
    fun aTextFieldOfAPersistentLayerCanBeFocusedOverATrapFocusDialog() = runComposeUiTest {
        setContent {
            OverlayPage {
                Dialog(modal = OverlayModal.TrapFocus, closeOnOutsidePress = false) {
                    DialogTrigger(Modifier.testTag("trigger")) { Box(Modifier.size(80.dp, 30.dp)) }
                    DialogContent { BasicTextField(rememberTextFieldState(), Modifier.testTag("inside").size(100.dp)) }
                }
                PersistentLayer(alignment = Alignment.BottomStart) {
                    BasicTextField(rememberTextFieldState(), Modifier.testTag("widget").size(100.dp, 40.dp))
                }
            }
        }
        click("trigger")
        onNodeWithTag("inside").assertIsFocused()
        click("widget")
        onNodeWithTag("widget").assertIsFocused()
    }
}
