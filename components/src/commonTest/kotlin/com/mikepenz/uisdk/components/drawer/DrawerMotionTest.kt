package com.mikepenz.uisdk.components.drawer

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.UiSize
import com.mikepenz.uisdk.components.controlsupport.IgnoreWithoutWheelScroll
import com.mikepenz.uisdk.components.overlay.ChangeLog
import com.mikepenz.uisdk.components.overlay.OverlayPage
import com.mikepenz.uisdk.components.overlay.exists
import com.mikepenz.uisdk.core.position.Side
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A 300 dp sheet and what the drawer says about it. */
private class Sheet {
    var state: DrawerContentState? = null
    val snaps = mutableListOf<String>()
    val log = ChangeLog()
    val scroll = ScrollState(0)

    /** How much of the sheet shows, in px of a 300 px sheet. */
    val shown: Float get() = (state?.progress ?: 0f) * 300f
}

@OptIn(ExperimentalTestApi::class)
class DrawerMotionTest {
    private val small = UiSize.Dp(150.dp)
    private val large = UiSize.Dp(300.dp)

    @Composable
    private fun Page(
        sheet: Sheet,
        side: Side = Side.Bottom,
        defaultSnapPoint: UiSize = small,
        driver: DrawerDriver = DrawerDriver.Auto,
        expandOnScroll: Boolean = true,
        modalAbove: UiSize? = null,
        scrollable: Boolean = false,
    ) {
        OverlayPage {
            Drawer(
                side = side, snapPoints = listOf(small, large), defaultSnapPoint = defaultSnapPoint, driver = driver,
                expandOnScroll = expandOnScroll, modalAbove = modalAbove, onOpenChange = sheet.log::record,
                onSnapPointChange = { point, details -> sheet.snaps += "${(point as UiSize.Dp).value.value.toInt()}:${details.reason.id}" },
            ) {
                DrawerTrigger(Modifier.testTag("trigger")) { Box(Modifier.size(80.dp, 30.dp)) }
                DrawerContent(Modifier.size(300.dp).testTag("sheet")) { state ->
                    sheet.state = state
                    Column(if (scrollable) Modifier.verticalScroll(sheet.scroll) else Modifier) {
                        DrawerHandle(Modifier.testTag("handle")) { Box(Modifier.size(60.dp, 20.dp)) }
                        if (scrollable) Box(Modifier.size(300.dp, 900.dp))
                    }
                }
            }
        }
    }

    private fun ComposeUiTest.openByTouch() {
        onNodeWithTag("trigger").performTouchInput { click() }
        waitForIdle()
    }

    private fun ComposeUiTest.openByMouse() {
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
    }

    /** A finger on the sheet, in the sheet's own coordinates. */
    private fun ComposeUiTest.drag(from: Float, to: Float, durationMillis: Long = 1500) {
        onNodeWithTag("sheet").performTouchInput { swipe(Offset(150f, from), Offset(150f, to), durationMillis) }
        waitForIdle()
    }

    // Motion.

    @Test
    fun theSheetSpringsInOutAndBetweenSnapPoints() = runComposeUiTest {
        val sheet = Sheet()
        setContent { Page(sheet) }
        mainClock.autoAdvance = false

        onNodeWithTag("trigger", useUnmergedTree = true).performMouseInput { click() }
        mainClock.advanceTimeBy(100)
        assertTrue(sheet.shown > 0f && sheet.shown < 150f, "sliding in: ${sheet.shown}")
        mainClock.advanceTimeBy(1000)
        assertEquals(150f, sheet.shown, 0.5f)

        onNodeWithTag("handle").performMouseInput { click() }
        mainClock.advanceTimeBy(100)
        assertEquals(large, sheet.state?.snapPoint, "the state names the point it travels to")
        assertTrue(sheet.shown > 150f && sheet.shown < 300f, "traveling: ${sheet.shown}")
        mainClock.advanceTimeBy(1000)
        assertEquals(300f, sheet.shown, 0.5f)

        onNodeWithTag("trigger", useUnmergedTree = true).performMouseInput { click(Offset(-50f, -50f)) } // the backdrop
        mainClock.advanceTimeBy(100)
        assertEquals("false:outside-press", sheet.log.entries.last())
        assertTrue(exists("sheet"), "still on its way out")
        assertTrue(sheet.state?.endingStyle == true && sheet.shown < 300f && sheet.shown > 0f, "sliding out: ${sheet.shown}")
        mainClock.advanceTimeBy(1000)
        assertFalse(exists("sheet"))
    }

    // Drivers.

    @Test
    fun autoScrollSnapsABottomDrawerOpenedByTouch() = runComposeUiTest {
        val sheet = Sheet()
        setContent { Page(sheet) }
        openByTouch()
        assertEquals(DrawerDriver.ScrollSnap, sheet.state?.driver)
    }

    @Test
    fun autoUsesThePointerDriverForAMouse() = driverIs(DrawerDriver.Pointer, touch = false) { Page(it) }

    @Test
    fun autoUsesThePointerDriverWithModalAbove() = driverIs(DrawerDriver.Pointer) { Page(it, modalAbove = small) }

    @Test
    fun autoUsesThePointerDriverWithoutExpandOnScroll() = driverIs(DrawerDriver.Pointer) { Page(it, expandOnScroll = false) }

    @Test
    fun scrollSnapIsForBottomDrawersOnly() = driverIs(DrawerDriver.Pointer) { Page(it, side = Side.Left, driver = DrawerDriver.ScrollSnap) }

    private fun driverIs(expected: DrawerDriver, touch: Boolean = true, page: @Composable (Sheet) -> Unit) = runComposeUiTest {
        val sheet = Sheet()
        setContent { page(sheet) }
        if (touch) openByTouch() else openByMouse()
        assertEquals(expected, sheet.state?.driver)
    }

    @Test
    fun aScrollSnapDragSettlesOnASnapPoint() = runComposeUiTest {
        val sheet = Sheet()
        setContent { Page(sheet) }
        openByTouch()
        drag(from = 100f, to = -20f)
        assertEquals(listOf("300:swipe"), sheet.snaps)
        assertEquals(300f, sheet.shown, 0.5f)
        drag(from = 50f, to = 170f)
        assertEquals(listOf("300:swipe", "150:swipe"), sheet.snaps)
        assertEquals(150f, sheet.shown, 0.5f)
    }

    @Test
    fun aScrollSnapFlingTowardTheEdgeDismisses() = runComposeUiTest {
        val sheet = Sheet()
        setContent { Page(sheet) }
        openByTouch()
        drag(from = 20f, to = 140f, durationMillis = 80)
        assertFalse(exists("sheet"))
        assertEquals("false:swipe", sheet.log.entries.last())
    }

    @Test
    @IgnoreWithoutWheelScroll
    fun theWheelMovesAScrollSnapSheetAndItSettlesOnceTheWheelIsQuiet() = runComposeUiTest {
        val sheet = Sheet()
        setContent { Page(sheet, defaultSnapPoint = large, driver = DrawerDriver.ScrollSnap) }
        openByMouse()
        mainClock.autoAdvance = false

        // How far a wheel unit scrolls differs a lot between platforms, so half a unit measures it.
        fun wheel(units: Float) {
            onNodeWithTag("sheet").performMouseInput {
                moveTo(Offset(150f, 100f))
                scroll(units)
            }
            mainClock.advanceTimeBy(100) // shorter than the quiet that settles the sheet
        }
        wheel(-0.5f)
        val half = 300f - sheet.shown
        assertTrue(half > 0f, "the sheet follows the wheel")
        if (half < 100f) wheel(-0.5f * (120f - half) / half)
        assertTrue(sheet.state?.dragging == true && sheet.shown > 75f && sheet.shown < 225f, "held by the wheel: ${sheet.shown}")
        assertEquals(emptyList(), sheet.snaps)
        mainClock.autoAdvance = true
        mainClock.advanceTimeBy(1000)
        waitForIdle()
        assertEquals(listOf("150:swipe"), sheet.snaps)
        assertEquals(150f, sheet.shown, 0.5f)
    }

    // Scrollable content.

    private fun contentHandsOver(driver: DrawerDriver) = runComposeUiTest {
        val sheet = Sheet()
        setContent { Page(sheet, driver = driver, scrollable = true) }
        openByTouch()
        drag(from = 130f, to = -100f)
        assertEquals(listOf("300:swipe"), sheet.snaps, "the sheet grows before the content scrolls")
        assertEquals(300f, sheet.shown, 0.5f)
        drag(from = 250f, to = 100f)
        assertTrue(sheet.scroll.value > 0, "grown, the content scrolls")
        assertEquals(listOf("300:swipe"), sheet.snaps)
        drag(from = 50f, to = 280f) // back to the start of the content
        drag(from = 50f, to = 220f)
        assertEquals(0, sheet.scroll.value)
        assertEquals("150:swipe", sheet.snaps.last(), "past the start of the content the sheet moves")
    }

    @Test
    fun scrollableContentHandsOverWithThePointerDriver() = contentHandsOver(DrawerDriver.Pointer)

    @Test
    fun scrollableContentHandsOverWithScrollSnap() = contentHandsOver(DrawerDriver.ScrollSnap)

    @Test
    fun withoutExpandOnScrollTheContentScrollsAtOnce() = runComposeUiTest {
        val sheet = Sheet()
        setContent { Page(sheet, expandOnScroll = false, scrollable = true) }
        openByTouch()
        drag(from = 130f, to = 20f)
        assertTrue(sheet.scroll.value > 0)
        assertEquals(emptyList(), sheet.snaps)
        assertEquals(150f, sheet.shown, 0.5f)
    }

    @Test
    @IgnoreWithoutWheelScroll
    fun aWheelOverContentOfAPointerDrawerOnlyScrollsIt() = runComposeUiTest {
        val sheet = Sheet()
        setContent { Page(sheet, scrollable = true) }
        openByMouse()
        onNodeWithTag("sheet").performMouseInput {
            moveTo(Offset(150f, 100f))
            scroll(2f)
        }
        mainClock.advanceTimeBy(1000)
        waitForIdle()
        assertTrue(sheet.scroll.value > 0)
        assertEquals(emptyList(), sheet.snaps)
        assertEquals(150f, sheet.shown, 0.5f)
    }

    // Viewport.

    @Composable
    private fun ViewportPage(side: Side, padding: Modifier, points: List<UiSize>) {
        OverlayPage {
            Drawer(side = side, snapPoints = points) {
                DrawerTrigger(Modifier.testTag("trigger")) { Box(Modifier.size(80.dp, 30.dp)) }
                DrawerViewport(padding.testTag("viewport")) {
                    DrawerContent(Modifier.size(300.dp, 600.dp).testTag("sheet")) {}
                }
            }
        }
    }

    @Test
    fun aViewportLaysTheSheetOutInsideItsModifierAndSnapPointsMeasureIt() = runComposeUiTest {
        setContent { ViewportPage(Side.Bottom, Modifier.padding(bottom = 100.dp), listOf(UiSize.Fraction(0.5))) }
        openByMouse()
        val room = onNodeWithTag("viewport").getBoundsInRoot()
        val sheet = onNodeWithTag("sheet").getBoundsInRoot()
        assertEquals(room.bottom - 100.dp, sheet.bottom)
        assertEquals((room.bottom - room.top - 100.dp).value / 2, (sheet.bottom - sheet.top).value, 1f)
    }

    @Test
    fun aViewportKeepsASideSheetOnItsEdge() = runComposeUiTest {
        setContent { ViewportPage(Side.Left, Modifier.padding(start = 50.dp), listOf(UiSize.Content)) }
        openByMouse()
        assertEquals(50.dp, onNodeWithTag("sheet").getBoundsInRoot().left)
    }
}
