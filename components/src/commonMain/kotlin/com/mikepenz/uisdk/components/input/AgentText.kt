package com.mikepenz.uisdk.components.input

import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldState
import com.mikepenz.uisdk.components.common.AgentActionGate
import com.mikepenz.uisdk.components.common.AgentRefusal
import com.mikepenz.uisdk.components.common.agentChange
import com.mikepenz.uisdk.compose.semantics.AgentAction
import com.mikepenz.uisdk.compose.semantics.AgentArg

/**
 * A text argument of a named action that goes into a single line: no line break, tab or other control character, which
 * nobody can type into one. The bridge lets those through where [maxLength] is raised, and a direct call has no bridge.
 */
internal fun agentLineArg(name: String, maxLength: Int = 200): AgentArg =
    AgentArg(name, maxLength = maxLength, accepts = { text -> text.none { it.isISOControl() || it == '\u2028' || it == '\u2029' } })

/** A text argument of several lines: line breaks and tabs, but no other control character. */
internal fun agentTextArg(name: String, maxLength: Int): AgentArg =
    AgentArg(name, maxLength = maxLength, accepts = { text -> text.none { it.isISOControl() && it != '\n' && it != '\t' } })

/**
 * The named actions of a plain text field over [entry]: `setValue` with [text] as its argument, and `clear`. A text the
 * caller's [filter] would refuse or rewrite when typed is refused, so an action writes nothing a person could not.
 */
internal fun textActions(
    gate: AgentActionGate,
    entry: TextEntry,
    text: AgentArg,
    filter: () -> InputTransformation?,
): List<AgentAction> {
    fun write(value: String): String? = when {
        entry.text == value -> null
        !filter().lets(entry.text, value) -> AgentRefusal.UNAVAILABLE
        else -> agentChange(isThere = false) { entry.set(value, InputReason.Imperative) }
    }
    return listOf(
        gate.action("setValue", text) { write(it.single()) },
        gate.action("clear") { write("") },
    )
}

/** Whether replacing [old] by [new] goes through as it is, tried on a text field state of its own. */
private fun InputTransformation?.lets(old: String, new: String): Boolean {
    if (this == null) return true
    val trial = TextFieldState(old)
    trial.edit {
        replace(0, length, new)
        transformInput()
    }
    return trial.text.toString() == new
}
