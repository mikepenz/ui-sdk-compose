package com.mikepenz.uisdk.components.overlay

import com.mikepenz.uisdk.components.common.AgentActionGate
import com.mikepenz.uisdk.components.common.AgentRefusal
import com.mikepenz.uisdk.components.common.agentChange
import com.mikepenz.uisdk.compose.popup.PopupHandle
import com.mikepenz.uisdk.compose.semantics.AgentAction
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.popup.PopupReason

// The named agent actions the popups share. An overlay declares `setOpen` on its trigger and on its content, which the
// bridge reads as two targets, so the name stays offered while both are on screen.

/** `setOpen(open)`, with what [open] and [close] mean on the declaring element. */
internal fun AgentActionGate.setOpen(open: () -> String?, close: () -> String?): AgentAction =
    booleanAction("setOpen", "open", changesValue = false) { if (it) open() else close() }

/** Open and not dismissible: an agent does not close it, also where it is a picker's. */
internal fun PopupHandle.staysOpen(): Boolean = open && !options.dismissible

/**
 * Closes a popup as Escape does, so one that is not dismissible stays: an imperative close would get past that, which a
 * person cannot.
 */
internal fun PopupHandle.agentDismiss(): String? {
    if (staysOpen()) return AgentRefusal.UNAVAILABLE
    return agentChange(isThere = !open) { setOpen(false, PopupReason.Imperative, ChangeSource.Agent) }
}

/** [agentDismiss] of an overlay, which also stays while the action of a Close part runs. */
internal fun OverlayContext.agentDismiss(): String? =
    if (handle.open && pending) AgentRefusal.UNAVAILABLE else handle.agentDismiss()

/** Opens the overlay as a press on the trigger [id] does, with its [payload], also when another trigger has it open. */
internal fun OverlayContext.agentOpen(id: String, payload: Any?): String? {
    if (!handle.open) {
        return agentChange(isThere = false) { handle.setOpen(true, PopupReason.Imperative, ChangeSource.Agent, id, payload) }
    }
    if (handle.trigger != id) {
        val _ = handle.open(id, payload)
    }
    return null
}
