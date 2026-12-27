package com.mikepenz.uisdk.components.menu

import com.mikepenz.uisdk.components.common.AgentRefusal
import com.mikepenz.uisdk.components.common.agentChange
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.popup.PopupReason

/**
 * `setOpen(true)` of a trigger, [key] being the one a press on it names. A menubar shows one menu at a time, so the open
 * one closes first, as it does for a press on another trigger of the bar.
 */
internal fun MenuNode.agentOpen(key: String?, payload: Any?): String? {
    if (popup.open) return null
    val other = menubar?.openEntry()?.node?.popup
    if (other != null && !other.setOpen(false, PopupReason.SubmenuSwitch, ChangeSource.Agent)) return AgentRefusal.CANCELED
    return agentChange(isThere = false) { popup.setOpen(true, PopupReason.Imperative, ChangeSource.Agent, key, payload) }
}
