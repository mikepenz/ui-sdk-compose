package com.mikepenz.uisdk.core.popup

import com.mikepenz.uisdk.core.gesture.ManualScheduler
import com.mikepenz.uisdk.core.layer.LayerStack
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** `onOpenApplied` and `openedViaTrigger`: one notification per real transition on every path, with the right reason. */
class PopupAppliedTest {
    private val scheduler = ManualScheduler()
    private val applied = mutableListOf<String>()

    private fun popup(controlled: Boolean = false, preset: PopupPreset = popoverPreset): PopupState {
        val options = PopupOptions(open = if (controlled) false else null)
        options.onOpenApplied = { open, reason -> applied += "$open:${reason.id}" }
        return PopupState(preset, options, scheduler, LayerStack(), null)
    }

    @Test
    fun uncontrolledChangesAreAppliedOnceWithTheirReason() {
        val p = popup()
        p.triggerPress("t")
        p.close(reason = PopupReason.EscapeKey)
        assertEquals(listOf("true:trigger-press", "false:escape-key"), applied)
    }

    @Test
    fun aControlledOwnerFlippingTheValueOnItsOwnIsAnImperativeChange() {
        val p = popup(controlled = true)
        p.sync(true)
        p.sync(false)
        assertEquals(listOf("true:imperative", "false:imperative"), applied)
    }

    @Test
    fun aControlledOwnerAcceptingARequestedChangeKeepsTheRequestedReason() {
        val p = popup(controlled = true)
        assertTrue(p.triggerPress("t"))
        assertTrue(applied.isEmpty(), "nothing applies until the owner passes the value back")
        p.sync(true)
        assertTrue(p.setOpen(false, PopupReason.EscapeKey))
        p.sync(false)
        assertEquals(listOf("true:trigger-press", "false:escape-key"), applied)
    }

    @Test
    fun aStaleRequestedReasonDoesNotLeakIntoALaterOwnerDrivenChange() {
        val p = popup(controlled = true)
        p.sync(true)
        assertTrue(p.setOpen(false, PopupReason.OutsidePress)) // the owner ignores it
        p.sync(true) // no change, still open
        p.sync(false) // the owner closes it on its own later
        assertEquals(listOf("true:imperative", "false:imperative"), applied)
    }

    @Test
    fun syncingTheCurrentValueAppliesNothing() {
        val p = popup(controlled = true)
        p.sync(false)
        p.sync(true)
        p.sync(true)
        assertEquals(listOf("true:imperative"), applied)
    }

    @Test
    fun openedViaTriggerIsTrueOnlyWhenATriggerOpenedThisTime() {
        val p = popup()
        p.triggerPress("t")
        assertTrue(p.openedViaTrigger)
        p.close()
        p.setOpen(true)
        assertFalse(p.openedViaTrigger, "an earlier trigger does not count when code opens it")
        p.close()
        p.setOpen(true, trigger = "t")
        assertTrue(p.openedViaTrigger)
    }

    @Test
    fun openedViaTriggerSurvivesTheControlledRoundTripOnlyForATriggerRequest() {
        val p = popup(controlled = true)
        p.triggerPress("t")
        p.sync(true)
        assertTrue(p.openedViaTrigger)
        p.sync(false)
        p.sync(true)
        assertFalse(p.openedViaTrigger, "the owner reopened it without a trigger")
    }

    @Test
    fun aCanceledChangeIsNeverApplied() {
        val options = PopupOptions(onOpenChange = { _, d -> d.cancel() })
        options.onOpenApplied = { open, reason -> applied += "$open:${reason.id}" }
        val p = PopupState(popoverPreset, options, scheduler, LayerStack(), null)
        assertFalse(p.setOpen(true))
        assertTrue(applied.isEmpty())
    }
}
