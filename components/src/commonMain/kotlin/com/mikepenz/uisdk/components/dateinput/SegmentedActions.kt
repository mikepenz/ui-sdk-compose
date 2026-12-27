package com.mikepenz.uisdk.components.dateinput

import com.mikepenz.uisdk.components.common.AgentActionGate
import com.mikepenz.uisdk.components.common.AgentRefusal
import com.mikepenz.uisdk.components.common.agentChange
import com.mikepenz.uisdk.compose.semantics.AgentAction
import com.mikepenz.uisdk.compose.semantics.AgentArg

/**
 * The named actions of a segmented field: `setValue` with a value written as the field reports it, and `clear`. A value
 * finer than the field's granularity, outside its bounds or on an unavailable date is refused, though a person can type
 * it and see it marked invalid.
 */
internal fun segmentedActions(gate: AgentActionGate, runtime: SegmentedRuntime): List<AgentAction> {
    fun empty() = runtime.visibleSegments().none { (_, segment) -> segment.editable && segment.value != null }
    return listOf(
        gate.action("setValue", AgentArg("value", maxLength = 32, accepts = { runtime.parse(it) != null })) { values ->
            val next = runtime.parse(values.single())
            when {
                next == null -> AgentRefusal.ARGUMENTS
                runtime.parse(runtime.format(next)) != next -> AgentRefusal.OFF_STEP
                // Nothing is filled in: a date for a field with a time has to name it.
                runtime.format(next) != values.single() -> AgentRefusal.ARGUMENTS
                runtime.core.unavailable?.matches(next.date) == true -> AgentRefusal.UNAVAILABLE
                runtime.core.min?.let { next.date < it } == true -> AgentRefusal.OUT_OF_RANGE
                runtime.core.max?.let { next.date > it } == true -> AgentRefusal.OUT_OF_RANGE
                runtime.outOfRange(next) -> AgentRefusal.OUT_OF_RANGE
                else -> agentChange(runtime.core.value == next) { runtime.setImperative(next) }
            }
        },
        gate.action("clear") {
            if (empty()) return@action null
            val _ = runtime.setImperative(null)
            // Told by the segments: emptying a half typed time changes no value.
            if (empty()) null else AgentRefusal.CANCELED
        },
    )
}
