package com.mikepenz.uisdk.core.popup

import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.geometry.Rect
import com.mikepenz.uisdk.core.geometry.Size
import com.mikepenz.uisdk.core.gesture.ManualScheduler
import com.mikepenz.uisdk.core.gesture.PointerKind
import com.mikepenz.uisdk.core.layer.LayerStack
import com.mikepenz.uisdk.core.position.Side
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
class PopupTest {
    private val scheduler = ManualScheduler()
    private val changes = mutableListOf<String>()

    private fun options(configure: PopupOptions.() -> Unit = {}) = PopupOptions(
        onOpenChange = { open, d -> changes += "${if (open) "open" else "close"}:${d.reason.id}" },
    ).apply(configure)

    private fun popup(preset: PopupPreset, group: PopupGroup? = null, layers: LayerStack = LayerStack(), configure: PopupOptions.() -> Unit = {}) =
        PopupState(preset, options(configure), scheduler, layers, group)

    // ---- contains assigned after construction -------------------------------------------------------------------

    @Test
    fun aPopupThatStartsOpenHonorsContainsAssignedAfterConstruction() {
        val p = popup(popoverPreset) { defaultOpen = true }
        assertTrue(p.open)
        p.options.contains = { it == "content" }
        assertFalse(p.layers.pointerDown("content").dismissed, "the layer bound in init must see the later contains")
        assertTrue(p.open)
        assertTrue(p.layers.pointerDown("page").dismissed)
        assertEquals(listOf("close:outside-press"), changes)
    }

    @Test
    fun aControlledOpenPopupHonorsContainsAssignedAfterConstruction() {
        val p = popup(popoverPreset) { open = true }
        p.options.contains = { it == "content" }
        assertFalse(p.layers.pointerDown("content").dismissed)
        assertTrue(p.layers.pointerDown("page").dismissed)
    }

    @Test
    fun containsChangedWhileOpenAppliesToTheNextPress() {
        val p = popup(popoverPreset)
        p.setOpen(true)
        p.options.contains = { it == "a" }
        assertFalse(p.layers.pointerDown("a").dismissed)
        p.options.contains = { it == "b" }
        assertFalse(p.layers.pointerDown("b").dismissed)
        assertTrue(p.layers.pointerDown("a").dismissed)
    }

    @Test
    fun aPressInsideAChildPopupNeverDismissesItsParent() {
        val layers = LayerStack()
        val parent = popup(popoverPreset, layers = layers) { defaultOpen = true }
        parent.options.contains = { it == "parent" }
        val child = popup(menuPreset, layers = layers) { defaultOpen = true }
        child.options.contains = { it == "child" }
        assertFalse(layers.pointerDown("child").dismissed)
        assertTrue(parent.open && child.open)
        assertTrue(layers.pointerDown("parent").dismissed, "outside the child: the child closes")
        assertFalse(child.open)
        assertTrue(parent.open, "the parent waits its turn")
    }

    // ---- press -----------------------------------------------------------------------------------------------

    @Test
    fun triggerPressOpensAndTogglesAPopover() {
        val p = popup(popoverPreset)
        assertFalse(p.open)
        assertTrue(p.triggerPress("t", payload = 7))
        assertTrue(p.open)
        assertTrue(p.mounted)
        assertEquals("t", p.trigger)
        assertEquals(7, p.payload)
        assertTrue(p.triggerPress("t"))
        assertFalse(p.open)
        assertFalse(p.mounted)
        assertEquals(listOf("open:trigger-press", "close:trigger-press"), changes)
    }

    @Test
    fun pressingAnotherTriggerMovesTheOpenPopupAndReportsThePayload() {
        val payloads = mutableListOf<Any?>()
        val p = popup(popoverPreset) { onPayloadChange = { next, _ -> payloads += next } }
        p.triggerPress("a", payload = "A")
        p.triggerPress("b", payload = "B")
        assertTrue(p.open)
        assertEquals("b", p.trigger)
        assertEquals("B", p.payload)
        assertTrue(p.instant)
        assertEquals(listOf<Any?>("A", "B"), payloads)
        assertEquals(listOf("open:trigger-press"), changes)
    }

    @Test
    fun aCanceledPayloadChangeKeepsTheOneItHad() {
        val seen = mutableListOf<String>()
        val p = popup(popoverPreset) {
            onPayloadChange = { next, details ->
                seen += "$next:${details.reason.id}:${details.source.name}"
                if (next == "B") details.cancel()
            }
        }
        p.triggerPress("a", payload = "A", source = ChangeSource.Keyboard)
        p.triggerPress("b", payload = "B", source = ChangeSource.Touch)
        assertEquals("b", p.trigger)
        assertEquals("A", p.payload)
        val _ = p.open(payload = "C")
        assertEquals("C", p.payload)
        assertEquals(listOf("A:trigger-press:Keyboard", "B:trigger-press:Touch", "C:imperative:Programmatic"), seen)
    }

    @Test
    fun openWithAPayloadReplacesItOnAPopupThatIsOpenWithoutAPendingPromise() {
        val seen = mutableListOf<Any?>()
        val p = popup(popoverPreset) { onPayloadChange = { next, _ -> seen += next } }
        p.triggerPress("a", payload = "A")
        val result = p.open(payload = "B")
        assertEquals("B", p.payload)
        assertEquals("a", p.trigger)
        assertFalse(result.isCompleted)
        // Without a payload nothing changes, with a pending promise too.
        assertEquals(result, p.open())
        assertEquals("B", p.payload)
        assertEquals(listOf<Any?>("A", "B"), seen)
        assertEquals(listOf("open:trigger-press"), changes)
        p.close()
        assertTrue(result.isCompleted)
    }

    @Test
    fun openReportsTheGivenReason() {
        val p = popup(popoverPreset)
        val _ = p.open(reason = PopupReason.Action)
        assertEquals(listOf("open:action"), changes)
    }

    @Test
    fun openOnAnOpenPopupListensToItsSignal() {
        val p = popup(popoverPreset)
        val first = p.open()
        val signal = AbortSignal()
        val _ = p.open(payload = "B", signal = signal)
        signal.abort()
        assertFalse(p.open)
        assertTrue(first.isCompleted)
    }

    @Test
    fun aCloseHandsItsReturnValueToOnOpenChange() {
        val heard = mutableListOf<Any?>()
        var refuse = false
        val p = popup(popoverPreset) {
            onOpenChange = { _, details ->
                heard += details.returnValue
                if (refuse) details.cancel()
            }
        }
        val result = p.open()
        refuse = true
        assertFalse(p.closePress("no"))
        refuse = false
        assertTrue(p.closePress("yes"))
        assertEquals("yes", result.getCompleted().returnValue)
        assertTrue(p.setOpen(true))
        p.escape()
        assertEquals(listOf<Any?>(null, "no", "yes", null, null), heard)
    }

    @Test
    fun aRefusedControlledCloseLeavesNoReturnValueForTheNextOne() {
        val heard = mutableListOf<Any?>()
        val p = popup(popoverPreset) {
            open = true
            onOpenChange = { _, details -> heard += details.returnValue }
        }
        val result = p.open()
        p.close("unanswered")
        p.escape()
        p.sync(false)
        assertEquals(listOf<Any?>("unanswered", null), heard)
        assertNull(result.getCompleted().returnValue)
    }

    @Test
    fun pressOnATooltipClosesItAndHoverCardIgnoresPress() {
        val tip = popup(tooltipPreset)
        tip.triggerFocus("t")
        assertTrue(tip.open)
        assertTrue(tip.triggerPress("t"))
        assertFalse(tip.open)
        assertEquals("close:trigger-press", changes.last())
        val card = popup(hoverCardPreset)
        card.triggerFocus("t")
        scheduler.advanceBy(600)
        assertTrue(card.open)
        assertFalse(card.triggerPress("t"))
        assertTrue(card.open)
    }

    // ---- dismissal -------------------------------------------------------------------------------------------

    @Test
    fun escapeClosesTheTopmostPopupFirst() {
        val layers = LayerStack()
        val outer = popup(popoverPreset, layers = layers)
        val inner = popup(menuPreset, layers = layers)
        outer.triggerPress("o")
        inner.triggerPress("i")
        assertTrue(outer.escape())
        assertFalse(inner.open)
        assertTrue(outer.open)
        assertTrue(outer.escape())
        assertFalse(outer.open)
        assertFalse(outer.escape())
        assertEquals(listOf("open:trigger-press", "open:trigger-press", "close:escape-key", "close:escape-key"), changes)
    }

    @Test
    fun outsidePressClosesButNotOnTriggerOrContent() {
        val inside = setOf("content", "trigger")
        val p = popup(popoverPreset) { contains = { it in inside } }
        p.triggerPress("trigger")
        assertFalse(p.layers.pointerDown("content").dismissed)
        assertFalse(p.layers.pointerDown("trigger").dismissed)
        assertTrue(p.open)
        assertTrue(p.layers.pointerDown("page").dismissed)
        assertFalse(p.open)
        assertEquals("close:outside-press", changes.last())
        assertEquals(PopupReason.OutsidePress, p.lastReason)
    }

    @Test
    fun nonDismissibleRefusesDismissalsAndReportsAttempts() {
        val attempts = mutableListOf<String>()
        val p = popup(dialogPreset) {
            dismissible = false
            onDismissAttempt = { attempts += it.reason.id }
        }
        p.triggerPress("t")
        assertTrue(p.escape())
        assertTrue(p.layers.pointerDown("backdrop").dismissed)
        assertTrue(p.open)
        assertEquals(listOf("escape-key", "outside-press"), attempts)
        // triggers, Close parts and controllers still close it
        assertTrue(p.closePress())
        assertFalse(p.open)
        p.triggerPress("t")
        p.dismissibleToggle()
        assertTrue(p.close())
        assertFalse(p.open)
    }

    private fun PopupState.dismissibleToggle() {
        options.dismissible = true
    }

    @Test
    fun dismissibleCanChangeWhileOpen() {
        val p = popup(dialogPreset) { dismissible = false }
        p.triggerPress("t")
        p.escape()
        assertTrue(p.open)
        p.options.dismissible = true
        p.escape()
        assertFalse(p.open)
    }

    @Test
    fun focusOutClosesPopoversAndHoverCardsButNotDialogs() {
        val pop = popup(popoverPreset)
        pop.triggerPress("t")
        assertFalse(pop.focusOut(movedInside = true))
        assertTrue(pop.open)
        assertTrue(pop.focusOut(movedInside = false))
        assertEquals("close:focus-out", changes.last())
        val dialog = popup(dialogPreset)
        dialog.triggerPress("t")
        assertFalse(dialog.focusOut(movedInside = false))
        assertTrue(dialog.open)
    }

    @Test
    fun windowBlurClosesNothingUnlessAskedTo() {
        val layers = LayerStack()
        val stays = popup(popoverPreset, layers = layers)
        stays.triggerPress("t")
        assertEquals(0, stays.windowBlur())
        assertTrue(stays.open)
        val pop = popup(popoverPreset, layers = layers) { closeOnWindowBlur = true }
        pop.triggerPress("t")
        assertEquals(1, pop.windowBlur())
        assertFalse(pop.open)
        assertEquals("close:window-blur", changes.last())
    }

    @Test
    fun theGapBetweenTriggerAndContentCanBeCrossed() {
        val p = popup(tooltipPreset)
        p.triggerPointerEnter("t")
        scheduler.advanceBy(600)
        p.triggerPointerLeave("t")
        scheduler.advanceBy(50)
        assertTrue(p.open)
        p.contentPointerEnter()
        scheduler.advanceBy(1000)
        assertTrue(p.open)
        p.contentPointerLeave()
        assertFalse(p.open)
    }

    @Test
    fun cancelingOnOpenChangeRefusesTheChange() {
        val p = PopupState(popoverPreset, PopupOptions(onOpenChange = { _, d -> d.cancel() }), scheduler)
        assertFalse(p.triggerPress("t"))
        assertFalse(p.open)
        val q = PopupState(popoverPreset, PopupOptions(onOpenChange = { open, d -> if (!open) d.cancel() }), scheduler)
        q.triggerPress("t")
        assertTrue(q.escape())
        assertTrue(q.open)
    }

    // ---- hover & focus ---------------------------------------------------------------------------------------

    @Test
    fun tooltipOpensAfterSixHundredMillisecondsOfHoverAndClosesAfterTheGapGrace() {
        val p = popup(tooltipPreset)
        assertTrue(p.triggerPointerEnter("t"))
        scheduler.advanceBy(599)
        assertFalse(p.open)
        scheduler.advanceBy(1)
        assertTrue(p.open)
        assertEquals("open:trigger-hover", changes.last())
        p.triggerPointerLeave("t")
        scheduler.advanceBy(100)
        assertFalse(p.open)
        assertEquals("close:trigger-hover", changes.last())
    }

    @Test
    fun leavingBeforeTheDelayCancelsTheOpen() {
        val p = popup(tooltipPreset)
        p.triggerPointerEnter("t")
        scheduler.advanceBy(300)
        p.triggerPointerLeave("t")
        scheduler.advanceBy(1000)
        assertFalse(p.open)
        assertTrue(changes.isEmpty())
    }

    @Test
    fun hoverCardWaitsToCloseAndStaysOpenOverItsContent() {
        val p = popup(hoverCardPreset)
        p.triggerPointerEnter("t")
        scheduler.advanceBy(600)
        assertTrue(p.open)
        p.triggerPointerLeave("t")
        scheduler.advanceBy(299)
        assertTrue(p.open)
        p.contentPointerEnter()
        scheduler.advanceBy(1000)
        assertTrue(p.open)
        p.contentPointerLeave()
        scheduler.advanceBy(299)
        assertTrue(p.open)
        scheduler.advanceBy(1)
        assertFalse(p.open)
    }

    @Test
    fun returningToTheTriggerBeforeTheCloseDelayKeepsItOpen() {
        val p = popup(hoverCardPreset)
        p.triggerPointerEnter("t")
        scheduler.advanceBy(600)
        p.triggerPointerLeave("t")
        scheduler.advanceBy(100)
        p.triggerPointerEnter("t")
        scheduler.advanceBy(1000)
        assertTrue(p.open)
    }

    @Test
    fun delayOptionsOverrideThePreset() {
        val p = popup(hoverCardPreset) {
            delay = 100.milliseconds
            closeDelay = 50.milliseconds
        }
        p.triggerPointerEnter("t")
        scheduler.advanceBy(100)
        assertTrue(p.open)
        p.triggerPointerLeave("t")
        scheduler.advanceBy(50)
        assertFalse(p.open)
    }

    @Test
    fun hoveringAnotherTriggerSwitchesAtOnce() {
        val p = popup(hoverCardPreset)
        p.triggerPointerEnter("a", payload = 1)
        scheduler.advanceBy(600)
        p.triggerPointerLeave("a")
        p.triggerPointerEnter("b", payload = 2)
        assertEquals("b", p.trigger)
        assertEquals(2, p.payload)
        assertTrue(p.instant)
        scheduler.advanceBy(1000)
        assertTrue(p.open)
    }

    @Test
    fun touchNeverHovers() {
        val p = popup(tooltipPreset)
        assertFalse(p.triggerPointerEnter("t", kind = PointerKind.Touch))
        scheduler.advanceBy(1000)
        assertFalse(p.open)
    }

    @Test
    fun openOnHoverAddsHoverToAPopoverAndPressKeepsItOpen() {
        val p = popup(popoverPreset) {
            openOnHover = true
            delay = 200.milliseconds
        }
        p.triggerPointerEnter("t")
        scheduler.advanceBy(200)
        assertTrue(p.open)
        assertTrue(p.triggerPress("t"))
        assertTrue(p.open)
        p.triggerPointerLeave("t")
        scheduler.advanceBy(1000)
        assertTrue(p.open)
        assertTrue(p.triggerPress("t"))
        assertFalse(p.open)
    }

    @Test
    fun focusOpensATooltipImmediatelyAndAHoverCardAfterTheDelay() {
        val tip = popup(tooltipPreset)
        assertTrue(tip.triggerFocus("t"))
        assertTrue(tip.open)
        assertEquals("open:trigger-focus", changes.last())
        assertTrue(tip.focusOut(movedInside = false))
        assertFalse(tip.open)
        val card = popup(hoverCardPreset)
        card.triggerFocus("t")
        assertFalse(card.open)
        scheduler.advanceBy(600)
        assertTrue(card.open)
    }

    @Test
    fun focusFromAPointerPressDoesNotOpenAndBlurCancelsPendingOpen() {
        val tip = popup(tooltipPreset)
        assertFalse(tip.triggerFocus("t", focusVisible = false))
        val card = popup(hoverCardPreset)
        card.triggerFocus("t")
        scheduler.advanceBy(300)
        card.focusOut(movedInside = false)
        scheduler.advanceBy(1000)
        assertFalse(card.open)
    }

    @Test
    fun disabledStopsHoverAndFocusButNotPress() {
        val tip = popup(tooltipPreset) { disabled = true }
        assertFalse(tip.triggerPointerEnter("t"))
        assertFalse(tip.triggerFocus("t"))
        scheduler.advanceBy(1000)
        assertFalse(tip.open)
        val pop = popup(popoverPreset) { disabled = true }
        assertTrue(pop.triggerPress("t"))
        assertTrue(pop.open)
    }

    @Test
    fun groupedTooltipsOpenInstantlyRightAfterAnotherClosed() {
        val group = PopupGroup(scheduler, skipDelay = 300.milliseconds)
        val a = popup(tooltipPreset, group)
        val b = popup(tooltipPreset, group)
        a.triggerPointerEnter("a")
        scheduler.advanceBy(600)
        assertFalse(a.instant)
        a.triggerPointerLeave("a")
        scheduler.advanceBy(100)
        assertTrue(b.triggerPointerEnter("b"))
        assertTrue(b.open)
        assertTrue(b.instant)
        b.triggerPointerLeave("b")
        scheduler.advanceBy(500)
        b.triggerPointerEnter("b")
        assertFalse(b.open)
        scheduler.advanceBy(600)
        assertTrue(b.open)
        assertFalse(b.instant)
    }

    // ---- state, controlled & lifecycle -----------------------------------------------------------------------

    @Test
    fun defaultOpenStartsOpenAndBindsALayer() {
        val p = popup(popoverPreset) { defaultOpen = true }
        assertTrue(p.open && p.mounted)
        assertEquals(1, p.layers.size)
        assertTrue(p.escape())
        assertTrue(p.layers.isEmpty)
    }

    @Test
    fun mountedOutlivesOpenWhileAnimating() {
        val completes = mutableListOf<Boolean>()
        val p = popup(popoverPreset) {
            animated = true
            onOpenChangeComplete = { completes += it }
        }
        p.triggerPress("t")
        assertTrue(completes.isEmpty())
        p.completeTransition()
        assertEquals(listOf(true), completes)
        p.triggerPress("t")
        assertFalse(p.open)
        assertTrue(p.mounted)
        p.completeTransition()
        assertFalse(p.mounted)
        assertEquals(listOf(true, false), completes)
    }

    @Test
    fun withoutAnimationCompletionIsImmediate() {
        val completes = mutableListOf<Boolean>()
        val p = popup(popoverPreset) { onOpenChangeComplete = { completes += it } }
        p.triggerPress("t")
        p.triggerPress("t")
        assertEquals(listOf(true, false), completes)
    }

    @Test
    fun controlledOpenWaitsForTheOwnerToSyncItBack() {
        val p = popup(popoverPreset) { open = false }
        assertTrue(p.triggerPress("t"))
        assertFalse(p.open)
        assertEquals("open:trigger-press", changes.last())
        p.sync(true)
        assertTrue(p.open)
        assertTrue(p.mounted)
        assertEquals(1, p.layers.size)
        p.sync(false)
        assertFalse(p.open)
        assertTrue(p.layers.isEmpty)
    }

    @Test
    fun openReturnsAPromiseThatResolvesOnCloseWithTheReturnValue() {
        val p = popup(popoverPreset)
        val result = p.open(trigger = "t", payload = "note", anchor = Rect.ofPoint(com.mikepenz.uisdk.core.geometry.Point(10.0, 20.0)))
        assertTrue(p.open)
        assertEquals("note", p.payload)
        assertEquals(Rect(10.0, 20.0, 10.0, 20.0), p.anchor)
        assertFalse(result.isCompleted)
        p.close("kept", PopupReason.ClosePress)
        assertTrue(result.isCompleted)
        val r = result.getCompleted()
        assertEquals(PopupReason.ClosePress, r.reason)
        assertEquals("kept", r.returnValue)
    }

    @Test
    fun escapeResolvesThePromiseWithoutAReturnValue() {
        val p = popup(popoverPreset)
        val result = p.open()
        p.escape()
        val r = result.getCompleted()
        assertEquals(PopupReason.EscapeKey, r.reason)
        assertNull(r.returnValue)
    }

    @Test
    fun abortSignalClosesWithImperativeAndDisposeResolvesWithUnmount() {
        val p = popup(popoverPreset)
        val signal = AbortSignal()
        val result = p.open(signal = signal)
        signal.abort()
        assertFalse(p.open)
        assertEquals(PopupReason.Imperative, result.getCompleted().reason)
        val q = popup(popoverPreset)
        val pending = q.open()
        q.dispose()
        assertEquals(PopupReason.Unmount, pending.getCompleted().reason)
        assertTrue(q.layers.isEmpty)
        val already = AbortSignal().also { it.abort() }
        val r = popup(popoverPreset).open(signal = already)
        assertEquals(PopupReason.Imperative, r.getCompleted().reason)
    }

    @Test
    fun setOpenToggleAndFocusTarget() {
        val p = popup(popoverPreset)
        assertNull(p.focusTarget())
        p.registerTrigger("first")
        p.registerTrigger("second")
        assertEquals("first", p.focusTarget())
        assertTrue(p.setOpen(true, trigger = "second"))
        assertEquals("second", p.focusTarget())
        assertFalse(p.setOpen(true))
        assertTrue(p.toggle())
        assertFalse(p.isOpen())
        assertEquals("close:imperative", changes.last())
    }

    // ---- presets, role, modal, presentation, placement --------------------------------------------------------

    @Test
    fun presetsDescribeRolesAndModality() {
        assertEquals(PopupRole.Dialog, popup(popoverPreset).role)
        assertEquals(PopupRole.Tooltip, popup(tooltipPreset).role)
        assertEquals(PopupRole.Menu, popup(menuPreset).role)
        assertNull(popup(hoverCardPreset).role)
        assertTrue(popup(dialogPreset).isModal)
        assertFalse(popup(popoverPreset).isModal)
        assertTrue(popup(popoverPreset) { modal = true }.isModal)
        assertFalse(popup(dialogPreset) { modal = false }.isModal)
        assertEquals(PopupRole.AlertDialog, popup(dialogPreset) { role = PopupRole.AlertDialog }.role)
        assertEquals(600.milliseconds, tooltipPreset.delay)
        assertEquals(0.milliseconds, tooltipPreset.closeDelay)
        assertEquals(600.milliseconds, hoverCardPreset.delay)
        assertEquals(300.milliseconds, hoverCardPreset.closeDelay)
    }

    @Test
    fun modalPopupMakesThePageInert() {
        val p = popup(dialogPreset) { contains = { it == "dialog" } }
        p.triggerPress("t")
        assertTrue(p.layers.isInert("page"))
        assertFalse(p.layers.isInert("dialog"))
        p.closePress()
        assertFalse(p.layers.isInert("page"))
    }

    @Test
    fun presentationSheetAndAuto() {
        assertTrue(popup(popoverPreset) { presentation = Presentation.Sheet }.isSheet(compactTouchScreen = false))
        assertFalse(popup(popoverPreset) { presentation = Presentation.Popover }.isSheet(compactTouchScreen = true))
        assertTrue(popup(popoverPreset) { presentation = Presentation.Auto }.isSheet(compactTouchScreen = true))
        assertFalse(popup(popoverPreset) { presentation = Presentation.Auto }.isSheet(compactTouchScreen = false))
    }

    @Test
    fun restoresFocusOnlyForDeliberateCloses() {
        val p = popup(popoverPreset)
        assertTrue(p.restoresFocusFor(PopupReason.EscapeKey))
        assertTrue(p.restoresFocusFor(PopupReason.ClosePress))
        assertFalse(p.restoresFocusFor(PopupReason.OutsidePress))
        assertFalse(p.restoresFocusFor(PopupReason.FocusOut))
        assertFalse(popup(tooltipPreset).restoresFocusFor(PopupReason.EscapeKey))
    }

    @Test
    fun anchoredPopupsPlaceBesideTheTriggerAndDialogsCenter() {
        val viewport = Rect(0.0, 0.0, 800.0, 600.0)
        val trigger = Rect(300.0, 100.0, 400.0, 130.0)
        val tip = popup(tooltipPreset)
        val r = tip.place(Size(60.0, 20.0), viewport, trigger, tip.placementOptions())
        assertEquals(Side.Top, r.side)
        assertEquals(350.0 - 30.0, r.x)
        assertEquals(100.0 - 4.0 - 20.0, r.y)
        val dialog = popup(dialogPreset)
        val c = dialog.place(Size(200.0, 100.0), viewport, trigger)
        assertEquals(300.0, c.x)
        assertEquals(250.0, c.y)
        val sheet = popup(popoverPreset).place(Size(200.0, 100.0), viewport, trigger, asSheet = true)
        assertEquals(500.0, sheet.y)
        val bottom = popup(popoverPreset).placementOptions(side = Side.Right, sideOffset = 8.0)
        assertEquals(Side.Right, bottom.side)
        assertEquals(8.0, bottom.sideOffset)
    }

    @Test
    fun anAnchorGivenToOpenReplacesTheTriggerRect() {
        val viewport = Rect(0.0, 0.0, 800.0, 600.0)
        val p = popup(popoverPreset)
        p.open(anchor = Rect(100.0, 100.0, 100.0, 100.0))
        val r = p.place(Size(50.0, 20.0), viewport, anchorRect = Rect(500.0, 500.0, 600.0, 530.0), options = p.placementOptions(sideOffset = 0.0))
        assertEquals(100.0, r.y)
    }

    @Test
    fun sourceIsReportedWithTheChange() {
        val sources = mutableListOf<ChangeSource>()
        val p = PopupState(popoverPreset, PopupOptions(onOpenChange = { _, d -> sources += d.source }), scheduler)
        p.triggerPress("t", source = ChangeSource.Keyboard)
        p.escape()
        assertEquals(listOf(ChangeSource.Keyboard, ChangeSource.Programmatic), sources)
        val tip = PopupState(tooltipPreset, PopupOptions(onOpenChange = { _, d -> sources += d.source }), scheduler)
        tip.triggerFocus("t")
        assertEquals(ChangeSource.Keyboard, sources.last())
        assertEquals(PopupReason.TriggerFocus.id, "trigger-focus")
    }

    @Test
    fun createPopupFactoryBuildsTheMachine() {
        val p = createPopup(menuPreset, scheduler)
        assertTrue(p.triggerPress("t"))
        assertEquals(PopupRole.Menu, p.role)
    }
}
