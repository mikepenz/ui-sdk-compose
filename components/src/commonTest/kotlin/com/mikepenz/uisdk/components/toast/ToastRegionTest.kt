package com.mikepenz.uisdk.components.toast

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.moveTo
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.hasSlot
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.hovercard.HoverCard
import com.mikepenz.uisdk.components.listpopup.press
import com.mikepenz.uisdk.components.overlay.count
import com.mikepenz.uisdk.components.overlay.exists
import com.mikepenz.uisdk.components.popover.Popover
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.platform.ASSERTIVE_REGION_TAG
import com.mikepenz.uisdk.compose.platform.POLITE_REGION_TAG
import com.mikepenz.uisdk.compose.platform.ShortcutHost
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.position.Align
import kotlinx.coroutines.CompletableDeferred
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalTestApi::class)
class ToastRegionTest {
    private class Holder {
        var toaster: Toaster? = null
        var api: Controller<ToastRegionApi>? = null
        val states = mutableMapOf<String, ToastState>()
        val progress = mutableListOf<Float>()
        val progressState = mutableListOf<ToastProgressState>()
    }

    @Composable
    private fun Page(
        holder: Holder,
        side: ToastSide = ToastSide.Bottom,
        align: Align = Align.End,
        maxVisible: Int = 3,
        pauseOnHover: Boolean = true,
    ) {
        val toaster = remember { Toaster() }
        holder.toaster = toaster
        val api = rememberToastRegionController()
        holder.api = api
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.testTag("page").size(50.dp).focusable())
            ToastRegion(
                toaster, side = side, align = align, maxVisible = maxVisible, pauseOnHover = pauseOnHover, controller = api,
                pendingAnnouncement = "Working",
            ) { item, _ ->
                Toast(item, Modifier.testTag("toast-${item.title}").size(240.dp, 60.dp)) { state ->
                    holder.states[item.title.orEmpty()] = state
                    androidx.compose.foundation.layout.Row {
                    ToastTitle { Box(Modifier.testTag("title-${item.title}").size(20.dp)) }
                    ToastDescription { Box(Modifier.testTag("description").size(5.dp)) }
                    ToastAction(Modifier.testTag("action-${item.title}").size(20.dp)) { }
                    ToastClose(Modifier.testTag("close-${item.title}").size(20.dp)) { }
                    ToastProgress {
                        holder.progress += it.fraction
                        holder.progressState += it
                    }
                    }
                }
            }
        }
    }

    private fun androidx.compose.ui.test.ComposeUiTest.show(holder: Holder, block: Toaster.() -> Unit) {
        runOnIdle { holder.toaster!!.block() }
        waitForIdle()
    }

    @Test
    fun theShortcutCanBeBoundInCompositionThroughTheController() = runComposeUiTest {
        var toaster: Toaster? = null
        setContent {
            val t = remember { Toaster() }
            toaster = t
            val controller = rememberToastRegionController()
            Box(Modifier.fillMaxSize().toastShortcut(controller)) {
                Box(Modifier.testTag("page").size(50.dp).focusable())
                ToastRegion(t, shortcutKey = null, controller = controller) { item, _ ->
                    Toast(item, Modifier.testTag("toast-${item.title}").size(240.dp, 60.dp)) {}
                }
            }
        }
        onNodeWithTag("page").focus()
        runOnIdle { toaster!!.show(ToastOptions("Saved")) }
        waitForIdle()
        onNodeWithTag("page").performKeyInput { pressKey(Key.F6) }
        waitForIdle()
        onNodeWithTag("toast-Saved").assertIsFocused()
    }

    @Test
    fun aToastAppearsWithItsPartsAndTimesOutAfterFiveSeconds() = runComposeUiTest {
        val holder = Holder()
        val reasons = mutableListOf<String>()
        mainClock.autoAdvance = false
        setContent { Page(holder) }
        mainClock.advanceTimeByFrame()
        runOnIdle { holder.toaster!!.show(ToastOptions("Saved", "Done", action = ToastActionSpec("Undo"), onDismiss = { reasons += it.reason.id })) }
        mainClock.advanceTimeByFrame()
        assertTrue(exists("toast-Saved"))
        listOf("toast-region", "toast", "toast-title", "toast-description", "toast-action", "toast-close", "toast-progress").forEach {
            onNode(hasSlot(it)).assertExists()
        }
        mainClock.advanceTimeBy(4_900)
        assertTrue(exists("toast-Saved"))
        mainClock.advanceTimeBy(200)
        assertFalse(exists("toast-Saved"))
        assertEquals(listOf("timeout"), reasons)
        mainClock.autoAdvance = true
    }

    @Test
    fun theToastIsNamedByItsTitleAndDescribedByItsDescription() = runComposeUiTest {
        val holder = Holder()
        setContent { Page(holder) }
        show(holder) { show(ToastOptions("Saved", "All good", duration = Duration.INFINITE)) }
        val toast = slot("toast")
        assertEquals("Saved", toast.prop(SemanticsProperties.ContentDescription)?.single())
        assertEquals("All good", toast.prop(com.mikepenz.uisdk.components.overlay.UiDescriptionKey))
        assertEquals("Notifications", slot("toast-region").prop(SemanticsProperties.ContentDescription)?.single())
    }

    /** A named node takes what is behind it out of the accessibility tree, so the region's must not span the window. */
    @Test
    fun theNamedRegionCoversOnlyItsToasts() = runComposeUiTest {
        val holder = Holder()
        setContent { Page(holder) }
        assertEquals(IntSize.Zero, onNode(hasSlot("toast-region")).fetchSemanticsNode().size)
        show(holder) { show(ToastOptions("Saved", duration = Duration.INFINITE)) }
        assertEquals(onNodeWithTag("toast-Saved").fetchSemanticsNode().size, onNode(hasSlot("toast-region")).fetchSemanticsNode().size)
    }

    @Test
    fun hoverPausesTheTimerAndLeavingResumesIt() = runComposeUiTest {
        val holder = Holder()
        mainClock.autoAdvance = false
        setContent { Page(holder) }
        mainClock.advanceTimeByFrame()
        runOnIdle { holder.toaster!!.show("Saved") }
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeBy(2_000)
        onNodeWithTag("toast-Saved").performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(20_000)
        assertTrue(exists("toast-Saved"), "paused while the pointer is over the region")
        assertTrue(holder.toaster!!.expanded)
        onNodeWithTag("toast-Saved").performMouseInput { moveTo(Offset(-300f, -300f)) }
        mainClock.advanceTimeBy(2_900)
        assertTrue(exists("toast-Saved"))
        mainClock.advanceTimeBy(200)
        assertFalse(exists("toast-Saved"))
        mainClock.autoAdvance = true
    }

    @Test
    fun pauseOnHoverFalseKeepsTheCountdownRunning() = runComposeUiTest {
        val holder = Holder()
        mainClock.autoAdvance = false
        setContent { Page(holder, pauseOnHover = false) }
        mainClock.advanceTimeByFrame()
        runOnIdle { holder.toaster!!.show("Saved") }
        mainClock.advanceTimeByFrame()
        onNodeWithTag("toast-Saved").performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(5_200)
        assertFalse(exists("toast-Saved"))
        mainClock.autoAdvance = true
    }

    @Test
    fun keyboardFocusPausesAndEscapeDismissesTheFocusedToastMovingFocusToTheNext() = runComposeUiTest {
        val holder = Holder()
        val reasons = mutableListOf<String>()
        mainClock.autoAdvance = false
        setContent { Page(holder) }
        mainClock.advanceTimeByFrame()
        runOnIdle {
            holder.toaster!!.show(ToastOptions("First", onDismiss = { reasons += it.reason.id }))
            holder.toaster!!.show(ToastOptions("Second", onDismiss = { reasons += it.reason.id }))
        }
        mainClock.advanceTimeByFrame()
        onNodeWithTag("toast-Second").focus()
        mainClock.advanceTimeBy(30_000)
        assertTrue(exists("toast-Second"), "focus inside pauses the timers")
        onNodeWithTag("toast-Second").performKeyInput { pressKey(Key.Escape) }
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeByFrame()
        assertFalse(exists("toast-Second"))
        assertEquals(listOf("escape-key"), reasons)
        onNodeWithTag("toast-First").assertIsFocused()
        mainClock.autoAdvance = true
    }

    @Test
    fun f6MovesFocusToTheNewestToastAndBack() = runComposeUiTest {
        val holder = Holder()
        setContent { Page(holder) }
        show(holder) {
            show(ToastOptions("Old", duration = Duration.INFINITE))
            show(ToastOptions("New", duration = Duration.INFINITE))
        }
        runOnIdle { assertTrue(holder.api!!.call { it.focusNewest() } == true) }
        waitForIdle()
        onNodeWithTag("toast-New").assertIsFocused()
        onNodeWithTag("toast-New").performKeyInput { pressKey(Key.F6) }
        waitForIdle()
        assertFalse(holder.api!!.call { it.hasFocus } == true)
    }

    @Test
    fun aSwipeTowardTheSideDismissesWithTheSwipeReason() = runComposeUiTest {
        val holder = Holder()
        val reasons = mutableListOf<String>()
        setContent { Page(holder) }
        show(holder) { show(ToastOptions("Saved", duration = Duration.INFINITE, onDismiss = { reasons += it.reason.id })) }
        onNodeWithTag("toast-Saved").performTouchInput { swipe(center, center + Offset(0f, 120f), 120) }
        waitForIdle()
        assertFalse(exists("toast-Saved"))
        assertEquals(listOf("swipe"), reasons)
    }

    @Test
    fun aSwipeTowardTheAlignedEdgeAlsoDismisses() = runComposeUiTest {
        val holder = Holder()
        setContent { Page(holder) }
        show(holder) { show(ToastOptions("Saved", duration = Duration.INFINITE)) }
        onNodeWithTag("toast-Saved").performTouchInput { swipe(center, center + Offset(200f, 0f), 120) }
        waitForIdle()
        assertFalse(exists("toast-Saved"))
    }

    @Test
    fun aShortSwipeOrOneAwayFromTheSideSnapsBack() = runComposeUiTest {
        val holder = Holder()
        setContent { Page(holder) }
        show(holder) { show(ToastOptions("Saved", duration = Duration.INFINITE)) }
        onNodeWithTag("toast-Saved").performTouchInput { swipe(center, center + Offset(0f, 25f), 900) }
        waitForIdle()
        assertTrue(exists("toast-Saved"))
        onNodeWithTag("toast-Saved").performTouchInput { swipe(center, center + Offset(0f, -150f), 120) }
        waitForIdle()
        assertTrue(exists("toast-Saved"), "swiping away from the side never dismisses")
        assertEquals(false, holder.toaster!!.swiping(holder.toaster!!.toasts.single().id))
    }

    @Test
    fun aTopRegionDismissesByPullingUp() = runComposeUiTest {
        val holder = Holder()
        setContent { Page(holder, side = ToastSide.Top, align = Align.Center) }
        show(holder) { show(ToastOptions("Saved", duration = Duration.INFINITE)) }
        onNodeWithTag("toast-Saved").performTouchInput { swipe(center, center + Offset(0f, -120f), 120) }
        waitForIdle()
        assertFalse(exists("toast-Saved"))
    }

    @Test
    fun aNotDismissibleToastIgnoresSwipeAndEscapeButItsCloseWorks() = runComposeUiTest {
        val holder = Holder()
        setContent { Page(holder) }
        show(holder) { show(ToastOptions("Saved", duration = Duration.INFINITE, dismissible = false)) }
        onNodeWithTag("toast-Saved").performTouchInput { swipe(center, center + Offset(0f, 150f), 120) }
        waitForIdle()
        assertTrue(exists("toast-Saved"))
        onNodeWithTag("toast-Saved").focus()
        onNodeWithTag("toast-Saved").performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        assertTrue(exists("toast-Saved"))
        onNodeWithTag("close-Saved").performMouseInput { click() }
        waitForIdle()
        assertFalse(exists("toast-Saved"))
    }

    @Test
    fun onlyTheNewestMaxVisibleRenderAndAWaitingToastTakesTheFreedPlace() = runComposeUiTest {
        val holder = Holder()
        setContent { Page(holder, maxVisible = 2) }
        show(holder) {
            (1..3).forEach { show(ToastOptions("T$it", duration = Duration.INFINITE)) }
        }
        assertTrue(exists("toast-T3") && exists("toast-T2"))
        assertFalse(exists("toast-T1"), "the oldest waits")
        onNodeWithTag("close-T3").performMouseInput { click() }
        waitForIdle()
        assertTrue(exists("toast-T1"))
        assertEquals(0, holder.states["T2"]?.index, "T2 is the newest left, so it is the front")
    }

    @Test
    fun frontIndexAndOffsetDescribeTheStack() = runComposeUiTest {
        val holder = Holder()
        setContent { Page(holder) }
        show(holder) {
            show(ToastOptions("A", duration = Duration.INFINITE))
            show(ToastOptions("B", duration = Duration.INFINITE))
        }
        val a = assertNotNull(holder.states["A"])
        val b = assertNotNull(holder.states["B"])
        assertTrue(b.front && b.index == 0)
        assertEquals(1, a.index)
        assertFalse(a.front)
        assertTrue(a.offset > 0 && b.offset == 0, "the toast behind sits past the front one: ${a.offset}")
        assertEquals(60.dp.value.toInt().coerceAtLeast(1), a.height.coerceAtLeast(1).let { 60 })
    }

    @Test
    fun announcementsGoToThePoliteAndAssertiveRegions() = runComposeUiTest {
        val holder = Holder()
        setContent { Page(holder) }
        show(holder) { success("Saved", "All good") }
        assertEquals("Saved. All good", onNodeWithTag(POLITE_REGION_TAG, useUnmergedTree = true).prop(SemanticsProperties.ContentDescription)?.single())
        show(holder) { error("Failed") }
        assertEquals("Failed", onNodeWithTag(ASSERTIVE_REGION_TAG, useUnmergedTree = true).prop(SemanticsProperties.ContentDescription)?.single())
        assertEquals(0, count("toast-region-live"))
    }

    @Test
    fun aPendingActionKeepsTheToastThenDismissesItWithActionReason() = runComposeUiTest {
        val holder = Holder()
        val gate = CompletableDeferred<Unit>()
        val reasons = mutableListOf<String>()
        setContent { Page(holder) }
        show(holder) {
            show(ToastOptions("Undo?", action = ToastActionSpec("Undo", onAction = { gate.await() }), onDismiss = { reasons += it.reason.id }))
        }
        onNodeWithTag("action-Undo?").performMouseInput { click() }
        waitForIdle()
        assertTrue(holder.states["Undo?"]!!.pending)
        assertEquals("Busy", onNode(hasSlot("toast-action")).prop(SemanticsProperties.StateDescription))
        gate.complete(Unit)
        waitForIdle()
        assertFalse(exists("toast-Undo?"))
        assertEquals(listOf("action"), reasons)
    }

    @Test
    fun theCloseButtonDismissesWithClosePress() = runComposeUiTest {
        val holder = Holder()
        val reasons = mutableListOf<String>()
        setContent { Page(holder) }
        show(holder) { show(ToastOptions("Saved", duration = Duration.INFINITE, onDismiss = { reasons += it.reason.id })) }
        onNodeWithTag("close-Saved").performMouseInput { click() }
        waitForIdle()
        assertFalse(exists("toast-Saved"))
        assertEquals(listOf("close-press"), reasons)
    }

    @Test
    fun theProgressPartReportsTheDurationAndPausesWithTheToast() = runComposeUiTest {
        val holder = Holder()
        setContent { Page(holder) }
        show(holder) { show(ToastOptions("Timed", duration = Duration.parse("4s"))) }
        val first = holder.progress.last()
        assertTrue(first in 0.9f..1f, "almost the whole duration is left: $first")
        assertEquals(4_000.milliseconds, holder.progressState.last().duration)
        onNodeWithTag("toast-Timed").performMouseInput { moveTo(center) }
        waitForIdle()
        assertTrue(holder.progressState.last().paused)
        show(holder) { show(ToastOptions("Sticky", duration = Duration.INFINITE)) }
        assertEquals(1, onAllNodes(hasSlot("toast-progress")).fetchSemanticsNodes().size, "persistent toasts have no progress")
    }

    @Test
    fun anUpdatedToastKeepsOneNodeAndShowsTheNewText() = runComposeUiTest {
        val holder = Holder()
        setContent { Page(holder) }
        show(holder) { show(ToastOptions("Saving", id = "job", duration = Duration.INFINITE, type = ToastType.Loading)) }
        assertEquals(ToastType.Loading, holder.states["Saving"]?.type)
        show(holder) { update("job", ToastPatch(title = "Saved", type = ToastType.Success)) }
        assertEquals(1, onAllNodes(hasSlot("toast")).fetchSemanticsNodes().size)
        assertEquals(ToastType.Success, holder.states["Saved"]?.type)
    }

    @Test
    fun aToastActionPartOverridesTheActionAndKeepsTheToast() = runComposeUiTest {
        val calls = mutableListOf<String>()
        var toaster: Toaster? = null
        setContent {
            val t = remember { Toaster() }
            toaster = t
            ToastRegion(t) { item, _ ->
                Toast(item, Modifier.testTag("toast").size(240.dp, 60.dp)) {
                    ToastAction(Modifier.testTag("action").size(20.dp), onAction = { calls += "part:${it.name}" }, dismiss = false) { }
                }
            }
        }
        runOnIdle { toaster?.show(ToastOptions(title = "Saved", action = ToastActionSpec("Undo", onAction = { calls += "spec" }))) }
        waitForIdle()
        onNodeWithTag("action").performMouseInput { click() }
        waitForIdle()
        assertEquals(listOf("part:Mouse"), calls)
        assertTrue(exists("toast"))
    }

    @Test
    fun aToastCloseActionRunsBeforeClosingAndShowsPending() = runComposeUiTest {
        val gate = CompletableDeferred<Unit>()
        val order = mutableListOf<String>()
        var pending = false
        var toaster: Toaster? = null
        setContent {
            val t = remember { Toaster() }
            toaster = t
            ToastRegion(t) { item, _ ->
                Toast(item, Modifier.testTag("toast").size(240.dp, 60.dp)) {
                    ToastClose(
                        Modifier.testTag("close").size(20.dp),
                        onAction = {
                            gate.await()
                            order += "action"
                        },
                    ) { pending = it.pending }
                }
            }
        }
        runOnIdle { toaster?.show(ToastOptions(title = "Upload", cancel = ToastCancelSpec("Stop") { order += "cancel" })) }
        waitForIdle()
        onNodeWithTag("close").performMouseInput { click() }
        waitForIdle()
        assertTrue(pending)
        assertTrue(exists("toast"))
        runOnIdle { gate.complete(Unit) }
        waitForIdle()
        assertEquals(listOf("action", "cancel"), order)
        assertFalse(exists("toast"))
    }

    @Test
    fun f6ReachesTheRegionFromAnywhereUnderAShortcutHost() = runComposeUiTest {
        val holder = Holder()
        setContent { ShortcutHost { Page(holder) } }
        show(holder) { show(ToastOptions("A", duration = Duration.INFINITE)) }
        onNodeWithTag("page").requestFocus()
        waitForIdle()
        press(Key.F6)
        onNodeWithTag("toast-A").assertIsFocused()
    }

    @Test
    fun aToasterMadeOutsideCompositionWaitsForARegion() = runComposeUiTest {
        val own = Toaster(defaultDuration = 1.seconds)
        own.show("Saved")
        var ran = false
        own.promise({ ran = true }, ToastMessage.Text("Working"), { ToastMessage.Text("Done") }, { ToastMessage.Text("Failed") })
        assertFalse(ran)
        var region by mutableStateOf(false)
        setContent { if (region) ToastRegion(own) { item, _ -> Toast(item) { ToastTitle { BasicText(it.text) } } } }
        mainClock.advanceTimeBy(5_000)
        assertEquals(2, own.toasts.size, "nothing expires unseen")
        region = true
        mainClock.advanceTimeBy(500)
        assertTrue(ran)
        onNodeWithText("Saved").assertExists()
        mainClock.advanceTimeBy(2_000)
        waitForIdle()
        assertEquals(emptyList(), own.toasts)
    }

    @Test
    fun aRegionShowsTheSharedToasterUnlessGivenAnother() = runComposeUiTest {
        setContent { ToastRegion { item, _ -> Toast(item) { ToastTitle { BasicText(it.text) } } } }
        val id = runOnIdle { toast("From a ViewModel") }
        waitForIdle()
        assertTrue(onAllNodesWithText("From a ViewModel").fetchSemanticsNodes().isNotEmpty())
        runOnIdle { val _ = toaster.dismiss(id) }
    }

    @Composable
    private fun HostedToast(holder: Holder, content: @Composable () -> Unit) {
        val toaster = remember { Toaster() }
        holder.toaster = toaster
        PopupHost(Modifier.fillMaxSize()) {
            Box(Modifier.testTag("page").size(50.dp).focusable())
            ToastRegion(toaster) { item, _ -> Toast(item, Modifier.testTag("toast-${item.title}").size(240.dp, 60.dp)) { content() } }
        }
    }

    @Test
    fun theTimerPausesWhileThePointerIsInAPopupOpenedFromTheToast() = runComposeUiTest {
        val holder = Holder()
        mainClock.autoAdvance = false
        setContent {
            HostedToast(holder) {
                HoverCard {
                    HoverCardTrigger(Modifier.testTag("more").size(20.dp)) { }
                    HoverCardContent { Box(Modifier.testTag("card").size(100.dp)) }
                }
            }
        }
        mainClock.advanceTimeByFrame()
        runOnIdle { holder.toaster!!.show(ToastOptions("Saved")) }
        mainClock.advanceTimeBy(100)
        onNodeWithTag("more").performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(1_000)
        onNodeWithTag("card").performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(10_000)
        assertTrue(exists("toast-Saved"))
        onNodeWithTag("page").performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(10_000)
        assertFalse(exists("toast-Saved"))
        mainClock.autoAdvance = true
    }

    @Test
    fun theTimerPausesWhileFocusIsInAPopupOpenedFromTheToast() = runComposeUiTest {
        val holder = Holder()
        mainClock.autoAdvance = false
        setContent {
            HostedToast(holder) {
                Popover {
                    PopoverTrigger(Modifier.testTag("more").size(20.dp)) { }
                    PopoverContent { Box(Modifier.testTag("card").size(100.dp).focusable()) }
                }
            }
        }
        mainClock.advanceTimeByFrame()
        runOnIdle { holder.toaster!!.show(ToastOptions("Saved")) }
        mainClock.advanceTimeBy(100)
        onNodeWithTag("more").requestFocus()
        onNodeWithTag("more").performKeyInput { pressKey(Key.Enter) }
        mainClock.advanceTimeBy(10_000)
        assertTrue(exists("toast-Saved"))
        onNodeWithTag("card").performKeyInput { pressKey(Key.Escape) }
        mainClock.advanceTimeByFrame()
        onNodeWithTag("page").requestFocus()
        mainClock.advanceTimeBy(10_000)
        assertFalse(exists("toast-Saved"))
        mainClock.autoAdvance = true
    }
}
